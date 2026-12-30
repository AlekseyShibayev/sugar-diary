package ru.sugardiary.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONStringer;

import java.io.IOException;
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

    static final String ENTRY_ORDER_SQL = "timestamp DESC, id ASC";
    static final String KEYSET_SELECTION = "timestamp < ? OR (timestamp = ? AND id > ?)";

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
                ENTRY_ORDER_SQL)) {
            while (cursor.moveToNext()) {
                result.add(readEntry(cursor));
            }
        }
        return sortEntries(result);
    }

    void visitEntriesForExport(BackupArchive.EntryVisitor visitor) throws IOException {
        try (Cursor cursor = db.query(TABLE_ENTRIES, ENTRY_COLUMNS, null, null, null, null,
                "timestamp ASC, id ASC")) {
            while (cursor.moveToNext()) {
                visitor.visit(readEntry(cursor));
            }
        }
    }

    public List<EntryRecord> getEntriesPage(@Nullable Long afterTimestamp,
            @Nullable Long afterId, int limit) {
        validatePageRequest(afterTimestamp, afterId, limit);
        String selection = null;
        String[] selectionArgs = null;
        if (afterTimestamp != null) {
            selection = KEYSET_SELECTION;
            selectionArgs = new String[]{
                    String.valueOf(afterTimestamp),
                    String.valueOf(afterTimestamp),
                    String.valueOf(afterId)
            };
        }
        List<EntryRecord> result = new ArrayList<>();
        try (Cursor cursor = db.query(TABLE_ENTRIES, ENTRY_COLUMNS, selection, selectionArgs,
                null, null, ENTRY_ORDER_SQL, String.valueOf(limit))) {
            while (cursor.moveToNext()) {
                result.add(readEntry(cursor));
            }
        }
        return result;
    }

    static void validatePageRequest(@Nullable Long afterTimestamp,
            @Nullable Long afterId, int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("Invalid limit");
        }
        if ((afterTimestamp == null) != (afterId == null)) {
            throw new IllegalArgumentException("Both afterTimestamp and afterId must be set");
        }
    }

    static boolean isEntryAfterCursor(EntryRecord entry, long cursorTimestamp, long cursorId) {
        return entry.timestamp < cursorTimestamp
                || (entry.timestamp == cursorTimestamp && entry.id > cursorId);
    }

    /**
     * Pure reference implementation of the SQL keyset selection used by
     * {@link #getEntriesPage(Long, Long, int)}; also keeps cursor semantics testable on the JVM.
     */
    static List<EntryRecord> selectEntriesPage(List<EntryRecord> entries,
            @Nullable Long afterTimestamp, @Nullable Long afterId, int limit) {
        validatePageRequest(afterTimestamp, afterId, limit);
        List<EntryRecord> sorted = sortEntries(entries == null
                ? new ArrayList<EntryRecord>()
                : entries);
        List<EntryRecord> page = new ArrayList<>();
        for (EntryRecord entry : sorted) {
            if (page.size() >= limit) {
                break;
            }
            if (afterTimestamp != null
                    && !isEntryAfterCursor(entry, afterTimestamp, afterId)) {
                continue;
            }
            page.add(entry);
        }
        return page;
    }

    public List<EntryRecord> getEntriesPage(int limit) {
        return getEntriesPage(null, null, limit);
    }

    public List<EntryRecord> getEntriesPage(int limit, long beforeTimestamp, long beforeId) {
        return getEntriesPage(beforeTimestamp, beforeId, limit);
    }

    public List<EntryRecord> getEntriesPage(int limit, Long beforeTimestamp, long beforeId) {
        validateBeforePageRequest(beforeTimestamp, beforeId, limit);
        return getEntriesPage(beforeTimestamp, Long.valueOf(beforeId), limit);
    }

    static void validateBeforePageRequest(@Nullable Long beforeTimestamp, long beforeId,
            int limit) {
        validatePageRequest(beforeTimestamp, Long.valueOf(beforeId), limit);
    }

    public List<EntryRecord> getEntriesPage(EntryRecord before, int limit) {
        if (before == null) {
            return getEntriesPage(null, null, limit);
        }
        return getEntriesPage(before.timestamp, before.id, limit);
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
        try {
            JSONObject json = new JSONObject(value);
            if (json.length() != LIST_FIELD_COUNT) {
                return null;
            }
            boolean[] fields = new boolean[LIST_FIELD_COUNT];
            boolean anyEnabled = false;
            for (int i = 0; i < LIST_FIELD_COUNT; i++) {
                String key = LIST_FIELD_KEYS[i];
                if (!json.has(key)) {
                    return null;
                }
                Object raw = json.get(key);
                if (!(raw instanceof Boolean)) {
                    return null;
                }
                fields[i] = (Boolean) raw;
                anyEnabled |= fields[i];
            }
            return anyEnabled ? fields : null;
        } catch (JSONException e) {
            return null;
        }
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
        try {
            JSONStringer json = new JSONStringer();
            json.object();
            for (int i = 0; i < LIST_FIELD_COUNT; i++) {
                json.key(LIST_FIELD_KEYS[i]).value(fields[i]);
            }
            json.endObject();
            return json.toString();
        } catch (JSONException e) {
            throw new IllegalArgumentException("Invalid records list fields", e);
        }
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
