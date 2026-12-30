package ru.sugardiary.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class DiaryRepositoryTest {

    @Test
    public void normalizeCommentTrimsWhitespaceAndNullsBlank() {
        assertNull(DiaryRepository.normalizeComment(null));
        assertNull(DiaryRepository.normalizeComment(""));
        assertNull(DiaryRepository.normalizeComment("   \t\n"));
        assertNull(DiaryRepository.normalizeComment("\u00A0\u3000"));
        assertNull(DiaryRepository.normalizeComment("\uFEFF"));
        assertEquals("hello", DiaryRepository.normalizeComment("  hello  "));
        assertEquals("hello", DiaryRepository.normalizeComment("\u200B hello \u200B"));
    }

    @Test
    public void normalizeCommentKeepsInnerWhitespace() {
        assertEquals("a b", DiaryRepository.normalizeComment("  a b  "));
        assertEquals("a\u00A0b", DiaryRepository.normalizeComment(" a\u00A0b "));
    }

    @Test
    public void commentLengthCountsCodePoints() {
        assertEquals(0, DiaryRepository.commentLength(null));
        assertEquals(0, DiaryRepository.commentLength(""));
        assertEquals(1, DiaryRepository.commentLength("\uD83D\uDE00"));
        assertEquals(3, DiaryRepository.commentLength("a\uD83D\uDE00b"));
    }
}
