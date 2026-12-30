package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

public class LocalTimeUtilsTest {

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private static final TimeZone BERLIN = TimeZone.getTimeZone("Europe/Berlin");
    private static final TimeZone MOSCOW = TimeZone.getTimeZone("Europe/Moscow");

    private static long utcMillis(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        calendar.clear();
        calendar.set(year, month, day, hour, minute, 0);
        return calendar.getTimeInMillis();
    }

    @Test
    public void resolvesRegularLocalTime() {
        assertThat(LocalTimeUtils.resolveLocalTimestamp(MOSCOW, 2024, Calendar.MAY, 15, 12, 30))
                .isEqualTo(utcMillis(2024, Calendar.MAY, 15, 9, 30));
    }

    @Test
    public void resolvesSummerAndWinterTimeWithDst() {
        assertThat(LocalTimeUtils.resolveLocalTimestamp(BERLIN, 2024, Calendar.JULY, 1, 12, 0))
                .isEqualTo(utcMillis(2024, Calendar.JULY, 1, 10, 0));
        assertThat(LocalTimeUtils.resolveLocalTimestamp(BERLIN, 2024, Calendar.JANUARY, 15, 12, 0))
                .isEqualTo(utcMillis(2024, Calendar.JANUARY, 15, 11, 0));
    }

    @Test
    public void shiftsNonExistentTimeForwardAcrossSpringGap() {
        long resolved = LocalTimeUtils.resolveLocalTimestamp(BERLIN, 2024, Calendar.MARCH, 31, 2, 30);
        assertThat(resolved).isEqualTo(utcMillis(2024, Calendar.MARCH, 31, 1, 30));
        Calendar local = Calendar.getInstance(BERLIN);
        local.setTimeInMillis(resolved);
        assertThat(local.get(Calendar.HOUR_OF_DAY)).isEqualTo(3);
        assertThat(local.get(Calendar.MINUTE)).isEqualTo(30);
    }

    @Test
    public void picksEarlierOccurrenceForAmbiguousFallTime() {
        long resolved = LocalTimeUtils.resolveLocalTimestamp(BERLIN, 2024, Calendar.OCTOBER, 27, 2, 30);
        assertThat(resolved).isEqualTo(utcMillis(2024, Calendar.OCTOBER, 27, 0, 30));
    }

    @Test
    public void storesMomentAsUtcEpochWithoutSecondsOrMillis() {
        long resolved = LocalTimeUtils.resolveLocalTimestamp(MOSCOW, 2024, Calendar.JANUARY, 1, 2, 0);
        assertThat(resolved).isEqualTo(utcMillis(2023, Calendar.DECEMBER, 31, 23, 0));
        assertThat(resolved % 1000L).isZero();
    }

    @Test
    public void resolvesTimeBeforeEpochToNegativeMoment() {
        long resolved = LocalTimeUtils.resolveLocalTimestamp(
                UTC, 1969, Calendar.DECEMBER, 31, 23, 30);
        assertThat(resolved).isNegative();
        assertThat(resolved).isEqualTo(utcMillis(1969, Calendar.DECEMBER, 31, 23, 30));

        EntryRecord entry = new EntryRecord();
        entry.timestamp = resolved;
        entry.sugar = 6.8;
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DiaryRepository.validateEntry(entry));
    }

    @Test
    public void resetsSecondsAndMilliseconds() {
        long resolved = LocalTimeUtils.resolveLocalTimestamp(MOSCOW, 2024, Calendar.MAY, 15, 12, 30);
        Calendar local = Calendar.getInstance(MOSCOW);
        local.setTimeInMillis(resolved);
        assertThat(local.get(Calendar.SECOND)).isZero();
        assertThat(local.get(Calendar.MILLISECOND)).isZero();
    }

    @Test
    public void returnsNegativeTimestampBeforeEpoch() {
        assertThat(LocalTimeUtils.resolveLocalTimestamp(
                MOSCOW, 1969, Calendar.DECEMBER, 31, 12, 0)).isLessThan(0L);
        assertThat(LocalTimeUtils.resolveLocalTimestamp(
                MOSCOW, 1970, Calendar.JANUARY, 1, 3, 0)).isEqualTo(0L);
    }
}
