package ru.sugardiary.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * SQLite storage for diary entries and app settings.
 */
public class DiaryRepository {

    public static final String DEFAULT_TIME_ZONE_ID = "Europe/Moscow";
    public static final int MAX_COMMENT_LENGTH = 500;

    public static final int LIST_FIELD_SUGAR = 0;
    public static final int LIST_FIELD_FOOD = 1;
    public static final int LIST_FIELD_INSULIN_SHORT = 2;
    public static final int LIST_FIELD_INSULIN_LONG = 3;
    public static final int LIST_FIELD_COMMENT = 4;
    public static final int LIST_FIELD_COUNT = 5;

    static final Comparator<EntryRecord> ENTRY_ORDER = (first, second) -> {
        int byTime = Long.compare(second.timestamp, first.timestamp);
        return byTime != 0 ? byTime : Long.compare(first.id, second.id);
    };

    private static final String TABLE_ENTRIES = "entries";
    private static final String TABLE_SETTINGS = "app_settings";
    private static final String KEY_TIME_ZONE_ID = "time_zone_id";
    private static final String KEY_RECORDS_LIST_FIELDS = "records_list_fields";
    private static final String KEY_SKIP_DISCARD_CONFIRMATION = "skip_discard_confirmation";
    private static final String[] LIST_FIELD_KEYS = {
            "sugar", "food_carbs", "insulin_short", "insulin_long", "comment"
    };

    private static final String[] ENTRY_COLUMNS = {
            "id",
            "timestamp",
            "sugar_tenths",
            "food_carbs_g",
            "insulin_short",
            "insulin_long",
            "comment"
    };

    private final DiaryDatabaseHelper helper;
    private final SQLiteDatabase db;

    public DiaryRepository(Context context) {
        helper = new DiaryDatabaseHelper(context);
        db = helper.getWritableDatabase();
    }

    public void close() {
        helper.close();
    }

    public List<EntryRecord> getAllEntries() {
        List<EntryRecord> result = new ArrayList<>();
        try (Cursor cursor = db.query(TABLE_ENTRIES, ENTRY_COLUMNS, null, null, null, null,
                "timestamp DESC, id ASC")) {
            while (cursor.moveToNext()) {
                result.add(readEntry(cursor));
            }
        }
        return sortEntries(result);
    }

    static List<EntryRecord> sortEntries(List<EntryRecord> entries) {
        List<EntryRecord> sorted = new ArrayList<>(entries);
        sorted.sort(ENTRY_ORDER);
        return sorted;
    }

    public EntryRecord getEntry(long id) {
        try (Cursor cursor = db.query(TABLE_ENTRIES, ENTRY_COLUMNS, "id = ?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            if (cursor.moveToFirst()) {
                return readEntry(cursor);
            }
        }
        return null;
    }

    public long insertEntry(EntryRecord entry) {
        validateEntry(entry);
        return db.insertOrThrow(TABLE_ENTRIES, null, toValues(entry));
    }

    public int updateEntry(EntryRecord entry) {
        validateEntry(entry);
        return db.update(TABLE_ENTRIES, toValues(entry), "id = ?",
                new String[]{String.valueOf(entry.id)});
    }

    public int deleteEntry(long id) {
        return db.delete(TABLE_ENTRIES, "id = ?", new String[]{String.valueOf(id)});
    }

    public void restoreEntry(EntryRecord entry) {
        validateRestorableEntry(entry);
        ContentValues values = toValues(entry);
        values.put("id", entry.id);
        long result = db.insertWithOnConflict(TABLE_ENTRIES, null, values,
                SQLiteDatabase.CONFLICT_REPLACE);
        if (result == -1) {
            throw new IllegalStateException("Cannot restore entry");
        }
    }

    static void validateRestorableEntry(EntryRecord entry) {
        if (entry == null || entry.id <= 0) {
            throw new IllegalArgumentException("Invalid entry id");
        }
        validateEntry(entry);
    }

    public String getTimeZoneId() {
        String value = getSetting(KEY_TIME_ZONE_ID);
        if (isValidTimeZoneId(value)) {
            return value;
        }
        return DEFAULT_TIME_ZONE_ID;
    }

    static boolean isValidTimeZoneId(String timeZoneId) {
        if (timeZoneId == null || timeZoneId.isEmpty()
                || !timeZoneId.equals(timeZoneId.trim())) {
            return false;
        }
        try {
            ZoneId.of(timeZoneId);
            return true;
        } catch (DateTimeException e) {
            return false;
        }
    }

    public void setTimeZoneId(String timeZoneId) {
        if (!isValidTimeZoneId(timeZoneId)) {
            throw new IllegalArgumentException("Invalid time zone id");
        }
        putSetting(KEY_TIME_ZONE_ID, timeZoneId);
    }

    public boolean isSkipDiscardConfirmation() {
        return parseSkipDiscardConfirmation(getSetting(KEY_SKIP_DISCARD_CONFIRMATION));
    }

    static boolean parseSkipDiscardConfirmation(String value) {
        return "1".equals(value);
    }

    public void setSkipDiscardConfirmation(boolean skip) {
        if (skip) {
            putSetting(KEY_SKIP_DISCARD_CONFIRMATION, "1");
        } else {
            db.delete(TABLE_SETTINGS, "key = ?",
                    new String[]{KEY_SKIP_DISCARD_CONFIRMATION});
        }
    }

    public boolean[] getRecordsListFields() {
        return parseRecordsListFields(getSetting(KEY_RECORDS_LIST_FIELDS));
    }

    public void setRecordsListFields(boolean[] fields) {
        putSetting(KEY_RECORDS_LIST_FIELDS, serializeRecordsListFields(fields));
    }

    /**
     * Returns the records list fields exactly as stored when it is valid JSON,
     * or converts the legacy bit-string/default into JSON without writing it back.
     */
    public String getRecordsListFieldsJson() {
        return recordsListFieldsJson(getSetting(KEY_RECORDS_LIST_FIELDS));
    }

    /**
     * Pure conversion of a stored records_list_fields value to JSON:
     * valid JSON is returned verbatim, legacy bit-strings and invalid/missing
     * values fall back to the parsed/default flags.
     */
    static String recordsListFieldsJson(String stored) {
        if (isValidRecordsListFieldsJson(stored)) {
            return stored;
        }
        return serializeRecordsListFields(parseRecordsListFields(stored));
    }

    static boolean[] parseRecordsListFields(String value) {
        boolean[] defaults = defaultRecordsListFields();
        if (value == null) {
            return defaults;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return defaults;
        }
        if (trimmed.startsWith("{")) {
            boolean[] parsed = parseRecordsListFieldsJson(trimmed);
            return parsed != null ? parsed : defaults;
        }
        return parseLegacyRecordsListFields(trimmed, defaults);
    }

    private static boolean[] defaultRecordsListFields() {
        boolean[] fields = new boolean[LIST_FIELD_COUNT];
        for (int i = 0; i < fields.length; i++) {
            fields[i] = true;
        }
        return fields;
    }

    private static boolean[] parseLegacyRecordsListFields(String value, boolean[] defaults) {
        if (value.length() != LIST_FIELD_COUNT) {
            return defaults;
        }
        for (int i = 0; i < LIST_FIELD_COUNT; i++) {
            char c = value.charAt(i);
            if (c != '0' && c != '1') {
                return defaults;
            }
        }
        boolean[] fields = new boolean[LIST_FIELD_COUNT];
        boolean anyEnabled = false;
        for (int i = 0; i < LIST_FIELD_COUNT; i++) {
            fields[i] = value.charAt(i) == '1';
            anyEnabled |= fields[i];
        }
        return anyEnabled ? fields : defaults;
    }

    private static boolean isValidRecordsListFieldsJson(String value) {
        return value != null && value.trim().startsWith("{")
                && parseRecordsListFieldsJson(value.trim()) != null;
    }

    private static boolean[] parseRecordsListFieldsJson(String value) {
        if (value.length() < 2 || value.charAt(0) != '{'
                || value.charAt(value.length() - 1) != '}') {
            return null;
        }
        boolean[] fields = new boolean[LIST_FIELD_COUNT];
        boolean[] seen = new boolean[LIST_FIELD_COUNT];
        int end = value.length() - 1;
        int[] pos = {1};
        boolean first = true;
        while (true) {
            pos[0] = skipJsonWhitespace(value, pos[0], end);
            if (pos[0] >= end) {
                return null;
            }
            if (value.charAt(pos[0]) == '}' && first) {
                return null;
            }
            if (!first) {
                if (value.charAt(pos[0]) != ',') {
                    return null;
                }
                pos[0]++;
                pos[0] = skipJsonWhitespace(value, pos[0], end);
                if (pos[0] >= end) {
                    return null;
                }
            }
            first = false;
            String key = readJsonString(value, pos, end);
            if (key == null) {
                return null;
            }
            pos[0] = skipJsonWhitespace(value, pos[0], end);
            if (pos[0] >= end || value.charAt(pos[0]) != ':') {
                return null;
            }
            pos[0]++;
            pos[0] = skipJsonWhitespace(value, pos[0], end);
            Boolean fieldValue = readJsonBoolean(value, pos, end);
            if (fieldValue == null) {
                return null;
            }
            int index = listFieldIndex(key);
            if (index < 0) {
                return null;
            }
            if (seen[index]) {
                return null;
            }
            seen[index] = true;
            fields[index] = fieldValue;
            pos[0] = skipJsonWhitespace(value, pos[0], end);
            if (pos[0] == end) {
                break;
            }
            if (pos[0] > end || value.charAt(pos[0]) != ',') {
                return null;
            }
        }
        for (int i = 0; i < LIST_FIELD_COUNT; i++) {
            if (!seen[i]) {
                return null;
            }
        }
        boolean anyEnabled = false;
        for (boolean field : fields) {
            anyEnabled |= field;
        }
        return anyEnabled ? fields : null;
    }

    private static int listFieldIndex(String key) {
        for (int i = 0; i < LIST_FIELD_KEYS.length; i++) {
            if (LIST_FIELD_KEYS[i].equals(key)) {
                return i;
            }
        }
        return -1;
    }

    private static int skipJsonWhitespace(String value, int pos, int end) {
        while (pos < end) {
            char c = value.charAt(pos);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                pos++;
            } else {
                break;
            }
        }
        return pos;
    }

    private static String readJsonString(String value, int[] posRef, int end) {
        int pos = posRef[0];
        if (pos >= end || value.charAt(pos) != '"') {
            return null;
        }
        pos++;
        StringBuilder out = new StringBuilder();
        while (pos < end) {
            char c = value.charAt(pos++);
            if (c == '"') {
                posRef[0] = pos;
                return out.toString();
            }
            if (c == '\\') {
                if (pos >= end) {
                    return null;
                }
                char escaped = value.charAt(pos++);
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
                        if (pos + 4 > end) {
                            return null;
                        }
                        try {
                            out.append((char) Integer.parseInt(
                                    value.substring(pos, pos + 4), 16));
                        } catch (NumberFormatException e) {
                            return null;
                        }
                        pos += 4;
                        break;
                    default:
                        return null;
                }
            } else if (c < 0x20) {
                return null;
            } else {
                out.append(c);
            }
        }
        return null;
    }

    private static Boolean readJsonBoolean(String value, int[] posRef, int end) {
        int pos = posRef[0];
        if (pos + 4 <= end && value.startsWith("true", pos)) {
            posRef[0] = pos + 4;
            return Boolean.TRUE;
        }
        if (pos + 5 <= end && value.startsWith("false", pos)) {
            posRef[0] = pos + 5;
            return Boolean.FALSE;
        }
        return null;
    }

    static String serializeRecordsListFields(boolean[] fields) {
        if (fields == null || fields.length != LIST_FIELD_COUNT) {
            throw new IllegalArgumentException("Invalid records list fields");
        }
        boolean anyEnabled = false;
        for (boolean field : fields) {
            anyEnabled |= field;
        }
        if (!anyEnabled) {
            throw new IllegalArgumentException("At least one records list field must be enabled");
        }
        StringBuilder value = new StringBuilder("{");
        for (int i = 0; i < LIST_FIELD_COUNT; i++) {
            if (i > 0) {
                value.append(',');
            }
            value.append('"').append(LIST_FIELD_KEYS[i]).append("\":");
            value.append(fields[i] ? "true" : "false");
        }
        value.append('}');
        return value.toString();
    }

    private String getSetting(String key) {
        try (Cursor cursor = db.query(TABLE_SETTINGS, new String[]{"value"}, "key = ?",
                new String[]{key}, null, null, null)) {
            if (cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        }
        return null;
    }

    private void putSetting(String key, String value) {
        ContentValues values = new ContentValues();
        values.put("key", key);
        values.put("value", value);
        db.insertWithOnConflict(TABLE_SETTINGS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    private void removeSetting(String key) {
        db.delete(TABLE_SETTINGS, "key = ?", new String[]{key});
    }

    private EntryRecord readEntry(Cursor cursor) {
        EntryRecord entry = new EntryRecord();
        entry.id = cursor.getLong(cursor.getColumnIndexOrThrow("id"));
        entry.timestamp = cursor.getLong(cursor.getColumnIndexOrThrow("timestamp"));
        entry.sugar = readNullableDouble(cursor, "sugar_tenths", 10.0);
        entry.foodCarbs = readNullableDouble(cursor, "food_carbs_g", 1.0);
        entry.insulinShort = readNullableDouble(cursor, "insulin_short", 1.0);
        entry.insulinLong = readNullableDouble(cursor, "insulin_long", 1.0);
        entry.comment = readNullableString(cursor, "comment");
        return entry;
    }

    private static String readNullableString(Cursor cursor, String column) {
        int index = cursor.getColumnIndexOrThrow(column);
        if (cursor.isNull(index)) {
            return null;
        }
        return cursor.getString(index);
    }

    private static Double readNullableDouble(Cursor cursor, String column, double divisor) {
        int index = cursor.getColumnIndexOrThrow(column);
        if (cursor.isNull(index)) {
            return null;
        }
        return cursor.getInt(index) / divisor;
    }

    private static ContentValues toValues(EntryRecord entry) {
        ContentValues values = new ContentValues();
        values.put("timestamp", entry.timestamp);
        putNullableInt(values, "sugar_tenths",
                entry.sugar == null ? null : (int) Math.round(entry.sugar * 10.0));
        putNullableInt(values, "food_carbs_g",
                entry.foodCarbs == null ? null : (int) Math.round(entry.foodCarbs));
        putNullableInt(values, "insulin_short",
                entry.insulinShort == null ? null : (int) Math.round(entry.insulinShort));
        putNullableInt(values, "insulin_long",
                entry.insulinLong == null ? null : (int) Math.round(entry.insulinLong));
        String comment = normalizeComment(entry.comment);
        if (comment == null) {
            values.putNull("comment");
        } else {
            values.put("comment", comment);
        }
        return values;
    }

    private static void putNullableInt(ContentValues values, String key, Integer value) {
        if (value == null) {
            values.putNull(key);
        } else {
            values.put(key, value);
        }
    }

    static void validateEntry(EntryRecord entry) {
        if (entry == null) {
            throw new IllegalArgumentException("Invalid entry");
        }
        if (entry.timestamp < 0) {
            throw new IllegalArgumentException("Invalid timestamp");
        }
        String comment = normalizeComment(entry.comment);
        if (comment != null && commentLength(comment) > MAX_COMMENT_LENGTH) {
            throw new IllegalArgumentException("Invalid comment length");
        }
        if (entry.sugar == null && entry.foodCarbs == null
                && entry.insulinShort == null && entry.insulinLong == null
                && comment == null) {
            throw new IllegalArgumentException("Entry must contain at least one value");
        }
        if (entry.sugar != null) {
            double tenths = entry.sugar * 10.0;
            if (!isWhole(tenths) || Math.round(tenths) < 5 || Math.round(tenths) > 350) {
                throw new IllegalArgumentException("Invalid sugar value");
            }
        }
        if (entry.foodCarbs != null) {
            if (!isWhole(entry.foodCarbs) || entry.foodCarbs < 1 || entry.foodCarbs > 1000) {
                throw new IllegalArgumentException("Invalid carbohydrates value");
            }
        }
        validateInsulin(entry.insulinShort);
        validateInsulin(entry.insulinLong);
    }

    public static String normalizeComment(String value) {
        if (value == null) {
            return null;
        }
        int start = 0;
        int end = value.length();
        while (start < end) {
            int codePoint = value.codePointAt(start);
            if (!isTrimmedCodePoint(codePoint)) {
                break;
            }
            start += Character.charCount(codePoint);
        }
        while (end > start) {
            int codePoint = value.codePointBefore(end);
            if (!isTrimmedCodePoint(codePoint)) {
                break;
            }
            end -= Character.charCount(codePoint);
        }
        return start == end ? null : value.substring(start, end);
    }

    public static int commentLength(String value) {
        return value == null ? 0 : value.codePointCount(0, value.length());
    }

    private static boolean isTrimmedCodePoint(int codePoint) {
        return Character.isWhitespace(codePoint)
                || Character.isSpaceChar(codePoint)
                || Character.getType(codePoint) == Character.FORMAT;
    }

    private static void validateInsulin(Double value) {
        if (value == null) {
            return;
        }
        if (!isWhole(value) || Math.round(value) < 1 || Math.round(value) > 100) {
            throw new IllegalArgumentException("Invalid insulin value");
        }
    }

    private static boolean isWhole(double value) {
        return Math.abs(value - Math.rint(value)) < 1e-6;
    }
}
