package com.Looka.jeane.wake;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

/**
 * Restarts WakeWordService after device reboot only when the user previously
 * enabled it. Handles Android 12+ background foreground-service restrictions safely.
 * Pure Java, zero external libraries.
 */
public class WakeWordBootReceiver extends BroadcastReceiver {

    private static final String TAG = "WakeWordBootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        if (!WakeWordPrefs.isEnabled(context)) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            WakeWordPrefs.setEnabled(context, false);
            return;
        }

        try {
            WakeWordService.startService(context, WakeWordPrefs.getLanguage(context));
        } catch (RuntimeException e) {
            // Android 12+ may restrict starting microphone foreground services from boot.
            Log.w(TAG, "Skipped auto-start on boot due to OS restriction", e);
        }
    }
}
