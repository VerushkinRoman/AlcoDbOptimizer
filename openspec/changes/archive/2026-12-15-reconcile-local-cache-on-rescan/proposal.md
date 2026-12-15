# Proposal

## Why

После полного прохода кэш считается завершённым, но при следующем запуске сканирования локальный кэш оставался неизменным: удалённые в Firestore документы не удалялись, а новые добавлялись только при сбросе кэша. Нужно, чтобы новый проход сверял локальный кэш с Firestore и удалял лишнее, добавляя новое, без полного сброса кэша.

## What Changes

- При открытии нового прохода коллекции манифеста переводятся в состояние `pending`, поэтому структура перечитывается, а уже загруженные документы остаются в кэше.
- Фаза манифеста сверяет корневые коллекции, документы и подколлекции с Firestore и удаляет из локального кэша объекты и связанные данные, которых больше нет в удалённой базе.
- Новые объекты добавляются в манифест и загружаются в обычном порядке.
- Локальный кэш не сбрасывается при новом проходе; сброс остаётся отдельным действием.

## Capabilities

### New Capabilities

- (нет)

### Modified Capabilities

- `local-cache`: фаза манифеста теперь сверяет локальный кэш с удалённой базой и удаляет устаревшие объекты, документы, проекции и поддеревья при новом проходе.

## Impact

- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ManifestBuilder.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ScanRunner.kt`
- `composeApp/src/commonMain/sqldelight/.../ScanObject.sq`
- `composeApp/src/commonMain/kotlin/.../ManifestCacheDataSource.kt`, `ScanCacheDataSourceImpl.kt`
- `composeApp/src/commonMain/kotlin/.../CacheManifestRepository.kt`, `ScanCacheRepositoryImpl.kt`
- `composeApp/src/commonTest/.../TestDoubles.kt`
- Спека `openspec/specs/local-cache/spec.md`
