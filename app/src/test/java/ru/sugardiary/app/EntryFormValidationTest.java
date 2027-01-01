package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class EntryFormValidationTest {

    private static boolean isSugarInputValid(String raw) {
        return (Boolean) invokeStatic("isSugarInputValid", new Class<?>[]{String.class}, raw);
    }

    private static boolean isWholeNumberValid(String raw, int min, int max) {
        return (Boolean) invokeStatic("isWholeNumberValid",
                new Class<?>[]{String.class, int.class, int.class}, raw, min, max);
    }

    private static Object invokeStatic(String name, Class<?>[] types, Object... args) {
        try {
            Method method = EntryActivity.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(null, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new RuntimeException(cause);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void sugarAcceptsValidFormatsAndRange() {
        assertThat(isSugarInputValid("6")).isTrue();
        assertThat(isSugarInputValid("6,8")).isTrue();
        assertThat(isSugarInputValid("6.8")).isTrue();
        assertThat(isSugarInputValid("0,5")).isTrue();
        assertThat(isSugarInputValid("35")).isTrue();
        assertThat(isSugarInputValid("")).isTrue();
        assertThat(isSugarInputValid(" 6,8 ")).isTrue();
        assertThat(isSugarInputValid(null)).isTrue();
    }

    @Test
    public void sugarRejectsOutOfRangeValues() {
        assertThat(isSugarInputValid("0,4")).isFalse();
        assertThat(isSugarInputValid("35,1")).isFalse();
        assertThat(isSugarInputValid("40")).isFalse();
        assertThat(isSugarInputValid("5,55")).isFalse();
    }

    @Test
    public void sugarRejectsInvalidFormats() {
        assertThat(isSugarInputValid(".5")).isFalse();
        assertThat(isSugarInputValid("6.")).isFalse();
        assertThat(isSugarInputValid("6,80")).isFalse();
        assertThat(isSugarInputValid("6e0")).isFalse();
        assertThat(isSugarInputValid("+6")).isFalse();
        assertThat(isSugarInputValid("-6")).isFalse();
        assertThat(isSugarInputValid("6 8")).isFalse();
        assertThat(isSugarInputValid("6,,8")).isFalse();
    }

    @Test
    public void wholeNumberAcceptsRangeBoundaries() {
        assertThat(isWholeNumberValid("1", 1, 999)).isTrue();
        assertThat(isWholeNumberValid("999", 1, 999)).isTrue();
        assertThat(isWholeNumberValid("500", 1, 999)).isTrue();
        assertThat(isWholeNumberValid("1", 1, 99)).isTrue();
        assertThat(isWholeNumberValid("99", 1, 99)).isTrue();
        assertThat(isWholeNumberValid("", 1, 99)).isTrue();
        assertThat(isWholeNumberValid(" 45 ", 1, 999)).isTrue();
        assertThat(isWholeNumberValid(null, 1, 99)).isTrue();
    }

    @Test
    public void wholeNumberRejectsOutOfRangeValues() {
        assertThat(isWholeNumberValid("0", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("1000", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("0", 1, 99)).isFalse();
        assertThat(isWholeNumberValid("100", 1, 99)).isFalse();
    }

    @Test
    public void wholeNumberRejectsNonIntegerFormats() {
        assertThat(isWholeNumberValid("4.0", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("4,0", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("4.5", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("6.", 1, 999)).isFalse();
        assertThat(isWholeNumberValid(".5", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("6e0", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("+6", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("6 8", 1, 999)).isFalse();
        assertThat(isWholeNumberValid("abc", 1, 999)).isFalse();
    }

    @Test
    public void repositoryValidationAcceptsBoundaryValues() {
        EntryRecord record = new EntryRecord();
        record.timestamp = 0L;
        record.sugar = 35.0;
        record.foodCarbs = 999.0;
        record.insulinShort = 1.0;
        record.insulinLong = 99.0;
        record.comment = repeat("a", DiaryRepository.MAX_COMMENT_LENGTH);
        assertThat(validateError(record)).isNull();

        record = new EntryRecord();
        record.timestamp = 1L;
        record.sugar = 0.5;
        assertThat(validateError(record)).isNull();
    }

    @Test
    public void repositoryValidationRejectsInvalidSugar() {
        assertInvalidSugar(0.4);
        assertInvalidSugar(35.1);
        assertInvalidSugar(5.55);
    }

    private static void assertInvalidSugar(double value) {
        EntryRecord record = new EntryRecord();
        record.timestamp = 1L;
        record.sugar = value;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void repositoryValidationRejectsInvalidFoodAndInsulin() {
        EntryRecord record = new EntryRecord();
        record.timestamp = 1L;
        record.foodCarbs = 0.0;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);

        record = new EntryRecord();
        record.timestamp = 1L;
        record.foodCarbs = 1000.0;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);

        record = new EntryRecord();
        record.timestamp = 1L;
        record.foodCarbs = 5.5;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);

        record = new EntryRecord();
        record.timestamp = 1L;
        record.insulinShort = 0.0;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);

        record = new EntryRecord();
        record.timestamp = 1L;
        record.insulinLong = 100.0;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);

        record = new EntryRecord();
        record.timestamp = 1L;
        record.insulinShort = 100.0;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);

        record = new EntryRecord();
        record.timestamp = 1L;
        record.insulinShort = 5.5;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void repositoryValidationRejectsEmptyEntryAndBlankComment() {
        EntryRecord record = new EntryRecord();
        record.timestamp = 1L;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);

        record = new EntryRecord();
        record.timestamp = 1L;
        record.comment = " \t\u00A0\u200B ";
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void repositoryValidationRejectsTooLongCommentAndNegativeTimestamp() {
        EntryRecord record = new EntryRecord();
        record.timestamp = 1L;
        record.comment = repeat("a", DiaryRepository.MAX_COMMENT_LENGTH + 1);
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);

        record = new EntryRecord();
        record.timestamp = -1L;
        record.sugar = 5.0;
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void commentLimitCountsUnicodeCodePointsNotUtf16Units() {
        String emoji = "\uD83D\uDE00";
        String maxComment = repeat(emoji, DiaryRepository.MAX_COMMENT_LENGTH);
        assertThat(DiaryRepository.commentLength(maxComment)).isEqualTo(500);
        EntryRecord record = new EntryRecord();
        record.timestamp = 1L;
        record.comment = maxComment;
        assertThat(validateError(record)).isNull();

        record.comment = repeat(emoji, DiaryRepository.MAX_COMMENT_LENGTH + 1);
        assertThat(DiaryRepository.commentLength(record.comment)).isEqualTo(501);
        assertThat(validateError(record)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    public void commentNormalizationTrimsWhitespaceAndFormatCharacters() {
        assertThat(DiaryRepository.normalizeComment(" \t\u00A0\u200B\u2060 "))
                .isNull();
        assertThat(DiaryRepository.normalizeComment("\u200B\uD83D\uDE00\u2060"))
                .isEqualTo("\uD83D\uDE00");
        assertThat(DiaryRepository.normalizeComment(null)).isNull();
    }

    @Test
    public void initialBlockCoversAllEntryPoints() {
        assertThat(EntryActivity.resolveInitialBlock(null))
                .isEqualTo(EntryActivity.BLOCK_SUGAR);
        assertThat(EntryActivity.resolveInitialBlock(EntryActivity.BLOCK_SUGAR))
                .isEqualTo(EntryActivity.BLOCK_SUGAR);
        assertThat(EntryActivity.resolveInitialBlock(EntryActivity.BLOCK_FOOD))
                .isEqualTo(EntryActivity.BLOCK_FOOD);
        assertThat(EntryActivity.resolveInitialBlock(EntryActivity.BLOCK_INSULIN))
                .isEqualTo(EntryActivity.BLOCK_INSULIN);
        assertThat(EntryActivity.resolveInitialBlock(EntryActivity.BLOCK_COMMENT))
                .isEqualTo(EntryActivity.BLOCK_COMMENT);
        assertThat(EntryActivity.resolveInitialBlock("unknown"))
                .isEqualTo(EntryActivity.BLOCK_SUGAR);
    }

    @Test
    public void insulinSuffixFallsBackWhenValueAndSuffixDoNotFit() {
        assertThat(EntryActivity.shouldUseExternalSuffix(152f, 103f, 23f, 24f))
                .isFalse();
        assertThat(EntryActivity.shouldUseExternalSuffix(140f, 103f, 23f, 24f))
                .isTrue();
        assertThat(EntryActivity.shouldUseExternalSuffix(179f, 206f, 46f, 24f))
                .isTrue();
        assertThat(EntryActivity.shouldUseExternalSuffix(0f, 103f, 23f, 24f))
                .isTrue();
    }

    @Test
    public void actionsRowIsShownUntilAllFourBlocksAreVisible() {
        assertThat(EntryActivity.shouldShowActionsRow(true, false, false, false)).isTrue();
        assertThat(EntryActivity.shouldShowActionsRow(true, true, false, false)).isTrue();
        assertThat(EntryActivity.shouldShowActionsRow(true, true, true, false)).isTrue();
        assertThat(EntryActivity.shouldShowActionsRow(false, false, false, true)).isTrue();
        assertThat(EntryActivity.shouldShowActionsRow(true, true, true, true)).isFalse();
    }

    @Test
    public void saveIsEnabledOnlyForNonBlankVisibleAndNotRemovedValues() {
        assertThat(hasAnyValue(true, false, "", true, false, "", true, false, "",
                false, "", true, false, "")).isFalse();
        assertThat(hasAnyValue(true, false, " \t", true, false, " ", true, false, "  ",
                false, " ", true, false, " \u00A0\u200B")).isFalse();

        assertThat(hasAnyValue(true, false, "40", true, false, "", true, false, "",
                false, "", true, false, "")).isTrue();
        assertThat(hasAnyValue(true, false, "", true, false, "45", true, false, "",
                false, "", true, false, "")).isTrue();
        assertThat(hasAnyValue(false, false, "", false, false, "", true, false, "",
                false, "10", false, false, "")).isTrue();
        assertThat(hasAnyValue(false, false, "", false, false, "", true, false, "",
                false, "", true, false, "\uD83D\uDE00")).isTrue();

        assertThat(hasAnyValue(true, true, "6,8", true, false, "", true, false, "",
                false, "", true, false, "")).isFalse();
        assertThat(hasAnyValue(false, false, "", false, false, "", true, true, "4",
                true, "10", false, false, "")).isFalse();
        assertThat(hasAnyValue(true, false, "6,8", true, false, "", true, false, "",
                false, "", true, true, "text")).isTrue();
        assertThat(hasAnyValue(false, false, "6,8", false, false, "", false, false, "",
                false, "", false, false, "")).isFalse();
    }

    private static boolean hasAnyValue(boolean sugarVisible, boolean sugarRemoved, String sugar,
                                       boolean foodVisible, boolean foodRemoved, String food,
                                       boolean insulinVisible, boolean insulinShortRemoved,
                                       String insulinShort, boolean insulinLongRemoved,
                                       String insulinLong, boolean commentVisible,
                                       boolean commentRemoved, String comment) {
        return EntryActivity.hasAnyValue(sugarVisible, sugarRemoved, sugar,
                foodVisible, foodRemoved, food, insulinVisible, insulinShortRemoved,
                insulinShort, insulinLongRemoved, insulinLong, commentVisible,
                commentRemoved, comment);
    }

    private static Throwable validateError(EntryRecord record) {
        try {
            Method method = DiaryRepository.class.getDeclaredMethod(
                    "validateEntry", EntryRecord.class);
            method.setAccessible(true);
            method.invoke(null, record);
            return null;
        } catch (InvocationTargetException e) {
            return e.getCause();
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static String repeat(String value, int count) {
        StringBuilder builder = new StringBuilder(value.length() * count);
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }
}
