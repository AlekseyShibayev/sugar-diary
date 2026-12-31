package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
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
    public void legacyWriteStreamsContentAndRemovesPartialFileOnFailure() throws IOException {
        File downloads = temporaryFolder.newFolder("StreamingDownloads");
        byte[] payload = "streamed-zip".getBytes(StandardCharsets.UTF_8);

        String savedName = BackupFiles.writeUnique(downloads, BASE_NAME,
                out -> out.write(payload));
        assertThat(savedName).isEqualTo(BASE_NAME);
        assertThat(Files.readAllBytes(new File(downloads, savedName).toPath()))
                .isEqualTo(payload);

        assertThatThrownBy(() -> BackupFiles.writeUnique(downloads, BASE_NAME, out -> {
            out.write("partial".getBytes(StandardCharsets.UTF_8));
            throw new IOException("write failed");
        })).isInstanceOf(IOException.class);
        assertThat(new File(downloads,
                "30.12.2026_22.00_sugar-diary-backup (1).zip")).doesNotExist();

        String retriedName = BackupFiles.writeUnique(downloads, BASE_NAME,
                out -> out.write(payload));
        assertThat(retriedName)
                .isEqualTo("30.12.2026_22.00_sugar-diary-backup (1).zip");
    }

    @Test
    public void streamingZipWritesEntriesInOrderAndLeavesOutputStreamOpen()
            throws Exception {
        EntryRecord first = entry(2, TIMESTAMP);
        first.comment = "first";
        EntryRecord second = entry(1, TIMESTAMP);
        second.sugar = 6.8;
        second.foodCarbs = 30.0;
        second.insulinShort = 4.0;
        second.insulinLong = 10.0;
        second.comment = "second";
        EntryRecord third = entry(7, TIMESTAMP);
        third.comment = "third";

        final boolean[] closed = {false};
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        OutputStream tracked = new OutputStream() {
            @Override
            public void write(int b) {
                bytes.write(b);
            }

            @Override
            public void write(byte[] b, int off, int len) {
                bytes.write(b, off, len);
            }

            @Override
            public void close() {
                closed[0] = true;
            }
        };
        List<Long> visitedIds = new ArrayList<>();
        BackupArchive.EntrySource source = visitor -> {
            for (EntryRecord entry : Arrays.asList(first, second, third)) {
                visitedIds.add(entry.id);
                visitor.visit(entry);
            }
        };

        BackupArchive.writeZip(tracked, source, "Europe/Moscow",
                DiaryRepository.recordsListFieldsJson("10110"), true, "newest_first", "ru", "0.1.0",
                TIMESTAMP, MOSCOW);

        assertThat(closed[0]).isFalse();
        assertThat(visitedIds).containsExactly(2L, 1L, 7L);
        Map<String, byte[]> files = unzip(bytes.toByteArray());
        assertThat(files.keySet()).containsExactlyInAnyOrder(
                "entries.csv", "settings.json", "manifest.json");
        String csv = new String(files.get("entries.csv"), StandardCharsets.UTF_8);
        assertThat(csv.split("\r\n", -1)).containsExactly(
                "\uFEFFID;Дата;Время;Сахар, ммоль/л;Углеводы, г;"
                        + "Короткий инсулин, ед.;Длинный инсулин, ед.;Комментарий",
                "2;30.12.2026;22:00;;;;;first",
                "1;30.12.2026;22:00;6,8;30;4;10;second",
                "7;30.12.2026;22:00;;;;;third",
                "");
    }

    @Test
    public void streamingZipWritesLazilyBeforeReadingAllEntries() {
        final int totalEntries = 5000;
        final boolean[] closed = {false};
        OutputStream failing = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("stream failed");
            }

            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                throw new IOException("stream failed");
            }

            @Override
            public void close() {
                closed[0] = true;
            }
        };
        StringBuilder longComment = new StringBuilder(32 * 1024);
        Random random = new Random(42);
        for (int i = 0; i < 32 * 1024; i++) {
            longComment.append((char) ('a' + random.nextInt(26)));
        }
        String firstComment = longComment.toString();
        int[] visited = {0};
        BackupArchive.EntrySource source = visitor -> {
            for (int i = 0; i < totalEntries; i++) {
                EntryRecord entry = entry(i, TIMESTAMP + i);
                if (i == 0) {
                    entry.comment = firstComment;
                }
                visited[0]++;
                visitor.visit(entry);
            }
        };

        assertThatThrownBy(() -> BackupArchive.writeZip(failing, source, "Europe/Moscow",
                DiaryRepository.recordsListFieldsJson("10110"), true, "newest_first", "ru", "0.1.0",
                TIMESTAMP, MOSCOW))
                .isInstanceOf(IOException.class)
                .hasMessage("stream failed");
        assertThat(closed[0]).isFalse();
        assertThat(visited[0]).isLessThan(totalEntries);
    }

    @Test
    public void streamingZipPropagatesOutputStreamFailureAndLeavesOutputStreamOpen() {
        final boolean[] closed = {false};
        OutputStream failing = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("stream failed");
            }

            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                throw new IOException("stream failed");
            }

            @Override
            public void close() {
                closed[0] = true;
            }
        };
        BackupArchive.EntrySource source = visitor -> visitor.visit(entry(1, TIMESTAMP));

        assertThatThrownBy(() -> BackupArchive.writeZip(failing, source, "Europe/Moscow",
                DiaryRepository.recordsListFieldsJson("10110"), true, "newest_first", "ru", "0.1.0",
                TIMESTAMP, MOSCOW))
                .isInstanceOf(IOException.class)
                .hasMessage("stream failed");
        assertThat(closed[0]).isFalse();
    }

    @Test
    public void streamingZipOutputStreamFailureRemovesPartialFile() throws IOException {
        File downloads = temporaryFolder.newFolder("FailedStreamingZipDownloads");
        BackupArchive.EntrySource source = visitor -> {
            EntryRecord entry = entry(1, TIMESTAMP);
            entry.comment = "first";
            visitor.visit(entry);
        };

        assertThatThrownBy(() -> BackupFiles.writeUnique(downloads, BASE_NAME, out -> {
            OutputStream failing = new OutputStream() {
                @Override
                public void write(int b) throws IOException {
                    out.write(b);
                    throw new IOException("stream failed");
                }

                @Override
                public void write(byte[] b, int off, int len) throws IOException {
                    out.write(b, off, Math.min(len, 1));
                    throw new IOException("stream failed");
                }
            };
            BackupArchive.writeZip(failing, source, "Europe/Moscow",
                    DiaryRepository.recordsListFieldsJson("10110"), true, "newest_first", "ru",
                    "0.1.0", TIMESTAMP, MOSCOW);
        }))
                .isInstanceOf(IOException.class)
                .hasMessage("stream failed");
        assertThat(new File(downloads, BASE_NAME)).doesNotExist();
        assertThat(downloads.list()).isEmpty();
    }

    @Test
    public void streamingZipPropagatesSourceFailureAndLeavesOutputStreamOpen()
            throws Exception {
        final boolean[] closed = {false};
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        OutputStream tracked = new OutputStream() {
            @Override
            public void write(int b) {
                bytes.write(b);
            }

            @Override
            public void write(byte[] b, int off, int len) {
                bytes.write(b, off, len);
            }

            @Override
            public void close() {
                closed[0] = true;
            }
        };
        BackupArchive.EntrySource source = visitor -> {
            visitor.visit(entry(1, TIMESTAMP));
            throw new IOException("source failed");
        };

        assertThatThrownBy(() -> BackupArchive.writeZip(tracked, source, "Europe/Moscow",
                DiaryRepository.recordsListFieldsJson("10110"), true, "newest_first", "ru", "0.1.0",
                TIMESTAMP, MOSCOW))
                .isInstanceOf(IOException.class)
                .hasMessage("source failed");
        assertThat(closed[0]).isFalse();
    }

    @Test
    public void streamingZipFailureRemovesPartialFile() throws IOException {
        File downloads = temporaryFolder.newFolder("FailedStreamingDownloads");
        BackupArchive.EntrySource source = visitor -> {
            visitor.visit(entry(1, TIMESTAMP));
            throw new IOException("source failed");
        };

        assertThatThrownBy(() -> BackupFiles.writeUnique(downloads, BASE_NAME,
                out -> BackupArchive.writeZip(out, source, "Europe/Moscow",
                        DiaryRepository.recordsListFieldsJson("10110"), true, "newest_first", "ru",
                        "0.1.0", TIMESTAMP, MOSCOW)))
                .isInstanceOf(IOException.class)
                .hasMessage("source failed");
        assertThat(new File(downloads, BASE_NAME)).doesNotExist();
        assertThat(downloads.list()).isEmpty();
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
    public void zipContainsExpectedFilesAndValidJsonContent() throws Exception {
        EntryRecord entry = entry(7, TIMESTAMP);
        entry.sugar = 6.8;
        entry.foodCarbs = 30.0;
        entry.insulinShort = 4.0;
        entry.insulinLong = 10.0;
        entry.comment = "note";

        String fieldsJson = DiaryRepository.recordsListFieldsJson("10110");
        byte[] zip = BackupArchive.createZip(
                Arrays.asList(entry), "Europe/Moscow", fieldsJson, true,
                "newest_first", "ru", "0.1.0", TIMESTAMP, MOSCOW);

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
        JSONObject settingsJson = new JSONObject(settings);
        assertThat(keys(settingsJson)).containsExactlyInAnyOrder(
                "time_zone_id", "records_list_fields",
                "skip_discard_confirmation", "records_order", "language");
        assertThat(settingsJson.getString("time_zone_id")).isEqualTo("Europe/Moscow");
        assertThat(settingsJson.getBoolean("skip_discard_confirmation")).isTrue();
        assertThat(settingsJson.getString("records_order")).isEqualTo("newest_first");
        assertThat(settingsJson.getString("language")).isEqualTo("ru");
        JSONObject fields = settingsJson.getJSONObject("records_list_fields");
        assertThat(keys(fields)).containsExactlyInAnyOrder(
                "sugar", "food_carbs", "insulin_short", "insulin_long", "comment");
        assertThat(fields.getBoolean("sugar")).isTrue();
        assertThat(fields.getBoolean("food_carbs")).isFalse();
        assertThat(fields.getBoolean("insulin_short")).isTrue();
        assertThat(fields.getBoolean("insulin_long")).isTrue();
        assertThat(fields.getBoolean("comment")).isFalse();

        String manifest = new String(files.get("manifest.json"), StandardCharsets.UTF_8);
        JSONObject manifestJson = new JSONObject(manifest);
        assertThat(keys(manifestJson)).containsExactlyInAnyOrder(
                "format", "format_version", "app_version",
                "exported_at", "time_zone_id");
        assertThat(manifestJson.getString("format")).isEqualTo("sugar-diary-backup");
        assertThat(manifestJson.getLong("format_version")).isEqualTo(1L);
        assertThat(manifestJson.getString("app_version")).isEqualTo("0.1.0");
        assertThat(manifestJson.getString("exported_at"))
                .isEqualTo("2026-12-30T22:00:00+03:00");
        assertThat(manifestJson.getString("time_zone_id")).isEqualTo("Europe/Moscow");
    }

    @Test
    public void settingsJsonWritesRecordsOrderForBothOrders() throws Exception {
        String[] orders = {
                DiaryRepository.RECORDS_ORDER_NEWEST_FIRST,
                DiaryRepository.RECORDS_ORDER_NEWEST_LAST
        };
        for (String order : orders) {
            String settings = BackupArchive.buildSettingsJson(
                    "Europe/Moscow", DiaryRepository.recordsListFieldsJson("10110"),
                    true, order, "ru");
            assertThat(new JSONObject(settings).getString("records_order"))
                    .isEqualTo(order);

            byte[] zip = BackupArchive.createZip(
                    Collections.emptyList(), "Europe/Moscow",
                    DiaryRepository.recordsListFieldsJson("10110"), true,
                    order, "ru", "0.1.0", TIMESTAMP, MOSCOW);
            String zipSettings = new String(
                    unzip(zip).get("settings.json"), StandardCharsets.UTF_8);
            assertThat(new JSONObject(zipSettings).getString("records_order"))
                    .isEqualTo(order);
        }
    }

    @Test
    public void manifestExportedAtUsesZoneOffset() throws Exception {
        String manifest = BackupArchive.buildManifestJson(
                "1.2.3", Instant.parse("2026-07-01T12:00:00Z").toEpochMilli(),
                ZoneId.of("Asia/Kolkata"), "Asia/Kolkata");
        JSONObject manifestJson = new JSONObject(manifest);
        assertThat(manifestJson.getString("exported_at"))
                .isEqualTo("2026-07-01T17:30:00+05:30");
        assertThat(manifestJson.getString("app_version")).isEqualTo("1.2.3");
        assertThat(manifestJson.getString("time_zone_id")).isEqualTo("Asia/Kolkata");
    }

    @Test
    public void manifestJsonEscapesSpecialCharacters() throws Exception {
        String version = "a\"b\\c\n\u0001";
        JSONObject manifestJson = new JSONObject(BackupArchive.buildManifestJson(
                version, TIMESTAMP, MOSCOW, "Europe/Moscow"));
        assertThat(manifestJson.getString("app_version")).isEqualTo(version);
    }

    @Test
    public void settingsJsonEscapesTimeZoneAndLanguage() throws Exception {
        String timeZoneId = "Europe/\"Moscow\"\\\n\u0001";
        String language = "ru\"\\\n\u0002";
        String settings = BackupArchive.buildSettingsJson(
                timeZoneId, DiaryRepository.recordsListFieldsJson("10110"),
                false, "newest_first", language);
        JSONObject settingsJson = new JSONObject(settings);
        assertThat(settingsJson.getString("time_zone_id")).isEqualTo(timeZoneId);
        assertThat(settingsJson.getString("language")).isEqualTo(language);
        assertThat(settingsJson.getBoolean("skip_discard_confirmation")).isFalse();
    }

    @Test
    public void csvForEmptyEntriesContainsOnlyHeader() {
        String csv = BackupArchive.buildEntriesCsv(Collections.emptyList(), MOSCOW);
        assertThat(csv).isEqualTo(
                "\uFEFFID;Дата;Время;Сахар, ммоль/л;Углеводы, г;"
                        + "Короткий инсулин, ед.;Длинный инсулин, ед.;Комментарий\r\n");
        assertThat(csv.split("\r\n", -1)).hasSize(2);
    }

    @Test
    public void settingsJsonSurvivesInvalidOrMissingRecordsListFields() throws Exception {
        String[] invalidValues = {null, "", "not json", "[]", "null", "{\"sugar\":"};
        for (String value : invalidValues) {
            String settings = BackupArchive.buildSettingsJson(
                    "Europe/Moscow", value, true, "newest_first", "en");
            JSONObject settingsJson = new JSONObject(settings);
            assertThat(settingsJson.getString("time_zone_id")).isEqualTo("Europe/Moscow");
            assertThat(settingsJson.getString("language")).isEqualTo("en");
            JSONObject fields = settingsJson.getJSONObject("records_list_fields");
            assertThat(keys(fields)).containsExactlyInAnyOrder(
                    "sugar", "food_carbs", "insulin_short", "insulin_long", "comment");
            for (String key : keys(fields)) {
                assertThat(fields.get(key)).as("field %s for %s", key, value)
                        .isInstanceOf(Boolean.class);
            }
        }
    }

    @Test
    public void settingsJsonNormalizesSyntacticallyValidButSchemaInvalidFields() throws Exception {
        String[] invalidValues = {
                "{}",
                "{\"sugar\":true}",
                "{\"sugar\":false,\"food_carbs\":false,\"insulin_short\":false,"
                        + "\"insulin_long\":false,\"comment\":false}",
                "{\"sugar\":true,\"food_carbs\":true,\"insulin_short\":true,"
                        + "\"insulin_long\":true,\"comment\":true,\"extra\":true}",
                "{\"sugar\":\"true\",\"food_carbs\":true,\"insulin_short\":true,"
                        + "\"insulin_long\":true,\"comment\":true}"
        };
        String normalized = "{\"sugar\":true,\"food_carbs\":true,"
                + "\"insulin_short\":true,\"insulin_long\":true,"
                + "\"comment\":true}";
        for (String value : invalidValues) {
            String settings = BackupArchive.buildSettingsJson(
                    "Europe/Moscow", value, true, "newest_first", "en");
            assertThat(settings).contains("\"records_list_fields\": " + normalized + ",\n");
            JSONObject fields = new JSONObject(settings).getJSONObject("records_list_fields");
            assertThat(keys(fields)).containsExactlyInAnyOrder(
                    "sugar", "food_carbs", "insulin_short", "insulin_long", "comment");
        }
    }

    @Test
    public void settingsJsonPreservesValidRecordsListFieldsVerbatim() throws Exception {
        String fieldsJson = "{ \"sugar\": true, \"food_carbs\": false, "
                + "\"insulin_short\": true, \"insulin_long\": true, \"comment\": false }";
        String settings = BackupArchive.buildSettingsJson(
                "Europe/Moscow", fieldsJson, true, "newest_first", "ru");
        assertThat(settings).contains("\"records_list_fields\": " + fieldsJson + ",\n");
        JSONObject fields = new JSONObject(settings).getJSONObject("records_list_fields");
        assertThat(fields.getBoolean("sugar")).isTrue();
        assertThat(fields.getBoolean("food_carbs")).isFalse();
    }

    private static List<String> keys(JSONObject object) {
        List<String> keys = new ArrayList<>();
        Iterator<String> iterator = object.keys();
        while (iterator.hasNext()) {
            keys.add(iterator.next());
        }
        return keys;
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
}
