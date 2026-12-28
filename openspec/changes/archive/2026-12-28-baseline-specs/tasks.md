# Tasks

## 1. Анализ источников

- [x] 1.1 Сверить заметки `features/*.md` и реализацию в `app/src/main`; проверить, что расхождения зафиксированы для отчёта.
- [x] 1.2 Определить пять capabilities для реализованного поведения: `diary-storage`, `diary-entry`, `first-launch`, `navigation`, `design-system`.

## 2. Базовые спецификации OpenSpec

- [x] 2.1 Создать `openspec/changes/baseline-specs/proposal.md` со списком новых capabilities.
- [x] 2.2 Создать delta-спецификацию `specs/diary-storage/spec.md` и проверить её командой `openspec validate baseline-specs`.
- [x] 2.3 Создать delta-спецификацию `specs/diary-entry/spec.md` и проверить её командой `openspec validate baseline-specs`.
- [x] 2.4 Создать delta-спецификацию `specs/first-launch/spec.md` и проверить её командой `openspec validate baseline-specs`.
- [x] 2.5 Создать delta-спецификацию `specs/navigation/spec.md` и проверить её командой `openspec validate baseline-specs`.
- [x] 2.6 Создать delta-спецификацию `specs/design-system/spec.md` и проверить её командой `openspec validate baseline-specs`.
- [x] 2.7 Проверить изменение строгим валидатором `openspec validate baseline-specs --strict`.

## 3. Перенос в main-спецификации

- [x] 3.1 Архивировать изменение `baseline-specs` и убедиться, что файлы появились в `openspec/specs/`.
- [x] 3.2 Проверить все main-спецификации командой `openspec validate --specs --strict`.

## Workflow follow-up

- Отчёт о расхождениях между заметками и реализацией передать пользователю в чате.
