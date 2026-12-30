package ru.sugardiary.app;

import android.content.Context;

import java.text.Collator;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Curated list of cities and their time zones shown in the settings picker.
 */
public final class TimeZoneCatalog {

    public static final class Option {
        public final String zoneId;
        public final int nameRes;

        Option(String zoneId, int nameRes) {
            this.zoneId = zoneId;
            this.nameRes = nameRes;
        }
    }

    private static final Option[] OPTIONS = {
            new Option("Asia/Almaty", R.string.tz_city_almaty),
            new Option("Europe/Amsterdam", R.string.tz_city_amsterdam),
            new Option("Europe/Athens", R.string.tz_city_athens),
            new Option("Asia/Baku", R.string.tz_city_baku),
            new Option("Asia/Bangkok", R.string.tz_city_bangkok),
            new Option("Europe/Berlin", R.string.tz_city_berlin),
            new Option("Asia/Bishkek", R.string.tz_city_bishkek),
            new Option("America/Argentina/Buenos_Aires", R.string.tz_city_buenos_aires),
            new Option("Europe/Warsaw", R.string.tz_city_warsaw),
            new Option("Asia/Vladivostok", R.string.tz_city_vladivostok),
            new Option("Asia/Kolkata", R.string.tz_city_delhi),
            new Option("Asia/Dubai", R.string.tz_city_dubai),
            new Option("Asia/Yekaterinburg", R.string.tz_city_yekaterinburg),
            new Option("Asia/Yerevan", R.string.tz_city_yerevan),
            new Option("Africa/Cairo", R.string.tz_city_cairo),
            new Option("Europe/Kaliningrad", R.string.tz_city_kaliningrad),
            new Option("Europe/Kiev", R.string.tz_city_kyiv),
            new Option("Europe/Lisbon", R.string.tz_city_lisbon),
            new Option("Europe/London", R.string.tz_city_london),
            new Option("America/Los_Angeles", R.string.tz_city_los_angeles),
            new Option("Europe/Madrid", R.string.tz_city_madrid),
            new Option("Europe/Minsk", R.string.tz_city_minsk),
            new Option("Europe/Moscow", R.string.tz_city_moscow),
            new Option("Asia/Novosibirsk", R.string.tz_city_novosibirsk),
            new Option("America/New_York", R.string.tz_city_new_york),
            new Option("Europe/Paris", R.string.tz_city_paris),
            new Option("Asia/Shanghai", R.string.tz_city_beijing),
            new Option("Europe/Rome", R.string.tz_city_rome),
            new Option("America/Sao_Paulo", R.string.tz_city_sao_paulo),
            new Option("Asia/Seoul", R.string.tz_city_seoul),
            new Option("Asia/Singapore", R.string.tz_city_singapore),
            new Option("Australia/Sydney", R.string.tz_city_sydney),
            new Option("Europe/Istanbul", R.string.tz_city_istanbul),
            new Option("Asia/Tashkent", R.string.tz_city_tashkent),
            new Option("Asia/Tbilisi", R.string.tz_city_tbilisi),
            new Option("Asia/Tokyo", R.string.tz_city_tokyo),
            new Option("America/Toronto", R.string.tz_city_toronto),
            new Option("Europe/Helsinki", R.string.tz_city_helsinki),
            new Option("America/Chicago", R.string.tz_city_chicago),
            new Option("Asia/Riyadh", R.string.tz_city_riyadh)
    };

    private TimeZoneCatalog() {
    }

    public static List<Option> sortedOptions(Context context) {
        List<Option> result = new ArrayList<>();
        Collections.addAll(result, OPTIONS);
        Locale locale = FormatUtils.appLocale(context);
        final Collator collator = Collator.getInstance(locale);
        Collections.sort(result, (a, b) -> collator.compare(
                context.getString(a.nameRes), context.getString(b.nameRes)));
        return result;
    }

    public static Option findOption(String zoneId) {
        if (zoneId == null) {
            return null;
        }
        for (Option option : OPTIONS) {
            if (option.zoneId.equals(zoneId)) {
                return option;
            }
        }
        return null;
    }

    public static String displayName(Context context, String zoneId) {
        Option option = findOption(zoneId);
        return option == null ? null : context.getString(option.nameRes);
    }

    static List<Option> options() {
        List<Option> result = new ArrayList<>();
        Collections.addAll(result, OPTIONS);
        return Collections.unmodifiableList(result);
    }

    public static String utcOffset(String zoneId) {
        return utcOffset(zoneId, Instant.now());
    }

    public static String utcOffset(String zoneId, Instant instant) {
        if (zoneId == null || zoneId.trim().isEmpty()) {
            return TimeZoneFormat.formatUtcOffset(0);
        }
        ZoneId zone;
        try {
            zone = ZoneId.of(zoneId);
        } catch (DateTimeException e) {
            return TimeZoneFormat.formatUtcOffset(0);
        }
        Instant moment = instant == null ? Instant.now() : instant;
        ZoneOffset offset = zone.getRules().getOffset(moment);
        return TimeZoneFormat.formatUtcOffset(offset.getTotalSeconds() / 60);
    }
}
