package ru.sugardiary.app;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.TimeZone;

final class LocalTimeUtils {
    private LocalTimeUtils() {
    }

    /**
     * Converts local wall-clock fields in the app time zone to UTC millis.
     * Uses the ISO Gregorian calendar regardless of the device calendar.
     * Non-existent times during a DST gap shift forward by the gap length;
     * ambiguous times during an overlap resolve to the earlier occurrence.
     */
    static long resolveLocalTimestamp(TimeZone zone, int year, int month, int day,
                                      int hour, int minute) {
        ZoneId zoneId = zone.toZoneId();
        return LocalDateTime.of(year, month + 1, day, hour, minute)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli();
    }

    /**
     * Local start of the date containing the Unix epoch in the given zone.
     * Used as the DatePicker minimum so the boundary day can still offer
     * times at or after the epoch.
     */
    static long minSelectableDateMillis(TimeZone zone) {
        return minSelectableDateMillis(zone, zone);
    }

    /**
     * Start of the epoch boundary date (taken in the app zone) in the zone
     * used by the platform DatePicker. DatePicker interprets its minimum
     * millis in the device default zone, so the date must be re-anchored there.
     */
    static long minSelectableDateMillis(TimeZone appZone, TimeZone pickerZone) {
        LocalDate boundaryDate = Instant.EPOCH.atZone(appZone.toZoneId()).toLocalDate();
        return boundaryDate.atStartOfDay(pickerZone.toZoneId())
                .toInstant()
                .toEpochMilli();
    }
}
