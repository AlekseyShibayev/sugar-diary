package ru.sugardiary.app;

import android.os.SystemClock;

import androidx.lifecycle.ViewModel;

/**
 * Holds the latest undo snapshot in memory only. Cleared when the activity is destroyed
 * or when the snackbar is dismissed/undone.
 */
public class UndoViewModel extends ViewModel {

    public static final long UNDO_DURATION_MS = 3000;

    private EntryRecord pendingOriginal;
    private UndoState activeUndo;
    private long deadlineElapsedRealtime;

    public void rememberOriginal(EntryRecord record) {
        clearActive();
        pendingOriginal = record == null ? null : record.copy();
    }

    public UndoState completeAction(String action, long postFingerprint) {
        EntryRecord snapshot = pendingOriginal;
        pendingOriginal = null;
        activeUndo = null;
        deadlineElapsedRealtime = 0;
        if (snapshot == null || snapshot.id <= 0 || !UndoState.isValidAction(action)) {
            return null;
        }
        activeUndo = new UndoState(action, snapshot, postFingerprint);
        deadlineElapsedRealtime = SystemClock.elapsedRealtime() + UNDO_DURATION_MS;
        return activeUndo;
    }

    public UndoState getActiveUndo() {
        return activeUndo;
    }

    public long getRemainingMillis() {
        if (activeUndo == null) {
            return 0;
        }
        return Math.max(0, deadlineElapsedRealtime - SystemClock.elapsedRealtime());
    }

    public UndoState takeActive() {
        UndoState state = activeUndo;
        activeUndo = null;
        deadlineElapsedRealtime = 0;
        return state;
    }

    public void clearActive() {
        activeUndo = null;
        deadlineElapsedRealtime = 0;
    }

    public void clearAll() {
        pendingOriginal = null;
        clearActive();
    }

    @Override
    protected void onCleared() {
        clearAll();
    }
}
