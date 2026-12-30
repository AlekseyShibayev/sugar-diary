package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

public class LocalTimeUtilsTest {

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
}
