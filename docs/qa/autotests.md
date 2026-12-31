# Автотесты QA Sugar Diary

Инструментальные автотесты Android лежат в `app/src/androidTest/java/ru/sugardiary/app/qa/`.
Они запускаются через AndroidX Test Orchestrator с очисткой данных приложения перед каждым тестом
(`clearPackageData: true`) и отключёнными системными анимациями (`animationsDisabled = true`).
Скриншоты при падении сохраняются только в `/tmp/opencode/qa-screenshots/`.

## Команды запуска

Подготовка эмулятора:

```bash
export ANDROID_HOME=/home/user/Android/Sdk
export PATH=$PATH:$ANDROID_HOME/platform-tools
adb devices
adb shell getprop sys.boot_completed
```

Все JVM-тесты (включая `TimeZoneCatalogTest`):

```bash
./gradlew test
```

Все инструментальные тесты (QA + `SettingsBackupTest`, `TimeZoneSheetTest`, `ReportBugTest`):

```bash
./gradlew connectedDebugAndroidTest
```

Отдельный раздел QA:

```bash
# Первый запуск
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=ru.sugardiary.app.qa.FirstLaunchTest
# Форма записи
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=ru.sugardiary.app.qa.EntryFormTest
# Список записей
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=ru.sugardiary.app.qa.RecordsListTest
# Настройки
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=ru.sugardiary.app.qa.SettingsTest
# Smoke
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=ru.sugardiary.app.qa.SmokeTest
# UI, темы и доступность
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=ru.sugardiary.app.qa.UiAccessibilityTest
```

Один тест или группа методов:

```bash
./gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=ru.sugardiary.app.qa.SmokeTest#qa_smoke_10_darkLightScreensAndPersistenceAfterRestart"
```

## Статусы

- **AUTOMATED** — кейс автоматизирован, тест проходит.
- **PARTIAL** — часть проверок автоматизирована, часть требует TalkBack/визуальной/ручной проверки.
- **BLOCKED** — автоматизировать в текущем окружении нельзя; указана причина и альтернативное покрытие.
- **BUG** — тест выявляет баг приложения; тест помечен `@Ignore`, чтобы не ломать сборку.

Итого: 89 QA-кейсов; 89 методов `@QaCase` (88 выполняется + 1 `@Ignore`), все кейсы имеют автотест.
Все AUTOMATED-тесты проходят на эмуляторе `sugardiary` (Android 16, 720×1280, density 320).

## Соответствие QA-ID → автотест

| QA-ID | Автотест | Статус | Комментарий |
| --- | --- | --- | --- |
| QA-FL-01 | `FirstLaunchTest#qa_fl_01_backOnLanguagePickerClosesAndShowsPickerAgain` | AUTOMATED |  |
| QA-FL-02 | `FirstLaunchTest#qa_fl_02_freshDataShowsLanguagePickerNotMain` | AUTOMATED |  |
| QA-FL-03 | `FirstLaunchTest#qa_fl_03_backFromMainDoesNotReturnToLanguagePicker` | AUTOMATED |  |
| QA-FL-04 | `FirstLaunchTest#qa_fl_04_selectingAlreadySelectedLanguageAndBackKeepsLanguage` | AUTOMATED |  |
| QA-ENTRY-01 | `EntryFormTest#qa_entry_01_comment_counterAndLimit500CodePoints` | AUTOMATED |  |
| QA-ENTRY-02 | `EntryFormTest#qa_entry_02_whitespaceOnlyCommentAndSaveWithoutComment` | AUTOMATED |  |
| QA-ENTRY-03 | `EntryFormTest#qa_entry_03_fourErrorsAtOnceDoNotCloseForm` | AUTOMATED |  |
| QA-ENTRY-04 | `EntryFormTest#qa_entry_04_fixingOnlySugarClearsOnlySugarError` | AUTOMATED |  |
| QA-ENTRY-05 | `EntryFormTest#qa_entry_05_invalidNumberFormatsBlockSaving` | AUTOMATED |  |
| QA-ENTRY-06 | `EntryFormTest#qa_entry_06_onlyShortThenOnlyLongInsulin` | AUTOMATED |  |
| QA-ENTRY-07 | `EntryFormTest#qa_entry_07_addAllShowsFourBlocksHidesActionsAndSavesOnlySugar` | AUTOMATED |  |
| QA-ENTRY-08 | `EntryFormTest#qa_entry_08_sheetShowsAlreadyAddedSugarDisabled` | AUTOMATED |  |
| QA-ENTRY-09 | `EntryFormTest#qa_entry_09_sheetAddsFoodKeepsSugarAndHasNoCancel` | AUTOMATED |  |
| QA-ENTRY-10 | `EntryFormTest#qa_entry_10_clearingCommentOnlyDisablesSaveWithoutError` | AUTOMATED |  |
| QA-ENTRY-11 | `EntryFormTest#qa_entry_11_clearingSugarStoresNullAndKeepsFood` | AUTOMATED |  |
| QA-ENTRY-12 | `EntryFormTest#qa_entry_12_removedFoodRestoredAfterDiscardAndReopen` | AUTOMATED |  |
| QA-ENTRY-13 | `EntryFormTest#qa_entry_13_openTimeAndCancelKeepsTimestamp` | AUTOMATED |  |
| QA-ENTRY-14 | `EntryFormTest#qa_entry_14_dateBefore1970CannotBeSelected` | AUTOMATED |  |
| QA-ENTRY-15 | `EntryFormTest#qa_entry_15_emptyAddedBlockTriggersDiscardDialogAndCancelKeepsIt` | AUTOMATED |  |
| QA-ENTRY-16 | `EntryFormTest#qa_entry_16_deleteThenCancelKeepsRecord` | AUTOMATED |  |
| QA-ENTRY-17 | `EntryFormTest#qa_entry_17_rotateKeepsOrientationValuesAndErrors` | AUTOMATED |  |
| QA-ENTRY-18 | `EntryFormTest#qa_entry_18_deleteAndImmediateRestartLeavesNoUndo` | AUTOMATED |  |
| QA-RECORDS-01 | `RecordsListTest#qa_records_01_sameTimeOrderedByLowerIdFirst` | AUTOMATED |  |
| QA-RECORDS-02 | `RecordsListTest#qa_records_02_51RecordsFirst50ThenLastPageWithoutDuplicates` | AUTOMATED |  |
| QA-RECORDS-03 | `RecordsListTest#qa_records_03_exactly50DoesNotRequestNextPage` | AUTOMATED |  |
| QA-RECORDS-04 | `RecordsListTest#qa_records_04_sameTimeGroupAcrossPageBoundaryKeepsIdOrder` | AUTOMATED |  |
| QA-RECORDS-05 | `RecordsListTest#qa_records_05_editOnSecondPageReloadsFirstPageAndResetsCursor` | AUTOMATED |  |
| QA-RECORDS-06 | `RecordsListTest#qa_records_06_deleteOneOfSameTimePairKeepsOther` | AUTOMATED |  |
| QA-RECORDS-07 | `RecordsListTest#qa_records_07_undoDeleteRestoresSameIdAndPlaceAmongSameTime` | AUTOMATED |  |
| QA-RECORDS-08 | `RecordsListTest#qa_records_08_changeTimeToEarlierMovesCardAndUndoRestores` | AUTOMATED |  |
| QA-RECORDS-09 | `RecordsListTest#qa_records_09_deleteAThatDeleteBOnlyUndoRestoresB` | AUTOMATED |  |
| QA-RECORDS-10 | `RecordsListTest#qa_records_10_deleteLastShowsEmptySnackbarAndUndoBringsHeaderBack` | AUTOMATED |  |
| QA-RECORDS-11 | `RecordsListTest#qa_records_11_goToDiaryAndBackClearsUndoSnackbar` | AUTOMATED |  |
| QA-RECORDS-12 | `RecordsListTest#qa_records_12_themeChangeKeepsSnackbarAndUndo` | AUTOMATED |  |
| QA-RECORDS-13 | `RecordsListTest#qa_records_13_twoLineCommentNoEllipsisAndTapOpensEdit` | AUTOMATED |  |
| QA-RECORDS-14 | `RecordsListTest#qa_records_14_longCommentExpandTextTapCollapseAndHeaderOpensForm` | AUTOMATED |  |
| QA-RECORDS-15 | `RecordsListTest#qa_records_15_sugarTilesAndWhitespaceCommentHasNoCommentRow` | AUTOMATED |  |
| QA-RECORDS-16 | `RecordsListTest#qa_records_16_onlyCommentFieldEnabledHidesChipsAndKeepsTap` | AUTOMATED |  |
| QA-RECORDS-17 | `RecordsListTest#qa_records_17_disableCommentWhileExpandedThenEnableCollapses` | BUG | `@Ignore`. Баг приложения: после выключения поля «Комментарий» при раскрытом длинном комментарии и повторном включении комментарий остаётся раскрытым вместо сворачивания в 2 строки (`RecordsAdapter.expandedCommentIds` не сбрасывается при `setListFields`). Тест готов и падает на текущей сборке; см. раздел «Найденные баги». |
| QA-RECORDS-18 | `RecordsListTest#qa_records_18_changeTimeZoneRecalculatesHeadersKeepsOrder` | AUTOMATED |  |
| QA-SET-01 | `SettingsTest#qa_set_01_switchRuToEnUpdatesSettingsSheetDialogAndSnackbar` | AUTOMATED |  |
| QA-SET-02 | `SettingsTest#qa_set_02_sheetStartsAtAlmatyWithoutAutoScrollToMoscow` | AUTOMATED |  |
| QA-SET-03 | `SettingsTest#qa_set_03_all40CitiesMax8RowsScrollInsideAndCancel` | AUTOMATED |  |
| QA-SET-04 | `SettingsTest#qa_set_04_searchBerlinDelhiAndClearRestoresFullList` | AUTOMATED |  |
| QA-SET-05 | `SettingsTest#qa_set_05_unknownCityShowsNoResultsAndCancelKeepsZone` | AUTOMATED |  |
| QA-SET-06 | `SettingsTest#qa_set_06_dstLabelsForBerlinDelhiAndMoscow` | AUTOMATED |  |
| QA-SET-07 | `SettingsTest#qa_set_07_chooseBerlinPersistsAndShowsRecordsInBerlin` | AUTOMATED |  |
| QA-SET-08 | `SettingsTest#qa_set_08_closeSheetWithBackKeepsZoneAndResetsSearchOnReopen` | AUTOMATED |  |
| QA-SET-09 | `SettingsTest#qa_set_09_timeZoneChangesRecalculateDatesAndReturnToMoscow` | AUTOMATED |  |
| QA-SET-10 | `SettingsTest#qa_set_10_deviceTimeZoneChangeDoesNotAffectAppZoneAndNewEntryUsesNow` | AUTOMATED |  |
| QA-SET-11 | `SettingsTest#qa_set_11_disableConfirmClosePersistsAndClosesEditWithoutDialog` | AUTOMATED |  |
| QA-SET-12 | `SettingsTest#qa_set_12_dontAskFromDialogThenEnableSwitchShowsDialogAgain` | AUTOMATED |  |
| QA-SET-13 | `SettingsTest#qa_set_13_exportSavesZipWithTimestampNameAndSecondGetsSuffix` | AUTOMATED |  |
| QA-SET-14 | `SettingsTest#qa_set_14_aboutVersionLocalOnlyAndLongPressDoesNothing` | AUTOMATED |  |
| QA-SET-15 | `SettingsTest#qa_set_15_reportBugRowOpensDialogWithEmptyState` | AUTOMATED |  |
| QA-SET-16 | `SettingsTest#qa_set_16_sendIsBlockedForEmptyAndWhitespaceText` | AUTOMATED |  |
| QA-SET-17 | `SettingsTest#qa_set_17_sendOpensChooserWithRecipientSubjectAndText` | AUTOMATED |  |
| QA-SET-18 | `SettingsTest#qa_set_18_cancelClosesDialogWithoutSendingAndClearsDraft` | AUTOMATED |  |
| QA-SET-19 | `SettingsTest#qa_set_19_draftSurvivesActivityRecreation` | AUTOMATED |  |
| QA-SET-20 | `SettingsTest#qa_set_20_noEmailAppShowsSnackbarAndKeepsText` | AUTOMATED |  |
| QA-SMOKE-01 | `SmokeTest#qa_smoke_01_firstLaunchLanguageChoiceAndBack` | AUTOMATED |  |
| QA-SMOKE-02 | `SmokeTest#qa_smoke_02_mainCardsNavigationAndPortraitOrientation` | AUTOMATED |  |
| QA-SMOKE-03 | `SmokeTest#qa_smoke_03_quickCardsSheetAndEmptySaveDisabled` | AUTOMATED |  |
| QA-SMOKE-04 | `SmokeTest#qa_smoke_04_validationRangesAndLocaleNumberFormats` | AUTOMATED |  |
| QA-SMOKE-05 | `SmokeTest#qa_smoke_05_recordsEmptyOrderPaginationAndFieldsPopover` | AUTOMATED |  |
| QA-SMOKE-06 | `SmokeTest#qa_smoke_06_longCommentCollapsedExpandsAndCollapses` | AUTOMATED |  |
| QA-SMOKE-07 | `SmokeTest#qa_smoke_07_editTimeRemoveIndicatorDiscardDialogAndSettingSync` | AUTOMATED |  |
| QA-SMOKE-08 | `SmokeTest#qa_smoke_08_deleteUpdateUndoAndNoUndoAfterRestart` | AUTOMATED |  |
| QA-SMOKE-09 | `SmokeTest#qa_smoke_09_settingsLanguageZoneExportAndVersion` | AUTOMATED |  |
| QA-SMOKE-10 | `SmokeTest#qa_smoke_10_darkLightScreensAndPersistenceAfterRestart` | PARTIAL | Автоматизированы проход экранов в тёмной/светлой теме, крупный шрифт (базово) и сохранение данных/языка/пояса после перезапуска. Часть с TalkBack — BLOCKED: на AVD нет TalkBack-сервиса; озвучивание проверяется вручную (семантика проверяется в QA-UI-11). |
| QA-UI-01 | `UiAccessibilityTest#qa_ui_01_darkThemeScreensHaveDarkRoles` | AUTOMATED |  |
| QA-UI-02 | `UiAccessibilityTest#qa_ui_02_semanticIndicatorColorsInDarkAndLight` | AUTOMATED |  |
| QA-UI-03 | `UiAccessibilityTest#qa_ui_03_saveButtonColorsContrastAndSinglePrimaryButton` | AUTOMATED |  |
| QA-UI-04 | `UiAccessibilityTest#qa_ui_04_allErrorStatesIconsAndSingleFixPrioritizedOverFocus` | AUTOMATED |  |
| QA-UI-05 | `UiAccessibilityTest#qa_ui_05_emptyFieldPlaceholderSuffixAndFocusedStrokeWidth` | AUTOMATED |  |
| QA-UI-06 | `UiAccessibilityTest#qa_ui_06_touchTargetsRowsAndCornerRadii` | AUTOMATED |  |
| QA-UI-07 | `UiAccessibilityTest#qa_ui_07_typographyAcrossScreensAndSheets` | AUTOMATED |  |
| QA-UI-08 | `UiAccessibilityTest#qa_ui_08_englishUiHasNoRussianStrings` | AUTOMATED |  |
| QA-UI-09 | `UiAccessibilityTest#qa_ui_09_numberTimeTodayPluralsAndBackupNameFormats` | AUTOMATED |  |
| QA-UI-10 | `UiAccessibilityTest#qa_ui_10_languageSwitchStaysOnSettingsAndUpdatesImmediately` | AUTOMATED |  |
| QA-UI-11 | `UiAccessibilityTest#qa_ui_11_accessibilitySemanticsDescriptionsRolesAndStates` | PARTIAL | На AVD нет TalkBack-сервиса, поэтому реальное озвучивание — BLOCKED/вручную. Автоматизированы семантика: `contentDescription`, роли/`roleDescription`, `selected`/`checkable`/`checked`, игнорирование декоративных иконок, состояния «Удалена»/«Вернуть», строки пояса. Наблюдение: карточки быстрых действий в `UiAutomation` отдают класс `CardView` (делегат `Button` перекрывается `MaterialCardView`), но имеют `contentDescription` и `clickable`. |
| QA-UI-12 | `UiAccessibilityTest#qa_ui_12_largeFont200PercentKeepsKeyControlsReachable` | PARTIAL | Автоматизированы `font_scale 200%` (с возвратом `1.0` в `finally`), размеры текста ≥12sp, доступность ключевых контролов скроллом на главном экране, форме, настройках, записях и шторке. Визуальная проверка отсутствия обрезаний/наездов текста на конкретных экранах — вручную. |
| QA-UI-13 | `UiAccessibilityTest#qa_ui_13_rotationLockedStatePreservedAnd600dpWindow` | AUTOMATED |  |
| QA-UI-14 | `UiAccessibilityTest#qa_ui_14_bottomNavigationOnlyOnDiaryAndSelectionNotOnlyColor` | AUTOMATED |  |
| QA-UI-15 | `UiAccessibilityTest#qa_ui_15_backClosesOverlaysXClosesFormAndDialogBackClosesDialog` | AUTOMATED |  |
| QA-UI-16 | `UiAccessibilityTest#qa_ui_16_keyboardImeActionsDecimalInputTimeAndComment` | AUTOMATED |  |
| QA-UI-17 | `UiAccessibilityTest#qa_ui_17_edgeToEdgeTransparentBarsAndInsets` | PARTIAL | Автоматизированы прозрачность status/nav bar, отступы root под системные бары/вырез, нахождение нижней навигации/кнопки сохранения выше gesture bar в обеих темах. Визуальная контрастность системных иконок и snackbar — вручную. |
| QA-UI-18 | `UiAccessibilityTest#qa_ui_18_timeZoneSheetAndFieldsPopoverProperties` | AUTOMATED |  |
| QA-UI-19 | `UiAccessibilityTest#qa_ui_19_reportBugRowAndDialogExposeSemanticsAndTouchTargets` | AUTOMATED |  |

## Найденные баги и ограничения

### BUG: QA-RECORDS-17 — раскрытый комментарий не сворачивается после повторного включения поля

**Шаги:** открыть длинный комментарий (раскрыт), в поповере «Поля в списке» выключить «Комментарий»,
затем включить обратно.

**Ожидается:** строка комментария и «Свернуть» исчезают при выключении; после включения комментарий снова
свёрнут в 2 строки.

**Фактически:** комментарий остаётся раскрытым (не сворачивается в 2 строки), потому что
`RecordsAdapter.expandedCommentIds` хранит id записи и не сбрасывается при `setListFields`
(`retainAll(currentIds)` оставляет id). Тест `RecordsListTest#qa_records_17_disableCommentWhileExpandedThenEnableCollapses`
помечен `@Ignore("BUG QA-RECORDS-17...")`.

### Наблюдение: роль карточек быстрых действий (QA-UI-11)

`MainActivity#setupQuickCard` задаёт делегат доступности с классом `Button`, но `UiAutomation`/`createAccessibilityNodeInfo`
для `MaterialCardView` возвращают класс `CardView` (делегат перекрывается поведением CardView). Доступное имя
(`contentDescription`) и `clickable` присутствуют; проверка роли в автоматизированной части ограничена
проверкой непустой роли/кликабельности. Озвучивание TalkBack на AVD не проверяется (нет сервиса).

### TalkBack (QA-SMOKE-10, QA-UI-11)

На AVD отсутствует TalkBack-сервис, поэтому фактическое озвучивание — BLOCKED/вручную.
Автоматизированы проверки экспонируемой семантики: `contentDescription`, `roleDescription`, `selected`,
`checkable`/`checked`, `importantForAccessibility`, состояния свёрнутых показателей.

## Результаты полных прогонов

Окружение: эмулятор `sugardiary(AVD) - 16`, Android 16, 720×1280, density 320; AndroidX Test Orchestrator.
Команда: `./gradlew connectedDebugAndroidTest`.

| Прогон | Дата и время (MSK) | Длительность | Тестов | Прошло | Пропущено | Падений | Статус |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 2026-12-31 11:26:27–11:34:21 | 7m53s (474s) | 103 | 102 | 1 | 0 | PASS |
| 2 | 2026-12-31 11:34:25–11:42:19 | 7m53s (474s) | 103 | 102 | 1 | 0 | PASS |

Состав 103 тестов: 89 QA (`@QaCase`, из них 88 выполнено + 1 `@Ignore` — `QA-RECORDS-17`),
7 `SettingsBackupTest`, 2 `TimeZoneSheetTest`, 5 `ReportBugTest`. Оба прогона подряд прошли без
флаков и без вмешательства в приложение; JVM-тесты (`./gradlew test`) — 151 тест, 0 падений.

Для стабильности и скорости тестов без ослабления проверок:
- диалоги закрытия формы проверяются через UiAutomator/прямой `performClick()` (как в QA-UI-08), чтобы не ловить потерю фокуса корня Espresso;
- в `QaTestBase` установлен обработчик ошибок Espresso без скриншота: штатные «промахи» внутри `waitForView`/`waitForViewGone` больше не ждут 5 секунд на попытку снимка экрана (скриншоты падений делает `QaFailureWatcher` в `/tmp/opencode/qa-screenshots/`).

