package me.sekval.utils;

import me.sekval.managers.LangManager;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Утилита форматирования времени для /token temp.
 *
 * Задача: дать возможность настраивать названия единиц времени в lang/*.yml
 * (и поддержать множественные формы, особенно для русского).
 *
 * В lang:
 *
 * time:
 *   locale: "ru" | "en"
 *   units:
 *     day:
 *       one: "день"
 *       few: "дня"
 *       many: "дней"
 *       other: "дней"
 *     hour:
 *       one: "час"
 *       few: "часа"
 *       many: "часов"
 *       other: "часов"
 *     minute:
 *       one: "минута"
 *       few: "минуты"
 *       many: "минут"
 *       other: "минут"
 *     second:
 *       one: "секунда"
 *       few: "секунды"
 *       many: "секунд"
 *       other: "секунд"
 */
public final class TimeUtil {

    private TimeUtil() {}

    /** Форматирует seconds в строку типа: "14 дней 5 часов 12 минут 45 секунд" */
    public static String formatDurationLocalized(LangManager lang, long totalSeconds) {
        if (totalSeconds <= 0) {
            return "0 " + unitWord(lang, "second", 0);
        }

        long seconds = totalSeconds;

        long days = seconds / 86400;
        seconds %= 86400;

        long hours = seconds / 3600;
        seconds %= 3600;

        long minutes = seconds / 60;
        seconds %= 60;

        long secs = seconds;

        Map<String, Long> parts = new LinkedHashMap<>();
        parts.put("day", days);
        parts.put("hour", hours);
        parts.put("minute", minutes);
        parts.put("second", secs);

        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Long> e : parts.entrySet()) {
            long value = e.getValue();
            if (value <= 0) continue;

            if (sb.length() > 0) sb.append(" ");
            sb.append(value).append(" ").append(unitWord(lang, e.getKey(), value));
        }

        if (sb.length() == 0) {
            sb.append("0 ").append(unitWord(lang, "second", 0));
        }

        return sb.toString();
    }

    private static String unitWord(LangManager lang, String unitKey, long n) {
        String locale = lang.getRaw("time.locale", "en");
        locale = locale.toLowerCase(Locale.ROOT);

        String form = pluralForm(locale, n);

        String path = "time.units." + unitKey + "." + form;

        String word = lang.getRaw(path, null);
        if (word == null) {
            word = lang.getRaw("time.units." + unitKey + ".other", unitKey);
        }
        return word;
    }

    /**
     * Возвращает форму one/few/many/other.
     * - Для ru: one/few/many
     * - Для остальных: one/other
     */
    private static String pluralForm(String locale, long n) {
        if ("ru".equals(locale) || locale.startsWith("ru_") || locale.startsWith("ru-")) {
            long mod10 = n % 10;
            long mod100 = n % 100;

            if (mod10 == 1 && mod100 != 11) return "one";
            if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return "few";
            return "many";
        }

        return (n == 1) ? "one" : "other";
    }
}
