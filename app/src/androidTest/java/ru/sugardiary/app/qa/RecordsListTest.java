/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.view.View
 *  android.widget.DatePicker
 *  android.widget.TextView
 *  android.widget.TimePicker
 *  androidx.recyclerview.widget.RecyclerView
 *  androidx.recyclerview.widget.RecyclerView$ViewHolder
 *  androidx.test.core.app.ActivityScenario
 *  androidx.test.espresso.Espresso
 *  androidx.test.espresso.ViewAction
 *  androidx.test.espresso.action.ViewActions
 *  androidx.test.espresso.assertion.ViewAssertions
 *  androidx.test.espresso.contrib.PickerActions
 *  androidx.test.espresso.contrib.RecyclerViewActions
 *  androidx.test.espresso.matcher.ViewMatchers
 *  androidx.test.ext.junit.runners.AndroidJUnit4
 *  org.hamcrest.Matcher
 *  org.hamcrest.Matchers
 *  org.junit.Assert
 *  org.junit.Test
 *  org.junit.runner.RunWith
 *  ru.sugardiary.app.EntryRecord
 *  ru.sugardiary.app.MainActivity
 *  ru.sugardiary.app.R$id
 *  ru.sugardiary.app.R$string
 *  ru.sugardiary.app.RecordsActivity
 *  ru.sugardiary.app.RecordsAdapter
 */
package ru.sugardiary.app.qa;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.DatePicker;
import android.widget.TextView;
import android.widget.TimePicker;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.assertion.ViewAssertions;
import androidx.test.espresso.contrib.PickerActions;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import ru.sugardiary.app.DiaryRepository;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.MainActivity;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.RecordsAdapter;
import ru.sugardiary.app.SettingsActivity;
import ru.sugardiary.app.qa.QaCase;
import ru.sugardiary.app.qa.QaTestBase;

@RunWith(value=AndroidJUnit4.class)
public class RecordsListTest
extends QaTestBase {
    private int recordsCount(ActivityScenario<?> scenario) {
        int[] result = new int[]{-1};
        scenario.onActivity(activity -> {
            RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
            result[0] = list.getAdapter() == null ? -1 : list.getAdapter().getItemCount();
        });
        return result[0];
    }

    private void waitRecordsCount(ActivityScenario<?> scenario, int expected) {
        this.waitUntil("records count == " + expected, () -> this.recordsCount(scenario) == expected);
    }

    private String cardText(ActivityScenario<?> scenario, int position, int viewId) {
        String[] result = new String[]{null};
        scenario.onActivity(activity -> {
            View view;
            RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
            RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
            if (holder != null && (view = holder.itemView.findViewById(viewId)) instanceof TextView) {
                result[0] = ((TextView)view).getText().toString();
            }
        });
        return result[0];
    }

    private void scrollToPosition(int position) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.scrollToPosition((int)position)});
        this.instrumentation().waitForIdleSync();
    }

    private void loadNextPage(ActivityScenario<?> scenario, int expectedCount) {
        int current = this.recordsCount(scenario);
        this.scrollToPosition(Math.max(0, current - 3));
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{ViewActions.swipeUp()});
        this.waitRecordsCount(scenario, expectedCount);
    }

    private void loadPreviousPage(ActivityScenario<?> scenario, int expectedCount) {
        int current = this.recordsCount(scenario);
        this.scrollToPosition(Math.min(2, Math.max(0, current - 1)));
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{ViewActions.swipeDown()});
        this.waitRecordsCount(scenario, expectedCount);
    }

    private void waitCardText(ActivityScenario<?> scenario, int position, int viewId, String expected) {
        this.waitUntil("card " + position + " text " + expected, () -> expected.equals(this.cardText(scenario, position, viewId)));
    }

    private void openFirstCardAndDelete(int deleteButtonTextRes) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)0, (ViewAction)ViewActions.click())});
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
        this.clickId(R.id.deleteButton);
        this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.delete_confirm_title));
        Espresso.onView((Matcher)ViewMatchers.withText((int)deleteButtonTextRes)).perform(new ViewAction[]{ViewActions.click()});
        this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records));
    }

    @Test
    @QaCase(value="QA-RECORDS-01")
    public void qa_records_01_sameTimeOrderedByLowerIdFirst() {
        long second;
        long timestamp = System.currentTimeMillis() - 60000L;
        long first = this.insertEntry(timestamp, 5.0, null, null, null, null);
        Assert.assertTrue((first < (second = this.insertEntry(timestamp, 6.0, null, null, null, null)) ? 1 : 0) != 0);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 2);
            this.waitCardText(scenario, 0, R.id.recordSugar, "5");
            this.waitCardText(scenario, 1, R.id.recordSugar, "6");
            this.assertDisplayedText("5");
            this.assertDisplayedText("6");
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-02")
    public void qa_records_02_51RecordsFirst50ThenLastPageWithoutDuplicates() {
        long base = System.currentTimeMillis() - 10000000L;
        long oldestId = -1L;
        for (int i = 0; i < 51; ++i) {
            long id2 = this.insertEntry(base + (long)i * 60000L, 0.5 + (double)i * 0.5, null, null, null, null);
            if (i != 0) continue;
            oldestId = id2;
        }
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 50);
            this.waitCardText(scenario, 0, R.id.recordSugar, "25,5");
            this.loadNextPage(scenario, 51);
            this.scrollToPosition(50);
            this.waitCardText(scenario, 50, R.id.recordSugar, "0,5");
            long[] lastId = new long[]{-1L};
            scenario.onActivity(activity -> {
                RecordsAdapter adapter = (RecordsAdapter)((RecyclerView)activity.findViewById(R.id.recordsList)).getAdapter();
                lastId[0] = adapter.getLastRecord().id;
            });
            Assert.assertEquals((long)oldestId, (long)lastId[0]);
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-03")
    public void qa_records_03_exactly50DoesNotRequestNextPage() {
        long base = System.currentTimeMillis() - 10000000L;
        for (int i = 0; i < 50; ++i) {
            this.insertEntry(base + (long)i * 60000L, 1.0 + (double)(i % 30), null, null, null, null);
        }
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 50);
            this.scrollToPosition(49);
            this.instrumentation().waitForIdleSync();
            Assert.assertEquals((long)50L, (long)this.recordsCount(scenario));
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                Assert.assertNotNull((Object)list.getAdapter());
                Assert.assertEquals((long)50L, (long)list.getAdapter().getItemCount());
            });
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-04")
    public void qa_records_04_sameTimeGroupAcrossPageBoundaryKeepsIdOrder() {
        long newerBase = System.currentTimeMillis() - 10000000L;
        for (int i = 0; i < 48; ++i) {
            this.insertEntry(newerBase + (long)i * 60000L, 1.0 + (double)(i % 20), null, null, null, null);
        }
        long groupTimestamp = System.currentTimeMillis() - 50000000L;
        for (int i = 0; i < 6; ++i) {
            this.insertEntry(groupTimestamp, 10.0 + (double)i, null, null, null, null);
        }
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 50);
            this.loadNextPage(scenario, 54);
            for (int i = 0; i < 6; ++i) {
                int position = 48 + i;
                this.scrollToPosition(position);
                this.waitCardText(scenario, position, R.id.recordSugar, String.valueOf(10 + i));
            }
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-05")
    public void qa_records_05_editOnSecondPageReloadsFirstPageAndResetsCursor() {
        long base = System.currentTimeMillis() - 10000000L;
        long oldestId = -1L;
        for (int i = 0; i < 51; ++i) {
            long id2 = this.insertEntry(base + (long)i * 60000L, 0.5 + (double)i * 0.5, null, null, null, null);
            if (i != 0) continue;
            oldestId = id2;
        }
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 50);
            this.loadNextPage(scenario, 51);
            this.scrollToPosition(50);
            this.waitCardText(scenario, 50, R.id.recordSugar, "0,5");
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)50, (ViewAction)ViewActions.click())});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.sugarInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"9,9"), ViewActions.closeSoftKeyboard()});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.saveButton)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.titleText));
            this.waitUntil("list reloaded with first page", () -> this.recordsCount(scenario) == 50);
            this.loadNextPage(scenario, 51);
            this.scrollToPosition(50);
            this.waitCardText(scenario, 50, R.id.recordSugar, "9,9");
            long[] last = new long[]{-1L};
            scenario.onActivity(activity -> {
                RecordsAdapter adapter = (RecordsAdapter)((RecyclerView)activity.findViewById(R.id.recordsList)).getAdapter();
                last[0] = adapter.getLastRecord().id;
            });
            Assert.assertEquals((long)oldestId, (long)last[0]);
            Assert.assertEquals((long)51L, (long)this.recordsCount(scenario));
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-06")
    public void qa_records_06_deleteOneOfSameTimePairKeepsOther() {
        long timestamp = System.currentTimeMillis() - 60000L;
        long first = this.insertEntry(timestamp, 5.0, null, null, null, null);
        long second = this.insertEntry(timestamp, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 2);
            this.openFirstCardAndDelete(R.string.action_delete);
            this.waitRecordsCount(scenario, 1);
            this.waitCardText(scenario, 0, R.id.recordSugar, "6");
        }
        Assert.assertNull((Object)this.repo().getEntry(first));
        EntryRecord remaining = this.repo().getEntry(second);
        Assert.assertNotNull((Object)remaining);
        Assert.assertEquals((double)6.0, (double)remaining.sugar, (double)1.0E-4);
    }

    @Test
    @QaCase(value="QA-RECORDS-07")
    public void qa_records_07_undoDeleteRestoresSameIdAndPlaceAmongSameTime() {
        long timestamp = System.currentTimeMillis() - 60000L;
        long first = this.insertEntry(timestamp, 5.0, null, null, null, null);
        long second = this.insertEntry(timestamp, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 2);
            this.openFirstCardAndDelete(R.string.action_delete);
            this.waitRecordsCount(scenario, 1);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).perform(new ViewAction[]{ViewActions.click()});
            this.waitRecordsCount(scenario, 2);
            this.waitCardText(scenario, 0, R.id.recordSugar, "5");
            this.waitCardText(scenario, 1, R.id.recordSugar, "6");
        }
        EntryRecord restored = this.repo().getEntry(first);
        Assert.assertNotNull((Object)restored);
        Assert.assertEquals((long)first, (long)restored.id);
        Assert.assertEquals((double)5.0, (double)restored.sugar, (double)1.0E-4);
        Assert.assertNotNull((Object)this.repo().getEntry(second));
    }

    @Test
    @QaCase(value="QA-RECORDS-08")
    public void qa_records_08_changeTimeToEarlierMovesCardAndUndoRestores() {
        long now = System.currentTimeMillis();
        long originalTimestamp = now - 300000L;
        long first = this.insertEntry(originalTimestamp, 5.0, null, null, null, null);
        long second = this.insertEntry(now - 3600000L, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 2);
            this.waitCardText(scenario, 0, R.id.recordSugar, "5");
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)0, (ViewAction)ViewActions.click())});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.timeInput));
            long earlier = now - 0x6DDD00L;
            ZonedDateTime local = Instant.ofEpochMilli(earlier).atZone(ZoneId.of(this.repo().getTimeZoneId()));
            this.clickId(R.id.timeInput);
            this.waitForView((Matcher<View>)ViewMatchers.isAssignableFrom(DatePicker.class));
            Espresso.onView((Matcher)ViewMatchers.isAssignableFrom(DatePicker.class)).perform(new ViewAction[]{PickerActions.setDate((int)local.getYear(), (int)local.getMonthValue(), (int)local.getDayOfMonth())});
            Espresso.onView((Matcher)ViewMatchers.withText((int)17039370)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.isAssignableFrom(TimePicker.class));
            Espresso.onView((Matcher)ViewMatchers.isAssignableFrom(TimePicker.class)).perform(new ViewAction[]{PickerActions.setTime((int)local.getHour(), (int)local.getMinute())});
            Espresso.onView((Matcher)ViewMatchers.withText((int)17039370)).perform(new ViewAction[]{ViewActions.click()});
            this.instrumentation().waitForIdleSync();
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.saveButton)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.titleText));
            this.waitCardText(scenario, 0, R.id.recordSugar, "6");
            this.waitCardText(scenario, 1, R.id.recordSugar, "5");
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_updated));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).perform(new ViewAction[]{ViewActions.click()});
            this.waitCardText(scenario, 0, R.id.recordSugar, "5");
            this.waitCardText(scenario, 1, R.id.recordSugar, "6");
        }
        EntryRecord restored = this.repo().getEntry(first);
        Assert.assertNotNull((Object)restored);
        Assert.assertEquals((long)originalTimestamp, (long)restored.timestamp);
        Assert.assertNotNull((Object)this.repo().getEntry(second));
    }

    @Test
    @QaCase(value="QA-RECORDS-09")
    public void qa_records_09_deleteAThatDeleteBOnlyUndoRestoresB() {
        long now = System.currentTimeMillis();
        long first = this.insertEntry(now, 5.0, null, null, null, null);
        long second = this.insertEntry(now - 60000L, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 2);
            this.openFirstCardAndDelete(R.string.action_delete);
            this.waitRecordsCount(scenario, 1);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            this.openFirstCardAndDelete(R.string.action_delete);
            this.waitUntil("empty state shows", () -> this.isRecordsEmptyDisplayed(scenario));
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).perform(new ViewAction[]{ViewActions.click()});
            this.waitRecordsCount(scenario, 1);
            this.waitCardText(scenario, 0, R.id.recordSugar, "6");
        }
        Assert.assertNull((Object)this.repo().getEntry(first));
        Assert.assertNotNull((Object)this.repo().getEntry(second));
    }

    private boolean isRecordsEmptyDisplayed(ActivityScenario<?> scenario) {
        boolean[] visible = new boolean[]{false};
        scenario.onActivity(activity -> {
            View empty = activity.findViewById(R.id.emptyState);
            visible[0] = empty.getVisibility() == 0;
        });
        return visible[0];
    }

    @Test
    @QaCase(value="QA-RECORDS-10")
    public void qa_records_10_deleteLastShowsEmptySnackbarAndUndoBringsHeaderBack() {
        long timestamp = System.currentTimeMillis() - 60000L;
        long id2 = this.insertEntry(timestamp, 5.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 1);
            this.openFirstCardAndDelete(R.string.action_delete);
            this.waitUntil("empty state shown", () -> this.isRecordsEmptyDisplayed(scenario));
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.action_undo));
            this.assertDisplayedId(R.id.fieldsButton);
            this.assertDisplayedId(R.id.addButton);
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).perform(new ViewAction[]{ViewActions.click()});
            this.waitRecordsCount(scenario, 1);
            this.assertDisplayedId(R.id.fieldsButton);
            this.assertDisplayedId(R.id.addButton);
            this.waitCardText(scenario, 0, R.id.recordSugar, "5");
        }
        EntryRecord restored = this.repo().getEntry(id2);
        Assert.assertNotNull((Object)restored);
        Assert.assertEquals((double)5.0, (double)restored.sugar, (double)1.0E-4);
    }

    @Test
    @QaCase(value="QA-RECORDS-11")
    public void qa_records_11_goToDiaryAndBackClearsUndoSnackbar() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, null);
        try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
            this.clickId(R.id.navRecords);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordsList));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"5"));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)0, (ViewAction)ViewActions.click())});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
            this.clickId(R.id.deleteButton);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.delete_confirm_title));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_delete)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            this.clickHeaderId(R.id.backButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.clickId(R.id.navRecords);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).check(ViewAssertions.doesNotExist());
        }
        Assert.assertNull((Object)this.repo().getEntry(id2));
    }

    @Test
    @QaCase(value="QA-RECORDS-12")
    public void qa_records_12_themeChangeKeepsSnackbarAndUndo() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 1);
            this.openFirstCardAndDelete(R.string.action_delete);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            this.useNightMode(2);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.action_undo));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).perform(new ViewAction[]{ViewActions.click()});
            this.waitRecordsCount(scenario, 1);
        }
        Assert.assertNotNull((Object)this.repo().getEntry(id2));
    }

    @Test
    @QaCase(value="QA-RECORDS-13")
    public void qa_records_13_twoLineCommentNoEllipsisAndTapOpensEdit() {
        String comment = "\u042d\u0442\u043e\u0442 \u043a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439 \u0437\u0430\u043d\u0438\u043c\u0430\u0435\u0442 \u0440\u043e\u0432\u043d\u043e \u0434\u0432\u0435 \u0441\u0442\u0440\u043e\u043a\u0438 \u0438 \u043d\u0435 \u043e\u0431\u0440\u0435\u0437\u0430\u0435\u0442\u0441\u044f";
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, comment);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 1);
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)comment));
            this.instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                Assert.assertNotNull((Object)holder);
                TextView commentView = (TextView)holder.itemView.findViewById(R.id.recordComment);
                Assert.assertNotNull((Object)commentView.getLayout());
                Assert.assertEquals((long)2L, (long)commentView.getLayout().getLineCount());
                Assert.assertEquals((long)0L, (long)commentView.getLayout().getEllipsisCount(commentView.getLayout().getLineCount() - 1));
                Assert.assertEquals((long)8L, (long)holder.itemView.findViewById(R.id.commentCollapse).getVisibility());
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordComment)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
            this.assertDisplayedId(R.id.deleteButton);
        }
        Assert.assertNotNull((Object)this.repo().getEntry(id2));
    }

    @Test
    @QaCase(value="QA-RECORDS-14")
    public void qa_records_14_longCommentExpandTextTapCollapseAndHeaderOpensForm() {
        String comment = "\u041e\u0447\u0435\u043d\u044c \u0434\u043b\u0438\u043d\u043d\u044b\u0439 \u043a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439 \u0434\u043b\u044f \u043f\u0440\u043e\u0432\u0435\u0440\u043a\u0438 \u0441\u0432\u043e\u0440\u0430\u0447\u0438\u0432\u0430\u043d\u0438\u044f \u0438 \u0440\u0430\u0437\u0432\u043e\u0440\u0430\u0447\u0438\u0432\u0430\u043d\u0438\u044f \u0442\u0435\u043a\u0441\u0442\u0430 \u0432 \u0441\u043f\u0438\u0441\u043a\u0435 \u0437\u0430\u043f\u0438\u0441\u0435\u0439. \u041e\u043d \u0434\u043e\u043b\u0436\u0435\u043d \u0437\u0430\u043d\u0438\u043c\u0430\u0442\u044c \u0431\u043e\u043b\u044c\u0448\u0435 \u0434\u0432\u0443\u0445 \u0441\u0442\u0440\u043e\u043a \u0438 \u043f\u043e\u043a\u0430\u0437\u044b\u0432\u0430\u0442\u044c \u043a\u043d\u043e\u043f\u043a\u0443 \u0441\u0432\u0435\u0440\u043d\u0443\u0442\u044c.";
        this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, comment);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 1);
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)comment));
            this.instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                Assert.assertNotNull((Object)holder);
                TextView commentView = (TextView)holder.itemView.findViewById(R.id.recordComment);
                Assert.assertEquals((long)2L, (long)commentView.getMaxLines());
                Assert.assertEquals((long)8L, (long)holder.itemView.findViewById(R.id.commentCollapse).getVisibility());
            });
            this.clickId(R.id.commentRow);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.commentCollapse));
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                TextView commentView = (TextView)holder.itemView.findViewById(R.id.recordComment);
                Assert.assertEquals((long)Integer.MAX_VALUE, (long)commentView.getMaxLines());
            });
            this.clickId(R.id.recordComment);
            this.assertDisplayedId(R.id.titleText);
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                TextView commentView = (TextView)holder.itemView.findViewById(R.id.recordComment);
                Assert.assertEquals((long)Integer.MAX_VALUE, (long)commentView.getMaxLines());
            });
            this.clickId(R.id.commentCollapse);
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.commentCollapse), 10000L);
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                TextView commentView = (TextView)holder.itemView.findViewById(R.id.recordComment);
                Assert.assertEquals((long)2L, (long)commentView.getMaxLines());
            });
            this.clickId(R.id.recordTime);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-15")
    public void qa_records_15_sugarTilesAndWhitespaceCommentHasNoCommentRow() {
        long now = System.currentTimeMillis();
        this.insertEntry(now, 0.5, null, null, null, "   ");
        this.insertEntry(now - 60000L, 35.0, null, null, null, "");
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 2);
            this.waitCardText(scenario, 0, R.id.recordSugar, "0,5");
            this.waitCardText(scenario, 1, R.id.recordSugar, "35");
            scenario.onActivity(activity -> {
                float density = activity.getResources().getDisplayMetrics().density;
                float scaledDensity = activity.getResources()
                        .getDisplayMetrics().scaledDensity;
                int expectedTileHeight = Math.round(38f * density);
                int expectedIcon = Math.round(22f * density);
                int expectedCardPadding = Math.round(11f * density);
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                for (int i = 0; i < 2; ++i) {
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(i);
                    Assert.assertNotNull((Object)holder);
                    Assert.assertEquals((long)8L, (long)holder.itemView.findViewById(R.id.commentRow).getVisibility());
                    Assert.assertEquals((long)8L, (long)holder.itemView.findViewById(R.id.commentDivider).getVisibility());
                    View cardContent = ((android.view.ViewGroup) holder.itemView).getChildAt(0);
                    Assert.assertEquals("compact card padding start",
                            expectedCardPadding, cardContent.getPaddingStart());
                    Assert.assertEquals("compact card padding end",
                            expectedCardPadding, cardContent.getPaddingEnd());
                    Assert.assertEquals("compact card padding top",
                            expectedCardPadding, cardContent.getPaddingTop());
                    Assert.assertEquals("compact card padding bottom",
                            expectedCardPadding, cardContent.getPaddingBottom());
                    View chip = holder.itemView.findViewById(R.id.sugarChip);
                    Assert.assertEquals("compact tile height",
                            expectedTileHeight, chip.getHeight());
                    View icon = ((android.view.ViewGroup) chip).getChildAt(0);
                    Assert.assertEquals("compact tile icon width", expectedIcon, icon.getWidth());
                    Assert.assertEquals("compact tile icon height", expectedIcon, icon.getHeight());
                    TextView value = (TextView) holder.itemView.findViewById(R.id.recordSugar);
                    Assert.assertEquals("compact tile value size", 17f,
                            value.getTextSize() / scaledDensity, 0.1f);
                    Assert.assertEquals("compact tile value bold",
                            android.graphics.Typeface.BOLD,
                            value.getTypeface().getStyle() & android.graphics.Typeface.BOLD);
                    Assert.assertEquals("compact tile value single line", 1, value.getMaxLines());
                }
            });
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-16")
    public void qa_records_16_onlyCommentFieldEnabledHidesChipsAndKeepsTap() {
        long now = System.currentTimeMillis();
        this.insertEntry(now, 5.0, null, null, null, null);
        this.insertEntry(now - 60000L, null, null, null, null, "\u041a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439");
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 2);
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchSugar));
            this.clickId(R.id.switchSugar);
            this.clickId(R.id.switchFood);
            this.clickId(R.id.switchInsulinShort);
            this.clickId(R.id.switchInsulinLong);
            this.instrumentation().waitForIdleSync();
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.fieldsPopoverLayer), 10000L);
            this.waitUntil("fields persisted", () -> {
                boolean[] fields = this.repo().getRecordsListFields();
                return !fields[0] && !fields[1] && !fields[2] && !fields[3] && fields[4];
            });
            this.waitUntil("fields applied", () -> {
                boolean[] ok = new boolean[]{false};
                scenario.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    if (holder != null) {
                        ok[0] = holder.itemView.findViewById(R.id.chipsRow).getVisibility() == 8 && holder.itemView.findViewById(R.id.commentRow).getVisibility() == 8 && holder.itemView.findViewById(R.id.recordTime).getVisibility() == 0;
                    }
                });
                return ok[0];
            });
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder commentHolder = list.findViewHolderForAdapterPosition(1);
                Assert.assertNotNull((Object)commentHolder);
                Assert.assertEquals((long)0L, (long)commentHolder.itemView.findViewById(R.id.commentRow).getVisibility());
                Assert.assertEquals((Object)"\u041a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439", (Object)((TextView)commentHolder.itemView.findViewById(R.id.recordComment)).getText().toString());
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)0, (ViewAction)ViewActions.click())});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
            this.clickHeaderId(R.id.closeButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordsList));
        }
        try (ActivityScenario<RecordsActivity> reopened = this.launchRecords("ru");){
            this.waitRecordsCount(reopened, 2);
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchSugar));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.switchSugar)).check(ViewAssertions.matches((Matcher)Matchers.not((Matcher)ViewMatchers.isChecked())));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.switchComment)).check(ViewAssertions.matches((Matcher)ViewMatchers.isChecked()));
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-17")
    public void qa_records_17_disableCommentWhileExpandedThenEnableCollapses() {
        String comment = "\u041e\u0447\u0435\u043d\u044c \u0434\u043b\u0438\u043d\u043d\u044b\u0439 \u043a\u043e\u043c\u043c\u0435\u043d\u0442\u0430\u0440\u0438\u0439 \u0434\u043b\u044f \u043f\u0440\u043e\u0432\u0435\u0440\u043a\u0438 \u0441\u0432\u043e\u0440\u0430\u0447\u0438\u0432\u0430\u043d\u0438\u044f \u0438 \u0440\u0430\u0437\u0432\u043e\u0440\u0430\u0447\u0438\u0432\u0430\u043d\u0438\u044f \u0442\u0435\u043a\u0441\u0442\u0430 \u0432 \u0441\u043f\u0438\u0441\u043a\u0435 \u0437\u0430\u043f\u0438\u0441\u0435\u0439. \u041e\u043d \u0434\u043e\u043b\u0436\u0435\u043d \u0437\u0430\u043d\u0438\u043c\u0430\u0442\u044c \u0431\u043e\u043b\u044c\u0448\u0435 \u0434\u0432\u0443\u0445 \u0441\u0442\u0440\u043e\u043a \u0438 \u043f\u043e\u043a\u0430\u0437\u044b\u0432\u0430\u0442\u044c \u043a\u043d\u043e\u043f\u043a\u0443 \u0441\u0432\u0435\u0440\u043d\u0443\u0442\u044c.";
        this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, comment);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 1);
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)comment));
            this.clickId(R.id.commentRow);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.commentCollapse));
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchComment));
            this.clickId(R.id.switchComment);
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.fieldsPopoverLayer), 10000L);
            this.waitUntil("comment row hidden", () -> {
                boolean[] gone = new boolean[]{false};
                scenario.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    if (holder != null) {
                        gone[0] = holder.itemView.findViewById(R.id.commentRow).getVisibility() == 8 && holder.itemView.findViewById(R.id.commentCollapse).getVisibility() == 8;
                    }
                });
                return gone[0];
            });
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchComment));
            this.clickId(R.id.switchComment);
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.fieldsPopoverLayer), 10000L);
            this.waitUntil("comment row visible collapsed", () -> {
                boolean[] ok = new boolean[]{false};
                scenario.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    if (holder != null) {
                        TextView commentView = (TextView)holder.itemView.findViewById(R.id.recordComment);
                        ok[0] = holder.itemView.findViewById(R.id.commentRow).getVisibility() == 0 && commentView.getMaxLines() == 2 && holder.itemView.findViewById(R.id.commentCollapse).getVisibility() == 8;
                    }
                });
                return ok[0];
            });
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-18")
    public void qa_records_18_changeTimeZoneRecalculatesHeadersKeepsOrder() {
        long ts1 = Instant.parse("2024-01-01T22:30:00Z").toEpochMilli();
        long ts2 = Instant.parse("2024-01-01T20:00:00Z").toEpochMilli();
        long id1 = this.insertEntry(ts1, 5.0, null, null, null, null);
        long id2 = this.insertEntry(ts2, 6.0, null, null, null, null);
        try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
            this.clickId(R.id.navRecords);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordsList));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"02.01 \u00b7 01:30"));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"01.01 \u00b7 23:00"));
            this.clickHeaderId(R.id.backButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.clickId(R.id.navSettings);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.timeZoneCard));
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"New York"), ViewActions.closeSoftKeyboard()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.tz_city_new_york));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.tz_city_new_york)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            Assert.assertEquals((Object)"America/New_York", (Object)this.repo().getTimeZoneId());
            this.clickHeaderId(R.id.backButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.clickId(R.id.navRecords);
            this.waitForView(RecordsListTest.withString("01.01 \u00b7 17:30"));
            this.waitForView(RecordsListTest.withString("01.01 \u00b7 15:00"));
        }
        EntryRecord e1 = this.repo().getEntry(id1);
        EntryRecord e2 = this.repo().getEntry(id2);
        Assert.assertNotNull((Object)e1);
        Assert.assertNotNull((Object)e2);
        Assert.assertEquals((long)ts1, (long)e1.timestamp);
        Assert.assertEquals((long)ts2, (long)e2.timestamp);
    }

    @Test
    @QaCase(value="QA-RECORDS-19")
    public void qa_records_19_recordsOrderSwitchesNewestFirstAndNewestLast() {
        long newerTimestamp = System.currentTimeMillis() - 60000L;
        long olderTimestamp = newerTimestamp - 60000L;
        long lowerId = this.insertEntry(newerTimestamp, 5.0, null, null, null, null);
        long higherId = this.insertEntry(newerTimestamp, 6.0, null, null, null, null);
        this.insertEntry(olderTimestamp, 7.0, null, null, null, null);
        Assert.assertTrue(lowerId < higherId);

        Assert.assertEquals(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST,
                this.repo().getRecordsOrder());
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 3);
            this.waitCardText(scenario, 0, R.id.recordSugar, "5");
            this.waitCardText(scenario, 1, R.id.recordSugar, "6");
            this.waitCardText(scenario, 2, R.id.recordSugar, "7");
        }

        this.repo().setRecordsOrder(DiaryRepository.RECORDS_ORDER_NEWEST_LAST);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 3);
            this.waitCardText(scenario, 0, R.id.recordSugar, "7");
            this.waitCardText(scenario, 1, R.id.recordSugar, "6");
            this.waitCardText(scenario, 2, R.id.recordSugar, "5");
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-20")
    public void qa_records_20_newestLastPaginationPrependsOlderPageAtTop() {
        long base = System.currentTimeMillis() - 10000000L;
        long newestId = -1L;
        for (int i = 0; i < 51; ++i) {
            long id = this.insertEntry(base + (long)i * 60000L,
                    0.5 + (double)i * 0.5, null, null, null, null);
            if (i == 50) {
                newestId = id;
            }
        }
        this.repo().setRecordsOrder(DiaryRepository.RECORDS_ORDER_NEWEST_LAST);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 50);
            this.scrollToPosition(49);
            this.waitCardText(scenario, 49, R.id.recordSugar, "25,5");
            this.loadPreviousPage(scenario, 51);
            this.scrollToPosition(0);
            this.waitCardText(scenario, 0, R.id.recordSugar, "0,5");
            this.waitCardText(scenario, 1, R.id.recordSugar, "1");
            long[] lastId = new long[]{-1L};
            scenario.onActivity(activity -> {
                RecordsAdapter adapter = (RecordsAdapter)((RecyclerView)activity
                        .findViewById(R.id.recordsList)).getAdapter();
                lastId[0] = adapter.getLastRecord().id;
            });
            Assert.assertEquals(newestId, lastId[0]);
        }
    }

    @Test
    @QaCase(value="QA-RECORDS-21")
    public void qa_records_21_newestLastPaginationKeepsScrollAnchorAtTop() {
        long base = System.currentTimeMillis() - 10000000L;
        long newestId = -1L;
        for (int i = 0; i < 51; ++i) {
            long id = this.insertEntry(base + (long)i * 60000L,
                    0.5 + (double)i * 0.5, null, null, null, null);
            if (i == 50) {
                newestId = id;
            }
        }

        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsOrderRow))
                    .perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            this.waitUntil("records order switched to newest last", () ->
                    DiaryRepository.RECORDS_ORDER_NEWEST_LAST.equals(
                            this.repo().getRecordsOrder()));
        }

        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 50);
            this.scrollToPosition(49);
            this.waitCardText(scenario, 49, R.id.recordSugar, "25,5");
            long[] bottomId = new long[]{-1L};
            scenario.onActivity(activity -> {
                RecordsAdapter adapter = (RecordsAdapter)((RecyclerView)activity
                        .findViewById(R.id.recordsList)).getAdapter();
                bottomId[0] = adapter.getLastRecord().id;
            });
            Assert.assertEquals(newestId, bottomId[0]);

            this.scrollToPosition(0);
            this.waitCardText(scenario, 0, R.id.recordSugar, "1");
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                LinearLayoutManager lm = (LinearLayoutManager)list.getLayoutManager();
                lm.scrollToPositionWithOffset(2, 0);
            });
            this.waitUntil("position 2 laid out at top", () -> {
                boolean[] laidOut = new boolean[]{false};
                scenario.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                    LinearLayoutManager lm = (LinearLayoutManager)list.getLayoutManager();
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(2);
                    laidOut[0] = holder != null && lm.findFirstVisibleItemPosition() == 2;
                });
                return laidOut[0];
            });
            final int[] anchor = new int[3];
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                list.scrollBy(0, -100000);
                LinearLayoutManager lm = (LinearLayoutManager)list.getLayoutManager();
                anchor[0] = lm.findFirstVisibleItemPosition();
                View first = lm.findViewByPosition(anchor[0]);
                anchor[1] = first == null ? 0 : first.getTop() - list.getPaddingTop();
                anchor[2] = first == null ? 0 : first.getTop();
            });
            Assert.assertEquals(0, anchor[0]);

            this.waitRecordsCount(scenario, 51);

            this.waitUntil("scroll anchor kept after older page prepend", () -> {
                int[] state = new int[3];
                scenario.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity
                            .findViewById(R.id.recordsList);
                    LinearLayoutManager lm =
                            (LinearLayoutManager)list.getLayoutManager();
                    state[0] = lm.findFirstVisibleItemPosition();
                    View first = lm.findViewByPosition(state[0]);
                    state[1] = first == null
                            ? 0 : first.getTop() - list.getPaddingTop();
                    state[2] = first == null ? 0 : first.getTop();
                });
                return state[0] == anchor[0] + 1
                        && Math.abs(state[1] - anchor[1]) <= 1
                        && Math.abs(state[2] - anchor[2]) <= 1;
            });
            this.waitCardText(scenario, 1, R.id.recordSugar, "1");

            this.scrollToPosition(0);
            this.waitCardText(scenario, 0, R.id.recordSugar, "0,5");
            this.scrollToPosition(50);
            this.waitCardText(scenario, 50, R.id.recordSugar, "25,5");
            long[] lastId = new long[]{-1L};
            scenario.onActivity(activity -> {
                RecordsAdapter adapter = (RecordsAdapter)((RecyclerView)activity
                        .findViewById(R.id.recordsList)).getAdapter();
                lastId[0] = adapter.getLastRecord().id;
            });
            Assert.assertEquals(newestId, lastId[0]);
        }
    }


    @Test
    public void recordsListIsClippedBelowHeaderWhenScrolled() {
        long now = System.currentTimeMillis();
        for (int i = 0; i < 10; i++) {
            this.insertEntry(now - i * 60000L, 5.0 + i, null, null, null, null);
        }
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 10);
            this.waitUntil("first card laid out", () -> {
                boolean[] laidOut = new boolean[]{false};
                scenario.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                    laidOut[0] = list.findViewHolderForAdapterPosition(0) != null;
                });
                return laidOut[0];
            });
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                list.scrollBy(0, 120);
            });
            this.waitUntil("first card scrolled above list top", () -> {
                boolean[] scrolled = new boolean[]{false};
                scenario.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    scrolled[0] = holder != null && holder.itemView.getTop() < 0;
                });
                return scrolled[0];
            });
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                View backButton = activity.findViewById(R.id.backButton);
                int[] listLoc = new int[2];
                list.getLocationOnScreen(listLoc);
                int[] backLoc = new int[2];
                backButton.getLocationOnScreen(backLoc);
                Assert.assertTrue("list starts below header",
                        listLoc[1] >= backLoc[1] + backButton.getHeight());
                boolean clippedAtListTop = false;
                ViewParent parent = list.getParent();
                while (parent instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup)parent;
                    int[] groupLoc = new int[2];
                    group.getLocationOnScreen(groupLoc);
                    if (group.getClipChildren() && groupLoc[1] >= listLoc[1] - 1) {
                        clippedAtListTop = true;
                        break;
                    }
                    parent = group.getParent();
                }
                Assert.assertTrue("scrolled records must be clipped at the list top edge",
                        clippedAtListTop);
            });
        }
    }

    private void assertAddSheetShowsFullEntryLast() {
        this.waitForView(ViewMatchers.withId(R.id.optFullEntry));
        int[] optionIds = {
                R.id.optSugar, R.id.optFood, R.id.optInsulin,
                R.id.optComment, R.id.optFullEntry
        };
        for (int id : optionIds) {
            this.assertDisplayedId(id);
        }
        this.assertDisplayedText(R.string.full_entry);
        Espresso.onView(ViewMatchers.withId(R.id.optFullEntry)).check(
                ViewAssertions.matches(ViewMatchers.withContentDescription(
                        R.string.full_entry)));
        Espresso.onView(ViewMatchers.withId(R.id.optFullEntry)).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return ViewMatchers.isDisplayed();
            }

            @Override
            public String getDescription() {
                return "assert full entry option is the last sheet option";
            }

            @Override
            public void perform(UiController uiController, View view) {
                View parent = (View) view.getParent();
                Assert.assertTrue(parent instanceof android.view.ViewGroup);
                android.view.ViewGroup group = (android.view.ViewGroup) parent;
                int previousIndex = -1;
                for (int id : optionIds) {
                    View child = group.findViewById(id);
                    Assert.assertNotNull("sheet option " + id, child);
                    int index = group.indexOfChild(child);
                    Assert.assertTrue("sheet option order", index > previousIndex);
                    previousIndex = index;
                }
            }
        });
    }

    private void assertFullEntryFormBlocksVisible() {
        this.waitForView(ViewMatchers.withId(R.id.sugarBlock));
        for (int id : new int[]{
                R.id.sugarBlock, R.id.foodBlock,
                R.id.insulinBlock, R.id.commentBlock
        }) {
            this.assertDisplayedId(id);
        }
        Espresso.onView(ViewMatchers.withId(R.id.actionsRow)).check(
                ViewAssertions.matches(ViewMatchers.withEffectiveVisibility(
                        ViewMatchers.Visibility.GONE)));
    }

    @Test
    @QaCase(value="QA-RECORDS-22")
    public void qa_records_22_addSheetHasFullEntryLastAndOpensAllBlocks() {
        try (ActivityScenario<RecordsActivity> empty = this.launchRecords("ru");){
            this.waitForView(ViewMatchers.withText(R.string.records_empty_title));
            this.clickId(R.id.emptyAddButton);
            this.assertAddSheetShowsFullEntryLast();
            Espresso.onView(ViewMatchers.withId(R.id.optFullEntry))
                    .perform(new ViewAction[]{ViewActions.click()});
            this.assertFullEntryFormBlocksVisible();
            this.clickHeaderId(R.id.closeButton);
            this.waitForView(ViewMatchers.withText(R.string.records_empty_title));
        }
        this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 1);
            this.clickId(R.id.addButton);
            this.assertAddSheetShowsFullEntryLast();
            Espresso.onView(ViewMatchers.withId(R.id.optFullEntry))
                    .perform(new ViewAction[]{ViewActions.click()});
            this.assertFullEntryFormBlocksVisible();
            this.clickHeaderId(R.id.closeButton);
            this.waitForView(ViewMatchers.withId(R.id.recordsList));
        }
    }

    private static Matcher<View> withString(String text) {
        return ViewMatchers.withText((String)text);
    }
}

