package ru.sugardiary.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.intent.Intents.intended;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasAction;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.intent.Intents;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Locale;

@RunWith(AndroidJUnit4.class)
public class SettingsBackupTest {

    private static final long TIMESTAMP =
            Instant.parse("2026-12-30T19:00:00Z").toEpochMilli();

    private Context context;
    private LocaleListCompat originalLocales;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        originalLocales = AppCompatDelegate.getApplicationLocales();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags("ru")));
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        context.deleteDatabase(DiaryDatabase.DATABASE_NAME);
        Intents.init();
    }

    @After
    public void tearDown() {
        Intents.release();
        context.deleteDatabase(DiaryDatabase.DATABASE_NAME);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                AppCompatDelegate.setApplicationLocales(originalLocales));
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private static EntryRecord entry(long id, double sugar, String comment) {
        EntryRecord entry = new EntryRecord();
        entry.id = id;
        entry.timestamp = TIMESTAMP;
        entry.sugar = sugar;
        entry.comment = comment;
        return entry;
    }

    private void seedEntry(EntryRecord entry) {
        DiaryRepository repository = new DiaryRepository(context);
        try {
            repository.insertEntry(entry);
        } finally {
            repository.close();
        }
    }

    private int entryCount() {
        DiaryRepository repository = new DiaryRepository(context);
        try {
            return repository.getAllEntries().size();
        } finally {
            repository.close();
        }
    }

    private EntryRecord firstEntry() {
        DiaryRepository repository = new DiaryRepository(context);
        try {
            return repository.getAllEntries().get(0);
        } finally {
            repository.close();
        }
    }

    private File writeBackup(byte[] bytes, String name) throws IOException {
        File file = new File(context.getCacheDir(), name);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(bytes);
        }
        return file;
    }

    private byte[] backupWithEntry(EntryRecord entry) throws IOException {
        return backupWithEntry(entry, "ru");
    }

    private byte[] backupWithEntry(EntryRecord entry, String language) throws IOException {
        return backupWithEntry(entry, language,
                DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
    }

    private byte[] backupWithEntry(EntryRecord entry, String language, String recordsOrder)
            throws IOException {
        return BackupArchive.createZip(Collections.singletonList(entry),
                "Europe/Moscow", DiaryRepository.recordsListFieldsJson("10110"),
                false, recordsOrder, language, "0.0.1", TIMESTAMP,
                ZoneId.of("Europe/Moscow"));
    }

    private String recordsOrder() {
        DiaryRepository repository = new DiaryRepository(context);
        try {
            return repository.getRecordsOrder();
        } finally {
            repository.close();
        }
    }

    private String currentLanguageTag() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        String language = FormatUtils.resolveLanguageTag(
                locales.isEmpty() ? null : locales.get(0), Locale.getDefault());
        return language;
    }

    private void stubFilePicker(Uri uri, int resultCode) {
        Intent result = new Intent();
        if (uri != null) {
            result.setData(uri);
        }
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT)).respondWith(
                new Instrumentation.ActivityResult(resultCode, result));
    }

    private void clickUpload() {
        onView(withId(R.id.uploadCard)).perform(scrollTo());
        onView(withId(R.id.uploadCard)).perform(click());
    }

    private void waitForText(String text) {
        long deadline = SystemClock.uptimeMillis() + 5_000;
        Throwable last = null;
        while (SystemClock.uptimeMillis() < deadline) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            try {
                onView(withText(text)).check(matches(isDisplayed()));
                return;
            } catch (RuntimeException | AssertionError e) {
                last = e;
                SystemClock.sleep(50);
            }
        }
        if (last instanceof AssertionError) {
            throw (AssertionError) last;
        }
        throw new AssertionError("UI text not found: " + text, last);
    }

    private void waitForEntryCount(int expected) {
        long deadline = SystemClock.uptimeMillis() + 5_000;
        while (SystemClock.uptimeMillis() < deadline) {
            if (entryCount() == expected) {
                return;
            }
            SystemClock.sleep(50);
        }
        throw new AssertionError("Entry count did not become " + expected);
    }

    @Test
    public void recordsOrderDefaultsToNewestFirstPersistsAndRejectsInvalidValue() {
        DiaryRepository repository = new DiaryRepository(context);
        try {
            assertEquals(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST,
                    repository.getRecordsOrder());
            assertTrue(repository.isNewestFirst());
            repository.setRecordsOrder(DiaryRepository.RECORDS_ORDER_NEWEST_LAST);
            assertFalse(repository.isNewestFirst());
            try {
                repository.setRecordsOrder("oldest");
                throw new AssertionError("Invalid records order must be rejected");
            } catch (IllegalArgumentException expected) {
                // expected
            }
        } finally {
            repository.close();
        }

        DiaryRepository reopened = new DiaryRepository(context);
        try {
            assertEquals(DiaryRepository.RECORDS_ORDER_NEWEST_LAST,
                    reopened.getRecordsOrder());
            assertFalse(reopened.isNewestFirst());
        } finally {
            reopened.close();
        }

        DiaryDatabase database = DiaryDatabase.create(context);
        try {
            database.appSettingDao().upsert(new AppSettingEntity("records_order", "oldest"));
        } finally {
            database.close();
        }
        DiaryRepository fallback = new DiaryRepository(context);
        try {
            assertEquals(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST,
                    fallback.getRecordsOrder());
            assertTrue(fallback.isNewestFirst());
        } finally {
            fallback.close();
        }
    }

    @Test
    public void uploadRestoresRecordsOrderFromBackup() throws Exception {
        DiaryRepository repository = new DiaryRepository(context);
        try {
            repository.setRecordsOrder(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
        } finally {
            repository.close();
        }
        File backup = writeBackup(
                backupWithEntry(entry(1, 6.8, "Порядок"), currentLanguageTag(),
                        DiaryRepository.RECORDS_ORDER_NEWEST_LAST),
                "order.zip");
        stubFilePicker(Uri.fromFile(backup), Activity.RESULT_OK);

        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            clickUpload();
            waitForText(context.getString(R.string.import_confirm_message));
            onView(withText(R.string.import_confirm_replace)).perform(click());
            waitForEntryCount(1);
            waitForText(context.getString(R.string.import_success));
        }

        assertEquals(DiaryRepository.RECORDS_ORDER_NEWEST_LAST, recordsOrder());
    }

    @Test
    public void settingsShowsDownloadAndUploadRows() {
        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            onView(withId(R.id.downloadCard)).perform(scrollTo());
            onView(withText(R.string.download_backup)).check(matches(isDisplayed()));
            onView(withId(R.id.uploadCard)).perform(scrollTo());
            onView(withText(R.string.upload_backup)).check(matches(isDisplayed()));
        }
    }

    @Test
    public void uploadRestoresBackupOnlyAfterReplaceConfirmation() throws Exception {
        File backup = writeBackup(
                backupWithEntry(entry(1, 6.8, "Восстановлено"), currentLanguageTag()),
                "restore.zip");
        stubFilePicker(Uri.fromFile(backup), Activity.RESULT_OK);

        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            clickUpload();
            intended(hasAction(Intent.ACTION_OPEN_DOCUMENT));
            waitForText(context.getString(R.string.import_confirm_message));
            onView(withText(context.getString(R.string.import_confirm_title)))
                    .check(doesNotExist());
            assertEquals(0, entryCount());
            onView(withText(R.string.import_confirm_replace)).perform(click());
            waitForEntryCount(1);
            waitForText(context.getString(R.string.import_success));
        }

        EntryRecord restored = firstEntry();
        assertEquals(TIMESTAMP, restored.timestamp);
        assertEquals(6.8, restored.sugar, 0.0001);
        assertEquals("Восстановлено", restored.comment);
    }

    @Test
    public void emptyDatabaseCancelKeepsNoEntries() throws Exception {
        File backup = writeBackup(backupWithEntry(entry(1, 7.1, "Не импортировано")),
                "empty-cancel.zip");
        stubFilePicker(Uri.fromFile(backup), Activity.RESULT_OK);

        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            clickUpload();
            waitForText(context.getString(R.string.import_confirm_message));
            onView(withText(R.string.action_cancel)).perform(click());
            onView(withText(context.getString(R.string.import_confirm_message)))
                    .check(doesNotExist());
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            SystemClock.sleep(200);
            assertEquals(0, entryCount());
            onView(withText(R.string.import_success)).check(doesNotExist());
        }
    }

    @Test
    public void uploadCancelDoesNothing() throws Exception {
        File backup = writeBackup(backupWithEntry(entry(1, 6.8, "ignored")), "cancel.zip");
        stubFilePicker(Uri.fromFile(backup), Activity.RESULT_CANCELED);

        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            clickUpload();
            intended(hasAction(Intent.ACTION_OPEN_DOCUMENT));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            SystemClock.sleep(200);
            assertEquals(0, entryCount());
            onView(withText(R.string.import_success)).check(doesNotExist());
        }
    }

    @Test
    public void corruptBackupShowsErrorAndKeepsExistingData() throws Exception {
        seedEntry(entry(0, 5.5, "Текущая запись"));
        File corrupt = writeBackup("not a zip".getBytes(StandardCharsets.UTF_8),
                "corrupt.zip");
        stubFilePicker(Uri.fromFile(corrupt), Activity.RESULT_OK);

        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            clickUpload();
            waitForText(context.getString(R.string.import_error_title));
            onView(withText(context.getString(R.string.import_invalid)))
                    .check(matches(isDisplayed()));
            onView(withText(context.getString(R.string.import_confirm_message)))
                    .check(doesNotExist());
            onView(withText(R.string.import_error_ok)).perform(click());
            onView(withText(context.getString(R.string.import_error_title)))
                    .check(doesNotExist());
        }

        assertEquals(1, entryCount());
        assertEquals("Текущая запись", firstEntry().comment);
    }

    @Test
    public void corruptBackupInEmptyDatabaseShowsErrorAndNoConfirmation() throws Exception {
        File corrupt = writeBackup("not a zip".getBytes(StandardCharsets.UTF_8),
                "corrupt-empty.zip");
        stubFilePicker(Uri.fromFile(corrupt), Activity.RESULT_OK);

        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            clickUpload();
            waitForText(context.getString(R.string.import_error_title));
            onView(withText(context.getString(R.string.import_invalid)))
                    .check(matches(isDisplayed()));
            onView(withText(context.getString(R.string.import_confirm_message)))
                    .check(doesNotExist());
            onView(withText(R.string.import_error_ok)).perform(click());
            onView(withText(context.getString(R.string.import_error_title)))
                    .check(doesNotExist());
        }

        assertEquals(0, entryCount());
    }

    @Test
    public void uploadAsksBeforeOverwritingAndCancelKeepsData() throws Exception {
        seedEntry(entry(0, 5.5, "Текущая запись"));
        File backup = writeBackup(
                backupWithEntry(entry(1, 7.2, "Из копии"), currentLanguageTag()),
                "overwrite.zip");
        stubFilePicker(Uri.fromFile(backup), Activity.RESULT_OK);

        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            clickUpload();
            waitForText(context.getString(R.string.import_confirm_message));
            onView(withText(context.getString(R.string.import_confirm_title)))
                    .check(doesNotExist());
            onView(withText(R.string.action_cancel)).perform(click());
            onView(withText(context.getString(R.string.import_confirm_message)))
                    .check(doesNotExist());
        }

        assertEquals(1, entryCount());
        assertEquals("Текущая запись", firstEntry().comment);

        stubFilePicker(Uri.fromFile(backup), Activity.RESULT_OK);
        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            clickUpload();
            waitForText(context.getString(R.string.import_confirm_message));
            onView(withText(R.string.import_confirm_replace)).perform(click());
            waitForText(context.getString(R.string.import_success));
        }

        assertEquals(1, entryCount());
        EntryRecord restored = firstEntry();
        assertNotNull(restored);
        assertTrue(Math.abs(restored.sugar - 7.2) < 0.0001);
        assertEquals("Из копии", restored.comment);
    }
}
