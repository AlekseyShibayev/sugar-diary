package ru.sugardiary.app.qa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.DatePickerDialog;
import android.content.res.Configuration;
import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;

@RunWith(AndroidJUnit4.class)
public class EntryFormTest extends QaTestBase {

    private void setField(int id, String value) {
        onView(withId(id)).perform(scrollTo(), replaceText(value), closeSoftKeyboard());
    }

    private void waitClosed(ActivityScenario<?> scenario) {
        waitUntil("activity closed", () -> scenario.getState() == Lifecycle.State.DESTROYED);
    }

    private void assertError(ActivityScenario<EntryActivity> scenario, int layoutId,
                             int errorRes) {
        scenario.onActivity(activity -> {
            TextInputLayout layout = activity.findViewById(layoutId);
            assertNotNull("error expected for layout " + layoutId, layout.getError());
            assertTrue("error text should contain range",
                    layout.getError().toString().contains(activity.getString(errorRes)));
        });
    }

    private void assertNoError(ActivityScenario<EntryActivity> scenario, int layoutId) {
        scenario.onActivity(activity -> {
            TextInputLayout layout = activity.findViewById(layoutId);
            assertNull("no error expected for layout " + layoutId, layout.getError());
        });
    }

    private void fillAllWithFourErrors(ActivityScenario<EntryActivity> scenario) {
        clickId(R.id.addAllButton);
        setField(R.id.sugarInput, "40");
        setField(R.id.carbsInput, "0");
        setField(R.id.insulinShortInput, "101");
        setField(R.id.insulinLongInput, "0");
        clickId(R.id.saveButton);
        assertError(scenario, R.id.sugarInputLayout, R.string.sugar_error_range);
        assertError(scenario, R.id.carbsInputLayout, R.string.food_error);
        assertError(scenario, R.id.insulinShortLayout, R.string.insulin_error_range);
        assertError(scenario, R.id.insulinLongLayout, R.string.insulin_error_range);
    }

    @Test
    @QaCase("QA-ENTRY-01")
    public void qa_entry_01_comment_counterAndLimit500CodePoints() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_COMMENT)) {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < 100; i++) {
                text.append("😀");
            }
            for (int i = 0; i < 400; i++) {
                text.append(' ');
            }
            String exact500 = text.toString();
            assertEquals(500, exact500.codePointCount(0, exact500.length()));
            onView(withId(R.id.commentInput)).perform(replaceText(exact500));
            instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                EditText input = activity.findViewById(R.id.commentInput);
                assertEquals(500, input.getText().toString().codePointCount(
                        0, input.getText().length()));
                assertEquals("500/500",
                        ((android.widget.TextView) activity.findViewById(R.id.commentCounter))
                                .getText().toString());
            });

            onView(withId(R.id.commentInput)).perform(replaceText(exact500 + "A"));
            instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                EditableTextHolder holder = new EditableTextHolder(
                        ((EditText) activity.findViewById(R.id.commentInput)).getText());
                assertEquals(500, holder.length());
                assertFalse(holder.endsWith("A"));
                assertEquals("500/500",
                        ((android.widget.TextView) activity.findViewById(R.id.commentCounter))
                                .getText().toString());
            });
        }
    }

    private static final class EditableTextHolder {
        private final CharSequence value;

        EditableTextHolder(CharSequence value) {
            this.value = value;
        }

        int length() {
            return value.toString().codePointCount(0, value.length());
        }

        boolean endsWith(String suffix) {
            return value.toString().endsWith(suffix);
        }
    }

    @Test
    @QaCase("QA-ENTRY-02")
    public void qa_entry_02_whitespaceOnlyCommentAndSaveWithoutComment() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_COMMENT)) {
            onView(withId(R.id.commentInput)).perform(replaceText("   \u200B\u200B  "));
            instrumentation().waitForIdleSync();
            onView(withId(R.id.saveButton)).check(matches(not(isEnabled())));
            assertEquals(0, repo().getAllEntries().size());
        }

        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            setField(R.id.sugarInput, "6,8");
            clickId(R.id.addIndicatorButton);
            waitForView(withId(R.id.optComment));
            onView(withId(R.id.optComment)).perform(click());
            waitForView(withId(R.id.commentInput));
            onView(withId(R.id.commentInput)).perform(scrollTo(), replaceText("  \u200B  "));
            instrumentation().waitForIdleSync();
            onView(withId(R.id.saveButton)).perform(click());
            waitClosed(scenario);
        }
        List<EntryRecord> entries = repo().getAllEntries();
        assertEquals(1, entries.size());
        assertEquals(6.8, entries.get(0).sugar, 0.0001);
        assertNull(entries.get(0).comment);
    }

    @Test
    @QaCase("QA-ENTRY-03")
    public void qa_entry_03_fourErrorsAtOnceDoNotCloseForm() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            fillAllWithFourErrors(scenario);
            scenario.onActivity(activity -> assertFalse(activity.isFinishing()));
            assertDisplayedId(R.id.saveButton);
            assertEquals(0, repo().getAllEntries().size());
        }
    }

    @Test
    @QaCase("QA-ENTRY-04")
    public void qa_entry_04_fixingOnlySugarClearsOnlySugarError() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            fillAllWithFourErrors(scenario);
            setField(R.id.sugarInput, "6,8");
            assertNoError(scenario, R.id.sugarInputLayout);
            assertError(scenario, R.id.carbsInputLayout, R.string.food_error);
            assertError(scenario, R.id.insulinShortLayout, R.string.insulin_error_range);
            assertError(scenario, R.id.insulinLongLayout, R.string.insulin_error_range);
        }
    }

    @Test
    @QaCase("QA-ENTRY-05")
    public void qa_entry_05_invalidNumberFormatsBlockSaving() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            clickId(R.id.addAllButton);
            setField(R.id.sugarInput, "6,80");
            setField(R.id.carbsInput, "4.0");
            clickId(R.id.saveButton);
            assertError(scenario, R.id.sugarInputLayout, R.string.sugar_error_range);
            assertError(scenario, R.id.carbsInputLayout, R.string.food_error);
            scenario.onActivity(activity -> assertFalse(activity.isFinishing()));
        }
        assertEquals(0, repo().getAllEntries().size());
    }

    @Test
    @QaCase("QA-ENTRY-06")
    public void qa_entry_06_onlyShortThenOnlyLongInsulin() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_INSULIN)) {
            setField(R.id.insulinShortInput, "10");
            clickId(R.id.saveButton);
            waitClosed(scenario);
        }
        List<EntryRecord> entries = repo().getAllEntries();
        assertEquals(1, entries.size());
        assertEquals(10.0, entries.get(0).insulinShort, 0.0001);
        assertNull(entries.get(0).insulinLong);

        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_INSULIN)) {
            setField(R.id.insulinLongInput, "20");
            clickId(R.id.saveButton);
            waitClosed(scenario);
        }
        entries = repo().getAllEntries();
        assertEquals(2, entries.size());
        EntryRecord longOnly = null;
        for (EntryRecord entry : entries) {
            if (entry.insulinLong != null) {
                longOnly = entry;
            }
        }
        assertNotNull(longOnly);
        assertEquals(20.0, longOnly.insulinLong, 0.0001);
        assertNull(longOnly.insulinShort);
    }

    @Test
    @QaCase("QA-ENTRY-07")
    public void qa_entry_07_addAllShowsFourBlocksHidesActionsAndSavesOnlySugar() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            setField(R.id.sugarInput, "6,8");
            clickId(R.id.addAllButton);
            scenario.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.sugarBlock).getVisibility());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.foodBlock).getVisibility());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.insulinBlock).getVisibility());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.commentBlock).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.actionsRow).getVisibility());
            });
            clickId(R.id.saveButton);
            waitClosed(scenario);
        }
        List<EntryRecord> entries = repo().getAllEntries();
        assertEquals(1, entries.size());
        assertEquals(6.8, entries.get(0).sugar, 0.0001);
        assertNull(entries.get(0).foodCarbs);
        assertNull(entries.get(0).insulinShort);
        assertNull(entries.get(0).insulinLong);
        assertNull(entries.get(0).comment);
    }

    @Test
    @QaCase("QA-ENTRY-08")
    public void qa_entry_08_sheetShowsAlreadyAddedSugarDisabled() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            clickId(R.id.addIndicatorButton);
            waitForView(withId(R.id.optSugar));
            onView(withId(R.id.optSugar)).check(matches(not(isEnabled())));
            onView(withId(R.id.optSugarSub)).check(matches(isDisplayed()));
            onView(withId(R.id.optSugarSub)).check(matches(withText(R.string.already_added)));
            onView(withId(R.id.optSugarCheck)).check(matches(isDisplayed()));
            onView(withId(R.id.optSugarChevron)).check(matches(not(isDisplayed())));
            onView(withId(R.id.optSugar)).perform(click());
            onView(withId(R.id.optSugarSub)).check(matches(withText(R.string.already_added)));

            pressBack();
            waitForViewGone(withId(R.id.optSugar), TIMEOUT_MS);
            scenario.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.sugarBlock).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.foodBlock).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.insulinBlock).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.commentBlock).getVisibility());
            });
        }
    }

    @Test
    @QaCase("QA-ENTRY-09")
    public void qa_entry_09_sheetAddsFoodKeepsSugarAndHasNoCancel() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            setField(R.id.sugarInput, "6,8");
            clickId(R.id.addIndicatorButton);
            waitForView(withId(R.id.optFood));
            onView(withText(R.string.action_cancel)).check(doesNotExist());
            onView(withId(R.id.optFood)).perform(click());
            waitForViewGone(withId(R.id.optFood), TIMEOUT_MS);
            scenario.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.foodBlock).getVisibility());
                assertEquals("6,8",
                        ((android.widget.EditText) activity.findViewById(R.id.sugarInput))
                                .getText().toString());
            });
        }
    }

    @Test
    @QaCase("QA-ENTRY-10")
    public void qa_entry_10_clearingCommentOnlyDisablesSaveWithoutError() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, null, null, null, null, "hello");
        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            onView(withId(R.id.commentInput)).perform(replaceText(""));
            instrumentation().waitForIdleSync();
            onView(withId(R.id.saveButton)).check(matches(not(isEnabled())));
            assertNoErrorComment(scenario);
            scenario.onActivity(activity -> assertFalse(activity.isFinishing()));
        }
    }

    private void assertNoErrorComment(ActivityScenario<EntryActivity> scenario) {
        scenario.onActivity(activity -> assertNull(
                ((TextInputLayout) activity.findViewById(R.id.commentInputLayout)).getError()));
    }

    @Test
    @QaCase("QA-ENTRY-11")
    public void qa_entry_11_clearingSugarStoresNullAndKeepsFood() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8, 40.0, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText(""), closeSoftKeyboard());
            instrumentation().waitForIdleSync();
            onView(withId(R.id.saveButton)).perform(click());
            waitClosed(scenario);
        }
        EntryRecord record = repo().getEntry(id);
        assertNotNull(record);
        assertNull(record.sugar);
        assertEquals(40.0, record.foodCarbs, 0.0001);
    }

    @Test
    @QaCase("QA-ENTRY-12")
    public void qa_entry_12_removedFoodRestoredAfterDiscardAndReopen() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8, 40.0, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            onView(withId(R.id.foodRemoveButton)).perform(scrollTo(), click());
            scenario.onActivity(activity -> {
                assertEquals(View.VISIBLE, activity.findViewById(R.id.foodRemovedRow).getVisibility());
                assertEquals(View.GONE, activity.findViewById(R.id.foodRow).getVisibility());
            });
            onView(allOf(withText(R.string.indicator_removed), isDisplayed()))
                    .check(matches(isDisplayed()));
            onView(allOf(withText(R.string.restore_indicator), isDisplayed()))
                    .check(matches(isDisplayed()));
            clickId(R.id.closeButton);
            waitForView(withText(R.string.discard_confirm_title));
            onView(withText(R.string.action_discard)).perform(click());
            waitClosed(scenario);
        }
        EntryRecord afterDiscard = repo().getEntry(id);
        assertNotNull(afterDiscard);
        assertEquals(40.0, afterDiscard.foodCarbs, 0.0001);

        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            scenario.onActivity(activity -> {
                assertEquals("40",
                        ((android.widget.EditText) activity.findViewById(R.id.carbsInput))
                                .getText().toString());
                assertEquals(View.GONE, activity.findViewById(R.id.foodRemovedRow).getVisibility());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.foodRow).getVisibility());
            });
        }
    }

    @Test
    @QaCase("QA-ENTRY-13")
    public void qa_entry_13_openTimeAndCancelKeepsTimestamp() {
        long timestamp = 1_700_000_000_000L;
        long id = insertEntry(timestamp, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            String before = activityText(scenario, R.id.timeInput);
            clickId(R.id.timeInput);
            waitForView(isAssignableFrom(DatePicker.class));
            pressBack();
            waitForViewGone(isAssignableFrom(DatePicker.class), TIMEOUT_MS);
            scenario.onActivity(activity -> assertEquals(View.VISIBLE,
                    activity.findViewById(R.id.timeInput).getVisibility()));
            assertEquals(before, activityText(scenario, R.id.timeInput));
        }
        EntryRecord record = repo().getEntry(id);
        assertNotNull(record);
        assertEquals(timestamp, record.timestamp);
    }

    @Test
    @QaCase("QA-ENTRY-14")
    public void qa_entry_14_dateBefore1970CannotBeSelected() {
        long id = insertEntry(1_700_000_000_000L, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            clickId(R.id.timeInput);
            waitForView(isAssignableFrom(DatePicker.class));
            onView(isAssignableFrom(DatePicker.class)).check((view, noView) -> {
                if (noView != null) {
                    throw noView;
                }
                DatePicker picker = (DatePicker) view;
                long min = picker.getMinDate();
                long startOf1970Local = java.time.LocalDate.of(1970, 1, 1)
                        .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
                long endOf1969Local = java.time.LocalDate.of(1969, 12, 31)
                        .atTime(23, 59).atZone(java.time.ZoneId.systemDefault())
                        .toInstant().toEpochMilli();
                assertTrue("min date must be local 1970-01-01 or later",
                        min >= startOf1970Local);
                assertTrue("31.12.1969 must be before min date", endOf1969Local < min);
            });
            pressBack();
            waitForViewGone(isAssignableFrom(DatePicker.class), TIMEOUT_MS);
        }
        assertNotNull(repo().getEntry(id));
    }

    @Test
    @QaCase("QA-ENTRY-15")
    public void qa_entry_15_emptyAddedBlockTriggersDiscardDialogAndCancelKeepsIt() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            clickId(R.id.addIndicatorButton);
            waitForView(withId(R.id.optFood));
            onView(withId(R.id.optFood)).perform(click());
            waitForViewGone(withId(R.id.optFood), TIMEOUT_MS);
            scenario.onActivity(activity ->
                    assertEquals(View.VISIBLE, activity.findViewById(R.id.foodBlock).getVisibility()));
            onView(withId(R.id.carbsInput)).perform(closeSoftKeyboard());
            instrumentation().waitForIdleSync();
            waitUntil("sheet window is gone", () -> {
                try {
                    onView(withId(R.id.sheetTitle)).check(doesNotExist());
                    return true;
                } catch (AssertionError | RuntimeException e) {
                    return false;
                }
            });
            clickId(R.id.closeButton);
            waitForView(withText(R.string.discard_confirm_title));
            onView(withText(R.string.action_cancel)).perform(click());
            waitForViewGone(withText(R.string.discard_confirm_title), TIMEOUT_MS);
            scenario.onActivity(activity -> {
                assertFalse(activity.isFinishing());
                assertEquals(View.VISIBLE, activity.findViewById(R.id.foodBlock).getVisibility());
            });
        }
    }

    @Test
    @QaCase("QA-ENTRY-16")
    public void qa_entry_16_deleteThenCancelKeepsRecord() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8, null, null, null, null);
        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            clickId(R.id.deleteButton);
            waitForView(withText(R.string.delete_confirm_title));
            onView(withText(R.string.action_cancel)).perform(click());
            waitForViewGone(withText(R.string.delete_confirm_title), TIMEOUT_MS);
            scenario.onActivity(activity -> assertFalse(activity.isFinishing()));
            assertNotNull(repo().getEntry(id));
            assertDisplayedId(R.id.titleText);
        }
    }

    @Test
    @QaCase("QA-ENTRY-17")
    public void qa_entry_17_rotateKeepsOrientationValuesAndErrors() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            fillAllWithFourErrors(scenario);
            rotateLandscape();
            instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                assertEquals(Configuration.ORIENTATION_PORTRAIT,
                        activity.getResources().getConfiguration().orientation);
                assertEquals("40", ((android.widget.EditText)
                        activity.findViewById(R.id.sugarInput)).getText().toString());
                assertEquals("0", ((android.widget.EditText)
                        activity.findViewById(R.id.carbsInput)).getText().toString());
                assertEquals("101", ((android.widget.EditText)
                        activity.findViewById(R.id.insulinShortInput)).getText().toString());
                assertEquals("0", ((android.widget.EditText)
                        activity.findViewById(R.id.insulinLongInput)).getText().toString());
            });
            assertError(scenario, R.id.sugarInputLayout, R.string.sugar_error_range);
            assertError(scenario, R.id.carbsInputLayout, R.string.food_error);
            assertError(scenario, R.id.insulinShortLayout, R.string.insulin_error_range);
            assertError(scenario, R.id.insulinLongLayout, R.string.insulin_error_range);
        }
    }

    @Test
    @QaCase("QA-ENTRY-18")
    public void qa_entry_18_deleteAndImmediateRestartLeavesNoUndo() {
        long timestamp = System.currentTimeMillis() - 60_000L;
        long id = insertEntry(timestamp, 6.8, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitForView(withId(R.id.recordsList));
            waitUntil("record card displayed", () -> isRecordsCount(scenario, 1));
            onView(withText("6,8")).check(matches(isDisplayed()));
            onView(withText("6,8")).perform(click());
            waitForView(withId(R.id.deleteButton));
            clickId(R.id.deleteButton);
            waitForView(withText(R.string.delete_confirm_title));
            onView(withText(R.string.action_delete)).perform(click());
            waitForView(withText(R.string.record_deleted));
            assertEquals(1, 1);
        }
        assertNull(repo().getEntry(id));

        try (ActivityScenario<RecordsActivity> restarted = launchRecords("ru")) {
            waitForView(withText(R.string.records_empty_title));
            onView(withText(R.string.action_undo)).check(doesNotExist());
            waitForView(withId(R.id.emptyAddButton));
        }
        assertNull(repo().getEntry(id));
    }

    private boolean isRecordsCount(ActivityScenario<?> scenario, int expected) {
        final int[] count = {-1};
        scenario.onActivity(activity -> {
            androidx.recyclerview.widget.RecyclerView list =
                    activity.findViewById(R.id.recordsList);
            if (list != null && list.getAdapter() != null) {
                count[0] = list.getAdapter().getItemCount();
            }
        });
        return count[0] == expected;
    }
}
