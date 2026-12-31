package ru.sugardiary.app;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Parses and validates a Sugar Diary backup ZIP without depending on Android
 * APIs, so archive handling can be verified with unit tests.
 */
final class BackupImport {

    static final int MAX_META_BYTES = 256 * 1024;
    static final int MAX_ENTRIES_BYTES = 64 * 1024 * 1024;
    static final int MAX_UNKNOWN_ENTRY_BYTES = 1024 * 1024;
    static final int MAX_ENTRY_COUNT = 100_000;

    private static final Pattern SUGAR_PATTERN =
            Pattern.compile("([0-9]+)(?:[.,]([0-9]))?");
    private static final Pattern WHOLE_PATTERN = Pattern.compile("[0-9]+");
    private static final Pattern DATE_PATTERN =
            Pattern.compile("([0-9]{2})\\.([0-9]{2})\\.([0-9]{4})");
    private static final Pattern TIME_PATTERN =
            Pattern.compile("([0-9]{2}):([0-9]{2})");

    static final class InvalidBackupException extends Exception {
        InvalidBackupException(String message) {
            super(message);
        }

        InvalidBackupException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    static final class BackupData {
        final List<EntryRecord> entries;
        final String timeZoneId;
        final boolean[] recordsListFields;
        final boolean skipDiscardConfirmation;
        final String recordsOrder;
        final String language;

        BackupData(List<EntryRecord> entries, String timeZoneId,
                   boolean[] recordsListFields, boolean skipDiscardConfirmation,
                   String recordsOrder, String language) {
            this.entries = entries;
            this.timeZoneId = timeZoneId;
            this.recordsListFields = recordsListFields;
            this.skipDiscardConfirmation = skipDiscardConfirmation;
            this.recordsOrder = recordsOrder;
            this.language = language;
        }
    }

    private BackupImport() {
    }

    static BackupData read(InputStream input) throws InvalidBackupException {
        if (input == null) {
            throw new InvalidBackupException("Backup input stream is unavailable");
        }
        Map<String, byte[]> files = readZipEntries(input);
        byte[] manifestBytes = files.get(BackupArchive.MANIFEST_FILE);
        byte[] settingsBytes = files.get(BackupArchive.SETTINGS_FILE);
        byte[] entriesBytes = files.get(BackupArchive.ENTRIES_FILE);
        if (manifestBytes == null || settingsBytes == null || entriesBytes == null) {
            throw new InvalidBackupException("Backup archive is incomplete");
        }

        validateManifest(manifestBytes);
        Settings settings = parseSettings(settingsBytes);
        ZoneId zone;
        try {
            zone = ZoneId.of(settings.timeZoneId);
        } catch (DateTimeException e) {
            throw new InvalidBackupException("Invalid time zone", e);
        }
        List<EntryRecord> entries = parseEntries(entriesBytes, zone);
        return new BackupData(entries, settings.timeZoneId, settings.recordsListFields,
                settings.skipDiscardConfirmation, settings.recordsOrder,
                settings.language);
    }

    private static Map<String, byte[]> readZipEntries(InputStream rawInput)
            throws InvalidBackupException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(
                new BufferedInputStream(rawInput), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory()) {
                    zip.closeEntry();
                    continue;
                }
                boolean required = BackupArchive.ENTRIES_FILE.equals(name)
                        || BackupArchive.SETTINGS_FILE.equals(name)
                        || BackupArchive.MANIFEST_FILE.equals(name);
                int limit;
                if (required) {
                    if (files.containsKey(name)) {
                        throw new InvalidBackupException("Duplicate backup entry: " + name);
                    }
                    limit = BackupArchive.ENTRIES_FILE.equals(name)
                            ? MAX_ENTRIES_BYTES : MAX_META_BYTES;
                } else {
                    limit = MAX_UNKNOWN_ENTRY_BYTES;
                }
                byte[] content = readLimited(zip, limit);
                if (required) {
                    files.put(name, content);
                }
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new InvalidBackupException("Cannot read backup archive", e);
        }
        return files;
    }

    private static byte[] readLimited(InputStream input, int limit)
            throws IOException, InvalidBackupException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) >= 0) {
            if (read == 0) {
                continue;
            }
            if (total > limit - read) {
                throw new InvalidBackupException("Backup entry is too large");
            }
            total += read;
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static void validateManifest(byte[] bytes) throws InvalidBackupException {
        JSONObject manifest = parseJsonObject(bytes, "manifest");
        String format = requireString(manifest, "format");
        if (!BackupArchive.BACKUP_FORMAT.equals(format)) {
            throw new InvalidBackupException("Unsupported backup format");
        }
        Object versionValue = manifest.opt("format_version");
        if (!(versionValue instanceof Number)) {
            throw new InvalidBackupException("Missing backup format version");
        }
        double version = ((Number) versionValue).doubleValue();
        if (version != (double) BackupArchive.FORMAT_VERSION) {
            throw new InvalidBackupException("Unsupported backup format version");
        }
        if (manifest.has("time_zone_id")) {
            String manifestZone = requireString(manifest, "time_zone_id");
            if (!DiaryRepository.isValidTimeZoneId(manifestZone)) {
                throw new InvalidBackupException("Invalid manifest time zone");
            }
        }
    }

    private static final class Settings {
        final String timeZoneId;
        final boolean[] recordsListFields;
        final boolean skipDiscardConfirmation;
        final String recordsOrder;
        final String language;

        Settings(String timeZoneId, boolean[] recordsListFields,
                 boolean skipDiscardConfirmation, String recordsOrder,
                 String language) {
            this.timeZoneId = timeZoneId;
            this.recordsListFields = recordsListFields;
            this.skipDiscardConfirmation = skipDiscardConfirmation;
            this.recordsOrder = recordsOrder;
            this.language = language;
        }
    }

    private static Settings parseSettings(byte[] bytes) throws InvalidBackupException {
        JSONObject settings = parseJsonObject(bytes, "settings");
        String timeZoneId = requireString(settings, "time_zone_id");
        if (!DiaryRepository.isValidTimeZoneId(timeZoneId)) {
            throw new InvalidBackupException("Invalid settings time zone");
        }
        Object fieldsValue = settings.opt("records_list_fields");
        if (!(fieldsValue instanceof JSONObject)) {
            throw new InvalidBackupException("Invalid records list fields");
        }
        boolean[] fields = DiaryRepository.parseRecordsListFieldsJson(
                ((JSONObject) fieldsValue).toString());
        if (fields == null) {
            throw new InvalidBackupException("Invalid records list fields");
        }
        Object skipValue = settings.opt("skip_discard_confirmation");
        if (!(skipValue instanceof Boolean)) {
            throw new InvalidBackupException("Invalid skip confirmation setting");
        }
        String recordsOrder;
        if (!settings.has("records_order")) {
            recordsOrder = DiaryRepository.RECORDS_ORDER_NEWEST_FIRST;
        } else {
            recordsOrder = requireString(settings, "records_order");
            if (!DiaryRepository.isValidRecordsOrder(recordsOrder)) {
                throw new InvalidBackupException("Invalid records order setting");
            }
        }
        String language = requireString(settings, "language");
        if (!"ru".equals(language) && !"en".equals(language)) {
            throw new InvalidBackupException("Unsupported backup language");
        }
        return new Settings(timeZoneId, fields, (Boolean) skipValue, recordsOrder,
                language);
    }

    private static JSONObject parseJsonObject(byte[] bytes, String name)
            throws InvalidBackupException {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        try {
            return new JSONObject(text);
        } catch (JSONException e) {
            throw new InvalidBackupException("Invalid " + name + " JSON", e);
        }
    }

    private static String requireString(JSONObject object, String key)
            throws InvalidBackupException {
        Object value = object.opt(key);
        if (!(value instanceof String)) {
            throw new InvalidBackupException("Missing or invalid " + key);
        }
        return (String) value;
    }

    private static List<EntryRecord> parseEntries(byte[] bytes, ZoneId zone)
            throws InvalidBackupException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        String text;
        try {
            text = decoder.decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new InvalidBackupException("Entries CSV is not UTF-8", e);
        }
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<List<String>> rows = parseCsv(text);
        if (rows.isEmpty()) {
            throw new InvalidBackupException("Entries CSV has no header");
        }
        List<String> header = rows.get(0);
        if (header.size() != 8 || !BackupArchive.CSV_HEADER.equals(String.join(";", header))) {
            throw new InvalidBackupException("Unexpected entries CSV header");
        }
        if (rows.size() - 1 > MAX_ENTRY_COUNT) {
            throw new InvalidBackupException("Too many entries in backup");
        }
        List<EntryRecord> entries = new ArrayList<>(Math.max(0, rows.size() - 1));
        Set<Long> ids = new HashSet<>();
        for (int rowIndex = 1; rowIndex < rows.size(); rowIndex++) {
            EntryRecord entry = parseEntryRow(rows.get(rowIndex), zone, rowIndex);
            if (!ids.add(entry.id)) {
                throw new InvalidBackupException("Duplicate entry id in backup");
            }
            entries.add(entry);
        }
        return entries;
    }

    private static EntryRecord parseEntryRow(List<String> columns, ZoneId zone,
                                             int rowIndex)
            throws InvalidBackupException {
        if (columns.size() != 8) {
            throw new InvalidBackupException("Invalid column count at row " + rowIndex);
        }
        long id = parsePositiveLong(columns.get(0));
        long timestamp = parseTimestamp(columns.get(1), columns.get(2), zone);
        Double sugar = parseSugar(columns.get(3));
        Double foodCarbs = parseWhole(columns.get(4), 1, 1000);
        Double insulinShort = parseWhole(columns.get(5), 1, 100);
        Double insulinLong = parseWhole(columns.get(6), 1, 100);
        String comment = DiaryRepository.normalizeComment(columns.get(7));
        if (comment != null && DiaryRepository.commentLength(comment)
                > DiaryRepository.MAX_COMMENT_LENGTH) {
            throw new InvalidBackupException("Comment is too long at row " + rowIndex);
        }

        EntryRecord entry = new EntryRecord();
        entry.id = id;
        entry.timestamp = timestamp;
        entry.sugar = sugar;
        entry.foodCarbs = foodCarbs;
        entry.insulinShort = insulinShort;
        entry.insulinLong = insulinLong;
        entry.comment = comment;
        try {
            DiaryRepository.validateRestorableEntry(entry);
        } catch (IllegalArgumentException e) {
            throw new InvalidBackupException("Invalid entry at row " + rowIndex, e);
        }
        return entry;
    }

    private static long parsePositiveLong(String raw) throws InvalidBackupException {
        if (raw == null || raw.isEmpty() || raw.length() > 18
                || !WHOLE_PATTERN.matcher(raw).matches()) {
            throw new InvalidBackupException("Invalid entry id");
        }
        long value;
        try {
            value = Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new InvalidBackupException("Invalid entry id", e);
        }
        if (value <= 0) {
            throw new InvalidBackupException("Invalid entry id");
        }
        return value;
    }

    private static long parseTimestamp(String dateText, String timeText, ZoneId zone)
            throws InvalidBackupException {
        Matcher date = DATE_PATTERN.matcher(dateText);
        Matcher time = TIME_PATTERN.matcher(timeText);
        if (!date.matches() || !time.matches()) {
            throw new InvalidBackupException("Invalid entry date or time");
        }
        int day = Integer.parseInt(date.group(1));
        int month = Integer.parseInt(date.group(2));
        int year = Integer.parseInt(date.group(3));
        int hour = Integer.parseInt(time.group(1));
        int minute = Integer.parseInt(time.group(2));
        try {
            LocalDate localDate = LocalDate.of(year, month, day);
            LocalTime localTime = LocalTime.of(hour, minute);
            long timestamp = LocalDateTime.of(localDate, localTime)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli();
            if (timestamp < 0) {
                throw new InvalidBackupException("Entry date is before Unix epoch");
            }
            return timestamp;
        } catch (DateTimeException e) {
            throw new InvalidBackupException("Invalid entry date or time", e);
        }
    }

    private static Double parseSugar(String raw) throws InvalidBackupException {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        Matcher matcher = SUGAR_PATTERN.matcher(raw);
        if (!matcher.matches() || matcher.group(1).length() > 3) {
            throw new InvalidBackupException("Invalid sugar value");
        }
        long whole = Long.parseLong(matcher.group(1));
        long fraction = matcher.group(2) == null ? 0 : Long.parseLong(matcher.group(2));
        long tenths = whole * 10 + fraction;
        if (tenths < 5 || tenths > 350) {
            throw new InvalidBackupException("Sugar value is out of range");
        }
        return tenths / 10.0;
    }

    private static Double parseWhole(String raw, long min, long max)
            throws InvalidBackupException {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        if (!WHOLE_PATTERN.matcher(raw).matches() || raw.length() > 4) {
            throw new InvalidBackupException("Invalid numeric value");
        }
        long value;
        try {
            value = Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new InvalidBackupException("Invalid numeric value", e);
        }
        if (value < min || value > max) {
            throw new InvalidBackupException("Numeric value is out of range");
        }
        return (double) value;
    }

    private static List<List<String>> parseCsv(String text) throws InvalidBackupException {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean afterQuote = false;
        boolean rowStarted = false;
        int index = 0;
        int length = text.length();
        while (index < length) {
            char c = text.charAt(index++);
            if (inQuotes) {
                if (c == '"') {
                    if (index < length && text.charAt(index) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        inQuotes = false;
                        afterQuote = true;
                    }
                } else {
                    field.append(c);
                }
                continue;
            }
            if (afterQuote) {
                if (c == ';') {
                    row.add(field.toString());
                    field.setLength(0);
                    afterQuote = false;
                    rowStarted = true;
                } else if (c == '\r' || c == '\n') {
                    if (c == '\r' && index < length && text.charAt(index) == '\n') {
                        index++;
                    }
                    finishRow(rows, row, field);
                    afterQuote = false;
                    rowStarted = false;
                } else {
                    throw new InvalidBackupException("Unexpected character after quote");
                }
                continue;
            }
            if (c == '"') {
                if (field.length() > 0) {
                    throw new InvalidBackupException("Unexpected quote in unquoted field");
                }
                inQuotes = true;
                rowStarted = true;
            } else if (c == ';') {
                row.add(field.toString());
                field.setLength(0);
                rowStarted = true;
            } else if (c == '\r' || c == '\n') {
                if (c == '\r' && index < length && text.charAt(index) == '\n') {
                    index++;
                }
                if (rowStarted) {
                    finishRow(rows, row, field);
                }
                rowStarted = false;
            } else {
                field.append(c);
                rowStarted = true;
            }
        }
        if (inQuotes) {
            throw new InvalidBackupException("Unterminated quoted CSV field");
        }
        if (afterQuote || rowStarted) {
            finishRow(rows, row, field);
        }
        return rows;
    }

    private static void finishRow(List<List<String>> rows, List<String> row,
                                  StringBuilder field) {
        row.add(field.toString());
        field.setLength(0);
        rows.add(new ArrayList<>(row));
        row.clear();
    }
}
