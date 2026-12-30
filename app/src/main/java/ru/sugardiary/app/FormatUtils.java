package ru.sugardiary.app;

import android.content.Context;
import android.os.LocaleList;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.TimeZone;

public final class FormatUtils {
    private FormatUtils() {
    }

    static String resolveLanguageTag(Locale appLocale, Locale defaultLocale) {
        Locale locale = appLocale != null ? appLocale : defaultLocale;
        return locale != null && "ru".equalsIgnoreCase(locale.getLanguage()) ? "ru" : "en";
    }

    public static Locale appLocale(Context context) {
        LocaleList locales = context.getResources().getConfiguration().getLocales();
        if (!locales.isEmpty()) {
            Locale locale = locales.get(0);
            if (locale != null) {
                return locale;
            }
        }
        return Locale.getDefault();
    }

    public static String formatNumber(double value) {
        return formatNumber(value, Locale.getDefault());
    }

    public static String formatNumber(double value, Locale locale) {
        DecimalFormat format = new DecimalFormat("0.#",
                DecimalFormatSymbols.getInstance(locale == null ? Locale.getDefault() : locale));
        return format.format(value);
    }

    public static String formatNumber(Context context, double value) {
        return formatNumber(value, appLocale(context));
    }

    public static String formatNumber1(double value) {
        return formatNumber1(value, Locale.getDefault());
    }

    public static String formatNumber1(double value, Locale locale) {
        DecimalFormat format = new DecimalFormat("0.0",
                DecimalFormatSymbols.getInstance(locale == null ? Locale.getDefault() : locale));
        return format.format(value);
    }

    public static String formatNumber1(Context context, double value) {
        return formatNumber1(value, appLocale(context));
    }

    public static Double parseNumber(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim().replace(',', '.');
        if (text.isEmpty()) {
            return null;
        }
        try {
            double value = Double.parseDouble(text);
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static final String DEFAULT_DATE_PATTERN = "dd.MM";
    private static final String DEFAULT_TIME_PATTERN = "HH:mm";

    static String formatDate(long timestamp, TimeZone timeZone, Locale locale) {
        return formatDate(timestamp, timeZone, locale, DEFAULT_DATE_PATTERN);
    }

    static String formatDate(long timestamp, TimeZone timeZone, Locale locale, String pattern) {
        return formatWithPattern(timestamp, timeZone, locale, pattern);
    }

    static String formatTime(long timestamp, TimeZone timeZone, Locale locale) {
        return formatTime(timestamp, timeZone, locale, DEFAULT_TIME_PATTERN);
    }

    static String formatTime(long timestamp, TimeZone timeZone, Locale locale, String pattern) {
        return formatWithPattern(timestamp, timeZone, locale, pattern);
    }

    private static String formatWithPattern(long timestamp, TimeZone timeZone, Locale locale,
                                            String pattern) {
        Locale resolvedLocale = locale == null ? Locale.getDefault() : locale;
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern, resolvedLocale);
        ZonedDateTime dateTime = Instant.ofEpochMilli(timestamp).atZone(timeZone.toZoneId());
        return formatter.format(dateTime);
    }

    static String formatDate(Context context, long timestamp, TimeZone timeZone) {
        return formatDate(timestamp, timeZone, appLocale(context),
                context.getString(R.string.date_format_short));
    }

    static String formatTime(Context context, long timestamp, TimeZone timeZone) {
        return formatTime(timestamp, timeZone, appLocale(context),
                context.getString(R.string.time_format_short));
    }

    static String formatDateTime(Context context, String dayLabel, long timestamp,
                                 TimeZone timeZone) {
        return context.getString(R.string.date_time_format, dayLabel,
                formatTime(context, timestamp, timeZone));
    }

    static String formatDateTime(Context context, long timestamp, TimeZone timeZone) {
        return formatDateTime(context, formatDate(context, timestamp, timeZone),
                timestamp, timeZone);
    }
}
