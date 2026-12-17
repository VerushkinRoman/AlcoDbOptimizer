# Tasks

## 1. Поиск uid по почте

- [x] 1.1 Добавить узкий контракт `UidLookupRepository` и реализацию поиска uid в `ScanRepositoryImpl`; проверить `./gradlew :composeApp:compileKotlinJvm`.
- [x] 1.2 Обновить `TestScanRepository` реализацией `findUidByEmail`; проверить компиляцию тестов.

## 2. Упрощённый диалог копирования

- [x] 2.1 Обновить состояние и события экрана сканирования полями почты, исходной коллекции, загрузки, ошибки и подтверждения; проверить компиляцию.
- [x] 2.2 Обновить `RemoteDocumentCopyCoordinator` для чтения источника, поиска uid и проверки цели; проверить unit/integration сборку.
- [x] 2.3 Обновить `ScanViewModel` обработку событий диалога и подтверждения перезаписи; проверить `./gradlew :composeApp:compileKotlinJvm`.
- [x] 2.4 Обновить `RemoteCopyDialog`: поля почты и исходной коллекции, загрузка, ошибка, подтверждение; проверить сборку JVM.

## 3. Ресурсы и проверки

- [x] 3.1 Добавить строки `remote_copy_email` и `remote_copy_source_collection` в оба локаля; проверить ресурсы.
- [x] 3.2 Запустить `./gradlew :composeApp:compileKotlinJvm`, `./gradlew detekt`, `./gradlew :androidApp:assembleDebug`; все команды проходят.

## Workflow follow-up

- Проверить диалог на телефоне: поиск uid по почте, пустая и непустая цель, подтверждение перезаписи.