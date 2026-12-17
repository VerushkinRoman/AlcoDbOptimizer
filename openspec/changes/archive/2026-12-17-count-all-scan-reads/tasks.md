# Tasks

## 1. Общий счётчик чтений

- [x] 1.1 Создать `ScanReadCounter` с хранением `readsUsed`, проверкой лимита и callback сохранения; проверить компиляцию.
- [x] 1.2 Подключить общий счётчик в `ScanRunner` и обновлять им `localStorage`, кэш прохода и `state.progress.readsUsed`.

## 2. Учёт чтений в манифесте

- [x] 2.1 Учитывать чтение перед каждым `listCollections`, `listDocumentsByPath` и `listSubcollections` в `ManifestBuilder`.
- [x] 2.2 Добавить исход `WalkOutcome.LimitReached` и остановку обхода без отметки незавершённой коллекции и без `markManifestReady`.
- [x] 2.3 Обработать лимит в фазе манифеста в `ScanRunner`: завершить проход `Stopped` с причиной `DailyLimit`, сохранить прогресс и вернуть `DailyLimitReached`.

## 3. Учёт чтений при загрузке

- [x] 3.1 Перевести `DocumentLoader` на общий `ScanReadCounter` и считать каждую попытку чтения документа.
- [x] 3.2 Не допускать превышение `maxReads` при повторных попытках чтения.
- [x] 3.3 Увеличивать внутренний счётчик чтений `FirestoreDataSourceImpl` при перечислении коллекций, документов и подколлекций.

## 4. Тесты и проверки

- [x] 4.1 Добавить тест на учёт всех чтений манифеста и остановку по лимиту.
- [x] 4.2 Добавить тест на соблюдение лимита при повторных попытках загрузки.
- [x] 4.3 Запустить `./gradlew :composeApp:jvmTest --tests "*ManifestBuilderTest" --tests "*DocumentLoaderTest" --tests "*ScanRunnerTest"`.
- [x] 4.4 Запустить `openspec validate --all`.
