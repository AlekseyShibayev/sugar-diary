# Proposal

## Why

С экрана «Записи» из шторки «Новая запись» нужен быстрый вход в форму со всеми четырьмя блоками — пункт «Полная запись» / «Full entry». Сейчас шторка предлагает только четыре блока, а макеты 22–23 и спецификации описывают четыре пункта. Нужно зафиксировать пятый пункт последним и поведение формы без ряда действий; схема данных не меняется.

## What Changes

- Обновить требование `records-list` о шторке «Новая запись»: пять доступных пунктов в порядке «Сахар», «Еда», «Инсулин», «Комментарий», «Полная запись»; «Полная запись» — последним.
- Выбор «Полной записи» открывает форму «Новая» со всеми четырьмя блоками и без ряда «＋ Добавить ещё» / «Добавить всё».
- Уточнить, что в шторке «Добавить в запись» внутри формы пункта «Полная запись» нет.
- Обновить макеты 22–23, `decision.md`, `registry.md`, галерею и реализацию шторки и экрана «Записи».
- Схема данных не меняется.

## Capabilities

### New Capabilities

Нет.

### Modified Capabilities

- `records-list`: шторка «Новая запись» из списка — пятый пункт «Полная запись» и его поведение.
- `entry-form`: точка входа «Полная запись» и отсутствие пункта «Полная запись» в шторке «Добавить в запись».
- `design-system`: пять доступных опций в шторке «Новая запись» и отсутствие «Полной записи» в «Добавить в запись».

## Impact

- `openspec/specs/records-list/spec.md`, `openspec/specs/entry-form/spec.md`, `openspec/specs/design-system/spec.md`.
- Макеты `docs/mockups/screens/records/22-records-add-sheet-list.png` и `23-records-add-sheet-empty.png`, `docs/mockups/proposals/records-add-sheet/decision.md`, `docs/mockups/registry.md`, `docs/mockups/gallery.html`.
- `bottom_sheet_add_indicator.xml`, `AddIndicatorSheet`, `RecordsActivity`, `EntryActivity` (режим новой записи со всеми блоками), строки RU/EN, тесты и QA-кейсы `docs/qa/records-list/cases.md` и `docs/qa/entry-form/cases.md`.
- Схема данных БД не меняется.
