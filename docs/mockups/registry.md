# Реестр согласованных макетов

Единый список макетов приложения. Статус каждого макета фиксируется здесь.

Это единственный источник статусов макетов. При добавлении, изменении или удалении макета обязательно обновить этот файл: ссылку, описание и статус.

Общая галерея всех макетов: [gallery.html](gallery.html). Она собирается из этого реестра командой `python3 docs/mockups/build_gallery.py` — после правки реестра пересоберите галерею.

Все согласованные макеты — на русском языке и в светлой теме. Макеты для английского языка и тёмной темы не создаются и не запрашиваются: перевод на английский (RU/EN) и тёмная тема обязательны при реализации по `docs/design-system.md` и ресурсам проекта.

## Иконка приложения

| Макет | Описание | Согласовано |
|---|---|---|
| [01-app-icon.svg](icon/01-app-icon.svg) | Иконка приложения: открытый дневник с каплей на бирюзовом фоне (вариант d1-01, победитель голосования) | Да |

## Первый вход

| Макет | Описание | Согласовано |
|---|---|---|
| [01-first-launch.png](screens/first-launch/01-first-launch.png) | Выбор языка при первом запуске | Да |

## Главный экран

| Макет | Описание | Согласовано |
|---|---|---|
| [02-main.png](screens/main/02-main.png) | Главный экран | Да |

## Записи

| Макет | Описание | Согласовано |
|---|---|---|
| [04-records-empty.png](screens/records/04-records-empty.png) | Пустое состояние списка записей | Да |
| [12-records-fields-popover.png](screens/records/12-records-fields-popover.png) | Поповер «Поля в списке» | Да |
| [22-records-add-sheet-list.png](screens/records/22-records-add-sheet-list.png) | Шторка «Новая запись»: «+» в непустом списке | Да |
| [23-records-add-sheet-empty.png](screens/records/23-records-add-sheet-empty.png) | Шторка «Новая запись»: «Добавить запись» в пустом списке | Да |

## Отображение записей

Плитки показателей во всех макетах раздела — компактные, одного размера, как на `20-record-undo-delete.png`.

| Макет | Описание | Согласовано |
|---|---|---|
| [13-records-list.png](screens/records/13-records-list.png) | Список записей | Да |
| [20-record-undo-delete.png](screens/records/20-record-undo-delete.png) | Удаление записи: сообщение «Запись удалена» с кнопкой «Отменить» | Да |
| [21-record-undo-edit.png](screens/records/21-record-undo-edit.png) | Изменение записи: сообщение «Запись изменена» с кнопкой «Отменить» | Да |
| [16-records-comment-collapsed.png](screens/records/16-records-comment-collapsed.png) | Длинный комментарий в карточке свёрнут (2 строки с «…») | Да |
| [17-records-comment-expanded.png](screens/records/17-records-comment-expanded.png) | Длинный комментарий раскрыт, кнопка «Свернуть» | Да |

## Форма записи

| Макет | Описание | Согласовано |
|---|---|---|
| [05-entry-start.png](screens/entry-form/05-entry-start.png) | Новая запись, старт с сахара | Да |
| [06-entry-all-four.png](screens/entry-form/06-entry-all-four.png) | Новая запись, все четыре блока | Да |
| [07-entry-sheet.png](screens/entry-form/07-entry-sheet.png) | Шторка «Добавить в запись» | Да |
| [09-entry-from-comment.png](screens/entry-form/09-entry-from-comment.png) | Новая запись из «Комментария» | Да |
| [15-entry-errors.png](screens/entry-form/15-entry-errors.png) | Ошибки валидации формы (RU) | Да |
| [20-discard-confirm.png](screens/entry-form/20-discard-confirm.png) | Закрытие формы с несохранёнными изменениями: диалог «Закрыть без сохранения?» с чекбоксом «Не спрашивать снова» (выбран вариант 04) | Да |

## Редактирование записи

| Макет | Описание | Согласовано |
|---|---|---|
| [22-remove-indicator.png](screens/entry-form/22-remove-indicator.png) | Удаление показателя корзиной справа от строки ввода (выбран вариант 01) | Да |
| [23-edit-add-field.png](screens/entry-form/23-edit-add-field.png) | «Ещё показатель» и «Добавить всё» для добавления отсутствующих блоков (выбран вариант 2) | Да |
| [24-edit-add-field-sheet.png](screens/entry-form/24-edit-add-field-sheet.png) | Шторка «Добавить в запись» с пометкой «Уже добавлено» у присутствующих блоков | Да |

## Настройки

| Макет | Описание | Согласовано |
|---|---|---|
| [10-settings.svg](screens/settings/10-settings.svg) | Экран «Настройки» (с разделом «Редактирование записи», строками «Скачать» и «Загрузить» в «Данных» и строкой «Сообщить об ошибке» в «О приложении») | Да |
| [11-settings-language.svg](screens/settings/11-settings-language.svg) | Выбор языка в настройках (в фоне разделы «Редактирование записи», «Данные» со строками «Скачать» и «Загрузить» и «О приложении» со строкой «Сообщить об ошибке») | Да |
| [14-timezone.png](screens/settings/14-timezone.png) | Выбор часового пояса | Да |
| [21-settings-discard.png](screens/entry-form/21-settings-discard.png) | Настройки: раздел «Редактирование записи» с выключенным переключателем «Подтверждать закрытие» после галочки «Не спрашивать снова» (выбран вариант 04) | Да |

## Сообщить об ошибке

| Макет | Описание | Согласовано |
|---|---|---|
| [15-report-bug-empty.svg](screens/settings/15-report-bug-empty.svg) | Диалог «Сообщить об ошибке»: пустое поле, «Отправить» неактивна (выбран вариант 03) | Да |
| [16-report-bug-filled.svg](screens/settings/16-report-bug-filled.svg) | Диалог «Сообщить об ошибке»: заполненное поле в фокусе, «Отправить» активна | Да |
