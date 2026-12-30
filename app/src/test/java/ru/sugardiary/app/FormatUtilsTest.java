package ru.sugardiary.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import java.util.Locale;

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
}
