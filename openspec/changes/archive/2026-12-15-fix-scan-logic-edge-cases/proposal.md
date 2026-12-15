# Proposal

## Why

Аудит логики сканирования, кэша, удаления, восстановления и поиска показал, что часть сценариев может давать дубли пользователей, потерю данных при сверке, неполные бэкапы и рассинхронизацию прогресса. Нужно уточнить требования и закрыть эти edge cases до дальнейшей доработки.

## What Changes

- Уточнить слияние legacy- и новой схем в одного логического пользователя и разрешение конфликтов дней по приоритету схемы.
- Уточнить безопасность сверки кэша и очистку связанных `logical_user`/`cached_registry_user` при удалении поддеревьев.
- Уточнить, что `Delete All` создаёт полные бэкапы, а частичные сбои удаления сохраняют согласованность и возможность повтора.
- Уточнить, что остановка и пауза не завершают проход и не теряют счётчики, а прогресс использует согласованные счётчики.
- Уточнить, что очистка реестра и Auth не считает пользователей новых схем осиротевшими.
- Уточнить, что восстановление обновляет кэш для всех восстановленных документов, включая легаси-путь.
- Уточнить, что поиск использует приоритет схемы при дублях дней и корректно обрабатывает большие значения epoch days.

## Capabilities

### New Capabilities

- (нет)

### Modified Capabilities

- `local-cache`: слияние схем, приоритет дней, очистка связанных данных, безопасная сверка и согласованные счётчики.
- `user-deletion`: полные бэкапы при `Delete All`, согласованность при частичных сбоях.
- `inactive-user-scan`: безопасная остановка/пауза и согласованность прогресса.
- `lost-data-search`: приоритет схемы и корректное преобразование дат.
- `orphan-cleanup`: учёт коллекций новых схем.
- `backup-restore`: полное обновление кэша при восстановлении.

## Impact

- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/CacheProjection.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/InactiveUserReader.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/LostDataSearchService.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/UserDeletionService.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/datasource/ScanCacheDataSourceImpl.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/RegistryCleanupService.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/AuthCleanupService.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ScanRunner.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ScanRepositoryImpl.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/BackupService.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/ManifestBuilder.kt`
- `composeApp/src/commonMain/kotlin/com/alcodb/optimizer/feature_scan/data/repository/LostDataMatcher.kt`
