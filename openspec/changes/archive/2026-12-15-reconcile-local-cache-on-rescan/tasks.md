## 1. База данных и интерфейсы

- [x] 1.1 Добавить SQL-запрос `resetCollectionsToPending` в `ScanObject.sq`.
- [x] 1.2 Добавить метод `resetCollectionsToPending()` в `ManifestCacheDataSource` и реализацию.
- [x] 1.3 Добавить метод `allObjectPaths()` и `resetCollectionsToPending()` в `CacheManifestRepository`.
- [x] 1.4 Добавить делегирование в `ScanCacheRepositoryImpl`.

## 2. Манифест и проход

- [x] 2.1 В `ScanRunner.startScanLocked` переводить коллекции в `pending` при новом проходе.
- [x] 2.2 В `ManifestBuilder.walk` удалять устаревшие корневые коллекции.
- [x] 2.3 В `ManifestBuilder.processCollection` удалять устаревшие документы и подколлекции.
- [x] 2.4 Обновить тестовые дубли `TestScanCache`.

## 3. Проверки

- [x] 3.1 Компиляция JVM.
- [x] 3.2 Detekt.
- [x] 3.3 Тесты `CachePassControlTest`.
