package ru.sugardiary.app;

import java.util.Calendar;
import java.util.TimeZone;

final class LocalTimeUtils {
    private LocalTimeUtils() {
    }

    /**
     * Converts local wall-clock fields in the app time zone to UTC millis.
     * Non-existent times during a DST gap shift forward by the gap length;
     * ambiguous times during an overlap resolve to the earlier occurrence.
     */
    static long resolveLocalTimestamp(TimeZone zone, int year, int month, int day,
                                      int hour, int minute) {
        Calendar wall = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        wall.clear();
        wall.set(year, month, day, hour, minute, 0);
        long wallMillis = wall.getTimeInMillis();
        long dayMillis = 24L * 60L * 60L * 1000L;
        int[] offsets = {
                zone.getOffset(wallMillis - 2 * dayMillis),
                zone.getOffset(wallMillis - dayMillis),
                zone.getOffset(wallMillis),
                zone.getOffset(wallMillis + dayMillis),
                zone.getOffset(wallMillis + 2 * dayMillis)
        };
        Long earliestValid = null;
        int minOffset = Integer.MAX_VALUE;
        for (int offset : offsets) {
            if (offset < minOffset) {
                minOffset = offset;
            }
            long candidate = wallMillis - offset;
            if (localFieldsMatch(zone, candidate, year, month, day, hour, minute)
                    && (earliestValid == null || candidate < earliestValid)) {
                earliestValid = candidate;
            }
        }
        if (earliestValid != null) {
            return earliestValid;
        }
        return wallMillis - minOffset;
    }

    private static boolean localFieldsMatch(TimeZone zone, long candidate, int year, int month,
                                            int day, int hour, int minute) {
        Calendar check = Calendar.getInstance(zone);
        check.setTimeInMillis(candidate);
        return check.get(Calendar.YEAR) == year
                && check.get(Calendar.MONTH) == month
                && check.get(Calendar.DAY_OF_MONTH) == day
                && check.get(Calendar.HOUR_OF_DAY) == hour
                && check.get(Calendar.MINUTE) == minute;
    }
}
