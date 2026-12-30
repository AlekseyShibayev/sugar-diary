package ru.sugardiary.app;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Builds Sugar Diary backup file names and ZIP archive contents without
 * depending on Android APIs, so the format can be verified with unit tests.
 */
final class BackupArchive {

    static final String BACKUP_FORMAT = "sugar-diary-backup";
    static final int FORMAT_VERSION = 1;
    static final String ENTRIES_FILE = "entries.csv";
    static final String SETTINGS_FILE = "settings.json";
    static final String MANIFEST_FILE = "manifest.json";

    private static final String CSV_HEADER =
            "ID;Дата;Время;Сахар, ммоль/л;Углеводы, г;Короткий инсулин, ед.;"
                    + "Длинный инсулин, ед.;Комментарий";
    private static final String LINE_END = "\r\n";
    private static final String UTF8_BOM = "\uFEFF";
    private static final DateTimeFormatter FILE_NAME_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy_HH.mm", Locale.US);
    private static final DateTimeFormatter CSV_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.US);
    private static final DateTimeFormatter CSV_TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm", Locale.US);
    private static final DateTimeFormatter EXPORTED_AT_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);

    private BackupArchive() {
    }

    static String baseFileName(long timestampMillis, ZoneId zone) {
        ZonedDateTime time = Instant.ofEpochMilli(timestampMillis).atZone(zone);
        return FILE_NAME_FORMAT.format(time) + "_sugar-diary-backup.zip";
    }

    static String uniqueFileName(String baseName, Predicate<String> exists) {
        if (!exists.test(baseName)) {
            return baseName;
        }
        int dot = baseName.lastIndexOf('.');
        String stem = dot >= 0 ? baseName.substring(0, dot) : baseName;
        String extension = dot >= 0 ? baseName.substring(dot) : "";
        for (int index = 1; ; index++) {
            String candidate = stem + " (" + index + ")" + extension;
            if (!exists.test(candidate)) {
                return candidate;
            }
        }
    }

    static String buildEntriesCsv(List<EntryRecord> entries, ZoneId zone) {
        List<EntryRecord> sorted = new ArrayList<>();
        if (entries != null) {
            sorted.addAll(entries);
        }
        sorted.sort(Comparator.comparingLong((EntryRecord entry) -> entry.timestamp)
                .thenComparingLong(entry -> entry.id));

        StringBuilder csv = new StringBuilder();
        csv.append(UTF8_BOM).append(CSV_HEADER).append(LINE_END);
        for (EntryRecord entry : sorted) {
            ZonedDateTime time = Instant.ofEpochMilli(entry.timestamp).atZone(zone);
            csv.append(escapeCsv(String.valueOf(entry.id))).append(';')
                    .append(escapeCsv(CSV_DATE_FORMAT.format(time))).append(';')
                    .append(escapeCsv(CSV_TIME_FORMAT.format(time))).append(';')
                    .append(escapeCsv(formatSugar(entry.sugar))).append(';')
                    .append(escapeCsv(formatWhole(entry.foodCarbs))).append(';')
                    .append(escapeCsv(formatWhole(entry.insulinShort))).append(';')
                    .append(escapeCsv(formatWhole(entry.insulinLong))).append(';')
                    .append(escapeCsv(entry.comment == null ? "" : entry.comment))
                    .append(LINE_END);
        }
        return csv.toString();
    }

    static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.indexOf(';') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }

    private static String formatSugar(Double value) {
        if (value == null) {
            return "";
        }
        long tenths = Math.round(value * 10.0);
        long whole = tenths / 10;
        long fraction = Math.abs(tenths % 10);
        return whole + "," + fraction;
    }

    private static String formatWhole(Double value) {
        if (value == null) {
            return "";
        }
        return String.valueOf(Math.round(value));
    }

    static String buildSettingsJson(String timeZoneId, String recordsListFieldsJson,
                                    boolean skipDiscardConfirmation, String language) {
        return "{\n"
                + "  \"time_zone_id\": " + jsonString(timeZoneId) + ",\n"
                + "  \"records_list_fields\": " + recordsListFieldsJson + ",\n"
                + "  \"skip_discard_confirmation\": "
                + skipDiscardConfirmation + ",\n"
                + "  \"language\": " + jsonString(language) + "\n"
                + "}\n";
    }

    static String buildManifestJson(String appVersion, long exportedAtMillis,
                                    ZoneId zone, String timeZoneId) {
        ZonedDateTime exportedAt = Instant.ofEpochMilli(exportedAtMillis).atZone(zone);
        return "{\n"
                + "  \"format\": " + jsonString(BACKUP_FORMAT) + ",\n"
                + "  \"format_version\": " + FORMAT_VERSION + ",\n"
                + "  \"app_version\": " + jsonString(appVersion) + ",\n"
                + "  \"exported_at\": "
                + jsonString(EXPORTED_AT_FORMAT.format(exportedAt)) + ",\n"
                + "  \"time_zone_id\": " + jsonString(timeZoneId) + "\n"
                + "}\n";
    }

    static byte[] createZip(List<EntryRecord> entries, String timeZoneId,
                            String recordsListFieldsJson, boolean skipDiscardConfirmation,
                            String language, String appVersion,
                            long exportedAtMillis, ZoneId zone) throws IOException {
        String csv = buildEntriesCsv(entries, zone);
        String settings = buildSettingsJson(timeZoneId, recordsListFieldsJson,
                skipDiscardConfirmation, language);
        String manifest = buildManifestJson(appVersion, exportedAtMillis, zone, timeZoneId);

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            putEntry(zip, ENTRIES_FILE, csv, exportedAtMillis);
            putEntry(zip, SETTINGS_FILE, settings, exportedAtMillis);
            putEntry(zip, MANIFEST_FILE, manifest, exportedAtMillis);
        }
        return bytes.toByteArray();
    }

    private static void putEntry(ZipOutputStream zip, String name, String content,
                                 long timestampMillis) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(timestampMillis);
        zip.putNextEntry(entry);
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    static String jsonString(String value) {
        if (value == null) {
            return "\"\"";
        }
        StringBuilder out = new StringBuilder(value.length() + 2);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    out.append("\\\"");
                    break;
                case '\\':
                    out.append("\\\\");
                    break;
                case '\b':
                    out.append("\\b");
                    break;
                case '\f':
                    out.append("\\f");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        out.append(String.format(Locale.US, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                    break;
            }
        }
        out.append('"');
        return out.toString();
    }
}
