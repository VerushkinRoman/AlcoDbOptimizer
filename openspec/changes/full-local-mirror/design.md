# Design

## Context

Сейчас сканирование устроено так: `CollectionsProvider` берёт корневые коллекции из Firestore и фильтрует `ServiceCollections`; `ScanRunner` идёт по списку, читает `getUserDates(collectionId)` (документ `{email}/Dates`), считает лимит по одной коллекции и сохраняет прогресс через `ScanStateStore` в JSON-файлы и `Settings`. `LostDataSearchService` заново перебирает коллекции, читает `Dates` и ограничен `maxReads`. `UserDeletionService` удаляет корневую коллекцию `{email}`, запись реестра и Auth. `BackupService` пишет `InactiveUser` с картой «ключ дня → номер дня» и восстанавливает только `{email}/Dates`. `FirestoreDataSourceImpl` умеет `listCollections`, `listDocuments`, `getDocument(collection, document)`, `deleteCollectionRecursive(collection)` и считает чтения счётчиком.

Схема приложения Calendar другая: календарь живёт в `users/{uid}/data/Dates` и `anonymous_user/{uid}/data/Dates`, рядом `settings`, `Friends_List`, `Share_List`, `Black_List`, `Notifications`, `Achievements`, `legacySync`; легаси-зеркало — `{email}/Dates`; реестр — `Collection_of_all_users/Users` (email → поля) и `AvatarVersions` (uid → version, emails); аватары — `Avatars/{uid}` и `AvatarLarge/{uid}`. Документ дня содержит `date` (номер дня) и `drinkType`, а также `drinkingPlace`, который текущий код теряет.

Ограничение текущего Firestore-контракта: методы адресуются парой «коллекция + документ», поэтому вложенные пути и удаление поддерева произвольного документа невыразимы. Это придётся расширить.

## Goals / Non-Goals

**Goals:**

- Локальная база как полное зеркало Firestore, включая служебные коллекции.
- Надёжный возобновляемый проход с точным прогрессом, пропусками и повторами.
- Все читающие операции (список неактивных, поиск, карточка) работают без сети.
- Удаление и восстановление затрагивают те же следы, что и приложение, и синхронно обновляют кэш.

**Non-Goals:**

- Мгновенная согласованность кэша с Firestore: кэш обновляется проходами и write-through операциями.
- Миграция JSON-состояния прежних версий.
- Перевод `Actualize` и `Auth check` на кэш.
- Сжатие или частичное хранение payload обычных документов.

## Decisions

### 1. SQLDelight как локальная БД

Выбран SQLDelight: типизированные запросы, поддержка Android и JVM, небольшой объём кода, драйверы `AndroidSqliteDriver` и `JdbcSqliteDriver`. Room KMP отклонён: требует KSP и `BundledSQLiteDriver`, даёт больше сборочной обвязки при том же результате. Конкретная версия фиксируется при реализации в `libs.versions.toml`.

Драйвер создаётся на платформенной точке входа, а не в общем коде:

- `androidApp/.../App.kt` — `AndroidSqliteDriver` с application `Context` и файлом в `filesDir`;
- `composeApp/src/jvmMain/.../main.kt` — `JdbcSqliteDriver` с файлом в `getDataDir()`;
- `PlatformSDK.init(configuration, driver)` принимает готовый `SqlDriver`, регистрирует `AppDatabase` как `bindSingleton`.

`PlatformConfiguration` остаётся минимальным (`isDebug`, `firebaseConfigPath`) и не получает `Context`: это соответствует правилу о платформенных зависимостях.

### 2. Схема кэша

```sql
scan_pass(
  id INTEGER PRIMARY KEY, status TEXT NOT NULL,
  started_at INTEGER NOT NULL, manifest_at INTEGER,
  finished_at INTEGER, reads_used INTEGER NOT NULL DEFAULT 0,
  reads_day INTEGER NOT NULL, reads_today INTEGER NOT NULL DEFAULT 0,
  stop_reason TEXT
)

scan_object(
  path TEXT PRIMARY KEY, parent_path TEXT, name TEXT NOT NULL,
  kind TEXT NOT NULL, priority INTEGER NOT NULL,
  status TEXT NOT NULL, attempts INTEGER NOT NULL DEFAULT 0,
  last_error TEXT, updated_at INTEGER NOT NULL
)

cached_document(
  path TEXT PRIMARY KEY, payload TEXT,
  size_bytes INTEGER NOT NULL DEFAULT 0,
  payload_skipped INTEGER NOT NULL DEFAULT 0,
  cached_at INTEGER NOT NULL
)

cached_day(
  document_path TEXT NOT NULL, logical_user_id TEXT NOT NULL,
  day_key TEXT NOT NULL, epoch_day INTEGER NOT NULL,
  drink_type TEXT, drinking_place TEXT,
  source_priority INTEGER NOT NULL,
  PRIMARY KEY (document_path, day_key)
)

cached_registry_user(
  email TEXT PRIMARY KEY, uid TEXT, nickname TEXT, locale TEXT,
  token TEXT, donations REAL
)

logical_user(
  id TEXT PRIMARY KEY, uid TEXT, email TEXT,
  is_anonymous INTEGER NOT NULL,
  has_legacy INTEGER NOT NULL, has_new INTEGER NOT NULL
)
```

Payload хранится как JSON-текст: схема документа произвольная и может меняться без миграций. Индексы: `cached_day(logical_user_id, epoch_day)`, `scan_object(status, priority)`, `cached_document(path)`.

`logical_user.id` — email в нижнем регистре, если он известен, иначе uid. Для гостя без email — uid.

### 3. Манифест и загрузка

`ManifestBuilder` рекурсивно обходит структуру: `listCollections()` → для каждого документа `listDocuments()` → `listCollections()` документа. Это метаданные, payload не читается. Каждый путь пишется в `scan_object` со статусом `pending` и вычисленным приоритетом:

1. документ с именем `Dates` в любой коллекции;
2. `Collection_of_all_users/Users`, документы `email_index`;
3. документы первого уровня `users/{uid}`, `anonymous_user/{uid}` и `settings`;
4. остальные документы.

`DocumentLoader` выбирает `pending` по приоритету, читает payload, сохраняет документ и проекции в одной транзакции, ставит `done`. Тяжёлые пути (`Avatars/%`, `AvatarLarge/%`, `%/legacySync/data`, `%/legacySyncParts/%`) сохраняются с `payload_skipped = 1`.

Манифест не перечитывается, пока проход открыт: новый документ, появившийся после манифеста, попадёт в кэш только в следующем проходе. Признак открытого прохода — `scan_pass.status = 'running'`.

### 4. Ошибки, повторы и остановка

- Три попытки чтения с паузами 200/500/1200 мс.
- После третьей неудачи — `status = 'failed'`, `attempts = 3`, `last_error`; документ не входит в числитель прогресса.
- Когда `pending` пуст, `failed` переводятся в `pending` (раунд повтора) и проходятся снова.
- Классификация: ошибка квоты/недоступности (`RESOURCE_EXHAUSTED`, `UNAVAILABLE`) и ошибки прав/аутентификации (`PERMISSION_DENIED`, `UNAUTHENTICATED`) останавливают проход сразу; пять `failed` подряд по обычным ошибкам — тоже.
- Остановка сохраняет `scan_pass.stop_reason` и счётчики; продолжение — только по действию пользователя.
- Статусы прохода: `running`, `complete` (нет `failed`), `complete_with_errors` (повторный раунд не помог).

### 5. Проекции и склейка

Парсер `Dates` принимает обе формы ключа дня и оба вида номера дня (`date`, ключ-дата), извлекает `drinkType` и `drinkingPlace`. `source_priority`: 2 — новая схема (`users`, `anonymous_user`), 1 — сырой `{uid}` гостя, 0 — легаси `{email}`. При чтении дня побеждает строка с большим `source_priority`.

`email_index` даёт соответствие email ↔ uid и используется для склейки. Если uid неизвестен, логический пользователь остаётся легаси-пользователем с email.

### 6. Чтение только локально

- Список неактивных: SQL-агрегат по `logical_user` + `cached_day` (последний день, число дней, число отмеченных) → `InactiveUserDetector` без доступа к сети.
- Поиск: кандидаты из `logical_user`, дни одного пользователя читаются одним запросом; матчинг выносится в чистый `LostDataMatcher` (перенос текущей логики из `LostDataSearchService`), `maxReads` из поиска удаляется.
- Карточка пользователя: дни из `cached_day`.
- Неполный кэш: `CacheProgress.coveragePercent < 100` → предупреждение в результате поиска.

### 7. Write-through

Удаление: сначала удалённые шаги — поддерево `users/{uid}` или `anonymous_user/{uid}`, легаси `{email}`, поле email в реестре, `email_index`, `Avatars/{uid}`, `AvatarLarge/{uid}`, поле uid в `AvatarVersions`, Auth. Только после успеха всех критичных шагов локальные строки удаляются; при любой ошибке кэш не меняется и пользователь остаётся в списке для повтора.

Восстановление: `users/{uid}/data/Dates` + `{email}/Dates` с полным payload дня, реестр и `email_index`; затем upsert в кэш. Если uid неизвестен, пишется только легаси-путь с предупреждением.

Очистка реестра: поле email в реестре, затем удаление `cached_registry_user`.

### 8. UI

`ScanScreenState` получает `cachePercent`, `calendarsPercent`, `documentsDone`, `documentsTotal`, `documentsFailed`, `usersCount`, `dayRecordsCount`, `lastFullPassAt`, `passState`, `autoStopReason`, `isCacheResetDialogVisible`, `isRetryingFailed`. События: `OnContinueScan`, `OnCacheResetClick`, `OnCacheResetConfirm`, `OnCacheResetDismiss`, `OnRetryFailed`. `Reset All` становится сбросом кэша с диалогом; `Reset Counter` остаётся отдельным. Все строки — в `values/strings.xml` и `values-ru/strings.xml`, форматирование только `%N$s`/`%N$d`.

## Risks / Trade-offs

- [Полное зеркало дороже] → 8–10 чтений на зарегистрированного пользователя; при лимите 1000 это ~100–120 человек в день вместо 1000. Приоритет `Dates` даёт полезный результат уже после первой части прохода.
- [Размер базы] → аватары и снимки `legacySync` не сохраняются; обычные документы измеряются килобайтами, полное зеркало на десятки тысяч пользователей — десятки–сотни мегабайт.
- [Оценка стоимости листинга] → `listCollections`/`listDocuments` считаются метаданными, но фактическую тарификацию нужно проверить на реальном проекте, а не принимать на веру.
- [Строгий write-through] → при частичном удалении кэш не обновляется и пользователь остаётся в списке; повтор идемпотентен.
- [Кэш устаревает между проходами] → UI показывает дату последнего полного прохода; автоматического обновления нет.
- [Старые бэкапы] → читаются, но тип отметки не восстанавливают.

## Migration Plan

Старые `processed_collections.json`, `inactive_users.json`, `collections_cache.json` не читаются. При первом запуске новой версии кэш пуст, список неактивных пуст до первого прохода. Файлы можно удалить при сбросе кэша, отдельная миграция не нужна. Существующие бэкапы остаются в каталоге `backups` и читаются в прежнем формате.

## Open Questions

Нет.
