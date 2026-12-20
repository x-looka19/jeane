package com.Looka.jeane.wake;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import com.Looka.jeane.core.AppLanguage;

/**
 * Coordinates WakeWordService pause/resume/language signals, lock-screen
 * wake flags, keyguard lock checks, and battery optimization guidance.
 */
public final class WakeWordCoordinator {

    private WakeWordCoordinator() {
    }

    public static void pauseIfNeeded(Context context) {
        if (context == null) return;
        if (WakeWordPrefs.isEnabled(context) || WakeWordService.isRunning()) {
            WakeWordService.sendControlAction(context, WakeWordService.ACTION_PAUSE);
        }
    }

    public static void resumeIfNeeded(
        Context context,
        boolean isListening,
        String activeUtteranceId,
        boolean isSpeaking
    ) {
        if (context == null) return;
        if (WakeWordPrefs.isEnabled(context)
                && !isListening
                && activeUtteranceId == null
                && !isSpeaking) {
            WakeWordService.sendControlAction(context, WakeWordService.ACTION_RESUME);
        }
    }

    public static void sendResumeIfEnabled(Context context) {
        if (context == null) return;
        if (WakeWordPrefs.isEnabled(context)) {
            WakeWordService.sendControlAction(context, WakeWordService.ACTION_RESUME);
        }
    }

    public static void sendPause(Context context) {
        if (context == null) return;
        WakeWordService.sendControlAction(context, WakeWordService.ACTION_PAUSE);
    }

    public static void updateLanguage(Context context, AppLanguage language) {
        if (context == null) return;
        WakeWordService.updateLanguage(context, language);
    }

    public static boolean isDeviceLocked(Context context) {
        if (context == null) return false;
        try {
            KeyguardManager km = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isKeyguardLocked();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    public static void applyLockScreenWakeFlags(Activity activity, boolean enable) {
        if (activity == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            activity.setShowWhenLocked(enable);
            activity.setTurnScreenOn(enable);
        } else {
            Window window = activity.getWindow();
            if (window == null) return;
            if (enable) {
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                );
            } else {
                window.clearFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                );
            }
        }
    }

    public static void maybeShowBatteryOptimizationHint(
        final Activity activity,
        final AppLanguage uiLang
    ) {
        if (activity == null
                || WakeWordPrefs.hasShownBatteryHint(activity)
                || activity.isFinishing()
                || activity.isDestroyed()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) activity.getSystemService(Context.POWER_SERVICE);
            if (pm != null && pm.isIgnoringBatteryOptimizations(activity.getPackageName())) {
                WakeWordPrefs.setBatteryHintShown(activity, true);
                return;
            }
        }
        WakeWordPrefs.setBatteryHintShown(activity, true);

        final AppLanguage lang = uiLang != null ? uiLang : AppLanguage.ARABIC;
        final int layoutDir = (lang == AppLanguage.ARABIC)
            ? View.LAYOUT_DIRECTION_RTL
            : View.LAYOUT_DIRECTION_LTR;

        String title;
        String msg;
        String openLabel;
        String laterLabel;
        if (lang == AppLanguage.ENGLISH) {
            title = "Keep Listening With Screen Off";
            msg = "To prevent Android from stopping wake-word listening when the screen is off, you can disable battery optimization for JEANNE.";
            openLabel = "Open Settings";
            laterLabel = "Later";
        } else if (lang == AppLanguage.JAPANESE) {
            title = "画面オフ時も待機を維持";
            msg = "画面オフ時にシステムが待機サービスを止めないように、JEANNEのバッテリー最適化を無効にできます。";
            openLabel = "設定を開く";
            laterLabel = "あとで";
        } else {
            title = "الحفاظ على الاستماع عند إطفاء الشاشة";
            msg = "حتى لا يوقف النظام خدمة كلمة التنبيه عند قفل الهاتف، يمكنك استثناء JEANNE من تحسين البطارية.";
            openLabel = "فتح الإعدادات";
            laterLabel = "لاحقاً";
        }

        final AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton(openLabel, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    try {
                        Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                        activity.startActivity(intent);
                    } catch (RuntimeException ignored) {}
                }
            })
            .setNegativeButton(laterLabel, null)
            .create();

        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                Window window = dialog.getWindow();
                if (window != null && window.getDecorView() != null) {
                    window.getDecorView().setLayoutDirection(layoutDir);
                }
            }
        });

        dialog.show();
    }
}
