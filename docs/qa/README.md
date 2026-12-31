# QA: регресс Sugar Diary

Ручные тест-кейсы для регресса приложения в эмуляторе Android.

## Разделы

- [smoke/cases.md](smoke/cases.md) — базовые smoke-проверки (`QA-SMOKE-*`).
- [entry-form/cases.md](entry-form/cases.md) — создание, валидация и редактирование записи (`QA-ENTRY-*`).
- [records-list/cases.md](records-list/cases.md) — список записей, пагинация, отмена и поповер полей (`QA-RECORDS-*`).
- [first-launch/cases.md](first-launch/cases.md) — первый запуск и выбор языка (`QA-FL-*`).
- [settings/cases.md](settings/cases.md) — настройки, язык, часовой пояс, экспорт, «О приложении» и «Сообщить об ошибке» (`QA-SET-*`).
- [ui-accessibility/cases.md](ui-accessibility/cases.md) — темы, локализация, доступность, клавиатура и системные состояния (`QA-UI-*`).

## Формат кейса

- `ID` — уникальный идентификатор для ссылок из багрепортов.
- `Действие` — шаги и входные данные.
- `Ожидаемый результат` — проверяемое поведение.
- [autotests.md](autotests.md) — автотесты, команды запуска и статусы QA-ID.
