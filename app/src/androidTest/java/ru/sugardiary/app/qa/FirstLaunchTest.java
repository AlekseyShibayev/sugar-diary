package ru.sugardiary.app.qa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;

import ru.sugardiary.app.LanguageActivity;
import ru.sugardiary.app.MainActivity;
import ru.sugardiary.app.R;
import ru.sugardiary.app.SettingsActivity;

@RunWith(AndroidJUnit4.class)
public class FirstLaunchTest extends QaTestBase {

    @Test
    @QaCase("QA-FL-01")
    public void qa_fl_01_backOnLanguagePickerClosesAndShowsPickerAgain() {
        ActivityScenario<MainActivity> first = launch(MainActivity.class);
        waitForView(withId(R.id.buttonRussian));
        assertDisplayedId(R.id.buttonEnglish);

        pressBack();
        waitUntil("app is in background after Back from language picker", () -> {
            String pkg = device().getCurrentPackageName();
            return pkg == null || !"ru.sugardiary.app".equals(pkg);
        });

        try (ActivityScenario<MainActivity> second = launch(MainActivity.class)) {
            waitForView(withId(R.id.buttonRussian));
            onView(withId(R.id.quickSugar)).check(doesNotExist());
            assertDisplayedId(R.id.buttonEnglish);
        }
        first.close();
    }

    @Test
    @QaCase("QA-FL-02")
    public void qa_fl_02_freshDataShowsLanguagePickerNotMain() {
        ActivityScenario<MainActivity> fresh = launch(MainActivity.class);
        waitForView(withId(R.id.buttonRussian));
        onView(withId(R.id.quickSugar)).check(doesNotExist());
        onView(withId(R.id.buttonRussian)).perform(click());
        waitForView(withId(R.id.quickSugar));

        // Simulate clearing app data in-process (orchestrator already clears it before the test).
        try (ActivityScenario<LanguageActivity> bootstrap = launch(LanguageActivity.class)) {
            instrumentation().runOnMainSync(() -> {
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                        androidx.core.os.LocaleListCompat.forLanguageTags(""));
            });
            instrumentation().waitForIdleSync();
        }
        appContext().deleteDatabase("sugar_diary.db");
        File prefs = new File(appContext().getApplicationInfo().dataDir, "shared_prefs");
        if (prefs.isDirectory()) {
            File[] files = prefs.listFiles();
            if (files != null) {
                for (File file : files) {
                    //noinspection ResultOfMethodCallIgnored
                    file.delete();
                }
            }
        }

        try (ActivityScenario<MainActivity> again = launch(MainActivity.class)) {
            waitForView(withId(R.id.buttonRussian));
            assertDisplayedId(R.id.buttonEnglish);
            onView(withId(R.id.quickSugar)).check(doesNotExist());
        }
        fresh.close();
    }

    @Test
    @QaCase("QA-FL-03")
    public void qa_fl_03_backFromMainDoesNotReturnToLanguagePicker() {
        ActivityScenario<MainActivity> first = launch(MainActivity.class);
        waitForView(withId(R.id.buttonRussian));
        onView(withId(R.id.buttonRussian)).perform(click());
        waitForView(withId(R.id.quickSugar));
        assertEquals("ru", currentLanguage());

        pressBack();
        waitUntil("app is closed after Back from main", () -> {
            String pkg = device().getCurrentPackageName();
            return pkg == null || !"ru.sugardiary.app".equals(pkg);
        });

        try (ActivityScenario<MainActivity> again = launch(MainActivity.class)) {
            waitForView(withId(R.id.quickSugar));
            onView(withId(R.id.buttonRussian)).check(doesNotExist());
            assertDisplayedId(R.id.titleText);
        }
        first.close();
    }

    @Test
    @QaCase("QA-FL-04")
    public void qa_fl_04_selectingAlreadySelectedLanguageAndBackKeepsLanguage() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            clickId(R.id.languageCard);
            waitForView(withId(R.id.rowRussian));
            onView(withId(R.id.radioRussian)).check(matches(isChecked()));
            onView(withId(R.id.rowRussian)).perform(click());
            waitForViewGone(withId(R.id.rowRussian), TIMEOUT_MS);
            assertEquals("Русский", activityText(scenario, R.id.languageValue));
            assertEquals("ru", currentLanguage());

            clickId(R.id.languageCard);
            waitForView(withId(R.id.rowEnglish));
            pressBack();
            waitForViewGone(withId(R.id.rowEnglish), TIMEOUT_MS);
            assertEquals("Русский", activityText(scenario, R.id.languageValue));
            assertEquals("ru", currentLanguage());
            assertDisplayedId(R.id.titleText);
            assertEquals("Настройки", activityText(scenario, R.id.titleText));
        }
    }
}
