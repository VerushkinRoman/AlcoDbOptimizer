# Tasks

## 1. Управление удалением и журнал в данных

- [x] 1.1 Добавить в `DeleteAllResult` флаг `stopped`, в `UserDeletionRepository` — `pauseDeletion`, `resumeDeletion`, `stopDeletion`, `getDeletionLog`.
- [x] 1.2 Добавить в `ScanStateStore` журнал удаления с ограничением длины и дублированием в консоль.
- [x] 1.3 В `UserDeletionService` реализовать паузу, продолжение и остановку цикла удаления; писать шаги удаления и ошибки в журнал.
- [x] 1.4 В `FirestoreDataSourceImpl` логировать путь и стек исключения при ошибках удаления и маппить причину в `QuotaExceeded` / `Unavailable` / `PermissionDenied` / `DeleteError`.

## 2. MVI и UI

- [x] 2.1 Добавить в `ScanScreenState` поля `isDeletionPaused`, `deletionLog`, `isDeletionLogDialogVisible`, в события — `OnDeletePause`, `OnDeleteResume`, `OnDeleteStop`, `OnDeletionLogClick`, `OnDeletionLogDismiss`, в действия — `ShowDeletionStopped`.
- [x] 2.2 В `DeletionCoordinator` и `ScanViewModel` обработать новые события и показывать сообщение об остановке удаления.
- [x] 2.3 В `DeletionProgressCard` добавить кнопки «Остановить», «Пауза» / «Продолжить» во время удаления и кнопку «Показать лог».
- [x] 2.4 Создать полноэкранный `DeletionLogDialog` с автоскроллом, кнопками управления, «Копировать всё» и выделением текста через `SelectionContainer`.
- [x] 2.5 Добавить строки в оба локаля и подключить диалог на экранах сканирования и действий.

## 3. Проверки

- [x] 3.1 Запустить `./gradlew :composeApp:compileKotlinJvm :composeApp:compileTestKotlinJvm detekt` — сборка и линт проходят.
- [x] 3.2 Обновить спецификацию `user-deletion` и проверить `openspec validate --all`.
