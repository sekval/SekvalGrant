package me.sekval.utils;

import net.md_5.bungee.api.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ColorUtil {

    private static final Pattern HEX_PATTERN = Pattern.compile("(?i)&?#([0-9a-f]{6})"); // "#RRGGBB" или "&#RRGGBB"
    private static final Pattern AMP_HEX_PATTERN = Pattern.compile("(?i)&\\#([0-9a-f]{6})"); // "&#RRGGBB"

    private ColorUtil() {}

    public static String color(String text) {
        if (text == null) return null;

        // 1) поддержка &#RRGGBB
        text = translateAmpHex(text);

        // 2) поддержка #RRGGBB (опционально, но удобно)
        text = translatePlainHex(text);

        // 3) стандартные &-коды
        text = ChatColor.translateAlternateColorCodes('&', text);

        return text;
    }

    private static String translateAmpHex(String text) {
        Matcher matcher = AMP_HEX_PATTERN.matcher(text);
        StringBuffer buffer = new StringBuffer();

        while (matcher.find()) {
            String hex = matcher.group(1);
            matcher.appendReplacement(buffer, ChatColor.of("#" + hex).toString());
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private static String translatePlainHex(String text) {
        // Чтобы не ломать обычные строки с #, обработаем только если есть # и рядом 6 hex символов
        Matcher matcher = HEX_PATTERN.matcher(text);
        StringBuffer buffer = new StringBuffer();

        while (matcher.find()) {
            String hex = matcher.group(1);
            matcher.appendReplacement(buffer, ChatColor.of("#" + hex).toString());
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }
}