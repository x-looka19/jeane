package com.Looka.jeane.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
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
import com.Looka.jeane.memory.ConversationHistoryStore;
import com.Looka.jeane.memory.QuickNotesStore;
import java.util.List;

/**
 * Deep-ocean glass dialog for viewing saved conversation sessions, inspecting
 * full messages, copying a session transcript, deleting individual sessions,
 * or clearing all history with confirmation.
 * Pure Java, zero lambdas, zero external libraries.
 */
public final class HistoryDialog {

    public interface OnStatusListener {
        void onStatus(String message);
    }

    private static final int BG_SHEET = Color.rgb(10, 20, 40);
    private static final int BORDER_SHEET = Color.rgb(42, 82, 140);
    private static final int BG_ROW = Color.rgb(16, 30, 56);
    private static final int BORDER_ROW = Color.rgb(30, 58, 98);
    private static final int BG_BTN_SECONDARY = Color.rgb(18, 36, 68);
    private static final int BORDER_BTN_SECONDARY = Color.rgb(46, 88, 146);
    private static final int BG_BTN_ACCENT = Color.rgb(23, 66, 128);
    private static final int BORDER_BTN_ACCENT = Color.rgb(86, 178, 255);
    private static final int BG_BTN_DANGER = Color.rgb(58, 22, 34);
    private static final int BORDER_BTN_DANGER = Color.rgb(168, 66, 88);
    private static final int TEXT_PRIMARY = Color.rgb(234, 243, 255);
    private static final int TEXT_SECONDARY = Color.rgb(140, 168, 208);
    private static final int TEXT_ACCENT = Color.rgb(148, 206, 255);
    private static final int TEXT_CYAN = Color.rgb(98, 214, 255);
    private static final int TEXT_DANGER = Color.rgb(255, 148, 164);

    private HistoryDialog() {}

    public static void show(
        final Activity activity,
        final ConversationHistoryStore store,
        final AppLanguage language,
        final OnStatusListener listener
    ) {
        if (activity == null || store == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        final AppLanguage lang = language != null ? language : AppLanguage.ARABIC;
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
        title.setText(text(lang, "سجل المحادثات", "Chat History", "会話履歴"));
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(TEXT_PRIMARY);
        titleCol.addView(title);

        final TextView subtitle = new TextView(activity);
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

        // Scrollable list
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);

        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, dp(density, 320));
        scrollParams.topMargin = dp(density, 12);
        sheet.addView(scroll, scrollParams);

        // Footer
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(-1, -2);
        footerParams.topMargin = dp(density, 12);

        final Button clearAllBtn = makePillButton(
            activity, density, text(lang, "مسح الكل", "Clear All", "すべて削除"),
            TEXT_DANGER, BG_BTN_DANGER, BORDER_BTN_DANGER, 22, 13
        );
        footer.addView(clearAllBtn, new LinearLayout.LayoutParams(-1, dp(density, 48)));
        sheet.addView(footer, footerParams);

        final Runnable[] renderRef = new Runnable[1];
        renderRef[0] = new Runnable() {
            @Override
            public void run() {
                List<ConversationHistoryStore.ChatSession> sessions = store.getSessions();
                subtitle.setText(text(
                    lang,
                    sessions.size() + " / " + ConversationHistoryStore.MAX_SESSIONS + " جلسة محفوظة",
                    sessions.size() + " / " + ConversationHistoryStore.MAX_SESSIONS + " saved sessions",
                    sessions.size() + " / " + ConversationHistoryStore.MAX_SESSIONS + " 件の会話"
                ));

                clearAllBtn.setEnabled(!sessions.isEmpty());
                clearAllBtn.setAlpha(sessions.isEmpty() ? 0.42f : 1.0f);

                listContainer.removeAllViews();
                if (sessions.isEmpty()) {
                    TextView empty = new TextView(activity);
                    empty.setText(text(
                        lang,
                        "لا توجد محادثات سابقة محفوظة.",
                        "No saved chat sessions yet.",
                        "保存された会話履歴はまだありません。"
                    ));
                    empty.setTextColor(TEXT_SECONDARY);
                    empty.setTextSize(13);
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(dp(density, 12), dp(density, 32), dp(density, 12), dp(density, 32));
                    listContainer.addView(empty, new LinearLayout.LayoutParams(-1, -2));
                    return;
                }

                for (int i = 0; i < sessions.size(); i++) {
                    final ConversationHistoryStore.ChatSession session = sessions.get(i);
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(density, 12), dp(density, 10), dp(density, 10), dp(density, 10));
                    row.setBackground(roundRect(density, BG_ROW, BORDER_ROW, 1, 16));
                    applyDirection(row, isRtl);

                    LinearLayout infoCol = new LinearLayout(activity);
                    infoCol.setOrientation(LinearLayout.VERTICAL);
                    infoCol.setMinimumHeight(dp(density, 48));
                    infoCol.setGravity(Gravity.CENTER_VERTICAL);
                    infoCol.setClickable(true);
                    infoCol.setFocusable(true);
                    infoCol.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showSessionDetailDialog(activity, session, lang, listener);
                        }
                    });

                    TextView titleTv = new TextView(activity);
                    titleTv.setText(session.title);
                    titleTv.setTextColor(TEXT_PRIMARY);
                    titleTv.setTextSize(14);
                    titleTv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    titleTv.setMaxLines(2);
                    infoCol.addView(titleTv);

                    String ts = QuickNotesStore.formatTimestamp(session.updatedAtMs, lang);
                    String meta = ts + " • " + text(
                        lang,
                        session.messages.size() + " رسالة",
                        session.messages.size() + " msgs",
                        session.messages.size() + " 件"
                    );
                    TextView metaTv = new TextView(activity);
                    metaTv.setText(meta);
                    metaTv.setTextColor(TEXT_SECONDARY);
                    metaTv.setTextSize(11);
                    infoCol.addView(metaTv);

                    LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, -2, 1f);
                    setEndMargin(infoLp, dp(density, 8), isRtl);
                    row.addView(infoCol, infoLp);

                    Button delBtn = makePillButton(
                        activity, density, text(lang, "حذف", "Delete", "削除"),
                        TEXT_DANGER, BG_BTN_DANGER, BORDER_BTN_DANGER, 16, 12
                    );
                    delBtn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            store.removeSessionById(session.id);
                            renderRef[0].run();
                        }
                    });
                    row.addView(delBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));

                    LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
                    rowLp.bottomMargin = dp(density, 8);
                    listContainer.addView(row, rowLp);
                }
            }
        };

        clearAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmClearAll(activity, store, lang, renderRef[0], listener);
            }
        });

        renderRef[0].run();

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

    private static void showSessionDetailDialog(
        final Activity activity,
        final ConversationHistoryStore.ChatSession session,
        final AppLanguage lang,
        final OnStatusListener listener
    ) {
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        final float density = activity.getResources().getDisplayMetrics().density;

        final Dialog detail = new Dialog(activity);
        detail.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(density, 18), dp(density, 16), dp(density, 18), dp(density, 16));
        sheet.setBackground(roundRect(density, BG_SHEET, BORDER_SHEET, 1, 24));
        applyDirection(sheet, isRtl);

        TextView titleTv = new TextView(activity);
        titleTv.setText(session.title);
        titleTv.setTextColor(TEXT_PRIMARY);
        titleTv.setTextSize(15);
        titleTv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sheet.addView(titleTv);

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout msgsCol = new LinearLayout(activity);
        msgsCol.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < session.messages.size(); i++) {
            ConversationHistoryStore.ChatMessage msg = session.messages.get(i);
            boolean isUser = "YOU".equals(msg.sender);

            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(density, 10), dp(density, 8), dp(density, 10), dp(density, 8));
            box.setBackground(roundRect(
                density,
                isUser ? Color.rgb(24, 42, 72) : Color.rgb(13, 37, 74),
                BORDER_ROW, 1, 12
            ));

            TextView senderTv = new TextView(activity);
            senderTv.setText(msg.sender);
            senderTv.setTextSize(10);
            senderTv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            senderTv.setTextColor(isUser ? TEXT_SECONDARY : TEXT_CYAN);
            box.addView(senderTv);

            TextView bodyTv = new TextView(activity);
            bodyTv.setText(msg.text);
            bodyTv.setTextSize(13);
            bodyTv.setTextColor(TEXT_PRIMARY);
            box.addView(bodyTv);

            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(-1, -2);
            boxLp.bottomMargin = dp(density, 6);
            msgsCol.addView(box, boxLp);
        }
        scroll.addView(msgsCol);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, dp(density, 320));
        scrollLp.topMargin = dp(density, 10);
        sheet.addView(scroll, scrollLp);

        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(-1, -2);
        footerLp.topMargin = dp(density, 12);

        Button copyBtn = makePillButton(
            activity, density, text(lang, "نسخ المحادثة", "Copy Chat", "コピー"),
            TEXT_PRIMARY, BG_BTN_ACCENT, BORDER_BTN_ACCENT, 20, 13
        );
        copyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String transcript = ConversationHistoryStore.formatSessionForCopy(session, lang);
                try {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText(session.title, transcript));
                    }
                } catch (RuntimeException ignored) {}
                if (listener != null) {
                    listener.onStatus(text(
                        lang,
                        "تم نسخ المحادثة إلى الحافظة.",
                        "Conversation copied to clipboard.",
                        "会話をクリップボードにコピーしました。"
                    ));
                }
            }
        });
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
        setEndMargin(copyLp, dp(density, 8), isRtl);
        footer.addView(copyBtn, copyLp);

        Button closeBtn = makePillButton(
            activity, density, text(lang, "إغلاق", "Close", "閉じる"),
            TEXT_ACCENT, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 20, 13
        );
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                detail.dismiss();
            }
        });
        footer.addView(closeBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));
        sheet.addView(footer, footerLp);

        detail.setContentView(sheet);
        Window w = detail.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (w.getDecorView() != null) {
                applyDirection(w.getDecorView(), isRtl);
            }
        }
        detail.show();
    }

    private static void confirmClearAll(
        Activity activity,
        final ConversationHistoryStore store,
        final AppLanguage lang,
        final Runnable onCleared,
        final OnStatusListener listener
    ) {
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        final AlertDialog alert = new AlertDialog.Builder(activity)
            .setTitle(text(lang, "مسح سجل المحادثات", "Clear Chat History", "会話履歴の削除"))
            .setMessage(text(
                lang,
                "هل تريد حذف جميع الجلسات المحفوظة نهائياً؟",
                "Delete all saved chat sessions permanently?",
                "保存された会話履歴をすべて削除しますか？"
            ))
            .setPositiveButton(text(lang, "مسح الكل", "Clear All", "すべて削除"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    store.clearAll();
                    onCleared.run();
                    if (listener != null) {
                        listener.onStatus(text(
                            lang,
                            "تم مسح سجل المحادثات بالكامل.",
                            "All chat history cleared.",
                            "会話履歴をすべて削除しました。"
                        ));
                    }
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
        b.setPadding(dp(density, 12), 0, dp(density, 12), 0);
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
