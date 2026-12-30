package ru.sugardiary.app;

import android.icu.text.TimeZoneNames;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/**
 * Formats a time zone row subtitle like "UTC+3 · Москва".
 */
final class TimeZoneFormat {

    private static final Map<String, String> RU_CITIES = new HashMap<>();

    static {
        RU_CITIES.put("Europe/Moscow", "Москва");
        RU_CITIES.put("Europe/Kaliningrad", "Калининград");
        RU_CITIES.put("Europe/Samara", "Самара");
        RU_CITIES.put("Europe/Volgograd", "Волгоград");
        RU_CITIES.put("Europe/Saratov", "Саратов");
        RU_CITIES.put("Europe/Astrakhan", "Астрахань");
        RU_CITIES.put("Europe/Ulyanovsk", "Ульяновск");
        RU_CITIES.put("Asia/Yekaterinburg", "Екатеринбург");
        RU_CITIES.put("Asia/Omsk", "Омск");
        RU_CITIES.put("Asia/Novosibirsk", "Новосибирск");
        RU_CITIES.put("Asia/Barnaul", "Барнаул");
        RU_CITIES.put("Asia/Tomsk", "Томск");
        RU_CITIES.put("Asia/Novokuznetsk", "Новокузнецк");
        RU_CITIES.put("Asia/Krasnoyarsk", "Красноярск");
        RU_CITIES.put("Asia/Irkutsk", "Иркутск");
        RU_CITIES.put("Asia/Chita", "Чита");
        RU_CITIES.put("Asia/Yakutsk", "Якутск");
        RU_CITIES.put("Asia/Khandyga", "Хандыга");
        RU_CITIES.put("Asia/Vladivostok", "Владивосток");
        RU_CITIES.put("Asia/Ust-Nera", "Усть-Нера");
        RU_CITIES.put("Asia/Magadan", "Магадан");
        RU_CITIES.put("Asia/Sakhalin", "Южно-Сахалинск");
        RU_CITIES.put("Asia/Srednekolymsk", "Среднеколымск");
        RU_CITIES.put("Asia/Kamchatka", "Петропавловск-Камчатский");
        RU_CITIES.put("Asia/Anadyr", "Анадырь");
        RU_CITIES.put("Europe/Berlin", "Берлин");
        RU_CITIES.put("Europe/London", "Лондон");
        RU_CITIES.put("Europe/Paris", "Париж");
        RU_CITIES.put("Europe/Rome", "Рим");
        RU_CITIES.put("Europe/Madrid", "Мадрид");
        RU_CITIES.put("Europe/Lisbon", "Лиссабон");
        RU_CITIES.put("Europe/Warsaw", "Варшава");
        RU_CITIES.put("Europe/Kyiv", "Киев");
        RU_CITIES.put("Europe/Kiev", "Киев");
        RU_CITIES.put("Europe/Minsk", "Минск");
        RU_CITIES.put("Europe/Chisinau", "Кишинёв");
        RU_CITIES.put("Europe/Kishinev", "Кишинёв");
        RU_CITIES.put("Europe/Riga", "Рига");
        RU_CITIES.put("Europe/Vilnius", "Вильнюс");
        RU_CITIES.put("Europe/Tallinn", "Таллин");
        RU_CITIES.put("Europe/Helsinki", "Хельсинки");
        RU_CITIES.put("Europe/Stockholm", "Стокгольм");
        RU_CITIES.put("Europe/Oslo", "Осло");
        RU_CITIES.put("Europe/Copenhagen", "Копенгаген");
        RU_CITIES.put("Europe/Amsterdam", "Амстердам");
        RU_CITIES.put("Europe/Brussels", "Брюссель");
        RU_CITIES.put("Europe/Vienna", "Вена");
        RU_CITIES.put("Europe/Prague", "Прага");
        RU_CITIES.put("Europe/Budapest", "Будапешт");
        RU_CITIES.put("Europe/Bucharest", "Бухарест");
        RU_CITIES.put("Europe/Sofia", "София");
        RU_CITIES.put("Europe/Belgrade", "Белград");
        RU_CITIES.put("Europe/Athens", "Афины");
        RU_CITIES.put("Europe/Istanbul", "Стамбул");
        RU_CITIES.put("Asia/Istanbul", "Стамбул");
        RU_CITIES.put("Asia/Almaty", "Алматы");
        RU_CITIES.put("Asia/Aqtobe", "Актобе");
        RU_CITIES.put("Asia/Atyrau", "Атырау");
        RU_CITIES.put("Asia/Oral", "Уральск");
        RU_CITIES.put("Asia/Qyzylorda", "Кызылорда");
        RU_CITIES.put("Asia/Tashkent", "Ташкент");
        RU_CITIES.put("Asia/Bishkek", "Бишкек");
        RU_CITIES.put("Asia/Dushanbe", "Душанбе");
        RU_CITIES.put("Asia/Ashgabat", "Ашхабад");
        RU_CITIES.put("Asia/Tbilisi", "Тбилиси");
        RU_CITIES.put("Asia/Yerevan", "Ереван");
        RU_CITIES.put("Asia/Baku", "Баку");
        RU_CITIES.put("Asia/Dubai", "Дубай");
        RU_CITIES.put("Asia/Tehran", "Тегеран");
        RU_CITIES.put("Asia/Kabul", "Кабул");
        RU_CITIES.put("Asia/Karachi", "Карачи");
        RU_CITIES.put("Asia/Kolkata", "Калькутта");
        RU_CITIES.put("Asia/Delhi", "Дели");
        RU_CITIES.put("Asia/Bangkok", "Бангкок");
        RU_CITIES.put("Asia/Shanghai", "Шанхай");
        RU_CITIES.put("Asia/Hong_Kong", "Гонконг");
        RU_CITIES.put("Asia/Singapore", "Сингапур");
        RU_CITIES.put("Asia/Tokyo", "Токио");
        RU_CITIES.put("Asia/Seoul", "Сеул");
        RU_CITIES.put("America/New_York", "Нью-Йорк");
        RU_CITIES.put("America/Chicago", "Чикаго");
        RU_CITIES.put("America/Denver", "Денвер");
        RU_CITIES.put("America/Los_Angeles", "Лос-Анджелес");
        RU_CITIES.put("America/Anchorage", "Анкоридж");
        RU_CITIES.put("America/Toronto", "Торонто");
        RU_CITIES.put("America/Vancouver", "Ванкувер");
        RU_CITIES.put("America/Mexico_City", "Мехико");
        RU_CITIES.put("America/Sao_Paulo", "Сан-Паулу");
        RU_CITIES.put("America/Argentina/Buenos_Aires", "Буэнос-Айрес");
        RU_CITIES.put("Australia/Sydney", "Сидней");
        RU_CITIES.put("Pacific/Auckland", "Окленд");
        RU_CITIES.put("Africa/Cairo", "Каир");
        RU_CITIES.put("Africa/Johannesburg", "Йоханнесбург");
        RU_CITIES.put("Africa/Lagos", "Лагос");
        RU_CITIES.put("Africa/Nairobi", "Найроби");
    }

    private TimeZoneFormat() {
    }

    static String subtitle(String timeZoneId, boolean russian) {
        if (timeZoneId == null || timeZoneId.trim().isEmpty()) {
            return formatUtcOffset(0);
        }
        TimeZone zone = TimeZone.getTimeZone(timeZoneId);
        long now = System.currentTimeMillis();
        int offsetMinutes = (int) TimeUnit.MILLISECONDS.toMinutes(zone.getOffset(now));
        String offset = formatUtcOffset(offsetMinutes);
        String city = cityName(timeZoneId, russian);
        return city == null ? offset : offset + " · " + city;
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

    private static String cityName(String timeZoneId, boolean russian) {
        if (timeZoneId == null || timeZoneId.isEmpty()) {
            return null;
        }
        String canonicalId = android.icu.util.TimeZone.getCanonicalID(timeZoneId);
        if (canonicalId == null || canonicalId.isEmpty()) {
            canonicalId = timeZoneId;
        }
        if (russian) {
            String localized = RU_CITIES.get(canonicalId);
            if (localized == null) {
                localized = RU_CITIES.get(timeZoneId);
            }
            if (localized != null) {
                return localized;
            }
        }
        if (isServiceZone(canonicalId)) {
            return null;
        }
        Locale locale = Locale.forLanguageTag(russian ? "ru" : "en");
        try {
            TimeZoneNames names = TimeZoneNames.getInstance(locale);
            String displayName = names.getDisplayName(canonicalId,
                    TimeZoneNames.NameType.EXEMPLAR_LOCATION, System.currentTimeMillis());
            if (displayName != null && !displayName.isEmpty()) {
                return displayName;
            }
        } catch (RuntimeException ignored) {
            // Fall back to the city part of the identifier below.
        }
        int slash = canonicalId.lastIndexOf('/');
        String city = slash >= 0 ? canonicalId.substring(slash + 1) : canonicalId;
        return city.replace('_', ' ');
    }

    private static boolean isServiceZone(String id) {
        return !id.contains("/") || id.startsWith("Etc/");
    }
}
