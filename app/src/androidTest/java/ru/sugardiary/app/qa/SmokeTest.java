package ru.sugardiary.app.qa;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isChecked;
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

import android.content.res.Configuration;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.Lifecycle;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import ru.sugardiary.app.DiaryRepository;
import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.LanguageActivity;
import ru.sugardiary.app.MainActivity;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.RecordsAdapter;
import ru.sugardiary.app.SettingsActivity;

@RunWith(AndroidJUnit4.class)
public class SmokeTest extends QaTestBase {

    private void setField(int id, String value) {
        onView(withId(id)).perform(scrollTo(), replaceText(value), closeSoftKeyboard());
    }

    private void waitClosed(ActivityScenario<?> scenario) {
        waitUntil("activity closed", () -> scenario.getState() == Lifecycle.State.DESTROYED);
    }

    private int recordsCount(ActivityScenario<?> scenario) {
        final int[] result = {-1};
        scenario.onActivity(activity -> {
            RecyclerView list = activity.findViewById(R.id.recordsList);
            result[0] = list.getAdapter() == null ? -1 : list.getAdapter().getItemCount();
        });
        return result[0];
    }

    private void waitRecordsCount(ActivityScenario<?> scenario, int expected) {
        waitUntil("records count " + expected, () -> recordsCount(scenario) == expected);
    }

    @Test
    @QaCase("QA-SMOKE-01")
    public void qa_smoke_01_firstLaunchLanguageChoiceAndBack() {
        ActivityScenario<MainActivity> first = launch(MainActivity.class);
        waitForView(withId(R.id.buttonRussian));
        assertDisplayedId(R.id.buttonEnglish);

        onView(withId(R.id.buttonRussian)).perform(click());
        waitForView(withId(R.id.quickSugar));
        assertEquals("ru", currentLanguage());
        assertDisplayedId(R.id.titleText);

        // System Back closes the app, then main screen still opens in Russian.
        pressBack();
        ActivityScenario<MainActivity> reopened = launch(MainActivity.class);
        waitForView(withId(R.id.quickSugar));
        reopened.onActivity(activity -> assertEquals("ru",
                activity.getResources().getConfiguration().getLocales().get(0)
                        .getLanguage()));

        ActivityScenario<LanguageActivity> second = launch(LanguageActivity.class);
        waitForView(withId(R.id.buttonEnglish));
        assertDisplayedId(R.id.buttonRussian);
        onView(withId(R.id.buttonEnglish)).perform(click());
        waitForView(withId(R.id.quickSugar));
        assertEquals("en", currentLanguage());
        assertDisplayedId(R.id.titleText);
        reopened.close();
        first.close();
        second.close();
    }

    @Test
    @QaCase("QA-SMOKE-02")
    public void qa_smoke_02_mainCardsNavigationAndPortraitOrientation() {
        prepareLanguage("ru");
        try (ActivityScenario<MainActivity> scenario = launch(MainActivity.class)) {
            assertDisplayedId(R.id.quickSugar);
            assertDisplayedId(R.id.quickFood);
            assertDisplayedId(R.id.quickInsulin);
            assertDisplayedId(R.id.quickComment);
            assertDisplayedId(R.id.navDiary);
            assertDisplayedId(R.id.navRecords);
            assertDisplayedId(R.id.navSettings);

            scenario.onActivity(activity -> {
                android.view.ViewGroup stack = activity.findViewById(R.id.quickStack);
                int sugar = stack.indexOfChild(activity.findViewById(R.id.quickSugar));
                int food = stack.indexOfChild(activity.findViewById(R.id.quickFood));
                int insulin = stack.indexOfChild(activity.findViewById(R.id.quickInsulin));
                int comment = stack.indexOfChild(activity.findViewById(R.id.quickComment));
                assertTrue("cards order", sugar < food && food < insulin && insulin < comment);
                android.view.ViewGroup nav = activity.findViewById(R.id.bottomNav);
                android.view.ViewGroup items = (android.view.ViewGroup) nav.getChildAt(1);
                assertEquals(3, items.getChildCount());
                assertEquals(R.id.navDiary, items.getChildAt(0).getId());
                assertEquals(R.id.navRecords, items.getChildAt(1).getId());
                assertEquals(R.id.navSettings, items.getChildAt(2).getId());
                assertEquals(Configuration.ORIENTATION_PORTRAIT,
                        activity.getResources().getConfiguration().orientation);
            });

            rotateLandscape();
            instrumentation().waitForIdleSync();
            scenario.onActivity(activity -> assertEquals(
                    Configuration.ORIENTATION_PORTRAIT,
                    activity.getResources().getConfiguration().orientation));
        }
    }

    @Test
    @QaCase("QA-SMOKE-03")
    public void qa_smoke_03_quickCardsSheetAndEmptySaveDisabled() {
        prepareLanguage("ru");
        try (ActivityScenario<MainActivity> main = launch(MainActivity.class)) {
            int[] cards = {R.id.quickSugar, R.id.quickFood, R.id.quickInsulin,
                    R.id.quickComment};
            int[] blocks = {R.id.sugarBlock, R.id.foodBlock, R.id.insulinBlock,
                    R.id.commentBlock};
            for (int i = 0; i < cards.length; i++) {
                clickId(cards[i]);
                waitForView(withId(blocks[i]));
                assertDisplayedId(blocks[i]);
                clickId(R.id.closeButton);
                waitForView(withId(R.id.quickSugar));
            }

            clickId(R.id.quickSugar);
            waitForView(withId(R.id.sugarBlock));
            clickId(R.id.addIndicatorButton);
            waitForView(withId(R.id.optFood));
            assertDisplayedId(R.id.optInsulin);
            assertDisplayedId(R.id.optComment);
            pressBack();
            waitForViewGone(withId(R.id.optFood), TIMEOUT_MS);

            clickId(R.id.addAllButton);
            scenarioBlocks();
            onView(withId(R.id.saveButton)).check(matches(not(isEnabled())));
        }
    }

    private void scenarioBlocks() {
        for (int id : new int[]{R.id.sugarBlock, R.id.foodBlock, R.id.insulinBlock,
                R.id.commentBlock}) {
            onView(withId(id)).check(matches(
                    androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility(
                            androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE)));
        }
    }

    @Test
    @QaCase("QA-SMOKE-04")
    public void qa_smoke_04_validationRangesAndLocaleNumberFormats() {
        try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            clickId(R.id.addAllButton);
            setField(R.id.sugarInput, "0,4");
            setField(R.id.carbsInput, "1001");
            setField(R.id.insulinShortInput, "101");
            setField(R.id.insulinLongInput, "0");
            clickId(R.id.saveButton);
            scenario.onActivity(activity -> {
                assertErrorContains(activity, R.id.sugarInputLayout,
                        "Допустимо 0,5–35");
                assertErrorContains(activity, R.id.carbsInputLayout,
                        "Допустимо 1–1000, целое число");
                assertErrorContains(activity, R.id.insulinShortLayout,
                        "Допустимо 1–100, целое число");
                assertErrorContains(activity, R.id.insulinLongLayout,
                        "Допустимо 1–100, целое число");
            });
        }
        assertEquals(0, repo().getAllEntries().size());

        try (ActivityScenario<EntryActivity> english = launchNewEntry("en", EntryActivity.BLOCK_SUGAR)) {
            onView(withId(R.id.sugarInput)).perform(replaceText("40"), closeSoftKeyboard());
            instrumentation().waitForIdleSync();
            clickId(R.id.saveButton);
            english.onActivity(activity -> assertErrorContains(activity,
                    R.id.sugarInputLayout, "Valid range 0.5–35"));
        }

        try (ActivityScenario<EntryActivity> valid = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
            clickId(R.id.addAllButton);
            setField(R.id.sugarInput, "0,5");
            setField(R.id.carbsInput, "1000");
            setField(R.id.insulinShortInput, "100");
            setField(R.id.insulinLongInput, "1");
            clickId(R.id.saveButton);
            waitClosed(valid);
        }
        List<EntryRecord> entries = repo().getAllEntries();
        assertEquals(1, entries.size());
        EntryRecord entry = entries.get(0);
        assertEquals(0.5, entry.sugar, 0.0001);
        assertEquals(1000.0, entry.foodCarbs, 0.0001);
        assertEquals(100.0, entry.insulinShort, 0.0001);
        assertEquals(1.0, entry.insulinLong, 0.0001);
    }

    private static void assertErrorContains(android.app.Activity activity, int layoutId,
                                            String expected) {
        TextInputLayout layout = activity.findViewById(layoutId);
        assertNotNull(layout.getError());
        assertTrue(layout.getError().toString().contains(expected));
    }

    @Test
    @QaCase("QA-SMOKE-05")
    public void qa_smoke_05_recordsEmptyOrderPaginationAndFieldsPopover() {
        try (ActivityScenario<RecordsActivity> empty = launchRecords("ru")) {
            waitForView(withText(R.string.records_empty_title));
            assertDisplayedId(R.id.emptyAddButton);
        }

        long now = System.currentTimeMillis();
        insertEntry(now, 5.0, null, null, null, null);
        insertEntry(now - 60_000L, 6.0, null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 2);
            waitUntil("order newest first", () -> {
                final boolean[] ok = {false};
                scenario.onActivity(activity -> {
                    RecyclerView list = activity.findViewById(R.id.recordsList);
                    RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                    if (holder != null) {
                        ok[0] = "5".equals(((TextView) holder.itemView
                                .findViewById(R.id.recordSugar)).getText().toString());
                    }
                });
                return ok[0];
            });
            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchSugar));
            clickId(R.id.switchSugar);
            clickId(R.id.switchFood);
            clickId(R.id.switchInsulinShort);
            clickId(R.id.switchInsulinLong);
            waitUntil("four fields disabled", () -> {
                boolean[] f = repo().getRecordsListFields();
                return !f[0] && !f[1] && !f[2] && !f[3] && f[4];
            });
            clickId(R.id.switchComment);
            instrumentation().waitForIdleSync();
            onView(withId(R.id.switchComment)).check(matches(isChecked()));
            pressBack();
            waitForViewGone(withId(R.id.fieldsPopoverLayer), TIMEOUT_MS);
        }
        try (ActivityScenario<RecordsActivity> reopened = launchRecords("ru")) {
            waitRecordsCount(reopened, 2);
            clickId(R.id.fieldsButton);
            waitForView(withId(R.id.switchComment));
            onView(withId(R.id.switchComment)).check(matches(isChecked()));
            onView(withId(R.id.switchSugar)).check(matches(not(isChecked())));
        }

        // Add 49 more records for pagination (total 51).
        long base = now - 10_000_000L;
        for (int i = 0; i < 49; i++) {
            insertEntry(base + i * 1000L, 1.0 + (i % 30), null, null, null, null);
        }
        try (ActivityScenario<RecordsActivity> paginated = launchRecords("ru")) {
            waitRecordsCount(paginated, 50);
            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.scrollToPosition(47));
            onView(withId(R.id.recordsList)).perform(
                    androidx.test.espresso.action.ViewActions.swipeUp());
            waitRecordsCount(paginated, 51);
        }
    }

    @Test
    @QaCase("QA-SMOKE-06")
    public void qa_smoke_06_longCommentCollapsedExpandsAndCollapses() {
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
                assertEquals(View.VISIBLE,
                        holder.itemView.findViewById(R.id.commentDivider).getVisibility());
                assertEquals(View.GONE,
                        holder.itemView.findViewById(R.id.commentCollapse).getVisibility());
            });
            clickId(R.id.commentRow);
            waitForView(withId(R.id.commentCollapse));
            assertDisplayedText(R.string.comment_collapse);
            clickId(R.id.commentCollapse);
            waitForViewGone(withId(R.id.commentCollapse), TIMEOUT_MS);
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.recordsList);
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(0);
                assertEquals(2, ((TextView) holder.itemView
                        .findViewById(R.id.recordComment)).getMaxLines());
            });
        }
    }

    @Test
    @QaCase("QA-SMOKE-07")
    public void qa_smoke_07_editTimeRemoveIndicatorDiscardDialogAndSettingSync() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8, 40.0,
                null, null, null);
        try (ActivityScenario<EntryActivity> scenario = launchEditEntry("ru", id)) {
            String time = activityText(scenario, R.id.timeInput);
            assertTrue("dd.MM · HH:mm format: " + time,
                    time.matches("\\d{2}\\.\\d{2} · \\d{2}:\\d{2}"));
            onView(withId(R.id.foodRemoveButton)).perform(scrollTo(), click());
            scenario.onActivity(activity -> assertEquals(View.VISIBLE,
                    activity.findViewById(R.id.foodRemovedRow).getVisibility()));
            onView(allOf(withText(R.string.indicator_removed), isDisplayed()))
                    .check(matches(isDisplayed()));
            onView(allOf(withText(R.string.restore_indicator), isDisplayed()))
                    .check(matches(isDisplayed()));

            clickId(R.id.closeButton);
            waitForView(withText(R.string.discard_confirm_title));
            onView(withId(R.id.dontAskAgainCheckBox)).perform(click());
            onView(withText(R.string.action_discard)).perform(click());
            waitClosed(scenario);
        }
        assertTrue(repo().isSkipDiscardConfirmation());
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            settings.onActivity(activity -> assertFalse(
                    ((android.widget.CompoundButton) activity.findViewById(
                            R.id.discardConfirmSwitch)).isChecked()));
        }
    }

    @Test
    @QaCase("QA-SMOKE-08")
    public void qa_smoke_08_deleteUpdateUndoAndNoUndoAfterRestart() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0,
                null, null, null, null);
        try (ActivityScenario<RecordsActivity> scenario = launchRecords("ru")) {
            waitRecordsCount(scenario, 1);
            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            waitForView(withId(R.id.deleteButton));
            clickId(R.id.deleteButton);
            waitForView(withText(R.string.delete_confirm_title));
            onView(withText(R.string.action_delete)).perform(click());
            waitForView(withText(R.string.record_deleted));
            waitForView(withText(R.string.action_undo));
            onView(withText(R.string.action_undo)).perform(click());
            waitRecordsCount(scenario, 1);
            assertNotNull(repo().getEntry(id));

            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            waitForView(withId(R.id.sugarInput));
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("9"),
                    closeSoftKeyboard());
            onView(withId(R.id.saveButton)).perform(click());
            waitForView(withText(R.string.record_updated));
            waitForView(withText(R.string.action_undo));
            onView(withText(R.string.action_undo)).perform(click());
            waitUntil("updated value reverted", () -> {
                EntryRecord record = repo().getEntry(id);
                return record != null && Math.abs(record.sugar - 5.0) < 0.0001;
            });

            // Delete again and simulate an immediate restart.
            onView(withId(R.id.recordsList))
                    .perform(RecyclerViewActions.actionOnItemAtPosition(0, click()));
            waitForView(withId(R.id.deleteButton));
            clickId(R.id.deleteButton);
            waitForView(withText(R.string.delete_confirm_title));
            onView(withText(R.string.action_delete)).perform(click());
            waitForView(withText(R.string.record_deleted));
            assertNull(repo().getEntry(id));
        }
        try (ActivityScenario<RecordsActivity> restarted = launchRecords("ru")) {
            waitForView(withText(R.string.records_empty_title));
            onView(withText(R.string.action_undo)).check(doesNotExist());
        }
        assertNull(repo().getEntry(id));
    }

    @Test
    @QaCase("QA-SMOKE-09")
    public void qa_smoke_09_settingsLanguageZoneExportAndVersion() {
        deleteBackupFiles();
        try {
            try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
                clickId(R.id.languageCard);
                waitForView(withId(R.id.rowEnglish));
                clickId(R.id.rowEnglish);
                waitUntil("English applied without leaving Settings",
                        () -> "English".equals(activityText(settings, R.id.languageValue)));
                assertEquals("Settings", activityText(settings, R.id.titleText));

                clickId(R.id.timeZoneCard);
                waitForView(withId(R.id.searchInput));
                onView(withId(R.id.searchInput)).perform(replaceText("Berlin"),
                        closeSoftKeyboard());
                waitForView(allOf(withId(R.id.cityName),
                        withText(R.string.tz_city_berlin), isDisplayed()));
                onView(allOf(withId(R.id.cityName),
                        withText(R.string.tz_city_berlin), isDisplayed())).perform(click());
                waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
                assertEquals("Europe/Berlin", repo().getTimeZoneId());

                clickId(R.id.timeZoneCard);
                waitForView(withId(R.id.searchInput));
                onView(withId(R.id.searchInput)).perform(replaceText("Delhi"),
                        closeSoftKeyboard());
                waitForView(allOf(withId(R.id.cityName),
                        withText(R.string.tz_city_delhi), isDisplayed()));
                clickId(R.id.cancelButton);
                waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
                assertEquals("Europe/Berlin", repo().getTimeZoneId());

                onView(withId(R.id.downloadCard)).perform(scrollTo(), click());
                waitForView(withText(org.hamcrest.Matchers.containsString("Backup saved:")));
                waitUntil("backup file in Downloads", () -> !downloadBackupNames().isEmpty());
                String expectedVersion = appContext().getString(R.string.version_label, "0.0.1");
                onView(withId(R.id.aboutCard)).perform(scrollTo());
                assertEquals(expectedVersion, activityText(settings, R.id.versionValue));
            }
        } finally {
            deleteBackupFiles();
        }
    }

    @Test
    @QaCase("QA-SMOKE-10")
    public void qa_smoke_10_darkLightScreensAndPersistenceAfterRestart() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8, 40.0,
                null, null, null);
        repo().setTimeZoneId("Europe/Berlin");
        useNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        try (ActivityScenario<MainActivity> main = launchMainWithRussian()) {
            assertDisplayedId(R.id.quickSugar);
            clickId(R.id.navRecords);
            waitForView(withId(R.id.recordsList));
            waitForView(withText("6,8"));
            clickId(R.id.backButton);
            waitForView(withId(R.id.quickSugar));
            clickId(R.id.navSettings);
            waitForView(withId(R.id.languageCard));
            waitForView(withId(R.id.timeZoneCard));
            clickId(R.id.backButton);
            waitForView(withId(R.id.quickSugar));
            clickId(R.id.quickSugar);
            waitForView(withId(R.id.sugarBlock));
            clickId(R.id.closeButton);
            waitForView(withId(R.id.quickSugar));
        }
        useNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            waitForView(withId(R.id.timeZoneCard));
            assertEquals("Europe/Berlin", activityText(settings, R.id.timeZoneValue));
            assertEquals("Русский", activityText(settings, R.id.languageValue));
        }
        EntryRecord record = repo().getEntry(id);
        assertNotNull(record);
        assertEquals(6.8, record.sugar, 0.0001);
    }
}
