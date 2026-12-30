package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class CodePointLengthFilterTest {

    @Test
    public void allowsInputWithinCodePointLimit() {
        assertThat(limit("abc", "", 500)).isNull();
        assertThat(limit("x", "a".repeat(499), 500)).isNull();
        assertThat(limit("\uD83D\uDE00", "\uD83D\uDE00".repeat(499), 500)).isNull();
    }

    @Test
    public void blocksInputWhenLimitIsReached() {
        assertThat(limit("x", "a".repeat(500), 500)).isEqualTo("");
        assertThat(limit("\uD83D\uDE00", "\uD83D\uDE00".repeat(500), 500))
                .isEqualTo("");
    }

    @Test
    public void truncatesPastedTextByCodePointsWithoutSplittingEmoji() {
        CharSequence result = limit("\uD83D\uDE00".repeat(501), "", 500);
        assertThat(result).isNotNull();
        assertThat(result.length()).isEqualTo(1000);
        assertThat(Character.codePointCount(result, 0, result.length())).isEqualTo(500);
        assertThat(Character.isHighSurrogate(result.charAt(result.length() - 1)))
                .isFalse();
    }

    @Test
    public void truncatesOnlyTheAvailableRemainder() {
        CharSequence result = limit("abcdef", "a".repeat(498), 500);
        assertThat(result).isEqualTo("ab");
        CharSequence emoji = limit("a\uD83D\uDE00b", "a".repeat(498), 500);
        assertThat(emoji).isEqualTo("a\uD83D\uDE00");
    }

    @Test
    public void accountsForReplacedSelection() {
        assertThat(limit("XYZ", "abcdef", 1, 4, 5)).isEqualTo("XY");
        assertThat(limit("X", "abcdef", 1, 4, 5)).isNull();
    }

    @Test
    public void rejectsInputWhenExistingTextAlreadyExceedsLimit() {
        assertThat(limit("a", "a".repeat(501), 500)).isEqualTo("");
    }

    private static CharSequence limit(String source, String dest, int max) {
        return CodePointLengthFilter.limit(
                source, 0, source.length(), dest, dest.length(), dest.length(), max);
    }

    private static CharSequence limit(String source, String dest,
                                      int dstart, int dend, int max) {
        return CodePointLengthFilter.limit(
                source, 0, source.length(), dest, dstart, dend, max);
    }
}
