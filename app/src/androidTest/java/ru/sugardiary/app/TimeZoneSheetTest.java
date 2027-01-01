package ru.sugardiary.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeDown;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.os.LocaleList;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TimeZoneSheetTest {

    private static void launchRussian(Runnable test) {
        LocaleListCompat originalLocales = AppCompatDelegate.getApplicationLocales();
        try (ActivityScenario<SettingsActivity> scenario =
                     ActivityScenario.launch(SettingsActivity.class)) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                    AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags("ru")));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.recreate();
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                LocaleList locales = activity.getResources().getConfiguration().getLocales();
                assertNotNull(locales);
                assertEquals("ru", locales.get(0).getLanguage());
                assertEquals("Выберите часовой пояс",
                        activity.getString(R.string.time_zone_dialog_title));
            });
            test.run();
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                    AppCompatDelegate.setApplicationLocales(originalLocales));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        }
    }

    private static void openSheet() {
        onView(withId(R.id.timeZoneCard)).perform(scrollTo(), click());
        onView(withText(R.string.time_zone_dialog_title)).check(matches(isDisplayed()));
        onView(withText(R.string.action_cancel)).check(
                androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
    }

    @Test
    public void opensAndStaysOpenWhileScrollingListUpAndDown() {
        launchRussian(() -> {
            openSheet();

            onView(withId(R.id.timeZoneList)).perform(swipeUp());
            onView(withText(R.string.time_zone_dialog_title)).check(matches(isDisplayed()));

            onView(withId(R.id.timeZoneList)).perform(swipeDown());
            onView(withText(R.string.time_zone_dialog_title)).check(matches(isDisplayed()));

            onView(withId(R.id.timeZoneList)).perform(swipeDown());
            onView(withText(R.string.time_zone_dialog_title)).check(matches(isDisplayed()));
        });
    }

    @Test
    public void requestsRussianKeyboardAndFiltersByCyrillicQuery() {
        launchRussian(() -> {
            openSheet();

            onView(withId(R.id.searchInput)).check((view, noViewFoundException) -> {
                if (noViewFoundException != null) {
                    throw noViewFoundException;
                }
                LocaleList hintLocales = ((EditText) view).getImeHintLocales();
                assertNotNull(hintLocales);
                assertEquals("ru", hintLocales.get(0).getLanguage());
            });

            onView(withId(R.id.searchInput)).perform(replaceText("Бер"));
            onView(withText("Берлин")).check(matches(isDisplayed()));
        });
    }
}
