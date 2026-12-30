package ru.sugardiary.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Locale;

public class FormatUtilsTest {

    @Test
    public void parseNumberAcceptsDotAndComma() {
        assertEquals(12.5, FormatUtils.parseNumber("12.5"), 0.0);
        assertEquals(12.5, FormatUtils.parseNumber("12,5"), 0.0);
        assertEquals(7.0, FormatUtils.parseNumber("  7  "), 0.0);
        assertEquals(0.0, FormatUtils.parseNumber("0"), 0.0);
    }

    @Test
    public void parseNumberRejectsBlankAndInvalidValues() {
        assertNull(FormatUtils.parseNumber(null));
        assertNull(FormatUtils.parseNumber(""));
        assertNull(FormatUtils.parseNumber("   "));
        assertNull(FormatUtils.parseNumber("abc"));
        assertNull(FormatUtils.parseNumber("NaN"));
        assertNull(FormatUtils.parseNumber("Infinity"));
        assertNull(FormatUtils.parseNumber("-Infinity"));
    }

    @Test
    public void formatNumberUsesLocaleDecimalSeparator() {
        assertEquals("5", FormatUtils.formatNumber(5.0, Locale.US));
        assertEquals("5.5", FormatUtils.formatNumber(5.5, Locale.US));
        assertEquals("5,5", FormatUtils.formatNumber(5.5, Locale.GERMANY));
    }
}
