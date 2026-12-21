package com.Looka.jeane.overlay;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persists opt-in preference and parked edge position for FloatingOrbService.
 * Strictly OFF by default.
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public final class FloatingOrbPrefs {

    private static final String PREFS_NAME = "jeanne_floating_orb";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_EDGE_RIGHT = "edge_right";
    private static final String KEY_POS_Y = "pos_y";

    private FloatingOrbPrefs() {}

    public static boolean isEnabled(Context context) {
        if (context == null) return false;
        return prefs(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        if (context == null) return;
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static boolean isParkedRight(Context context) {
        if (context == null) return true;
        return prefs(context).getBoolean(KEY_EDGE_RIGHT, true);
    }

    public static int getSavedY(Context context, int defaultY) {
        if (context == null) return defaultY;
        return prefs(context).getInt(KEY_POS_Y, defaultY);
    }

    public static void savePosition(Context context, boolean edgeRight, int yPx) {
        if (context == null) return;
        prefs(context).edit()
            .putBoolean(KEY_EDGE_RIGHT, edgeRight)
            .putInt(KEY_POS_Y, yPx)
            .apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
