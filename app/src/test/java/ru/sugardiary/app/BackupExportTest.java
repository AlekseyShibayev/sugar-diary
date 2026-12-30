package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class BackupExportTest {

    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");
    private static final long TIMESTAMP =
            Instant.parse("2026-12-30T19:00:00Z").toEpochMilli();
    private static final String BASE_NAME = "30.12.2026_22.00_sugar-diary-backup.zip";

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private static EntryRecord entry(long id, long timestamp) {
        EntryRecord entry = new EntryRecord();
        entry.id = id;
        entry.timestamp = timestamp;
        return entry;
    }

    @Test
    public void fileNameUsesAppTimeZone() {
        assertThat(BackupArchive.baseFileName(TIMESTAMP, MOSCOW))
                .isEqualTo(BASE_NAME);
        assertThat(BackupArchive.baseFileName(
                Instant.parse("2026-12-30T22:30:00Z").toEpochMilli(), MOSCOW))
                .isEqualTo("31.12.2026_01.30_sugar-diary-backup.zip");
    }

    @Test
    public void fileNameAddsSuffixBeforeExtensionForCollisions() {
        Set<String> existing = new LinkedHashSet<>(Arrays.asList(
                BASE_NAME, "30.12.2026_22.00_sugar-diary-backup (1).zip"));
        assertThat(BackupArchive.uniqueFileName(BASE_NAME, existing::contains))
                .isEqualTo("30.12.2026_22.00_sugar-diary-backup (2).zip");
        assertThat(BackupArchive.uniqueFileName(BASE_NAME, name -> false))
                .isEqualTo(BASE_NAME);
    }

    @Test
    public void savedNameValidationRejectsMissingValue() throws IOException {
        assertThat(BackupFiles.verifiedSavedName(
                "30.12.2026_22.00_sugar-diary-backup (1).zip"))
                .isEqualTo("30.12.2026_22.00_sugar-diary-backup (1).zip");
        assertThatThrownBy(() -> BackupFiles.verifiedSavedName(null))
                .isInstanceOf(IOException.class);
        assertThatThrownBy(() -> BackupFiles.verifiedSavedName(""))
                .isInstanceOf(IOException.class);
    }

    @Test
    public void legacyWriteHandlesCollisionsAndReturnsActualName() throws IOException {
        File downloads = temporaryFolder.newFolder("Downloads");
        byte[] oldFirst = "old-1".getBytes(StandardCharsets.UTF_8);
        byte[] oldSecond = "old-2".getBytes(StandardCharsets.UTF_8);
        Files.write(new File(downloads, BASE_NAME).toPath(), oldFirst);
        Files.write(new File(downloads,
                "30.12.2026_22.00_sugar-diary-backup (1).zip").toPath(), oldSecond);

        byte[] payload = "new-zip".getBytes(StandardCharsets.UTF_8);
        String savedName = BackupFiles.writeUnique(downloads, BASE_NAME, payload);

        String expected = "30.12.2026_22.00_sugar-diary-backup (2).zip";
        assertThat(savedName).isEqualTo(expected);
        File target = new File(downloads, savedName);
        assertThat(target.isFile()).isTrue();
        assertThat(Files.readAllBytes(target.toPath())).isEqualTo(payload);
        assertThat(Files.readAllBytes(new File(downloads, BASE_NAME).toPath()))
                .isEqualTo(oldFirst);
        assertThat(Files.readAllBytes(new File(downloads,
                "30.12.2026_22.00_sugar-diary-backup (1).zip").toPath()))
                .isEqualTo(oldSecond);

        String nextName = BackupFiles.writeUnique(downloads, BASE_NAME, payload);
        assertThat(nextName).isEqualTo(
                "30.12.2026_22.00_sugar-diary-backup (3).zip");
        assertThat(new File(downloads, nextName).isFile()).isTrue();
    }

    @Test
    public void legacyWriteCreatesMissingDirectoryAndReturnsBaseName() throws IOException {
        File downloads = new File(temporaryFolder.getRoot(), "nested/Downloads");
        assertThat(downloads.exists()).isFalse();

        byte[] payload = "zip".getBytes(StandardCharsets.UTF_8);
        String savedName = BackupFiles.writeUnique(downloads, BASE_NAME, payload);

        assertThat(savedName).isEqualTo(BASE_NAME);
        assertThat(Files.readAllBytes(new File(downloads, savedName).toPath()))
                .isEqualTo(payload);
    }

    @Test
    public void legacyWriteFailsWhenTargetPathIsNotDirectory() throws IOException {
        File notDirectory = temporaryFolder.newFile("Downloads");

        assertThatThrownBy(() -> BackupFiles.writeUnique(notDirectory, BASE_NAME,
                new byte[]{1}))
                .isInstanceOf(IOException.class);
    }

    @Test
    public void csvContainsBomHeaderCrlfEscapingAndAscendingOrder() {
        EntryRecord later = entry(5, Instant.parse("2026-12-30T19:05:00Z").toEpochMilli());
        later.sugar = 6.0;
        later.foodCarbs = 45.0;
        later.insulinShort = 4.0;
        later.insulinLong = null;
        later.comment = "Ужин; \"салат\"\nи хлеб";

        EntryRecord tieFirst = entry(1, TIMESTAMP);
        tieFirst.comment = "a";

        EntryRecord tieSecond = entry(2, TIMESTAMP);
        tieSecond.sugar = 6.8;
        tieSecond.foodCarbs = 30.0;
        tieSecond.insulinShort = null;
        tieSecond.insulinLong = 10.0;

        String csv = BackupArchive.buildEntriesCsv(
                Arrays.asList(later, tieSecond, tieFirst), MOSCOW);

        assertThat(csv).startsWith("\uFEFFID;Дата;Время;Сахар, ммоль/л;Углеводы, г;"
                + "Короткий инсулин, ед.;Длинный инсулин, ед.;Комментарий\r\n");
        assertThat(csv).endsWith("\r\n");
        assertThat(csv.split("\r\n", -1)).containsExactly(
                "\uFEFFID;Дата;Время;Сахар, ммоль/л;Углеводы, г;"
                        + "Короткий инсулин, ед.;Длинный инсулин, ед.;Комментарий",
                "1;30.12.2026;22:00;;;;;a",
                "2;30.12.2026;22:00;6,8;30;;10;",
                "5;30.12.2026;22:05;6,0;45;4;;\"Ужин; \"\"салат\"\"\nи хлеб\"",
                "");
    }

    @Test
    public void zipContainsExpectedFilesAndValidJsonContent() throws IOException {
        EntryRecord entry = entry(7, TIMESTAMP);
        entry.sugar = 6.8;
        entry.foodCarbs = 30.0;
        entry.insulinShort = 4.0;
        entry.insulinLong = 10.0;
        entry.comment = "note";

        String fieldsJson = DiaryRepository.recordsListFieldsJson("10110");
        byte[] zip = BackupArchive.createZip(
                Arrays.asList(entry), "Europe/Moscow", fieldsJson, true,
                "ru", "0.1.0", TIMESTAMP, MOSCOW);

        Map<String, byte[]> files = unzip(zip);
        assertThat(files.keySet()).containsExactlyInAnyOrder(
                "entries.csv", "settings.json", "manifest.json");

        byte[] csvBytes = files.get("entries.csv");
        assertThat(csvBytes[0]).isEqualTo((byte) 0xEF);
        assertThat(csvBytes[1]).isEqualTo((byte) 0xBB);
        assertThat(csvBytes[2]).isEqualTo((byte) 0xBF);
        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("\uFEFFID;");
        assertThat(csv).contains("7;30.12.2026;22:00;6,8;30;4;10;note\r\n");

        String settings = new String(files.get("settings.json"), StandardCharsets.UTF_8);
        Map<String, Object> settingsJson = jsonObject(settings);
        assertThat(settingsJson).containsOnlyKeys(
                "time_zone_id", "records_list_fields",
                "skip_discard_confirmation", "language");
        assertThat(settingsJson.get("time_zone_id")).isEqualTo("Europe/Moscow");
        assertThat(settingsJson.get("skip_discard_confirmation")).isEqualTo(true);
        assertThat(settingsJson.get("language")).isEqualTo("ru");
        Map<String, Object> fields = jsonObjectFromValue(
                settingsJson.get("records_list_fields"));
        assertThat(fields).containsOnlyKeys(
                "sugar", "food_carbs", "insulin_short", "insulin_long", "comment");
        assertThat(fields).containsEntry("sugar", true)
                .containsEntry("food_carbs", false)
                .containsEntry("insulin_short", true)
                .containsEntry("insulin_long", true)
                .containsEntry("comment", false);

        String manifest = new String(files.get("manifest.json"), StandardCharsets.UTF_8);
        Map<String, Object> manifestJson = jsonObject(manifest);
        assertThat(manifestJson).containsOnlyKeys(
                "format", "format_version", "app_version",
                "exported_at", "time_zone_id");
        assertThat(manifestJson.get("format")).isEqualTo("sugar-diary-backup");
        assertThat(manifestJson.get("format_version")).isEqualTo(1L);
        assertThat(manifestJson.get("app_version")).isEqualTo("0.1.0");
        assertThat(manifestJson.get("exported_at"))
                .isEqualTo("2026-12-30T22:00:00+03:00");
        assertThat(manifestJson.get("time_zone_id")).isEqualTo("Europe/Moscow");
    }

    @Test
    public void manifestExportedAtUsesZoneOffset() {
        String manifest = BackupArchive.buildManifestJson(
                "1.2.3", Instant.parse("2026-07-01T12:00:00Z").toEpochMilli(),
                ZoneId.of("Asia/Kolkata"), "Asia/Kolkata");
        Map<String, Object> manifestJson = jsonObject(manifest);
        assertThat(manifestJson.get("exported_at"))
                .isEqualTo("2026-07-01T17:30:00+05:30");
        assertThat(manifestJson.get("app_version")).isEqualTo("1.2.3");
        assertThat(manifestJson.get("time_zone_id")).isEqualTo("Asia/Kolkata");
    }

    @Test
    public void jsonStringsEscapeSpecialCharacters() {
        assertThat(BackupArchive.jsonString("a\"b\\c\n\u0001"))
                .isEqualTo("\"a\\\"b\\\\c\\n\\u0001\"");
        assertThat(jsonArray("[" + BackupArchive.jsonString("a\"b\\c\n\u0001") + "]"))
                .containsExactly("a\"b\\c\n\u0001");
    }

    private static Map<String, Object> jsonObject(String text) {
        Object parsed = new JsonParser(text).parseDocument();
        assertThat(parsed).as("JSON object").isInstanceOf(Map.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) parsed;
        return map;
    }

    private static Map<String, Object> jsonObjectFromValue(Object value) {
        assertThat(value).as("JSON object value").isInstanceOf(Map.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) value;
        return map;
    }

    private static List<Object> jsonArray(String text) {
        Object parsed = new JsonParser(text).parseDocument();
        assertThat(parsed).as("JSON array").isInstanceOf(List.class);
        @SuppressWarnings("unchecked")
        List<Object> list = (List<Object>) parsed;
        return list;
    }

    private static Map<String, byte[]> unzip(byte[] zip) throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(
                new ByteArrayInputStream(zip), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[1024];
                int read;
                while ((read = in.read(buffer)) >= 0) {
                    out.write(buffer, 0, read);
                }
                files.put(entry.getName(), out.toByteArray());
                in.closeEntry();
            }
        }
        return files;
    }

    /**
     * Minimal strict JSON parser for unit tests (android.jar org.json is not available
     * in plain JVM tests). Throws AssertionError on any malformed JSON.
     */
    private static final class JsonParser {
        private final String text;
        private int pos;

        JsonParser(String text) {
            this.text = text;
        }

        Object parseDocument() {
            Object value = parseValue();
            skipWhitespace();
            if (pos != text.length()) {
                throw error("Trailing characters");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (pos >= text.length()) {
                throw error("Unexpected end of JSON");
            }
            char c = text.charAt(pos);
            switch (c) {
                case '{':
                    return parseObject();
                case '[':
                    return parseArray();
                case '"':
                    return parseString();
                case 't':
                    expectLiteral("true");
                    return Boolean.TRUE;
                case 'f':
                    expectLiteral("false");
                    return Boolean.FALSE;
                case 'n':
                    expectLiteral("null");
                    return null;
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        return parseNumber();
                    }
                    throw error("Unexpected character '" + c + "'");
            }
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> result = new LinkedHashMap<>();
            pos++;
            skipWhitespace();
            if (consumeIf('}')) {
                return result;
            }
            while (true) {
                skipWhitespace();
                if (pos >= text.length() || text.charAt(pos) != '"') {
                    throw error("Object key expected");
                }
                String key = parseString();
                skipWhitespace();
                if (!consumeIf(':')) {
                    throw error("':' expected");
                }
                Object value = parseValue();
                if (result.containsKey(key)) {
                    throw error("Duplicate key " + key);
                }
                result.put(key, value);
                skipWhitespace();
                if (consumeIf(',')) {
                    continue;
                }
                if (consumeIf('}')) {
                    return result;
                }
                throw error("',' or '}' expected");
            }
        }

        private List<Object> parseArray() {
            List<Object> result = new ArrayList<>();
            pos++;
            skipWhitespace();
            if (consumeIf(']')) {
                return result;
            }
            while (true) {
                result.add(parseValue());
                skipWhitespace();
                if (consumeIf(',')) {
                    continue;
                }
                if (consumeIf(']')) {
                    return result;
                }
                throw error("',' or ']' expected");
            }
        }

        private String parseString() {
            if (!consumeIf('"')) {
                throw error("String expected");
            }
            StringBuilder out = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') {
                    return out.toString();
                }
                if (c == '\\') {
                    if (pos >= text.length()) {
                        throw error("Unterminated escape");
                    }
                    char escaped = text.charAt(pos++);
                    switch (escaped) {
                        case '"':
                        case '\\':
                        case '/':
                            out.append(escaped);
                            break;
                        case 'b':
                            out.append('\b');
                            break;
                        case 'f':
                            out.append('\f');
                            break;
                        case 'n':
                            out.append('\n');
                            break;
                        case 'r':
                            out.append('\r');
                            break;
                        case 't':
                            out.append('\t');
                            break;
                        case 'u':
                            if (pos + 4 > text.length()) {
                                throw error("Invalid unicode escape");
                            }
                            String hex = text.substring(pos, pos + 4);
                            if (!hex.matches("[0-9a-fA-F]{4}")) {
                                throw error("Invalid unicode escape");
                            }
                            out.append((char) Integer.parseInt(hex, 16));
                            pos += 4;
                            break;
                        default:
                            throw error("Invalid escape");
                    }
                } else if (c < 0x20) {
                    throw error("Unescaped control character");
                } else {
                    out.append(c);
                }
            }
            throw error("Unterminated string");
        }

        private Object parseNumber() {
            int start = pos;
            if (consumeIf('-')) {
                if (pos >= text.length()) {
                    throw error("Invalid number");
                }
            }
            if (!consumeDigits()) {
                throw error("Invalid number");
            }
            boolean floating = false;
            if (consumeIf('.')) {
                floating = true;
                if (!consumeDigits()) {
                    throw error("Invalid number");
                }
            }
            if (pos < text.length()
                    && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                floating = true;
                pos++;
                if (pos < text.length()
                        && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                    pos++;
                }
                if (!consumeDigits()) {
                    throw error("Invalid number");
                }
            }
            String number = text.substring(start, pos);
            try {
                return floating ? (Object) Double.parseDouble(number)
                        : (Object) Long.parseLong(number);
            } catch (NumberFormatException e) {
                throw error("Invalid number");
            }
        }

        private boolean consumeDigits() {
            int start = pos;
            while (pos < text.length() && Character.isDigit(text.charAt(pos))) {
                pos++;
            }
            return pos > start;
        }

        private void expectLiteral(String literal) {
            if (!text.startsWith(literal, pos)) {
                throw error("Expected " + literal);
            }
            pos += literal.length();
        }

        private boolean consumeIf(char expected) {
            if (pos < text.length() && text.charAt(pos) == expected) {
                pos++;
                return true;
            }
            return false;
        }

        private void skipWhitespace() {
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private AssertionError error(String message) {
            return new AssertionError(message + " at position " + pos
                    + " in: " + text);
        }
    }
}
