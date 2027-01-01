/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.view.View
 *  android.widget.DatePicker
 *  android.widget.EditText
 *  android.widget.TextView
 *  androidx.lifecycle.Lifecycle$State
 *  androidx.recyclerview.widget.RecyclerView
 *  androidx.test.core.app.ActivityScenario
 *  androidx.test.espresso.Espresso
 *  androidx.test.espresso.ViewAction
 *  androidx.test.espresso.action.ViewActions
 *  androidx.test.espresso.assertion.ViewAssertions
 *  androidx.test.espresso.matcher.ViewMatchers
 *  androidx.test.ext.junit.runners.AndroidJUnit4
 *  com.google.android.material.textfield.TextInputLayout
 *  org.hamcrest.Matcher
 *  org.hamcrest.Matchers
 *  org.junit.Assert
 *  org.junit.Test
 *  org.junit.runner.RunWith
 *  ru.sugardiary.app.EntryActivity
 *  ru.sugardiary.app.EntryRecord
 *  ru.sugardiary.app.R$id
 *  ru.sugardiary.app.R$string
 *  ru.sugardiary.app.RecordsActivity
 */
package ru.sugardiary.app.qa;

import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.TextView;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.assertion.ViewAssertions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import com.google.android.material.textfield.TextInputLayout;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.qa.QaCase;
import ru.sugardiary.app.qa.QaTestBase;

@RunWith(value=AndroidJUnit4.class)
public class EntryFormTest
extends QaTestBase {
    private void setField(int id2, String value) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)value), ViewActions.closeSoftKeyboard()});
    }

    private void waitClosed(ActivityScenario<?> scenario) {
        this.waitUntil("activity closed", () -> scenario.getState() == Lifecycle.State.DESTROYED);
    }

    private void assertError(ActivityScenario<EntryActivity> scenario, int layoutId, int errorRes) {
        scenario.onActivity(activity -> {
            TextInputLayout layout = (TextInputLayout)activity.findViewById(layoutId);
            Assert.assertNotNull((String)("error expected for layout " + layoutId), (Object)layout.getError());
            Assert.assertTrue((String)"error text should contain range", (boolean)layout.getError().toString().contains(activity.getString(errorRes)));
        });
    }

    private void assertNoError(ActivityScenario<EntryActivity> scenario, int layoutId) {
        scenario.onActivity(activity -> {
            TextInputLayout layout = (TextInputLayout)activity.findViewById(layoutId);
            Assert.assertNull((String)("no error expected for layout " + layoutId), (Object)layout.getError());
        });
    }

    private void fillAllWithFourErrors(ActivityScenario<EntryActivity> scenario) {
        this.clickIdScrolled(R.id.addAllButton);
        this.setField(R.id.sugarInput, "40");
        this.setField(R.id.carbsInput, "0");
        this.setField(R.id.insulinShortInput, "101");
        this.setField(R.id.insulinLongInput, "0");
        this.clickId(R.id.saveButton);
        this.assertError(scenario, R.id.sugarInputLayout, R.string.sugar_error_range);
        this.assertError(scenario, R.id.carbsInputLayout, R.string.food_error);
        this.assertError(scenario, R.id.insulinShortLayout, R.string.insulin_error_range);
        this.assertError(scenario, R.id.insulinLongLayout, R.string.insulin_error_range);
    }

    @Test
    @QaCase(value="QA-ENTRY-01")
    public void qa_entry_01_comment_counterAndLimit500CodePoints() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "comment");){
            int i;
            StringBuilder text = new StringBuilder();
            for (i = 0; i < 100; ++i) {
                text.append("\ud83d\ude00");
            }
            for (i = 0; i < 400; ++i) {
                text.append(' ');
            }
            String exact500 = text.toString();
            Assert.assertEquals((long)500L, (long)exact500.codePointCount(0, exact500.length()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.replaceText((String)exact500)});
            this.instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                EditText input = (EditText)activity.findViewById(R.id.commentInput);
                Assert.assertEquals((long)500L, (long)input.getText().toString().codePointCount(0, input.getText().length()));
                Assert.assertEquals((Object)"500/500", (Object)((TextView)activity.findViewById(R.id.commentCounter)).getText().toString());
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.replaceText((String)(exact500 + "A"))});
            this.instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                EditableTextHolder holder = new EditableTextHolder((CharSequence)((EditText)activity.findViewById(R.id.commentInput)).getText());
                Assert.assertEquals((long)500L, (long)holder.length());
                Assert.assertFalse((boolean)holder.endsWith("A"));
                Assert.assertEquals((Object)"500/500", (Object)((TextView)activity.findViewById(R.id.commentCounter)).getText().toString());
            });
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-02")
    public void qa_entry_02_whitespaceOnlyCommentAndSaveWithoutComment() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "comment");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"   \u200b\u200b  "), ViewActions.closeSoftKeyboard()});
            this.instrumentation().waitForIdleSync();
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.saveButton)).check(ViewAssertions.matches((Matcher)ViewMatchers.isEnabled()));
            this.clickId(R.id.saveButton);
            this.instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                Assert.assertFalse((boolean)activity.isFinishing());
                Assert.assertNull((Object)((TextInputLayout)activity.findViewById(R.id.commentInputLayout)).getError());
            });
            Assert.assertEquals((long)0L, (long)this.repo().getAllEntries().size());
        }
        try (ActivityScenario<EntryActivity> scenario2 = this.launchNewEntry("ru", "sugar")) {
            this.setField(R.id.sugarInput, "6,8");
            this.clickIdScrolled(R.id.addIndicatorButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optComment));
            Espresso.onView((Matcher<View>)ViewMatchers.withId((int)R.id.optComment)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.commentInput));
            Espresso.onView((Matcher<View>)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"  \u200b  ")});
            this.instrumentation().waitForIdleSync();
            Espresso.onView((Matcher<View>)ViewMatchers.withId((int)R.id.saveButton)).perform(new ViewAction[]{ViewActions.click()});
            this.waitClosed(scenario2);
        }
        List<EntryRecord> entries = this.repo().getAllEntries();
        Assert.assertEquals((long)1L, (long)entries.size());
        Assert.assertEquals((double)6.8, (double)((EntryRecord)entries.get((int)0)).sugar, (double)1.0E-4);
        Assert.assertNull((Object)((EntryRecord)entries.get((int)0)).comment);
    }

    @Test
    @QaCase(value="QA-ENTRY-03")
    public void qa_entry_03_fourErrorsAtOnceDoNotCloseForm() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.fillAllWithFourErrors(scenario);
            scenario.onActivity(activity -> Assert.assertFalse((boolean)activity.isFinishing()));
            this.assertDisplayedId(R.id.saveButton);
            Assert.assertEquals((long)0L, (long)this.repo().getAllEntries().size());
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-04")
    public void qa_entry_04_fixingOnlySugarClearsOnlySugarError() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.fillAllWithFourErrors(scenario);
            this.setField(R.id.sugarInput, "6,8");
            this.assertNoError(scenario, R.id.sugarInputLayout);
            this.assertError(scenario, R.id.carbsInputLayout, R.string.food_error);
            this.assertError(scenario, R.id.insulinShortLayout, R.string.insulin_error_range);
            this.assertError(scenario, R.id.insulinLongLayout, R.string.insulin_error_range);
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-05")
    public void qa_entry_05_invalidNumberFormatsBlockSaving() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.clickIdScrolled(R.id.addAllButton);
            this.setField(R.id.sugarInput, "6,80");
            this.setField(R.id.carbsInput, "4.0");
            this.clickId(R.id.saveButton);
            this.assertError(scenario, R.id.sugarInputLayout, R.string.sugar_error_range);
            this.assertError(scenario, R.id.carbsInputLayout, R.string.food_error);
            scenario.onActivity(activity -> Assert.assertFalse((boolean)activity.isFinishing()));
        }
        Assert.assertEquals((long)0L, (long)this.repo().getAllEntries().size());
    }

    @Test
    @QaCase(value="QA-ENTRY-06")
    public void qa_entry_06_onlyShortThenOnlyLongInsulin() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "insulin");){
            this.setField(R.id.insulinShortInput, "10");
            this.clickId(R.id.saveButton);
            this.waitClosed(scenario);
        }
        List<EntryRecord> entries = this.repo().getAllEntries();
        Assert.assertEquals((long)1L, (long)entries.size());
        Assert.assertEquals((double)10.0, (double)((EntryRecord)entries.get((int)0)).insulinShort, (double)1.0E-4);
        Assert.assertNull((Object)((EntryRecord)entries.get((int)0)).insulinLong);
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "insulin");){
            this.setField(R.id.insulinLongInput, "20");
            this.clickId(R.id.saveButton);
            this.waitClosed(scenario);
        }
        entries = this.repo().getAllEntries();
        Assert.assertEquals((long)2L, (long)entries.size());
        EntryRecord longOnly = null;
        for (EntryRecord entry : entries) {
            if (entry.insulinLong == null) continue;
            longOnly = entry;
        }
        Assert.assertNotNull(longOnly);
        Assert.assertEquals((double)20.0, (double)longOnly.insulinLong, (double)1.0E-4);
        Assert.assertNull((Object)longOnly.insulinShort);
    }

    @Test
    @QaCase(value="QA-ENTRY-07")
    public void qa_entry_07_addAllShowsFourBlocksHidesActionsAndSavesOnlySugar() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.setField(R.id.sugarInput, "6,8");
            this.clickIdScrolled(R.id.addAllButton);
            scenario.onActivity(activity -> {
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.sugarBlock).getVisibility());
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.foodBlock).getVisibility());
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.insulinBlock).getVisibility());
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.commentBlock).getVisibility());
                Assert.assertEquals((long)8L, (long)activity.findViewById(R.id.actionsRow).getVisibility());
            });
            this.clickId(R.id.saveButton);
            this.waitClosed(scenario);
        }
        List<EntryRecord> entries = this.repo().getAllEntries();
        Assert.assertEquals((long)1L, (long)entries.size());
        Assert.assertEquals((double)6.8, (double)((EntryRecord)entries.get((int)0)).sugar, (double)1.0E-4);
        Assert.assertNull((Object)((EntryRecord)entries.get((int)0)).foodCarbs);
        Assert.assertNull((Object)((EntryRecord)entries.get((int)0)).insulinShort);
        Assert.assertNull((Object)((EntryRecord)entries.get((int)0)).insulinLong);
        Assert.assertNull((Object)((EntryRecord)entries.get((int)0)).comment);
    }

    @Test
    @QaCase(value="QA-ENTRY-08")
    public void qa_entry_08_sheetShowsAlreadyAddedSugarDisabled() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.clickIdScrolled(R.id.addIndicatorButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optSugar));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optSugar)).check(ViewAssertions.matches((Matcher)Matchers.not((Matcher)ViewMatchers.isEnabled())));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optSugarSub)).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optSugarSub)).check(ViewAssertions.matches((Matcher)ViewMatchers.withText((int)R.string.already_added)));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optSugarCheck)).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optSugarChevron)).check(ViewAssertions.matches((Matcher)Matchers.not((Matcher)ViewMatchers.isDisplayed())));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optSugar)).perform(new ViewAction[]{ViewActions.click()});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optSugarSub)).check(ViewAssertions.matches((Matcher)ViewMatchers.withText((int)R.string.already_added)));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optSugar), 10000L);
            scenario.onActivity(activity -> {
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.sugarBlock).getVisibility());
                Assert.assertEquals((long)8L, (long)activity.findViewById(R.id.foodBlock).getVisibility());
                Assert.assertEquals((long)8L, (long)activity.findViewById(R.id.insulinBlock).getVisibility());
                Assert.assertEquals((long)8L, (long)activity.findViewById(R.id.commentBlock).getVisibility());
            });
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-09")
    public void qa_entry_09_sheetAddsFoodKeepsSugarAndHasNoCancel() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.setField(R.id.sugarInput, "6,8");
            this.clickIdScrolled(R.id.addIndicatorButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optFood));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_cancel)).check(ViewAssertions.doesNotExist());
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optFood)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optFood), 10000L);
            scenario.onActivity(activity -> {
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.foodBlock).getVisibility());
                Assert.assertEquals((Object)"6,8", (Object)((EditText)activity.findViewById(R.id.sugarInput)).getText().toString());
            });
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-10")
    public void qa_entry_10_clearingCommentOnlyDoesNotShowErrorOrSave() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, null, null, null, null, "hello");
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.commentInput)).perform(new ViewAction[]{ViewActions.replaceText((String)""), ViewActions.closeSoftKeyboard()});
            this.instrumentation().waitForIdleSync();
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.saveButton)).check(ViewAssertions.matches((Matcher)ViewMatchers.isEnabled()));
            this.clickId(R.id.saveButton);
            this.instrumentation().waitForIdleSync();
            this.assertNoErrorComment(scenario);
            scenario.onActivity(activity -> Assert.assertFalse((boolean)activity.isFinishing()));
        }
        Assert.assertEquals((Object)"hello", (Object)this.repo().getEntry(id2).comment);
    }

    private void assertNoErrorComment(ActivityScenario<EntryActivity> scenario) {
        scenario.onActivity(activity -> Assert.assertNull((Object)((TextInputLayout)activity.findViewById(R.id.commentInputLayout)).getError()));
    }

    @Test
    @QaCase(value="QA-ENTRY-11")
    public void qa_entry_11_clearingSugarStoresNullAndKeepsFood() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, 40.0, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)""), ViewActions.closeSoftKeyboard()});
            this.instrumentation().waitForIdleSync();
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.saveButton)).perform(new ViewAction[]{ViewActions.click()});
            this.waitClosed(scenario);
        }
        EntryRecord record = this.repo().getEntry(id2);
        Assert.assertNotNull((Object)record);
        Assert.assertNull((Object)record.sugar);
        Assert.assertEquals((double)40.0, (double)record.foodCarbs, (double)1.0E-4);
    }

    @Test
    @QaCase(value="QA-ENTRY-12")
    public void qa_entry_12_removedFoodRestoredAfterDiscardAndReopen() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, 40.0, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.foodRemoveButton)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            scenario.onActivity(activity -> {
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.foodRemovedRow).getVisibility());
                Assert.assertEquals((long)8L, (long)activity.findViewById(R.id.foodRow).getVisibility());
            });
            Espresso.onView((Matcher)Matchers.allOf((Matcher)ViewMatchers.withText((int)R.string.indicator_removed), (Matcher)ViewMatchers.isDisplayed())).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)Matchers.allOf((Matcher)ViewMatchers.withText((int)R.string.restore_indicator), (Matcher)ViewMatchers.isDisplayed())).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            this.clickHeaderId(R.id.closeButton);
            String discardTitle = this.appContext().getString(R.string.discard_confirm_title);
            Assert.assertTrue("discard dialog shown",
                    this.device().wait(Until.hasObject(By.text(discardTitle)), 5000L));
            UiObject2 discard = this.device().findObject(By.text(
                    this.appContext().getString(R.string.action_discard)));
            Assert.assertNotNull(discard);
            discard.click();
            Assert.assertTrue("discard dialog dismissed",
                    this.device().wait(Until.gone(By.text(discardTitle)), 5000L));
            this.waitClosed(scenario);
        }
        EntryRecord afterDiscard = this.repo().getEntry(id2);
        Assert.assertNotNull((Object)afterDiscard);
        Assert.assertEquals((double)40.0, (double)afterDiscard.foodCarbs, (double)1.0E-4);
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            scenario.onActivity(activity -> {
                Assert.assertEquals((Object)"40", (Object)((EditText)activity.findViewById(R.id.carbsInput)).getText().toString());
                Assert.assertEquals((long)8L, (long)activity.findViewById(R.id.foodRemovedRow).getVisibility());
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.foodRow).getVisibility());
            });
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-13")
    public void qa_entry_13_openTimeAndCancelKeepsTimestamp() {
        long timestamp = 1700000000000L;
        long id2 = this.insertEntry(timestamp, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            String before = this.activityText(scenario, R.id.timeInput);
            this.clickId(R.id.timeInput);
            this.waitForView((Matcher<View>)ViewMatchers.isAssignableFrom(DatePicker.class));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.isAssignableFrom(DatePicker.class), 10000L);
            scenario.onActivity(activity -> Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.timeInput).getVisibility()));
            Assert.assertEquals((Object)before, (Object)this.activityText(scenario, R.id.timeInput));
        }
        EntryRecord record = this.repo().getEntry(id2);
        Assert.assertNotNull((Object)record);
        Assert.assertEquals((long)timestamp, (long)record.timestamp);
    }

    @Test
    @QaCase(value="QA-ENTRY-14")
    public void qa_entry_14_dateBefore1970CannotBeSelected() {
        long id2 = this.insertEntry(1700000000000L, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            this.clickId(R.id.timeInput);
            this.waitForView((Matcher<View>)ViewMatchers.isAssignableFrom(DatePicker.class));
            Espresso.onView((Matcher)ViewMatchers.isAssignableFrom(DatePicker.class)).check((view, noView) -> {
                if (noView != null) {
                    throw noView;
                }
                DatePicker picker = (DatePicker)view;
                long min = picker.getMinDate();
                long startOf1970Local = LocalDate.of(1970, 1, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
                long endOf1969Local = LocalDate.of(1969, 12, 31).atTime(23, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                Assert.assertTrue((String)"min date must be local 1970-01-01 or later", (min >= startOf1970Local ? 1 : 0) != 0);
                Assert.assertTrue((String)"31.12.1969 must be before min date", (endOf1969Local < min ? 1 : 0) != 0);
            });
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.isAssignableFrom(DatePicker.class), 10000L);
        }
        Assert.assertNotNull((Object)this.repo().getEntry(id2));
    }

    @Test
    @QaCase(value="QA-ENTRY-15")
    public void qa_entry_15_emptyAddedBlockTriggersDiscardDialogAndCancelKeepsIt() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            this.clickIdScrolled(R.id.addIndicatorButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optFood));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.optFood)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optFood), 10000L);
            scenario.onActivity(activity -> Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.foodBlock).getVisibility()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.carbsInput)).perform(new ViewAction[]{ViewActions.closeSoftKeyboard()});
            this.instrumentation().waitForIdleSync();
            this.waitUntil("sheet window is gone", () -> {
                try {
                    Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sheetTitle)).check(ViewAssertions.doesNotExist());
                    return true;
                }
                catch (AssertionError | RuntimeException e) {
                    return false;
                }
            });
            this.clickHeaderId(R.id.closeButton);
            String discardTitle = this.appContext().getString(R.string.discard_confirm_title);
            Assert.assertTrue("discard dialog shown",
                    this.device().wait(Until.hasObject(By.text(discardTitle)), 5000L));
            UiObject2 cancel = this.device().findObject(By.text(
                    this.appContext().getString(R.string.action_cancel)));
            Assert.assertNotNull(cancel);
            cancel.click();
            Assert.assertTrue("discard dialog dismissed",
                    this.device().wait(Until.gone(By.text(discardTitle)), 5000L));
            scenario.onActivity(activity -> {
                Assert.assertFalse((boolean)activity.isFinishing());
                Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.foodBlock).getVisibility());
            });
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-16")
    public void qa_entry_16_deleteThenCancelKeepsRecord() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            this.clickId(R.id.deleteButton);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.delete_confirm_title));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_cancel)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withText((int)R.string.delete_confirm_title), 10000L);
            scenario.onActivity(activity -> Assert.assertFalse((boolean)activity.isFinishing()));
            Assert.assertNotNull((Object)this.repo().getEntry(id2));
            this.assertDisplayedId(R.id.titleText);
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-17")
    public void qa_entry_17_rotateKeepsOrientationValuesAndErrors() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.fillAllWithFourErrors(scenario);
            this.rotateLandscape();
            this.instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                Assert.assertEquals((long)1L, (long)activity.getResources().getConfiguration().orientation);
                Assert.assertEquals((Object)"40", (Object)((EditText)activity.findViewById(R.id.sugarInput)).getText().toString());
                Assert.assertEquals((Object)"0", (Object)((EditText)activity.findViewById(R.id.carbsInput)).getText().toString());
                Assert.assertEquals((Object)"101", (Object)((EditText)activity.findViewById(R.id.insulinShortInput)).getText().toString());
                Assert.assertEquals((Object)"0", (Object)((EditText)activity.findViewById(R.id.insulinLongInput)).getText().toString());
            });
            this.assertError(scenario, R.id.sugarInputLayout, R.string.sugar_error_range);
            this.assertError(scenario, R.id.carbsInputLayout, R.string.food_error);
            this.assertError(scenario, R.id.insulinShortLayout, R.string.insulin_error_range);
            this.assertError(scenario, R.id.insulinLongLayout, R.string.insulin_error_range);
        }
    }

    @Test
    @QaCase(value="QA-ENTRY-18")
    public void qa_entry_18_deleteAndImmediateRestartLeavesNoUndo() {
        long timestamp = System.currentTimeMillis() - 60000L;
        long id2 = this.insertEntry(timestamp, 6.8, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordsList));
            this.waitUntil("record card displayed", () -> this.isRecordsCount(scenario, 1));
            Espresso.onView((Matcher)ViewMatchers.withText((String)"6,8")).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)ViewMatchers.withText((String)"6,8")).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
            this.clickId(R.id.deleteButton);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.delete_confirm_title));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_delete)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            Assert.assertEquals((long)1L, (long)1L);
        }
        Assert.assertNull((Object)this.repo().getEntry(id2));
        try (ActivityScenario<RecordsActivity> restarted = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).check(ViewAssertions.doesNotExist());
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.emptyAddButton));
        }
        Assert.assertNull((Object)this.repo().getEntry(id2));
    }

    @Test
    @QaCase(value="QA-ENTRY-20")
    public void qa_entry_20_entryFormSheetDoesNotShowFullEntry() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.clickIdScrolled(R.id.addIndicatorButton);
            this.waitForView(ViewMatchers.withId(R.id.optFood));
            this.assertDisplayedId(R.id.optComment);
            Espresso.onView(ViewMatchers.withId(R.id.optFullEntry)).check(
                    ViewAssertions.matches(ViewMatchers.withEffectiveVisibility(
                            ViewMatchers.Visibility.GONE)));
            this.pressBack();
            this.waitForViewGone(ViewMatchers.withId(R.id.optFood), 10000L);
        }
    }

    private boolean isRecordsCount(ActivityScenario<?> scenario, int expected) {
        int[] count = new int[]{-1};
        scenario.onActivity(activity -> {
            RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
            if (list != null && list.getAdapter() != null) {
                count[0] = list.getAdapter().getItemCount();
            }
        });
        return count[0] == expected;
    }

    private static final class EditableTextHolder {
        private final CharSequence value;

        EditableTextHolder(CharSequence value) {
            this.value = value;
        }

        int length() {
            return this.value.toString().codePointCount(0, this.value.length());
        }

        boolean endsWith(String suffix) {
            return this.value.toString().endsWith(suffix);
        }
    }
}

