/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.view.View
 *  androidx.appcompat.app.AppCompatDelegate
 *  androidx.core.os.LocaleListCompat
 *  androidx.test.core.app.ActivityScenario
 *  androidx.test.espresso.Espresso
 *  androidx.test.espresso.ViewAction
 *  androidx.test.espresso.action.ViewActions
 *  androidx.test.espresso.assertion.ViewAssertions
 *  androidx.test.espresso.matcher.ViewMatchers
 *  androidx.test.ext.junit.runners.AndroidJUnit4
 *  org.hamcrest.Matcher
 *  org.junit.Assert
 *  org.junit.Test
 *  org.junit.runner.RunWith
 *  ru.sugardiary.app.LanguageActivity
 *  ru.sugardiary.app.MainActivity
 *  ru.sugardiary.app.R$id
 *  ru.sugardiary.app.SettingsActivity
 */
package ru.sugardiary.app.qa;

import android.view.View;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.assertion.ViewAssertions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import org.hamcrest.Matcher;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import ru.sugardiary.app.LanguageActivity;
import ru.sugardiary.app.MainActivity;
import ru.sugardiary.app.R;
import ru.sugardiary.app.SettingsActivity;
import ru.sugardiary.app.qa.QaCase;
import ru.sugardiary.app.qa.QaTestBase;

@RunWith(value=AndroidJUnit4.class)
public class FirstLaunchTest
extends QaTestBase {
    @Test
    @QaCase(value="QA-FL-01")
    public void qa_fl_01_backOnLanguagePickerClosesAndShowsPickerAgain() {
        ActivityScenario<MainActivity> first = this.launch(MainActivity.class);
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.buttonRussian));
        this.assertDisplayedId(R.id.buttonEnglish);
        this.pressBack();
        this.waitUntil("app is in background after Back from language picker", () -> {
            String pkg = this.device().getCurrentPackageName();
            return pkg == null || !"ru.sugardiary.app".equals(pkg);
        });
        try (ActivityScenario<MainActivity> second = this.launch(MainActivity.class);){
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.buttonRussian));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.quickSugar)).check(ViewAssertions.doesNotExist());
            this.assertDisplayedId(R.id.buttonEnglish);
        }
        first.close();
    }

    @Test
    @QaCase(value="QA-FL-02")
    public void qa_fl_02_freshDataShowsLanguagePickerNotMain() {
        File[] files;
        ActivityScenario<MainActivity> fresh = this.launch(MainActivity.class);
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.buttonRussian));
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.quickSugar)).check(ViewAssertions.doesNotExist());
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.buttonRussian)).perform(new ViewAction[]{ViewActions.click()});
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
        try (ActivityScenario<LanguageActivity> bootstrap = this.launch(LanguageActivity.class);){
            this.instrumentation().runOnMainSync(() -> AppCompatDelegate.setApplicationLocales((LocaleListCompat)LocaleListCompat.forLanguageTags((String)"")));
            this.instrumentation().waitForIdleSync();
        }
        this.appContext().deleteDatabase("sugar_diary.db");
        File prefs = new File(this.appContext().getApplicationInfo().dataDir, "shared_prefs");
        if (prefs.isDirectory() && (files = prefs.listFiles()) != null) {
            for (File file : files) {
                file.delete();
            }
        }
        try (ActivityScenario<MainActivity> again = this.launch(MainActivity.class);){
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.buttonRussian));
            this.assertDisplayedId(R.id.buttonEnglish);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.quickSugar)).check(ViewAssertions.doesNotExist());
        }
        fresh.close();
    }

    @Test
    @QaCase(value="QA-FL-03")
    public void qa_fl_03_backFromMainDoesNotReturnToLanguagePicker() {
        ActivityScenario<MainActivity> first = this.launch(MainActivity.class);
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.buttonRussian));
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.buttonRussian)).perform(new ViewAction[]{ViewActions.click()});
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
        Assert.assertEquals((Object)"ru", (Object)this.currentLanguage());
        this.pressBack();
        this.waitUntil("app is closed after Back from main", () -> {
            String pkg = this.device().getCurrentPackageName();
            return pkg == null || !"ru.sugardiary.app".equals(pkg);
        });
        try (ActivityScenario<MainActivity> again = this.launch(MainActivity.class);){
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.buttonRussian)).check(ViewAssertions.doesNotExist());
            this.assertDisplayedId(R.id.titleText);
        }
        first.close();
    }

    @Test
    @QaCase(value="QA-FL-04")
    public void qa_fl_04_selectingAlreadySelectedLanguageAndBackKeepsLanguage() {
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            this.clickId(R.id.languageCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.rowRussian));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.radioRussian)).check(ViewAssertions.matches((Matcher)ViewMatchers.isChecked()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.rowRussian)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.rowRussian), 10000L);
            Assert.assertEquals((Object)"\u0420\u0443\u0441\u0441\u043a\u0438\u0439", (Object)this.activityText(scenario, R.id.languageValue));
            Assert.assertEquals((Object)"ru", (Object)this.currentLanguage());
            this.clickId(R.id.languageCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.rowEnglish));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.rowEnglish), 10000L);
            Assert.assertEquals((Object)"\u0420\u0443\u0441\u0441\u043a\u0438\u0439", (Object)this.activityText(scenario, R.id.languageValue));
            Assert.assertEquals((Object)"ru", (Object)this.currentLanguage());
            this.assertDisplayedId(R.id.titleText);
            Assert.assertEquals((Object)"\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438", (Object)this.activityText(scenario, R.id.titleText));
        }
    }
}

