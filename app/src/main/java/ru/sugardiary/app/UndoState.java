package ru.sugardiary.app;

import android.content.Intent;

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

    public static Intent resultIntent(String action, EntryRecord entry) {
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
        if (!(serializedEntry instanceof EntryRecord)) {
            return null;
        }
        if (!ACTION_EDITED.equals(action) && !ACTION_DELETED.equals(action)) {
            return null;
        }
        return new UndoState(action, (EntryRecord) serializedEntry);
    }
}
