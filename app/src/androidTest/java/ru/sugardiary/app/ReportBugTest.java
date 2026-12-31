package ru.sugardiary.app;

import static androidx.test.espresso.Espresso.closeSoftKeyboard;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.intent.Intents.getIntents;
import static androidx.test.espresso.intent.Intents.init;
import static androidx.test.espresso.intent.Intents.intending;
import static androidx.test.espresso.intent.Intents.release;
import static androidx.test.espresso.intent.matcher.IntentMatchers.hasAction;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class ReportBugTest {

    private static final String SAMPLE = "При экспорте не создаётся файл резервной копии";

    private static void launchRussian(SettingsScenario consumer) {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        LocaleListCompat original = AppCompatDelegate.getApplicationLocales();
        try {
            // AppCompat needs an attached activity to persist the locale; applying it to this
            // bootstrap recreates that activity instead of racing with a launched scenario.
            try (ActivityScenario<LanguageActivity> bootstrap =
                         ActivityScenario.launch(LanguageActivity.class)) {
                instrumentation.waitForIdleSync();
                instrumentation.runOnMainSync(() -> AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags("ru")));
                instrumentation.waitForIdleSync();
            }
            try (ActivityScenario<SettingsActivity> scenario =
                         ActivityScenario.launch(SettingsActivity.class)) {
                instrumentation.waitForIdleSync();
                consumer.run(scenario);
            }
        } finally {
            instrumentation.runOnMainSync(() ->
                    AppCompatDelegate.setApplicationLocales(original));
            instrumentation.waitForIdleSync();
        }
    }

    private interface SettingsScenario {
        void run(ActivityScenario<SettingsActivity> scenario);
    }

    private static void waitForReportBugDialog() {
        long deadline = SystemClock.uptimeMillis() + 10_000L;
        AssertionError last = null;
        while (SystemClock.uptimeMillis() < deadline) {
            try {
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                onView(withId(R.id.reportBugInput)).check(matches(isDisplayed()));
                return;
            } catch (AssertionError | RuntimeException e) {
                last = e instanceof AssertionError
                        ? (AssertionError) e : new AssertionError(e);
            }
        }
        throw last != null ? last : new AssertionError("Report bug dialog not shown");
    }

    @Test
    public void sendIntentContainsRecipientSubjectAndBody() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Intent send = ReportBug.buildSendIntent(context, SAMPLE);
        assertEquals(Intent.ACTION_SEND, send.getAction());
        assertEquals("text/plain", send.getType());
        String[] recipients = send.getStringArrayExtra(Intent.EXTRA_EMAIL);
        assertNotNull(recipients);
        assertEquals(1, recipients.length);
        assertEquals("support.sugar.diary@gmail.com", recipients[0]);
        assertEquals(context.getString(R.string.report_bug_subject),
                send.getStringExtra(Intent.EXTRA_SUBJECT));
        assertEquals(SAMPLE, send.getStringExtra(Intent.EXTRA_TEXT));
        assertNull(send.getParcelableExtra(Intent.EXTRA_STREAM));
        assertNull(send.getClipData());

        Intent chooser = ReportBug.buildChooserIntent(context, SAMPLE);
        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
        Intent wrapped = chooser.getParcelableExtra(Intent.EXTRA_INTENT);
        assertNotNull(wrapped);
        assertEquals(SAMPLE, wrapped.getStringExtra(Intent.EXTRA_TEXT));
    }

    @Test
    public void reportBugCardOpensDialogValidatesTextCancelsAndRestoresDraft() {
        launchRussian(scenario -> {
            onView(withId(R.id.reportBugCard)).perform(scrollTo());
            onView(withId(R.id.reportBugCard)).check(matches(isDisplayed()));
            onView(withText("Сообщить об ошибке")).check(matches(isDisplayed()));
            onView(withId(R.id.reportBugCard)).perform(click());

            onView(withId(R.id.reportBugDialogTitle)).check(matches(isDisplayed()));
            onView(withId(R.id.reportBugInput)).check(matches(isDisplayed()));
            onView(withText("Отменить")).check(matches(isDisplayed()));
            onView(withText("Отправить")).check(matches(isDisplayed()));
            onView(withText("Отправить")).check(matches(not(isEnabled())));

            onView(withId(R.id.reportBugInput)).perform(replaceText("   "));
            onView(withText("Отправить")).check(matches(not(isEnabled())));

            onView(withId(R.id.reportBugInput)).perform(replaceText(SAMPLE));
            onView(withText("Отправить")).check(matches(isEnabled()));

            scenario.recreate();
            waitForReportBugDialog();
            onView(withId(R.id.reportBugInput)).check(matches(isDisplayed()));
            onView(withId(R.id.reportBugInput)).check(matches(withText(SAMPLE)));
            onView(withText("Отправить")).check(matches(isEnabled()));

            onView(withText("Отменить")).perform(click());
            onView(withId(R.id.reportBugInput)).check(doesNotExist());
        });
    }

    @Test
    public void sendButtonStartsChooserWithEmailAndClosesDialog() {
        init();
        try {
            intending(hasAction(Intent.ACTION_CHOOSER))
                    .respondWith(new Instrumentation.ActivityResult(
                            Activity.RESULT_OK, null));
            launchRussian(scenario -> {
                AtomicReference<String> expectedSubject = new AtomicReference<>();
                scenario.onActivity(activity -> expectedSubject.set(
                        activity.getString(R.string.report_bug_subject)));

                onView(withId(R.id.reportBugCard)).perform(scrollTo(), click());
                onView(withId(R.id.reportBugInput)).perform(replaceText(SAMPLE));
                closeSoftKeyboard();
                onView(withText("Отправить")).perform(click());

                onView(withId(R.id.reportBugInput)).check(doesNotExist());

                Intent chooser = findChooserIntent();
                assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
                Intent send = chooser.getParcelableExtra(Intent.EXTRA_INTENT);
                assertNotNull(send);
                assertEquals(Intent.ACTION_SEND, send.getAction());
                assertEquals("text/plain", send.getType());
                String[] recipients = send.getStringArrayExtra(Intent.EXTRA_EMAIL);
                assertNotNull(recipients);
                assertEquals(1, recipients.length);
                assertEquals("support.sugar.diary@gmail.com", recipients[0]);
                assertEquals(expectedSubject.get(),
                        send.getStringExtra(Intent.EXTRA_SUBJECT));
                assertEquals(SAMPLE, send.getStringExtra(Intent.EXTRA_TEXT));
                assertFalse(send.hasExtra(Intent.EXTRA_STREAM));
                assertNull(send.getParcelableExtra(Intent.EXTRA_STREAM));
                assertNull(send.getClipData());
                assertFalse(chooser.hasExtra(Intent.EXTRA_STREAM));
                assertNull(chooser.getClipData());
            });
        } finally {
            release();
        }
    }

    @Test
    public void noEmailAppShowsSnackbarAndKeepsDialogOpen() {
        try {
            ReportBug.setLauncherForTests(new ReportBug.Launcher() {
                @Override
                public boolean canResolve(Activity activity, Intent send) {
                    return false;
                }

                @Override
                public void start(Activity activity, Intent chooser) {
                    throw new AssertionError("Chooser must not be launched");
                }
            });
            launchRussian(scenario -> {
                AtomicReference<String> expectedMessage = new AtomicReference<>();
                scenario.onActivity(activity -> expectedMessage.set(
                        activity.getString(R.string.report_bug_no_app)));

                onView(withId(R.id.reportBugCard)).perform(scrollTo(), click());
                onView(withId(R.id.reportBugInput)).perform(replaceText(SAMPLE));
                closeSoftKeyboard();
                onView(withText("Отправить")).perform(click());

                onView(withText(expectedMessage.get())).check(matches(isDisplayed()));
                onView(withId(R.id.reportBugDialogTitle)).check(matches(isDisplayed()));
                onView(withId(R.id.reportBugInput)).check(matches(isDisplayed()));
                onView(withId(R.id.reportBugInput)).check(matches(withText(SAMPLE)));
            });
        } finally {
            ReportBug.setLauncherForTests(null);
        }
    }

    @Test
    public void activityNotFoundShowsSnackbarWithoutCrashAndKeepsDraft() {
        try {
            ReportBug.setLauncherForTests(new ReportBug.Launcher() {
                @Override
                public boolean canResolve(Activity activity, Intent send) {
                    return true;
                }

                @Override
                public void start(Activity activity, Intent chooser) {
                    throw new ActivityNotFoundException("No email app");
                }
            });
            launchRussian(scenario -> {
                AtomicReference<String> expectedMessage = new AtomicReference<>();
                scenario.onActivity(activity -> expectedMessage.set(
                        activity.getString(R.string.report_bug_no_app)));

                onView(withId(R.id.reportBugCard)).perform(scrollTo(), click());
                onView(withId(R.id.reportBugInput)).perform(replaceText(SAMPLE));
                closeSoftKeyboard();
                onView(withText("Отправить")).perform(click());

                onView(withText(expectedMessage.get())).check(matches(isDisplayed()));
                onView(withId(R.id.reportBugInput)).check(matches(isDisplayed()));
                onView(withId(R.id.reportBugInput)).check(matches(withText(SAMPLE)));
            });
        } finally {
            ReportBug.setLauncherForTests(null);
        }
    }

    private static Intent findChooserIntent() {
        List<Intent> intents = getIntents();
        Intent chooser = null;
        for (Intent intent : intents) {
            if (Intent.ACTION_CHOOSER.equals(intent.getAction())) {
                assertNull("Only one chooser intent expected", chooser);
                chooser = intent;
            }
        }
        assertNotNull("Chooser intent was not started", chooser);
        return chooser;
    }
}
