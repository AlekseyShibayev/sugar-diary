package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public class LocalTimeUtilsTest {

    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
    private static final TimeZone BERLIN = TimeZone.getTimeZone("Europe/Berlin");
    private static final TimeZone MOSCOW = TimeZone.getTimeZone("Europe/Moscow");
    private static final TimeZone NEW_YORK = TimeZone.getTimeZone("America/New_York");

    private static long utcMillis(int year, int month, int day, int hour, int minute) {
        return LocalDateTime.of(year, month + 1, day, hour, minute)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli();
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
        ZonedDateTime local = java.time.Instant.ofEpochMilli(resolved)
                .atZone(BERLIN.toZoneId());
        assertThat(local.getHour()).isEqualTo(3);
        assertThat(local.getMinute()).isEqualTo(30);
    }

    @Test
    public void handlesHalfHourDstGapAndOverlap() {
        TimeZone lordHowe = TimeZone.getTimeZone("Australia/Lord_Howe");
        assertThat(LocalTimeUtils.resolveLocalTimestamp(
                lordHowe, 2024, Calendar.OCTOBER, 6, 2, 15))
                .isEqualTo(utcMillis(2024, Calendar.OCTOBER, 5, 15, 45));
        assertThat(LocalTimeUtils.resolveLocalTimestamp(
                lordHowe, 2024, Calendar.APRIL, 7, 1, 45))
                .isEqualTo(utcMillis(2024, Calendar.APRIL, 6, 14, 45));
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
        ZonedDateTime local = java.time.Instant.ofEpochMilli(resolved)
                .atZone(MOSCOW.toZoneId());
        assertThat(local.getSecond()).isZero();
        assertThat(local.getNano()).isZero();
    }

    @Test
    public void returnsNegativeTimestampBeforeEpoch() {
        assertThat(LocalTimeUtils.resolveLocalTimestamp(
                MOSCOW, 1969, Calendar.DECEMBER, 31, 12, 0)).isLessThan(0L);
        assertThat(LocalTimeUtils.resolveLocalTimestamp(
                MOSCOW, 1970, Calendar.JANUARY, 1, 3, 0)).isEqualTo(0L);
        assertThat(LocalTimeUtils.resolveLocalTimestamp(
                NEW_YORK, 1969, Calendar.DECEMBER, 31, 18, 59)).isLessThan(0L);
        assertThat(LocalTimeUtils.resolveLocalTimestamp(
                NEW_YORK, 1969, Calendar.DECEMBER, 31, 19, 0)).isEqualTo(0L);
    }

    @Test
    public void minimumPickerDateCoversEpochBoundaryDayInSelectedZone() {
        assertThat(LocalTimeUtils.minSelectableDateMillis(UTC)).isEqualTo(0L);
        assertThat(LocalTimeUtils.minSelectableDateMillis(MOSCOW))
                .isEqualTo(utcMillis(1969, Calendar.DECEMBER, 31, 21, 0));
        assertThat(LocalTimeUtils.minSelectableDateMillis(NEW_YORK))
                .isEqualTo(utcMillis(1969, Calendar.DECEMBER, 31, 5, 0));
    }

    @Test
    public void pickerMinimumDateUsesDeviceZoneForBoundaryDay() {
        TimeZone losAngeles = TimeZone.getTimeZone("America/Los_Angeles");
        long moscowMinOnLaDevice =
                LocalTimeUtils.minSelectableDateMillis(MOSCOW, losAngeles);
        assertThat(Instant.ofEpochMilli(moscowMinOnLaDevice)
                .atZone(losAngeles.toZoneId()).toLocalDate())
                .isEqualTo(LocalDate.of(1970, 1, 1));
        assertThat(moscowMinOnLaDevice).isEqualTo(utcMillis(1970, Calendar.JANUARY, 1, 8, 0));

        TimeZone tokyo = TimeZone.getTimeZone("Asia/Tokyo");
        long laMinOnTokyoDevice =
                LocalTimeUtils.minSelectableDateMillis(losAngeles, tokyo);
        assertThat(Instant.ofEpochMilli(laMinOnTokyoDevice)
                .atZone(tokyo.toZoneId()).toLocalDate())
                .isEqualTo(LocalDate.of(1969, 12, 31));
        assertThat(laMinOnTokyoDevice)
                .isEqualTo(utcMillis(1969, Calendar.DECEMBER, 30, 15, 0));
    }

    @Test
    public void ignoresDeviceDefaultCalendarAndTimeZone() {
        Locale originalLocale = Locale.getDefault();
        TimeZone originalZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
            Locale.setDefault(Locale.forLanguageTag("th-TH-u-ca-buddhist"));
            assertThat(LocalTimeUtils.resolveLocalTimestamp(
                    MOSCOW, 2024, Calendar.MAY, 15, 12, 30))
                    .isEqualTo(utcMillis(2024, Calendar.MAY, 15, 9, 30));
            assertThat(LocalTimeUtils.minSelectableDateMillis(MOSCOW))
                    .isEqualTo(utcMillis(1969, Calendar.DECEMBER, 31, 21, 0));

            Locale.setDefault(Locale.forLanguageTag("ja-JP-u-ca-japanese"));
            assertThat(LocalTimeUtils.resolveLocalTimestamp(
                    MOSCOW, 2024, Calendar.MAY, 15, 12, 30))
                    .isEqualTo(utcMillis(2024, Calendar.MAY, 15, 9, 30));
            assertThat(LocalTimeUtils.resolveLocalTimestamp(
                    BERLIN, 2024, Calendar.MARCH, 31, 2, 30))
                    .isEqualTo(utcMillis(2024, Calendar.MARCH, 31, 1, 30));
        } finally {
            Locale.setDefault(originalLocale);
            TimeZone.setDefault(originalZone);
        }
    }
}
