package ru.sugardiary.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.ViewModel;

import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Keeps backup export progress and the unconsumed result across Activity recreation.
 */
public class ExportViewModel extends ViewModel {

    public interface Listener {
        void onExportStateChanged();
    }

    static final class ExportResult {
        final int messageRes;
        final String savedName;

        private ExportResult(int messageRes, String savedName) {
            this.messageRes = messageRes;
            this.savedName = savedName;
        }

        static ExportResult saved(String name) {
            return new ExportResult(R.string.export_saved, name);
        }

        static ExportResult permissionDenied() {
            return new ExportResult(R.string.export_permission_denied, null);
        }

        static ExportResult failed() {
            return new ExportResult(R.string.export_failed, null);
        }
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean inProgress;
    private ExportResult pendingResult;
    private Listener listener;

    public synchronized boolean isInProgress() {
        return inProgress;
    }

    public synchronized void setListener(Listener listener) {
        this.listener = listener;
    }

    public synchronized ExportResult takePendingResult() {
        ExportResult result = pendingResult;
        pendingResult = null;
        return result;
    }

    public void postPermissionDenied() {
        synchronized (this) {
            pendingResult = ExportResult.permissionDenied();
        }
        notifyListener();
    }

    public boolean startExport(Context appContext, String language, String appVersion) {
        final long now = System.currentTimeMillis();
        synchronized (this) {
            if (inProgress) {
                return false;
            }
            inProgress = true;
            pendingResult = null;
        }
        final Context context = appContext.getApplicationContext();
        Thread worker = new Thread(() -> {
            ExportResult result = runExport(context, language, appVersion, now);
            synchronized (ExportViewModel.this) {
                inProgress = false;
                pendingResult = result;
            }
            notifyListener();
        }, "backup-export");
        worker.start();
        return true;
    }

    private static ExportResult runExport(Context context, String language,
                                          String appVersion, long now) {
        DiaryRepository repository = null;
        try {
            repository = new DiaryRepository(context);
            final DiaryRepository activeRepository = repository;
            String timeZoneId = activeRepository.getTimeZoneId();
            ZoneId zone;
            try {
                zone = ZoneId.of(timeZoneId);
            } catch (DateTimeException e) {
                timeZoneId = DiaryRepository.DEFAULT_TIME_ZONE_ID;
                zone = ZoneId.of(timeZoneId);
            }
            String recordsListFieldsJson = activeRepository.getRecordsListFieldsJson();
            boolean skipDiscardConfirmation = activeRepository.isSkipDiscardConfirmation();
            String recordsOrder = activeRepository.getRecordsOrder();
            final String exportTimeZoneId = timeZoneId;
            final ZoneId exportZone = zone;
            String savedName = BackupStorage.save(context, now, zone,
                    out -> BackupArchive.writeZip(out,
                            activeRepository::visitEntriesForExport, exportTimeZoneId,
                            recordsListFieldsJson, skipDiscardConfirmation, recordsOrder,
                            language, appVersion, now, exportZone));
            return ExportResult.saved(savedName);
        } catch (Exception e) {
            return ExportResult.failed();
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
                current.onExportStateChanged();
            }
        });
    }
}
