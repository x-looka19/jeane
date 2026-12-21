package com.Looka.jeane.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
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
import com.Looka.jeane.skills.FileSearchSkill;
import java.util.List;

/**
 * Deep-ocean glass dialog showing SAF file search results with Open (ACTION_VIEW)
 * and Ask JEANNE (for images and simple text files) actions.
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public final class FileResultsDialog {

    public interface FileResultsListener {
        void onAskJeanne(FileSearchSkill.FileEntry entry);
        void onAddFolderRequested();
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
    private static final int TEXT_PRIMARY = Color.rgb(234, 243, 255);
    private static final int TEXT_SECONDARY = Color.rgb(140, 168, 208);
    private static final int TEXT_ACCENT = Color.rgb(148, 206, 255);
    private static final int TEXT_CYAN = Color.rgb(98, 214, 255);

    private FileResultsDialog() {}

    public static void show(
        final Activity activity,
        final List<FileSearchSkill.FileEntry> results,
        final String queryLabel,
        final int folderCount,
        final AppLanguage language,
        final FileResultsListener listener
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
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
        String titleText = (queryLabel != null && !queryLabel.trim().isEmpty())
            ? text(lang, "نتائج: " + queryLabel, "Results: " + queryLabel, "検索結果: " + queryLabel)
            : text(lang, "نتائج الملفات", "File Results", "ファイル検索結果");
        title.setText(titleText);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(TEXT_PRIMARY);
        titleCol.addView(title);

        TextView subtitle = new TextView(activity);
        int count = results != null ? results.size() : 0;
        subtitle.setText(text(
            lang,
            count + " نتيجة في " + folderCount + " مجلد مصرح به",
            count + " results across " + folderCount + " authorized folders",
            folderCount + " 個のフォルダから " + count + " 件"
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

        // Results list
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(-1, dp(density, 310));
        scrollLp.topMargin = dp(density, 12);
        sheet.addView(scroll, scrollLp);

        if (results == null || results.isEmpty()) {
            TextView empty = new TextView(activity);
            empty.setText(text(
                lang,
                "لم يتم العثور على ملفات مطابقة. يمكنك إضافة مجلد آخر بالأسفل.",
                "No matching files found. You can authorize another folder below.",
                "一致するファイルが見つかりませんでした。下からフォルダを追加できます。"
            ));
            empty.setTextColor(TEXT_SECONDARY);
            empty.setTextSize(13);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(density, 12), dp(density, 32), dp(density, 12), dp(density, 32));
            listContainer.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        } else {
            for (int i = 0; i < results.size(); i++) {
                final FileSearchSkill.FileEntry entry = results.get(i);
                LinearLayout card = new LinearLayout(activity);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(density, 12), dp(density, 10), dp(density, 12), dp(density, 10));
                card.setBackground(roundRect(density, BG_ROW, BORDER_ROW, 1, 16));
                applyDirection(card, isRtl);

                TextView nameTv = new TextView(activity);
                nameTv.setText(entry.displayName);
                nameTv.setTextColor(TEXT_PRIMARY);
                nameTv.setTextSize(14);
                nameTv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                card.addView(nameTv);

                TextView metaTv = new TextView(activity);
                metaTv.setText(
                    FileSearchSkill.formatTypeBadge(entry)
                        + "  •  " + FileSearchSkill.formatSize(entry.sizeBytes)
                        + "  •  " + entry.folderName
                );
                metaTv.setTextColor(TEXT_CYAN);
                metaTv.setTextSize(11);
                card.addView(metaTv);

                LinearLayout actions = new LinearLayout(activity);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(-1, -2);
                actLp.topMargin = dp(density, 8);

                boolean canAskJeanne = FileSearchSkill.isImageFile(entry) || FileSearchSkill.isTextFile(entry);

                Button openBtn = makePillButton(
                    activity, density, text(lang, "فتح", "Open", "開く"),
                    TEXT_PRIMARY, BG_BTN_ACCENT, BORDER_BTN_ACCENT, 16, 12
                );
                openBtn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openFile(activity, entry, lang, listener);
                    }
                });
                LinearLayout.LayoutParams openLp = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
                if (canAskJeanne) {
                    setEndMargin(openLp, dp(density, 6), isRtl);
                }
                actions.addView(openBtn, openLp);

                if (canAskJeanne) {
                    Button askBtn = makePillButton(
                        activity, density, text(lang, "اسأل جين", "Ask JEANNE", "JEANNEに聞く"),
                        TEXT_CYAN, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 16, 12
                    );
                    askBtn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dialog.dismiss();
                            if (listener != null) {
                                listener.onAskJeanne(entry);
                            }
                        }
                    });
                    actions.addView(askBtn, new LinearLayout.LayoutParams(0, dp(density, 48), 1f));
                }

                card.addView(actions, actLp);
                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
                cardLp.bottomMargin = dp(density, 8);
                listContainer.addView(card, cardLp);
            }
        }

        // Footer: Add Folder button
        Button addFolderBtn = makePillButton(
            activity, density,
            text(lang, "+ إضافة مجلد للبحث", "+ Add Search Folder", "+ 検索フォルダを追加"),
            TEXT_ACCENT, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 20, 12
        );
        addFolderBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                if (listener != null) {
                    listener.onAddFolderRequested();
                }
            }
        });
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(-1, dp(density, 48));
        footLp.topMargin = dp(density, 10);
        sheet.addView(addFolderBtn, footLp);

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

    private static void openFile(
        Activity activity,
        FileSearchSkill.FileEntry entry,
        AppLanguage lang,
        FileResultsListener listener
    ) {
        try {
            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
            viewIntent.setDataAndType(entry.uri, entry.mimeType);
            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(viewIntent);
        } catch (RuntimeException ignored) {
            if (listener != null) {
                listener.onStatus(text(
                    lang,
                    "لا يوجد تطبيق مثبّت لفتح هذا النوع من الملفات.",
                    "No app found to open this file type.",
                    "このファイル形式を開けるアプリがありません。"
                ));
            }
        }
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
