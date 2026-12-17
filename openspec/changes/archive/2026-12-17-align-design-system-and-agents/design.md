# Design

## Context

См. `proposal.md` — Why. Работа уже выполнена в коде и документации; это ретроспективная запись изменений.

## Goals / Non-Goals

**Goals:**
- Использовать общие компоненты `common/compose/base_components/` и `common/compose/components/` вместо прямых Material3-элементов.
- Использовать токены темы (`MaterialTheme.colorScheme`, `MaterialTheme.shapes`, `MaterialTheme.spacing`) вместо локальных стилей.
- Зафиксировать правила в `AGENTS.MD`.

**Non-Goals:**
- Изменение поведения приложения и спецификаций.
- Добавление новых функций.

## Decisions

- Общие компоненты вынесены в `common/compose/base_components/` (базовые) и `common/compose/components/` (составные).
- Отступы переведены на `MaterialTheme.spacing` с шкалой `xs/sm/md/lg/xxl`.
- `AGENTS.MD` расширен правилами отступов, контраста, ошибок в окнах и использования общих компонентов.

## Risks / Trade-offs

- [Риск] Неполный перенос компонентов в новых экранах → Митигация: чек-лист в `AGENTS.MD`.
- [Риск] Расхождение документации и кода → Митигация: проверка `openspec validate --all`.

## Migration Plan

Изменения уже применены; отдельный план развёртывания не требуется.

## Open Questions

Нет.
