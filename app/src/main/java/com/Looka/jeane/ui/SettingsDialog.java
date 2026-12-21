package com.Looka.jeane.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.AssistantMode;
import com.Looka.jeane.notify.JeanneNotificationListenerService;
import com.Looka.jeane.overlay.FloatingOrbPrefs;
import com.Looka.jeane.overlay.FloatingOrbService;
import com.Looka.jeane.wake.WakeWordPrefs;
import com.Looka.jeane.wake.WakeWordService;

/**
 * Unified deep-ocean glass settings dialog matching MemoryManagerDialog and IdeaInboxDialog.
 * Consolidates language selection, assistant mode/voice/chat controls, always-on wake word,
 * battery optimization shortcut, and data/tool dialogs.
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public final class SettingsDialog {

    public interface SettingsActionListener {
        void onSelectLanguage(AppLanguage language);
        void onOpenModePicker();
        void onTestVoice();
        void onClearCurrentChat();
        void onToggleWakeWord();
        void onOpenBatterySettings();
        void onToggleFloatingOrb();
        void onOpenNotificationListenerSettings();
        void onOpenMemoryManager();
        void onOpenIdeaInbox();
        void onOpenHistory();
        void onOpenInstalledApps();
    }

    private static final int BG_SHEET = Color.rgb(10, 20, 40);
    private static final int BORDER_SHEET = Color.rgb(42, 82, 140);
    private static final int BG_CARD = Color.rgb(16, 30, 56);
    private static final int BORDER_CARD = Color.rgb(30, 58, 98);
    private static final int BG_BTN_SECONDARY = Color.rgb(18, 36, 68);
    private static final int BORDER_BTN_SECONDARY = Color.rgb(46, 88, 146);
    private static final int BG_BTN_ACCENT = Color.rgb(23, 66, 128);
    private static final int BORDER_BTN_ACCENT = Color.rgb(86, 178, 255);
    private static final int BG_BTN_WAKE_ON = Color.rgb(18, 68, 92);
    private static final int BORDER_BTN_WAKE_ON = Color.rgb(98, 214, 255);
    private static final int BG_BTN_DANGER = Color.rgb(58, 22, 34);
    private static final int BORDER_BTN_DANGER = Color.rgb(168, 66, 88);
    private static final int TEXT_PRIMARY = Color.rgb(234, 243, 255);
    private static final int TEXT_SECONDARY = Color.rgb(140, 168, 208);
    private static final int TEXT_ACCENT = Color.rgb(148, 206, 255);
    private static final int TEXT_CYAN = Color.rgb(98, 214, 255);
    private static final int TEXT_DANGER = Color.rgb(255, 148, 164);

    private SettingsDialog() {}

    public static void show(
        final Activity activity,
        final AppLanguage currentLanguage,
        final AssistantMode activeMode,
        final SettingsActionListener listener
    ) {
        if (activity == null || listener == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        final AppLanguage lang = currentLanguage != null ? currentLanguage : AppLanguage.ARABIC;
        final AssistantMode mode = activeMode != null ? activeMode : AssistantMode.NORMAL;
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        final float density = activity.getResources().getDisplayMetrics().density;

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(density, 18), dp(density, 16), dp(density, 18), dp(density, 16));
        sheet.setBackground(roundRect(density, BG_SHEET, BORDER_SHEET, 1, 24));
        applyDirection(sheet, isRtl);

        // Header
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(activity);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(activity);
        title.setText(text(lang, "إعدادات JEANNE", "JEANNE Settings", "JEANNE 設定"));
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(TEXT_PRIMARY);
        titleCol.addView(title);

        TextView subtitle = new TextView(activity);
        subtitle.setText(text(
            lang,
            "تحكم موحّد باللغة والصوت والوضع والأدوات",
            "Language, voice, mode, and tools in one place",
            "言語・音声・モード・ツールをまとめて管理"
        ));
        subtitle.setTextSize(12);
        subtitle.setTextColor(TEXT_SECONDARY);
        titleCol.addView(subtitle);

        header.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));

        Button closeBtn = makePillButton(
            activity, density, text(lang, "إغلاق", "Close", "閉じる"),
            TEXT_ACCENT, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 20, 12
        );
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        header.addView(closeBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));
        sheet.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Scrollable content body
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, -2, 1f);
        scrollLp.topMargin = dp(density, 12);
        sheet.addView(scroll, scrollLp);

        // 1. Language Section
        LinearLayout langCard = makeSectionCard(activity, density, isRtl, text(lang, "اللغة", "Language", "言語"));
        LinearLayout langRow = new LinearLayout(activity);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams langRowLp = new LinearLayout.LayoutParams(-1, -2);
        langRowLp.topMargin = dp(density, 8);

        addLanguageButton(langRow, activity, density, isRtl, dialog, lang, AppLanguage.ARABIC, "العربية", true, listener, mode);
        addLanguageButton(langRow, activity, density, isRtl, dialog, lang, AppLanguage.ENGLISH, "English", true, listener, mode);
        addLanguageButton(langRow, activity, density, isRtl, dialog, lang, AppLanguage.JAPANESE, "日本語", false, listener, mode);

        langCard.addView(langRow, langRowLp);
        addCard(body, langCard, density);

        // 2. Assistant Section
        LinearLayout assistantCard = makeSectionCard(activity, density, isRtl, text(lang, "المساعد", "Assistant", "アシスタント"));

        LinearLayout modeRow = new LinearLayout(activity);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams modeRowLp = new LinearLayout.LayoutParams(-1, -2);
        modeRowLp.topMargin = dp(density, 8);

        LinearLayout modeInfo = new LinearLayout(activity);
        modeInfo.setOrientation(LinearLayout.VERTICAL);
        TextView modeLabel = new TextView(activity);
        modeLabel.setText(text(lang, "الوضع النشط", "Active mode", "現在のモード"));
        modeLabel.setTextColor(TEXT_SECONDARY);
        modeLabel.setTextSize(11);
        modeInfo.addView(modeLabel);
        TextView modeValue = new TextView(activity);
        modeValue.setText(mode.getDisplayName(lang));
        modeValue.setTextColor(TEXT_PRIMARY);
        modeValue.setTextSize(14);
        modeValue.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        modeInfo.addView(modeValue);
        modeRow.addView(modeInfo, new LinearLayout.LayoutParams(0, -2, 1f));

        Button pickModeBtn = makePillButton(
            activity, density, text(lang, "تغيير الوضع", "Change", "変更"),
            TEXT_CYAN, BG_BTN_ACCENT, BORDER_BTN_ACCENT, 18, 12
        );
        pickModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                listener.onOpenModePicker();
            }
        });
        modeRow.addView(pickModeBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));
        assistantCard.addView(modeRow, modeRowLp);

        Button testVoiceBtn = makePillButton(
            activity, density,
            text(lang, "اختبار الصوت (TTS)", "Test Voice (TTS)", "音声テスト (TTS)"),
            TEXT_ACCENT, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 18, 13
        );
        testVoiceBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onTestVoice();
            }
        });
        LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(-1, dp(density, 48));
        tvLp.topMargin = dp(density, 10);
        assistantCard.addView(testVoiceBtn, tvLp);

        Button clearChatBtn = makePillButton(
            activity, density,
            text(lang, "مسح المحادثة الحالية", "Clear Current Chat", "現在の会話をクリア"),
            TEXT_DANGER, BG_BTN_DANGER, BORDER_BTN_DANGER, 18, 13
        );
        clearChatBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmClearChat(activity, lang, dialog, listener);
            }
        });
        LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(-1, dp(density, 48));
        ccLp.topMargin = dp(density, 8);
        assistantCard.addView(clearChatBtn, ccLp);

        addCard(body, assistantCard, density);

        // 3. Always-on Listening Section
        LinearLayout wakeCard = makeSectionCard(
            activity, density, isRtl,
            text(lang, "الاستماع الدائم (JEANNE)", "Always-on Listening (JEANNE)", "常時待機 (JEANNE)")
        );

        final boolean wakeOn = WakeWordPrefs.isEnabled(activity) || WakeWordService.isRunning();
        final Button wakeToggleBtn = makePillButton(
            activity, density,
            wakeToggleLabel(lang, wakeOn),
            wakeOn ? TEXT_CYAN : TEXT_PRIMARY,
            wakeOn ? BG_BTN_WAKE_ON : BG_BTN_ACCENT,
            wakeOn ? BORDER_BTN_WAKE_ON : BORDER_BTN_ACCENT,
            18, 13
        );
        wakeToggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean currentlyOn = WakeWordPrefs.isEnabled(activity) || WakeWordService.isRunning();
                // Dismiss before starting so permission / battery dialogs are never obscured.
                if (!currentlyOn) {
                    dialog.dismiss();
                    listener.onToggleWakeWord();
                } else {
                    listener.onToggleWakeWord();
                    wakeToggleBtn.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            boolean nowOn = WakeWordPrefs.isEnabled(activity) || WakeWordService.isRunning();
                            wakeToggleBtn.setText(wakeToggleLabel(lang, nowOn));
                            wakeToggleBtn.setTextColor(nowOn ? TEXT_CYAN : TEXT_PRIMARY);
                            wakeToggleBtn.setBackground(roundRect(
                                density,
                                nowOn ? BG_BTN_WAKE_ON : BG_BTN_ACCENT,
                                nowOn ? BORDER_BTN_WAKE_ON : BORDER_BTN_ACCENT,
                                1, 18
                            ));
                        }
                    }, 180L);
                }
            }
        });
        LinearLayout.LayoutParams wtLp = new LinearLayout.LayoutParams(-1, dp(density, 48));
        wtLp.topMargin = dp(density, 8);
        wakeCard.addView(wakeToggleBtn, wtLp);

        Button batteryBtn = makePillButton(
            activity, density,
            text(lang, "إعدادات البطارية والاستثناء", "Battery Optimization", "バッテリー最適化設定"),
            TEXT_ACCENT, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 18, 12
        );
        batteryBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                listener.onOpenBatterySettings();
            }
        });
        LinearLayout.LayoutParams batLp = new LinearLayout.LayoutParams(-1, dp(density, 48));
        batLp.topMargin = dp(density, 8);
        wakeCard.addView(batteryBtn, batLp);

        addCard(body, wakeCard, density);

        // 4. Optional Services (Floating Orb + Notification Digest)
        LinearLayout optCard = makeSectionCard(
            activity, density, isRtl,
            text(lang, "الخدمات الاختيارية", "Optional Services", "オプション機能")
        );

        final boolean hasOverlayPerm = FloatingOrbService.canDrawOverlays(activity);
        final boolean orbEnabled = hasOverlayPerm
            && (FloatingOrbPrefs.isEnabled(activity) || FloatingOrbService.isRunning());
        final Button orbToggleBtn = makePillButton(
            activity, density,
            floatingOrbButtonLabel(lang, hasOverlayPerm, orbEnabled),
            orbEnabled ? TEXT_CYAN : TEXT_PRIMARY,
            orbEnabled ? BG_BTN_WAKE_ON : BG_BTN_SECONDARY,
            orbEnabled ? BORDER_BTN_WAKE_ON : BORDER_BTN_SECONDARY,
            18, 12
        );
        orbToggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean permNow = FloatingOrbService.canDrawOverlays(activity);
                boolean onNow = permNow && (FloatingOrbPrefs.isEnabled(activity) || FloatingOrbService.isRunning());
                if (!permNow) {
                    dialog.dismiss();
                    listener.onToggleFloatingOrb();
                    return;
                }
                listener.onToggleFloatingOrb();
                boolean nextOn = !onNow;
                orbToggleBtn.setText(floatingOrbButtonLabel(lang, true, nextOn));
                orbToggleBtn.setTextColor(nextOn ? TEXT_CYAN : TEXT_PRIMARY);
                orbToggleBtn.setBackground(roundRect(
                    density,
                    nextOn ? BG_BTN_WAKE_ON : BG_BTN_SECONDARY,
                    nextOn ? BORDER_BTN_WAKE_ON : BORDER_BTN_SECONDARY,
                    1, 18
                ));
            }
        });
        LinearLayout.LayoutParams orbBtnLp = new LinearLayout.LayoutParams(-1, dp(density, 48));
        orbBtnLp.topMargin = dp(density, 8);
        optCard.addView(orbToggleBtn, orbBtnLp);

        boolean notifyEnabled = JeanneNotificationListenerService.isEnabledInSystem(activity);
        Button notifyBtn = makePillButton(
            activity, density,
            notifyButtonLabel(lang, notifyEnabled),
            notifyEnabled ? TEXT_CYAN : TEXT_ACCENT,
            notifyEnabled ? BG_BTN_WAKE_ON : BG_BTN_SECONDARY,
            notifyEnabled ? BORDER_BTN_WAKE_ON : BORDER_BTN_SECONDARY,
            18, 12
        );
        notifyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                listener.onOpenNotificationListenerSettings();
            }
        });
        LinearLayout.LayoutParams notifyBtnLp = new LinearLayout.LayoutParams(-1, dp(density, 48));
        notifyBtnLp.topMargin = dp(density, 8);
        optCard.addView(notifyBtn, notifyBtnLp);

        addCard(body, optCard, density);

        // 5. Tools & Data Shortcuts
        LinearLayout toolsCard = makeSectionCard(
            activity, density, isRtl,
            text(lang, "الأدوات والبيانات", "Tools & Data", "ツールとデータ")
        );

        LinearLayout row1 = new LinearLayout(activity);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(-1, -2);
        r1Lp.topMargin = dp(density, 8);

        Button memBtn = makePillButton(
            activity, density, text(lang, "الذاكرة", "Memory", "メモリ"),
            TEXT_PRIMARY, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 16, 13
        );
        memBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                listener.onOpenMemoryManager();
            }
        });
        LinearLayout.LayoutParams memLp = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
        setEndMargin(memLp, dp(density, 8), isRtl);
        row1.addView(memBtn, memLp);

        Button ideaBtn = makePillButton(
            activity, density, text(lang, "صندوق الأفكار", "Ideas", "アイデア"),
            TEXT_PRIMARY, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 16, 13
        );
        ideaBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                listener.onOpenIdeaInbox();
            }
        });
        row1.addView(ideaBtn, new LinearLayout.LayoutParams(0, dp(density, 48), 1f));
        toolsCard.addView(row1, r1Lp);

        LinearLayout row2 = new LinearLayout(activity);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(-1, -2);
        r2Lp.topMargin = dp(density, 8);

        Button histBtn = makePillButton(
            activity, density, text(lang, "السجل", "History", "履歴"),
            TEXT_PRIMARY, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 16, 13
        );
        histBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                listener.onOpenHistory();
            }
        });
        LinearLayout.LayoutParams histLp = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
        setEndMargin(histLp, dp(density, 8), isRtl);
        row2.addView(histBtn, histLp);

        Button appsBtn = makePillButton(
            activity, density, text(lang, "التطبيقات", "Apps", "アプリ"),
            TEXT_CYAN, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 16, 13
        );
        appsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                listener.onOpenInstalledApps();
            }
        });
        row2.addView(appsBtn, new LinearLayout.LayoutParams(0, dp(density, 48), 1f));
        toolsCard.addView(row2, r2Lp);

        addCard(body, toolsCard, density);

        dialog.setContentView(sheet);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (window.getDecorView() != null) {
                applyDirection(window.getDecorView(), isRtl);
            }
        }
        dialog.show();
    }

    private static void addLanguageButton(
        LinearLayout row,
        final Activity activity,
        float density,
        boolean isRtl,
        final Dialog dialog,
        AppLanguage activeLang,
        final AppLanguage targetLang,
        String label,
        boolean addEndMargin,
        final SettingsActionListener listener,
        final AssistantMode mode
    ) {
        boolean selected = (activeLang == targetLang);
        Button btn = makePillButton(
            activity,
            density,
            label,
            selected ? TEXT_PRIMARY : TEXT_SECONDARY,
            selected ? BG_BTN_ACCENT : BG_BTN_SECONDARY,
            selected ? BORDER_BTN_ACCENT : BORDER_BTN_SECONDARY,
            16,
            12
        );
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                listener.onSelectLanguage(targetLang);
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    show(activity, targetLang, mode, listener);
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
        if (addEndMargin) {
            setEndMargin(lp, dp(density, 6), isRtl);
        }
        row.addView(btn, lp);
    }

    private static void confirmClearChat(
        Activity activity,
        final AppLanguage lang,
        final Dialog parentDialog,
        final SettingsActionListener listener
    ) {
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        final AlertDialog alert = new AlertDialog.Builder(activity)
            .setTitle(text(lang, "مسح المحادثة الحالية", "Clear Current Chat", "現在の会話をクリア"))
            .setMessage(text(
                lang,
                "هل تريد مسح سياق المحادثة الحالية وبدء جلسة جديدة؟",
                "Clear the current conversation context and start a fresh session?",
                "現在の会話コンテキストを消去して新しいセッションを開始しますか？"
            ))
            .setPositiveButton(text(lang, "مسح", "Clear", "クリア"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    parentDialog.dismiss();
                    listener.onClearCurrentChat();
                }
            })
            .setNegativeButton(text(lang, "إلغاء", "Cancel", "キャンセル"), null)
            .create();
        alert.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                Window w = alert.getWindow();
                if (w != null && w.getDecorView() != null) {
                    applyDirection(w.getDecorView(), isRtl);
                }
            }
        });
        alert.show();
    }

    private static String floatingOrbButtonLabel(AppLanguage lang, boolean hasPermission, boolean isOn) {
        if (!hasPermission) {
            return text(
                lang,
                "الأيقونة العائمة: تحتاج موافقة النظام",
                "Floating Orb: Needs Permission",
                "フローティングアイコン: 権限が必要"
            );
        }
        if (isOn) {
            return text(
                lang,
                "الأيقونة العائمة: ● مفعّل — إيقاف",
                "Floating Orb: ● ON — Stop",
                "フローティングアイコン: ● ON — 停止"
            );
        }
        return text(
            lang,
            "الأيقونة العائمة: ○ متوقف — تشغيل",
            "Floating Orb: ○ OFF — Start",
            "フローティングアイコン: ○ OFF — 開始"
        );
    }

    private static String notifyButtonLabel(AppLanguage lang, boolean isEnabled) {
        if (isEnabled) {
            return text(
                lang,
                "ملخص الإشعارات: ● مفعّل (الإعدادات)",
                "Notification Digest: ● ON (Settings)",
                "通知の要約: ● ON（設定）"
            );
        }
        return text(
            lang,
            "ملخص الإشعارات: يحتاج موافقة النظام",
            "Notification Digest: Needs Permission",
            "通知の要約: 権限が必要"
        );
    }

    private static String wakeToggleLabel(AppLanguage lang, boolean isOn) {
        if (isOn) {
            return text(
                lang,
                "● مفعّل — اضغط للإيقاف",
                "● Active — Tap to Stop",
                "● 有効 — タップで停止"
            );
        }
        return text(
            lang,
            "○ متوقف — اضغط للتشغيل",
            "○ Stopped — Tap to Start",
            "○ 停止中 — タップで開始"
        );
    }

    private static LinearLayout makeSectionCard(Context ctx, float density, boolean isRtl, String heading) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(density, 12), dp(density, 11), dp(density, 12), dp(density, 11));
        card.setBackground(roundRect(density, BG_CARD, BORDER_CARD, 1, 16));
        applyDirection(card, isRtl);

        TextView label = new TextView(ctx);
        label.setText(heading);
        label.setTextColor(TEXT_ACCENT);
        label.setTextSize(12);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.addView(label);
        return card;
    }

    private static void addCard(LinearLayout parent, View card, float density) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(density, 10);
        parent.addView(card, lp);
    }

    private static Button makePillButton(
        Context ctx, float density, String label,
        int textColor, int fill, int stroke, int radiusDp, int textSp
    ) {
        Button b = new Button(ctx);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(textSp);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setTextColor(textColor);
        b.setPadding(dp(density, 10), 0, dp(density, 10), 0);
        b.setMinHeight(dp(density, 48));
        b.setBackground(roundRect(density, fill, stroke, 1, radiusDp));
        return b;
    }

    private static GradientDrawable roundRect(float density, int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(density, radiusDp));
        if (strokeDp > 0) d.setStroke(dp(density, strokeDp), stroke);
        return d;
    }

    private static void applyDirection(View v, boolean isRtl) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            v.setLayoutDirection(isRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        }
    }

    private static void setEndMargin(LinearLayout.LayoutParams lp, int px, boolean isRtl) {
        if (isRtl) lp.leftMargin = px;
        else lp.rightMargin = px;
    }

    private static int dp(float density, int v) {
        return (int) (v * density + 0.5f);
    }

    private static String text(AppLanguage lang, String ar, String en, String ja) {
        if (lang == AppLanguage.ENGLISH) return en;
        if (lang == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
