package ru.sugardiary.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Set;

/**
 * Saves a finished backup ZIP into the public Downloads folder.
 */
final class BackupStorage {

    private static final String MIME_ZIP = "application/zip";
    private static final String[] DISPLAY_NAME_PROJECTION = {
            MediaStore.MediaColumns.DISPLAY_NAME
    };

    private BackupStorage() {
    }

    static String save(Context context, byte[] zip, long timestampMillis, ZoneId zone)
            throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return saveWithMediaStore(context, zip, timestampMillis, zone);
        }
        return saveLegacy(context, zip, timestampMillis, zone);
    }

    private static String saveWithMediaStore(Context context, byte[] zip,
                                             long timestampMillis, ZoneId zone)
            throws IOException {
        ContentResolver resolver = context.getContentResolver();
        Set<String> existingNames = queryExistingDownloadNames(resolver);
        String requestedName = BackupArchive.uniqueFileName(
                BackupArchive.baseFileName(timestampMillis, zone), existingNames::contains);

        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, requestedName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, MIME_ZIP);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/");
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);

        Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            throw new IOException("Cannot create backup file in Downloads");
        }

        boolean saved = false;
        try {
            // MediaStore may rename the file on insert (race with another writer),
            // so report the name stored in the provider rather than the requested one.
            String actualName = BackupFiles.verifiedSavedName(
                    queryDisplayName(resolver, uri));
            try (OutputStream out = resolver.openOutputStream(uri, "w")) {
                if (out == null) {
                    throw new IOException("Cannot open backup file for writing");
                }
                out.write(zip);
                out.flush();
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            int updated = resolver.update(uri, done, null, null);
            if (updated <= 0) {
                throw new IOException("Cannot publish backup file");
            }
            saved = true;
            return actualName;
        } finally {
            if (!saved) {
                try {
                    resolver.delete(uri, null, null);
                } catch (Exception ignored) {
                    // Best-effort cleanup of a pending MediaStore row.
                }
            }
        }
    }

    private static String queryDisplayName(ContentResolver resolver, Uri uri)
            throws IOException {
        try (Cursor cursor = resolver.query(
                uri, DISPLAY_NAME_PROJECTION, null, null, null)) {
            if (cursor == null) {
                throw new IOException("Cannot read saved backup file name");
            }
            int index = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
            if (index < 0 || !cursor.moveToFirst() || cursor.isNull(index)) {
                throw new IOException("Saved backup file name is unavailable");
            }
            return cursor.getString(index);
        } catch (RuntimeException e) {
            throw new IOException("Cannot read saved backup file name", e);
        }
    }

    private static Set<String> queryExistingDownloadNames(ContentResolver resolver)
            throws IOException {
        Set<String> names = new HashSet<>();
        try (Cursor cursor = resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                DISPLAY_NAME_PROJECTION,
                MediaStore.MediaColumns.RELATIVE_PATH + " = ?",
                new String[]{Environment.DIRECTORY_DOWNLOADS + "/"},
                null)) {
            if (cursor == null) {
                throw new IOException("Cannot query existing backup files");
            }
            int index = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
            if (index < 0) {
                throw new IOException("Downloads DISPLAY_NAME column is unavailable");
            }
            while (cursor.moveToNext()) {
                if (!cursor.isNull(index)) {
                    names.add(cursor.getString(index));
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("Cannot query existing backup files", e);
        }
        return names;
    }

    @SuppressWarnings("deprecation")
    private static String saveLegacy(Context context, byte[] zip,
                                     long timestampMillis, ZoneId zone)
            throws IOException {
        File downloads = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS);
        return BackupFiles.writeUnique(downloads,
                BackupArchive.baseFileName(timestampMillis, zone), zip);
    }
}
