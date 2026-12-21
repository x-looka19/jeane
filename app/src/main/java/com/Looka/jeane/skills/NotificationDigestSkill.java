package com.Looka.jeane.skills;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Build;
import android.view.View;
import android.view.Window;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;
import com.Looka.jeane.notify.JeanneNotificationListenerService;
import com.Looka.jeane.notify.NotificationDigestStore;

/**
 * Reads or summarizes recent transient notifications kept in memory by
 * {@link JeanneNotificationListenerService}. Strictly sensitive when locked.
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public class NotificationDigestSkill implements Skill {

    private boolean pendingOpenSettingsPrompt = false;
    private String pendingAiDigestPrompt = null;

    public boolean consumePendingOpenSettingsPrompt() {
        boolean val = pendingOpenSettingsPrompt;
        pendingOpenSettingsPrompt = false;
        return val;
    }

    public String consumePendingAiDigestPrompt() {
        String prompt = pendingAiDigestPrompt;
        pendingAiDigestPrompt = null;
        return prompt;
    }

    @Override
    public boolean canHandle(String normalized) {
        if (normalized == null || normalized.trim().isEmpty()) return false;
        return isSummarizeCommand(normalized) || isReadCommand(normalized);
    }

    @Override
    public String execute(Context context, String rawCommand, String normalized, AppLanguage language) {
        pendingOpenSettingsPrompt = false;
        pendingAiDigestPrompt = null;

        if (!JeanneNotificationListenerService.isEnabledInSystem(context)) {
            pendingOpenSettingsPrompt = true;
            return text(
                language,
                "ميزة قراءة الإشعارات غير مفعّلة في إعدادات النظام بعد. يمكنك تفعيلها الآن للاطلاع على إشعاراتك.",
                "Notification access isn't enabled in system settings yet. You can enable it now.",
                "通知アクセスがシステム設定で有効になっていません。今すぐ有効にできます。"
            );
        }

        if (NotificationDigestStore.count() == 0) {
            return text(
                language,
                "لا توجد إشعارات جديدة في الذاكرة المؤقتة حالياً.",
                "There are no new notifications right now.",
                "現在、新しい通知はありません。"
            );
        }

        if (isSummarizeCommand(normalized)) {
            pendingAiDigestPrompt = NotificationDigestStore.buildAiDigestPrompt(language);
            return text(
                language,
                "حاضر، ألخّص لك الإشعارات الأخيرة الآن...",
                "Summarizing your recent notifications...",
                "最近の通知を要約しています..."
            );
        }

        return NotificationDigestStore.buildReadSummary(language, 5);
    }

    private boolean isSummarizeCommand(String normalized) {
        return CommandText.containsAnyPhrase(
            normalized,
            "لخصي الاشعارات", "لخص الاشعارات", "تلخيص الاشعارات",
            "ملخص الاشعارات", "ملخص اشعارات", "اعطني ملخص الاشعارات", "اعطيني ملخص الاشعارات",
            "summarize notifications", "summary of notifications", "notification summary", "notification digest",
            "通知を要約", "通知要約", "通知をまとめて", "通知のまとめ"
        );
    }

    private boolean isReadCommand(String normalized) {
        return CommandText.containsAnyPhrase(
            normalized,
            "وش وصلني", "شو وصلني", "ايش وصلني", "ايه وصلني", "ماذا وصلني",
            "اقرئي الاشعارات", "اقرا الاشعارات", "اقرأ الاشعارات", "قراءة الاشعارات",
            "اعرض الاشعارات", "اعرضي الاشعارات", "ما هي الاشعارات", "الاشعارات الجديده", "الاشعارات الجديدة",
            "read notifications", "check notifications", "my notifications", "what notifications", "any notifications",
            "通知を読んで", "通知を確認", "新しい通知", "通知を教えて"
        );
    }

    public static void showEnableListenerDialog(final Activity activity, final AppLanguage language) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        final AppLanguage lang = language != null ? language : AppLanguage.ARABIC;
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(text(
                lang,
                "تفعيل قراءة الإشعارات",
                "Enable Notification Access",
                "通知アクセスを有効化"
            ))
            .setMessage(text(
                lang,
                "تعمل الميزة اختيارياً وتُخزّن آخر 25 إشعاراً في الذاكرة المؤقتة فقط (لا تُحفظ على القرص). هل تريد فتح إعدادات النظام؟",
                "This optional feature keeps only the last 25 alerts in RAM (never saved to disk). Open system settings now?",
                "このオプション機能は最新25件の通知をメモリ内のみに保持します（ディスク保存なし）。設定を開きますか？"
            ))
            .setPositiveButton(text(lang, "فتح الإعدادات", "Open Settings", "設定を開く"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    JeanneNotificationListenerService.openNotificationListenerSettings(activity);
                }
            })
            .setNegativeButton(text(lang, "إلغاء", "Cancel", "キャンセル"), null)
            .create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                Window w = dialog.getWindow();
                if (w != null && w.getDecorView() != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
                    w.getDecorView().setLayoutDirection(isRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                }
            }
        });
        dialog.show();
    }

    private static String text(AppLanguage lang, String ar, String en, String ja) {
        if (lang == AppLanguage.ENGLISH) return en;
        if (lang == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
