package ru.sugardiary.app;

import java.util.Locale;

/**
 * Formats UTC offsets like "UTC+3" or "UTC+5:30".
 */
final class TimeZoneFormat {

    private TimeZoneFormat() {
    }

    static String formatUtcOffset(int offsetMinutes) {
        String sign = offsetMinutes >= 0 ? "+" : "-";
        int absoluteMinutes = Math.abs(offsetMinutes);
        int hours = absoluteMinutes / 60;
        int minutes = absoluteMinutes % 60;
        return minutes == 0
                ? String.format(Locale.US, "UTC%s%d", sign, hours)
                : String.format(Locale.US, "UTC%s%d:%02d", sign, hours, minutes);
    }
}
