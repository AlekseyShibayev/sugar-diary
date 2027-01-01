package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

public class ResourceContractTest {

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
    private static final String APP_NS = "http://schemas.android.com/apk/res-auto";

    @Test
    public void russianAndEnglishStringsCoverSameTranslatableKeys() throws Exception {
        Map<String, String> en = readStrings(resFile("values/strings.xml"));
        Map<String, String> ru = readStrings(resFile("values-ru/strings.xml"));
        Document enDoc = parse(resFile("values/strings.xml"));

        for (Map.Entry<String, String> entry : en.entrySet()) {
            assertThat(entry.getValue()).as("Non-empty English string for %s", entry.getKey())
                    .isNotBlank();
        }
        NodeList strings = enDoc.getElementsByTagName("string");
        for (int i = 0; i < strings.getLength(); i++) {
            Element element = (Element) strings.item(i);
            String name = element.getAttribute("name");
            if ("false".equals(element.getAttribute("translatable"))) {
                continue;
            }
            assertThat(ru).as("Russian translation for %s", name).containsKey(name);
            assertThat(ru.get(name)).as("Non-empty Russian translation for %s", name)
                    .isNotBlank();
            assertThat(placeholders(ru.get(name)))
                    .as("Placeholders match between English and Russian for %s", name)
                    .isEqualTo(placeholders(en.get(name)));
        }
        for (String key : ru.keySet()) {
            assertThat(en).as("Default string for %s", key).containsKey(key);
        }

        assertThat(en.get("settings")).isEqualTo("Settings");
        assertThat(ru.get("settings")).isEqualTo("Настройки");
        assertThat(en.get("records_fields_title")).isEqualTo("List fields");
        assertThat(ru.get("records_fields_title")).isEqualTo("Поля в списке");
        assertThat(en.get("full_entry")).isEqualTo("Full entry");
        assertThat(ru.get("full_entry")).isEqualTo("Полная запись");
        assertThat(en.get("comment_collapse")).isEqualTo("Collapse");
        assertThat(ru.get("comment_collapse")).isEqualTo("Свернуть");
        assertThat(en.get("action_undo")).isEqualTo("Undo");
        assertThat(ru.get("action_undo")).isEqualTo("Отменить");
        assertThat(en.get("export_import")).isEqualTo("Export / Import");
        assertThat(ru.get("export_import")).isEqualTo("Экспорт / Импорт");
        assertThat(en.get("export_backup")).isEqualTo("Export");
        assertThat(ru.get("export_backup")).isEqualTo("Экспорт");
        assertThat(en.get("download_backup")).isEqualTo("Download");
        assertThat(ru.get("download_backup")).isEqualTo("Скачать");
        assertThat(en.get("upload_backup")).isEqualTo("Upload");
        assertThat(ru.get("upload_backup")).isEqualTo("Загрузить");
        assertThat(en.get("import_invalid"))
                .isEqualTo("The file is damaged or is not a Sugar Diary backup");
        assertThat(ru.get("import_invalid"))
                .isEqualTo("Файл повреждён или не является резервной копией Sugar Diary");
        assertThat(en.get("import_failed")).isEqualTo("Could not load backup");
        assertThat(ru.get("import_failed"))
                .isEqualTo("Не удалось загрузить резервную копию");
        assertThat(en.get("import_error_title")).isEqualTo("Could not load");
        assertThat(ru.get("import_error_title")).isEqualTo("Не удалось загрузить");
        assertThat(en.get("import_error_ok")).isEqualTo("Got it");
        assertThat(ru.get("import_error_ok")).isEqualTo("Понятно");
        assertThat(en.get("import_success")).isEqualTo("Data restored from backup");
        assertThat(ru.get("import_success"))
                .isEqualTo("Данные восстановлены из резервной копии");
        assertThat(en.get("import_confirm_title")).isEqualTo("Replace data?");
        assertThat(ru.get("import_confirm_title")).isEqualTo("Заменить данные?");
        assertThat(en.get("import_confirm_replace")).isEqualTo("Replace");
        assertThat(ru.get("import_confirm_replace")).isEqualTo("Заменить");
        assertThat(en.get("report_bug")).isEqualTo("Report a bug");
        assertThat(ru.get("report_bug")).isEqualTo("Сообщить об ошибке");
        assertThat(en.get("report_bug_placeholder")).isEqualTo("Describe the issue…");
        assertThat(ru.get("report_bug_placeholder")).isEqualTo("Опишите проблему…");
        assertThat(en.get("report_bug_cancel")).isEqualTo("Cancel");
        assertThat(ru.get("report_bug_cancel")).isEqualTo("Отмена");
        assertThat(en.get("action_cancel")).isEqualTo("Cancel");
        assertThat(ru.get("action_cancel")).isEqualTo("Отмена");
        assertThat(en.get("report_bug_send")).isEqualTo("Send");
        assertThat(ru.get("report_bug_send")).isEqualTo("Отправить");
        assertThat(en.get("report_bug_subject")).isNotBlank();
        assertThat(ru.get("report_bug_subject")).isNotBlank();
        assertThat(en.get("report_bug_no_app")).isNotBlank();
        assertThat(ru.get("report_bug_no_app")).isNotBlank();
        assertThat(en.get("export_saved")).isEqualTo("Backup saved: %1$s");
        assertThat(ru.get("export_saved")).isEqualTo("Резервная копия сохранена: %1$s");
        assertThat(en.get("export_failed")).isEqualTo("Could not save backup");
        assertThat(ru.get("export_failed"))
                .isEqualTo("Не удалось сохранить резервную копию");
        assertThat(en.get("export_permission_denied")).isEqualTo("No access to Downloads");
        assertThat(ru.get("export_permission_denied"))
                .isEqualTo("Нет доступа к папке «Загрузки»");
        assertThat(en.get("coming_later")).isEqualTo("Coming later");
        assertThat(ru.get("coming_later")).isEqualTo("Появится позже");
        assertThat(ru.get("sugar_error_range")).isEqualTo("Допустимо 0,5–35");
        assertThat(ru.get("food_error")).isEqualTo("Допустимо 1–999, целое число");
        assertThat(ru.get("insulin_error_range"))
                .isEqualTo("Допустимо 1–99, целое число");
        assertThat(en.get("sugar_error_range")).isEqualTo("Valid range 0.5–35");
        assertThat(en.get("food_error")).isEqualTo("Valid range 1–999, whole number");
        assertThat(en.get("insulin_error_range"))
                .isEqualTo("Valid range 1–99, whole number");
        assertThat(en.get("field_insulin_short_suffix")).isEqualTo("short, units");
        assertThat(en.get("field_insulin_long_suffix")).isEqualTo("long, units");
        assertThat(ru.get("field_insulin_short_suffix")).isEqualTo("короткий, ед.");
        assertThat(ru.get("field_insulin_long_suffix")).isEqualTo("длинный, ед.");
    }

    @Test
    public void entryFormLayoutFollowsAgreedBlockOrderAndControls() throws Exception {
        Document entry = parse(resFile("layout/activity_entry.xml"));
        Element scroll = findById(entry, "scroll");
        assertThat(scroll).isNotNull();
        Element content = findById(scroll, "scrollContent");
        assertThat(content).isNotNull();
        assertThat(content.getTagName()).isEqualTo("LinearLayout");
        assertThat(directChildIds(content)).containsSubsequence(
                "timeBlock", "sugarBlock", "foodBlock", "insulinBlock",
                "commentBlock", "actionsRow");

        for (String block : new String[]{"timeBlock", "sugarBlock", "foodBlock",
                "insulinBlock", "commentBlock"}) {
            Element element = findById(entry, block);
            assertThat(element).as("block %s", block).isNotNull();
            assertThat(element.getAttributeNS(ANDROID_NS, "visibility"))
                    .as("initial visibility of %s", block).isEqualTo("gone");
        }
        Element timeLabel = findByLabelFor(findById(entry, "timeBlock"), "timeInput");
        assertThat(timeLabel).isNotNull();
        assertThat(timeLabel.getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/time_label");

        assertThat(findById(entry, "sugarInputLayout").getAttributeNS(APP_NS, "suffixText"))
                .isEqualTo("@string/field_sugar_suffix");
        assertThat(findById(entry, "carbsInputLayout").getAttributeNS(APP_NS, "suffixText"))
                .isEqualTo("@string/field_food_suffix");
        assertThat(findById(entry, "insulinShortLayout")
                .getAttributeNS(APP_NS, "suffixText"))
                .isEqualTo("@string/field_insulin_short_suffix");
        assertThat(findById(entry, "insulinLongLayout")
                .getAttributeNS(APP_NS, "suffixText"))
                .isEqualTo("@string/field_insulin_long_suffix");
        Element insulinLabel = findByLabelFor(
                findById(entry, "insulinLabelRow"), "insulinShortInput");
        assertThat(insulinLabel).isNotNull();
        assertThat(insulinLabel.getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/insulin_label");
        Element commentInput = findById(entry, "commentInput");
        assertThat(commentInput).isNotNull();
        assertThat(commentInput.getAttributeNS(ANDROID_NS, "inputType"))
                .contains("textMultiLine");
        assertThat(commentInput.getAttributeNS(ANDROID_NS, "hint"))
                .isEqualTo("@string/comment_hint");
        assertThat(findById(entry, "commentCounter")).isNotNull();

        for (String remove : new String[]{"sugarRemoveButton", "foodRemoveButton",
                "insulinShortRemoveButton", "insulinLongRemoveButton",
                "commentRemoveButton"}) {
            Element button = findById(entry, remove);
            assertThat(button).as("remove button %s", remove).isNotNull();
            assertThat(button.getAttributeNS(ANDROID_NS, "visibility"))
                    .as("remove button initial visibility %s", remove).isEqualTo("gone");
            assertThat(button.getAttributeNS(ANDROID_NS, "layout_width")).isEqualTo("48dp");
            assertThat(button.getAttributeNS(ANDROID_NS, "layout_height")).isEqualTo("48dp");
            assertThat(button.getAttributeNS(APP_NS, "tint"))
                    .as("remove button tint %s", remove).isEqualTo("?attr/colorOnSurface");
        }
        for (String row : new String[]{"sugarRemovedRow", "foodRemovedRow",
                "insulinShortRemovedRow", "insulinLongRemovedRow",
                "commentRemovedRow"}) {
            Element removed = findById(entry, row);
            assertThat(removed).as("removed row %s", row).isNotNull();
            assertThat(removed.getAttributeNS(ANDROID_NS, "visibility"))
                    .as("removed row initial visibility %s", row).isEqualTo("gone");
        }
        assertThat(findById(entry, "sugarRestoreButton")
                .getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/restore_indicator");

        Element actions = findById(entry, "actionsRow");
        Element addIndicator = findById(entry, "addIndicatorButton");
        Element addAll = findById(entry, "addAllButton");
        assertThat(addIndicator.getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/add_indicator");
        assertThat(addAll.getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/add_all");
        assertThat(addIndicator.getAttributeNS(APP_NS, "icon")).isNotEmpty();
        assertThat(addAll.getAttributeNS(APP_NS, "icon")).isEmpty();
        assertThat(actions.getAttributeNS(ANDROID_NS, "visibility")).isEmpty();

        assertThat(findById(scroll, "saveButton")).isNull();
        assertThat(findById(entry, "bottomActions")).isNull();

        Element header = findById(entry, "header");
        Element headerActions = findById(header, "headerActions");
        assertThat(header).isNotNull();
        assertThat(headerActions).isNotNull();
        assertThat(directChildIds(headerActions)).containsExactly(
                "deleteButton", "saveButton");
        assertThat(findById(entry, "deleteButton")
                .getAttributeNS(ANDROID_NS, "visibility")).isEqualTo("gone");

        Element title = findById(entry, "titleText");
        assertThat(title.getAttributeNS(ANDROID_NS, "maxLines")).isEqualTo("1");
        assertThat(title.getAttributeNS(ANDROID_NS, "ellipsize")).isEqualTo("end");
        assertThat(title.getAttributeNS(APP_NS, "layout_constrainedWidth")).isEqualTo("true");
        assertThat(title.getAttributeNS(APP_NS, "layout_constraintStart_toEndOf"))
                .isEqualTo("@id/closeButton");
        assertThat(title.getAttributeNS(APP_NS, "layout_constraintEnd_toStartOf"))
                .isEqualTo("@id/headerActions");

        Element saveButton = findById(entry, "saveButton");
        assertThat(saveButton.getAttributeNS(ANDROID_NS, "layout_width")).isEqualTo("48dp");
        assertThat(saveButton.getAttributeNS(ANDROID_NS, "layout_height")).isEqualTo("48dp");
        assertThat(saveButton.getAttributeNS(ANDROID_NS, "contentDescription"))
                .isEqualTo("@string/save");
        assertThat(saveButton.getAttributeNS(APP_NS, "tint"))
                .isEqualTo("?attr/colorPrimary");
        Element deleteButton = findById(entry, "deleteButton");
        assertThat(deleteButton.getAttributeNS(ANDROID_NS, "layout_width")).isEqualTo("48dp");
        assertThat(deleteButton.getAttributeNS(ANDROID_NS, "layout_height")).isEqualTo("48dp");
        assertThat(deleteButton.getAttributeNS(ANDROID_NS, "contentDescription"))
                .isEqualTo("@string/delete_record");
        assertThat(deleteButton.getAttributeNS(APP_NS, "tint"))
                .isEqualTo("?attr/colorError");
    }

    @Test
    public void entryRemoveButtonsAlwaysLiveInSectionLabelRows() throws Exception {
        Document entry = parse(resFile("layout/activity_entry.xml"));
        assertParentId(entry, "sugarRemoveButton", "sugarLabelRow");
        assertParentId(entry, "foodRemoveButton", "foodLabelRow");
        assertParentId(entry, "commentRemoveButton", "commentLabelRow");
        assertParentId(entry, "insulinShortRemoveButton",
                "insulinShortRemoveContainer");
        assertParentId(entry, "insulinLongRemoveButton",
                "insulinLongRemoveContainer");
        assertParentId(entry, "insulinShortRemoveContainer", "insulinRemoveRow");
        assertParentId(entry, "insulinLongRemoveContainer", "insulinRemoveRow");
        Element insulinLabelRow = findById(entry, "insulinLabelRow");
        assertThat(insulinLabelRow.getAttributeNS(ANDROID_NS, "orientation"))
                .isEqualTo("vertical");
        assertThat(collectIds(insulinLabelRow)).contains(
                "insulinCaptionRow", "insulinRemoveRow",
                "insulinShortRemoveContainer", "insulinLongRemoveContainer");
        assertThat(collectIds(findById(entry, "insulinCaptionRow")))
                .contains("insulinLabel", "insulinShortRemoveContainer",
                        "insulinLongRemoveContainer");

        for (String row : new String[]{"sugarRow", "foodRow", "insulinRow",
                "commentRow"}) {
            assertThat(collectIds(findById(entry, row)))
                    .as("remove buttons are not inline in %s", row)
                    .doesNotContain("sugarRemoveButton", "foodRemoveButton",
                            "insulinShortRemoveButton", "insulinLongRemoveButton",
                            "commentRemoveButton");
        }
        for (String remove : new String[]{"sugarRemoveButton", "foodRemoveButton",
                "insulinShortRemoveButton", "insulinLongRemoveButton",
                "commentRemoveButton"}) {
            Element button = findById(entry, remove);
            for (String attr : new String[]{"layout_marginTop", "layout_marginBottom"}) {
                String margin = button.getAttributeNS(ANDROID_NS, attr);
                assertThat(margin).as("%s %s", remove, attr)
                        .isIn("", "0dp");
            }
        }
    }

    @Test
    public void entryInsulinSuffixFallbacksUseExternalWrappingBelowFields() throws Exception {
        Document entry = parse(resFile("layout/activity_entry.xml"));
        assertParentId(entry, "insulinShortLayout", "insulinShortColumn");
        assertParentId(entry, "insulinLongLayout", "insulinLongColumn");
        assertParentId(entry, "insulinShortColumn", "insulinRow");
        assertParentId(entry, "insulinLongColumn", "insulinRow");
        String[][] fallbacks = {
                {"insulinShortSuffixFallback", "@string/field_insulin_short_suffix"},
                {"insulinLongSuffixFallback", "@string/field_insulin_long_suffix"}
        };
        for (String[] spec : fallbacks) {
            Element fallback = findById(entry, spec[0]);
            assertThat(fallback).as(spec[0]).isNotNull();
            assertThat(fallback.getAttributeNS(ANDROID_NS, "visibility"))
                    .isEqualTo("gone");
            assertThat(fallback.getAttributeNS(ANDROID_NS, "text"))
                    .isEqualTo(spec[1]);
            assertThat(fallback.getAttributeNS(ANDROID_NS, "textAppearance"))
                    .isEqualTo("@style/TextAppearance.SugarDiary.FieldSuffix");
        }
        Document base = parse(resFile("values/dimens.xml"));
        assertThat(dimenValue(base, "entry_label_row_shift")).isEqualTo("14dp");
        assertThat(dimenValue(base, "field_suffix_value_reserve")).isEqualTo("24dp");
    }

    private static void assertParentId(Document doc, String childId, String parentId) {
        Element child = findById(doc, childId);
        assertThat(child).as("element %s", childId).isNotNull();
        Element parent = (Element) child.getParentNode();
        assertThat(parent.getAttributeNS(ANDROID_NS, "id"))
                .as("parent of %s", childId)
                .isEqualTo("@+id/" + parentId);
    }

    @Test
    public void settingsLayoutHasSectionsAndDownloadUploadRows() throws Exception {
        Document settings = parse(resFile("layout/activity_settings.xml"));

        List<String> sectionTexts = new ArrayList<>();
        collectTextAttributes(settings.getDocumentElement(), sectionTexts);
        List<String> expectedSections = new ArrayList<>();
        expectedSections.add("@string/language_interface");
        expectedSections.add("@string/time_zone_title");
        expectedSections.add("@string/entry_editing_section");
        expectedSections.add("@string/data_section");
        expectedSections.add("@string/about_section");
        assertThat(sectionTexts).containsSubsequence(expectedSections.toArray(new String[0]));

        Element dataCard = findById(settings, "dataCard");
        assertThat(dataCard).isNull();

        Element downloadCard = findById(settings, "downloadCard");
        assertThat(downloadCard).isNotNull();
        assertThat(downloadCard.getAttributeNS(ANDROID_NS, "contentDescription"))
                .isEqualTo("@string/download_backup");
        assertThat(isTrue(downloadCard, "clickable")).isTrue();
        assertThat(isTrue(downloadCard, "focusable")).isTrue();

        Element uploadCard = findById(settings, "uploadCard");
        assertThat(uploadCard).isNotNull();
        assertThat(uploadCard.getAttributeNS(ANDROID_NS, "contentDescription"))
                .isEqualTo("@string/upload_backup");
        assertThat(uploadCard.getAttributeNS(ANDROID_NS, "layout_marginTop"))
                .isEqualTo("8dp");
        assertThat(isTrue(uploadCard, "clickable")).isTrue();
        assertThat(isTrue(uploadCard, "focusable")).isTrue();

        String[][] rows = {
                {"downloadRow", "downloadTitle", "@string/download_backup",
                        "ic_download"},
                {"uploadRow", "uploadTitle", "@string/upload_backup", "ic_upload"}
        };
        for (int i = 0; i < rows.length; i++) {
            Element card = i == 0 ? downloadCard : uploadCard;
            Element row = findById(card, rows[i][0]);
            assertThat(row).as(rows[i][0]).isNotNull();
            assertThat(row.getTagName()).isEqualTo("LinearLayout");
            assertThat(isTrue(row, "clickable")).isFalse();
            assertThat(isTrue(row, "focusable")).isFalse();
            assertThat(row.getAttributeNS(ANDROID_NS, "importantForAccessibility"))
                    .isEqualTo("noHideDescendants");

            List<String> dataTexts = new ArrayList<>();
            collectTextAttributes(card, dataTexts);
            assertThat(dataTexts).containsExactly(rows[i][2]);
            assertThat(card.getElementsByTagName("ImageView").getLength()).isEqualTo(2);
            Element tile = (Element) card.getElementsByTagName("ImageView").item(0);
            assertThat(tile.getAttributeNS(ANDROID_NS, "background"))
                    .isEqualTo("@drawable/bg_icon_tile_secondary");
            assertThat(tile.getAttributeNS(ANDROID_NS, "src"))
                    .isEqualTo("@drawable/" + rows[i][3]);
        }
        List<String> allTexts = new ArrayList<>();
        collectTextAttributes(settings.getDocumentElement(), allTexts);
        assertThat(allTexts).doesNotContain(
                "@string/export_import", "@string/coming_later");
        assertThat(collectIds(settings.getDocumentElement()))
                .containsSubsequence("discardConfirmCard", "downloadCard", "uploadCard",
                        "aboutCard");

        Document manifest = parse(projectFile("app/src/main/AndroidManifest.xml"));
        NodeList activities = manifest.getElementsByTagName("activity");
        assertThat(activities.getLength()).as("Manifest declares activities")
                .isGreaterThan(0);
        boolean hasMainActivity = false;
        for (int i = 0; i < activities.getLength(); i++) {
            String name = ((Element) activities.item(i))
                    .getAttributeNS(ANDROID_NS, "name").toLowerCase();
            assertThat(name).as("No separate export screen").doesNotContain("export");
            assertThat(name).as("No separate import screen").doesNotContain("import");
            if (name.equals(".mainactivity") || name.endsWith(".mainactivity")) {
                hasMainActivity = true;
            }
        }
        assertThat(hasMainActivity).as("Manifest declares MainActivity").isTrue();
    }

    @Test
    public void allActivitiesLockPortraitOrientation() throws Exception {
        Document manifest = parse(projectFile("app/src/main/AndroidManifest.xml"));
        NodeList activities = manifest.getElementsByTagName("activity");
        Set<String> activityNames = new LinkedHashSet<>();
        for (int i = 0; i < activities.getLength(); i++) {
            Element activity = (Element) activities.item(i);
            String name = activity.getAttributeNS(ANDROID_NS, "name");
            activityNames.add(simpleActivityName(name));
            assertThat(activity.getAttributeNS(ANDROID_NS, "screenOrientation"))
                    .as("Portrait orientation for %s", name)
                    .isEqualTo("portrait");
        }
        assertThat(activityNames).containsAll(List.of(
                "MainActivity",
                "LanguageActivity",
                "SettingsActivity",
                "RecordsActivity",
                "EntryActivity"));

        NodeList aliases = manifest.getElementsByTagName("activity-alias");
        for (int i = 0; i < aliases.getLength(); i++) {
            Element alias = (Element) aliases.item(i);
            String name = alias.getAttributeNS(ANDROID_NS, "name");
            String target = alias.getAttributeNS(ANDROID_NS, "targetActivity");
            assertThat(activityNames)
                    .as("Portrait target activity for alias %s", name)
                    .contains(simpleActivityName(target));
        }
    }

    private static String simpleActivityName(String name) {
        int separator = name.lastIndexOf('.');
        return separator >= 0 ? name.substring(separator + 1) : name;
    }

    @Test
    public void themeStylesFollowDesignSystemTokens() throws Exception {
        Document themes = parse(resFile("values/themes.xml"));

        assertThat(styleItem(themes, "TextAppearance.SugarDiary.SectionCaption",
                "android:textFontWeight")).isEqualTo("600");
        assertThat(styleItem(themes, "TextAppearance.SugarDiary.SectionCaption",
                "android:textStyle")).isNotEqualTo("bold");
        assertThat(styleItem(themes, "TextAppearance.SugarDiary.SectionCaption",
                "android:textSize")).isEqualTo("13sp");
        assertThat(styleItem(themes, "TextAppearance.SugarDiary.SectionCaption",
                "android:textAllCaps")).isEqualTo("true");

        assertThat(styleItem(themes, "Widget.SugarDiary.TextField", "errorEnabled"))
                .isNull();
        assertThat(styleItem(themes, "Widget.SugarDiary.TextField", "errorIconDrawable"))
                .isEqualTo("@null");
        assertThat(styleItem(themes, "Widget.SugarDiary.TextField", "errorTextAppearance"))
                .isEqualTo("@style/TextAppearance.SugarDiary.Error");
        assertThat(styleItem(themes, "TextAppearance.SugarDiary.Error", "android:textStyle"))
                .isNotEqualTo("bold");
        assertThat(styleItem(themes, "TextAppearance.SugarDiary.Error", "android:textSize"))
                .isEqualTo("12sp");
        assertThat(styleItem(themes, "Widget.SugarDiary.Button.Dialog", "android:textSize"))
                .isEqualTo("14sp");
        assertThat(styleItem(themes, "Widget.SugarDiary.Button.Dialog",
                "android:textFontWeight")).isEqualTo("600");
        assertThat(styleItem(themes, "Widget.SugarDiary.Button.Dialog", "cornerRadius"))
                .isEqualTo("12dp");
        assertThat(styleItem(themes, "Widget.SugarDiary.Button.Dialog", "android:minHeight"))
                .isEqualTo("48dp");
        for (String buttonStyle : new String[]{
                "buttonBarButtonStyle", "buttonBarPositiveButtonStyle",
                "buttonBarNegativeButtonStyle", "buttonBarNeutralButtonStyle"
        }) {
            assertThat(styleItem(themes, "MaterialAlertDialog.SugarDiary", buttonStyle))
                    .as("dialog %s", buttonStyle)
                    .isEqualTo("@style/Widget.SugarDiary.Button.Dialog");
        }
    }

    @Test
    public void adaptiveLayoutResourcesProvideBreakpointsAndCenteredContent() throws Exception {
        Document base = parse(resFile("values/dimens.xml"));
        assertThat(dimenValue(base, "space_screen")).isEqualTo("24dp");
        assertThat(dimenValue(base, "header_back_margin_start")).isEqualTo("-24dp");
        assertThat(dimenValue(base, "space_section")).isEqualTo("20dp");
        assertThat(dimenValue(base, "space_stack")).isEqualTo("12dp");
        assertThat(dimenValue(base, "content_max_width")).isEqualTo("600dp");
        assertThat(dimenValue(base, "popover_max_width")).isEqualTo("400dp");

        Document compact = parse(resFile("values-sw320dp/dimens.xml"));
        assertThat(dimenValue(compact, "space_screen")).isEqualTo("16dp");
        assertThat(dimenValue(compact, "header_back_margin_start")).isEqualTo("-16dp");
        assertThat(dimenValue(compact, "space_section")).isEqualTo("16dp");
        assertThat(dimenValue(compact, "space_stack")).isEqualTo("8dp");

        Document regular = parse(resFile("values-sw360dp/dimens.xml"));
        assertThat(dimenValue(regular, "space_screen")).isEqualTo("24dp");
        assertThat(dimenValue(regular, "header_back_margin_start")).isEqualTo("-24dp");
        assertThat(dimenValue(regular, "space_section")).isEqualTo("20dp");
        assertThat(dimenValue(regular, "space_stack")).isEqualTo("12dp");

        Document large = parse(resFile("values-sw600dp/dimens.xml"));
        assertThat(dimenValue(large, "content_max_width")).isEqualTo("600dp");
        assertThat(dimenValue(large, "space_screen")).isEqualTo("24dp");
        assertThat(dimenValue(large, "header_back_margin_start")).isEqualTo("-24dp");
        assertThat(dimenValue(large, "space_section")).isEqualTo("20dp");
        assertThat(dimenValue(large, "space_stack")).isEqualTo("12dp");

        Document land = parse(resFile("values-land/dimens.xml"));
        assertThat(dimenValue(land, "entry_compact_height_threshold")).isEqualTo("320dp");

        Document main = parse(resFile("layout/activity_main.xml"));
        assertHasContentMaxWidth(findById(main, "titleText"));
        assertHasContentMaxWidth(findById(main, "quickScroll"));

        Document entry = parse(resFile("layout/activity_entry.xml"));
        assertHasContentMaxWidth(findById(entry, "header"));
        assertHasContentMaxWidth(findById(entry, "scroll"));
        assertThat(findById(entry, "bottomActions")).isNull();

        assertThat(dimenValue(base, "header_action_margin_end")).isEqualTo("-7dp");
        Element entryRoot = entry.getDocumentElement();
        for (String attr : new String[]{"paddingStart", "paddingTop", "paddingEnd",
                "paddingBottom"}) {
            assertThat(entryRoot.getAttributeNS(ANDROID_NS, attr))
                    .as("entry root %s", attr)
                    .isEqualTo("@dimen/space_screen");
        }
        Element entryScroll = findById(entry, "scroll");
        assertThat(entryScroll.getAttributeNS(ANDROID_NS, "layout_marginEnd")).isEmpty();
        Element headerActions = findById(entry, "headerActions");
        assertThat(headerActions.getAttributeNS(ANDROID_NS, "layout_marginEnd"))
                .isEqualTo("@dimen/header_action_margin_end");
        Document saveBg = parse(resFile("drawable/bg_header_action_save.xml"));
        assertThat(saveBg.getDocumentElement().getAttributeNS(ANDROID_NS, "insetRight"))
                .isEqualTo("7dp");
        for (Document breakpoint : new Document[]{base, compact, regular, large}) {
            String screen = dimenValue(breakpoint, "space_screen");
            String bleed = findDimen(breakpoint, "header_action_margin_end");
            if (bleed == null) {
                bleed = dimenValue(base, "header_action_margin_end");
            }
            assertThat(screen).isIn("16dp", "24dp");
            assertThat(bleed).isEqualTo("-7dp");
        }

        Document settings = parse(resFile("layout/activity_settings.xml"));
        assertHasContentMaxWidth(findById(settings, "settingsContent"));
        Element settingsBack = findById(settings, "backButton");
        assertThat(settingsBack).isNotNull();
        assertThat(settingsBack.getAttributeNS(ANDROID_NS, "layout_marginStart"))
                .isEqualTo("@dimen/header_back_margin_start");

        Document records = parse(resFile("layout/activity_records.xml"));
        assertHasContentMaxWidth(findById(records, "recordsBody"));

        Document language = parse(resFile("layout/activity_language.xml"));
        assertHasContentMaxWidth(findById(language, "languageChoices"));
    }

    @Test
    public void addIndicatorSheetUsesListRowsAndInnerSpacing() throws Exception {
        Document base = parse(resFile("values/dimens.xml"));
        assertThat(dimenValue(base, "row_list")).isEqualTo("56dp");
        assertThat(dimenValue(base, "space_inner")).isEqualTo("8dp");

        Document sheet = parse(resFile("layout/bottom_sheet_add_indicator.xml"));
        String[][] cards = {
                {"optSugar", "@dimen/space_inner"},
                {"optFood", "@dimen/space_inner"},
                {"optInsulin", "@dimen/space_inner"},
                {"optComment", "@dimen/space_inner"},
                {"optFullEntry", "0dp"}
        };
        for (String[] cardSpec : cards) {
            Element card = findById(sheet, cardSpec[0]);
            assertThat(card).as(cardSpec[0]).isNotNull();
            assertThat(card.getAttributeNS(ANDROID_NS, "minHeight"))
                    .as("minHeight %s", cardSpec[0])
                    .isEqualTo("@dimen/row_list");
            assertThat(card.getAttributeNS(ANDROID_NS, "layout_marginBottom"))
                    .as("marginBottom %s", cardSpec[0])
                    .isEqualTo(cardSpec[1]);
            assertThat(card.getAttributeNS(APP_NS, "cardCornerRadius"))
                    .as("corner radius %s", cardSpec[0])
                    .isEqualTo("@dimen/corner_card");
            assertThat(card.getAttributeNS(APP_NS, "cardBackgroundColor"))
                    .as("background %s", cardSpec[0])
                    .isEqualTo("@color/sheet_option_bg");
            assertThat(card.getAttributeNS(APP_NS, "strokeColor"))
                    .as("stroke %s", cardSpec[0])
                    .isEqualTo("@color/sheet_option_stroke");
            assertThat(card.getAttributeNS(APP_NS, "strokeWidth"))
                    .as("stroke width %s", cardSpec[0])
                    .isEqualTo("1dp");
            Element row = firstChildByTag(card, "LinearLayout");
            assertThat(row).as("row %s", cardSpec[0]).isNotNull();
            assertThat(row.getAttributeNS(ANDROID_NS, "minHeight"))
                    .as("row minHeight %s", cardSpec[0])
                    .isEqualTo("@dimen/row_list");
        }
        assertThat(collectIds(sheet.getDocumentElement())).containsSubsequence(
                "optSugar", "optFood", "optInsulin", "optComment", "optFullEntry");

        Element fullEntry = findById(sheet, "optFullEntry");
        assertThat(fullEntry.getElementsByTagName("ImageView").getLength()).isEqualTo(3);
        Element fullEntryIcon = findById(fullEntry, "optFullEntryIcon");
        assertThat(fullEntryIcon).isNotNull();
        assertThat(fullEntryIcon.getAttributeNS(ANDROID_NS, "layout_width")).isEqualTo("40dp");
        assertThat(fullEntryIcon.getAttributeNS(ANDROID_NS, "layout_height")).isEqualTo("40dp");
        assertThat(fullEntryIcon.getAttributeNS(ANDROID_NS, "padding")).isEqualTo("8dp");
        assertThat(fullEntryIcon.getAttributeNS(ANDROID_NS, "background"))
                .isEqualTo("@drawable/bg_icon_tile_secondary");
        assertThat(fullEntryIcon.getAttributeNS(ANDROID_NS, "src"))
                .isEqualTo("@drawable/ic_edit_outline");
        assertThat(fullEntryIcon.getAttributeNS(APP_NS, "tint"))
                .isEqualTo("?attr/colorPrimary");
        Element fullEntryTitle = findById(fullEntry, "optFullEntryTitle");
        assertThat(fullEntryTitle).isNotNull();
        assertThat(fullEntryTitle.getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/full_entry");
        assertThat(fullEntryTitle.getAttributeNS(ANDROID_NS, "textSize"))
                .isEqualTo("16sp");
        assertThat(fullEntryTitle.getAttributeNS(ANDROID_NS, "textStyle"))
                .isEqualTo("bold");
        assertThat(findById(fullEntry, "optFullEntrySub")
                .getAttributeNS(ANDROID_NS, "visibility")).isEqualTo("gone");
        assertThat(findById(fullEntry, "optFullEntryCheck")
                .getAttributeNS(ANDROID_NS, "visibility")).isEqualTo("gone");
        Element fullEntryChevron = findById(fullEntry, "optFullEntryChevron");
        assertThat(fullEntryChevron).isNotNull();
        assertThat(fullEntryChevron.getAttributeNS(ANDROID_NS, "src"))
                .isEqualTo("@drawable/ic_chevron_right_sheet");
    }

    @Test
    public void recordsLayoutsExposeFieldSwitchesAndCommentContract() throws Exception {
        Document records = parse(resFile("layout/activity_records.xml"));
        Element popover = findById(records, "fieldsPopoverCard");
        assertThat(popover).isNotNull();
        List<String> labels = new ArrayList<>();
        collectTextAttributes(popover, labels);
        assertThat(labels).containsExactly(
                "@string/records_fields_title",
                "@string/indicator_sugar",
                "@string/indicator_food",
                "@string/indicator_insulin_short",
                "@string/indicator_insulin_long",
                "@string/indicator_comment");
        assertThat(findById(popover, "switchSugar")).isNotNull();
        assertThat(findById(popover, "switchFood")).isNotNull();
        assertThat(findById(popover, "switchInsulinShort")).isNotNull();
        assertThat(findById(popover, "switchInsulinLong")).isNotNull();
        assertThat(findById(popover, "switchComment")).isNotNull();

        Document item = parse(resFile("layout/item_record.xml"));
        Element comment = findById(item, "recordComment");
        assertThat(comment).isNotNull();
        assertThat(comment.getAttributeNS(ANDROID_NS, "maxLines")).isEqualTo("2");
        assertThat(comment.getAttributeNS(ANDROID_NS, "ellipsize")).isEqualTo("end");

        Element collapse = findById(item, "commentCollapse");
        assertThat(collapse).isNotNull();
        assertThat(collapse.getAttributeNS(ANDROID_NS, "layout_height")).isEqualTo("48dp");
        assertThat(collapse.getAttributeNS(ANDROID_NS, "visibility")).isEqualTo("gone");
        List<String> collapseTexts = new ArrayList<>();
        collectTextAttributes(collapse, collapseTexts);
        assertThat(collapseTexts).contains("@string/comment_collapse");
        Element chevron = findById(collapse, "commentCollapseIcon");
        assertThat(chevron).isNotNull();
        assertThat(chevron.getTagName()).isEqualTo("ImageView");
        assertThat(chevron.getAttributeNS(ANDROID_NS, "importantForAccessibility"))
                .isEqualTo("no");
    }

    @Test
    public void recordChipsUseNeutralValuesAndFixedSlots() throws Exception {
        Document item = parse(resFile("layout/item_record.xml"));

        String[][] values = {
                {"recordSugar", "@color/sugar_fg"},
                {"recordFood", "@color/food_fg"},
                {"recordInsulinShort", "@color/insulin_fg"},
                {"recordInsulinLong", "@color/insulin_fg"}
        };
        for (String[] value : values) {
            Element text = findById(item, value[0]);
            assertThat(text).as(value[0]).isNotNull();
            assertThat(text.getAttributeNS(ANDROID_NS, "textColor"))
                    .as("neutral value color for " + value[0])
                    .isEqualTo("?attr/colorOnSurface");
            assertThat(text.getAttributeNS(ANDROID_NS, "textSize"))
                    .as("compact tile value size for " + value[0])
                    .isEqualTo("17sp");
            assertThat(text.getAttributeNS(ANDROID_NS, "textStyle"))
                    .as("compact tile value weight for " + value[0])
                    .isEqualTo("bold");
            assertThat(text.getAttributeNS(ANDROID_NS, "maxLines"))
                    .as("single line value for " + value[0])
                    .isEqualTo("1");
        }

        assertThat(findById(item, "chipsFlow")).isNull();
        Element sugarChip = findById(item, "sugarChip");
        Element foodChip = findById(item, "foodChip");
        Element shortChip = findById(item, "insulinShortChip");
        Element longChip = findById(item, "insulinLongChip");
        assertThat(sugarChip).isNotNull();
        assertThat(foodChip).isNotNull();
        assertThat(shortChip).isNotNull();
        assertThat(longChip).isNotNull();
        assertThat(sugarChip.getAttributeNS(ANDROID_NS, "layout_width")).isNotBlank();
        for (Element chip : new Element[]{sugarChip, foodChip, shortChip, longChip}) {
            assertThat(chipHeightDp(chip)).as("compact tile height").isEqualTo("38dp");
            Element icon = firstChildByTag(chip, "ImageView");
            assertThat(icon).as("tile icon").isNotNull();
            assertThat(icon.getAttributeNS(ANDROID_NS, "layout_width"))
                    .as("compact tile icon width")
                    .isEqualTo("22dp");
            assertThat(icon.getAttributeNS(ANDROID_NS, "layout_height"))
                    .as("compact tile icon height")
                    .isEqualTo("22dp");
        }
        Element card = findById(item, "recordCard");
        assertThat(card).isNotNull();
        assertThat(card.getAttributeNS(ANDROID_NS, "layout_marginBottom"))
                .as("gap between record cards")
                .isIn("8dp", "@dimen/space_inner");
        assertThat(sugarChip.getAttributeNS(APP_NS, "layout_constraintStart_toStartOf"))
                .isEqualTo("@id/tileSlotSugar");
        assertThat(foodChip.getAttributeNS(APP_NS, "layout_constraintStart_toStartOf"))
                .isEqualTo("@id/tileSlotFood");
        assertThat(shortChip.getAttributeNS(APP_NS, "layout_constraintStart_toStartOf"))
                .isEqualTo("@id/tileSlotInsulinShort");
        assertThat(longChip.getAttributeNS(APP_NS, "layout_constraintEnd_toEndOf"))
                .isEqualTo("parent");

        String[][] boundedChips = {
                {"sugarChip", "tileSlotSugar", "0"},
                {"foodChip", "tileSlotFood", "0"},
                {"insulinShortChip", "tileSlotInsulinShort", "0"},
                {"insulinLongChip", "tileSlotInsulinLong", "1"}
        };
        for (String[] bounded : boundedChips) {
            Element chip = findById(item, bounded[0]);
            assertThat(chip.getAttributeNS(APP_NS, "layout_constrainedWidth"))
                    .as("constrained width for " + bounded[0])
                    .isEqualTo("true");
            assertThat(chip.getAttributeNS(APP_NS, "layout_constraintStart_toStartOf"))
                    .as("start bound for " + bounded[0])
                    .isEqualTo("@id/" + bounded[1]);
            assertThat(chip.getAttributeNS(APP_NS, "layout_constraintHorizontal_bias"))
                    .as("bias for " + bounded[0])
                    .isEqualTo(bounded[2]);
        }

        for (String[] slot : new String[][]{
                {"tileSlotSugar", "@id/tileSlotFood"},
                {"tileSlotFood", "@id/tileSlotInsulinShort"},
                {"tileSlotInsulinShort", "@id/tileSlotInsulinLong"}
        }) {
            Element anchor = findById(item, slot[0]);
            assertThat(anchor).as(slot[0]).isNotNull();
            assertThat(anchor.getAttributeNS(APP_NS, "layout_constraintHorizontal_weight"))
                    .as("weight for " + slot[0])
                    .isEqualTo("1");
            assertThat(anchor.getAttributeNS(APP_NS, "layout_constraintEnd_toStartOf"))
                    .isEqualTo(slot[1]);
        }
        Element lastSlot = findById(item, "tileSlotInsulinLong");
        assertThat(lastSlot).isNotNull();
        assertThat(lastSlot.getAttributeNS(APP_NS, "layout_constraintEnd_toEndOf"))
                .isEqualTo("parent");
        assertThat(lastSlot.getAttributeNS(APP_NS, "layout_constraintHorizontal_weight"))
                .isEqualTo("1");
    }

    @Test
    public void recordsEmptyStateAndHeaderContract() throws Exception {
        Document records = parse(resFile("layout/activity_records.xml"));

        Element emptyState = findById(records, "emptyState");
        assertThat(emptyState).isNotNull();
        assertThat(emptyState.getAttributeNS(ANDROID_NS, "visibility")).isEqualTo("gone");
        List<String> emptyTexts = new ArrayList<>();
        collectTextAttributes(emptyState, emptyTexts);
        assertThat(emptyTexts).containsExactly(
                "@string/records_empty_title",
                "@string/records_add");
        assertThat(emptyState.getElementsByTagName("TextView").getLength()).isEqualTo(1);
        assertThat(emptyState.getElementsByTagName("ImageView").getLength()).isZero();
        assertThat(findById(emptyState, "emptyAddButton")).isNotNull();

        List<String> allTexts = new ArrayList<>();
        collectTextAttributes(records.getDocumentElement(), allTexts);
        assertThat(allTexts).doesNotContain("@string/records_empty_sub");

        Element fieldsButton = findById(records, "fieldsButton");
        Element addButton = findById(records, "addButton");
        assertThat(fieldsButton).isNotNull();
        assertThat(addButton).isNotNull();
        for (Element button : new Element[]{fieldsButton, addButton}) {
            assertThat(button.getAttributeNS(ANDROID_NS, "layout_width")).isEqualTo("48dp");
            assertThat(button.getAttributeNS(ANDROID_NS, "layout_height")).isEqualTo("48dp");
        }
        assertThat(findById(records, "recordsList")).isNotNull();
    }

    @Test
    public void mainScreenAndBottomNavigationContract() throws Exception {
        Document main = parse(resFile("layout/activity_main.xml"));
        Document records = parse(resFile("layout/activity_records.xml"));
        Document settings = parse(resFile("layout/activity_settings.xml"));

        List<String> ids = collectIds(main.getDocumentElement());
        assertThat(ids).containsSubsequence(
                "titleText",
                "quickScroll",
                "quickStack",
                "quickSugar",
                "quickFood",
                "quickInsulin",
                "quickComment",
                "fullEntry",
                "bottomNav",
                "navDiary",
                "navRecords",
                "navSettings");

        Element title = findById(main, "titleText");
        assertThat(title).isNotNull();
        assertThat(title.getAttributeNS(ANDROID_NS, "text")).isEqualTo("@string/main_title");
        assertThat(findById(main, "backButton")).isNull();
        assertThat(findById(main, "addButton")).isNull();
        assertThat(main.getElementsByTagName("ImageButton").getLength()).isZero();

        String[] cardIds = {"quickSugar", "quickFood", "quickInsulin", "quickComment"};
        String[] cardTexts = {
                "@string/quick_sugar",
                "@string/quick_food",
                "@string/quick_insulin",
                "@string/quick_comment"
        };
        for (int i = 0; i < cardIds.length; i++) {
            Element card = findById(main, cardIds[i]);
            assertThat(card).as("card %s", cardIds[i]).isNotNull();
            assertThat(isTrue(card, "clickable")).as("clickable %s", cardIds[i]).isTrue();
            assertThat(isTrue(card, "focusable")).as("focusable %s", cardIds[i]).isTrue();
            List<String> cardText = new ArrayList<>();
            collectTextAttributes(card, cardText);
            assertThat(cardText).as("texts %s", cardIds[i]).containsExactly(cardTexts[i]);
            assertThat(card.getElementsByTagName("ImageView").getLength())
                    .as("icons %s", cardIds[i]).isEqualTo(2);
        }

        Element fullEntry = findById(main, "fullEntry");
        assertThat(fullEntry).as("full entry card").isNotNull();
        assertThat(isTrue(fullEntry, "clickable")).as("clickable fullEntry").isTrue();
        assertThat(isTrue(fullEntry, "focusable")).as("focusable fullEntry").isTrue();
        List<String> fullEntryText = new ArrayList<>();
        collectTextAttributes(fullEntry, fullEntryText);
        assertThat(fullEntryText).as("texts fullEntry").containsExactly("@string/full_entry");
        assertThat(fullEntry.getElementsByTagName("ImageView").getLength())
                .as("icons fullEntry").isEqualTo(2);

        Element navDiary = findById(main, "navDiary");
        Element navRecords = findById(main, "navRecords");
        Element navSettings = findById(main, "navSettings");
        assertThat(navDiary).isNotNull();
        assertThat(navRecords).isNotNull();
        assertThat(navSettings).isNotNull();
        assertThat(navDiary.getAttributeNS(ANDROID_NS, "contentDescription"))
                .isEqualTo("@string/nav_diary");
        assertThat(navRecords.getAttributeNS(ANDROID_NS, "contentDescription"))
                .isEqualTo("@string/records");
        assertThat(navSettings.getAttributeNS(ANDROID_NS, "contentDescription"))
                .isEqualTo("@string/settings");
        assertThat(findById(records, "bottomNav")).isNull();
        assertThat(findById(settings, "bottomNav")).isNull();
    }

    @Test
    public void languageDialogLayoutContract() throws Exception {
        Document dialog = parse(resFile("layout/dialog_language.xml"));

        List<String> texts = new ArrayList<>();
        collectTextAttributes(dialog.getDocumentElement(), texts);
        assertThat(texts).containsExactly(
                "@string/language_title",
                "@string/language_ru",
                "@string/language_en");

        for (String rowId : new String[]{"rowRussian", "rowEnglish"}) {
            Element row = findById(dialog, rowId);
            assertThat(row).as(rowId).isNotNull();
            assertThat(isTrue(row, "clickable")).as("clickable %s", rowId).isTrue();
            assertThat(isTrue(row, "focusable")).as("focusable %s", rowId).isTrue();
            assertThat(row.getAttributeNS(ANDROID_NS, "minHeight"))
                    .isEqualTo("@dimen/row_list");
        }
        for (String radioId : new String[]{"radioRussian", "radioEnglish"}) {
            Element radio = findById(dialog, radioId);
            assertThat(radio).as(radioId).isNotNull();
            assertThat(isTrue(radio, "clickable")).as("not clickable %s", radioId).isFalse();
            assertThat(radio.getAttributeNS(ANDROID_NS, "importantForAccessibility"))
                    .isEqualTo("no");
        }
        for (String flagId : new String[]{"flagRussian", "flagEnglish"}) {
            Element flag = findById(dialog, flagId);
            assertThat(flag).as(flagId).isNotNull();
            assertThat(flag.getAttributeNS(ANDROID_NS, "importantForAccessibility"))
                    .isEqualTo("no");
        }
    }

    @Test
    public void timeZoneSheetLayoutContract() throws Exception {
        Document sheet = parse(resFile("layout/bottom_sheet_time_zone.xml"));
        assertThat(sheet.getDocumentElement().getAttributeNS(ANDROID_NS, "nestedScrollingEnabled"))
                .as("NestedScrollView crashes if nestedScrollingEnabled is set in XML")
                .isEmpty();

        Element search = findById(sheet, "searchInput");
        assertThat(search).isNotNull();
        assertThat(search.getAttributeNS(ANDROID_NS, "hint"))
                .isEqualTo("@string/time_zone_search_hint");
        assertThat(findById(sheet, "timeZoneList")).isNotNull();
        assertThat(findById(sheet, "emptyText")).isNotNull();
        assertThat(findById(sheet, "cancelButton"))
                .as("Time zone sheet has no Cancel button")
                .isNull();

        List<String> texts = new ArrayList<>();
        collectTextAttributes(sheet.getDocumentElement(), texts);
        assertThat(texts).containsExactly(
                "@string/time_zone_dialog_title",
                "@string/time_zone_sheet_subtitle",
                "@string/time_zone_no_results");

        Document item = parse(resFile("layout/item_time_zone.xml"));
        Element row = findById(item, "row");
        assertThat(row).isNotNull();
        assertThat(row.getAttributeNS(ANDROID_NS, "minHeight"))
                .isEqualTo("@dimen/touch_target");
        assertThat(findById(item, "cityName")).isNotNull();
        assertThat(findById(item, "utcBadge")).isNotNull();
        Element radio = findById(item, "radio");
        assertThat(radio).isNotNull();
        assertThat(radio.getAttributeNS(ANDROID_NS, "importantForAccessibility"))
                .isEqualTo("no");
    }

    @Test
    public void settingsRowsExposeLanguageTimeZoneDiscardAndAbout() throws Exception {
        Document settings = parse(resFile("layout/activity_settings.xml"));

        Element languageCard = findById(settings, "languageCard");
        assertThat(languageCard).isNotNull();
        assertThat(isTrue(languageCard, "clickable")).isTrue();
        assertThat(isTrue(languageCard, "focusable")).isTrue();

        Element timeZoneCard = findById(settings, "timeZoneCard");
        assertThat(timeZoneCard).isNotNull();
        assertThat(isTrue(timeZoneCard, "clickable")).isTrue();
        assertThat(isTrue(timeZoneCard, "focusable")).isTrue();

        assertThat(findById(settings, "discardConfirmSwitch")).isNotNull();
        assertThat(findById(settings, "discardConfirmTitle").getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/confirm_close_title");
        assertThat(findById(settings, "discardConfirmSubtitle")
                .getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/confirm_close_subtitle");

        Element aboutCard = findById(settings, "aboutCard");
        assertThat(aboutCard).isNotNull();
        assertNotInteractive(aboutCard);
        List<String> aboutTexts = new ArrayList<>();
        collectTextAttributes(aboutCard, aboutTexts);
        assertThat(aboutTexts).containsExactly(
                "@string/version_label",
                "@string/data_local_only");

        Element reportBugCard = findById(settings, "reportBugCard");
        assertThat(reportBugCard).isNotNull();
        assertThat(isTrue(reportBugCard, "clickable")).isTrue();
        assertThat(isTrue(reportBugCard, "focusable")).isTrue();
        assertThat(reportBugCard.getAttributeNS(ANDROID_NS, "contentDescription"))
                .isEqualTo("@string/report_bug");
        List<String> reportBugTexts = new ArrayList<>();
        collectTextAttributes(reportBugCard, reportBugTexts);
        assertThat(reportBugTexts).containsExactly("@string/report_bug");
        Element languageFlag = findById(languageCard, "languageFlag");
        assertThat(languageFlag).isNotNull();
        assertThat(languageFlag.getAttributeNS(ANDROID_NS, "background"))
                .isEqualTo("@drawable/bg_icon_tile_secondary");

        String[] tileIds = {
                "discardConfirmIcon", "recordsOrderIcon",
                "timeZoneIcon", "downloadIcon", "uploadIcon", "reportBugIcon"
        };
        for (String tileId : tileIds) {
            Element tile = findById(settings, tileId);
            if (tile != null) {
                assertThat(tile.getAttributeNS(ANDROID_NS, "background"))
                        .as("secondaryContainer tile %s", tileId)
                        .isEqualTo("@drawable/bg_icon_tile_secondary");
            }
        }
        NodeList imageViews = settings.getElementsByTagName("ImageView");
        for (int i = 0; i < imageViews.getLength(); i++) {
            Element image = (Element) imageViews.item(i);
            if ("40dp".equals(image.getAttributeNS(ANDROID_NS, "layout_width"))) {
                assertThat(image.getAttributeNS(ANDROID_NS, "background"))
                        .as("settings icon tile uses secondaryContainer")
                        .isEqualTo("@drawable/bg_icon_tile_secondary");
            }
        }

        Element reportBugTitle = findById(reportBugCard, "reportBugTitle");
        assertThat(reportBugTitle).isNotNull();
        assertThat(reportBugTitle.getAttributeNS(ANDROID_NS, "text"))
                .isEqualTo("@string/report_bug");
        Element reportBugIcon = findById(reportBugCard, "reportBugIcon");
        assertThat(reportBugIcon).isNotNull();
        assertThat(reportBugIcon.getAttributeNS(ANDROID_NS, "background"))
                .isEqualTo("@drawable/bg_icon_tile_secondary");
        assertThat(collectIds(settings.getDocumentElement()))
                .containsSubsequence("aboutCard", "reportBugCard");
    }

    @Test
    public void reportBugDialogLayoutContract() throws Exception {
        Document dialog = parse(resFile("layout/dialog_report_bug.xml"));
        Element root = dialog.getDocumentElement();
        assertThat(root.getAttributeNS(ANDROID_NS, "orientation")).isEqualTo("vertical");
        assertThat(root.getAttributeNS(ANDROID_NS, "paddingStart"))
                .isEqualTo("@dimen/space_screen");
        assertThat(root.getAttributeNS(ANDROID_NS, "paddingTop"))
                .isEqualTo("@dimen/space_screen");
        assertThat(root.getAttributeNS(ANDROID_NS, "paddingEnd"))
                .isEqualTo("@dimen/space_screen");

        Element title = findById(dialog, "reportBugDialogTitle");
        assertThat(title).isNotNull();
        assertThat(title.getAttributeNS(ANDROID_NS, "text")).isEqualTo("@string/report_bug");
        assertThat(title.getAttributeNS(ANDROID_NS, "textSize")).isEqualTo("16sp");
        assertThat(title.getAttributeNS(ANDROID_NS, "textStyle")).isEqualTo("bold");
        assertThat(title.getAttributeNS(ANDROID_NS, "labelFor"))
                .isEqualTo("@id/reportBugInput");

        Element input = findById(dialog, "reportBugInput");
        assertThat(input).isNotNull();
        assertThat(input.getTagName()).isEqualTo("EditText");
        assertThat(input.getAttributeNS(ANDROID_NS, "hint"))
                .isEqualTo("@string/report_bug_placeholder");
        assertThat(input.getAttributeNS(ANDROID_NS, "inputType"))
                .contains("textMultiLine");
        assertThat(input.getAttributeNS(ANDROID_NS, "minHeight")).isEqualTo("112dp");
        assertThat(input.getAttributeNS(ANDROID_NS, "background"))
                .isEqualTo("@drawable/bg_report_bug_input");

        List<String> texts = new ArrayList<>();
        collectTextAttributes(root, texts);
        assertThat(texts).containsExactly("@string/report_bug");
        for (String banned : new String[]{"@string/export_import", "mailto"}) {
            assertThat(texts).doesNotContain(banned);
        }
        Document manifest = parse(projectFile("app/src/main/AndroidManifest.xml"));
        assertThat(manifest.getElementsByTagName("queries").getLength()).isGreaterThan(0);
    }

    private static String chipHeightDp(Element chip) {
        String height = chip.getAttributeNS(ANDROID_NS, "layout_height");
        String minHeight = chip.getAttributeNS(ANDROID_NS, "minHeight");
        if ("38dp".equals(height) || "38dp".equals(minHeight)) {
            return "38dp";
        }
        return minHeight.isEmpty() ? height : minHeight;
    }

    private static Element firstChildByTag(Element parent, String tag) {
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element && tag.equals(((Element) child).getTagName())) {
                return (Element) child;
            }
        }
        return null;
    }

    private static String styleItem(Document doc, String styleName, String itemName) {
        NodeList styles = doc.getElementsByTagName("style");
        for (int i = 0; i < styles.getLength(); i++) {
            Element style = (Element) styles.item(i);
            if (!styleName.equals(style.getAttribute("name"))) {
                continue;
            }
            NodeList items = style.getElementsByTagName("item");
            for (int j = 0; j < items.getLength(); j++) {
                Element item = (Element) items.item(j);
                if (itemName.equals(item.getAttribute("name"))) {
                    return item.getTextContent().trim();
                }
            }
        }
        return null;
    }

    private static String dimenValue(Document doc, String name) {
        NodeList dimens = doc.getElementsByTagName("dimen");
        for (int i = 0; i < dimens.getLength(); i++) {
            Element element = (Element) dimens.item(i);
            if (name.equals(element.getAttribute("name"))) {
                return element.getTextContent().trim();
            }
        }
        throw new AssertionError("Missing dimen: " + name);
    }

    private static String findDimen(Document doc, String name) {
        NodeList dimens = doc.getElementsByTagName("dimen");
        for (int i = 0; i < dimens.getLength(); i++) {
            Element element = (Element) dimens.item(i);
            if (name.equals(element.getAttribute("name"))) {
                return element.getTextContent().trim();
            }
        }
        return null;
    }

    private static void assertHasContentMaxWidth(Element element) {
        assertThat(element).isNotNull();
        assertThat(element.getAttributeNS(APP_NS, "layout_constraintWidth_max"))
                .isEqualTo("@dimen/content_max_width");
    }

    private static List<String> collectIds(Element root) {
        List<String> ids = new ArrayList<>();
        String id = root.getAttributeNS(ANDROID_NS, "id");
        if (!id.isEmpty()) {
            int slash = id.indexOf('/');
            ids.add(slash >= 0 ? id.substring(slash + 1) : id);
        }
        NodeList children = root.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element) {
                ids.addAll(collectIds((Element) child));
            }
        }
        return ids;
    }

    private static Set<String> placeholders(String text) {
        Set<String> result = new LinkedHashSet<>();
        if (text == null) {
            return result;
        }
        Matcher matcher = Pattern.compile("%(\\d+\\$)?[sd]").matcher(text);
        while (matcher.find()) {
            result.add(matcher.group());
        }
        return result;
    }

    private static Map<String, String> readStrings(File file) throws Exception {
        Document doc = parse(file);
        Map<String, String> result = new LinkedHashMap<>();
        NodeList strings = doc.getElementsByTagName("string");
        for (int i = 0; i < strings.getLength(); i++) {
            Element element = (Element) strings.item(i);
            result.put(element.getAttribute("name"), element.getTextContent());
        }
        return result;
    }

    private static Document parse(File file) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(file);
    }

    private static File resFile(String relative) {
        return projectFile("src/main/res/" + relative);
    }

    private static File projectFile(String relative) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 8 && dir != null; i++) {
            File direct = new File(dir, relative);
            if (direct.isFile()) {
                return direct;
            }
            File fromRoot = new File(dir, "app/" + relative);
            if (fromRoot.isFile()) {
                return fromRoot;
            }
            dir = dir.getParentFile();
        }
        throw new AssertionError("Project file not found: " + relative);
    }

    private static Element findById(Document doc, String id) {
        return findById(doc.getDocumentElement(), id);
    }

    private static Element findById(Element root, String id) {
        if (("@+id/" + id).equals(root.getAttributeNS(ANDROID_NS, "id"))) {
            return root;
        }
        NodeList children = root.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element) {
                Element found = findById((Element) child, id);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static Element findByLabelFor(Element root, String targetId) {
        if (isLabelFor(root, targetId)) {
            return root;
        }
        NodeList children = root.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element) {
                Element found = findByLabelFor((Element) child, targetId);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static boolean isLabelFor(Element element, String targetId) {
        String labelFor = element.getAttributeNS(ANDROID_NS, "labelFor");
        return ("@+id/" + targetId).equals(labelFor) || ("@id/" + targetId).equals(labelFor);
    }

    private static boolean isTrue(Element element, String attr) {
        return "true".equals(element.getAttributeNS(ANDROID_NS, attr));
    }

    private static List<String> directChildIds(Element parent) {
        List<String> ids = new ArrayList<>();
        NodeList children = parent.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (!(child instanceof Element)) {
                continue;
            }
            String id = ((Element) child).getAttributeNS(ANDROID_NS, "id");
            if (id.startsWith("@+id/")) {
                ids.add(id.substring("@+id/".length()));
            }
        }
        return ids;
    }

    private static void assertNotInteractive(Element root) {
        String id = root.getAttributeNS(ANDROID_NS, "id");
        String label = id.isEmpty() ? root.getTagName() : id;
        assertThat(isTrue(root, "clickable"))
                .as("%s must not be clickable", label).isFalse();
        assertThat(isTrue(root, "focusable"))
                .as("%s must not be focusable", label).isFalse();
        assertThat(root.getAttributeNS(ANDROID_NS, "onClick"))
                .as("%s must not have onClick", label).isEmpty();
        NodeList children = root.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element) {
                assertNotInteractive((Element) child);
            }
        }
    }

    private static void collectTextAttributes(Element root, List<String> out) {
        if (root.hasAttributeNS(ANDROID_NS, "text")) {
            out.add(root.getAttributeNS(ANDROID_NS, "text"));
        }
        NodeList children = root.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child instanceof Element) {
                collectTextAttributes((Element) child, out);
            }
        }
    }
}
