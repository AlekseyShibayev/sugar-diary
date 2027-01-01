/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.app.Activity
 *  android.content.Context
 *  android.view.View
 *  android.widget.CompoundButton
 *  android.widget.RadioButton
 *  android.widget.TextView
 *  androidx.lifecycle.Lifecycle$State
 *  androidx.recyclerview.widget.LinearLayoutManager
 *  androidx.recyclerview.widget.RecyclerView
 *  androidx.recyclerview.widget.RecyclerView$ViewHolder
 *  androidx.test.core.app.ActivityScenario
 *  androidx.test.espresso.Espresso
 *  androidx.test.espresso.ViewAction
 *  androidx.test.espresso.action.ViewActions
 *  androidx.test.espresso.assertion.ViewAssertions
 *  androidx.test.espresso.contrib.RecyclerViewActions
 *  androidx.test.espresso.matcher.ViewMatchers
 *  androidx.test.ext.junit.runners.AndroidJUnit4
 *  org.hamcrest.Matcher
 *  org.hamcrest.Matchers
 *  org.junit.Assert
 *  org.junit.Test
 *  org.junit.runner.RunWith
 *  ru.sugardiary.app.EntryActivity
 *  ru.sugardiary.app.EntryRecord
 *  ru.sugardiary.app.R$dimen
 *  ru.sugardiary.app.R$id
 *  ru.sugardiary.app.R$string
 *  ru.sugardiary.app.RecordsActivity
 *  ru.sugardiary.app.SettingsActivity
 *  ru.sugardiary.app.TimeZoneCatalog
 *  ru.sugardiary.app.TimeZoneCatalog$Option
 */
package ru.sugardiary.app.qa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;


import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.RadioButton;
import android.widget.TextView;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.assertion.ViewAssertions;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.TimeZone;
import java.util.function.Consumer;
import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import ru.sugardiary.app.DiaryRepository;
import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.ReportBug;
import ru.sugardiary.app.SettingsActivity;
import ru.sugardiary.app.TimeZoneCatalog;
import ru.sugardiary.app.qa.QaCase;
import ru.sugardiary.app.qa.QaTestBase;

@RunWith(value=AndroidJUnit4.class)
public class SettingsTest
extends QaTestBase {
    private void waitForLanguageValue(ActivityScenario<SettingsActivity> scenario, String expected) {
        this.waitUntil("settings language value " + expected, () -> expected.equals(this.activityText((ActivityScenario<? extends Activity>)scenario, R.id.languageValue)));
    }

    private List<TimeZoneCatalog.Option> options() {
        return TimeZoneCatalog.sortedOptions((Context)this.appContext());
    }

    private static Matcher<View> city(int textRes) {
        return Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.cityName), (Matcher)ViewMatchers.withText((int)textRes), (Matcher)ViewMatchers.isDisplayed());
    }

    private String viewTextById(int id2) {
        String[] holder = new String[]{null};
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).check((view, e) -> {
            if (e != null) {
                throw e;
            }
            if (view instanceof TextView) {
                holder[0] = ((TextView)view).getText().toString();
            }
        });
        return holder[0];
    }

    private void checkTimeZoneList(Consumer<RecyclerView> consumer) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneList)).check((view, e) -> {
            if (e != null) {
                throw e;
            }
            consumer.accept((RecyclerView)view);
        });
    }

    @Test
    @QaCase(value="QA-SET-01")
    public void qa_set_01_switchRuToEnUpdatesSettingsSheetDialogAndSnackbar() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, null, null, null, null);
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            this.clickId(R.id.languageCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.rowEnglish));
            this.clickId(R.id.rowEnglish);
            this.waitForLanguageValue(scenario, "English");
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.titleText));
            Espresso.onView((Matcher)ViewMatchers.withText((String)"Settings")).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Assert.assertEquals((Object)"Settings", (Object)this.activityText(scenario, R.id.titleText));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"Language changed: English"), 3000L);
            scenario.onActivity(activity -> Assert.assertEquals((Object)"Interface language: English", (Object)activity.findViewById(R.id.languageCard).getContentDescription().toString()));
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withText((String)"Choose time zone")).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withText((String)"Records are shown in the selected time zone")).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_cancel)).check(ViewAssertions.doesNotExist());
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
        }
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("en", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"7,1"), ViewActions.closeSoftKeyboard()});
            this.pressBack();
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"Close without saving?"));
            Espresso.onView((Matcher)ViewMatchers.withText((String)"Changes will not be saved.")).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withText((String)"Don't save")).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            if (false)
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_cancel)).check(ViewAssertions.doesNotExist());
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_cancel)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withText((String)"Close without saving?"), 10000L);
        }
    }

    @Test
    @QaCase(value="QA-SET-02")
    public void qa_set_02_sheetStartsAtAlmatyWithoutAutoScrollToMoscow() {
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.timeZoneList));
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.tz_city_almaty));
            List<TimeZoneCatalog.Option> sorted = this.options();
            int moscowIndex = -1;
            for (int i = 0; i < sorted.size(); ++i) {
                if (!"Europe/Moscow".equals(sorted.get((int)i).zoneId)) continue;
                moscowIndex = i;
            }
            Assert.assertTrue((moscowIndex > 0 ? 1 : 0) != 0);
            int index = moscowIndex;
            this.checkTimeZoneList(list -> {
                LinearLayoutManager lm = (LinearLayoutManager)list.getLayoutManager();
                Assert.assertNotNull((Object)lm);
                Assert.assertEquals((long)0L, (long)lm.findFirstVisibleItemPosition());
                Assert.assertTrue((list.findViewHolderForAdapterPosition(index) == null ? 1 : 0) != 0);
                RecyclerView.ViewHolder first = list.findViewHolderForAdapterPosition(0);
                Assert.assertNotNull((Object)first);
                Assert.assertEquals((Object)"\u0410\u043b\u043c\u0430\u0442\u044b", (Object)((TextView)first.itemView.findViewById(R.id.cityName)).getText().toString());
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneList)).perform(new ViewAction[]{RecyclerViewActions.scrollToPosition((int)index)});
            this.waitForView(SettingsTest.city(R.string.tz_city_moscow));
            this.checkTimeZoneList(list -> {
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(index);
                Assert.assertNotNull((Object)holder);
                Assert.assertTrue((String)"row selected", (boolean)holder.itemView.isSelected());
                RadioButton radio = (RadioButton)holder.itemView.findViewById(R.id.radio);
                Assert.assertTrue((String)"radio checked", (boolean)radio.isChecked());
                Assert.assertTrue((String)"bold selected city", (boolean)((TextView)holder.itemView.findViewById(R.id.cityName)).getTypeface().isBold());
            });
        }
    }

    @Test
    @QaCase(value="QA-SET-03")
    public void qa_set_03_all40CitiesMax8RowsScrollInsideAndCancel() {
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.timeZoneList));
            float densityScale = this.appContext().getResources().getDisplayMetrics().density;
            int maxListHeight = this.appContext().getResources().getDimensionPixelSize(R.dimen.time_zone_list_max);
            this.checkTimeZoneList(list -> {
                Assert.assertNotNull((Object)list.getAdapter());
                Assert.assertEquals((long)40L, (long)list.getAdapter().getItemCount());
                Assert.assertTrue((String)"visible rows <= 8", (list.getChildCount() <= 8 ? 1 : 0) != 0);
                int minRow = Math.round(48.0f * densityScale);
                for (int i = 0; i < list.getChildCount(); ++i) {
                    Assert.assertTrue((String)"row height >= 48dp", (list.getChildAt(i).getHeight() >= minRow ? 1 : 0) != 0);
                }
                Assert.assertTrue((String)"list fits max height", (list.getHeight() <= maxListHeight ? 1 : 0) != 0);
                Assert.assertTrue((String)"list can scroll", (boolean)list.canScrollVertically(1));
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneList)).perform(new ViewAction[]{RecyclerViewActions.scrollToPosition((int)39)});
            this.instrumentation().waitForIdleSync();
            this.checkTimeZoneList(list -> {
                RecyclerView.ViewHolder last = list.findViewHolderForAdapterPosition(39);
                Assert.assertNotNull((String)"last city laid out", (Object)last);
                Assert.assertTrue((boolean)last.itemView.isShown());
            });
            Espresso.onView((Matcher<View>)ViewMatchers.withText((int)R.string.action_cancel)).check(ViewAssertions.doesNotExist());
            this.assertDisplayedId(R.id.timeZoneList);
        }
    }

    @Test
    @QaCase(value="QA-SET-04")
    public void qa_set_04_searchBerlinDelhiAndClearRestoresFullList() {
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"Europe/Berlin")});
            this.waitForView(SettingsTest.city(R.string.tz_city_berlin));
            Assert.assertEquals((long)1L, (long)this.timeZoneListCount());
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"UTC+5:30")});
            this.waitForView(SettingsTest.city(R.string.tz_city_delhi));
            Assert.assertEquals((long)1L, (long)this.timeZoneListCount());
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)""), ViewActions.closeSoftKeyboard()});
            this.waitForView(SettingsTest.city(R.string.tz_city_almaty));
            Assert.assertEquals((long)40L, (long)this.timeZoneListCount());
            this.checkTimeZoneList(list -> Assert.assertEquals((long)0L, (long)((LinearLayoutManager)list.getLayoutManager()).findFirstVisibleItemPosition()));
        }
    }

    private int timeZoneListCount() {
        int[] count = new int[]{-1};
        this.checkTimeZoneList(list -> {
            count[0] = list.getAdapter() == null ? -1 : list.getAdapter().getItemCount();
        });
        return count[0];
    }

    @Test
    @QaCase(value="QA-SET-05")
    public void qa_set_05_unknownCityShowsNoResultsAndCancelKeepsZone() {
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            String before = this.activityText(scenario, R.id.timeZoneValue);
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"\u0410\u0442\u043b\u0430\u043d\u0442\u0438\u0434\u0430"), ViewActions.closeSoftKeyboard()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.time_zone_no_results));
            Assert.assertEquals((long)0L, (long)this.timeZoneListCount());
            Espresso.onView((Matcher<View>)ViewMatchers.withText((int)R.string.action_cancel)).check(ViewAssertions.doesNotExist());
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            Assert.assertEquals((Object)before, (Object)this.activityText(scenario, R.id.timeZoneValue));
            Assert.assertEquals((Object)"Europe/Moscow", (Object)this.repo().getTimeZoneId());
        }
    }

    @Test
    @QaCase(value="QA-SET-07")
    public void qa_set_07_chooseBerlinPersistsAndShowsRecordsInBerlin() {
        long ts = Instant.parse("2024-01-01T22:30:00Z").toEpochMilli();
        this.insertEntry(ts, 6.8, null, null, null, null);
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"Berlin"), ViewActions.closeSoftKeyboard()});
            this.waitForView(SettingsTest.city(R.string.tz_city_berlin));
            Espresso.onView(SettingsTest.city(R.string.tz_city_berlin)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            Assert.assertEquals((Object)"Europe/Berlin", (Object)this.repo().getTimeZoneId());
            Assert.assertEquals((Object)"Europe/Berlin", (Object)this.activityText(scenario, R.id.timeZoneValue));
            String expectedSubtitle = this.appContext().getString(R.string.time_zone_value_sub, new Object[]{TimeZoneCatalog.utcOffset((String)"Europe/Berlin"), this.appContext().getString(R.string.tz_city_berlin)});
            Assert.assertEquals((Object)expectedSubtitle, (Object)this.activityText(scenario, R.id.timeZoneSubtitle));
        }
        try (ActivityScenario<SettingsActivity> restarted = this.launchSettings("ru");){
            Assert.assertEquals((Object)"Europe/Berlin", (Object)this.activityText(restarted, R.id.timeZoneValue));
            Assert.assertTrue((boolean)this.activityText(restarted, R.id.timeZoneSubtitle).contains("\u0411\u0435\u0440\u043b\u0438\u043d"));
        }
        try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"01.01 \u00b7 23:30"));
        }
    }

    @Test
    @QaCase(value="QA-SET-08")
    public void qa_set_08_closeSheetWithBackKeepsZoneAndResetsSearchOnReopen() {
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"\u0411\u0435\u0440\u043b\u0438\u043d"), ViewActions.closeSoftKeyboard()});
            this.waitForView(SettingsTest.city(R.string.tz_city_berlin));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.timeZoneList)).perform(new ViewAction[]{RecyclerViewActions.scrollToPosition((int)0)});
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            Assert.assertEquals((Object)"Europe/Moscow", (Object)this.repo().getTimeZoneId());
            Assert.assertEquals((Object)"Europe/Moscow", (Object)this.activityText(scenario, R.id.timeZoneValue));
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Assert.assertEquals((Object)"", (Object)this.viewTextById(R.id.searchInput));
            Assert.assertEquals((long)40L, (long)this.timeZoneListCount());
            this.waitForView(SettingsTest.city(R.string.tz_city_almaty));
            this.checkTimeZoneList(list -> Assert.assertEquals((long)0L, (long)((LinearLayoutManager)list.getLayoutManager()).findFirstVisibleItemPosition()));
            Assert.assertEquals((Object)"Europe/Moscow", (Object)this.repo().getTimeZoneId());
        }
    }

    @Test
    @QaCase(value="QA-SET-09")
    public void qa_set_09_timeZoneChangesRecalculateDatesAndReturnToMoscow() {
        long ts2330 = ZonedDateTime.of(2024, 1, 10, 23, 30, 0, 0, ZoneId.of("Europe/Moscow")).toInstant().toEpochMilli();
        long ts0200 = ZonedDateTime.of(2024, 1, 10, 2, 0, 0, 0, ZoneId.of("Europe/Moscow")).toInstant().toEpochMilli();
        this.insertEntry(ts2330, 5.0, null, null, null, null);
        this.insertEntry(ts0200, 6.0, null, null, null, null);
        this.repo().setTimeZoneId("Europe/Moscow");
        try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"10.01 \u00b7 23:30"));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"10.01 \u00b7 02:00"));
        }
        this.repo().setTimeZoneId("Asia/Tokyo");
        try (ActivityScenario<RecordsActivity> recordsTokyo = this.launchRecords("ru")) {
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"11.01 \u00b7 05:30"));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"10.01 \u00b7 08:00"));
        }
        this.repo().setTimeZoneId("America/New_York");
        try (ActivityScenario<RecordsActivity> recordsNy = this.launchRecords("ru")) {
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"10.01 \u00b7 15:30"));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"09.01 \u00b7 18:00"));
        }
        this.repo().setTimeZoneId("Europe/Moscow");
        try (ActivityScenario<RecordsActivity> recordsMoscow = this.launchRecords("ru")) {
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"10.01 \u00b7 23:30"));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"10.01 \u00b7 02:00"));
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Test
    @QaCase(value="QA-SET-10")
    public void qa_set_10_deviceTimeZoneChangeDoesNotAffectAppZoneAndNewEntryUsesNow() {
        String originalZone = this.shell("getprop persist.sys.timezone").trim();
        try {
            this.repo().setTimeZoneId("Europe/Moscow");
            long oldTimestamp = System.currentTimeMillis() - 3600000L;
            long oldId = this.insertEntry(oldTimestamp, 5.0, null, null, null, null);
            String cmd = "cmd alarm set-timezone America/Los_Angeles";
            this.shell(cmd);
            this.waitUntil("device timezone changed", () -> "America/Los_Angeles".equals(TimeZone.getDefault().getID()) || "America/Los_Angeles".equals(this.shell("getprop persist.sys.timezone").trim()));
            long before = System.currentTimeMillis();
            try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
                Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"7,7"), ViewActions.closeSoftKeyboard()});
                this.instrumentation().waitForIdleSync();
                this.clickId(R.id.saveButton);
            }
            long after = System.currentTimeMillis();
            Assert.assertEquals((Object)"Europe/Moscow", (Object)this.repo().getTimeZoneId());
            EntryRecord oldRecord = this.repo().getEntry(oldId);
            Assert.assertNotNull((Object)oldRecord);
            Assert.assertEquals((long)oldTimestamp, (long)oldRecord.timestamp);
            List entries = this.repo().getAllEntries();
            Assert.assertEquals((long)2L, (long)entries.size());
            EntryRecord newest = (EntryRecord)entries.get(0);
            Assert.assertEquals((double)7.7, (double)newest.sugar, (double)1.0E-4);
            Assert.assertTrue((String)"new entry timestamp is current moment", (newest.timestamp >= before - 1000L && newest.timestamp <= after + 1000L ? 1 : 0) != 0);
            try (ActivityScenario<RecordsActivity> records = this.launchRecords("ru");){
                this.waitForView((Matcher<View>)ViewMatchers.withText((String)"7,7"));
                ZonedDateTime expected = Instant.ofEpochMilli(newest.timestamp).atZone(ZoneId.of("Europe/Moscow"));
                String time = expected.format(DateTimeFormatter.ofPattern("HH:mm"));
                this.waitForView((Matcher<View>)ViewMatchers.withText((String)("\u0421\u0435\u0433\u043e\u0434\u043d\u044f \u00b7 " + time)));
            }
        }
        finally {
            this.shell("cmd alarm set-timezone " + originalZone);
        }
    }

    @Test
    @QaCase(value="QA-SET-11")
    public void qa_set_11_disableConfirmClosePersistsAndClosesEditWithoutDialog() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, null);
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.discardConfirmSwitch));
            scenario.onActivity(activity -> {
                CompoundButton sw = (CompoundButton)activity.findViewById(R.id.discardConfirmSwitch);
                Assert.assertTrue((boolean)sw.isChecked());
            });
            this.clickId(R.id.discardConfirmRow);
            this.waitUntil("skip confirmation stored", () -> this.repo().isSkipDiscardConfirmation());
            scenario.onActivity(activity -> Assert.assertFalse((boolean)((CompoundButton)activity.findViewById(R.id.discardConfirmSwitch)).isChecked()));
        }
        try (ActivityScenario<SettingsActivity> restarted = this.launchSettings("ru");){
            restarted.onActivity(activity -> Assert.assertFalse((boolean)((CompoundButton)activity.findViewById(R.id.discardConfirmSwitch)).isChecked()));
        }
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"9,1"), ViewActions.closeSoftKeyboard()});
            this.pressBack();
            this.waitUntil("edit closed without dialog", () -> edit.getState() == Lifecycle.State.DESTROYED);
        }
        EntryRecord record = this.repo().getEntry(id2);
        Assert.assertNotNull((Object)record);
        Assert.assertEquals((double)5.0, (double)record.sugar, (double)1.0E-4);
    }

    @Test
    @QaCase(value="QA-SET-12")
    public void qa_set_12_dontAskFromDialogThenEnableSwitchShowsDialogAgain() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, null);
        try (ActivityScenario<EntryActivity> edit = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"8,2"), ViewActions.closeSoftKeyboard()});
            this.pressBack();
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.discard_confirm_title));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.dontAskAgainCheckBox)).perform(new ViewAction[]{ViewActions.click()});
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_discard)).perform(new ViewAction[]{ViewActions.click()});
            this.waitUntil("edit closed", () -> edit.getState() == Lifecycle.State.DESTROYED);
        }
        Assert.assertTrue((boolean)this.repo().isSkipDiscardConfirmation());
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            settings.onActivity(activity -> Assert.assertFalse((boolean)((CompoundButton)activity.findViewById(R.id.discardConfirmSwitch)).isChecked()));
            this.clickId(R.id.discardConfirmRow);
            this.waitUntil("confirmation enabled again", () -> !this.repo().isSkipDiscardConfirmation());
            settings.onActivity(activity -> Assert.assertTrue((boolean)((CompoundButton)activity.findViewById(R.id.discardConfirmSwitch)).isChecked()));
        }
        try (ActivityScenario<EntryActivity> edit2 = this.launchEditEntry("ru", id2)) {
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"8,3"), ViewActions.closeSoftKeyboard()});
            this.pressBack();
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.discard_confirm_title));
            Espresso.onView((Matcher<View>)ViewMatchers.withId((int)R.id.dontAskAgainCheckBox)).check(ViewAssertions.matches((Matcher)Matchers.not((Matcher)ViewMatchers.isChecked())));
            Espresso.onView((Matcher<View>)ViewMatchers.withText((int)R.string.action_cancel)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withText((int)R.string.discard_confirm_title), 10000L);
            edit2.onActivity(activity -> Assert.assertFalse((boolean)activity.isFinishing()));
            this.assertDisplayedId(R.id.titleText);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Test
    @QaCase(value="QA-SET-13")
    public void qa_set_13_exportSavesZipWithTimestampNameAndSecondGetsSuffix() {
        this.deleteBackupFiles();
        try {
            this.repo().setTimeZoneId("Europe/Berlin");
            this.waitUntil("avoid minute boundary", 30000L, () -> {
                long seconds = System.currentTimeMillis() / 1000L % 60L;
                return seconds < 45L;
            });
            long before = System.currentTimeMillis();
            try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
                Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.downloadCard)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
                this.waitForView((Matcher<View>)ViewMatchers.withText((Matcher)Matchers.containsString((String)"\u0420\u0435\u0437\u0435\u0440\u0432\u043d\u0430\u044f \u043a\u043e\u043f\u0438\u044f \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0430:")));
                this.waitUntil("first backup file saved", () -> this.downloadBackupNames().size() == 1);
                List<String> firstList = this.downloadBackupNames();
                String firstName = firstList.get(0);
                Assert.assertTrue((String)("name pattern: " + firstName), (boolean)firstName.matches("\\d{2}\\.\\d{2}\\.\\d{4}_\\d{2}\\.\\d{2}_sugar-diary-backup\\.zip"));
                String stamp = firstName.substring(0, firstName.indexOf("_sugar-diary-backup"));
                LocalDateTime fileTime = LocalDateTime.parse(stamp, DateTimeFormatter.ofPattern("dd.MM.yyyy_HH.mm"));
                ZonedDateTime beforeZoned = Instant.ofEpochMilli(before).atZone(ZoneId.of("Europe/Berlin"));
                ZonedDateTime fileZoned = fileTime.atZone(ZoneId.of("Europe/Berlin"));
                long diffMinutes = Math.abs(Duration.between(beforeZoned, fileZoned).toMinutes());
                Assert.assertTrue((String)"file timestamp matches selected Berlin zone", (diffMinutes <= 1L ? 1 : 0) != 0);
                Espresso.onView((Matcher)ViewMatchers.withText((Matcher)Matchers.containsString((String)firstName))).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
                this.waitForViewGone((Matcher<View>)ViewMatchers.withText((Matcher)Matchers.containsString((String)"\u0420\u0435\u0437\u0435\u0440\u0432\u043d\u0430\u044f \u043a\u043e\u043f\u0438\u044f \u0441\u043e\u0445\u0440\u0430\u043d\u0435\u043d\u0430:")), 5000L);
                Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.downloadCard)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
                this.waitUntil("second backup file saved", () -> this.downloadBackupNames().size() == 2);
                Espresso.onView((Matcher)ViewMatchers.withText((Matcher)Matchers.containsString((String)" (1).zip"))).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
                List<String> names = this.downloadBackupNames();
                Assert.assertTrue((String)("first file expected: " + names), (boolean)names.contains(firstName));
                String stem = firstName.substring(0, firstName.length() - 4);
                String expectedSecond = stem + " (1).zip";
                Assert.assertTrue((String)("second export gets (1): " + names), (boolean)names.contains(expectedSecond));
                Assert.assertTrue((String)"first zip size", (this.backupSize(firstName) > 0L ? 1 : 0) != 0);
                Assert.assertTrue((String)"second zip size", (this.backupSize(expectedSecond) > 0L ? 1 : 0) != 0);
                Assert.assertEquals((Object)"PK", (Object)this.backupHeader(expectedSecond, 2));
            }
        }
        finally {
            this.deleteBackupFiles();
        }
    }

    @Test
    @QaCase(value="QA-SET-14")
    public void qa_set_14_aboutVersionLocalOnlyAndLongPressDoesNothing() {
        try (ActivityScenario<SettingsActivity> scenario = this.launchSettings("ru");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.aboutCard)).perform(new ViewAction[]{ViewActions.scrollTo()});
            Assert.assertEquals((Object)"\u0412\u0435\u0440\u0441\u0438\u044f 0.0.1", (Object)this.activityText(scenario, R.id.versionValue));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.data_local_only)).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.aboutCard)).perform(new ViewAction[]{ViewActions.longClick()});
            this.instrumentation().waitForIdleSync();
            this.assertDisplayedId(R.id.titleText);
            Assert.assertEquals((Object)"\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438", (Object)this.activityText(scenario, R.id.titleText));
        }
        try (ActivityScenario<SettingsActivity> scenarioEn = this.launchSettings("en")) {
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.aboutCard)).perform(new ViewAction[]{ViewActions.scrollTo()});
            Assert.assertEquals((Object)"Version 0.0.1", (Object)this.activityText(scenarioEn, R.id.versionValue));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.data_local_only)).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.aboutCard)).perform(new ViewAction[]{ViewActions.longClick()});
            this.instrumentation().waitForIdleSync();
            Assert.assertEquals((Object)"Settings", (Object)this.activityText(scenarioEn, R.id.titleText));
        }
    }
    private String badgeTextForCity(int cityRes) {
        String city = appContext().getString(cityRes);
        final String[] result = {null};
        checkTimeZoneList(list -> {
            for (int i = 0; i < list.getChildCount(); i++) {
                View row = list.getChildAt(i);
                TextView name = row.findViewById(R.id.cityName);
                if (city.equals(name.getText().toString())) {
                    result[0] = ((TextView) row.findViewById(R.id.utcBadge))
                            .getText().toString();
                    return;
                }
            }
        });
        assertNotNull("visible row for " + city, result[0]);
        return result[0];
    }

    private void setDeviceTime(Instant moment) {
        long millis = moment.toEpochMilli();
        shell("cmd alarm set-time " + millis);
        waitUntil("device time set to " + moment, 5000L,
                () -> Math.abs(System.currentTimeMillis() - millis) < 60_000L);
    }

    private void assertSheetOffsetLabels(String berlin, String delhi, String moscow) {
        clickId(R.id.timeZoneCard);
        waitForView(withId(R.id.searchInput));
        onView(withId(R.id.searchInput)).perform(replaceText("Europe/Berlin"));
        waitForView(city(R.string.tz_city_berlin));
        assertEquals(berlin, badgeTextForCity(R.string.tz_city_berlin));

        onView(withId(R.id.searchInput)).perform(replaceText("Дели"));
        waitForView(city(R.string.tz_city_delhi));
        assertEquals(delhi, badgeTextForCity(R.string.tz_city_delhi));

        onView(withId(R.id.searchInput)).perform(replaceText("Москва"));
        waitForView(city(R.string.tz_city_moscow));
        assertEquals(moscow, badgeTextForCity(R.string.tz_city_moscow));
        onView(withText(R.string.action_cancel)).check(ViewAssertions.doesNotExist());
        pressBack();
        waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
    }

    private void assertBerlinSubtitle(ActivityScenario<SettingsActivity> scenario,
                                      String offset) {
        String expected = appContext().getString(R.string.time_zone_value_sub, offset,
                appContext().getString(R.string.tz_city_berlin));
        assertEquals(expected, activityText(scenario, R.id.timeZoneSubtitle));
    }

    @Test
    @QaCase("QA-SET-06")
    public void qa_set_06_dstLabelsForBerlinDelhiAndMoscow() {
        String originalAutoTime = shell("settings get global auto_time").trim();
        long originalWall = System.currentTimeMillis();
        long startElapsed = SystemClock.elapsedRealtime();
        try {
            shell("settings put global auto_time 0");
            repo().setTimeZoneId("Europe/Berlin");

            setDeviceTime(Instant.parse("2024-01-15T12:00:00Z"));
            try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
                assertBerlinSubtitle(scenario, "UTC+1");
                assertSheetOffsetLabels("UTC+1", "UTC+5:30", "UTC+3");
            }

            setDeviceTime(Instant.parse("2024-07-01T12:00:00Z"));
            try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
                assertBerlinSubtitle(scenario, "UTC+2");
                assertSheetOffsetLabels("UTC+2", "UTC+5:30", "UTC+3");
            }
        } finally {
            long restored = originalWall + (SystemClock.elapsedRealtime() - startElapsed);
            shell("cmd alarm set-time " + restored);
            if (!originalAutoTime.isEmpty() && !"null".equals(originalAutoTime)) {
                shell("settings put global auto_time " + originalAutoTime);
            }
        }
    }

    private void openReportBugDialog() {
        onView(withId(R.id.reportBugCard)).perform(scrollTo(), click());
        waitForView(withId(R.id.reportBugDialogTitle));
    }

    @Test
    @QaCase("QA-SET-15")
    public void qa_set_15_reportBugRowOpensDialogWithEmptyState() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            onView(withId(R.id.reportBugCard)).perform(scrollTo());
            onView(withId(R.id.reportBugCard)).check(matches(isDisplayed()));
            onView(withText(R.string.report_bug)).check(matches(isDisplayed()));
            openReportBugDialog();

            onView(withId(R.id.reportBugDialogTitle)).check(matches(isDisplayed()));
            onView(withId(R.id.reportBugDialogTitle))
                    .check(matches(withText(R.string.report_bug)));
            onView(withId(R.id.reportBugInput)).check(matches(isDisplayed()));
            onView(withId(R.id.reportBugInput))
                    .check(matches(withHint(R.string.report_bug_placeholder)));
            onView(withId(R.id.reportBugInput)).check(matches(withText("")));
            onView(withText(R.string.report_bug_cancel)).check(matches(isDisplayed()));
            onView(withText(R.string.report_bug_send)).check(matches(isDisplayed()));
            onView(withText(R.string.report_bug_send)).check(matches(not(isEnabled())));
        }
    }

    @Test
    @QaCase("QA-SET-16")
    public void qa_set_16_sendIsBlockedForEmptyAndWhitespaceText() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            openReportBugDialog();
            onView(withText(R.string.report_bug_send)).check(matches(not(isEnabled())));

            onView(withId(R.id.reportBugInput)).perform(replaceText("   \n\t "));
            onView(withText(R.string.report_bug_send)).check(matches(not(isEnabled())));

            onView(withId(R.id.reportBugInput)).perform(replaceText("Ошибка при экспорте"));
            onView(withText(R.string.report_bug_send)).check(matches(isEnabled()));

            onView(withId(R.id.reportBugInput)).perform(replaceText(""));
            onView(withText(R.string.report_bug_send)).check(matches(not(isEnabled())));
        }
    }

    @Test
    @QaCase("QA-SET-17")
    public void qa_set_17_sendOpensChooserWithRecipientSubjectAndText() {
        final String sample = "При экспорте не создаётся файл резервной копии";
        final AtomicReference<Intent> started = new AtomicReference<>();
        try {
            ReportBug.setLauncherForTests(new ReportBug.Launcher() {
                @Override
                public boolean canResolve(android.app.Activity activity, Intent send) {
                    return true;
                }

                @Override
                public void start(android.app.Activity activity, Intent chooser) {
                    started.set(chooser);
                }
            });
            try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
                final String[] subject = new String[1];
                scenario.onActivity(activity ->
                        subject[0] = activity.getString(R.string.report_bug_subject));
                openReportBugDialog();
                onView(withId(R.id.reportBugInput)).perform(replaceText(sample));
                closeSoftKeyboard();
                onView(withText(R.string.report_bug_send)).perform(click());
                waitForViewGone(withId(R.id.reportBugInput), TIMEOUT_MS);

                Intent chooser = started.get();
                assertNotNull("Chooser intent was not started", chooser);
                assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
                Intent send = chooser.getParcelableExtra(Intent.EXTRA_INTENT);
                assertNotNull(send);
                assertEquals(Intent.ACTION_SEND, send.getAction());
                assertEquals("text/plain", send.getType());
                String[] recipients = send.getStringArrayExtra(Intent.EXTRA_EMAIL);
                assertNotNull(recipients);
                assertEquals(1, recipients.length);
                assertEquals("support.sugar.diary@gmail.com", recipients[0]);
                assertEquals(subject[0], send.getStringExtra(Intent.EXTRA_SUBJECT));
                assertEquals(sample, send.getStringExtra(Intent.EXTRA_TEXT));
                assertFalse(send.hasExtra(Intent.EXTRA_STREAM));
                assertNull(send.getClipData());
                assertNull(chooser.getClipData());
            }
        } finally {
            ReportBug.setLauncherForTests(null);
        }
    }

    @Test
    @QaCase("QA-SET-18")
    public void qa_set_18_cancelClosesDialogWithoutSendingAndClearsDraft() {
        final AtomicBoolean started = new AtomicBoolean();
        try {
            ReportBug.setLauncherForTests(new ReportBug.Launcher() {
                @Override
                public boolean canResolve(android.app.Activity activity, Intent send) {
                    started.set(true);
                    return true;
                }

                @Override
                public void start(android.app.Activity activity, Intent chooser) {
                    started.set(true);
                }
            });
            try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
                openReportBugDialog();
                onView(withId(R.id.reportBugInput))
                        .perform(replaceText("Черновик для отмены"));
                onView(withText(R.string.report_bug_cancel)).perform(click());
                waitForViewGone(withId(R.id.reportBugInput), TIMEOUT_MS);
                assertFalse("Cancel must not launch mail app", started.get());

                openReportBugDialog();
                onView(withId(R.id.reportBugInput)).check(matches(withText("")));
                onView(withText(R.string.report_bug_send)).check(matches(not(isEnabled())));
            }
        } finally {
            ReportBug.setLauncherForTests(null);
        }
    }

    @Test
    @QaCase("QA-SET-19")
    public void qa_set_19_draftSurvivesActivityRecreation() {
        final String sample = "Черновик сообщения об ошибке";
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            openReportBugDialog();
            onView(withId(R.id.reportBugInput)).perform(replaceText(sample));
            onView(withText(R.string.report_bug_send)).check(matches(isEnabled()));

            scenario.recreate();
            instrumentation().waitForIdleSync();
            waitForView(withId(R.id.reportBugInput));
            onView(withId(R.id.reportBugInput)).check(matches(withText(sample)));
            onView(withText(R.string.report_bug_send)).check(matches(isEnabled()));

            onView(withText(R.string.report_bug_cancel)).perform(click());
            waitForViewGone(withId(R.id.reportBugInput), TIMEOUT_MS);
            openReportBugDialog();
            onView(withId(R.id.reportBugInput)).check(matches(withText("")));
        }
    }

    @Test
    @QaCase("QA-SET-20")
    public void qa_set_20_noEmailAppShowsSnackbarAndKeepsText() {
        final String sample = "Не обнаружено почтовое приложение";
        try {
            ReportBug.setLauncherForTests(new ReportBug.Launcher() {
                @Override
                public boolean canResolve(android.app.Activity activity, Intent send) {
                    return false;
                }

                @Override
                public void start(android.app.Activity activity, Intent chooser) {
                    throw new AssertionError("Chooser must not be launched");
                }
            });
            try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
                openReportBugDialog();
                onView(withId(R.id.reportBugInput)).perform(replaceText(sample));
                closeSoftKeyboard();
                onView(withText(R.string.report_bug_send)).perform(click());

                waitForView(withText(R.string.report_bug_no_app));
                onView(withId(R.id.reportBugDialogTitle)).check(matches(isDisplayed()));
                onView(withId(R.id.reportBugInput)).check(matches(isDisplayed()));
                onView(withId(R.id.reportBugInput)).check(matches(withText(sample)));
                onView(withText(R.string.report_bug_send)).check(matches(isEnabled()));
            }
        } finally {
            ReportBug.setLauncherForTests(null);
        }
    }

    @Test
    @QaCase("QA-SET-21")
    public void qa_set_21_recordsOrderSwitchDefaultsToNewestFirstPersistsAndIsLocalized() {
        String titleRu = "Порядок записей";
        String newestFirstRu = "Свежие записи сверху";
        String newestLastRu = "Свежие записи снизу";
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            onView(withText(titleRu)).perform(scrollTo());
            assertDisplayedText(titleRu);
            assertDisplayedText(newestFirstRu);
            scenario.onActivity(activity -> {
                CompoundButton sw = findSwitchByTitle(activity, titleRu);
                assertNotNull("records order switch", sw);
                assertTrue("default newest first", sw.isChecked());
                View row = findRowWithSwitchByTitle(activity, titleRu);
                assertNotNull("records order row", row);
            });
            assertEquals(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST,
                    repo().getRecordsOrder());

            scenario.onActivity(activity -> findSwitchByTitle(activity, titleRu)
                    .performClick());
            waitUntil("records order stored as newest last", () ->
                    DiaryRepository.RECORDS_ORDER_NEWEST_LAST.equals(
                            repo().getRecordsOrder()));
            scenario.onActivity(activity -> {
                CompoundButton sw = findSwitchByTitle(activity, titleRu);
                assertFalse("switch unchecked when newest last", sw.isChecked());
            });
            waitForView(withText(newestLastRu));
            assertDisplayedText(newestLastRu);
        }

        try (ActivityScenario<SettingsActivity> restarted = launchSettings("ru")) {
            onView(withText(titleRu)).perform(scrollTo());
            waitForView(withText(newestLastRu));
            restarted.onActivity(activity -> {
                CompoundButton sw = findSwitchByTitle(activity, titleRu);
                assertNotNull("persisted records order switch", sw);
                assertFalse("persisted newest last", sw.isChecked());
            });
            assertEquals(DiaryRepository.RECORDS_ORDER_NEWEST_LAST,
                    repo().getRecordsOrder());
        }

        try (ActivityScenario<SettingsActivity> english = launchSettings("en")) {
            onView(withId(R.id.downloadCard)).perform(scrollTo());
            waitUntil("English records order subtitle", () -> {
                boolean[] ok = new boolean[]{false};
                english.onActivity(activity -> ok[0] =
                        hasVisibleTextContaining(activity, "Newest records at bottom"));
                return ok[0];
            });
            english.onActivity(activity -> {
                assertTrue("English records order title",
                        hasVisibleTextContaining(activity, "Records order"));
                assertTrue("English newest-last subtitle",
                        hasVisibleTextContaining(activity, "Newest records at bottom"));
                assertFalse("Russian subtitle hidden in English UI",
                        hasVisibleTextContaining(activity, newestLastRu));
                CompoundButton sw = findSwitchByTitle(activity, "Records order");
                assertNotNull("English records order switch", sw);
                assertFalse("English switch keeps newest-last state", sw.isChecked());
            });
        }
    }

}

