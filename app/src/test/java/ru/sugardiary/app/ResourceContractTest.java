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
        assertThat(en.get("comment_collapse")).isEqualTo("Collapse");
        assertThat(ru.get("comment_collapse")).isEqualTo("Свернуть");
        assertThat(en.get("action_undo")).isEqualTo("Undo");
        assertThat(ru.get("action_undo")).isEqualTo("Отменить");
        assertThat(en.get("export_import")).isEqualTo("Export / Import");
        assertThat(ru.get("export_import")).isEqualTo("Экспорт / Импорт");
        assertThat(en.get("coming_later")).isEqualTo("Coming later");
        assertThat(ru.get("coming_later")).isEqualTo("Появится позже");
    }

    @Test
    public void settingsLayoutHasSectionsAndDisabledExportStub() throws Exception {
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
        assertThat(dataCard).isNotNull();
        assertNotInteractive(dataCard);

        Element stubRow = firstDescendant(dataCard, "LinearLayout");
        assertThat(stubRow).isNotNull();
        assertThat(stubRow.getAttributeNS(ANDROID_NS, "alpha")).isEqualTo("0.55");
        assertThat(isTrue(stubRow, "clickable")).isFalse();
        assertThat(isTrue(stubRow, "focusable")).isFalse();

        List<String> dataTexts = new ArrayList<>();
        collectTextAttributes(dataCard, dataTexts);
        assertThat(dataTexts).contains("@string/export_import", "@string/coming_later");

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
        Element chevron = firstDescendant(collapse, "ImageView");
        assertThat(chevron).isNotNull();
        assertThat(chevron.getAttributeNS(ANDROID_NS, "importantForAccessibility"))
                .isEqualTo("no");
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

    private static Element firstDescendant(Element root, String tagName) {
        NodeList nodes = root.getElementsByTagName(tagName);
        return nodes.getLength() == 0 ? null : (Element) nodes.item(0);
    }

    private static boolean isTrue(Element element, String attr) {
        return "true".equals(element.getAttributeNS(ANDROID_NS, attr));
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
