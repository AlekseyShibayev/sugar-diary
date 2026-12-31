/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.app.Activity
 *  android.app.Instrumentation
 *  android.content.ContentUris
 *  android.content.Context
 *  android.content.Intent
 *  android.database.Cursor
 *  android.net.Uri
 *  android.os.ParcelFileDescriptor
 *  android.os.ParcelFileDescriptor$AutoCloseInputStream
 *  android.os.SystemClock
 *  android.provider.MediaStore$Downloads
 *  android.view.View
 *  android.widget.TextView
 *  androidx.appcompat.app.AppCompatDelegate
 *  androidx.core.os.LocaleListCompat
 *  androidx.test.core.app.ActivityScenario
 *  androidx.test.espresso.Espresso
 *  androidx.test.espresso.NoMatchingViewException
 *  androidx.test.espresso.PerformException
 *  androidx.test.espresso.UiController
 *  androidx.test.espresso.ViewAction
 *  androidx.test.espresso.action.ViewActions
 *  androidx.test.espresso.assertion.ViewAssertions
 *  androidx.test.espresso.matcher.ViewMatchers
 *  androidx.test.platform.app.InstrumentationRegistry
 *  androidx.test.uiautomator.UiDevice
 *  org.hamcrest.Matcher
 *  org.junit.After
 *  org.junit.Before
 *  org.junit.Rule
 *  ru.sugardiary.app.DiaryRepository
 *  ru.sugardiary.app.EntryActivity
 *  ru.sugardiary.app.EntryRecord
 *  ru.sugardiary.app.LanguageActivity
 *  ru.sugardiary.app.MainActivity
 *  ru.sugardiary.app.RecordsActivity
 *  ru.sugardiary.app.SettingsActivity
 */
package ru.sugardiary.app.qa;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Rect;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.CompoundButton;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.FailureHandler;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.PerformException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.assertion.ViewAssertions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import ru.sugardiary.app.DiaryRepository;
import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.LanguageActivity;
import ru.sugardiary.app.MainActivity;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.SettingsActivity;
import ru.sugardiary.app.qa.QaFailureWatcher;

public abstract class QaTestBase {
    protected static final long TIMEOUT_MS = 10000L;
    @Rule
    public final QaFailureWatcher qaFailureWatcher = new QaFailureWatcher();
    protected DiaryRepository repository;
    private boolean defaultNightModeOverridden;
    private boolean orientationChanged;
    private static final ViewAction CLIPPED_HEADER_CLICK = new ViewAction(){

        public Matcher<View> getConstraints() {
            return ViewMatchers.isDisplayingAtLeast(1);
        }

        public String getDescription() {
            return "click clipped header button in visible area";
        }

        public void perform(UiController uiController, View view) {
            Rect visible = new Rect(0, 0, view.getWidth(), view.getHeight());
            int offsetX = 0;
            int offsetY = 0;
            View child = view;
            ViewParent parent = view.getParent();
            while (parent instanceof View) {
                View parentView = (View)parent;
                offsetX += child.getLeft() - parentView.getScrollX();
                offsetY += child.getTop() - parentView.getScrollY();
                if (!visible.intersect(-offsetX, -offsetY,
                        parentView.getWidth() - offsetX, parentView.getHeight() - offsetY)) {
                    throw new AssertionError("Header button is clipped out of parent bounds: " + view);
                }
                child = parentView;
                parent = parentView.getParent();
            }
            if (visible.isEmpty()) {
                throw new AssertionError("Header button has no visible area: " + view);
            }
            int[] location = new int[2];
            view.getLocationOnScreen(location);
            float[] coordinates = new float[]{
                    location[0] + visible.exactCenterX(),
                    location[1] + visible.exactCenterY()
            };
            MotionEvents.DownResultHolder down = MotionEvents.sendDown(
                    uiController, coordinates, Press.FINGER.describePrecision());
            boolean sentUp;
            try {
                sentUp = MotionEvents.sendUp(uiController, down.down);
                if (!sentUp) {
                    MotionEvents.sendCancel(uiController, down.down);
                }
            }
            finally {
                down.down.recycle();
            }
            if (!sentUp) {
                throw new AssertionError("Cannot inject touch up on header button: " + view);
            }
            uiController.loopMainThreadUntilIdle();
        }
    };

    protected final Instrumentation instrumentation() {
        return InstrumentationRegistry.getInstrumentation();
    }

    protected final Context appContext() {
        return this.instrumentation().getTargetContext();
    }

    protected final UiDevice device() {
        return UiDevice.getInstance((Instrumentation)this.instrumentation());
    }

    @Before
    public void qaSetUp() {
        // Espresso's default failure handler tries to take a screenshot for every failed
        // interaction (including expected misses inside waitForView/waitForViewGone), and
        // that screenshot call blocks for 5s on this emulator. Failures are captured by
        // QaFailureWatcher at the test level instead.
        Espresso.setFailureHandler(new FailureHandler(){
            public void handle(Throwable error, Matcher<View> viewMatcher) {
                if (error instanceof RuntimeException) {
                    throw (RuntimeException)error;
                }
                if (error instanceof Error) {
                    throw (Error)error;
                }
                throw new RuntimeException(error);
            }
        });
        this.instrumentation().waitForIdleSync();
    }

    @After
    public void qaTearDown() {
        try {
            if (this.orientationChanged) {
                this.device().setOrientationNatural();
                this.device().waitForIdle();
                this.orientationChanged = false;
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
        try {
            if (this.defaultNightModeOverridden) {
                this.setNightMode(-1);
                this.defaultNightModeOverridden = false;
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
        if (this.repository != null) {
            this.repository.close();
            this.repository = null;
        }
    }

    protected final DiaryRepository repo() {
        if (this.repository == null) {
            this.repository = new DiaryRepository(this.appContext());
        }
        return this.repository;
    }

    protected final void setLanguage(String languageTag) {
        this.instrumentation().runOnMainSync(() -> AppCompatDelegate.setApplicationLocales((LocaleListCompat)LocaleListCompat.forLanguageTags((String)languageTag)));
        this.instrumentation().waitForIdleSync();
    }

    protected final void prepareLanguage(String languageTag) {
        String currentTag;
        String expected = languageTag == null ? "" : languageTag;
        LocaleListCompat current = AppCompatDelegate.getApplicationLocales();
        String string2 = currentTag = current.isEmpty() ? "" : current.get(0).getLanguage();
        if (expected.equals(currentTag)) {
            return;
        }
        try (ActivityScenario bootstrap = ActivityScenario.launch(LanguageActivity.class);){
            this.instrumentation().waitForIdleSync();
            this.instrumentation().runOnMainSync(() -> AppCompatDelegate.setApplicationLocales((LocaleListCompat)LocaleListCompat.forLanguageTags((String)expected)));
            this.instrumentation().waitForIdleSync();
        }
    }

    protected final String currentLanguage() {
        LocaleListCompat locales = AppCompatDelegate.getApplicationLocales();
        return locales.isEmpty() ? "" : locales.get(0).getLanguage();
    }

    protected final void setNightMode(int mode) {
        this.instrumentation().runOnMainSync(() -> AppCompatDelegate.setDefaultNightMode((int)mode));
        this.instrumentation().waitForIdleSync();
    }

    protected final void useNightMode(int mode) {
        this.defaultNightModeOverridden = true;
        this.setNightMode(mode);
    }

    protected final void rotateLandscape() {
        try {
            this.device().setOrientationLeft();
            this.orientationChanged = true;
            this.device().waitForIdle();
        }
        catch (Exception e) {
            throw new AssertionError("Cannot rotate device", e);
        }
    }

    protected final void pressBack() {
        this.device().pressBack();
        this.instrumentation().waitForIdleSync();
    }

    protected final <A extends Activity> ActivityScenario<A> launch(Class<A> activityClass) {
        ActivityScenario scenario = ActivityScenario.launch(activityClass);
        this.instrumentation().waitForIdleSync();
        return scenario;
    }

    protected final <A extends Activity> ActivityScenario<A> launch(Class<A> activityClass, Intent intent) {
        ActivityScenario scenario = ActivityScenario.launch((Intent)intent);
        this.instrumentation().waitForIdleSync();
        return scenario;
    }

    protected final ActivityScenario<MainActivity> launchMainWithRussian() {
        this.prepareLanguage("ru");
        return this.launch(MainActivity.class);
    }

    protected final ActivityScenario<MainActivity> launchMainWithEnglish() {
        this.prepareLanguage("en");
        return this.launch(MainActivity.class);
    }

    protected final <A extends Activity> ActivityScenario<A> launchLocalized(Class<A> cls, String language) {
        this.prepareLanguage(language);
        return this.launch(cls);
    }

    protected final ActivityScenario<EntryActivity> launchNewEntry(String language, String block) {
        this.prepareLanguage(language);
        Intent intent = new Intent(this.appContext(), EntryActivity.class);
        if (block != null) {
            intent.putExtra("initial_block", block);
        }
        return this.launch(EntryActivity.class, intent);
    }

    protected final ActivityScenario<EntryActivity> launchEditEntry(String language, long entryId) {
        this.prepareLanguage(language);
        Intent intent = new Intent(this.appContext(), EntryActivity.class);
        intent.putExtra("entry_id", entryId);
        return this.launch(EntryActivity.class, intent);
    }

    protected final ActivityScenario<RecordsActivity> launchRecords(String language) {
        this.prepareLanguage(language);
        return this.launch(RecordsActivity.class);
    }

    protected final ActivityScenario<SettingsActivity> launchSettings(String language) {
        this.prepareLanguage(language);
        return this.launch(SettingsActivity.class);
    }

    protected final String activityText(ActivityScenario<? extends Activity> scenario, int id2) {
        String[] holder = new String[1];
        scenario.onActivity(activity -> {
            View view = activity.findViewById(id2);
            if (view instanceof TextView) {
                holder[0] = ((TextView)view).getText().toString();
            }
        });
        return holder[0];
    }

    protected final View findRowWithSwitchByTitle(Activity activity, String titleText) {
        View title = findTextExact(activity.getWindow().getDecorView(), titleText);
        if (title == null) {
            return null;
        }
        View current = title;
        for (int depth = 0; depth < 6 && current != null; depth++) {
            if (findCompoundButton(current) != null) {
                return current;
            }
            ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return null;
    }

    protected final CompoundButton findSwitchByTitle(Activity activity, String titleText) {
        View title = findTextExact(activity.getWindow().getDecorView(), titleText);
        if (title == null) {
            return null;
        }
        View current = title;
        for (int depth = 0; depth < 6 && current != null; depth++) {
            CompoundButton button = findCompoundButton(current);
            if (button != null) {
                return button;
            }
            ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return null;
    }

    protected final boolean hasVisibleTextContaining(Activity activity, String part) {
        return findVisibleTextContaining(activity.getWindow().getDecorView(), part) != null;
    }

    private static View findTextExact(View view, String text) {
        if (view instanceof TextView && text.equals(((TextView) view).getText().toString())) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findTextExact(group.getChildAt(i), text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static CompoundButton findCompoundButton(View view) {
        if (view instanceof CompoundButton) {
            return (CompoundButton) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                CompoundButton found = findCompoundButton(group.getChildAt(i));
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static TextView findVisibleTextContaining(View view, String part) {
        if (!view.isShown()) {
            return null;
        }
        if (view instanceof TextView) {
            String text = ((TextView) view).getText().toString();
            if (text.toLowerCase().contains(part.toLowerCase())) {
                return (TextView) view;
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findVisibleTextContaining(group.getChildAt(i), part);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    protected final boolean isViewEnabled(ActivityScenario<? extends Activity> scenario, int id2) {
        boolean[] holder = new boolean[1];
        scenario.onActivity(activity -> {
            holder[0] = activity.findViewById(id2).isEnabled();
        });
        return holder[0];
    }

    protected final Intent mainIntent() {
        return new Intent(this.appContext(), MainActivity.class).addFlags(0x10008000);
    }

    protected final Intent activityIntent(Class<?> cls, String language) {
        this.prepareLanguage(language);
        return new Intent(this.appContext(), cls).addFlags(0x10008000);
    }

    protected final long insertEntry(long timestamp, Double sugar, Double food, Double insulinShort, Double insulinLong, String comment) {
        EntryRecord record = new EntryRecord();
        record.timestamp = timestamp;
        record.sugar = sugar;
        record.foodCarbs = food;
        record.insulinShort = insulinShort;
        record.insulinLong = insulinLong;
        record.comment = comment;
        return this.repo().insertEntry(record);
    }

    protected final long insertSugar(long timestamp, double sugar) {
        return this.insertEntry(timestamp, sugar, null, null, null, null);
    }

    protected final String getString(Activity activity, int res, Object ... args) {
        return args.length == 0 ? activity.getString(res) : activity.getString(res, args);
    }

    protected final void clickId(int id2) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).perform(new ViewAction[]{ViewActions.click()});
    }

    private static final ViewAction SCROLL_ABOVE_BOTTOM_ACTIONS = new ViewAction(){
        public Matcher<View> getConstraints() {
            return ViewMatchers.isDisplayingAtLeast(1);
        }

        public String getDescription() {
            return "scroll view above bottom actions overlay";
        }

        public void perform(UiController uiController, View view) {
            View root = view.getRootView();
            View actions = root.findViewById(R.id.bottomActions);
            View scroll = root.findViewById(R.id.scroll);
            if (scroll == null || !(scroll instanceof ScrollView)) {
                return;
            }
            long deadline = SystemClock.uptimeMillis() + 3000L;
            Rect visible = new Rect();
            while (true) {
                int[] viewLocation = new int[2];
                view.getLocationOnScreen(viewLocation);
                int[] scrollLocation = new int[2];
                scroll.getLocationOnScreen(scrollLocation);
                int safeBottom = scrollLocation[1] + scroll.getHeight();
                if (actions != null && actions.getVisibility() == View.VISIBLE) {
                    ViewParent actionsParent = actions.getParent();
                    boolean overlay = !(actionsParent instanceof View && ((View)actionsParent).getId() == R.id.scrollContent);
                    if (overlay) {
                        int[] actionsLocation = new int[2];
                        actions.getLocationOnScreen(actionsLocation);
                        int gap = view.getResources().getDimensionPixelSize(R.dimen.space_stack);
                        safeBottom = actionsLocation[1] - gap;
                    }
                }
                int delta = 0;
                int viewBottom = viewLocation[1] + view.getHeight();
                if (viewBottom > safeBottom) {
                    delta = viewBottom - safeBottom;
                } else if (viewLocation[1] < scrollLocation[1]) {
                    delta = viewLocation[1] - scrollLocation[1];
                }
                if (delta != 0) {
                    scroll.scrollBy(0, delta);
                    uiController.loopMainThreadUntilIdle();
                }
                view.getGlobalVisibleRect(visible);
                long totalArea = (long) view.getWidth() * view.getHeight();
                long visibleArea = (long) visible.width() * visible.height();
                if (totalArea > 0 && visibleArea * 100L >= totalArea * 90L) {
                    return;
                }
                if (SystemClock.uptimeMillis() >= deadline) {
                    return;
                }
                uiController.loopMainThreadForAtLeast(50L);
            }
        }
    };

    protected final void clickHeaderId(int id2) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).perform(new ViewAction[]{CLIPPED_HEADER_CLICK});
    }

    protected final void clickIdScrolled(int id2) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).perform(new ViewAction[]{ViewActions.scrollTo(), SCROLL_ABOVE_BOTTOM_ACTIONS, ViewActions.click()});
    }

    protected final void replaceTextId(int id2, String value) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).perform(new ViewAction[]{ViewActions.replaceText((String)value), ViewActions.closeSoftKeyboard()});
    }

    protected final void replaceTextIdKeepKeyboard(int id2, String value) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).perform(new ViewAction[]{ViewActions.replaceText((String)value)});
    }

    protected final void typeTextId(int id2, String value) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).perform(new ViewAction[]{ViewActions.replaceText((String)value)});
    }

    protected final void assertDisplayedId(int id2) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
    }

    protected final void assertDisplayedText(int stringRes) {
        Espresso.onView((Matcher)ViewMatchers.withText((int)stringRes)).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
    }

    protected final void assertDisplayedText(String text) {
        Espresso.onView((Matcher)ViewMatchers.withText((String)text)).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
    }

    private void uiIdlePause() {
        try {
            this.instrumentation().getUiAutomation().waitForIdle(25L, 100L);
        }
        catch (TimeoutException timeoutException) {
            // empty catch block
        }
    }

    protected final void waitForView(Matcher<View> matcher, long timeoutMs) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        Object last = null;
        while (SystemClock.uptimeMillis() < deadline) {
            try {
                Espresso.onView(matcher).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
                return;
            }
            catch (RuntimeException | AssertionError e) {
                last = e;
                this.uiIdlePause();
            }
        }
        throw new AssertionError("View not displayed within " + timeoutMs + " ms: " + matcher, (Throwable)last);
    }

    protected final void waitForView(Matcher<View> matcher) {
        this.waitForView(matcher, 10000L);
    }

    protected final void waitForViewGone(Matcher<View> matcher, long timeoutMs) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        while (SystemClock.uptimeMillis() < deadline) {
            if (!this.isViewDisplayed(matcher)) {
                return;
            }
            this.uiIdlePause();
        }
        if (this.isViewDisplayed(matcher)) {
            throw new AssertionError((Object)("View still displayed after " + timeoutMs + " ms: " + matcher));
        }
    }

    private boolean isViewDisplayed(Matcher<View> matcher) {
        try {
            Espresso.onView(matcher).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            return true;
        }
        catch (AssertionError | RuntimeException e) {
            return false;
        }
    }

    protected final void waitUntil(String description, long timeoutMs, BooleanSupplier condition) {
        long deadline = SystemClock.uptimeMillis() + timeoutMs;
        while (SystemClock.uptimeMillis() < deadline) {
            Boolean value;
            this.instrumentation().waitForIdleSync();
            try {
                value = condition.getAsBoolean();
            }
            catch (RuntimeException e) {
                value = false;
            }
            if (Boolean.TRUE.equals(value)) {
                return;
            }
            this.uiIdlePause();
        }
        throw new AssertionError((Object)("Condition not met within " + timeoutMs + " ms: " + description));
    }

    protected final void waitUntil(String description, BooleanSupplier condition) {
        this.waitUntil(description, 10000L, condition);
    }

    protected final <T> T readOnActivity(ActivityScenario<? extends Activity> scenario, Supplier<T> supplier) {
        Object[] holder = new Object[1];
        scenario.onActivity(activity -> {
            holder[0] = supplier.get();
        });
        Object result = holder[0];
        return (T)result;
    }

    protected final void runOnMain(Runnable runnable) {
        this.instrumentation().runOnMainSync(runnable);
    }

    /*
     * Enabled aggressive exception aggregation
     */
    protected final String shell(String command) {
        ParcelFileDescriptor pfd = this.instrumentation().getUiAutomation().executeShellCommand(command);
        try (ParcelFileDescriptor.AutoCloseInputStream input = new ParcelFileDescriptor.AutoCloseInputStream(pfd);){
            String string2;
            try (ByteArrayOutputStream output = new ByteArrayOutputStream();){
                int read;
                byte[] buffer = new byte[4096];
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
                string2 = output.toString(StandardCharsets.UTF_8.name()).trim();
            }
            return string2;
        }
        catch (IOException e) {
            throw new AssertionError("Shell command failed: " + command, e);
        }
    }

    protected final List<String> downloadBackupNames() {
        ArrayList<String> result = new ArrayList<String>();
        Uri uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        try (Cursor cursor = this.appContext().getContentResolver().query(uri, new String[]{"_display_name"}, "_display_name LIKE ?", new String[]{"%_sugar-diary-backup%"}, null);){
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String name = cursor.getString(0);
                    if (name == null || !name.endsWith("_sugar-diary-backup.zip") && !name.matches(".*_sugar-diary-backup \\(\\d+\\)\\.zip")) continue;
                    result.add(name);
                }
            }
        }
        Collections.sort(result);
        return result;
    }

    protected final void deleteBackupFiles() {
        Uri uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        for (String name : this.downloadBackupNames()) {
            this.appContext().getContentResolver().delete(uri, "_display_name=?", new String[]{name});
        }
    }

    protected final Uri backupUri(String name) {
        Uri uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
        try (Cursor cursor = this.appContext().getContentResolver().query(uri, new String[]{"_id"}, "_display_name=?", new String[]{name}, null);){
            if (cursor != null && cursor.moveToFirst()) {
                long id2 = cursor.getLong(0);
                Uri uri2 = ContentUris.withAppendedId((Uri)uri, (long)id2);
                return uri2;
            }
        }
        return null;
    }

    protected final long backupSize(String name) {
        Uri uri = this.backupUri(name);
        if (uri == null) {
            return -1L;
        }
        try (Cursor cursor = this.appContext().getContentResolver().query(uri, new String[]{"_size"}, null, null, null);){
            if (cursor != null && cursor.moveToFirst()) {
                long l = cursor.getLong(0);
                return l;
            }
        }
        return -1L;
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    protected final String backupHeader(String name, int count) {
        Uri uri = this.backupUri(name);
        if (uri == null) {
            return "";
        }
        try (InputStream input = this.appContext().getContentResolver().openInputStream(uri);){
            if (input == null) {
                String string2 = "";
                return string2;
            }
            byte[] buffer = new byte[count];
            int read = input.read(buffer);
            if (read <= 0) {
                String string3 = "";
                return string3;
            }
            String string4 = new String(buffer, 0, read, StandardCharsets.US_ASCII);
            return string4;
        }
        catch (IOException e) {
            return "";
        }
    }
}

