package ru.sugardiary.app;

import android.content.Context;

import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONStringer;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Room-backed storage for diary entries and app settings.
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

    static final Comparator<EntryRecord> ENTRY_ORDER_NEWEST_LAST = (first, second) -> {
        int byTime = Long.compare(first.timestamp, second.timestamp);
        return byTime != 0 ? byTime : Long.compare(second.id, first.id);
    };

    static final String ENTRY_ORDER_SQL = "timestamp DESC, id ASC";
    static final String KEYSET_SELECTION = "timestamp < ? OR (timestamp = ? AND id > ?)";
    static final String ENTRY_ORDER_NEWEST_LAST_SQL = "timestamp ASC, id DESC";
    static final String KEYSET_SELECTION_NEWEST_LAST =
            "timestamp > ? OR (timestamp = ? AND id < ?)";

    public static final String RECORDS_ORDER_NEWEST_FIRST = "newest_first";
    public static final String RECORDS_ORDER_NEWEST_LAST = "newest_last";

    private static final String KEY_TIME_ZONE_ID = "time_zone_id";
    private static final String KEY_RECORDS_LIST_FIELDS = "records_list_fields";
    private static final String KEY_SKIP_DISCARD_CONFIRMATION = "skip_discard_confirmation";
    private static final String KEY_RECORDS_ORDER = "records_order";
    private static final String[] LIST_FIELD_KEYS = {
            "sugar", "food_carbs", "insulin_short", "insulin_long", "comment"
    };

    private final DiaryDatabase database;
    private final EntryDao entryDao;
    private final AppSettingDao settingDao;

    public DiaryRepository(Context context) {
        database = DiaryDatabase.create(context);
        entryDao = database.entryDao();
        settingDao = database.appSettingDao();
    }

    public void close() {
        database.close();
    }

    public List<EntryRecord> getAllEntries() {
        return getAllEntries(true);
    }

    public List<EntryRecord> getAllEntries(boolean newestFirst) {
        return toRecords(newestFirst ? entryDao.getAll() : entryDao.getAllNewestLast());
    }

    void visitEntriesForExport(BackupArchive.EntryVisitor visitor) throws IOException {
        for (EntryEntity entity : entryDao.getAllForExport()) {
            visitor.visit(entity.toRecord());
        }
    }

    public List<EntryRecord> getEntriesPage(@Nullable Long afterTimestamp,
            @Nullable Long afterId, int limit) {
        return getEntriesPage(afterTimestamp, afterId, limit, true);
    }

    public List<EntryRecord> getEntriesPage(@Nullable Long afterTimestamp,
            @Nullable Long afterId, int limit, boolean newestFirst) {
        validatePageRequest(afterTimestamp, afterId, limit);
        List<EntryEntity> entities;
        if (newestFirst) {
            entities = afterTimestamp == null
                    ? entryDao.getFirstPage(limit)
                    : entryDao.getPage(afterTimestamp, afterId, limit);
        } else {
            entities = afterTimestamp == null
                    ? entryDao.getFirstPageNewestLast(limit)
                    : entryDao.getPageNewestLast(afterTimestamp, afterId, limit);
        }
        return toRecords(entities);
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
        return isEntryAfterCursor(entry, cursorTimestamp, cursorId, true);
    }

    static boolean isEntryAfterCursor(EntryRecord entry, long cursorTimestamp,
            long cursorId, boolean newestFirst) {
        if (newestFirst) {
            return entry.timestamp < cursorTimestamp
                    || (entry.timestamp == cursorTimestamp && entry.id > cursorId);
        }
        return entry.timestamp > cursorTimestamp
                || (entry.timestamp == cursorTimestamp && entry.id < cursorId);
    }

    /**
     * Pure reference implementation of the SQL keyset selection used by
     * {@link #getEntriesPage(Long, Long, int)}; also keeps cursor semantics testable on the JVM.
     */
    static List<EntryRecord> selectEntriesPage(List<EntryRecord> entries,
            @Nullable Long afterTimestamp, @Nullable Long afterId, int limit) {
        return selectEntriesPage(entries, afterTimestamp, afterId, limit, true);
    }

    static List<EntryRecord> selectEntriesPage(List<EntryRecord> entries,
            @Nullable Long afterTimestamp, @Nullable Long afterId, int limit,
            boolean newestFirst) {
        validatePageRequest(afterTimestamp, afterId, limit);
        List<EntryRecord> sorted = sortEntries(entries == null
                ? new ArrayList<EntryRecord>()
                : entries, newestFirst);
        List<EntryRecord> page = new ArrayList<>();
        for (EntryRecord entry : sorted) {
            if (page.size() >= limit) {
                break;
            }
            if (afterTimestamp != null
                    && !isEntryAfterCursor(entry, afterTimestamp, afterId, newestFirst)) {
                continue;
            }
            page.add(entry);
        }
        return page;
    }

    public List<EntryRecord> getEntriesPage(int limit) {
        return getEntriesPage(limit, true);
    }

    public List<EntryRecord> getEntriesPage(int limit, boolean newestFirst) {
        return getEntriesPage(null, null, limit, newestFirst);
    }

    public List<EntryRecord> getEntriesPage(int limit, long beforeTimestamp, long beforeId) {
        return getEntriesPage(limit, beforeTimestamp, beforeId, true);
    }

    public List<EntryRecord> getEntriesPage(int limit, long beforeTimestamp, long beforeId,
            boolean newestFirst) {
        return getEntriesPage(beforeTimestamp, beforeId, limit, newestFirst);
    }

    public List<EntryRecord> getEntriesPage(int limit, Long beforeTimestamp, long beforeId) {
        return getEntriesPage(limit, beforeTimestamp, beforeId, true);
    }

    public List<EntryRecord> getEntriesPage(int limit, Long beforeTimestamp, long beforeId,
            boolean newestFirst) {
        validateBeforePageRequest(beforeTimestamp, beforeId, limit);
        return getEntriesPage(beforeTimestamp, Long.valueOf(beforeId), limit, newestFirst);
    }

    static void validateBeforePageRequest(@Nullable Long beforeTimestamp, long beforeId,
            int limit) {
        validatePageRequest(beforeTimestamp, Long.valueOf(beforeId), limit);
    }

    public List<EntryRecord> getEntriesPage(EntryRecord before, int limit) {
        return getEntriesPage(before, limit, true);
    }

    public List<EntryRecord> getEntriesPage(EntryRecord before, int limit,
            boolean newestFirst) {
        if (before == null) {
            return getEntriesPage(null, null, limit, newestFirst);
        }
        return getEntriesPage(before.timestamp, before.id, limit, newestFirst);
    }

    static List<EntryRecord> sortEntries(List<EntryRecord> entries) {
        return sortEntries(entries, true);
    }

    static List<EntryRecord> sortEntries(List<EntryRecord> entries, boolean newestFirst) {
        List<EntryRecord> sorted = new ArrayList<>(entries);
        sorted.sort(newestFirst ? ENTRY_ORDER : ENTRY_ORDER_NEWEST_LAST);
        return sorted;
    }

    public EntryRecord getEntry(long id) {
        EntryEntity entity = entryDao.getById(id);
        return entity == null ? null : entity.toRecord();
    }

    public boolean hasEntries() {
        return entryDao.countEntries() > 0;
    }

    /**
     * Replaces all diary entries and settings with validated backup data in one
     * transaction. If anything fails, existing data stays unchanged.
     */
    public void replaceAll(BackupImport.BackupData data) {
        if (data == null || data.entries == null) {
            throw new IllegalArgumentException("Invalid backup data");
        }
        Set<Long> ids = new HashSet<>();
        for (EntryRecord entry : data.entries) {
            validateRestorableEntry(entry);
            if (!ids.add(entry.id)) {
                throw new IllegalArgumentException("Duplicate entry id");
            }
        }
        if (!isValidTimeZoneId(data.timeZoneId)) {
            throw new IllegalArgumentException("Invalid time zone id");
        }
        if (!isValidRecordsOrder(data.recordsOrder)) {
            throw new IllegalArgumentException("Invalid records order");
        }
        boolean[] fields = data.recordsListFields == null
                ? null : data.recordsListFields.clone();
        serializeRecordsListFields(fields);
        database.runInTransaction(() -> {
            entryDao.deleteAll();
            for (EntryRecord entry : data.entries) {
                long result = entryDao.restore(EntryEntity.fromRecord(entry));
                if (result == -1) {
                    throw new IllegalStateException("Cannot restore entry");
                }
            }
            putSetting(KEY_TIME_ZONE_ID, data.timeZoneId);
            putSetting(KEY_RECORDS_LIST_FIELDS, serializeRecordsListFields(fields));
            if (data.skipDiscardConfirmation) {
                putSetting(KEY_SKIP_DISCARD_CONFIRMATION, "1");
            } else {
                removeSetting(KEY_SKIP_DISCARD_CONFIRMATION);
            }
            putSetting(KEY_RECORDS_ORDER, data.recordsOrder);
        });
    }

    public long insertEntry(EntryRecord entry) {
        validateEntry(entry);
        EntryEntity entity = EntryEntity.fromRecord(entry);
        entity.id = 0;
        return entryDao.insert(entity);
    }

    public int updateEntry(EntryRecord entry) {
        validateEntry(entry);
        return entryDao.update(EntryEntity.fromRecord(entry));
    }

    public int deleteEntry(long id) {
        return entryDao.deleteById(id);
    }

    public void restoreEntry(EntryRecord entry) {
        validateRestorableEntry(entry);
        long result = entryDao.restore(EntryEntity.fromRecord(entry));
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
            removeSetting(KEY_SKIP_DISCARD_CONFIRMATION);
        }
    }

    public String getRecordsOrder() {
        return parseRecordsOrder(getSetting(KEY_RECORDS_ORDER));
    }

    static boolean isValidRecordsOrder(String value) {
        return RECORDS_ORDER_NEWEST_FIRST.equals(value)
                || RECORDS_ORDER_NEWEST_LAST.equals(value);
    }

    static String parseRecordsOrder(String value) {
        return RECORDS_ORDER_NEWEST_LAST.equals(value)
                ? RECORDS_ORDER_NEWEST_LAST : RECORDS_ORDER_NEWEST_FIRST;
    }

    public boolean isNewestFirst() {
        return RECORDS_ORDER_NEWEST_FIRST.equals(getRecordsOrder());
    }

    public void setRecordsOrder(String recordsOrder) {
        if (!isValidRecordsOrder(recordsOrder)) {
            throw new IllegalArgumentException("Invalid records order");
        }
        putSetting(KEY_RECORDS_ORDER, recordsOrder);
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

    static boolean[] parseRecordsListFieldsJson(String value) {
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
        return settingDao.getValue(key);
    }

    private void putSetting(String key, String value) {
        settingDao.upsert(new AppSettingEntity(key, value));
    }

    private void removeSetting(String key) {
        settingDao.deleteByKey(key);
    }

    private static List<EntryRecord> toRecords(List<EntryEntity> entities) {
        List<EntryRecord> records = new ArrayList<>(entities.size());
        for (EntryEntity entity : entities) {
            records.add(entity.toRecord());
        }
        return records;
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
