# Tasks

## 1. Зависимости и схема базы

- [x] 1.1 Добавить в `gradle/libs.versions.toml` версию SQLDelight, плагин, драйверы `android-driver` и `sqlite-driver`; подключить плагин в `composeApp/build.gradle.kts` и настроить `sqldelight { databases { create("OptimizerDatabase") } }`.
- [x] 1.2 Создать `.sq`-файлы в `composeApp/src/commonMain/sqldelight/`: таблицы и запросы `scan_pass`, `scan_object`, `cached_document`, `cached_day`, `cached_registry_user`, `logical_user` с индексами из design.
- [x] 1.3 Создать `AppDatabase` и фабрику драйвера: `androidMain` — `AndroidSqliteDriver` с application `Context`, `jvmMain` — `JdbcSqliteDriver` по пути `getDataDir()`.
- [x] 1.4 Расширить `PlatformSDK.init(configuration, driver)`, создать драйвер в `androidApp/.../App.kt` и `composeApp/src/jvmMain/.../main.kt`, зарегистрировать `AppDatabase` как `bindSingleton` в `CommonDataModule`.

## 2. Источник кэша

- [x] 2.1 Объявить в `feature_scan/domain/repository/` узкие контракты `ScanCacheRepository`: зеркало документов, проекции, прогресс прохода, сброс кэша; добавить модели `CacheProgress`, `LogicalUser`, `CachedDay`.
- [x] 2.2 Создать `feature_scan/data/datasource/ScanCacheDataSource` и `ScanCacheDataSourceImpl` поверх сгенерированного `OptimizerDatabase`; все методы возвращают `Result`/`EmptyResult` с `ScanError`.
- [x] 2.3 Реализовать роль `CacheMirror`: upsert документа по пути, запись метаданных для тяжёлых документов, удаление поддерева и удаление по логическому пользователю, всё в транзакциях.
- [x] 2.4 Реализовать роль `CacheProjection`: парсер `Dates` для новой, легаси и сырой схем, `drinkType`/`drinkingPlace`/`source_priority`, проекция реестра, построение и склейка `logical_user` через `email_index`.
- [x] 2.5 Реализовать роль `CacheProgress`: открытие и закрытие прохода, статусы документов, подсчёт процентов (`done / total`), список `failed`, перевод `failed` в повторный раунд, сохранение `stop_reason`.
- [x] 2.6 Реализовать роль `CacheReset`, очищающую только локальные таблицы и не трогающую Firestore.

## 3. Firestore по путям

- [x] 3.1 Добавить в `FirestoreDocumentDataSource` методы адресации по полному пути: чтение документа, перечисление документов коллекции, перечисление подколлекций документа, удаление документа и рекурсивное удаление поддерева.
- [x] 3.2 Реализовать методы в `FirestoreDataSourceImpl` через `firestore.document(path)`/`firestore.collection(path)`, сохранив защиту служебных корней и счётчик чтений только на чтении payload.
- [x] 3.3 Оставить старые методы `getDocument`/`deleteCollectionRecursive` как обёртки над path-based API, чтобы существующие роли не сломались.

## 4. Манифест и загрузка

- [x] 4.1 Создать `ManifestBuilder`: рекурсивный обход структуры без чтения payload, запись `scan_object` с приоритетом, сохранение манифеста между запусками.
- [x] 4.2 Создать `DocumentLoader`: выбор `pending` по приоритету, три попытки с паузами, классификация ошибок, порог пяти пропусков подряд, немедленная остановка на квоте/доступности/правах.
- [x] 4.3 Переписать `ScanRunner` на конвейер «манифест → загрузка»: лимит считается по документным чтениям, манифест не тратит лимит, остановка сохраняет проход, повторный запуск продолжает с того же места.
- [x] 4.4 Удалить зависимость сканирования от `CollectionsProvider` и `ScanStateStore` для прогресса и списка неактивных; оставить `ScanStateStore` только там, где он ещё нужен бэкапам, либо заменить его чтением из кэша.
- [x] 4.5 Перевести `LocalStorageDataSource` на хранение только дневного счётчика и даты прохода; JSON-файлы прогресса, кэша коллекций и списка неактивных больше не читать и не писать.

## 5. Локальное чтение

- [x] 5.1 Перевести `InactiveUserDetector` и список неактивных на агрегат из `cached_day` + `logical_user`, сохранив пороги 183/730 дней и правило пустого календаря.
- [x] 5.2 Вынести матчинг критериев в чистый `LostDataMatcher` без Firestore и перевести `LostDataSearchService` на выборку дней из кэша.
- [x] 5.3 Убрать `maxReads` из контракта поиска, координатора `LostSearchCoordinator` и диалога поиска; результат дополнить покрытием кэша и признаком неполного кэша.
- [x] 5.4 Перевести карточку пользователя и список дат на чтение из `cached_day`.

## 6. Write-through

- [x] 6.1 Переписать `UserDeletionService` на полный след пользователя: поддерево `users/{uid}` или `anonymous_user/{uid}`, легаси `{email}`, поле email в реестре, `email_index`, `Avatars/{uid}`, `AvatarLarge/{uid}`, поле uid в `AvatarVersions`, Auth; проверка защиты корней перед каждым шагом.
- [x] 6.2 Обновлять кэш только после успеха всех удалённых шагов и возвращать ошибку без изменения кэша при частичном сбое.
- [x] 6.3 Перевести `BackupService` на полный снимок документов пользователя из кэша и научить восстановление писать `users/{uid}/data/...` и `{email}/...` с `drinkType` и `drinkingPlace`.
- [x] 6.4 При восстановлении обновлять реестр, `email_index` при известном uid и локальный кэш; при неизвестном uid писать только легаси-путь с предупреждением.
- [x] 6.5 Перевести удаление записи реестра на write-through с `cached_registry_user`; операции `Actualize` и `Auth check` не менять.

## 7. Состояние и UI

- [x] 7.1 Дополнить `ScanScreenState` полями прогресса кэша, пропусков, даты полного прохода, состояния прохода и флага диалога сброса.
- [x] 7.2 Добавить события `OnContinueScan`, `OnCacheResetClick`, `OnCacheResetConfirm`, `OnCacheResetDismiss`, `OnRetryFailed` и действия для сообщений об автоматической остановке и завершении с ошибками.
- [x] 7.3 Переписать карточку прогресса в `ScanScreenContent`: проценты календарей и полного кэша, документы, пользователи, записи дней, чтения, незагруженные документы, дата последнего полного прохода.
- [x] 7.4 Создать stateless-диалог сброса кэша в `feature_scan/compose/dialogs/` и подключить его в `ScanScreen` по флагу состояния.
- [x] 7.5 Развести `Reset Counter` и `Reset All`: первый сбрасывает только дневной счётчик, второй открывает диалог сброса кэша.
- [x] 7.6 Добавить новые строки в `composeResources/values/strings.xml` и `values-ru/strings.xml`, использовать только `%N$s`/`%N$d` и импортировать сгенерированные ресурсы.
- [x] 7.7 Обновить `ScanViewModel` и координаторы: продолжение после остановки, повтор пропущенных, сброс кэша, отображение покрытия в результатах поиска.

## 8. DI

- [x] 8.1 Зарегистрировать `ScanCacheDataSource`, роли кэша и `ManifestBuilder`/`DocumentLoader` в `scanDataModule`.
- [x] 8.2 Проверить порядок импорта модулей в `PlatformSDK` и отсутствие `Inject.instance()` в compose-коде.

## 9. Тесты

- [x] 9.1 `ManifestBuilderTest`: вложенные подколлекции попадают в манифест, payload не читается, приоритеты назначены верно.
- [x] 9.2 `DocumentLoaderTest`: три попытки и пропуск, процент без пропусков, повторный раунд, остановка на пяти пропусках подряд, немедленная остановка на квоте и правах.
- [x] 9.3 `CacheProjectionTest`: дни из новой, легаси и сырой схем, приоритет новой схемы при конфликте, склейка в одного логического пользователя.
- [x] 9.4 `InactiveUserFromCacheTest`: пороги 183/730, пустой календарь, отсутствие `drinkType`.
- [x] 9.5 `LostDataMatcherTest`: перенос текущих критериев, поиск не расходует чтения, неполный кэш помечает результат.
- [x] 9.6 `UserDeletionCacheTest`: полный след удаляется, служебные корни не трогаются, при ошибке кэш не меняется, повтор идемпотентен.
- [x] 9.7 `BackupRestoreCacheTest`: бэкап хранит `drinkType` и `drinkingPlace`, восстановление пишет оба пути и обновляет кэш, старый бэкап восстанавливает только даты.
- [x] 9.8 `CacheResetTest`: сброс очищает только локальные таблицы, `Reset Counter` кэш не трогает.

## 10. Проверки

- [x] 10.1 `./gradlew build`
- [x] 10.2 `./gradlew :androidApp:assembleDebug`
- [x] 10.3 `./gradlew :composeApp:compileKotlinJvm`
- [x] 10.4 `./gradlew detekt`
- [x] 10.5 `./gradlew tasks --all`
- [x] 10.6 `openspec validate --all`
