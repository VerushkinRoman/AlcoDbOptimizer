# Tasks

## 1. Спецификация и дизайн

- [x] 1.1 Обновить спецификацию `local-database-backup` для отображения записей авто-бэкапа, восстановления базы и сохранения в Downloads
- [x] 1.2 Добавить дизайн-описание восстановления и сохранения бэкапа

## 2. Восстановление базы из бэкапа

- [x] 2.1 Реализовать `restoreBackup(type, syncToFirebase)` в `DatabaseBackupService` и контракте репозитория
- [x] 2.2 Добавить диалог выбора бэкапа и подтверждения восстановления
- [x] 2.3 Добавить переключатель синхронизации с Firebase по умолчанию выключенный

## 3. Сохранение бэкапа в Downloads

- [x] 3.1 Реализовать `saveBackupToDownloads()` и событие `OnSaveBackupToDownloadsClick`
- [x] 3.2 Добавить кнопку «Сохранить бэкап» и снэкбар об успехе
- [x] 3.3 Блокировать кнопку сохранения на время операции

## 4. Проверка

- [x] 4.1 Проверить сборку `:composeApp:compileKotlinJvm`, тесты `:composeApp:jvmTest` и `detekt`

## Workflow follow-up

- Archive the change after review requirements are satisfied.
- Verify the archived result.