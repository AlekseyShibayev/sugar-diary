/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  android.app.Activity
 *  android.view.View
 *  android.view.ViewGroup
 *  android.widget.CompoundButton
 *  android.widget.TextView
 *  androidx.lifecycle.Lifecycle$State
 *  androidx.recyclerview.widget.RecyclerView
 *  androidx.recyclerview.widget.RecyclerView$ViewHolder
 *  androidx.test.core.app.ActivityScenario
 *  androidx.test.espresso.Espresso
 *  androidx.test.espresso.ViewAction
 *  androidx.test.espresso.action.ViewActions
 *  androidx.test.espresso.assertion.ViewAssertions
 *  androidx.test.espresso.contrib.RecyclerViewActions
 *  androidx.test.espresso.matcher.ViewMatchers
 *  androidx.test.espresso.matcher.ViewMatchers$Visibility
 *  androidx.test.ext.junit.runners.AndroidJUnit4
 *  com.google.android.material.textfield.TextInputLayout
 *  org.hamcrest.Matcher
 *  org.hamcrest.Matchers
 *  org.junit.Assert
 *  org.junit.Test
 *  org.junit.runner.RunWith
 *  ru.sugardiary.app.EntryActivity
 *  ru.sugardiary.app.EntryRecord
 *  ru.sugardiary.app.LanguageActivity
 *  ru.sugardiary.app.MainActivity
 *  ru.sugardiary.app.R$id
 *  ru.sugardiary.app.R$string
 *  ru.sugardiary.app.RecordsActivity
 *  ru.sugardiary.app.SettingsActivity
 */
package ru.sugardiary.app.qa;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.TextView;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.Espresso;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.ViewActions;
import androidx.test.espresso.assertion.ViewAssertions;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.espresso.matcher.ViewMatchers;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import com.google.android.material.textfield.TextInputLayout;
import java.util.List;
import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import ru.sugardiary.app.DiaryRepository;
import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.LanguageActivity;
import ru.sugardiary.app.MainActivity;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.RecordsAdapter;
import ru.sugardiary.app.SettingsActivity;
import ru.sugardiary.app.qa.QaCase;
import ru.sugardiary.app.qa.QaTestBase;

@RunWith(value=AndroidJUnit4.class)
public class SmokeTest
extends QaTestBase {
    private void setField(int id2, String value) {
        Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)value), ViewActions.closeSoftKeyboard()});
    }

    private void waitClosed(ActivityScenario<?> scenario) {
        this.waitUntil("activity closed", () -> scenario.getState() == Lifecycle.State.DESTROYED);
    }

    private int recordsCount(ActivityScenario<?> scenario) {
        int[] result = new int[]{-1};
        scenario.onActivity(activity -> {
            RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
            result[0] = list.getAdapter() == null ? -1 : list.getAdapter().getItemCount();
        });
        return result[0];
    }

    private void waitRecordsCount(ActivityScenario<?> scenario, int expected) {
        this.waitUntil("records count " + expected, () -> this.recordsCount(scenario) == expected);
    }

    @Test
    @QaCase(value="QA-SMOKE-01")
    public void qa_smoke_01_firstLaunchLanguageChoiceAndBack() {
        ActivityScenario<MainActivity> first = this.launch(MainActivity.class);
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.buttonRussian));
        this.assertDisplayedId(R.id.buttonEnglish);
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.buttonRussian)).perform(new ViewAction[]{ViewActions.click()});
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
        Assert.assertEquals((Object)"ru", (Object)this.currentLanguage());
        this.assertDisplayedId(R.id.titleText);
        this.pressBack();
        ActivityScenario<MainActivity> reopened = this.launch(MainActivity.class);
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
        reopened.onActivity(activity -> Assert.assertEquals((Object)"ru", (Object)activity.getResources().getConfiguration().getLocales().get(0).getLanguage()));
        ActivityScenario<LanguageActivity> second = this.launch(LanguageActivity.class);
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.buttonEnglish));
        this.assertDisplayedId(R.id.buttonRussian);
        Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.buttonEnglish)).perform(new ViewAction[]{ViewActions.click()});
        this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
        Assert.assertEquals((Object)"en", (Object)this.currentLanguage());
        this.assertDisplayedId(R.id.titleText);
        reopened.close();
        first.close();
        second.close();
    }

    @Test
    @QaCase(value="QA-SMOKE-02")
    public void qa_smoke_02_mainCardsNavigationAndPortraitOrientation() {
        this.prepareLanguage("ru");
        try (ActivityScenario<MainActivity> scenario = this.launch(MainActivity.class);){
            this.assertDisplayedId(R.id.quickSugar);
            this.assertDisplayedId(R.id.quickFood);
            this.assertDisplayedId(R.id.quickInsulin);
            this.assertDisplayedId(R.id.quickComment);
            this.assertDisplayedId(R.id.fullEntry);
            this.assertDisplayedId(R.id.navDiary);
            this.assertDisplayedId(R.id.navRecords);
            this.assertDisplayedId(R.id.navSettings);
            scenario.onActivity(activity -> {
                ViewGroup stack = (ViewGroup)activity.findViewById(R.id.quickStack);
                int sugar = stack.indexOfChild(activity.findViewById(R.id.quickSugar));
                int food = stack.indexOfChild(activity.findViewById(R.id.quickFood));
                int insulin = stack.indexOfChild(activity.findViewById(R.id.quickInsulin));
                int comment = stack.indexOfChild(activity.findViewById(R.id.quickComment));
                int fullEntry = stack.indexOfChild(activity.findViewById(R.id.fullEntry));
                Assert.assertTrue((String)"cards order", (sugar < food && food < insulin && insulin < comment && comment < fullEntry ? 1 : 0) != 0);
                ViewGroup nav = (ViewGroup)activity.findViewById(R.id.bottomNav);
                ViewGroup items = (ViewGroup)nav.getChildAt(1);
                Assert.assertEquals((long)3L, (long)items.getChildCount());
                Assert.assertEquals((long)R.id.navDiary, (long)items.getChildAt(0).getId());
                Assert.assertEquals((long)R.id.navRecords, (long)items.getChildAt(1).getId());
                Assert.assertEquals((long)R.id.navSettings, (long)items.getChildAt(2).getId());
                Assert.assertEquals((long)1L, (long)activity.getResources().getConfiguration().orientation);
            });
            this.rotateLandscape();
            this.instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> Assert.assertEquals((long)1L, (long)activity.getResources().getConfiguration().orientation));
        }
    }

    @Test
    @QaCase(value="QA-SMOKE-03")
    public void qa_smoke_03_quickCardsSheetAndEmptySaveDisabled() {
        this.prepareLanguage("ru");
        try (ActivityScenario<MainActivity> main = this.launch(MainActivity.class);){
            int[] cards = new int[]{R.id.quickSugar, R.id.quickFood, R.id.quickInsulin, R.id.quickComment};
            int[] blocks = new int[]{R.id.sugarBlock, R.id.foodBlock, R.id.insulinBlock, R.id.commentBlock};
            for (int i = 0; i < cards.length; ++i) {
                this.clickId(cards[i]);
                this.waitForView((Matcher<View>)ViewMatchers.withId((int)blocks[i]));
                this.assertDisplayedId(blocks[i]);
                this.clickHeaderId(R.id.closeButton);
                this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            }
            this.clickId(R.id.fullEntry);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.commentBlock));
            this.assertDisplayedId(R.id.foodBlock);
            this.assertDisplayedId(R.id.insulinBlock);
            this.assertDisplayedId(R.id.commentBlock);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.actionsRow)).check(ViewAssertions.matches((Matcher)ViewMatchers.withEffectiveVisibility(ViewMatchers.Visibility.GONE)));
            this.clickHeaderId(R.id.closeButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.clickId(R.id.quickSugar);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.sugarBlock));
            this.clickIdScrolled(R.id.addIndicatorButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.optFood));
            this.assertDisplayedId(R.id.optInsulin);
            this.assertDisplayedId(R.id.optComment);
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.optFood), 10000L);
            this.clickIdScrolled(R.id.addAllButton);
            this.scenarioBlocks();
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.saveButton)).check(ViewAssertions.matches((Matcher)ViewMatchers.isEnabled()));
            this.clickId(R.id.saveButton);
            this.instrumentation().waitForIdleSync();
            Assert.assertEquals((long)0L, (long)this.repo().getAllEntries().size());
        }
    }

    private void scenarioBlocks() {
        for (int id2 : new int[]{R.id.sugarBlock, R.id.foodBlock, R.id.insulinBlock, R.id.commentBlock}) {
            Espresso.onView((Matcher)ViewMatchers.withId((int)id2)).check(ViewAssertions.matches((Matcher)ViewMatchers.withEffectiveVisibility((ViewMatchers.Visibility)ViewMatchers.Visibility.VISIBLE)));
        }
    }

    @Test
    @QaCase(value="QA-SMOKE-04")
    public void qa_smoke_04_validationRangesAndLocaleNumberFormats() {
        try (ActivityScenario<EntryActivity> scenario = this.launchNewEntry("ru", "sugar");){
            this.clickIdScrolled(R.id.addAllButton);
            this.setField(R.id.sugarInput, "0,4");
            this.setField(R.id.carbsInput, "1000");
            this.setField(R.id.insulinShortInput, "101");
            this.setField(R.id.insulinLongInput, "0");
            this.clickId(R.id.saveButton);
            scenario.onActivity(activity -> {
                SmokeTest.assertErrorContains(activity, R.id.sugarInputLayout, "\u0414\u043e\u043f\u0443\u0441\u0442\u0438\u043c\u043e 0,5\u201335");
                SmokeTest.assertErrorContains(activity, R.id.carbsInputLayout, "\u0414\u043e\u043f\u0443\u0441\u0442\u0438\u043c\u043e 1\u2013999, \u0446\u0435\u043b\u043e\u0435 \u0447\u0438\u0441\u043b\u043e");
                SmokeTest.assertErrorContains(activity, R.id.insulinShortLayout, "\u0414\u043e\u043f\u0443\u0441\u0442\u0438\u043c\u043e 1\u2013100, \u0446\u0435\u043b\u043e\u0435 \u0447\u0438\u0441\u043b\u043e");
                SmokeTest.assertErrorContains(activity, R.id.insulinLongLayout, "\u0414\u043e\u043f\u0443\u0441\u0442\u0438\u043c\u043e 1\u2013100, \u0446\u0435\u043b\u043e\u0435 \u0447\u0438\u0441\u043b\u043e");
            });
        }
        Assert.assertEquals((long)0L, (long)this.repo().getAllEntries().size());
        try (ActivityScenario<EntryActivity> english = this.launchNewEntry("en", "sugar");){
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"40"), ViewActions.closeSoftKeyboard()});
            this.instrumentation().waitForIdleSync();
            this.clickId(R.id.saveButton);
            english.onActivity(activity -> SmokeTest.assertErrorContains(activity, R.id.sugarInputLayout, "Valid range 0.5\u201335"));
        }
        try (ActivityScenario<EntryActivity> valid = this.launchNewEntry("ru", "sugar");){
            this.clickIdScrolled(R.id.addAllButton);
            this.setField(R.id.sugarInput, "0,5");
            this.setField(R.id.carbsInput, "999");
            this.setField(R.id.insulinShortInput, "100");
            this.setField(R.id.insulinLongInput, "1");
            this.clickId(R.id.saveButton);
            this.waitClosed(valid);
        }
        List entries = this.repo().getAllEntries();
        Assert.assertEquals((long)1L, (long)entries.size());
        EntryRecord entry = (EntryRecord)entries.get(0);
        Assert.assertEquals((double)0.5, (double)entry.sugar, (double)1.0E-4);
        Assert.assertEquals((double)999.0, (double)entry.foodCarbs, (double)1.0E-4);
        Assert.assertEquals((double)100.0, (double)entry.insulinShort, (double)1.0E-4);
        Assert.assertEquals((double)1.0, (double)entry.insulinLong, (double)1.0E-4);
    }

    private static void assertErrorContains(Activity activity, int layoutId, String expected) {
        TextInputLayout layout = (TextInputLayout)activity.findViewById(layoutId);
        Assert.assertNotNull((Object)layout.getError());
        Assert.assertTrue((boolean)layout.getError().toString().contains(expected));
    }

    @Test
    @QaCase(value="QA-SMOKE-05")
    public void qa_smoke_05_recordsEmptyOrderPaginationAndFieldsPopover() {
        try (ActivityScenario<RecordsActivity> empty = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
            this.assertDisplayedId(R.id.emptyAddButton);
        }
        long now = System.currentTimeMillis();
        long olderId = this.insertEntry(now - 60000L, 6.0, null, null, null, null);
        long newerId = this.insertEntry(now, 5.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 2);
            this.waitUntil("order newest first", () -> {
                boolean[] ok = new boolean[]{false};
                scenario.onActivity(activity -> {
                    RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    if (holder != null) {
                        ok[0] = "5".equals(((TextView)holder.itemView.findViewById(R.id.recordSugar)).getText().toString());
                    }
                });
                return ok[0];
            });
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchSugar));
            this.clickId(R.id.switchSugar);
            this.clickId(R.id.switchFood);
            this.clickId(R.id.switchInsulinShort);
            this.clickId(R.id.switchInsulinLong);
            this.waitUntil("four fields disabled", () -> {
                boolean[] f = this.repo().getRecordsListFields();
                return !f[0] && !f[1] && !f[2] && !f[3] && f[4];
            });
            this.clickId(R.id.switchComment);
            this.instrumentation().waitForIdleSync();
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.switchComment)).check(ViewAssertions.matches((Matcher)ViewMatchers.isChecked()));
            this.pressBack();
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.fieldsPopoverLayer), 10000L);
        }
        try (ActivityScenario<RecordsActivity> reopened = this.launchRecords("ru");){
            this.waitRecordsCount(reopened, 2);
            this.clickId(R.id.fieldsButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.switchComment));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.switchComment)).check(ViewAssertions.matches((Matcher)ViewMatchers.isChecked()));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.switchSugar)).check(ViewAssertions.matches((Matcher)Matchers.not((Matcher)ViewMatchers.isChecked())));
        }
        Assert.assertEquals(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST,
                this.repo().getRecordsOrder());
        this.repo().setRecordsOrder(DiaryRepository.RECORDS_ORDER_NEWEST_LAST);
        try (ActivityScenario<RecordsActivity> reversed = this.launchRecords("ru");){
            this.waitRecordsCount(reversed, 2);
            this.waitUntil("order newest last appends newest at bottom", () -> {
                long[] lastId = new long[]{-1L};
                reversed.onActivity(activity -> {
                    RecordsAdapter adapter = (RecordsAdapter)((RecyclerView)activity
                            .findViewById(R.id.recordsList)).getAdapter();
                    lastId[0] = adapter.getLastRecord().id;
                });
                return lastId[0] == newerId;
            });
            Assert.assertTrue(olderId < newerId);
        }
        this.repo().setRecordsOrder(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
        long base = now - 10000000L;
        for (int i = 0; i < 49; ++i) {
            this.insertEntry(base + (long)i * 1000L, 1.0 + (double)(i % 30), null, null, null, null);
        }
        try (ActivityScenario<RecordsActivity> paginated = this.launchRecords("ru");){
            this.waitRecordsCount(paginated, 50);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.scrollToPosition((int)47)});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{ViewActions.swipeUp()});
            this.waitRecordsCount(paginated, 51);
        }
    }

    @Test
    @QaCase(value="QA-SMOKE-06")
    public void qa_smoke_06_longCommentCollapsedExpandsAndCollapses() {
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
                Assert.assertEquals((long)0L, (long)holder.itemView.findViewById(R.id.commentDivider).getVisibility());
                Assert.assertEquals((long)8L, (long)holder.itemView.findViewById(R.id.commentCollapse).getVisibility());
            });
            this.clickId(R.id.commentRow);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.commentCollapse));
            this.assertDisplayedText(R.string.comment_collapse);
            this.clickId(R.id.commentCollapse);
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.commentCollapse), 10000L);
            scenario.onActivity(activity -> {
                RecyclerView list = (RecyclerView)activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                Assert.assertEquals((long)2L, (long)((TextView)holder.itemView.findViewById(R.id.recordComment)).getMaxLines());
            });
        }
    }

    @Test
    @QaCase(value="QA-SMOKE-07")
    public void qa_smoke_07_editTimeRemoveIndicatorDiscardDialogAndSettingSync() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, 40.0, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = this.launchEditEntry("ru", id2);){
            String time = this.activityText(scenario, R.id.timeInput);
            Assert.assertTrue((String)("dd.MM \u00b7 HH:mm format: " + time), (boolean)time.matches("\\d{2}\\.\\d{2} \u00b7 \\d{2}:\\d{2}"));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.foodRemoveButton)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            scenario.onActivity(activity -> Assert.assertEquals((long)0L, (long)activity.findViewById(R.id.foodRemovedRow).getVisibility()));
            Espresso.onView((Matcher)Matchers.allOf((Matcher)ViewMatchers.withText((int)R.string.indicator_removed), (Matcher)ViewMatchers.isDisplayed())).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)Matchers.allOf((Matcher)ViewMatchers.withText((int)R.string.restore_indicator), (Matcher)ViewMatchers.isDisplayed())).check(ViewAssertions.matches((Matcher)ViewMatchers.isDisplayed()));
            this.clickHeaderId(R.id.closeButton);
            String discardTitle = this.appContext().getString(R.string.discard_confirm_title);
            Assert.assertTrue("discard dialog shown",
                    this.device().wait(Until.hasObject(By.text(discardTitle)), 5000L));
            UiObject2 dontAsk = this.device().findObject(By.res(
                    "ru.sugardiary.app", "dontAskAgainCheckBox"));
            Assert.assertNotNull(dontAsk);
            dontAsk.click();
            UiObject2 discard = this.device().findObject(By.text(
                    this.appContext().getString(R.string.action_discard)));
            Assert.assertNotNull(discard);
            discard.click();
            Assert.assertTrue("discard dialog dismissed",
                    this.device().wait(Until.gone(By.text(discardTitle)), 5000L));
            this.waitClosed(scenario);
        }
        Assert.assertTrue((boolean)this.repo().isSkipDiscardConfirmation());
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            settings.onActivity(activity -> Assert.assertFalse((boolean)((CompoundButton)activity.findViewById(R.id.discardConfirmSwitch)).isChecked()));
        }
    }

    @Test
    @QaCase(value="QA-SMOKE-08")
    public void qa_smoke_08_deleteUpdateUndoAndNoUndoAfterRestart() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 5.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = this.launchRecords("ru");){
            this.waitRecordsCount(scenario, 1);
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)0, (ViewAction)ViewActions.click())});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
            this.clickId(R.id.deleteButton);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.delete_confirm_title));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_delete)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.action_undo));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).perform(new ViewAction[]{ViewActions.click()});
            this.waitRecordsCount(scenario, 1);
            Assert.assertNotNull((Object)this.repo().getEntry(id2));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)0, (ViewAction)ViewActions.click())});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.sugarInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.sugarInput)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.replaceText((String)"9"), ViewActions.closeSoftKeyboard()});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.saveButton)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_updated));
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.action_undo));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).perform(new ViewAction[]{ViewActions.click()});
            this.waitUntil("updated value reverted", () -> {
                EntryRecord record = this.repo().getEntry(id2);
                return record != null && Math.abs(record.sugar - 5.0) < 1.0E-4;
            });
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.recordsList)).perform(new ViewAction[]{RecyclerViewActions.actionOnItemAtPosition((int)0, (ViewAction)ViewActions.click())});
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.deleteButton));
            this.clickId(R.id.deleteButton);
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.delete_confirm_title));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_delete)).perform(new ViewAction[]{ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.record_deleted));
            Assert.assertNull((Object)this.repo().getEntry(id2));
        }
        try (ActivityScenario<RecordsActivity> restarted = this.launchRecords("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withText((int)R.string.records_empty_title));
            Espresso.onView((Matcher)ViewMatchers.withText((int)R.string.action_undo)).check(ViewAssertions.doesNotExist());
        }
        Assert.assertNull((Object)this.repo().getEntry(id2));
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Test
    @QaCase(value="QA-SMOKE-09")
    public void qa_smoke_09_settingsLanguageZoneExportAndVersion() {
        this.deleteBackupFiles();
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            this.clickId(R.id.languageCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.rowEnglish));
            this.clickId(R.id.rowEnglish);
            this.waitUntil("English applied without leaving Settings", () -> "English".equals(this.activityText((ActivityScenario<? extends Activity>)settings, R.id.languageValue)));
            Assert.assertEquals((Object)"Settings", (Object)this.activityText(settings, R.id.titleText));
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"Berlin"), ViewActions.closeSoftKeyboard()});
            this.waitForView((Matcher<View>)Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.cityName), (Matcher)ViewMatchers.withText((int)R.string.tz_city_berlin), (Matcher)ViewMatchers.isDisplayed()));
            Espresso.onView((Matcher)Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.cityName), (Matcher)ViewMatchers.withText((int)R.string.tz_city_berlin), (Matcher)ViewMatchers.isDisplayed())).perform(new ViewAction[]{ViewActions.click()});
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            Assert.assertEquals((Object)"Europe/Berlin", (Object)this.repo().getTimeZoneId());
            this.clickId(R.id.timeZoneCard);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput));
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.searchInput)).perform(new ViewAction[]{ViewActions.replaceText((String)"Delhi"), ViewActions.closeSoftKeyboard()});
            this.waitForView((Matcher<View>)Matchers.allOf((Matcher)ViewMatchers.withId((int)R.id.cityName), (Matcher)ViewMatchers.withText((int)R.string.tz_city_delhi), (Matcher)ViewMatchers.isDisplayed()));
            this.clickId(R.id.cancelButton);
            this.waitForViewGone((Matcher<View>)ViewMatchers.withId((int)R.id.searchInput), 10000L);
            Assert.assertEquals((Object)"Europe/Berlin", (Object)this.repo().getTimeZoneId());
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.downloadCard)).perform(new ViewAction[]{ViewActions.scrollTo(), ViewActions.click()});
            this.waitForView((Matcher<View>)ViewMatchers.withText((Matcher)Matchers.containsString((String)"Backup saved:")));
            this.waitUntil("backup file in Downloads", () -> !this.downloadBackupNames().isEmpty());
            String expectedVersion = this.appContext().getString(R.string.version_label, new Object[]{"0.0.1"});
            Espresso.onView((Matcher)ViewMatchers.withId((int)R.id.aboutCard)).perform(new ViewAction[]{ViewActions.scrollTo()});
            Assert.assertEquals((Object)expectedVersion, (Object)this.activityText(settings, R.id.versionValue));
        }
        finally {
            this.deleteBackupFiles();
        }
    }

    @Test
    @QaCase(value="QA-SMOKE-10")
    public void qa_smoke_10_darkLightScreensAndPersistenceAfterRestart() {
        long id2 = this.insertEntry(System.currentTimeMillis() - 60000L, 6.8, 40.0, null, null, null);
        this.repo().setTimeZoneId("Europe/Berlin");
        this.useNightMode(2);
        try (ActivityScenario<MainActivity> main = this.launchMainWithRussian();){
            this.assertDisplayedId(R.id.quickSugar);
            this.clickId(R.id.navRecords);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.recordsList));
            this.waitForView((Matcher<View>)ViewMatchers.withText((String)"6,8"));
            this.clickHeaderId(R.id.backButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.clickId(R.id.navSettings);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.languageCard));
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.timeZoneCard));
            this.clickHeaderId(R.id.backButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
            this.clickId(R.id.quickSugar);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.sugarBlock));
            this.clickHeaderId(R.id.closeButton);
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.quickSugar));
        }
        this.useNightMode(1);
        try (ActivityScenario<SettingsActivity> settings = this.launchSettings("ru");){
            this.waitForView((Matcher<View>)ViewMatchers.withId((int)R.id.timeZoneCard));
            Assert.assertEquals((Object)"Europe/Berlin", (Object)this.activityText(settings, R.id.timeZoneValue));
            Assert.assertEquals((Object)"\u0420\u0443\u0441\u0441\u043a\u0438\u0439", (Object)this.activityText(settings, R.id.languageValue));
        }
        EntryRecord record = this.repo().getEntry(id2);
        Assert.assertNotNull((Object)record);
        Assert.assertEquals((double)6.8, (double)record.sugar, (double)1.0E-4);
    }
}

