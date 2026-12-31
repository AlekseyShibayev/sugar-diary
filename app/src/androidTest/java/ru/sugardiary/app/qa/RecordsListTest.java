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
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.DatePicker;
import android.widget.TextView;
import android.widget.TimePicker;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.contrib.PickerActions;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.RecordsAdapter;

@RunWith(AndroidJUnit4.class)
public class RecordsListTest extends QaTestBase {

    private int recordsCount(ActivityScenario<?> scenario) {
        final int[] result = {-1};
        scenario.onActivity(activity -> {
            RecyclerView list = activity.findViewById(R.id.recordsList);
            result[0] = list.getAdapter() == null ? -1 : list.getAdapter().getItemCount();
        });
        return result[0];
    }

    private void waitRecordsCount(ActivityScenario<?> scenario, int expected) {
        waitUntil("records count == " + expected, () -> recordsCount(scenario) == expected);
    }

    private String cardText(ActivityScenario<?> scenario, int position, int viewId) {
        final String[] result = {null};
        scenario.onActivity(activity -> {
            RecyclerView list = activity.findViewById(R.id.recordsList);
            RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
            if (holder != null) {
                View view = holder.itemView.findViewById(viewId);
                if (view instanceof TextView) {
                    result[0] = ((TextView) view).getText().toString();
                }
            }
        });
        return result[0];
    }

    private void scrollToPosition(int position) {
        onView(withId(R.id.recordsList))
                .perform(RecyclerViewActions.scrollToPosition(position));
        instrumentation().waitForIdleSync();
    }

    /** Real user-like scroll to bottom that triggers onScrolled(dy > 0) pagination. */
    private void loadNextPage(ActivityScenario<?> scenario, int expectedCount) {
        int current = recordsCount(scenario);
        scrollToPosition(Math.max(0, current - 3));
        onView(withId(R.id.recordsList))
                .perform(androidx.test.espresso.action.ViewActions.swipeUp());
        waitRecordsCount(scenario, expectedCount);
    }

    private void waitCardText(ActivityScenario<?> scenario, int position, int viewId,
                              String expected) {
        waitUntil("card " + position + " text " + expected,
                () -> expected.equals(cardText(scenario, position, viewId)));
    }

    private void openFirstCardAndDelete(int deleteButtonTextRes) {
        onView(withId(R.id.recordsList))
                .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
        waitForView(withId(R.id.deleteButton));
        clickId(R.id.deleteButton);
        waitForView(withText(R.string.delete_confirm_title));
        onView(withText(deleteButtonTextRes)).perform(click());
        waitForView(withText(R.string.records));
    }

    @Test
    @QaCase("QA-RECORDS-01")
    public void qa_records_01_sameTimeOrderedByLowerIdFirst() {
        long timestamp = System.currentTimeMillis() - 60_000L;
        long first = insertEntry(timestamp, 5.0, null, null, null, null);
        long second = insertEntry(timestamp, 6.0, null, null, null, null);
        assertTrue(first < second);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 2);
            waitCardText(scenario, 0, R.id.recordSugar, "5");
            waitCardText(scenario, 1, R.id.recordSugar, "6");
            assertDisplayedText("5");
            assertDisplayedText("6");
        }
    }

    @Test
    @QaCase("QA-RECORDS-02")
    public void qa_records_02_51RecordsFirst50ThenLastPageWithoutDuplicates() {
        long base = System.currentTimeMillis() - 10_000_000L;
        long oldestId = -1;
        for (int i = 0; i < 51; i++) {
            long id = insertEntry(base + i * 60_000L, 0.5 + i * 0.5, null, null, null, null);
            if (i == 0) {
                oldestId = id;
            }
        }
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 50);
            waitCardText(scenario, 0, R.id.recordSugar, "25,5");
            loadNextPage(scenario, 51);
            scrollToPosition(50);
            waitCardText(scenario, 50, R.id.recordSugar, "0,5");
            final long[] lastId = {-1};
            scenario.onActivity(activity -> {
                RecordsAdapter adapter = (RecordsAdapter) ((RecyclerView)
                        activity.findViewById(R.id.recordsList)).getAdapter();
                lastId[0] = adapter.getLastRecord().id;
            });
            assertEquals(oldestId, lastId[0]);
        }
    }

    @Test
    @QaCase("QA-RECORDS-03")
    public void qa_records_03_exactly50DoesNotRequestNextPage() {
        long base = System.currentTimeMillis() - 10_000_000L;
        for (int i = 0; i < 50; i++) {
            insertEntry(base + i * 60_000L, 1.0 + (i % 30), null, null, null, null);
        }
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 50);
            scrollToPosition(49);
            instrumentation().waitForIdleSync();
            assertEquals(50, recordsCount(scenario));
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                assertNotNull(list.getAdapter());
                assertEquals(50, list.getAdapter().getItemCount());
            });
        }
    }

    @Test
    @QaCase("QA-RECORDS-04")
    public void qa_records_04_sameTimeGroupAcrossPageBoundaryKeepsIdOrder() {
        long newerBase = System.currentTimeMillis() - 10_000_000L;
        for (int i = 0; i < 48; i++) {
            insertEntry(newerBase + i * 60_000L, 1.0 + (i % 20), null, null, null, null);
        }
        long groupTimestamp = System.currentTimeMillis() - 50_000_000L;
        for (int i = 0; i < 6; i++) {
            insertEntry(groupTimestamp, 10.0 + i, null, null, null, null);
        }
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 50);
            loadNextPage(scenario, 54);
            for (int i = 0; i < 6; i++) {
                int position = 48 + i;
                scrollToPosition(position);
                waitCardText(scenario, position, R.id.recordSugar,
                        String.valueOf(10 + i));
            }
        }
    }

    @Test
    @QaCase("QA-RECORDS-05")
    public void qa_records_05_editOnSecondPageReloadsFirstPageAndResetsCursor() {
        long base = System.currentTimeMillis() - 10_000_000L;
        long oldestId = -1;
        for (int i = 0; i < 51; i++) {
            long id = insertEntry(base + i * 60_000L, 0.5 + i * 0.5, null, null, null, null);
            if (i == 0) {
                oldestId = id;
            }
        }
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 50);
            loadNextPage(scenario, 51);
            scrollToPosition(50);
            waitCardText(scenario, 50, R.id.recordSugar, "0,5");
            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(50, click()));
            waitForView(withId(R.id.sugarInput));
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("9,9"),
                    closeSoftKeyboard());
            onView(withId(R.id.saveButton)).perform(click());

            waitForView(withId(R.id.titleText));
            waitUntil("list reloaded with first page", () -> recordsCount(scenario) == 50);
            loadNextPage(scenario, 51);
            scrollToPosition(50);
            waitCardText(scenario, 50, R.id.recordSugar, "9,9");
            final long[] last = {-1};
            scenario.onActivity(activity -> {
                RecordsAdapter adapter = (RecordsAdapter) ((RecyclerView)
                        activity.findViewById(R.id.recordsList)).getAdapter();
                last[0] = adapter.getLastRecord().id;
            });
            assertEquals(oldestId, last[0]);
            assertEquals(51, recordsCount(scenario));
        }
    }

    @Test
    @QaCase("QA-RECORDS-06")
    public void qa_records_06_deleteOneOfSameTimePairKeepsOther() {
        long timestamp = System.currentTimeMillis() - 60_000L;
        long first = insertEntry(timestamp, 5.0, null, null, null, null);
        long second = insertEntry(timestamp, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 2);
            openFirstCardAndDelete(R.string.action_delete);
            waitRecordsCount(scenario, 1);
            waitCardText(scenario, 0, R.id.recordSugar, "6");
        }
        assertNull(repo().getEntry(first));
        EntryRecord remaining = repo().getEntry(second);
        assertNotNull(remaining);
        assertEquals(6.0, remaining.sugar, 0.0001);
    }

    @Test
    @QaCase("QA-RECORDS-07")
    public void qa_records_07_undoDeleteRestoresSameIdAndPlaceAmongSameTime() {
        long timestamp = System.currentTimeMillis() - 60_000L;
        long first = insertEntry(timestamp, 5.0, null, null, null, null);
        long second = insertEntry(timestamp, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 2);
            openFirstCardAndDelete(R.string.action_delete);
            waitRecordsCount(scenario, 1);
            waitForView(withText(R.string.record_deleted));
            onView(withText(R.string.action_undo)).perform(click());
            waitRecordsCount(scenario, 2);
            waitCardText(scenario, 0, R.id.recordSugar, "5");
            waitCardText(scenario, 1, R.id.recordSugar, "6");
        }
        EntryRecord restored = repo().getEntry(first);
        assertNotNull(restored);
        assertEquals(first, restored.id);
        assertEquals(5.0, restored.sugar, 0.0001);
        assertNotNull(repo().getEntry(second));
    }

    @Test
    @QaCase("QA-RECORDS-08")
    public void qa_records_08_changeTimeToEarlierMovesCardAndUndoRestores() {
        long now = System.currentTimeMillis();
        long originalTimestamp = now - 300_000L;
        long first = insertEntry(originalTimestamp, 5.0, null, null, null, null);
        long second = insertEntry(now - 3_600_000L, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 2);
            waitCardText(scenario, 0, R.id.recordSugar, "5");
            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            waitForView(withId(R.id.timeInput));
            long earlier = now - 7_200_000L;
            ZonedDateTime local = Instant.ofEpochMilli(earlier)
                    .atZone(ZoneId.of(repo().getTimeZoneId()));
            clickId(R.id.timeInput);
            waitForView(isAssignableFrom(DatePicker.class));
            onView(isAssignableFrom(DatePicker.class)).perform(
                    PickerActions.setDate(local.getYear(), local.getMonthValue(),
                            local.getDayOfMonth()));
            onView(withText(android.R.string.ok)).perform(click());
            waitForView(isAssignableFrom(TimePicker.class));
            onView(isAssignableFrom(TimePicker.class)).perform(
                    PickerActions.setTime(local.getHour(), local.getMinute()));
            onView(withText(android.R.string.ok)).perform(click());
            instrumentation().waitForIdleSync();
            onView(withId(R.id.saveButton)).perform(click());

            waitForView(withId(R.id.titleText));
            waitCardText(scenario, 0, R.id.recordSugar, "6");
            waitCardText(scenario, 1, R.id.recordSugar, "5");
            waitForView(withText(R.string.record_updated));
            onView(withText(R.string.action_undo)).perform(click());
            waitCardText(scenario, 0, R.id.recordSugar, "5");
            waitCardText(scenario, 1, R.id.recordSugar, "6");
        }
        EntryRecord restored = repo().getEntry(first);
        assertNotNull(restored);
        assertEquals(originalTimestamp, restored.timestamp);
        assertNotNull(repo().getEntry(second));
    }

    @Test
    @QaCase("QA-RECORDS-09")
    public void qa_records_09_deleteAThatDeleteBOnlyUndoRestoresB() {
        long now = System.currentTimeMillis();
        long first = insertEntry(now, 5.0, null, null, null, null);
        long second = insertEntry(now - 60_000L, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 2);
            openFirstCardAndDelete(R.string.action_delete);
            waitRecordsCount(scenario, 1);
            waitForView(withText(R.string.record_deleted));
            openFirstCardAndDelete(R.string.action_delete);
            waitUntil("empty state shows", () -> isRecordsEmptyDisplayed(scenario));
            waitForView(withText(R.string.record_deleted));
            onView(withText(R.string.action_undo)).perform(click());
            waitRecordsCount(scenario, 1);
            waitCardText(scenario, 0, R.id.recordSugar, "6");
        }
        assertNull(repo().getEntry(first));
        assertNotNull(repo().getEntry(second));
    }

    private boolean isRecordsEmptyDisplayed(ActivityScenario<?> scenario) {
        final boolean[] visible = {false};
        scenario.onActivity(activity -> {
            View empty = activity.findViewById(R.id.emptyState);
            visible[0] = empty.getVisibility() == View.VISIBLE;
        });
        return visible[0];
    }

    @Test
    @QaCase("QA-RECORDS-10")
    public void qa_records_10_deleteLastShowsEmptySnackbarAndUndoBringsHeaderBack() {
        long timestamp = System.currentTimeMillis() - 60_000L;
        long id = insertEntry(timestamp, 5.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 1);
            openFirstCardAndDelete(R.string.action_delete);
            waitUntil("empty state shown", () -> isRecordsEmptyDisplayed(scenario));
            waitForView(withText(R.string.records_empty_title));
            waitForView(withText(R.string.record_deleted));
            waitForView(withText(R.string.action_undo));
            onView(withText(R.string.action_undo)).perform(click());
            waitRecordsCount(scenario, 1);
            assertDisplayedId(R.id.fieldsButton);
            assertDisplayedId(R.id.addButton);
            waitCardText(scenario, 0, R.id.recordSugar, "5");
        }
        EntryRecord restored = repo().getEntry(id);
        assertNotNull(restored);
        assertEquals(5.0, restored.sugar, 0.0001);
    }

    @Test
    @QaCase("QA-RECORDS-11")
    public void qa_records_11_goToDiaryAndBackClearsUndoSnackbar() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, null);
        try (ActivityScenario<ru.sugardiary.app.MainActivity> main = launchMainWithRussian()) {
            clickId(R.id.navRecords);
            waitForView(withId(R.id.recordsList));
            // Use Espresso-visible card to open/delete.
            waitForView(withText("5"));
            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            waitForView(withId(R.id.deleteButton));
            clickId(R.id.deleteButton);
            waitForView(withText(R.string.delete_confirm_title));
            onView(withText(R.string.action_delete)).perform(click());
            waitForView(withText(R.string.record_deleted));
            clickId(R.id.backButton);
            waitForView(withId(R.id.quickSugar));
            clickId(R.id.navRecords);
            waitForView(withText(R.string.records_empty_title));
            onView(withText(R.string.action_undo)).check(doesNotExist());
        }
        assertNull(repo().getEntry(id));
    }

    @Test
    @QaCase("QA-RECORDS-12")
    public void qa_records_12_themeChangeKeepsSnackbarAndUndo() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 1);
            openFirstCardAndDelete(R.string.action_delete);
            waitForView(withText(R.string.record_deleted));
            useNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES);
            waitForView(withText(R.string.record_deleted));
            waitForView(withText(R.string.action_undo));
            onView(withText(R.string.action_undo)).perform(click());
            waitRecordsCount(scenario, 1);
        }
        assertNotNull(repo().getEntry(id));
    }

    @Test
    @QaCase("QA-RECORDS-13")
    public void qa_records_13_twoLineCommentNoEllipsisAndTapOpensEdit() {
        String comment = "Этот комментарий занимает ровно две строки и не обрезается";
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, comment);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 1);
            waitForView(withText(comment));
            instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                assertNotNull(holder);
                TextView commentView = holder.itemView.findViewById(R.id.recordComment);
                assertNotNull(commentView.getLayout());
                assertEquals(2, commentView.getLayout().getLineCount());
                assertEquals(0, commentView.getLayout().getEllipsisCount(
                        commentView.getLayout().getLineCount() - 1));
                assertEquals(View.GONE,
                        holder.itemView.findViewById(R.id.commentCollapse).getVisibility());
            });
            onView(withId(R.id.recordComment)).perform(click());
            waitForView(withId(R.id.deleteButton));
            assertDisplayedId(R.id.deleteButton);
        }
        assertNotNull(repo().getEntry(id));
    }

    @Test
    @QaCase("QA-RECORDS-14")
    public void qa_records_14_longCommentExpandTextTapCollapseAndHeaderOpensForm() {
        String comment = "Очень длинный комментарий для проверки сворачивания и "
                + "разворачивания текста в списке записей. "
                + "Он должен занимать больше двух строк и показывать кнопку свернуть.";
        insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, comment);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 1);
            waitForView(withText(comment));
            instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                assertNotNull(holder);
                TextView commentView = holder.itemView.findViewById(R.id.recordComment);
                assertEquals(2, commentView.getMaxLines());
                assertEquals(View.GONE,
                        holder.itemView.findViewById(R.id.commentCollapse).getVisibility());
            });

            clickId(R.id.commentRow);
            waitForView(withId(R.id.commentCollapse));
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                TextView commentView = holder.itemView.findViewById(R.id.recordComment);
                assertEquals(Integer.MAX_VALUE, commentView.getMaxLines());
            });

            clickId(R.id.recordComment);
            assertDisplayedId(R.id.titleText);
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                TextView commentView = holder.itemView.findViewById(R.id.recordComment);
                assertEquals(Integer.MAX_VALUE, commentView.getMaxLines());
            });

            clickId(R.id.commentCollapse);
            waitForViewGone(withId(R.id.commentCollapse), TIMEOUT_MS);
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                TextView commentView = holder.itemView.findViewById(R.id.recordComment);
                assertEquals(2, commentView.getMaxLines());
            });

            clickId(R.id.recordTime);
            waitForView(withId(R.id.deleteButton));
        }
    }

    @Test
    @QaCase("QA-RECORDS-15")
    public void qa_records_15_sugarTilesAndWhitespaceCommentHasNoCommentRow() {
        long now = System.currentTimeMillis();
        insertEntry(now, 0.5, null, null, null, "   ");
        insertEntry(now - 60_000L, 35.0, null, null, null, "");
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 2);
            waitCardText(scenario, 0, R.id.recordSugar, "0,5");
            waitCardText(scenario, 1, R.id.recordSugar, "35");
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                for (int i = 0; i < 2; i++) {
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(i);
                    assertNotNull(holder);
                    assertEquals(View.GONE,
                            holder.itemView.findViewById(R.id.commentRow).getVisibility());
                    assertEquals(View.GONE,
                            holder.itemView.findViewById(R.id.commentDivider).getVisibility());
                }
            });
        }
    }

    @Test
    @QaCase("QA-RECORDS-16")
    public void qa_records_16_onlyCommentFieldEnabledHidesChipsAndKeepsTap() {
        long now = System.currentTimeMillis();
        insertEntry(now, 5.0, null, null, null, null);
        insertEntry(now - 60_000L, null, null, null, null, "Комментарий");
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 2);
            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchSugar));
            clickId(R.id.switchSugar);
            clickId(R.id.switchFood);
            clickId(R.id.switchInsulinShort);
            clickId(R.id.switchInsulinLong);
            instrumentation().waitForIdleSync();
            pressBack();
            waitForViewGone(withId(R.id.fieldsPopoverLayer), TIMEOUT_MS);
            waitUntil("fields persisted", () -> {
                boolean[] fields = repo().getRecordsListFields();
                return !fields[0] && !fields[1] && !fields[2] && !fields[3] && fields[4];
            });
            waitUntil("fields applied", () -> {
                final boolean[] ok = {false};
                scenario.onActivity(activity -> {
                    RecyclerView list = activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    if (holder != null) {
                        ok[0] = holder.itemView.findViewById(R.id.chipsRow).getVisibility()
                                == View.GONE
                                && holder.itemView.findViewById(R.id.commentRow).getVisibility()
                                == View.GONE
                                && holder.itemView.findViewById(R.id.recordTime).getVisibility()
                                == View.VISIBLE;
                    }
                });
                return ok[0];
            });
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder commentHolder =
                        list.findViewHolderForAdapterPosition(1);
                assertNotNull(commentHolder);
                assertEquals(View.VISIBLE,
                        commentHolder.itemView.findViewById(R.id.commentRow).getVisibility());
                assertEquals("Комментарий", ((TextView) commentHolder.itemView
                        .findViewById(R.id.recordComment)).getText().toString());
            });
            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            waitForView(withId(R.id.deleteButton));
            clickId(R.id.closeButton);
            waitForView(withId(R.id.recordsList));
        }
        // Selection persists after reopening.
        try (ActivityScenario<RecordsActivity> reopened = launchRecords("ru")) {
            waitRecordsCount(reopened, 2);
            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchSugar));
            onView(withId(R.id.switchSugar)).check(matches(
                    org.hamcrest.Matchers.not(
                            androidx.test.espresso.matcher.ViewMatchers.isChecked())));
            onView(withId(R.id.switchComment)).check(matches(
                    androidx.test.espresso.matcher.ViewMatchers.isChecked()));
        }
    }

    @Test
    @org.junit.Ignore("BUG QA-RECORDS-17: after re-enabling Comment the previously expanded "
            + "comment stays expanded; expected collapsed to 2 lines. See docs/qa/autotests.md.")
    @QaCase("QA-RECORDS-17")
    public void qa_records_17_disableCommentWhileExpandedThenEnableCollapses() {
        String comment = "Очень длинный комментарий для проверки сворачивания и "
                + "разворачивания текста в списке записей. "
                + "Он должен занимать больше двух строк и показывать кнопку свернуть.";
        insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, comment);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 1);
            waitForView(withText(comment));
            clickId(R.id.commentRow);
            waitForView(withId(R.id.commentCollapse));

            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchComment));
            clickId(R.id.switchComment);
            pressBack();
            waitForViewGone(withId(R.id.fieldsPopoverLayer), TIMEOUT_MS);
            waitUntil("comment row hidden", () -> {
                final boolean[] gone = {false};
                scenario.onActivity(activity -> {
                    RecyclerView list = activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    if (holder != null) {
                        gone[0] = holder.itemView.findViewById(R.id.commentRow).getVisibility()
                                == View.GONE
                                && holder.itemView.findViewById(R.id.commentCollapse)
                                .getVisibility() == View.GONE;
                    }
                });
                return gone[0];
            });

            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchComment));
            clickId(R.id.switchComment);
            pressBack();
            waitForViewGone(withId(R.id.fieldsPopoverLayer), TIMEOUT_MS);
            waitUntil("comment row visible collapsed", () -> {
                final boolean[] ok = {false};
                scenario.onActivity(activity -> {
                    RecyclerView list = activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    if (holder != null) {
                        TextView commentView = holder.itemView.findViewById(R.id.recordComment);
                        ok[0] = holder.itemView.findViewById(R.id.commentRow).getVisibility()
                                == View.VISIBLE
                                && commentView.getMaxLines() == 2
                                && holder.itemView.findViewById(R.id.commentCollapse)
                                .getVisibility() == View.GONE;
                    }
                });
                return ok[0];
            });
        }
    }

    @Test
    @QaCase("QA-RECORDS-18")
    public void qa_records_18_changeTimeZoneRecalculatesHeadersKeepsOrder() {
        long ts1 = Instant.parse("2024-01-01T22:30:00Z").toEpochMilli();
        long ts2 = Instant.parse("2024-01-01T20:00:00Z").toEpochMilli();
        long id1 = insertEntry(ts1, 5.0, null, null, null, null);
        long id2 = insertEntry(ts2, 6.0, null, null, null, null);
        try (ActivityScenario<ru.sugardiary.app.MainActivity> main = launchMainWithRussian()) {
            clickId(R.id.navRecords);
            waitForView(withId(R.id.recordsList));
            waitForView(withText("02.01 · 01:30"));
            waitForView(withText("01.01 · 23:00"));
            clickId(R.id.backButton);
            waitForView(withId(R.id.quickSugar));
            clickId(R.id.navSettings);
            waitForView(withId(R.id.timeZoneCard));
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            onView(withId(R.id.searchInput)).perform(replaceText("New York"), closeSoftKeyboard());
            waitForView(withText(R.string.tz_city_new_york));
            onView(withText(R.string.tz_city_new_york)).perform(click());
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
            assertEquals("America/New_York", repo().getTimeZoneId());
            clickId(R.id.backButton);
            waitForView(withId(R.id.quickSugar));
            clickId(R.id.navRecords);
            waitForView(withString("01.01 · 17:30"));
            waitForView(withString("01.01 · 15:00"));
        }
        EntryRecord e1 = repo().getEntry(id1);
        EntryRecord e2 = repo().getEntry(id2);
        assertNotNull(e1);
        assertNotNull(e2);
        assertEquals(ts1, e1.timestamp);
        assertEquals(ts2, e2.timestamp);
    }

    private static org.hamcrest.Matcher<View> withString(String text) {
        return withText(text);
    }
}
