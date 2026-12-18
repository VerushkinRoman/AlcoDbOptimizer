# Tasks

## 1. Модель и контракт бэкапа

- [x] 1.1 Добавить `DatabaseBackupInfo` и контракт `LocalDatabaseBackupRepository`; проверить компиляцию `./gradlew :composeApp:compileKotlinJvm`.
- [x] 1.2 Добавить пути БД и каталога бэкапов в `PlatformConfiguration` для Android и JVM; проверить сборку обоих таргетов.

## 2. Автоматический и ручной бэкап

- [x] 2.1 Реализовать `DatabaseBackupService` с `VACUUM INTO` и fallback-копированием файла; проверить тестом `DatabaseBackupServiceTest`.
- [x] 2.2 Реализовать троттлинг автоматического бэкапа раз в час и отдельные файлы `.auto.bak` / `.manual.bak`; проверить тестом `DatabaseBackupServiceTest`.
- [x] 2.3 Сохранять время и число записей ручного бэкапа в настройках; проверить, что после перезапуска метаданные читаются.

## 3. Обновление кэша при копировании

- [x] 3.1 В `RemoteDocumentCopyCoordinator` после успешной записи в Firebase сохранять документ в `ScanCacheRepository` и строить проекцию дней; проверить тестом `RemoteDocumentCopyCacheTest`.
- [x] 3.2 Не обновлять локальный кэш при ошибке записи в Firebase; проверить сценарий тестом.

## 4. Интеграция в экраны и ViewModel

- [x] 4.1 Вызывать автоматический бэкап при запуске и перед изменяющими операциями в `ScanViewModel` и `RestoreViewModel`; проверить, что при ошибке операция не выполняется.
- [x] 4.2 Добавить кнопку ручного бэкапа и отображение времени и числа записей в `RestoreScreen`; проверить отображение вручную.
- [x] 4.3 Добавить полноэкранный `DatabaseBackupOverlay` и поднять `RestoreViewModel` в `AppShell`; проверить, что оверлей перекрывает все вкладки и кнопки недоступны.
- [x] 4.4 Добавить строки ресурсов в `values/strings.xml` и `values-ru/strings.xml`; проверить отсутствие захардкоженных строк.

## 5. Проверки

- [x] 5.1 Запустить `./gradlew :composeApp:jvmTest` — все тесты проходят.
- [x] 5.2 Запустить `./gradlew detekt :androidApp:assembleDebug` — линт и Android-сборка проходят.
- [x] 5.3 Обновить OpenSpec-спеку `remote-document-copy` и добавить спеку `local-database-backup`; проверить `openspec validate --all`.
