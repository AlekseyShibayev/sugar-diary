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

import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.contrib.RecyclerViewActions;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import ru.sugardiary.app.DiaryRepository;
import ru.sugardiary.app.EntryActivity;
import ru.sugardiary.app.EntryRecord;
import ru.sugardiary.app.R;
import ru.sugardiary.app.RecordsActivity;
import ru.sugardiary.app.ReportBug;
import ru.sugardiary.app.SettingsActivity;
import ru.sugardiary.app.TimeZoneCatalog;

@RunWith(AndroidJUnit4.class)
public class SettingsTest extends QaTestBase {

    private void waitForLanguageValue(ActivityScenario<SettingsActivity> scenario,
                                      String expected) {
        waitUntil("settings language value " + expected,
                () -> expected.equals(activityText(scenario, R.id.languageValue)));
    }

    private List<TimeZoneCatalog.Option> options() {
        return TimeZoneCatalog.sortedOptions(appContext());
    }

    private static org.hamcrest.Matcher<View> city(int textRes) {
        return org.hamcrest.Matchers.allOf(withId(R.id.cityName), withText(textRes),
                isDisplayed());
    }

    private String viewTextById(int id) {
        final String[] holder = {null};
        onView(withId(id)).check((view, e) -> {
            if (e != null) {
                throw e;
            }
            if (view instanceof TextView) {
                holder[0] = ((TextView) view).getText().toString();
            }
        });
        return holder[0];
    }

    private void checkTimeZoneList(java.util.function.Consumer<RecyclerView> consumer) {
        onView(withId(R.id.timeZoneList)).check((view, e) -> {
            if (e != null) {
                throw e;
            }
            consumer.accept((RecyclerView) view);
        });
    }

    @Test
    @QaCase("QA-SET-01")
    public void qa_set_01_switchRuToEnUpdatesSettingsSheetDialogAndSnackbar() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 6.8, null, null, null, null);
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            clickId(R.id.languageCard);
            waitForView(withId(R.id.rowEnglish));
            clickId(R.id.rowEnglish);
            waitForLanguageValue(scenario, "English");
            waitForView(withId(R.id.titleText));
            onView(withText("Settings")).check(matches(isDisplayed()));
            assertEquals("Settings", activityText(scenario, R.id.titleText));
            waitForView(withText("Language changed: English"), 3000);
            scenario.onActivity(activity -> {
                assertEquals("Interface language: English",
                        activity.findViewById(R.id.languageCard).getContentDescription()
                                .toString());
            });

            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            onView(withText("Choose time zone")).check(matches(isDisplayed()));
            onView(withText("Records are shown in the selected time zone"))
                    .check(matches(isDisplayed()));
            onView(withText("Cancel")).check(matches(isDisplayed()));
            clickId(R.id.cancelButton);
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
        }

        // Discard confirmation dialog in English.
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("en", id)) {
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("7,1"),
                    closeSoftKeyboard());
            pressBack();
            waitForView(withText("Close without saving?"));
            onView(withText("Changes will not be saved.")).check(matches(isDisplayed()));
            onView(withText("Don't save")).check(matches(isDisplayed()));
            onView(withText("Cancel")).check(matches(isDisplayed()));
            onView(withText("Cancel")).perform(click());
            waitForViewGone(withText("Close without saving?"), TIMEOUT_MS);
        }
    }

    @Test
    @QaCase("QA-SET-02")
    public void qa_set_02_sheetStartsAtAlmatyWithoutAutoScrollToMoscow() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.timeZoneList));
            waitForView(withText(R.string.tz_city_almaty));

            List<TimeZoneCatalog.Option> sorted = options();
            int moscowIndex = -1;
            for (int i = 0; i < sorted.size(); i++) {
                if ("Europe/Moscow".equals(sorted.get(i).zoneId)) {
                    moscowIndex = i;
                }
            }
            assertTrue(moscowIndex > 0);
            final int index = moscowIndex;
            checkTimeZoneList(list -> {
                LinearLayoutManager lm = (LinearLayoutManager) list.getLayoutManager();
                assertNotNull(lm);
                assertEquals(0, lm.findFirstVisibleItemPosition());
                assertTrue(list.findViewHolderForAdapterPosition(index) == null);
                RecyclerView.ViewHolder first = list.findViewHolderForAdapterPosition(0);
                assertNotNull(first);
                assertEquals("Алматы",
                        ((TextView) first.itemView.findViewById(R.id.cityName))
                                .getText().toString());
            });

            onView(withId(R.id.timeZoneList))
                    .perform(RecyclerViewActions.scrollToPosition(index));
            waitForView(city(R.string.tz_city_moscow));
            checkTimeZoneList(list -> {
                RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(index);
                assertNotNull(holder);
                assertTrue("row selected", holder.itemView.isSelected());
                RadioButton radio = holder.itemView.findViewById(R.id.radio);
                assertTrue("radio checked", radio.isChecked());
                assertTrue("bold selected city",
                        ((TextView) holder.itemView.findViewById(R.id.cityName))
                                .getTypeface().isBold());
            });
        }
    }

    @Test
    @QaCase("QA-SET-03")
    public void qa_set_03_all40CitiesMax8RowsScrollInsideAndCancel() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.timeZoneList));
            float densityScale = appContext().getResources().getDisplayMetrics().density;
            int maxListHeight = appContext().getResources()
                    .getDimensionPixelSize(R.dimen.time_zone_list_max);
            checkTimeZoneList(list -> {
                assertNotNull(list.getAdapter());
                assertEquals(40, list.getAdapter().getItemCount());
                assertTrue("visible rows <= 8", list.getChildCount() <= 8);
                int minRow = Math.round(48 * densityScale);
                for (int i = 0; i < list.getChildCount(); i++) {
                    assertTrue("row height >= 48dp", list.getChildAt(i).getHeight() >= minRow);
                }
                assertTrue("list fits max height", list.getHeight() <= maxListHeight);
                assertTrue("list can scroll", list.canScrollVertically(1));
            });
            onView(withId(R.id.timeZoneList))
                    .perform(RecyclerViewActions.scrollToPosition(39));
            instrumentation().waitForIdleSync();
            checkTimeZoneList(list -> {
                RecyclerView.ViewHolder last = list.findViewHolderForAdapterPosition(39);
                assertNotNull("last city laid out", last);
                assertTrue(last.itemView.isShown());
            });
            assertDisplayedId(R.id.cancelButton);
            assertDisplayedId(R.id.timeZoneList);
        }
    }

    @Test
    @QaCase("QA-SET-04")
    public void qa_set_04_searchBerlinDelhiAndClearRestoresFullList() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            onView(withId(R.id.searchInput)).perform(replaceText("Europe/Berlin"));
            waitForView(city(R.string.tz_city_berlin));
            assertEquals(1, timeZoneListCount());
            onView(withId(R.id.searchInput)).perform(replaceText("UTC+5:30"));
            waitForView(city(R.string.tz_city_delhi));
            assertEquals(1, timeZoneListCount());
            onView(withId(R.id.searchInput)).perform(replaceText(""), closeSoftKeyboard());
            waitForView(city(R.string.tz_city_almaty));
            assertEquals(40, timeZoneListCount());
            checkTimeZoneList(list -> assertEquals(0,
                    ((LinearLayoutManager) list.getLayoutManager())
                            .findFirstVisibleItemPosition()));
        }
    }

    private int timeZoneListCount() {
        final int[] count = {-1};
        checkTimeZoneList(list -> count[0] = list.getAdapter() == null
                ? -1 : list.getAdapter().getItemCount());
        return count[0];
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

    @Test
    @QaCase("QA-SET-05")
    public void qa_set_05_unknownCityShowsNoResultsAndCancelKeepsZone() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            String before = activityText(scenario, R.id.timeZoneValue);
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            onView(withId(R.id.searchInput)).perform(replaceText("Атлантида"), closeSoftKeyboard());
            waitForView(withText(R.string.time_zone_no_results));
            assertEquals(0, timeZoneListCount());
            clickId(R.id.cancelButton);
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
            assertEquals(before, activityText(scenario, R.id.timeZoneValue));
            assertEquals("Europe/Moscow", repo().getTimeZoneId());
        }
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
        clickId(R.id.cancelButton);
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

    @Test
    @QaCase("QA-SET-07")
    public void qa_set_07_chooseBerlinPersistsAndShowsRecordsInBerlin() {
        long ts = Instant.parse("2024-01-01T22:30:00Z").toEpochMilli();
        insertEntry(ts, 6.8, null, null, null, null);
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            onView(withId(R.id.searchInput)).perform(replaceText("Berlin"), closeSoftKeyboard());
            waitForView(city(R.string.tz_city_berlin));
            onView(city(R.string.tz_city_berlin)).perform(click());
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
            assertEquals("Europe/Berlin", repo().getTimeZoneId());
            assertEquals("Europe/Berlin", activityText(scenario, R.id.timeZoneValue));
            String expectedSubtitle = appContext().getString(R.string.time_zone_value_sub,
                    TimeZoneCatalog.utcOffset("Europe/Berlin"),
                    appContext().getString(R.string.tz_city_berlin));
            assertEquals(expectedSubtitle, activityText(scenario, R.id.timeZoneSubtitle));
        }

        try (ActivityScenario<SettingsActivity> restarted = launchSettings("ru")) {
            assertEquals("Europe/Berlin", activityText(restarted, R.id.timeZoneValue));
            assertTrue(activityText(restarted, R.id.timeZoneSubtitle)
                    .contains("Берлин"));
        }

        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withText("01.01 · 23:30"));
        }
    }

    @Test
    @QaCase("QA-SET-08")
    public void qa_set_08_closeSheetWithBackKeepsZoneAndResetsSearchOnReopen() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            onView(withId(R.id.searchInput)).perform(replaceText("Берлин"), closeSoftKeyboard());
            waitForView(city(R.string.tz_city_berlin));
            onView(withId(R.id.timeZoneList)).perform(RecyclerViewActions.scrollToPosition(0));
            pressBack();
            waitForViewGone(withId(R.id.searchInput), TIMEOUT_MS);
            assertEquals("Europe/Moscow", repo().getTimeZoneId());
            assertEquals("Europe/Moscow", activityText(scenario, R.id.timeZoneValue));

            clickId(R.id.timeZoneCard);
            waitForView(withId(R.id.searchInput));
            assertEquals("", viewTextById(R.id.searchInput));
            assertEquals(40, timeZoneListCount());
            waitForView(city(R.string.tz_city_almaty));
            checkTimeZoneList(list -> assertEquals(0,
                    ((LinearLayoutManager) list.getLayoutManager())
                            .findFirstVisibleItemPosition()));
            assertEquals("Europe/Moscow", repo().getTimeZoneId());
        }
    }

    @Test
    @QaCase("QA-SET-09")
    public void qa_set_09_timeZoneChangesRecalculateDatesAndReturnToMoscow() {
        long ts2330 = ZonedDateTime.of(2024, 1, 10, 23, 30, 0, 0,
                ZoneId.of("Europe/Moscow")).toInstant().toEpochMilli();
        long ts0200 = ZonedDateTime.of(2024, 1, 10, 2, 0, 0, 0,
                ZoneId.of("Europe/Moscow")).toInstant().toEpochMilli();
        insertEntry(ts2330, 5.0, null, null, null, null);
        insertEntry(ts0200, 6.0, null, null, null, null);
        repo().setTimeZoneId("Europe/Moscow");

        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withText("10.01 · 23:30"));
            waitForView(withText("10.01 · 02:00"));
        }

        repo().setTimeZoneId("Asia/Tokyo");
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withText("11.01 · 05:30"));
            waitForView(withText("10.01 · 08:00"));
        }

        repo().setTimeZoneId("America/New_York");
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withText("10.01 · 15:30"));
            waitForView(withText("09.01 · 18:00"));
        }

        repo().setTimeZoneId("Europe/Moscow");
        try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
            waitForView(withText("10.01 · 23:30"));
            waitForView(withText("10.01 · 02:00"));
        }
    }

    @Test
    @QaCase("QA-SET-10")
    public void qa_set_10_deviceTimeZoneChangeDoesNotAffectAppZoneAndNewEntryUsesNow() {
        String originalZone = shell("getprop persist.sys.timezone").trim();
        try {
            repo().setTimeZoneId("Europe/Moscow");
            long oldTimestamp = System.currentTimeMillis() - 3_600_000L;
            long oldId = insertEntry(oldTimestamp, 5.0, null, null, null, null);

            String cmd = "cmd alarm set-timezone America/Los_Angeles";
            shell(cmd);
            waitUntil("device timezone changed", () -> "America/Los_Angeles".equals(
                    java.util.TimeZone.getDefault().getID())
                    || "America/Los_Angeles".equals(shell("getprop persist.sys.timezone").trim()));

            long before = System.currentTimeMillis();
            try (ActivityScenario<EntryActivity> scenario = launchNewEntry("ru", EntryActivity.BLOCK_SUGAR)) {
                onView(withId(R.id.sugarInput)).perform(replaceText("7,7"), closeSoftKeyboard());
                instrumentation().waitForIdleSync();
                clickId(R.id.saveButton);
            }
            long after = System.currentTimeMillis();

            assertEquals("Europe/Moscow", repo().getTimeZoneId());
            EntryRecord oldRecord = repo().getEntry(oldId);
            assertNotNull(oldRecord);
            assertEquals(oldTimestamp, oldRecord.timestamp);
            List<EntryRecord> entries = repo().getAllEntries();
            assertEquals(2, entries.size());
            EntryRecord newest = entries.get(0);
            assertEquals(7.7, newest.sugar, 0.0001);
            assertTrue("new entry timestamp is current moment",
                    newest.timestamp >= before - 1000L && newest.timestamp <= after + 1000L);

            try (ActivityScenario<RecordsActivity> records = launchRecords("ru")) {
                waitForView(withText("7,7"));
                ZonedDateTime expected = Instant.ofEpochMilli(newest.timestamp)
                        .atZone(ZoneId.of("Europe/Moscow"));
                String time = expected.format(DateTimeFormatter.ofPattern("HH:mm"));
                waitForView(withText("Сегодня · " + time));
            }
        } finally {
            shell("cmd alarm set-timezone " + originalZone);
        }
    }

    @Test
    @QaCase("QA-SET-11")
    public void qa_set_11_disableConfirmClosePersistsAndClosesEditWithoutDialog() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0, null, null, null, null);
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            waitForView(withId(R.id.discardConfirmSwitch));
            scenario.onActivity(activity -> {
                android.widget.CompoundButton sw = activity.findViewById(
                        R.id.discardConfirmSwitch);
                assertTrue(sw.isChecked());
            });
            clickId(R.id.discardConfirmRow);
            waitUntil("skip confirmation stored", () -> repo().isSkipDiscardConfirmation());
            scenario.onActivity(activity -> assertFalse(
                    ((android.widget.CompoundButton) activity.findViewById(
                            R.id.discardConfirmSwitch)).isChecked()));
        }
        try (ActivityScenario<SettingsActivity> restarted = launchSettings("ru")) {
            restarted.onActivity(activity -> assertFalse(
                    ((android.widget.CompoundButton) activity.findViewById(
                            R.id.discardConfirmSwitch)).isChecked()));
        }
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("9,1"),
                    closeSoftKeyboard());
            pressBack();
            waitUntil("edit closed without dialog",
                    () -> edit.getState() == androidx.lifecycle.Lifecycle.State.DESTROYED);
        }
        EntryRecord record = repo().getEntry(id);
        assertNotNull(record);
        assertEquals(5.0, record.sugar, 0.0001);
    }

    @Test
    @QaCase("QA-SET-12")
    public void qa_set_12_dontAskFromDialogThenEnableSwitchShowsDialogAgain() {
        long id = insertEntry(System.currentTimeMillis() - 60_000L, 5.0, null, null, null, null);
        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("8,2"),
                    closeSoftKeyboard());
            pressBack();
            waitForView(withText(R.string.discard_confirm_title));
            onView(withId(R.id.dontAskAgainCheckBox)).perform(click());
            onView(withText(R.string.action_discard)).perform(click());
            waitUntil("edit closed", () ->
                    edit.getState() == androidx.lifecycle.Lifecycle.State.DESTROYED);
        }
        assertTrue(repo().isSkipDiscardConfirmation());

        try (ActivityScenario<SettingsActivity> settings = launchSettings("ru")) {
            settings.onActivity(activity -> assertFalse(
                    ((android.widget.CompoundButton) activity.findViewById(
                            R.id.discardConfirmSwitch)).isChecked()));
            clickId(R.id.discardConfirmRow);
            waitUntil("confirmation enabled again",
                    () -> !repo().isSkipDiscardConfirmation());
            settings.onActivity(activity -> assertTrue(
                    ((android.widget.CompoundButton) activity.findViewById(
                            R.id.discardConfirmSwitch)).isChecked()));
        }

        try (ActivityScenario<EntryActivity> edit = launchEditEntry("ru", id)) {
            onView(withId(R.id.sugarInput)).perform(scrollTo(), replaceText("8,3"),
                    closeSoftKeyboard());
            pressBack();
            waitForView(withText(R.string.discard_confirm_title));
            onView(withId(R.id.dontAskAgainCheckBox)).check(matches(not(isChecked())));
            onView(withText(R.string.action_cancel)).perform(click());
            waitForViewGone(withText(R.string.discard_confirm_title), TIMEOUT_MS);
            edit.onActivity(activity -> assertFalse(activity.isFinishing()));
            assertDisplayedId(R.id.titleText);
        }
    }

    @Test
    @QaCase("QA-SET-13")
    public void qa_set_13_exportSavesZipWithTimestampNameAndSecondGetsSuffix() {
        deleteBackupFiles();
        try {
            repo().setTimeZoneId("Europe/Berlin");
            waitUntil("avoid minute boundary", 30_000L, () -> {
                long seconds = (System.currentTimeMillis() / 1000L) % 60L;
                return seconds < 45;
            });
            long before = System.currentTimeMillis();
            try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
                onView(withId(R.id.downloadCard)).perform(scrollTo(), click());
                waitForView(withText(org.hamcrest.Matchers.containsString(
                        "Резервная копия сохранена:")));
                waitUntil("first backup file saved", () -> downloadBackupNames().size() == 1);
                List<String> firstList = downloadBackupNames();
                String firstName = firstList.get(0);
                assertTrue("name pattern: " + firstName, firstName.matches(
                        "\\d{2}\\.\\d{2}\\.\\d{4}_\\d{2}\\.\\d{2}_sugar-diary-backup\\.zip"));
                String stamp = firstName.substring(0,
                        firstName.indexOf("_sugar-diary-backup"));
                LocalDateTime fileTime = LocalDateTime.parse(stamp,
                        DateTimeFormatter.ofPattern("dd.MM.yyyy_HH.mm"));
                ZonedDateTime beforeZoned = Instant.ofEpochMilli(before)
                        .atZone(ZoneId.of("Europe/Berlin"));
                ZonedDateTime fileZoned = fileTime.atZone(ZoneId.of("Europe/Berlin"));
                long diffMinutes = Math.abs(java.time.Duration.between(beforeZoned, fileZoned)
                        .toMinutes());
                assertTrue("file timestamp matches selected Berlin zone", diffMinutes <= 1);
                onView(withText(org.hamcrest.Matchers.containsString(firstName)))
                        .check(matches(isDisplayed()));

                waitForViewGone(withText(org.hamcrest.Matchers.containsString(
                        "Резервная копия сохранена:")), 5000L);
                onView(withId(R.id.downloadCard)).perform(scrollTo(), click());
                waitUntil("second backup file saved", () -> downloadBackupNames().size() == 2);
                onView(withText(org.hamcrest.Matchers.containsString(" (1).zip")))
                        .check(matches(isDisplayed()));
                List<String> names = downloadBackupNames();
                assertTrue("first file expected: " + names, names.contains(firstName));
                String stem = firstName.substring(0, firstName.length() - 4);
                String expectedSecond = stem + " (1).zip";
                assertTrue("second export gets (1): " + names,
                        names.contains(expectedSecond));
                // Both exported ZIPs are non-empty and keep the first intact.
                assertTrue("first zip size", backupSize(firstName) > 0);
                assertTrue("second zip size", backupSize(expectedSecond) > 0);
                assertEquals("PK", backupHeader(expectedSecond, 2));
            }
        } finally {
            deleteBackupFiles();
        }
    }

    @Test
    @QaCase("QA-SET-14")
    public void qa_set_14_aboutVersionLocalOnlyAndLongPressDoesNothing() {
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("ru")) {
            onView(withId(R.id.aboutCard)).perform(scrollTo());
            assertEquals("Версия 0.0.1", activityText(scenario, R.id.versionValue));
            onView(withText(R.string.data_local_only)).check(matches(isDisplayed()));
            onView(withId(R.id.aboutCard)).perform(longClick());
            instrumentation().waitForIdleSync();
            assertDisplayedId(R.id.titleText);
            assertEquals("Настройки", activityText(scenario, R.id.titleText));
        }
        try (ActivityScenario<SettingsActivity> scenario = launchSettings("en")) {
            onView(withId(R.id.aboutCard)).perform(scrollTo());
            assertEquals("Version 0.0.1", activityText(scenario, R.id.versionValue));
            onView(withText(R.string.data_local_only)).check(matches(isDisplayed()));
            onView(withId(R.id.aboutCard)).perform(longClick());
            instrumentation().waitForIdleSync();
            assertEquals("Settings", activityText(scenario, R.id.titleText));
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
        final java.util.concurrent.atomic.AtomicReference<Intent> started = new java.util.concurrent.atomic.AtomicReference<>();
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
        final java.util.concurrent.atomic.AtomicBoolean started = new java.util.concurrent.atomic.AtomicBoolean();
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
}
