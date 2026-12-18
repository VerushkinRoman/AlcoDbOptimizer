# Design

## Context

Спеки отстают от кода после серии доработок. Изменения затрагивают дефолтный лимит чтений и логику проверки Auth-пользователей перед удалением.

## Goals / Non-Goals

- Синхронизировать спеки `inactive-user-scan` и `orphan-cleanup` с фактическим кодом.
- Не менять реализацию; только документация.

## Decisions

- Дефолтный лимит вынесен в константу `DEFAULT_MAX_READS = 10000` в `ScanSessionRepository.kt`; все места используют её.
- Живая проверка Auth выполняется через `getRegistryUserData` и `readNewSchemeIdentifiers` на Firestore, а не через кэш; при появлении данных возвращается `ScanError.UserNoLongerOrphaned`.

## Risks / Trade-offs

- Спеки описывают поведение; реализация уже соответствует.

## Migration Plan

Не требуется (только документация).

## Open Questions

Нет.