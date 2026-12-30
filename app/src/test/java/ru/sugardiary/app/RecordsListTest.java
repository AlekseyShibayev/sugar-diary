package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.TimeZone;

public class RecordsListTest {

    @Test
    public void listFieldsDefaultToAllEnabled() {
        assertThat(DiaryRepository.parseRecordsListFields(null))
                .containsExactly(true, true, true, true, true);
        assertThat(DiaryRepository.parseRecordsListFields(""))
                .containsExactly(true, true, true, true, true);
        assertThat(DiaryRepository.parseRecordsListFields(
                "{\"sugar\":true,\"food_carbs\":false,\"insulin_short\":true,"
                        + "\"insulin_long\":true,\"comment\":false}"))
                .containsExactly(true, false, true, true, false);
    }

    @Test
    public void listFieldsReadLegacyBitStringAsFallback() {
        assertThat(DiaryRepository.parseRecordsListFields("10101"))
                .containsExactly(true, false, true, false, true);
        assertThat(DiaryRepository.parseRecordsListFields("10110"))
                .containsExactly(true, false, true, true, false);
        assertThat(DiaryRepository.serializeRecordsListFields(
                DiaryRepository.parseRecordsListFields("10110")))
                .isEqualTo("{\"sugar\":true,\"food_carbs\":false,"
                        + "\"insulin_short\":true,\"insulin_long\":true,"
                        + "\"comment\":false}");
    }

    @Test
    public void listFieldsRejectInvalidStoredValuesAndAllDisabled() {
        assertThat(DiaryRepository.parseRecordsListFields("1010"))
                .containsExactly(true, true, true, true, true);
        assertThat(DiaryRepository.parseRecordsListFields("1010x"))
                .containsExactly(true, true, true, true, true);
        assertThat(DiaryRepository.parseRecordsListFields("00000"))
                .containsExactly(true, true, true, true, true);
        assertThat(DiaryRepository.parseRecordsListFields(
                "{\"sugar\":false,\"food_carbs\":false,\"insulin_short\":false,"
                        + "\"insulin_long\":false,\"comment\":false}"))
                .containsExactly(true, true, true, true, true);
        assertThat(DiaryRepository.parseRecordsListFields(
                "{\"sugar\":true,\"food_carbs\":false}"))
                .containsExactly(true, true, true, true, true);
    }

    @Test
    public void listFieldsRejectUnknownJsonKeys() {
        assertThat(DiaryRepository.parseRecordsListFields(
                "{\"sugar\":false,\"food_carbs\":false,\"insulin_short\":false,"
                        + "\"insulin_long\":false,\"comment\":true,\"extra\":true}"))
                .containsExactly(true, true, true, true, true);
        assertThat(DiaryRepository.recordsListFieldsJson(
                "{\"sugar\":false,\"food_carbs\":false,\"insulin_short\":false,"
                        + "\"insulin_long\":false,\"comment\":true,\"extra\":true}"))
                .isEqualTo("{\"sugar\":true,\"food_carbs\":true,"
                        + "\"insulin_short\":true,\"insulin_long\":true,"
                        + "\"comment\":true}");
    }

    @Test
    public void listFieldsJsonConvertsLegacyAndPreservesValidJson() {
        assertThat(DiaryRepository.recordsListFieldsJson("10110"))
                .isEqualTo("{\"sugar\":true,\"food_carbs\":false,"
                        + "\"insulin_short\":true,\"insulin_long\":true,"
                        + "\"comment\":false}");
        assertThat(DiaryRepository.recordsListFieldsJson(null))
                .isEqualTo("{\"sugar\":true,\"food_carbs\":true,"
                        + "\"insulin_short\":true,\"insulin_long\":true,"
                        + "\"comment\":true}");
        String valid = "{\"comment\":false,\"sugar\":true,\"food_carbs\":false,"
                + "\"insulin_short\":true,\"insulin_long\":true}";
        assertThat(DiaryRepository.recordsListFieldsJson(valid)).isEqualTo(valid);
        assertThat(DiaryRepository.recordsListFieldsJson("broken"))
                .isEqualTo("{\"sugar\":true,\"food_carbs\":true,"
                        + "\"insulin_short\":true,\"insulin_long\":true,"
                        + "\"comment\":true}");
    }

    @Test
    public void listFieldsSerializeAsJsonAndValidate() {
        assertThat(DiaryRepository.serializeRecordsListFields(
                new boolean[]{true, false, true, true, false}))
                .isEqualTo("{\"sugar\":true,\"food_carbs\":false,"
                        + "\"insulin_short\":true,\"insulin_long\":true,"
                        + "\"comment\":false}");
        assertThatThrownBy(() -> DiaryRepository.serializeRecordsListFields(
                new boolean[]{false, false, false, false, false}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DiaryRepository.serializeRecordsListFields(
                new boolean[]{true, true}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DiaryRepository.serializeRecordsListFields(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void fieldVisibilityFollowsSwitchesAndPresence() {
        boolean[] all = {true, true, true, true, true};
        boolean[] withoutFood = {true, false, true, true, true};
        assertThat(RecordsAdapter.isFieldVisible(all, DiaryRepository.LIST_FIELD_SUGAR, true))
                .isTrue();
        assertThat(RecordsAdapter.isFieldVisible(all, DiaryRepository.LIST_FIELD_SUGAR, false))
                .isFalse();
        assertThat(RecordsAdapter.isFieldVisible(
                withoutFood, DiaryRepository.LIST_FIELD_FOOD, true)).isFalse();
        assertThat(RecordsAdapter.isFieldVisible(
                withoutFood, DiaryRepository.LIST_FIELD_SUGAR, true)).isTrue();
        assertThat(RecordsAdapter.isFieldVisible(all, -1, true)).isFalse();
        assertThat(RecordsAdapter.isFieldVisible(all, DiaryRepository.LIST_FIELD_COUNT, true))
                .isFalse();
        assertThat(RecordsAdapter.isFieldVisible(null, 0, true)).isFalse();
    }

    @Test
    public void longCommentDetectedByLineCountOrEllipsis() {
        assertThat(RecordsAdapter.isLongComment(0, 0)).isFalse();
        assertThat(RecordsAdapter.isLongComment(1, 0)).isFalse();
        assertThat(RecordsAdapter.isLongComment(2, 0)).isFalse();
        assertThat(RecordsAdapter.isLongComment(2, 1)).isTrue();
        assertThat(RecordsAdapter.isLongComment(3, 0)).isTrue();
    }

    @Test
    public void collapseButtonOnlyForExpandedLongComment() {
        assertThat(RecordsAdapter.shouldShowCollapse(true, true)).isTrue();
        assertThat(RecordsAdapter.shouldShowCollapse(true, false)).isFalse();
        assertThat(RecordsAdapter.shouldShowCollapse(false, true)).isFalse();
    }

    @Test
    public void dayLabelKindHandlesTodayYesterdayEarlierAndFuture() {
        TimeZone moscow = TimeZone.getTimeZone("Europe/Moscow");
        LocalDate today = LocalDate.of(2026, 12, 31);

        long todayTimestamp = zonedMillis("Europe/Moscow", 2026, 12, 31, 12, 0);
        long yesterdayTimestamp = zonedMillis("Europe/Moscow", 2026, 12, 30, 23, 59);
        long earlierTimestamp = zonedMillis("Europe/Moscow", 2026, 12, 29, 0, 0);
        long futureTimestamp = zonedMillis("Europe/Moscow", 2027, 1, 1, 0, 0);

        assertThat(RecordsAdapter.dayLabelKind(todayTimestamp, moscow, today))
                .isEqualTo(RecordsAdapter.DayLabelKind.TODAY);
        assertThat(RecordsAdapter.dayLabelKind(yesterdayTimestamp, moscow, today))
                .isEqualTo(RecordsAdapter.DayLabelKind.YESTERDAY);
        assertThat(RecordsAdapter.dayLabelKind(earlierTimestamp, moscow, today))
                .isEqualTo(RecordsAdapter.DayLabelKind.DATE);
        assertThat(RecordsAdapter.dayLabelKind(futureTimestamp, moscow, today))
                .isEqualTo(RecordsAdapter.DayLabelKind.DATE);
    }

    @Test
    public void dayLabelKindHandlesMidnightBoundaries() {
        TimeZone moscow = TimeZone.getTimeZone("Europe/Moscow");
        LocalDate today = LocalDate.of(2026, 12, 31);
        long startOfToday = zonedMillis("Europe/Moscow", 2026, 12, 31, 0, 0);
        long startOfTomorrow = zonedMillis("Europe/Moscow", 2027, 1, 1, 0, 0);

        assertThat(RecordsAdapter.dayLabelKind(startOfToday - 1, moscow, today))
                .isEqualTo(RecordsAdapter.DayLabelKind.YESTERDAY);
        assertThat(RecordsAdapter.dayLabelKind(startOfToday, moscow, today))
                .isEqualTo(RecordsAdapter.DayLabelKind.TODAY);
        assertThat(RecordsAdapter.dayLabelKind(startOfTomorrow - 1, moscow, today))
                .isEqualTo(RecordsAdapter.DayLabelKind.TODAY);
        assertThat(RecordsAdapter.dayLabelKind(startOfTomorrow, moscow, today))
                .isEqualTo(RecordsAdapter.DayLabelKind.DATE);
    }

    @Test
    public void dayLabelKindUsesProvidedZoneAndIgnoresDeviceDefault() {
        TimeZone originalZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
            TimeZone moscow = TimeZone.getTimeZone("Europe/Moscow");
            TimeZone newYork = TimeZone.getTimeZone("America/New_York");
            LocalDate today = LocalDate.of(2026, 12, 31);
            long instant = utcMillis(2026, 12, 30, 21, 0);

            assertThat(RecordsAdapter.dayLabelKind(instant, moscow, today))
                    .isEqualTo(RecordsAdapter.DayLabelKind.TODAY);
            assertThat(RecordsAdapter.dayLabelKind(instant, newYork, today))
                    .isEqualTo(RecordsAdapter.DayLabelKind.YESTERDAY);
        } finally {
            TimeZone.setDefault(originalZone);
        }
    }

    @Test
    public void diffCallbackTracksRecordIdAndContentVersion() {
        TimeZone moscow = TimeZone.getTimeZone("Europe/Moscow");
        boolean[] allFields = {true, true, true, true, true};
        Locale ru = Locale.forLanguageTag("ru-RU");

        EntryRecord base = entry(7L, 1000L, 5.5, "note");
        base.foodCarbs = 30.0;
        base.insulinShort = 4.0;
        base.insulinLong = 12.0;
        RecordRowModel row = new RecordRowModel(base, moscow, allFields, ru);

        RecordRowModel identical = new RecordRowModel(
                base.copy(), TimeZone.getTimeZone("Europe/Moscow"), allFields.clone(),
                Locale.forLanguageTag("ru-RU"));
        assertThat(RecordsAdapter.RECORD_DIFF_CALLBACK.areItemsTheSame(row, identical))
                .isTrue();
        assertThat(RecordsAdapter.RECORD_DIFF_CALLBACK.areContentsTheSame(row, identical))
                .isTrue();

        EntryRecord otherId = base.copy();
        otherId.id = 8L;
        assertThat(RecordsAdapter.RECORD_DIFF_CALLBACK.areItemsTheSame(
                row, new RecordRowModel(otherId, moscow, allFields, ru))).isFalse();

        EntryRecord timestampChanged = base.copy();
        timestampChanged.timestamp = 1001L;
        assertContentChanged(row, timestampChanged, moscow, allFields, ru);
        EntryRecord sugarChanged = base.copy();
        sugarChanged.sugar = 6.0;
        assertContentChanged(row, sugarChanged, moscow, allFields, ru);
        EntryRecord foodChanged = base.copy();
        foodChanged.foodCarbs = 31.0;
        assertContentChanged(row, foodChanged, moscow, allFields, ru);
        EntryRecord shortInsulinChanged = base.copy();
        shortInsulinChanged.insulinShort = 5.0;
        assertContentChanged(row, shortInsulinChanged, moscow, allFields, ru);
        EntryRecord longInsulinChanged = base.copy();
        longInsulinChanged.insulinLong = 13.0;
        assertContentChanged(row, longInsulinChanged, moscow, allFields, ru);
        EntryRecord commentChanged = base.copy();
        commentChanged.comment = "changed";
        assertContentChanged(row, commentChanged, moscow, allFields, ru);

        assertThat(RecordsAdapter.RECORD_DIFF_CALLBACK.areContentsTheSame(
                row, new RecordRowModel(base.copy(),
                        TimeZone.getTimeZone("Asia/Tokyo"), allFields, ru))).isFalse();
        assertThat(RecordsAdapter.RECORD_DIFF_CALLBACK.areContentsTheSame(
                row, new RecordRowModel(base.copy(), moscow,
                        new boolean[]{true, false, true, true, true}, ru))).isFalse();
        assertThat(RecordsAdapter.RECORD_DIFF_CALLBACK.areContentsTheSame(
                row, new RecordRowModel(base.copy(), moscow, allFields, Locale.US)))
                .isFalse();
    }

    @Test
    public void recordRowModelCopiesMutableInputs() {
        TimeZone moscow = TimeZone.getTimeZone("Europe/Moscow");
        boolean[] fields = {true, true, true, true, true};
        EntryRecord record = entry(1L, 500L, 5.5, "note");
        RecordRowModel row = new RecordRowModel(record, moscow, fields, Locale.US);

        record.sugar = 9.9;
        record.comment = "changed";
        fields[0] = false;

        RecordRowModel expected = new RecordRowModel(
                entry(1L, 500L, 5.5, "note"), moscow,
                new boolean[]{true, true, true, true, true}, Locale.US);
        assertThat(row.sameContent(expected)).isTrue();
    }

    @Test
    public void undoDurationIsThreeSecondsAndExpires() {
        assertThat(UndoViewModel.UNDO_DURATION_MS).isEqualTo(3000L);
        long now = 1000L;
        long deadline = UndoViewModel.deadlineFrom(now);
        assertThat(deadline).isEqualTo(4000L);
        assertThat(UndoViewModel.remainingMillis(deadline, now)).isEqualTo(3000L);
        assertThat(UndoViewModel.remainingMillis(deadline, now + 1500L)).isEqualTo(1500L);
        assertThat(UndoViewModel.remainingMillis(deadline, deadline)).isZero();
        assertThat(UndoViewModel.remainingMillis(deadline, deadline + 1L)).isZero();
    }

    @Test
    public void undoActionsAndFingerprint() {
        assertThat(UndoState.isValidAction(UndoState.ACTION_EDITED)).isTrue();
        assertThat(UndoState.isValidAction(UndoState.ACTION_DELETED)).isTrue();
        assertThat(UndoState.isValidAction(null)).isFalse();
        assertThat(UndoState.isValidAction("saved")).isFalse();

        EntryRecord entry = new EntryRecord();
        entry.id = 7;
        entry.timestamp = 123L;
        entry.sugar = 5.5;
        long base = UndoState.fingerprint(entry);
        entry.foodCarbs = 30.0;
        assertThat(UndoState.fingerprint(entry)).isNotEqualTo(base);
    }

    @Test
    public void rememberOriginalCopiesSnapshotDefensively() {
        UndoViewModel viewModel = new UndoViewModel(() -> 1000L);
        EntryRecord original = entry(7L, 123L, 5.5, "before");
        viewModel.rememberOriginal(original);

        original.id = 99L;
        original.timestamp = 999L;
        original.sugar = 9.9;
        original.comment = "after";

        UndoState state = viewModel.completeAction(UndoState.ACTION_EDITED, 42L);
        assertThat(state).isNotNull();
        assertThat(state.entry).isNotSameAs(original);
        assertThat(state.entry.id).isEqualTo(7L);
        assertThat(state.entry.timestamp).isEqualTo(123L);
        assertThat(state.entry.sugar).isEqualTo(5.5);
        assertThat(state.entry.comment).isEqualTo("before");
        assertThat(state.action).isEqualTo(UndoState.ACTION_EDITED);
        assertThat(state.postFingerprint).isEqualTo(42L);
    }

    @Test
    public void undoStateCopiesEntryDefensively() {
        EntryRecord source = entry(5L, 100L, 4.2, "before");
        UndoState state = new UndoState(UndoState.ACTION_EDITED, source, 77L);

        source.id = 6L;
        source.sugar = 1.0;
        source.comment = "after";

        assertThat(state.entry).isNotSameAs(source);
        assertThat(state.entry.id).isEqualTo(5L);
        assertThat(state.entry.sugar).isEqualTo(4.2);
        assertThat(state.entry.comment).isEqualTo("before");
    }

    @Test
    public void completeActionRejectsInvalidActionOrMissingSnapshot() {
        UndoViewModel viewModel = new UndoViewModel(() -> 1000L);
        viewModel.rememberOriginal(entry(7L, 123L, 5.5, "note"));
        assertThat(viewModel.completeAction("saved", 1L)).isNull();
        assertThat(viewModel.getActiveUndo()).isNull();
        assertThat(viewModel.getRemainingMillis()).isZero();
        assertThat(viewModel.completeAction(UndoState.ACTION_DELETED, 1L)).isNull();

        viewModel.rememberOriginal(entry(0L, 123L, 5.5, "note"));
        assertThat(viewModel.completeAction(UndoState.ACTION_EDITED, 1L)).isNull();
        assertThat(viewModel.getActiveUndo()).isNull();

        viewModel.rememberOriginal(null);
        assertThat(viewModel.completeAction(UndoState.ACTION_DELETED, 1L)).isNull();
        assertThat(viewModel.completeAction(UndoState.ACTION_DELETED, 1L)).isNull();
    }

    @Test
    public void completeActionAcceptsValidDeletedAction() {
        UndoViewModel viewModel = new UndoViewModel(() -> 1000L);
        viewModel.rememberOriginal(entry(8L, 123L, null, null));

        UndoState state = viewModel.completeAction(
                UndoState.ACTION_DELETED, UndoState.NO_FINGERPRINT);
        assertThat(state).isNotNull();
        assertThat(state.action).isEqualTo(UndoState.ACTION_DELETED);
        assertThat(state.entry.id).isEqualTo(8L);
        assertThat(state.postFingerprint).isEqualTo(UndoState.NO_FINGERPRINT);
        assertThat(viewModel.getActiveUndo()).isNotNull();
        assertThat(viewModel.getRemainingMillis()).isEqualTo(3000L);
    }

    @Test
    public void takeActiveClearActiveAndClearAllLifecycle() {
        UndoViewModel viewModel = new UndoViewModel(() -> 1000L);

        viewModel.rememberOriginal(entry(7L, 123L, 5.5, "note"));
        assertThat(viewModel.completeAction(
                UndoState.ACTION_DELETED, UndoState.NO_FINGERPRINT)).isNotNull();
        viewModel.clearActive();
        assertThat(viewModel.getActiveUndo()).isNull();
        assertThat(viewModel.getRemainingMillis()).isZero();
        assertThat(viewModel.takeActive()).isNull();

        viewModel.rememberOriginal(entry(8L, 123L, 5.5, "note"));
        UndoState state = viewModel.completeAction(
                UndoState.ACTION_DELETED, UndoState.NO_FINGERPRINT);
        assertThat(state).isNotNull();
        UndoState taken = viewModel.takeActive();
        assertThat(taken).isNotNull();
        assertThat(taken.entry.id).isEqualTo(8L);
        assertThat(viewModel.getActiveUndo()).isNull();
        assertThat(viewModel.getRemainingMillis()).isZero();
        assertThat(viewModel.takeActive()).isNull();

        viewModel.rememberOriginal(entry(9L, 123L, 5.5, "note"));
        viewModel.clearAll();
        assertThat(viewModel.completeAction(UndoState.ACTION_DELETED, 1L)).isNull();

        viewModel.rememberOriginal(entry(10L, 123L, 5.5, "note"));
        assertThat(viewModel.completeAction(UndoState.ACTION_DELETED, 1L)).isNotNull();
        viewModel.clearAll();
        assertThat(viewModel.getActiveUndo()).isNull();
        assertThat(viewModel.getRemainingMillis()).isZero();
    }

    @Test
    public void undoExpiresAfterThreeSecondsWithInjectedClock() {
        long[] now = {1000L};
        UndoViewModel viewModel = new UndoViewModel(() -> now[0]);
        viewModel.rememberOriginal(entry(7L, 123L, 5.5, "note"));
        assertThat(viewModel.completeAction(
                UndoState.ACTION_DELETED, UndoState.NO_FINGERPRINT)).isNotNull();

        assertThat(viewModel.getRemainingMillis()).isEqualTo(3000L);
        now[0] = 2500L;
        assertThat(viewModel.getRemainingMillis()).isEqualTo(1500L);
        now[0] = 3999L;
        assertThat(viewModel.getRemainingMillis()).isEqualTo(1L);
        now[0] = 4000L;
        assertThat(viewModel.getRemainingMillis()).isZero();
        now[0] = 5000L;
        assertThat(viewModel.getRemainingMillis()).isZero();
    }

    @Test
    public void timeOverloadsUseProvidedNowWithoutClock() {
        UndoViewModel viewModel = new UndoViewModel(() -> {
            throw new AssertionError("clock must not be called");
        });
        assertThat(viewModel.getRemainingMillis()).isZero();

        viewModel.rememberOriginal(entry(7L, 123L, 5.5, "note"));
        UndoState state = viewModel.completeAction(
                UndoState.ACTION_EDITED, 55L, 2000L);
        assertThat(state).isNotNull();
        assertThat(state.postFingerprint).isEqualTo(55L);
        assertThat(viewModel.getRemainingMillis(2000L)).isEqualTo(3000L);
        assertThat(viewModel.getRemainingMillis(4500L)).isEqualTo(500L);
        assertThat(viewModel.getRemainingMillis(5000L)).isZero();
        assertThat(viewModel.getRemainingMillis(6000L)).isZero();
    }

    private static void assertContentChanged(RecordRowModel original, EntryRecord changed,
                                             TimeZone timeZone, boolean[] fields,
                                             Locale locale) {
        RecordRowModel changedRow = new RecordRowModel(changed, timeZone, fields, locale);
        assertThat(RecordsAdapter.RECORD_DIFF_CALLBACK.areItemsTheSame(original, changedRow))
                .isTrue();
        assertThat(RecordsAdapter.RECORD_DIFF_CALLBACK.areContentsTheSame(
                original, changedRow)).isFalse();
    }

    private static long utcMillis(int year, int month, int day, int hour, int minute) {
        return LocalDateTime.of(year, month, day, hour, minute)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli();
    }

    private static long zonedMillis(String zoneId, int year, int month, int day,
                                    int hour, int minute) {
        return LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.of(zoneId))
                .toInstant()
                .toEpochMilli();
    }

    private static EntryRecord entry(long id, long timestamp, Double sugar, String comment) {
        EntryRecord record = new EntryRecord();
        record.id = id;
        record.timestamp = timestamp;
        record.sugar = sugar;
        record.comment = comment;
        return record;
    }
}
