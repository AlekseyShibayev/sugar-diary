package ru.sugardiary.app;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Pure file-system helpers for saving backups into the Downloads directory.
 * Kept free of Android APIs so collision handling can be unit tested.
 */
final class BackupFiles {

    private static final int MAX_NAME_ATTEMPTS = 100_000;

    @FunctionalInterface
    interface StreamWriter {
        void writeTo(OutputStream out) throws IOException;
    }

    private BackupFiles() {
    }

    static String writeUnique(File directory, String baseName, byte[] zip) throws IOException {
        return writeUnique(directory, baseName, out -> out.write(zip));
    }

    static String writeUnique(File directory, String baseName, StreamWriter writer)
            throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Cannot create Downloads folder");
        }
        if (!directory.isDirectory()) {
            throw new IOException("Downloads path is not a directory");
        }

        Set<String> existingNames = new HashSet<>();
        String[] listed = directory.list();
        if (listed != null) {
            Collections.addAll(existingNames, listed);
        }

        String fileName = BackupArchive.uniqueFileName(baseName, existingNames::contains);
        File target = new File(directory, fileName);
        int attempts = 0;
        while (!target.createNewFile()) {
            if (!target.exists()) {
                throw new IOException("Cannot create backup file: " + fileName);
            }
            existingNames.add(fileName);
            if (++attempts > MAX_NAME_ATTEMPTS) {
                throw new IOException("Cannot allocate a unique backup file name");
            }
            fileName = BackupArchive.uniqueFileName(baseName, existingNames::contains);
            target = new File(directory, fileName);
        }

        try (FileOutputStream out = new FileOutputStream(target)) {
            writer.writeTo(out);
            out.flush();
        } catch (IOException | RuntimeException e) {
            //noinspection ResultOfMethodCallIgnored
            target.delete();
            throw e;
        }
        return fileName;
    }

    static String verifiedSavedName(String actualName) throws IOException {
        if (actualName == null || actualName.isEmpty()) {
            throw new IOException("Saved backup file name is unavailable");
        }
        return actualName;
    }
}
