package com.Looka.jeane.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.widget.RemoteViews;
import com.Looka.jeane.MainActivity;
import com.Looka.jeane.R;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.AssistantMode;
import com.Looka.jeane.wake.WakeWordPrefs;
import com.Looka.jeane.wake.WakeWordService;

/**
 * Event-driven Home Screen Widget for JEANNE (zero periodic polling).
 * Displays active mode, wake-word listening status, last reply preview,
 * and a quick microphone action launching active voice listening.
 * Pure Java, zero lambdas, zero Firebase dependencies, zero external libraries.
 */
public class JeanneWidgetProvider extends AppWidgetProvider {

    public static final String EXTRA_START_VOICE_FROM_WIDGET =
        "com.Looka.jeane.EXTRA_START_VOICE_FROM_WIDGET";

    private static final String PREFS_NAME = "jeanne_widget_state";
    private static final String KEY_LANG_CODE = "lang_code";
    private static final String KEY_MODE_NAME = "mode_name";
    private static final String KEY_LAST_REPLY = "last_reply";

    private static final int MAX_REPLY_CHARS = 110;
    private static final int COLOR_WAKE_ON = Color.rgb(98, 214, 255);
    private static final int COLOR_WAKE_OFF = Color.rgb(140, 168, 208);

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        if (context == null || appWidgetManager == null || appWidgetIds == null) return;
        for (int i = 0; i < appWidgetIds.length; i++) {
            updateWidgetInstance(context, appWidgetManager, appWidgetIds[i]);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (context == null || intent == null) return;
        String action = intent.getAction();
        if (AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(action)
                || WakeWordService.ACTION_STATE_CHANGED.equals(action)) {
            refreshAll(context);
        }
    }

    public static void saveSnapshot(Context context, AppLanguage lang, AssistantMode mode) {
        if (context == null) return;
        SharedPreferences.Editor ed = prefs(context).edit();
        if (lang != null) {
            ed.putString(KEY_LANG_CODE, lang.getCode());
        }
        if (mode != null) {
            ed.putString(KEY_MODE_NAME, mode.name());
        }
        ed.apply();
    }

    public static void saveSnapshot(
        Context context,
        AppLanguage lang,
        AssistantMode mode,
        String lastReply
    ) {
        if (context == null) return;
        SharedPreferences.Editor ed = prefs(context).edit();
        if (lang != null) {
            ed.putString(KEY_LANG_CODE, lang.getCode());
        }
        if (mode != null) {
            ed.putString(KEY_MODE_NAME, mode.name());
        }
        if (lastReply != null) {
            ed.putString(KEY_LAST_REPLY, sanitizeReply(lastReply));
        }
        ed.apply();
    }

    public static void clearLastReply(Context context) {
        if (context == null) return;
        prefs(context).edit().remove(KEY_LAST_REPLY).apply();
    }

    public static void refreshAll(Context context) {
        if (context == null) return;
        Context appCtx = context.getApplicationContext();
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(appCtx);
            ComponentName component = new ComponentName(appCtx, JeanneWidgetProvider.class);
            int[] ids = manager.getAppWidgetIds(component);
            if (ids == null || ids.length == 0) return;
            for (int i = 0; i < ids.length; i++) {
                updateWidgetInstance(appCtx, manager, ids[i]);
            }
        } catch (RuntimeException ignored) {}
    }

    private static void updateWidgetInstance(
        Context context,
        AppWidgetManager appWidgetManager,
        int appWidgetId
    ) {
        SharedPreferences sp = prefs(context);
        AppLanguage lang = resolveLanguage(sp.getString(KEY_LANG_CODE, null));
        AssistantMode mode = resolveMode(sp.getString(KEY_MODE_NAME, null));
        String lastReply = sp.getString(KEY_LAST_REPLY, "");
        boolean wakeOn = WakeWordPrefs.isEnabled(context) || WakeWordService.isRunning();

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_jeanne);
        views.setTextViewText(R.id.widget_title, "JEANNE");
        views.setTextViewText(R.id.widget_mode_badge, mode.getShortBadge(lang));

        String wakeText = wakeOn
            ? text(lang, "● مفعّل", "● ON", "● ON")
            : text(lang, "○ متوقف", "○ OFF", "○ OFF");
        views.setTextViewText(R.id.widget_wake_status, wakeText);
        views.setTextColor(R.id.widget_wake_status, wakeOn ? COLOR_WAKE_ON : COLOR_WAKE_OFF);

        String subtitle = (lastReply != null && !lastReply.trim().isEmpty())
            ? lastReply.trim()
            : text(
                lang,
                "اضغط على الميكروفون أو البطاقة لبدء المساعدة.",
                "Tap the mic or card to talk with JEANNE.",
                "マイクまたはカードをタップして話しかけてください。"
            );
        views.setTextViewText(R.id.widget_subtitle, subtitle);
        views.setContentDescription(
            R.id.widget_mic_button,
            text(lang, "التحدث مع JEANNE", "Talk to JEANNE", "JEANNEと話す")
        );

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }

        // Card tap opens MainActivity normally
        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPending = PendingIntent.getActivity(context, 1101, openIntent, piFlags);
        views.setOnClickPendingIntent(R.id.widget_root, openPending);

        // Quick mic button opens MainActivity and starts active voice listening
        Intent micIntent = new Intent(context, MainActivity.class);
        micIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        micIntent.putExtra(EXTRA_START_VOICE_FROM_WIDGET, true);
        PendingIntent micPending = PendingIntent.getActivity(context, 1102, micIntent, piFlags);
        views.setOnClickPendingIntent(R.id.widget_mic_button, micPending);

        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static AppLanguage resolveLanguage(String code) {
        if ("en".equalsIgnoreCase(code)) return AppLanguage.ENGLISH;
        if ("ja".equalsIgnoreCase(code)) return AppLanguage.JAPANESE;
        return AppLanguage.ARABIC;
    }

    private static AssistantMode resolveMode(String name) {
        if (name == null || name.isEmpty()) return AssistantMode.NORMAL;
        try {
            return AssistantMode.valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return AssistantMode.NORMAL;
        }
    }

    private static String sanitizeReply(String raw) {
        String s = raw.replace("```", " ")
            .replace("`", "")
            .replace("**", "")
            .replace("*", "")
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replaceAll("\\s+", " ")
            .trim();
        if (s.length() > MAX_REPLY_CHARS) {
            return s.substring(0, MAX_REPLY_CHARS - 1).trim() + "…";
        }
        return s;
    }

    private static String text(AppLanguage lang, String ar, String en, String ja) {
        if (lang == AppLanguage.ENGLISH) return en;
        if (lang == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
