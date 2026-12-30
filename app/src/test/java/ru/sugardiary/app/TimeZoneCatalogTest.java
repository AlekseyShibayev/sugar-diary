package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.time.Instant;
import java.time.ZoneId;

public class TimeZoneCatalogTest {

    private static final Instant SUMMER =
            Instant.parse("2024-07-01T12:00:00Z");
    private static final Instant WINTER =
            Instant.parse("2024-01-15T12:00:00Z");

    @Test
    public void everyCatalogOptionResolvesToValidZoneAndFormattedOffset() {
        boolean hasKiev = false;
        for (TimeZoneCatalog.Option option : TimeZoneCatalog.options()) {
            ZoneId zone = ZoneId.of(option.zoneId);
            String offset = TimeZoneCatalog.utcOffset(option.zoneId, SUMMER);
            assertThat(zone).isNotNull();
            assertThat(offset)
                    .as("offset for %s", option.zoneId)
                    .matches("UTC[+-]\\d+(:\\d{2})?");
            if ("Europe/Kiev".equals(option.zoneId)) {
                hasKiev = true;
            }
        }
        assertThat(hasKiev).isTrue();
        assertThat(TimeZoneCatalog.options()).isNotEmpty();
    }

    @Test
    public void nullBlankAndInvalidZoneIdsFallBackToUtcZero() {
        assertThat(TimeZoneCatalog.utcOffset(null)).isEqualTo("UTC+0");
        assertThat(TimeZoneCatalog.utcOffset(null, SUMMER)).isEqualTo("UTC+0");
        assertThat(TimeZoneCatalog.utcOffset("")).isEqualTo("UTC+0");
        assertThat(TimeZoneCatalog.utcOffset("", WINTER)).isEqualTo("UTC+0");
        assertThat(TimeZoneCatalog.utcOffset("   ")).isEqualTo("UTC+0");
        assertThat(TimeZoneCatalog.utcOffset("Mars/Olympus")).isEqualTo("UTC+0");
        assertThat(TimeZoneCatalog.utcOffset("Mars/Olympus", SUMMER)).isEqualTo("UTC+0");
        assertThat(TimeZoneCatalog.utcOffset("!!not-a-zone!!", WINTER)).isEqualTo("UTC+0");
    }

    @Test
    public void berlinOffsetFollowsDstForFixedInstant() {
        assertThat(TimeZoneCatalog.utcOffset("Europe/Berlin", SUMMER)).isEqualTo("UTC+2");
        assertThat(TimeZoneCatalog.utcOffset("Europe/Berlin", WINTER)).isEqualTo("UTC+1");
    }

    @Test
    public void kievOffsetFollowsDstForFixedInstant() {
        assertThat(TimeZoneCatalog.utcOffset("Europe/Kiev", SUMMER)).isEqualTo("UTC+3");
        assertThat(TimeZoneCatalog.utcOffset("Europe/Kiev", WINTER)).isEqualTo("UTC+2");
    }

    @Test
    public void offsetFormattingPreservesHoursAndHalfHours() {
        assertThat(TimeZoneCatalog.utcOffset("Europe/Moscow", WINTER)).isEqualTo("UTC+3");
        assertThat(TimeZoneCatalog.utcOffset("Asia/Kolkata", WINTER)).isEqualTo("UTC+5:30");
        assertThat(TimeZoneCatalog.utcOffset("America/New_York", WINTER)).isEqualTo("UTC-5");
    }
}
