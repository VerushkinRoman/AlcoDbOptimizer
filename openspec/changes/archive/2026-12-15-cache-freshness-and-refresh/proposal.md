# Proposal

## Why

Локальный кэш после первого полного прохода перестаёт обновляться: календарные документы, уже помеченные `done`, не читаются повторно. Сверка манифеста находит только добавленные и удалённые ID, но не изменение содержимого существующих календарей. Из-за этого поиск, список неактивных и статистика могут работать по устаревшим календарям. Полное зеркало удалённой базы не требуется: кэш хранит только календари пользователей.

Пользователю нужен кэш, который остаётся актуальным: либо постепенное обновление части базы в рамках дневного лимита чтений, либо полное обновление по явному запросу.

## What Changes

- Добавить режим инкрементального обновления кэша: каждый проход помечает часть уже загруженных календарей как ожидающие повторного чтения, начиная с самых старых.
- Добавить режим полного обновления по запросу пользователя: все календарные документы манифеста помечаются ожидающими, а кэш обновляется без полного сброса.
- Повторное чтение календаря обновляет `cached_document` и проекцию `cached_day`, не создавая дублей. Служебные и тяжёлые документы не кэшируются.
- Сохранить дневной лимит чтений, паузу, остановку и возобновление для режима обновления.
- Показывать в интерфейсе, что проход обновляет уже существующий кэш, а не только наполняет его впервые.
- Не менять удалённую базу при обновлении кэша.
- Удаление и восстановление пользователя продолжают работать со всеми документами пользователя в удалённой базе, но обновляют кэш только для календарей.

## Capabilities

### New Capabilities

- (нет)

### Modified Capabilities

- `local-cache`: добавить требования к инкрементальному и полному обновлению уже загруженных документов, повторному чтению без дублей и сохранению актуальности кэша.

## Impact

- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ScanRunner.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/DocumentLoader.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ManifestBuilder.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/datasource/ScanCacheDataSourceImpl.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ScanCacheRepositoryImpl.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/presentation/...`
- `composeApp/src/commonMain/composeResources/values/strings.xml`
- `composeApp/src/commonMain/composeResources/values-ru/strings.xml`
