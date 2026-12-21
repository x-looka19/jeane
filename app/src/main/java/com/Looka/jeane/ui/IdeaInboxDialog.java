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
import com.Looka.jeane.memory.IdeaInboxStore;
import com.Looka.jeane.memory.QuickNotesStore;
import java.util.List;

/**
 * Deep-ocean glass dialog for browsing, copying, polishing, deleting,
 * and clearing saved ideas/prompts from {@link IdeaInboxStore}.
 * Pure Java, zero lambdas, zero external libraries.
 */
public final class IdeaInboxDialog {

    public interface IdeaInboxListener {
        void onStatus(String message);
        void onPolishRequested(IdeaInboxStore.IdeaEntry entry);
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

    private IdeaInboxDialog() {}

    public static void show(
        final Activity activity,
        final IdeaInboxStore store,
        final AppLanguage language,
        final IdeaInboxListener listener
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
        title.setText(text(lang, "صندوق الأفكار", "Idea Inbox", "アイデアボックス"));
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
        footer.setGravity(Gravity.CENTER_VERTICAL);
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
                List<IdeaInboxStore.IdeaEntry> ideas = store.getIdeas();
                subtitle.setText(text(
                    lang,
                    ideas.size() + " / " + IdeaInboxStore.MAX_IDEAS + " فكرة محفوظة",
                    ideas.size() + " / " + IdeaInboxStore.MAX_IDEAS + " saved ideas",
                    ideas.size() + " / " + IdeaInboxStore.MAX_IDEAS + " 件のアイデア"
                ));

                clearAllBtn.setEnabled(!ideas.isEmpty());
                clearAllBtn.setAlpha(ideas.isEmpty() ? 0.42f : 1.0f);

                listContainer.removeAllViews();
                if (ideas.isEmpty()) {
                    TextView empty = new TextView(activity);
                    empty.setText(text(
                        lang,
                        "لا توجد أفكار بعد. قل: «سجّلي فكرة: ...»",
                        "No ideas saved yet. Try: \"save idea: ...\"",
                        "まだアイデアがありません。「アイデアを保存: ...」と話してみてください。"
                    ));
                    empty.setTextColor(TEXT_SECONDARY);
                    empty.setTextSize(13);
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(dp(density, 12), dp(density, 32), dp(density, 12), dp(density, 32));
                    listContainer.addView(empty, new LinearLayout.LayoutParams(-1, -2));
                    return;
                }

                for (int i = 0; i < ideas.size(); i++) {
                    final IdeaInboxStore.IdeaEntry entry = ideas.get(i);
                    LinearLayout card = new LinearLayout(activity);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(density, 12), dp(density, 10), dp(density, 12), dp(density, 10));
                    card.setBackground(roundRect(density, BG_ROW, BORDER_ROW, 1, 16));
                    applyDirection(card, isRtl);

                    TextView titleTv = new TextView(activity);
                    titleTv.setText(entry.title);
                    titleTv.setTextColor(TEXT_PRIMARY);
                    titleTv.setTextSize(14);
                    titleTv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    card.addView(titleTv);

                    String ts = QuickNotesStore.formatTimestamp(entry.timestampMs, lang);
                    TextView metaTv = new TextView(activity);
                    String statusTag = entry.hasPolished()
                        ? text(lang, " • برومبت جاهز", " • Prompt ready", " • 整理済み")
                        : text(lang, " • خام", " • Raw", " • メモ");
                    metaTv.setText(ts + statusTag);
                    metaTv.setTextColor(entry.hasPolished() ? TEXT_CYAN : TEXT_SECONDARY);
                    metaTv.setTextSize(11);
                    card.addView(metaTv);

                    TextView bodyTv = new TextView(activity);
                    bodyTv.setText(entry.hasPolished() ? entry.polishedText : entry.rawText);
                    bodyTv.setTextColor(TEXT_SECONDARY);
                    bodyTv.setTextSize(12);
                    bodyTv.setMaxLines(4);
                    LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(-1, -2);
                    bodyLp.topMargin = dp(density, 6);
                    card.addView(bodyTv, bodyLp);

                    LinearLayout actions = new LinearLayout(activity);
                    actions.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(-1, -2);
                    actLp.topMargin = dp(density, 8);

                    Button copyBtn = makePillButton(
                        activity, density, text(lang, "نسخ", "Copy", "コピー"),
                        TEXT_PRIMARY, BG_BTN_ACCENT, BORDER_BTN_ACCENT, 16, 12
                    );
                    copyBtn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            String toCopy = entry.hasPolished() ? entry.polishedText : entry.rawText;
                            copyToClipboard(activity, entry.title, toCopy);
                            if (listener != null) {
                                listener.onStatus(text(
                                    lang,
                                    "تم نسخ الفكرة إلى الحافظة.",
                                    "Idea copied to clipboard.",
                                    "アイデアをクリップボードにコピーしました。"
                                ));
                            }
                        }
                    });
                    LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
                    setEndMargin(copyLp, dp(density, 6), isRtl);
                    actions.addView(copyBtn, copyLp);

                    Button polishBtn = makePillButton(
                        activity, density, text(lang, "صقل", "Polish", "整理"),
                        TEXT_CYAN, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 16, 12
                    );
                    polishBtn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            if (listener != null) {
                                listener.onPolishRequested(entry);
                            }
                        }
                    });
                    LinearLayout.LayoutParams polishLp = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
                    setEndMargin(polishLp, dp(density, 6), isRtl);
                    actions.addView(polishBtn, polishLp);

                    Button delBtn = makePillButton(
                        activity, density, text(lang, "حذف", "Delete", "削除"),
                        TEXT_DANGER, BG_BTN_DANGER, BORDER_BTN_DANGER, 16, 12
                    );
                    delBtn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            store.removeById(entry.id);
                            renderRef[0].run();
                        }
                    });
                    actions.addView(delBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));

                    card.addView(actions, actLp);

                    LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
                    cardLp.bottomMargin = dp(density, 8);
                    listContainer.addView(card, cardLp);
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

    private static void confirmClearAll(
        Activity activity,
        final IdeaInboxStore store,
        final AppLanguage lang,
        final Runnable onCleared,
        final IdeaInboxListener listener
    ) {
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        final AlertDialog alert = new AlertDialog.Builder(activity)
            .setTitle(text(lang, "مسح جميع الأفكار", "Clear All Ideas", "すべてのアイデアを削除"))
            .setMessage(text(
                lang,
                "هل تريد حذف كل الأفكار المحفوظة نهائياً؟",
                "Delete all saved ideas permanently?",
                "保存されたアイデアをすべて削除しますか？"
            ))
            .setPositiveButton(text(lang, "مسح الكل", "Clear All", "すべて削除"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    store.clearAll();
                    onCleared.run();
                    if (listener != null) {
                        listener.onStatus(text(
                            lang,
                            "تم مسح جميع الأفكار.",
                            "All ideas cleared.",
                            "すべてのアイデアを削除しました。"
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

    private static void copyToClipboard(Context context, String label, String value) {
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(label, value));
            }
        } catch (RuntimeException ignored) {}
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
