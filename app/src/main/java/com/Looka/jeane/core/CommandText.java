package com.Looka.jeane.core;

import java.util.Locale;

public final class CommandText {

    private CommandText() {}

    public static String normalize(String text) {
        if (text == null) return "  ";
        String t = text.toLowerCase(Locale.ROOT);
        t = t.replaceAll("[\\u064B-\\u0652\\u0640]", "");
        t = t.replaceAll("[\\u0622\\u0623\\u0625]", "\u0627");
        t = t.replace('\u0649', '\u064A');
        t = t.replace('\u0629', '\u0647');
        t = t.replaceAll("[^\\p{L}\\p{N}\\s]", " ");
        t = t.replaceAll("\\s+", " ").trim();
        return " " + t + " ";
    }

    public static boolean containsAny(String normalizedText, String... words) {
        for (String w : words) {
            if (normalizedText.contains(" " + normalize(w).trim() + " ")) {
                return true;
            }
        }
        return false;
    }
}
