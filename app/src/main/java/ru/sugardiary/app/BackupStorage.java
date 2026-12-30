package ru.sugardiary.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaScannerConnection;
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
        return save(context, timestampMillis, zone, out -> out.write(zip));
    }

    static String save(Context context, long timestampMillis, ZoneId zone,
                       BackupFiles.StreamWriter writer) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return saveWithMediaStore(context, timestampMillis, zone, writer);
        }
        return saveLegacy(context, timestampMillis, zone, writer);
    }

    private static String saveWithMediaStore(Context context, long timestampMillis,
                                             ZoneId zone, BackupFiles.StreamWriter writer)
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
            try (OutputStream out = resolver.openOutputStream(uri, "w")) {
                if (out == null) {
                    throw new IOException("Cannot open backup file for writing");
                }
                writer.writeTo(out);
                out.flush();
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            int updated = resolver.update(uri, done, null, null);
            if (updated <= 0) {
                throw new IOException("Cannot publish backup file");
            }
            saved = true;
            // Read the actual name only after publication: pending rows may not be
            // visible to query, and MediaStore may rename on collision. A failed
            // name lookup must not delete an already published backup.
            return readPublishedName(resolver, uri, requestedName);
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

    private static String readPublishedName(ContentResolver resolver, Uri uri,
                                            String requestedName) {
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                return BackupFiles.verifiedSavedName(queryDisplayName(resolver, uri));
            } catch (IOException ignored) {
                // Retry once, then fall back to the requested name.
            }
        }
        return requestedName;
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

    private static Set<String> queryExistingDownloadNames(ContentResolver resolver) {
        Set<String> names = new HashSet<>();
        try (Cursor cursor = resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                DISPLAY_NAME_PROJECTION,
                MediaStore.MediaColumns.RELATIVE_PATH + " = ?",
                new String[]{Environment.DIRECTORY_DOWNLOADS + "/"},
                null)) {
            if (cursor == null) {
                return names;
            }
            int index = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
            if (index < 0) {
                return names;
            }
            while (cursor.moveToNext()) {
                if (!cursor.isNull(index)) {
                    names.add(cursor.getString(index));
                }
            }
        } catch (RuntimeException e) {
            // Best-effort: rely on MediaStore auto-renaming and the name read back
            // after publication when the existing names cannot be queried.
            return new HashSet<>();
        }
        return names;
    }

    @SuppressWarnings("deprecation")
    private static String saveLegacy(Context context, long timestampMillis,
                                     ZoneId zone, BackupFiles.StreamWriter writer)
            throws IOException {
        File downloads = Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS);
        String savedName = BackupFiles.writeUnique(downloads,
                BackupArchive.baseFileName(timestampMillis, zone), writer);
        MediaScannerConnection.scanFile(context,
                new String[]{new File(downloads, savedName).getAbsolutePath()},
                new String[]{MIME_ZIP}, null);
        return savedName;
    }
}
