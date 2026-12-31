package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DiaryStorageTest {

    private static EntryRecord entry(long id, long timestamp) {
        EntryRecord entry = new EntryRecord();
        entry.id = id;
        entry.timestamp = timestamp;
        entry.sugar = 6.8;
        return entry;
    }

    @Test
    public void sortsByTimestampDescendingThenIdAscending() {
        EntryRecord newest = entry(2, 2000);
        EntryRecord older = entry(1, 1000);
        EntryRecord tieWithLargerId = entry(5, 1500);
        EntryRecord tieWithSmallerId = entry(3, 1500);
        List<EntryRecord> input = new ArrayList<>(Arrays.asList(
                tieWithLargerId, older, tieWithSmallerId, newest));

        List<EntryRecord> sorted = DiaryRepository.sortEntries(input);

        assertThat(sorted).extracting(e -> e.id).containsExactly(2L, 3L, 5L, 1L);
        assertThat(input).extracting(e -> e.id).containsExactly(5L, 1L, 3L, 2L);
    }

    @Test
    public void keepsTwoEntriesWithSameTimestampSeparate() {
        EntryRecord first = entry(1, 5000);
        first.comment = "first";
        EntryRecord second = entry(2, 5000);
        second.comment = "second";

        List<EntryRecord> sorted = DiaryRepository.sortEntries(
                Arrays.asList(second, first));

        assertThat(sorted).hasSize(2);
        assertThat(sorted).extracting(e -> e.id).containsExactly(1L, 2L);
        assertThat(sorted).extracting(e -> e.comment).containsExactly("first", "second");
    }

    @Test
    public void undoSnapshotKeepsIdTimeValuesAndIgnoresLaterChanges() {
        EntryRecord original = entry(7, 123456789L);
        original.sugar = 6.8;
        original.foodCarbs = 45.0;
        original.insulinShort = 4.0;
        original.insulinLong = 10.0;
        original.comment = "Прошёл 15 тысяч шагов.";
        long originalFingerprint = UndoState.fingerprint(original);

        UndoState state = new UndoState(UndoState.ACTION_EDITED, original, 99L);
        assertThat(state.action).isEqualTo(UndoState.ACTION_EDITED);
        assertThat(state.postFingerprint).isEqualTo(99L);
        assertThat(state.entry).isNotSameAs(original);

        original.id = 8;
        original.timestamp = 222L;
        original.sugar = 9.9;
        original.foodCarbs = null;
        original.insulinShort = null;
        original.insulinLong = null;
        original.comment = "changed";

        assertThat(state.entry.id).isEqualTo(7L);
        assertThat(state.entry.timestamp).isEqualTo(123456789L);
        assertThat(state.entry.sugar).isEqualTo(6.8);
        assertThat(state.entry.foodCarbs).isEqualTo(45.0);
        assertThat(state.entry.insulinShort).isEqualTo(4.0);
        assertThat(state.entry.insulinLong).isEqualTo(10.0);
        assertThat(state.entry.comment).isEqualTo("Прошёл 15 тысяч шагов.");
        assertThat(UndoState.fingerprint(state.entry)).isEqualTo(originalFingerprint);
        DiaryRepository.validateRestorableEntry(state.entry);
    }

    @Test
    public void undoStateValidatesActionsAndFingerprintChangesWithContent() {
        assertThat(UndoState.isValidAction(UndoState.ACTION_EDITED)).isTrue();
        assertThat(UndoState.isValidAction(UndoState.ACTION_DELETED)).isTrue();
        assertThat(UndoState.isValidAction(null)).isFalse();
        assertThat(UndoState.isValidAction("other")).isFalse();

        EntryRecord before = entry(1, 1000);
        EntryRecord after = entry(1, 1000);
        assertThat(UndoState.fingerprint(after)).isEqualTo(UndoState.fingerprint(before));
        after.comment = "new";
        assertThat(UndoState.fingerprint(after)).isNotEqualTo(UndoState.fingerprint(before));
        after.comment = null;
        after.timestamp = 1001;
        assertThat(UndoState.fingerprint(after)).isNotEqualTo(UndoState.fingerprint(before));
    }

    @Test
    public void restorePayloadRequiresPositiveIdAndValidEntry() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateRestorableEntry(null));

        EntryRecord noId = entry(0, 1000);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateRestorableEntry(noId));

        EntryRecord negativeId = entry(-1, 1000);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateRestorableEntry(negativeId));

        EntryRecord invalid = entry(1, 1000);
        invalid.sugar = 36.0;
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateRestorableEntry(invalid));

        DiaryRepository.validateRestorableEntry(entry(1, 1000));
    }

    @Test
    public void skipDiscardConfirmationFlagOnlyAcceptsExactOne() {
        assertThat(DiaryRepository.parseSkipDiscardConfirmation("1")).isTrue();

        assertThat(DiaryRepository.parseSkipDiscardConfirmation(null)).isFalse();
        assertThat(DiaryRepository.parseSkipDiscardConfirmation("")).isFalse();
        assertThat(DiaryRepository.parseSkipDiscardConfirmation("0")).isFalse();
        assertThat(DiaryRepository.parseSkipDiscardConfirmation("2")).isFalse();
        assertThat(DiaryRepository.parseSkipDiscardConfirmation("true")).isFalse();
        assertThat(DiaryRepository.parseSkipDiscardConfirmation(" 1")).isFalse();
        assertThat(DiaryRepository.parseSkipDiscardConfirmation("1 ")).isFalse();
    }

    @Test
    public void sortsNewestLastByTimestampAscendingThenIdDescending() {
        List<EntryRecord> input = new ArrayList<>(Arrays.asList(
                entry(2, 2000), entry(5, 1500), entry(1, 1000), entry(3, 1500)));

        List<EntryRecord> sorted = DiaryRepository.sortEntries(input, false);

        assertThat(sorted).extracting(e -> e.id).containsExactly(1L, 5L, 3L, 2L);
        assertThat(input).extracting(e -> e.id).containsExactly(2L, 5L, 1L, 3L);
    }

    @Test
    public void recordsOrderDefaultsToNewestFirstAndRejectsUnknownValues() {
        assertThat(DiaryRepository.parseRecordsOrder(null))
                .isEqualTo(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
        assertThat(DiaryRepository.parseRecordsOrder(""))
                .isEqualTo(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
        assertThat(DiaryRepository.parseRecordsOrder("newest_last"))
                .isEqualTo(DiaryRepository.RECORDS_ORDER_NEWEST_LAST);
        assertThat(DiaryRepository.parseRecordsOrder("newest_first"))
                .isEqualTo(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
        assertThat(DiaryRepository.parseRecordsOrder("oldest"))
                .isEqualTo(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
        assertThat(DiaryRepository.parseRecordsOrder("NEWEST_LAST"))
                .isEqualTo(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);
        assertThat(DiaryRepository.parseRecordsOrder(" newest_last "))
                .isEqualTo(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST);

        assertThat(DiaryRepository.isValidRecordsOrder("newest_first")).isTrue();
        assertThat(DiaryRepository.isValidRecordsOrder("newest_last")).isTrue();
        assertThat(DiaryRepository.isValidRecordsOrder(null)).isFalse();
        assertThat(DiaryRepository.isValidRecordsOrder("")).isFalse();
        assertThat(DiaryRepository.isValidRecordsOrder("oldest")).isFalse();
        assertThat(DiaryRepository.isValidRecordsOrder("newest-last")).isFalse();
        assertThat(DiaryRepository.isValidRecordsOrder("NEWEST_LAST")).isFalse();
    }

    @Test
    public void recordsOrderValuesAreStableForSettingsAndBackup() {
        assertThat(DiaryRepository.RECORDS_ORDER_NEWEST_FIRST).isEqualTo("newest_first");
        assertThat(DiaryRepository.RECORDS_ORDER_NEWEST_LAST).isEqualTo("newest_last");
    }

    @Test
    public void defaultTimeZoneIsMoscow() {
        assertThat(DiaryRepository.DEFAULT_TIME_ZONE_ID).isEqualTo("Europe/Moscow");
    }
}
