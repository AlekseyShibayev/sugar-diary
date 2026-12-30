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
        assertThat(isWholeNumberValid("1", 1, 1000)).isTrue();
        assertThat(isWholeNumberValid("1000", 1, 1000)).isTrue();
        assertThat(isWholeNumberValid("500", 1, 1000)).isTrue();
        assertThat(isWholeNumberValid("1", 1, 100)).isTrue();
        assertThat(isWholeNumberValid("100", 1, 100)).isTrue();
        assertThat(isWholeNumberValid("", 1, 100)).isTrue();
    }

    @Test
    public void wholeNumberRejectsOutOfRangeValues() {
        assertThat(isWholeNumberValid("0", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("1001", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("0", 1, 100)).isFalse();
        assertThat(isWholeNumberValid("101", 1, 100)).isFalse();
    }

    @Test
    public void wholeNumberRejectsNonIntegerFormats() {
        assertThat(isWholeNumberValid("4.0", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("4,0", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("4.5", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("6.", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid(".5", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("6e0", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("+6", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("6 8", 1, 1000)).isFalse();
        assertThat(isWholeNumberValid("abc", 1, 1000)).isFalse();
    }

    @Test
    public void repositoryValidationAcceptsBoundaryValues() {
        EntryRecord record = new EntryRecord();
        record.timestamp = 0L;
        record.sugar = 35.0;
        record.foodCarbs = 1000.0;
        record.insulinShort = 1.0;
        record.insulinLong = 100.0;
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
        record.foodCarbs = 1001.0;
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
        record.insulinLong = 101.0;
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
