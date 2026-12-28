package ru.sugardiary.app;

import android.content.Intent;

/**
 * In-memory snapshot of a record before an edit or deletion.
 */
public class UndoState {
    public static final String ACTION_EDITED = "edited";
    public static final String ACTION_DELETED = "deleted";

    private static final String EXTRA_ACTION = "undo_action";

    public final String action;
    public final EntryRecord entry;

    public UndoState(String action, EntryRecord entry) {
        this.action = action;
        this.entry = entry.copy();
    }

    public static boolean isValidAction(String action) {
        return ACTION_EDITED.equals(action) || ACTION_DELETED.equals(action);
    }

    public static Intent resultIntent(String action) {
        Intent intent = new Intent();
        intent.putExtra(EXTRA_ACTION, action);
        return intent;
    }

    public static String actionFromIntent(Intent intent) {
        if (intent == null) {
            return null;
        }
        String action = intent.getStringExtra(EXTRA_ACTION);
        return isValidAction(action) ? action : null;
    }
}
