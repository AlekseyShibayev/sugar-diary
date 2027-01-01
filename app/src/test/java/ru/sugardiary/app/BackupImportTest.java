package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class BackupImportTest {

    private static final ZoneId MOSCOW = ZoneId.of("Europe/Moscow");
    private static final long TIMESTAMP =
            Instant.parse("2026-12-30T19:00:00Z").toEpochMilli();
    private static final String VALID_MANIFEST =
            "{\"format\":\"sugar-diary-backup\",\"format_version\":1,"
                    + "\"app_version\":\"0.0.1\","
                    + "\"exported_at\":\"2026-12-30T22:00:00+03:00\","
                    + "\"time_zone_id\":\"Europe/Moscow\"}\n";
    private static final String VALID_SETTINGS =
            "{\"time_zone_id\":\"Europe/Moscow\","
                    + "\"records_list_fields\":{\"sugar\":true,\"food_carbs\":false,"
                    + "\"insulin_short\":true,\"insulin_long\":true,\"comment\":false},"
                    + "\"skip_discard_confirmation\":true,"
                    + "\"records_order\":\"newest_first\","
                    + "\"language\":\"ru\"}\n";
    private static final String EOF_MARKER = "\r\n";

    private static EntryRecord entry(long id, long timestamp) {
        EntryRecord entry = new EntryRecord();
        entry.id = id;
        entry.timestamp = timestamp;
        return entry;
    }

    private static BackupImport.BackupData read(Map<String, byte[]> files)
            throws BackupImport.InvalidBackupException {
        return BackupImport.read(new ByteArrayInputStream(zip(files)));
    }

    private static BackupImport.BackupData read(byte[] zip)
            throws BackupImport.InvalidBackupException {
        return BackupImport.read(new ByteArrayInputStream(zip));
    }

    private static Map<String, byte[]> validFiles(String csv) {
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put(BackupArchive.ENTRIES_FILE, csv.getBytes(StandardCharsets.UTF_8));
        files.put(BackupArchive.SETTINGS_FILE, VALID_SETTINGS.getBytes(StandardCharsets.UTF_8));
        files.put(BackupArchive.MANIFEST_FILE, VALID_MANIFEST.getBytes(StandardCharsets.UTF_8));
        return files;
    }

    private static Map<String, byte[]> validFiles() {
        String csv = "\uFEFF" + BackupArchive.CSV_HEADER + "\r\n";
        return validFiles(csv);
    }

    private static byte[] zip(Map<String, byte[]> files) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, byte[]> file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue());
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return out.toByteArray();
    }

    private static String csvRow(String... columns) {
        return String.join(";", columns) + EOF_MARKER;
    }

    private static String csvWithRow(String row) {
        return "\uFEFF" + BackupArchive.CSV_HEADER + "\r\n" + row;
    }

    private static void assertInvalid(Map<String, byte[]> files) {
        assertInvalid(zip(files));
    }

    private static void assertInvalid(byte[] zip) {
        assertThatThrownBy(() -> read(zip))
                .isInstanceOf(BackupImport.InvalidBackupException.class);
    }

    @Test
    public void readsArchiveCreatedByExportRoundTrip() throws Exception {
        EntryRecord first = entry(2, TIMESTAMP);
        first.comment = "Ужин; \"салат\"\nи хлеб";
        EntryRecord second = entry(5, TIMESTAMP + 60_000);
        second.sugar = 6.8;
        second.foodCarbs = 45.0;
        second.insulinShort = 4.0;
        second.insulinLong = 10.0;
        second.comment = "note";

        String fieldsJson = DiaryRepository.recordsListFieldsJson("10110");
        byte[] zip = BackupArchive.createZip(
                Arrays.asList(first, second), "Europe/Moscow", fieldsJson, true,
                "newest_last", "en", "0.0.1", TIMESTAMP, MOSCOW);

        BackupImport.BackupData data = read(zip);

        assertThat(data.timeZoneId).isEqualTo("Europe/Moscow");
        assertThat(data.recordsListFields).containsExactly(true, false, true, true, false);
        assertThat(data.skipDiscardConfirmation).isTrue();
        assertThat(data.recordsOrder).isEqualTo("newest_last");
        assertThat(data.language).isEqualTo("en");
        assertThat(data.entries).hasSize(2);
        EntryRecord restoredFirst = data.entries.get(0);
        assertThat(restoredFirst.id).isEqualTo(2L);
        assertThat(restoredFirst.timestamp).isEqualTo(TIMESTAMP);
        assertThat(restoredFirst.sugar).isNull();
        assertThat(restoredFirst.foodCarbs).isNull();
        assertThat(restoredFirst.insulinShort).isNull();
        assertThat(restoredFirst.insulinLong).isNull();
        assertThat(restoredFirst.comment).isEqualTo("Ужин; \"салат\"\nи хлеб");
        EntryRecord restoredSecond = data.entries.get(1);
        assertThat(restoredSecond.id).isEqualTo(5L);
        assertThat(restoredSecond.timestamp).isEqualTo(TIMESTAMP + 60_000);
        assertThat(restoredSecond.sugar).isEqualTo(6.8);
        assertThat(restoredSecond.foodCarbs).isEqualTo(45.0);
        assertThat(restoredSecond.insulinShort).isEqualTo(4.0);
        assertThat(restoredSecond.insulinLong).isEqualTo(10.0);
        assertThat(restoredSecond.comment).isEqualTo("note");
    }

    @Test
    public void parsesDatesInBackupTimeZone() throws Exception {
        String settings = "{\"time_zone_id\":\"Asia/Kolkata\","
                + "\"records_list_fields\":{\"sugar\":true,\"food_carbs\":true,"
                + "\"insulin_short\":true,\"insulin_long\":true,\"comment\":true},"
                + "\"skip_discard_confirmation\":false,"
                + "\"language\":\"en\"}\n";
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put(BackupArchive.ENTRIES_FILE, csvWithRow(
                csvRow("1", "30.12.2026", "22:00", "6,0", "", "", "", "")).getBytes(
                StandardCharsets.UTF_8));
        files.put(BackupArchive.SETTINGS_FILE, settings.getBytes(StandardCharsets.UTF_8));
        files.put(BackupArchive.MANIFEST_FILE, VALID_MANIFEST.getBytes(StandardCharsets.UTF_8));

        BackupImport.BackupData data = read(files);

        assertThat(data.timeZoneId).isEqualTo("Asia/Kolkata");
        assertThat(data.entries).hasSize(1);
        assertThat(data.entries.get(0).timestamp)
                .isEqualTo(Instant.parse("2026-12-30T16:30:00Z").toEpochMilli());
    }

    @Test
    public void acceptsEmptyBackupAndLfQuotedCsv() throws Exception {
        BackupImport.BackupData empty = read(validFiles());
        assertThat(empty.entries).isEmpty();

        String row = "\"7\";\"31.12.2026\";\"01:30\";\"35,0\";\"999\";"
                + "\"99\";\"1\";\"line 1\nline 2; \"\"quoted\"\"\"\n";
        Map<String, byte[]> files = validFiles("\uFEFF" + BackupArchive.CSV_HEADER + "\n" + row);
        BackupImport.BackupData data = read(files);
        assertThat(data.entries).hasSize(1);
        EntryRecord restored = data.entries.get(0);
        assertThat(restored.id).isEqualTo(7L);
        assertThat(restored.sugar).isEqualTo(35.0);
        assertThat(restored.foodCarbs).isEqualTo(999.0);
        assertThat(restored.insulinShort).isEqualTo(99.0);
        assertThat(restored.insulinLong).isEqualTo(1.0);
        assertThat(restored.comment).isEqualTo("line 1\nline 2; \"quoted\"");
        assertThat(restored.timestamp)
                .isEqualTo(Instant.parse("2026-12-30T22:30:00Z").toEpochMilli());
    }

    @Test
    public void rejectsNonZipOrIncompleteArchive() {
        assertInvalid("not a zip".getBytes(StandardCharsets.UTF_8));

        Map<String, byte[]> missingEntries = validFiles();
        missingEntries.remove(BackupArchive.ENTRIES_FILE);
        assertInvalid(missingEntries);

        Map<String, byte[]> missingSettings = validFiles();
        missingSettings.remove(BackupArchive.SETTINGS_FILE);
        assertInvalid(missingSettings);

        Map<String, byte[]> missingManifest = validFiles();
        missingManifest.remove(BackupArchive.MANIFEST_FILE);
        assertInvalid(missingManifest);

    }

    @Test
    public void rejectsInvalidManifest() {
        String[] badManifests = {
                "{",
                "{}",
                "{\"format\":\"other\",\"format_version\":1}",
                "{\"format\":\"sugar-diary-backup\",\"format_version\":2}",
                "{\"format\":\"sugar-diary-backup\",\"format_version\":\"1\"}",
                "{\"format\":\"sugar-diary-backup\",\"format_version\":1,"
                        + "\"time_zone_id\":\"Mars/Olympus\"}"
        };
        for (String manifest : badManifests) {
            Map<String, byte[]> files = validFiles();
            files.put(BackupArchive.MANIFEST_FILE, manifest.getBytes(StandardCharsets.UTF_8));
            assertInvalid(files);
        }
    }

    @Test
    public void missingRecordsOrderInOldBackupDefaultsToNewestFirst() throws Exception {
        String settings = "{\"time_zone_id\":\"Europe/Moscow\","
                + "\"records_list_fields\":{\"sugar\":true,\"food_carbs\":true,"
                + "\"insulin_short\":true,\"insulin_long\":true,\"comment\":true},"
                + "\"skip_discard_confirmation\":false,"
                + "\"language\":\"ru\"}\n";
        Map<String, byte[]> files = validFiles();
        files.put(BackupArchive.SETTINGS_FILE, settings.getBytes(StandardCharsets.UTF_8));

        BackupImport.BackupData data = read(files);

        assertThat(data.recordsOrder).isEqualTo(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
    }

    @Test
    public void rejectsInvalidRecordsOrder() {
        String[] badValues = {
                "\"oldest\"", "\"newest-first\"", "\"\"", "\"NEWEST_LAST\"",
                "\" newest_last\"", "1", "true", "null", "[]"
        };
        for (String badValue : badValues) {
            String settings = "{\"time_zone_id\":\"Europe/Moscow\","
                    + "\"records_list_fields\":{\"sugar\":true,\"food_carbs\":true,"
                    + "\"insulin_short\":true,\"insulin_long\":true,\"comment\":true},"
                    + "\"skip_discard_confirmation\":false,"
                    + "\"records_order\":" + badValue + ","
                    + "\"language\":\"ru\"}\n";
            Map<String, byte[]> files = validFiles();
            files.put(BackupArchive.SETTINGS_FILE, settings.getBytes(StandardCharsets.UTF_8));
            assertInvalid(files);
        }
    }

    @Test
    public void rejectsInvalidSettings() {
        String[] badSettings = {
                "{",
                "{}",
                "{\"time_zone_id\":\"Mars/Olympus\","
                        + "\"records_list_fields\":{\"sugar\":true,\"food_carbs\":true,"
                        + "\"insulin_short\":true,\"insulin_long\":true,\"comment\":true},"
                        + "\"skip_discard_confirmation\":false,\"language\":\"ru\"}",
                "{\"time_zone_id\":\"Europe/Moscow\","
                        + "\"records_list_fields\":{\"sugar\":false,\"food_carbs\":false,"
                        + "\"insulin_short\":false,\"insulin_long\":false,\"comment\":false},"
                        + "\"skip_discard_confirmation\":false,\"language\":\"ru\"}",
                "{\"time_zone_id\":\"Europe/Moscow\","
                        + "\"records_list_fields\":{"
                        + "\"skip_discard_confirmation\":false,\"language\":\"ru\"}",
                "{\"time_zone_id\":\"Europe/Moscow\","
                        + "\"records_list_fields\":{\"sugar\":true,\"food_carbs\":true,"
                        + "\"insulin_short\":true,\"insulin_long\":true,\"comment\":true},"
                        + "\"skip_discard_confirmation\":\"yes\",\"language\":\"ru\"}",
                "{\"time_zone_id\":\"Europe/Moscow\","
                        + "\"records_list_fields\":{\"sugar\":true,\"food_carbs\":true,"
                        + "\"insulin_short\":true,\"insulin_long\":true,\"comment\":true},"
                        + "\"skip_discard_confirmation\":false,\"language\":\"de\"}",
                "{\"time_zone_id\":\"Europe/Moscow\","
                        + "\"records_list_fields\":{\"sugar\":true,\"food_carbs\":true,"
                        + "\"insulin_short\":true,\"insulin_long\":true,\"comment\":true},"
                        + "\"skip_discard_confirmation\":false}"
        };
        for (String settings : badSettings) {
            Map<String, byte[]> files = validFiles();
            files.put(BackupArchive.SETTINGS_FILE, settings.getBytes(StandardCharsets.UTF_8));
            assertInvalid(files);
        }
    }

    @Test
    public void rejectsInvalidEntriesCsv() throws Exception {
        String header = BackupArchive.CSV_HEADER;
        String[] badCsvs = {
                "",
                "wrong header\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;30;4;10\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;30;4;10;note;extra\r\n",
                header + "\r\n0;30.12.2026;22:00;6,8;;;;\r\n",
                header + "\r\n-1;30.12.2026;22:00;6,8;;;;\r\n",
                header + "\r\nx;30.12.2026;22:00;6,8;;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;;;;\r\n"
                        + "1;30.12.2026;22:01;6,8;;;;\r\n",
                header + "\r\n1;31.02.2026;22:00;6,8;;;;\r\n",
                header + "\r\n1;30.12.2026;24:00;6,8;;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,85;;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;0,4;;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;35,1;;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;0;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;1000;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;30;0;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;30;100;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;30;;100;\r\n",
                header + "\r\n1;30.12.2026;22:00;;;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;;;;\"" + "a".repeat(501) + "\"\r\n",
                header + "\r\n1;01.01.1969;12:00;6,8;;;;\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;;;;\"unterminated\r\n",
                header + "\r\n1;30.12.2026;22:00;6,8;;;;\"bad\"quote\r\n"
        };
        for (String csv : badCsvs) {
            Map<String, byte[]> files = validFiles();
            files.put(BackupArchive.ENTRIES_FILE, csv.getBytes(StandardCharsets.UTF_8));
            assertInvalid(files);
        }
    }

    @Test
    public void rejectsInvalidUtf8Entries() {
        Map<String, byte[]> files = validFiles();
        byte[] invalidUtf8 = new byte[]{
                (byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a', (byte) 0xC3, (byte) 0x28
        };
        files.put(BackupArchive.ENTRIES_FILE, invalidUtf8);
        assertInvalid(files);
    }

    @Test
    public void rejectsOversizedMetadataEntry() {
        Map<String, byte[]> files = validFiles();
        byte[] huge = new byte[BackupImport.MAX_META_BYTES + 1];
        Arrays.fill(huge, (byte) ' ');
        files.put(BackupArchive.MANIFEST_FILE, huge);
        assertInvalid(files);
    }

    @Test
    public void ignoresUnknownZipEntries() throws Exception {
        Map<String, byte[]> files = validFiles();
        files.put("extra.txt", "ignored".getBytes(StandardCharsets.UTF_8));
        BackupImport.BackupData data = read(files);
        assertThat(data.entries).isEmpty();
    }
}
