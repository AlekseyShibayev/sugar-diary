package ru.sugardiary.app;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.ViewModel;

import java.io.IOException;
import java.io.InputStream;

/**
 * Restores a backup in the background and keeps the result and overwrite
 * confirmation state across Activity recreation.
 */
public class ImportViewModel extends ViewModel {

    public interface Listener {
        void onImportStateChanged();
    }

    static final class ImportResult {
        final boolean success;
        final int messageRes;
        final String language;

        private ImportResult(boolean success, int messageRes, String language) {
            this.success = success;
            this.messageRes = messageRes;
            this.language = language;
        }

        static ImportResult success(String language) {
            return new ImportResult(true, R.string.import_success, language);
        }

        static ImportResult invalid() {
            return new ImportResult(false, R.string.import_invalid, null);
        }

        static ImportResult failed() {
            return new ImportResult(false, R.string.import_failed, null);
        }
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean busy;
    private BackupImport.BackupData pendingData;
    private boolean confirmationPending;
    private ImportResult pendingResult;
    private Listener listener;

    public synchronized boolean isBusy() {
        return busy;
    }

    public synchronized boolean hasPendingConfirmation() {
        return confirmationPending && pendingData != null;
    }

    public synchronized void setListener(Listener listener) {
        this.listener = listener;
    }

    synchronized ImportResult peekPendingResult() {
        return pendingResult;
    }

    synchronized ImportResult takePendingResult() {
        ImportResult result = pendingResult;
        pendingResult = null;
        return result;
    }

    public boolean startRead(Context appContext, Uri uri) {
        final Context context = appContext.getApplicationContext();
        synchronized (this) {
            if (busy || confirmationPending) {
                return false;
            }
            busy = true;
            pendingData = null;
            pendingResult = null;
        }
        notifyListener();
        Thread worker = new Thread(() -> {
            BackupImport.BackupData parsed = null;
            ImportResult result = null;
            try {
                try (InputStream input = context.getContentResolver()
                        .openInputStream(uri)) {
                    if (input == null) {
                        throw new IOException("Cannot open backup file");
                    }
                    parsed = BackupImport.read(input);
                }
                boolean hasExistingEntries;
                DiaryRepository repository = new DiaryRepository(context);
                try {
                    hasExistingEntries = repository.hasEntries();
                } finally {
                    repository.close();
                }
                if (hasExistingEntries) {
                    synchronized (ImportViewModel.this) {
                        pendingData = parsed;
                        confirmationPending = true;
                        busy = false;
                    }
                    notifyListener();
                    return;
                }
            } catch (BackupImport.InvalidBackupException e) {
                result = ImportResult.invalid();
            } catch (Exception e) {
                result = ImportResult.failed();
            }
            if (result == null && parsed != null) {
                result = applyData(context, parsed);
            }
            if (result == null) {
                result = ImportResult.failed();
            }
            synchronized (ImportViewModel.this) {
                busy = false;
                pendingResult = result;
            }
            notifyListener();
        }, "backup-import-read");
        worker.start();
        return true;
    }

    public boolean startApply(Context appContext) {
        final Context context = appContext.getApplicationContext();
        final BackupImport.BackupData data;
        synchronized (this) {
            if (busy || pendingData == null) {
                return false;
            }
            data = pendingData;
            pendingData = null;
            confirmationPending = false;
            busy = true;
            pendingResult = null;
        }
        notifyListener();
        Thread worker = new Thread(() -> {
            ImportResult result = applyData(context, data);
            synchronized (ImportViewModel.this) {
                busy = false;
                pendingResult = result;
            }
            notifyListener();
        }, "backup-import-apply");
        worker.start();
        return true;
    }

    public synchronized void cancelPendingImport() {
        pendingData = null;
        confirmationPending = false;
    }

    private static ImportResult applyData(Context context, BackupImport.BackupData data) {
        DiaryRepository repository = null;
        try {
            repository = new DiaryRepository(context);
            repository.replaceAll(data);
            return ImportResult.success(data.language);
        } catch (Exception e) {
            return ImportResult.failed();
        } finally {
            if (repository != null) {
                try {
                    repository.close();
                } catch (RuntimeException ignored) {
                    // Best-effort close of the background repository.
                }
            }
        }
    }

    private void notifyListener() {
        mainHandler.post(() -> {
            final Listener current;
            synchronized (this) {
                current = listener;
            }
            if (current != null) {
                current.onImportStateChanged();
            }
        });
    }
}
