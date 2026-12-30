package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.util.Locale;
import java.util.TimeZone;

public class FormatUtilsTest {

    @Test
    public void parseNumberAcceptsDotAndComma() {
        assertThat(FormatUtils.parseNumber("12.5")).isEqualTo(12.5);
        assertThat(FormatUtils.parseNumber("12,5")).isEqualTo(12.5);
        assertThat(FormatUtils.parseNumber("  7  ")).isEqualTo(7.0);
        assertThat(FormatUtils.parseNumber("0")).isEqualTo(0.0);
    }

    @Test
    public void parseNumberRejectsBlankAndInvalidValues() {
        assertThat(FormatUtils.parseNumber(null)).isNull();
        assertThat(FormatUtils.parseNumber("")).isNull();
        assertThat(FormatUtils.parseNumber("   ")).isNull();
        assertThat(FormatUtils.parseNumber("abc")).isNull();
        assertThat(FormatUtils.parseNumber("NaN")).isNull();
        assertThat(FormatUtils.parseNumber("Infinity")).isNull();
        assertThat(FormatUtils.parseNumber("-Infinity")).isNull();
    }

    @Test
    public void formatNumberUsesLocaleDecimalSeparator() {
        assertThat(FormatUtils.formatNumber(5.0, Locale.US)).isEqualTo("5");
        assertThat(FormatUtils.formatNumber(5.5, Locale.US)).isEqualTo("5.5");
        assertThat(FormatUtils.formatNumber(5.5, Locale.GERMANY)).isEqualTo("5,5");
    }

    private static void assertGolden(long timestamp, String zoneId, String expectedDate,
                                     String expectedTime) {
        TimeZone timeZone = TimeZone.getTimeZone(zoneId);
        for (String language : new String[]{"ru", "en"}) {
            Locale locale = Locale.forLanguageTag(language);
            assertThat(FormatUtils.formatDate(timestamp, timeZone, locale))
                    .as("date %s %s", language, zoneId).isEqualTo(expectedDate);
            assertThat(FormatUtils.formatTime(timestamp, timeZone, locale))
                    .as("time %s %s", language, zoneId).isEqualTo(expectedTime);
        }
    }

    @Test
    public void formatDateAndTimeGoldenAtMidnightAcrossZones() {
        long midnightUtc = 1704067200000L; // 2024-01-01T00:00:00Z
        assertGolden(midnightUtc, "UTC", "01.01", "00:00");
        assertGolden(midnightUtc, "Europe/Moscow", "01.01", "03:00");
        assertGolden(midnightUtc, "America/New_York", "31.12", "19:00");
        assertGolden(midnightUtc, "Asia/Kolkata", "01.01", "05:30");
    }

    @Test
    public void formatDateAndTimeGoldenAcrossDstTransitions() {
        long springForwardUtc = 1710054000000L; // 2024-03-10T07:00:00Z
        assertGolden(springForwardUtc, "UTC", "10.03", "07:00");
        assertGolden(springForwardUtc, "Europe/Moscow", "10.03", "10:00");
        assertGolden(springForwardUtc, "America/New_York", "10.03", "03:00");
        assertGolden(springForwardUtc, "Asia/Kolkata", "10.03", "12:30");

        long fallBackUtc = 1730613600000L; // 2024-11-03T06:00:00Z
        assertGolden(fallBackUtc, "UTC", "03.11", "06:00");
        assertGolden(fallBackUtc, "America/New_York", "03.11", "01:00");
    }
}
