# Proposal

## Why

Проект AlcoDbOptimizer уже содержит набор экранов и диалогов сканирования, но их визуальный слой и правила разработки были несогласованы с другими проектами команды. Нужно привести дизайн-систему и `AGENTS.MD` к единому шаблону, чтобы экраны использовали общие компоненты и токены темы, а требования к отступам, контрасту и структуре UI были явно зафиксированы.

## What Changes

- Перенесены общие дизайн-токены и базовые компоненты из CalendarKMP/ProxyApp: `theme/Color.kt`, `theme/Theme.kt`, `base_components/*`, `AppTopBar`, `AppSectionTitle`.
- Переписаны экраны и диалоги `feature_scan/compose/*` под общие компоненты и токены темы.
- Добавлены строки `remote_copy_source`, `remote_copy_target`, `remote_copy_confirm_message` в оба локаля.
- Исправлен запуск Android-приложения: в `AndroidManifest.xml` добавлен `android:name="com.alcodb.optimizer.app.App"`.
- Обновлён `AGENTS.MD`: добавлены правила отступов через `MaterialTheme.spacing`, уточнения по декоративным состояниям, ошибкам в окнах, использованию общих компонентов и токенов темы, а также проверкам перед PR.

## Capabilities

### New Capabilities

- (none)

### Modified Capabilities

- (none)

## Impact

- Затронуты `composeApp/src/commonMain/.../common/compose/*`, `feature_scan/compose/*`, `androidApp/src/main/AndroidManifest.xml` и `AGENTS.MD`.
- Поведение приложения не меняется; изменения касаются визуального слоя, запуска Android-приложения и правил разработки.
- `skip_specs: true` установлен в `.openspec.yaml`, так как спецификации поведения не меняются.
