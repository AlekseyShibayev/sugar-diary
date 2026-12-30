package ru.sugardiary.app;

import android.os.SystemClock;

import androidx.lifecycle.ViewModel;

import java.util.function.LongSupplier;

/**
 * Holds the latest undo snapshot in memory only. Cleared when the activity is destroyed
 * or when the snackbar is dismissed/undone.
 */
public class UndoViewModel extends ViewModel {

    public static final long UNDO_DURATION_MS = 3000;

    private final LongSupplier clock;
    private EntryRecord pendingOriginal;
    private UndoState activeUndo;
    private long deadlineElapsedRealtime;

    public UndoViewModel() {
        this(SystemClock::elapsedRealtime);
    }

    UndoViewModel(LongSupplier clock) {
        if (clock == null) {
            this.clock = SystemClock::elapsedRealtime;
        } else {
            this.clock = clock;
        }
    }

    public void rememberOriginal(EntryRecord record) {
        clearActive();
        pendingOriginal = record == null ? null : record.copy();
    }

    public UndoState completeAction(String action, long postFingerprint) {
        return completeAction(action, postFingerprint, UNDO_DURATION_MS, clock);
    }

    public UndoState completeActionWithDuration(String action, long postFingerprint,
                                                long durationMs) {
        return completeAction(action, postFingerprint, durationMs, clock);
    }

    UndoState completeAction(String action, long postFingerprint, long nowElapsedRealtime) {
        return completeAction(action, postFingerprint, UNDO_DURATION_MS,
                () -> nowElapsedRealtime);
    }

    private UndoState completeAction(String action, long postFingerprint, long durationMs,
                                     LongSupplier nowSupplier) {
        EntryRecord snapshot = pendingOriginal;
        pendingOriginal = null;
        activeUndo = null;
        deadlineElapsedRealtime = 0;
        if (snapshot == null || snapshot.id <= 0 || !UndoState.isValidAction(action)) {
            return null;
        }
        activeUndo = new UndoState(action, snapshot, postFingerprint);
        deadlineElapsedRealtime = nowSupplier.getAsLong() + durationMs;
        return activeUndo;
    }

    static long deadlineFrom(long nowElapsedRealtime) {
        return nowElapsedRealtime + UNDO_DURATION_MS;
    }

    static long remainingMillis(long deadlineElapsedRealtime, long nowElapsedRealtime) {
        return Math.max(0, deadlineElapsedRealtime - nowElapsedRealtime);
    }

    public UndoState getActiveUndo() {
        return activeUndo;
    }

    public long getRemainingMillis() {
        if (activeUndo == null) {
            return 0;
        }
        return getRemainingMillis(clock.getAsLong());
    }

    long getRemainingMillis(long nowElapsedRealtime) {
        if (activeUndo == null) {
            return 0;
        }
        return remainingMillis(deadlineElapsedRealtime, nowElapsedRealtime);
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
