package ru.sugardiary.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/**
 * SQLite storage for diary entries and app settings.
 */
public class DiaryRepository {

    public static final String DEFAULT_TIME_ZONE_ID = "Europe/Moscow";
    public static final int MAX_COMMENT_LENGTH = 500;

    private static final String TABLE_ENTRIES = "entries";
    private static final String TABLE_SETTINGS = "app_settings";
    private static final String KEY_TIME_ZONE_ID = "time_zone_id";
    private static final String KEY_PENDING_UNDO = "pending_undo";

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
        return result;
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

    public UndoState updateEntryWithUndo(EntryRecord entry, EntryRecord previous) {
        UndoState undo = new UndoState(UndoState.ACTION_EDITED, previous);
        db.beginTransaction();
        try {
            updateEntry(entry);
            savePendingUndo(undo);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return undo;
    }

    public void deleteEntry(long id) {
        db.delete(TABLE_ENTRIES, "id = ?", new String[]{String.valueOf(id)});
    }

    public UndoState deleteEntryWithUndo(EntryRecord entry) {
        UndoState undo = new UndoState(UndoState.ACTION_DELETED, entry.copy());
        db.beginTransaction();
        try {
            deleteEntry(entry.id);
            savePendingUndo(undo);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return undo;
    }

    public void restoreEntry(EntryRecord entry) {
        if (entry == null || entry.id <= 0) {
            throw new IllegalArgumentException("Invalid entry id");
        }
        validateEntry(entry);
        ContentValues values = toValues(entry);
        values.put("id", entry.id);
        long result = db.insertWithOnConflict(TABLE_ENTRIES, null, values,
                SQLiteDatabase.CONFLICT_REPLACE);
        if (result == -1) {
            throw new IllegalStateException("Cannot restore entry");
        }
    }

    public void applyUndo(UndoState state) {
        db.beginTransaction();
        try {
            restoreEntry(state.entry);
            clearPendingUndo();
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public void savePendingUndo(UndoState state) {
        if (state == null) {
            clearPendingUndo();
            return;
        }
        ContentValues values = new ContentValues();
        values.put("key", KEY_PENDING_UNDO);
        values.put("value", state.toJson());
        db.insertWithOnConflict(TABLE_SETTINGS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public UndoState getPendingUndo() {
        boolean discardInvalid = false;
        try (Cursor cursor = db.query(TABLE_SETTINGS, new String[]{"value"}, "key = ?",
                new String[]{KEY_PENDING_UNDO}, null, null, null)) {
            if (cursor.moveToFirst()) {
                UndoState state = UndoState.fromJson(cursor.getString(0));
                if (state != null) {
                    return state;
                }
                discardInvalid = true;
            }
        }
        if (discardInvalid) {
            clearPendingUndo();
        }
        return null;
    }

    public void clearPendingUndo() {
        db.delete(TABLE_SETTINGS, "key = ?", new String[]{KEY_PENDING_UNDO});
    }

    public String getTimeZoneId() {
        try (Cursor cursor = db.query(TABLE_SETTINGS, new String[]{"value"}, "key = ?",
                new String[]{KEY_TIME_ZONE_ID}, null, null, null)) {
            if (cursor.moveToFirst()) {
                String value = cursor.getString(0);
                if (value != null && !value.isEmpty()) {
                    return value;
                }
            }
        }
        return DEFAULT_TIME_ZONE_ID;
    }

    public void setTimeZoneId(String timeZoneId) {
        TimeZone.getTimeZone(timeZoneId);
        ContentValues values = new ContentValues();
        values.put("key", KEY_TIME_ZONE_ID);
        values.put("value", timeZoneId);
        db.insertWithOnConflict(TABLE_SETTINGS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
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

    private static void validateEntry(EntryRecord entry) {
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
