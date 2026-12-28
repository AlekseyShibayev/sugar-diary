package ru.sugardiary.app;

import android.content.Intent;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.Serializable;

/**
 * Snapshot of the record state to restore when the user taps Undo on the records screen.
 */
public class UndoState implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String ACTION_EDITED = "edited";
    public static final String ACTION_DELETED = "deleted";

    private static final String EXTRA_ACTION = "undo_action";
    private static final String EXTRA_ENTRY = "undo_entry";

    public final String action;
    public final EntryRecord entry;

    public UndoState(String action, EntryRecord entry) {
        this.action = action;
        this.entry = entry;
    }

    public Intent toResultIntent() {
        Intent intent = new Intent();
        intent.putExtra(EXTRA_ACTION, action);
        intent.putExtra(EXTRA_ENTRY, entry);
        return intent;
    }

    public static UndoState fromIntent(Intent intent) {
        if (intent == null) {
            return null;
        }
        String action = intent.getStringExtra(EXTRA_ACTION);
        Serializable serializedEntry = intent.getSerializableExtra(EXTRA_ENTRY);
        if (!(serializedEntry instanceof EntryRecord) || !isValidAction(action)) {
            return null;
        }
        return new UndoState(action, (EntryRecord) serializedEntry);
    }

    public String toJson() {
        try {
            JSONObject root = new JSONObject();
            root.put("action", action);
            JSONObject data = new JSONObject();
            data.put("id", entry.id);
            data.put("timestamp", entry.timestamp);
            data.put("sugar", nullable(entry.sugar));
            data.put("food_carbs", nullable(entry.foodCarbs));
            data.put("insulin_short", nullable(entry.insulinShort));
            data.put("insulin_long", nullable(entry.insulinLong));
            data.put("comment", nullable(entry.comment));
            root.put("entry", data);
            return root.toString();
        } catch (JSONException e) {
            throw new IllegalStateException("Cannot serialize undo state", e);
        }
    }

    public static UndoState fromJson(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(value);
            String action = root.getString("action");
            if (!isValidAction(action)) {
                return null;
            }
            JSONObject data = root.getJSONObject("entry");
            EntryRecord entry = new EntryRecord();
            entry.id = data.getLong("id");
            if (entry.id <= 0) {
                return null;
            }
            entry.timestamp = data.getLong("timestamp");
            entry.sugar = readNullableDouble(data, "sugar");
            entry.foodCarbs = readNullableDouble(data, "food_carbs");
            entry.insulinShort = readNullableDouble(data, "insulin_short");
            entry.insulinLong = readNullableDouble(data, "insulin_long");
            entry.comment = data.isNull("comment") ? null : data.getString("comment");
            return new UndoState(action, entry);
        } catch (JSONException e) {
            return null;
        }
    }

    private static boolean isValidAction(String action) {
        return ACTION_EDITED.equals(action) || ACTION_DELETED.equals(action);
    }

    private static Object nullable(Double value) {
        return value == null ? JSONObject.NULL : value;
    }

    private static Object nullable(String value) {
        return value == null ? JSONObject.NULL : value;
    }

    private static Double readNullableDouble(JSONObject data, String key) throws JSONException {
        return data.isNull(key) ? null : data.getDouble(key);
    }
}
