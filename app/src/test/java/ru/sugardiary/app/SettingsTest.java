package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.util.Locale;

public class SettingsTest {

    @Test
    public void languageResolvesRussianAndEnglishOnly() {
        assertThat(FormatUtils.resolveLanguageTag(Locale.forLanguageTag("ru-RU"), Locale.US))
                .isEqualTo("ru");
        assertThat(FormatUtils.resolveLanguageTag(Locale.ENGLISH, Locale.forLanguageTag("ru")))
                .isEqualTo("en");
        assertThat(FormatUtils.resolveLanguageTag(Locale.FRENCH, Locale.forLanguageTag("ru")))
                .isEqualTo("en");
        assertThat(FormatUtils.resolveLanguageTag(null, Locale.forLanguageTag("ru")))
                .isEqualTo("ru");
        assertThat(FormatUtils.resolveLanguageTag(null, Locale.ENGLISH))
                .isEqualTo("en");
        assertThat(FormatUtils.resolveLanguageTag(null, null)).isEqualTo("en");
    }

    @Test
    public void timeZoneOffsetsFormatHoursAndHalfHours() {
        assertThat(TimeZoneFormat.formatUtcOffset(180)).isEqualTo("UTC+3");
        assertThat(TimeZoneFormat.formatUtcOffset(330)).isEqualTo("UTC+5:30");
        assertThat(TimeZoneFormat.formatUtcOffset(0)).isEqualTo("UTC+0");
        assertThat(TimeZoneFormat.formatUtcOffset(-300)).isEqualTo("UTC-5");
        assertThat(TimeZoneFormat.formatUtcOffset(-210)).isEqualTo("UTC-3:30");
    }

    @Test
    public void catalogOffsetsUseCuratedZones() {
        assertThat(DiaryRepository.DEFAULT_TIME_ZONE_ID).isEqualTo("Europe/Moscow");
        assertThat(TimeZoneCatalog.utcOffset("Europe/Moscow")).isEqualTo("UTC+3");
        assertThat(TimeZoneCatalog.utcOffset("Asia/Dubai")).isEqualTo("UTC+4");
        assertThat(TimeZoneCatalog.utcOffset("Asia/Kolkata")).isEqualTo("UTC+5:30");
        assertThat(TimeZoneCatalog.utcOffset("America/Phoenix")).isEqualTo("UTC-7");
        assertThat(TimeZoneCatalog.utcOffset(null)).isEqualTo("UTC+0");
        assertThat(TimeZoneCatalog.utcOffset("")).isEqualTo("UTC+0");
    }

    @Test
    public void catalogContainsRequiredCities() {
        String[] required = {
                "Asia/Almaty", "Europe/Berlin", "Asia/Dubai", "Europe/London",
                "Europe/Moscow", "America/New_York", "Europe/Istanbul", "Asia/Tokyo"
        };
        for (String zoneId : required) {
            assertThat(TimeZoneCatalog.findOption(zoneId))
                    .as("zone %s", zoneId)
                    .isNotNull();
            assertThat(TimeZoneCatalog.findOption(zoneId).zoneId).isEqualTo(zoneId);
        }
        assertThat(TimeZoneCatalog.findOption("Mars/Olympus")).isNull();
        assertThat(TimeZoneCatalog.findOption(null)).isNull();
    }
}
