package ru.sugardiary.app;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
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

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONStringer;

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

    static final String CSV_HEADER =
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

    @FunctionalInterface
    interface EntryVisitor {
        void visit(EntryRecord entry) throws IOException;
    }

    @FunctionalInterface
    interface EntrySource {
        void visitEntries(EntryVisitor visitor) throws IOException;
    }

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
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            writeEntriesCsv(bytes, listSource(entries), zone);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot build entries CSV", e);
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    static void writeEntriesCsv(OutputStream out, EntrySource source, ZoneId zone)
            throws IOException {
        Writer writer = new BufferedWriter(
                new OutputStreamWriter(out, StandardCharsets.UTF_8), 8192);
        writeEntriesCsv(writer, source, zone);
        writer.flush();
    }

    private static void writeEntriesCsv(Writer writer, EntrySource source, ZoneId zone)
            throws IOException {
        writer.write(UTF8_BOM);
        writer.write(CSV_HEADER);
        writer.write(LINE_END);
        source.visitEntries(entry -> {
            ZonedDateTime time = Instant.ofEpochMilli(entry.timestamp).atZone(zone);
            StringBuilder row = new StringBuilder(96);
            row.append(escapeCsv(String.valueOf(entry.id))).append(';')
                    .append(escapeCsv(CSV_DATE_FORMAT.format(time))).append(';')
                    .append(escapeCsv(CSV_TIME_FORMAT.format(time))).append(';')
                    .append(escapeCsv(formatSugar(entry.sugar))).append(';')
                    .append(escapeCsv(formatWhole(entry.foodCarbs))).append(';')
                    .append(escapeCsv(formatWhole(entry.insulinShort))).append(';')
                    .append(escapeCsv(formatWhole(entry.insulinLong))).append(';')
                    .append(escapeCsv(entry.comment == null ? "" : entry.comment))
                    .append(LINE_END);
            writer.write(row.toString());
        });
    }

    private static EntrySource listSource(List<EntryRecord> entries) {
        List<EntryRecord> sorted = new ArrayList<>();
        if (entries != null) {
            sorted.addAll(entries);
        }
        sorted.sort(Comparator.comparingLong((EntryRecord entry) -> entry.timestamp)
                .thenComparingLong(entry -> entry.id));
        return visitor -> {
            for (EntryRecord entry : sorted) {
                visitor.visit(entry);
            }
        };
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
                                    boolean skipDiscardConfirmation, String recordsOrder,
                                    String language) {
        String fieldsJson = DiaryRepository.recordsListFieldsJson(recordsListFieldsJson);
        return "{\n"
                + "  \"time_zone_id\": " + JSONObject.quote(timeZoneId) + ",\n"
                + "  \"records_list_fields\": " + fieldsJson + ",\n"
                + "  \"skip_discard_confirmation\": "
                + skipDiscardConfirmation + ",\n"
                + "  \"records_order\": " + JSONObject.quote(recordsOrder) + ",\n"
                + "  \"language\": " + JSONObject.quote(language) + "\n"
                + "}\n";
    }

    static String buildManifestJson(String appVersion, long exportedAtMillis,
                                    ZoneId zone, String timeZoneId) {
        ZonedDateTime exportedAt = Instant.ofEpochMilli(exportedAtMillis).atZone(zone);
        try {
            JSONStringer json = new JSONStringer();
            json.object()
                    .key("format").value(BACKUP_FORMAT)
                    .key("format_version").value(FORMAT_VERSION)
                    .key("app_version").value(appVersion)
                    .key("exported_at").value(EXPORTED_AT_FORMAT.format(exportedAt))
                    .key("time_zone_id").value(timeZoneId)
                    .endObject();
            return json.toString() + "\n";
        } catch (JSONException e) {
            throw new IllegalStateException("Cannot build backup manifest", e);
        }
    }

    static byte[] createZip(List<EntryRecord> entries, String timeZoneId,
                            String recordsListFieldsJson, boolean skipDiscardConfirmation,
                            String recordsOrder, String language, String appVersion,
                            long exportedAtMillis, ZoneId zone) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        writeZip(bytes, listSource(entries), timeZoneId, recordsListFieldsJson,
                skipDiscardConfirmation, recordsOrder, language, appVersion,
                exportedAtMillis, zone);
        return bytes.toByteArray();
    }

    static void writeZip(OutputStream out, EntrySource source, String timeZoneId,
                         String recordsListFieldsJson, boolean skipDiscardConfirmation,
                         String recordsOrder, String language, String appVersion,
                         long exportedAtMillis, ZoneId zone) throws IOException {
        String settings = buildSettingsJson(timeZoneId, recordsListFieldsJson,
                skipDiscardConfirmation, recordsOrder, language);
        String manifest = buildManifestJson(appVersion, exportedAtMillis, zone, timeZoneId);

        OutputStream nonClosing = new FilterOutputStream(out) {
            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                out.write(b, off, len);
            }

            @Override
            public void close() throws IOException {
                flush();
            }
        };
        try (ZipOutputStream zip = new ZipOutputStream(nonClosing, StandardCharsets.UTF_8)) {
            ZipEntry entriesEntry = new ZipEntry(ENTRIES_FILE);
            entriesEntry.setTime(exportedAtMillis);
            zip.putNextEntry(entriesEntry);
            writeEntriesCsv(zip, source, zone);
            zip.closeEntry();
            putEntry(zip, SETTINGS_FILE, settings, exportedAtMillis);
            putEntry(zip, MANIFEST_FILE, manifest, exportedAtMillis);
        }
    }

    private static void putEntry(ZipOutputStream zip, String name, String content,
                                 long timestampMillis) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(timestampMillis);
        zip.putNextEntry(entry);
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
