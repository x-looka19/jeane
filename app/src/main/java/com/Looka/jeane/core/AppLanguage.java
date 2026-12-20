package com.Looka.jeane.core;

import java.util.Locale;

public enum AppLanguage {
    ARABIC("ar", "ar-DZ", new Locale("ar"), "العربية", true),
    ENGLISH("en", "en-US", Locale.US, "English", false),
    JAPANESE("ja", "ja-JP", Locale.JAPAN, "日本語", false);

    private final String code;
    private final String speechTag;
    private final Locale ttsLocale;
    private final String displayName;
    private final boolean rtl;

    AppLanguage(String code, String speechTag, Locale ttsLocale, String displayName, boolean rtl) {
        this.code = code;
        this.speechTag = speechTag;
        this.ttsLocale = ttsLocale;
        this.displayName = displayName;
        this.rtl = rtl;
    }

    public String getCode() {
        return code;
    }

    public String getSpeechTag() {
        return speechTag;
    }

    public Locale getTtsLocale() {
        return ttsLocale;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isRtl() {
        return rtl;
    }

    public static AppLanguage fromTag(String tag) {
        if (tag == null) return null;
        String lower = tag.toLowerCase(Locale.ROOT).trim();
        if (lower.startsWith("ar")) return ARABIC;
        if (lower.startsWith("ja")) return JAPANESE;
        if (lower.startsWith("en")) return ENGLISH;
        return null;
    }

    public static AppLanguage detectFromText(String text, AppLanguage fallback) {
        if (text == null) return fallback;
        boolean hasArabic = false;
        boolean hasLatin = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= '\u3040' && c <= '\u309F')
                    || (c >= '\u30A0' && c <= '\u30FF')
                    || (c >= '\u31F0' && c <= '\u31FF')
                    || (c >= '\u4E00' && c <= '\u9FFF')) {
                return JAPANESE;
            }
            if ((c >= '\u0600' && c <= '\u06FF')
                    || (c >= '\u0750' && c <= '\u077F')
                    || (c >= '\u08A0' && c <= '\u08FF')) {
                hasArabic = true;
            } else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) {
                hasLatin = true;
            }
        }

        if (hasArabic) return ARABIC;
        if (hasLatin) return ENGLISH;
        return fallback;
    }
}
