package com.Looka.jeane.wake;

import android.content.Context;
import android.content.SharedPreferences;
import com.Looka.jeane.core.AppLanguage;

/**
 * Persists user opt-in state (OFF by default) and active UI language
 * for the optional always-listening WakeWordService.
 * Pure Java, zero external libraries.
 */
public final class WakeWordPrefs {

    private static final String PREFS_NAME = "jeanne_wake_word_prefs";
    private static final String KEY_ENABLED = "wake_enabled";
    private static final String KEY_LANG = "wake_lang_code";
    private static final String KEY_BATTERY_HINT_SHOWN = "wake_battery_hint_shown";

    private WakeWordPrefs() {}

    public static boolean isEnabled(Context context) {
        if (context == null) return false;
        SharedPreferences prefs = context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        if (context == null) return;
        SharedPreferences prefs = context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static boolean hasShownBatteryHint(Context context) {
        if (context == null) return false;
        SharedPreferences prefs = context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_BATTERY_HINT_SHOWN, false);
    }

    public static void setBatteryHintShown(Context context, boolean shown) {
        if (context == null) return;
        SharedPreferences prefs = context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_BATTERY_HINT_SHOWN, shown).apply();
    }

    public static AppLanguage getLanguage(Context context) {
        if (context == null) return AppLanguage.ARABIC;
        SharedPreferences prefs = context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String code = prefs.getString(KEY_LANG, "ar");
        AppLanguage mapped = AppLanguage.fromTag(code);
        return mapped != null ? mapped : AppLanguage.ARABIC;
    }

    public static void setLanguage(Context context, AppLanguage language) {
        if (context == null || language == null) return;
        SharedPreferences prefs = context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_LANG, language.getCode()).apply();
    }
}
