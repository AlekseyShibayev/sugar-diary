package ru.sugardiary.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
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

import android.content.Context;
import android.content.Intent;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ReportBugTest {

    private static final String SAMPLE = "При экспорте не создаётся файл резервной копии";

    private static void launchRussian(SettingsScenario consumer) {
        LocaleListCompat original = AppCompatDelegate.getApplicationLocales();
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                    AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags("ru")));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            try (ActivityScenario<SettingsActivity> scenario =
                         ActivityScenario.launch(SettingsActivity.class)) {
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
                consumer.run(scenario);
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                    AppCompatDelegate.setApplicationLocales(original));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        }
    }

    private interface SettingsScenario {
        void run(ActivityScenario<SettingsActivity> scenario);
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
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            onView(withId(R.id.reportBugInput)).check(matches(isDisplayed()));
            onView(withId(R.id.reportBugInput)).check(matches(withText(SAMPLE)));
            onView(withText("Отправить")).check(matches(isEnabled()));

            onView(withText("Отменить")).perform(click());
            onView(withId(R.id.reportBugInput)).check(doesNotExist());
        });
    }
}
