# Proposal

## Why

Недавно добавленная сверка локального кэша с Firestore при новом проходе закрывает удалённые данные, но в ней есть edge-кейсы: пустой или ошибочный ответ Firestore может привести к потере кэша, удаление поддерева не очищает связанные логические пользователи и записи реестра, а частичные сбои оставляют кэш несогласованным. Удаление пользователей и дневной проход тоже имеют риски рассинхронизации.

## What Changes

- Уточнить требования к сверке манифеста: не удалять кэш при пустом или ошибочном ответе удалённой базы, удалять связанные проекции и логических пользователей при удалении поддерева, обрабатывать частичные сбои.
- Уточнить требования к удалению пользователя: согласованное обновление состояния и кэша, повторяемость при частичных ошибках.
- Уточнить требования к проходу: новые проходы и сверка не должны ломать прогресс и счётчики при остановке или смене дня.

## Capabilities

### New Capabilities

- (нет)

### Modified Capabilities

- `local-cache`: уточнение безопасности сверки кэша с удалённой базой и очистки связанных данных.
- `user-deletion`: уточнение согласованности удаления пользователя и кэша при частичных сбоях.

## Impact

- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ManifestBuilder.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ScanRunner.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/UserDeletionService.kt`
- `composeApp/src/commonMain/sqldelight/com/alcodb/optimizer/db/*.sq`
- `openspec/specs/local-cache/spec.md`
- `openspec/specs/user-deletion/spec.md`
