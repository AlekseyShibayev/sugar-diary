package ru.sugardiary.app;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeDown;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import androidx.test.ext.junit.rules.ActivityScenarioRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TimeZoneSheetTest {

    @Rule
    public ActivityScenarioRule<SettingsActivity> activityRule =
            new ActivityScenarioRule<>(SettingsActivity.class);

    @Test
    public void opensAndStaysOpenWhileScrollingListUpAndDown() {
        onView(withId(R.id.timeZoneCard)).perform(scrollTo(), click());
        onView(withText(R.string.time_zone_dialog_title)).check(matches(isDisplayed()));

        onView(withId(R.id.timeZoneList)).perform(swipeUp());
        onView(withText(R.string.time_zone_dialog_title)).check(matches(isDisplayed()));

        onView(withId(R.id.timeZoneList)).perform(swipeDown());
        onView(withText(R.string.time_zone_dialog_title)).check(matches(isDisplayed()));

        onView(withId(R.id.timeZoneList)).perform(swipeDown());
        onView(withText(R.string.time_zone_dialog_title)).check(matches(isDisplayed()));
    }
}
