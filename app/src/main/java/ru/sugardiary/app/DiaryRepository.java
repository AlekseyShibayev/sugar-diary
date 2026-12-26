package ru.sugardiary.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * In-memory storage for diary entries and product templates.
 * The database schema will be designed later; for now data lives only
 * while the application process is alive.
 */
public class DiaryRepository {

    private static final List<EntryRecord> ENTRIES = new ArrayList<>();
    private static final List<ProductTemplate> TEMPLATES = new ArrayList<>();
    private static long nextEntryId = 1;

    public DiaryRepository(Context context) {
        // In-memory store; context is kept in the signature for future storage implementations.
    }

    public void close() {
        // Nothing to close for in-memory storage.
    }

    public List<EntryRecord> getAllEntries() {
        List<EntryRecord> result = new ArrayList<>();
        for (EntryRecord entry : ENTRIES) {
            result.add(copy(entry));
        }
        result.sort((a, b) -> {
            int byTime = Long.compare(b.timestamp, a.timestamp);
            return byTime != 0 ? byTime : Long.compare(b.id, a.id);
        });
        return result;
    }

    public EntryRecord getEntry(long id) {
        for (EntryRecord entry : ENTRIES) {
            if (entry.id == id) {
                return copy(entry);
            }
        }
        return null;
    }

    public long insertEntry(EntryRecord entry) {
        EntryRecord stored = copy(entry);
        stored.id = nextEntryId++;
        ENTRIES.add(stored);
        return stored.id;
    }

    public int updateEntry(EntryRecord entry) {
        for (int i = 0; i < ENTRIES.size(); i++) {
            if (ENTRIES.get(i).id == entry.id) {
                ENTRIES.set(i, copy(entry));
                return 1;
            }
        }
        return 0;
    }

    public void deleteEntry(long id) {
        ENTRIES.removeIf(entry -> entry.id == id);
    }

    public List<ProductTemplate> getTemplates() {
        List<ProductTemplate> result = new ArrayList<>(TEMPLATES);
        result.sort(Comparator.comparing(t -> t.name, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    public void saveTemplate(String name, double carbsPer100) {
        TEMPLATES.removeIf(t -> t.name.equalsIgnoreCase(name));
        TEMPLATES.add(new ProductTemplate(name, carbsPer100));
    }

    public String exportPayload() throws JSONException {
        JSONObject root = new JSONObject();
        JSONArray entriesArray = new JSONArray();
        for (EntryRecord entry : getAllEntries()) {
            JSONObject obj = new JSONObject();
            obj.put("timestamp", entry.timestamp);
            if (entry.sugar != null) obj.put("sugar", entry.sugar);
            if (entry.foodCarbs != null) obj.put("food_carbs", entry.foodCarbs);
            if (entry.foodDesc != null) obj.put("food_desc", entry.foodDesc);
            if (entry.foodMode != null) obj.put("food_mode", entry.foodMode);
            if (entry.foodItems != null) obj.put("food_items", entry.foodItems);
            if (entry.insulinShort != null) obj.put("insulin_short", entry.insulinShort);
            if (entry.insulinLong != null) obj.put("insulin_long", entry.insulinLong);
            entriesArray.put(obj);
        }
        root.put("entries", entriesArray);

        JSONArray templatesArray = new JSONArray();
        for (ProductTemplate template : getTemplates()) {
            JSONObject obj = new JSONObject();
            obj.put("name", template.name);
            obj.put("carbs_per_100", template.carbsPer100);
            templatesArray.put(obj);
        }
        root.put("templates", templatesArray);
        return root.toString();
    }

    public void importPayload(String payloadJson) throws JSONException {
        JSONObject root = new JSONObject(payloadJson);
        JSONArray entriesArray = root.optJSONArray("entries");
        if (entriesArray == null) {
            throw new JSONException("Missing entries");
        }
        JSONArray templatesArray = root.optJSONArray("templates");

        List<EntryRecord> parsedEntries = new ArrayList<>();
        for (int i = 0; i < entriesArray.length(); i++) {
            JSONObject obj = entriesArray.getJSONObject(i);
            if (!obj.has("timestamp")) {
                throw new JSONException("Entry has no timestamp");
            }
            EntryRecord entry = new EntryRecord();
            entry.timestamp = obj.getLong("timestamp");
            entry.sugar = nullableDouble(obj, "sugar");
            entry.foodCarbs = nullableDouble(obj, "food_carbs");
            entry.foodDesc = nullableString(obj, "food_desc");
            entry.foodMode = nullableString(obj, "food_mode");
            entry.foodItems = nullableString(obj, "food_items");
            entry.insulinShort = nullableDouble(obj, "insulin_short");
            entry.insulinLong = nullableDouble(obj, "insulin_long");
            parsedEntries.add(entry);
        }

        List<ProductTemplate> parsedTemplates = new ArrayList<>();
        if (templatesArray != null) {
            for (int i = 0; i < templatesArray.length(); i++) {
                JSONObject obj = templatesArray.getJSONObject(i);
                String name = nullableString(obj, "name");
                Double carbs = nullableDouble(obj, "carbs_per_100");
                if (name == null || name.isEmpty() || carbs == null) {
                    throw new JSONException("Invalid template");
                }
                parsedTemplates.add(new ProductTemplate(name, carbs));
            }
        }

        ENTRIES.clear();
        TEMPLATES.clear();
        nextEntryId = 1;
        for (EntryRecord entry : parsedEntries) {
            entry.id = nextEntryId++;
            ENTRIES.add(entry);
        }
        TEMPLATES.addAll(parsedTemplates);
    }

    private static EntryRecord copy(EntryRecord src) {
        EntryRecord dst = new EntryRecord();
        dst.id = src.id;
        dst.timestamp = src.timestamp;
        dst.sugar = src.sugar;
        dst.foodCarbs = src.foodCarbs;
        dst.foodDesc = src.foodDesc;
        dst.foodMode = src.foodMode;
        dst.foodItems = src.foodItems;
        dst.insulinShort = src.insulinShort;
        dst.insulinLong = src.insulinLong;
        return dst;
    }

    private static Double nullableDouble(JSONObject obj, String key) throws JSONException {
        if (!obj.has(key) || obj.isNull(key)) {
            return null;
        }
        return obj.getDouble(key);
    }

    private static String nullableString(JSONObject obj, String key) {
        if (!obj.has(key) || obj.isNull(key)) {
            return null;
        }
        return obj.optString(key);
    }
}
