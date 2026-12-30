package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

public class DiaryRepositoryTest {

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
}
