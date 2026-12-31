package ru.sugardiary.app.qa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayingAtLeast;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Tap;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.hamcrest.Matcher;
import org.junit.After;

import ru.sugardiary.app.DiaryRepository;
import ru.sugardiary.app.R;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.MainActivity;
import org.junit.Before;
import org.junit.Rule;

import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Shared infrastructure for QA instrumentation tests: language selection, activity launch,
 * data seeding through the production repository, condition based waits and failure capture.
 */
public abstract class QaTestBase {

    protected static final long TIMEOUT_MS = 10_000L;

    @Rule
    public final QaFailureWatcher qaFailureWatcher = new QaFailureWatcher();

    protected DiaryRepository repository;
    private boolean defaultNightModeOverridden;
    private boolean orientationChanged;

    protected final Instrumentation instrumentation() {
        return InstrumentationRegistry.getInstrumentation();
    }

    protected final Context appContext() {
        return instrumentation().getTargetContext();
    }

    protected final UiDevice device() {
        return UiDevice.getInstance(instrumentation());
    }

    @Before
    public void qaSetUp() {
        // ActivityScenario / repository state is cleaned between tests by the Android Test
        // Orchestrator (clearPackageData=true). Locale is reset explicitly for safety when
        // tests are executed without the orchestrator from an IDE.
        instrumentation().waitForIdleSync();
    }

    @After
    public void qaTearDown() {
        try {
            if (orientationChanged) {
                device().setOrientationNatural();
                device().waitForIdle();
                orientationChanged = false;
            }
        } catch (Exception ignored) {
            // Best effort device cleanup.
        }
        try {
            if (defaultNightModeOverridden) {
                setNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                defaultNightModeOverridden = false;
            }
        } catch (Exception ignored) {
            // Best effort theme cleanup.
        }
        if (repository != null) {
            repository.close();
            repository = null;
        }
    }

    protected final DiaryRepository repo() {
        if (repository == null) {
            repository = new DiaryRepository(appContext());
        }
        return repository;
    }

    /**
     * Stores the app language like LanguageActivity / SettingsActivity do. Should be used when
     * an activity is already attached (AppCompat applies locale synchronously then).
     */
    protected final void setLanguage(String languageTag) {
        instrumentation().runOnMainSync(() -> AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(languageTag)));
        instrumentation().waitForIdleSync();
    }

    /**
     * Prepares the app locale before launching the target activity. AppCompat needs an attached
     * activity to persist the locale reliably, so a short LanguageActivity bootstrap is used.
     */
    protected final void prepareLanguage(String languageTag) {
        String expected = languageTag == null ? "" : languageTag;
        LocaleListCompat current = AppCompatDelegate.getApplicationLocales();
        String currentTag = current.isEmpty() ? "" : current.get(0).getLanguage();
        if (expected.equals(currentTag)) {
            return;
        }
        try (ActivityScenario<ru.sugardiary.app.LanguageActivity> bootstrap =
                     ActivityScenario.launch(ru.sugardiary.app.LanguageActivity.class)) {
            instrumentation().waitForIdleSync();
            instrumentation().runOnMainSync(() -> AppCompatDelegate.setApplicationLocales(
                    LocaleListCompat.forLanguageTags(expected)));
            instrumentation().waitForIdleSync();
        }
    }

    protected final String currentLanguage() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        return locales.isEmpty() ? "" : locales.get(0).getLanguage();
    }

    protected final void setNightMode(int mode) {
        instrumentation().runOnMainSync(() -> AppCompatDelegate.setDefaultNightMode(mode));
        instrumentation().waitForIdleSync();
    }

    protected final void useNightMode(int mode) {
        defaultNightModeOverridden = true;
        setNightMode(mode);
    }

    protected final void rotateLandscape() {
        try {
            device().setOrientationLeft();
            orientationChanged = true;
            device().waitForIdle();
        } catch (Exception e) {
            throw new AssertionError("Cannot rotate device", e);
        }
    }

    protected final void pressBack() {
        device().pressBack();
        instrumentation().waitForIdleSync();
    }

    /** Launches an activity, closing the previous activity first is left to the test. */
    protected final <A extends Activity> ActivityScenario<A> launch(Class<A> activityClass) {
        ActivityScenario<A> scenario = ActivityScenario.launch(activityClass);
        instrumentation().waitForIdleSync();
        return scenario;
    }

    protected final <A extends Activity> ActivityScenario<A> launch(Class<A> activityClass,
                                                                    Intent intent) {
        ActivityScenario<A> scenario = ActivityScenario.launch(intent);
        instrumentation().waitForIdleSync();
        return scenario;
    }

    protected final ActivityScenario<MainActivity> launchMainWithRussian() {
        prepareLanguage("ru");
        return launch(MainActivity.class);
    }

    protected final ActivityScenario<MainActivity> launchMainWithEnglish() {
        prepareLanguage("en");
        return launch(MainActivity.class);
    }

    protected final <A extends Activity> ActivityScenario<A> launchLocalized(
            Class<A> cls, String language) {
        prepareLanguage(language);
        return launch(cls);
    }

    protected final ActivityScenario<ru.sugardiary.app.EntryActivity> launchNewEntry(
            String language, String block) {
        prepareLanguage(language);
        Intent intent = new Intent(appContext(), ru.sugardiary.app.EntryActivity.class);
        if (block != null) {
            intent.putExtra(ru.sugardiary.app.EntryActivity.EXTRA_INITIAL_BLOCK, block);
        }
        return launch(ru.sugardiary.app.EntryActivity.class, intent);
    }

    protected final ActivityScenario<ru.sugardiary.app.EntryActivity> launchEditEntry(
            String language, long entryId) {
        prepareLanguage(language);
        Intent intent = new Intent(appContext(), ru.sugardiary.app.EntryActivity.class);
        intent.putExtra(ru.sugardiary.app.EntryActivity.EXTRA_ENTRY_ID, entryId);
        return launch(ru.sugardiary.app.EntryActivity.class, intent);
    }

    protected final ActivityScenario<ru.sugardiary.app.RecordsActivity> launchRecords(
            String language) {
        prepareLanguage(language);
        return launch(ru.sugardiary.app.RecordsActivity.class);
    }

    protected final ActivityScenario<ru.sugardiary.app.SettingsActivity> launchSettings(
            String language) {
        prepareLanguage(language);
        return launch(ru.sugardiary.app.SettingsActivity.class);
    }

    protected final String activityText(ActivityScenario<? extends Activity> scenario, int id) {
        final String[] holder = new String[1];
        scenario.onActivity(activity -> {
            View view = activity.findViewById(id);
            if (view instanceof android.widget.TextView) {
                holder[0] = ((android.widget.TextView) view).getText().toString();
            }
        });
        return holder[0];
    }

    protected final boolean isViewEnabled(ActivityScenario<? extends Activity> scenario, int id) {
        final boolean[] holder = new boolean[1];
        scenario.onActivity(activity -> holder[0] = activity.findViewById(id).isEnabled());
        return holder[0];
    }

    protected final Intent mainIntent() {
        return new Intent(appContext(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    protected final Intent activityIntent(Class<?> cls, String language) {
        prepareLanguage(language);
        return new Intent(appContext(), cls)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    protected final long insertEntry(long timestamp, Double sugar, Double food,
                                     Double insulinShort, Double insulinLong, String comment) {
        EntryRecord record = new EntryRecord();
        record.timestamp = timestamp;
        record.sugar = sugar;
        record.foodCarbs = food;
        record.insulinShort = insulinShort;
        record.insulinLong = insulinLong;
        record.comment = comment;
        return repo().insertEntry(record);
    }

    protected final long insertSugar(long timestamp, double sugar) {
        return insertEntry(timestamp, sugar, null, null, null, null);
    }

    protected final String getString(Activity activity, int res, Object... args) {
        return args.length == 0 ? activity.getString(res) : activity.getString(res, args);
    }

    private static final ViewAction CLIPPED_HEADER_CLICK = new ViewAction() {
        private final ViewAction delegate = new GeneralClickAction(
                Tap.SINGLE, GeneralLocation.VISIBLE_CENTER, Press.FINGER, 0, 1);

        @Override
        public Matcher<View> getConstraints() {
            // The header back/close icons are intentionally shifted into the root padding by
            // -12dp, so only ~75% of the 48dp target is inside the padded parent and Espresso's
            // default 90% visible-area constraint rejects them. Keep injecting a real touch at
            // the visible center instead of calling View.performClick().
            return isDisplayingAtLeast(50);
        }

        @Override
        public String getDescription() {
            return delegate.getDescription();
        }

        @Override
        public void perform(UiController uiController, View view) {
            delegate.perform(uiController, view);
        }
    };

    protected final void clickId(int id) {
        if (id == R.id.backButton || id == R.id.closeButton) {
            onView(withId(id)).perform(CLIPPED_HEADER_CLICK);
            return;
        }
        onView(withId(id)).perform(click());
    }

    protected final void clickIdScrolled(int id) {
        onView(withId(id)).perform(scrollTo(), click());
    }

    protected final void replaceTextId(int id, String value) {
        onView(withId(id)).perform(replaceText(value), closeSoftKeyboard());
    }

    protected final void replaceTextIdKeepKeyboard(int id, String value) {
        onView(withId(id)).perform(replaceText(value));
    }

    protected final void typeTextId(int id, String value) {
        onView(withId(id)).perform(replaceText(value));
    }

    protected final void assertDisplayedId(int id) {
        onView(withId(id)).check(matches(isDisplayed()));
    }

    protected final void assertDisplayedText(int stringRes) {
        onView(withText(stringRes)).check(matches(isDisplayed()));
    }

    protected final void assertDisplayedText(String text) {
        onView(withText(text)).check(matches(isDisplayed()));
    }

    /** Waits until the view matching the matcher is displayed; does not use Thread.sleep. */
    private void uiIdlePause() {
        try {
            instrumentation().getUiAutomation().waitForIdle(25, 100);
        } catch (TimeoutException ignored) {
            // Accessibility idle timeout is fine; next loop iteration re-checks.
        }
    }

    protected final void waitForView(Matcher<View> matcher, long timeoutMs) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        Throwable last = null;
        while (SystemClock.uptimeMillis() < deadline) {
            try {
                onView(matcher).check(matches(isDisplayed()));
                return;
            } catch (NoMatchingViewException | AssertionError e) {
                last = e;
                uiIdlePause();
            }
        }
        throw new AssertionError("View not displayed within " + timeoutMs + " ms: "
                + matcher, last);
    }

    protected final void waitForView(Matcher<View> matcher) {
        waitForView(matcher, TIMEOUT_MS);
    }

    protected final void waitForViewGone(Matcher<View> matcher, long timeoutMs) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        while (SystemClock.uptimeMillis() < deadline) {
            if (!isViewDisplayed(matcher)) {
                return;
            }
            uiIdlePause();
        }
        if (isViewDisplayed(matcher)) {
            throw new AssertionError("View still displayed after " + timeoutMs + " ms: "
                    + matcher);
        }
    }

    private boolean isViewDisplayed(Matcher<View> matcher) {
        try {
            onView(matcher).check(matches(isDisplayed()));
            return true;
        } catch (AssertionError | RuntimeException e) {
            return false;
        }
    }

    /**
     * Polls a condition until it becomes true. Uses accessibility idle waiting between
     * polls instead of Thread.sleep.
     */
    protected final void waitUntil(String description, long timeoutMs, BooleanSupplier condition) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        while (SystemClock.uptimeMillis() < deadline) {
            instrumentation().waitForIdleSync();
            Boolean value;
            try {
                value = condition.getAsBoolean();
            } catch (RuntimeException e) {
                value = false;
            }
            if (Boolean.TRUE.equals(value)) {
                return;
            }
            uiIdlePause();
        }
        throw new AssertionError("Condition not met within " + timeoutMs + " ms: "
                + description);
    }

    protected final void waitUntil(String description, BooleanSupplier condition) {
        waitUntil(description, TIMEOUT_MS, condition);
    }

    /** Polls an activity-scoped state provider on the main thread. */
    protected final <T> T readOnActivity(ActivityScenario<? extends Activity> scenario,
                                         Supplier<T> supplier) {
        final Object[] holder = new Object[1];
        scenario.onActivity(activity -> holder[0] = supplier.get());
        @SuppressWarnings("unchecked")
        T result = (T) holder[0];
        return result;
    }

    protected final void runOnMain(Runnable runnable) {
        instrumentation().runOnMainSync(runnable);
    }

    /** Executes a shell command through UiAutomation (shell uid, no adb required). */
    protected final String shell(String command) {
        android.os.ParcelFileDescriptor pfd = instrumentation().getUiAutomation()
                .executeShellCommand(command);
        try (java.io.InputStream input = new android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd);
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toString(java.nio.charset.StandardCharsets.UTF_8.name()).trim();
        } catch (java.io.IOException e) {
            throw new AssertionError("Shell command failed: " + command, e);
        }
    }

    protected final java.util.List<String> downloadBackupNames() {
        java.util.List<String> result = new java.util.ArrayList<>();
        android.net.Uri uri = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        try (android.database.Cursor cursor = appContext().getContentResolver().query(
                uri,
                new String[]{android.provider.MediaStore.MediaColumns.DISPLAY_NAME},
                android.provider.MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?",
                new String[]{"%_sugar-diary-backup%"}, null)) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String name = cursor.getString(0);
                    if (name != null && (name.endsWith("_sugar-diary-backup.zip")
                            || name.matches(".*_sugar-diary-backup \\(\\d+\\)\\.zip"))) {
                        result.add(name);
                    }
                }
            }
        }
        java.util.Collections.sort(result);
        return result;
    }

    protected final void deleteBackupFiles() {
        android.net.Uri uri = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        for (String name : downloadBackupNames()) {
            appContext().getContentResolver().delete(uri,
                    android.provider.MediaStore.MediaColumns.DISPLAY_NAME + "=?",
                    new String[]{name});
        }
    }

    protected final android.net.Uri backupUri(String name) {
        android.net.Uri uri = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        try (android.database.Cursor cursor = appContext().getContentResolver().query(
                uri, new String[]{android.provider.MediaStore.MediaColumns._ID},
                android.provider.MediaStore.MediaColumns.DISPLAY_NAME + "=?",
                new String[]{name}, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                long id = cursor.getLong(0);
                return android.content.ContentUris.withAppendedId(uri, id);
            }
        }
        return null;
    }

    protected final long backupSize(String name) {
        android.net.Uri uri = backupUri(name);
        if (uri == null) {
            return -1;
        }
        try (android.database.Cursor cursor = appContext().getContentResolver().query(
                uri, new String[]{android.provider.MediaStore.MediaColumns.SIZE},
                null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        }
        return -1;
    }

    protected final String backupHeader(String name, int count) {
        android.net.Uri uri = backupUri(name);
        if (uri == null) {
            return "";
        }
        try (java.io.InputStream input = appContext().getContentResolver()
                .openInputStream(uri)) {
            if (input == null) {
                return "";
            }
            byte[] buffer = new byte[count];
            int read = input.read(buffer);
            if (read <= 0) {
                return "";
            }
            return new String(buffer, 0, read, java.nio.charset.StandardCharsets.US_ASCII);
        } catch (java.io.IOException e) {
            return "";
        }
    }
}
