package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.Test;

public class DiaryRepositoryTest {

    private static EntryRecord entry() {
        return new EntryRecord();
    }

    private static EntryRecord commentEntry(String comment) {
        EntryRecord entry = entry();
        entry.comment = comment;
        return entry;
    }

    private static EntryRecord sugarEntry(double sugar) {
        EntryRecord entry = entry();
        entry.sugar = sugar;
        return entry;
    }

    @Test
    public void normalizeCommentTrimsWhitespaceAndNullsBlank() {
        assertThat(DiaryRepository.normalizeComment(null)).isNull();
        assertThat(DiaryRepository.normalizeComment("")).isNull();
        assertThat(DiaryRepository.normalizeComment("   \t\n")).isNull();
        assertThat(DiaryRepository.normalizeComment("\u00A0\u3000")).isNull();
        assertThat(DiaryRepository.normalizeComment("\uFEFF")).isNull();
        assertThat(DiaryRepository.normalizeComment("  hello  ")).isEqualTo("hello");
        assertThat(DiaryRepository.normalizeComment("\u200B hello \u200B")).isEqualTo("hello");
    }

    @Test
    public void normalizeCommentKeepsInnerWhitespace() {
        assertThat(DiaryRepository.normalizeComment("  a b  ")).isEqualTo("a b");
        assertThat(DiaryRepository.normalizeComment(" a\u00A0b ")).isEqualTo("a\u00A0b");
    }

    @Test
    public void commentLengthCountsCodePoints() {
        assertThat(DiaryRepository.commentLength(null)).isZero();
        assertThat(DiaryRepository.commentLength("")).isZero();
        assertThat(DiaryRepository.commentLength("\uD83D\uDE00")).isEqualTo(1);
        assertThat(DiaryRepository.commentLength("a\uD83D\uDE00b")).isEqualTo(3);
    }

    @Test
    public void commentLimitAllows500CodePointsAndRejects501() {
        EntryRecord max = commentEntry("a".repeat(500));
        DiaryRepository.validateEntry(max);

        EntryRecord over = commentEntry("a".repeat(501));
        assertThatIllegalArgumentException().isThrownBy(() -> DiaryRepository.validateEntry(over));
    }

    @Test
    public void commentLimitCountsCodePointsNotUtf16Units() {
        EntryRecord max = commentEntry("\uD83D\uDE00".repeat(500));
        assertThat(max.comment.length()).isEqualTo(1000);
        DiaryRepository.validateEntry(max);

        EntryRecord over = commentEntry("\uD83D\uDE00".repeat(501));
        assertThatIllegalArgumentException().isThrownBy(() -> DiaryRepository.validateEntry(over));
    }

    @Test
    public void commentLimitAppliesAfterTrimming() {
        EntryRecord maxWithPadding = commentEntry(" \u200B" + "a".repeat(500) + "\uFEFF ");
        DiaryRepository.validateEntry(maxWithPadding);

        EntryRecord overWithPadding = commentEntry(" " + "a".repeat(501) + " ");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(overWithPadding));
    }

    @Test
    public void acceptsSugarBoundaries() {
        DiaryRepository.validateEntry(sugarEntry(0.5));
        DiaryRepository.validateEntry(sugarEntry(35.0));
        DiaryRepository.validateEntry(sugarEntry(6.8));
    }

    @Test
    public void rejectsOutOfRangeOrNonTenthSugar() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(sugarEntry(0.4)));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(sugarEntry(35.1)));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(sugarEntry(5.55)));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(sugarEntry(0.0)));
    }

    @Test
    public void acceptsCarbohydrateBoundaries() {
        EntryRecord min = entry();
        min.foodCarbs = 1.0;
        DiaryRepository.validateEntry(min);

        EntryRecord max = entry();
        max.foodCarbs = 1000.0;
        DiaryRepository.validateEntry(max);
    }

    @Test
    public void rejectsInvalidCarbohydrates() {
        for (double value : new double[]{0.0, 1001.0, 1.5}) {
            EntryRecord entry = entry();
            entry.foodCarbs = value;
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> DiaryRepository.validateEntry(entry));
        }
    }

    @Test
    public void acceptsInsulinBoundariesForShortAndLong() {
        EntryRecord shortMin = entry();
        shortMin.insulinShort = 1.0;
        DiaryRepository.validateEntry(shortMin);

        EntryRecord shortMax = entry();
        shortMax.insulinShort = 100.0;
        DiaryRepository.validateEntry(shortMax);

        EntryRecord longMin = entry();
        longMin.insulinLong = 1.0;
        DiaryRepository.validateEntry(longMin);

        EntryRecord longMax = entry();
        longMax.insulinLong = 100.0;
        DiaryRepository.validateEntry(longMax);
    }

    @Test
    public void rejectsInvalidInsulinForShortAndLong() {
        for (double value : new double[]{0.0, 101.0, 1.5}) {
            EntryRecord shortEntry = entry();
            shortEntry.insulinShort = value;
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> DiaryRepository.validateEntry(shortEntry));

            EntryRecord longEntry = entry();
            longEntry.insulinLong = value;
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> DiaryRepository.validateEntry(longEntry));
        }
    }

    @Test
    public void rejectsEntryWithoutAnyValue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(entry()));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(commentEntry("")));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(commentEntry("   \t\u200B")));
    }

    @Test
    public void acceptsEntryWithOnlyComment() {
        DiaryRepository.validateEntry(commentEntry("Прошёл 15 тысяч шагов."));
    }

    @Test
    public void acceptsSugarWithWhitespaceOnlyComment() {
        EntryRecord entry = sugarEntry(6.8);
        entry.comment = " \t\u200B ";
        DiaryRepository.validateEntry(entry);
        assertThat(DiaryRepository.normalizeComment(entry.comment)).isNull();
    }

    @Test
    public void rejectsNegativeTimestampAndAcceptsEpochZero() {
        EntryRecord negative = sugarEntry(6.8);
        negative.timestamp = -1;
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(negative));

        EntryRecord epoch = sugarEntry(6.8);
        epoch.timestamp = 0;
        DiaryRepository.validateEntry(epoch);
    }
}
