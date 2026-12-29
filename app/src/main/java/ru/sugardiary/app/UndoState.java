package ru.sugardiary.app;

import android.content.Intent;

/**
 * In-memory snapshot of a record before an edit or deletion.
 */
public class UndoState {
    public static final String ACTION_EDITED = "edited";
    public static final String ACTION_DELETED = "deleted";
    public static final long NO_FINGERPRINT = Long.MIN_VALUE;

    private static final String EXTRA_ACTION = "undo_action";
    private static final String EXTRA_POST_FINGERPRINT = "undo_post_fingerprint";

    public final String action;
    public final EntryRecord entry;
    public final long postFingerprint;

    public UndoState(String action, EntryRecord entry, long postFingerprint) {
        this.action = action;
        this.entry = entry.copy();
        this.postFingerprint = postFingerprint;
    }

    public static boolean isValidAction(String action) {
        return ACTION_EDITED.equals(action) || ACTION_DELETED.equals(action);
    }

    public static Intent resultIntent(String action) {
        return resultIntent(action, NO_FINGERPRINT);
    }

    public static Intent resultIntent(String action, long postFingerprint) {
        Intent intent = new Intent();
        intent.putExtra(EXTRA_ACTION, action);
        if (ACTION_EDITED.equals(action)) {
            intent.putExtra(EXTRA_POST_FINGERPRINT, postFingerprint);
        }
        return intent;
    }

    public static String actionFromIntent(Intent intent) {
        if (intent == null) {
            return null;
        }
        String action = intent.getStringExtra(EXTRA_ACTION);
        return isValidAction(action) ? action : null;
    }

    public static long postFingerprintFromIntent(Intent intent) {
        if (intent == null || !intent.hasExtra(EXTRA_POST_FINGERPRINT)) {
            return NO_FINGERPRINT;
        }
        return intent.getLongExtra(EXTRA_POST_FINGERPRINT, NO_FINGERPRINT);
    }

    public static long fingerprint(EntryRecord entry) {
        long hash = 1125899906842597L;
        hash = 31 * hash + entry.id;
        hash = 31 * hash + entry.timestamp;
        hash = 31 * hash + (entry.sugar == null ? 0 : Double.hashCode(entry.sugar));
        hash = 31 * hash + (entry.foodCarbs == null ? 0 : Double.hashCode(entry.foodCarbs));
        hash = 31 * hash + (entry.insulinShort == null ? 0 : Double.hashCode(entry.insulinShort));
        hash = 31 * hash + (entry.insulinLong == null ? 0 : Double.hashCode(entry.insulinLong));
        hash = 31 * hash + (entry.comment == null ? 0 : entry.comment.hashCode());
        return hash;
    }
}
