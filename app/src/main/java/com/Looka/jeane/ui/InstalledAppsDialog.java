package com.Looka.jeane.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.Looka.jeane.skills.AppLaunchSkill;
import com.Looka.jeane.skills.AppMatcher;
import java.util.List;

/**
 * Deep-ocean glass dialog showing installed launchable apps with live
 * phonetic/fuzzy search (Arabic / English / Japanese) and direct tap-to-open.
 * Pure Java, zero lambdas.
 */
public final class InstalledAppsDialog {

    public interface OnAppLaunchedListener {
        void onAppLaunched(String appLabel, boolean opened);
    }

    private InstalledAppsDialog() {}

    public static void show(
        final Activity activity,
        final String initialQuery,
        final OnAppLaunchedListener listener
    ) {
        show(activity, initialQuery, com.Looka.jeane.core.AppLanguage.ARABIC, listener);
    }

    public static void show(
        final Activity activity,
        final String initialQuery,
        final com.Looka.jeane.core.AppLanguage language,
        final OnAppLaunchedListener listener
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        final com.Looka.jeane.core.AppLanguage lang =
            language != null ? language : com.Looka.jeane.core.AppLanguage.ARABIC;
        final boolean isRtl = (lang == com.Looka.jeane.core.AppLanguage.ARABIC);

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final float density = activity.getResources().getDisplayMetrics().density;
        final PackageManager pm = activity.getPackageManager();
        AppMatcher.invalidateCache();
        final List<AppMatcher.AppEntry> allApps = AppMatcher.loadInstalledApps(activity);

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setLayoutDirection(isRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        sheet.setPadding(dp(density, 18), dp(density, 16), dp(density, 18), dp(density, 16));
        sheet.setBackground(roundRect(density, Color.rgb(10, 20, 40), Color.rgb(42, 82, 140), 1, 24));

        // Header row
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(activity);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(activity);
        title.setText(getTitleText(lang));
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Color.rgb(234, 243, 255));
        titleCol.addView(title);

        final TextView subtitle = new TextView(activity);
        subtitle.setText(getTotalSubtitle(allApps.size(), lang));
        subtitle.setTextSize(12);
        subtitle.setTextColor(Color.rgb(140, 168, 208));
        titleCol.addView(subtitle);

        header.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));

        Button closeBtn = new Button(activity);
        closeBtn.setText(getCloseText(lang));
        closeBtn.setAllCaps(false);
        closeBtn.setTextSize(12);
        closeBtn.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        closeBtn.setTextColor(Color.rgb(164, 212, 255));
        closeBtn.setBackground(roundRect(density, Color.rgb(18, 36, 68), Color.rgb(46, 88, 146), 1, 20));
        closeBtn.setMinWidth(dp(density, 64));
        closeBtn.setMinHeight(dp(density, 48));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        header.addView(closeBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));
        sheet.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Search input
        final EditText searchInput = new EditText(activity);
        searchInput.setHint(getSearchHint(lang));
        searchInput.setHintTextColor(Color.rgb(112, 136, 178));
        searchInput.setTextColor(Color.rgb(234, 243, 255));
        searchInput.setTextSize(14);
        searchInput.setSingleLine(true);
        searchInput.setTextDirection(isRtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        searchInput.setMaxLines(1);
        searchInput.setHorizontallyScrolling(true);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        searchInput.setPadding(dp(density, 14), 0, dp(density, 14), 0);
        searchInput.setMinimumHeight(dp(density, 48));
        searchInput.setBackground(roundRect(density, Color.rgb(14, 26, 48), Color.rgb(42, 76, 128), 1, 22));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(density, 48));
        searchParams.topMargin = dp(density, 12);
        searchParams.bottomMargin = dp(density, 12);
        sheet.addView(searchInput, searchParams);

        // Scrollable results container
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);

        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
            -1, dp(density, 340)
        );
        sheet.addView(scroll, scrollParams);

        final Runnable renderResults = new Runnable() {
            @Override
            public void run() {
                String q = searchInput.getText() != null ? searchInput.getText().toString().trim() : "";
                List<AppMatcher.ScoredApp> matches = AppMatcher.searchInList(allApps, q, q.isEmpty() ? 0 : 54);
                listContainer.removeAllViews();

                if (q.isEmpty()) {
                    subtitle.setText(getTotalSubtitle(allApps.size(), lang));
                } else {
                    subtitle.setText(getMatchSubtitle(matches.size(), lang));
                }

                if (matches.isEmpty()) {
                    TextView empty = new TextView(activity);
                    empty.setText(getEmptyText(lang));
                    empty.setTextSize(14);
                    empty.setTextColor(Color.rgb(148, 170, 204));
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(0, dp(density, 32), 0, dp(density, 32));
                    listContainer.addView(empty, new LinearLayout.LayoutParams(-1, -2));
                    return;
                }

                int maxItems = Math.min(matches.size(), 60);
                for (int i = 0; i < maxItems; i++) {
                    final AppMatcher.AppEntry entry = matches.get(i).entry;

                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setMinimumHeight(dp(density, 56));
                    row.setPadding(dp(density, 12), dp(density, 8), dp(density, 12), dp(density, 8));
                    row.setBackground(roundRect(density, Color.rgb(16, 30, 56), Color.rgb(30, 58, 98), 1, 16));
                    row.setClickable(true);
                    row.setFocusable(true);

                    ImageView iconView = new ImageView(activity);
                    try {
                        Drawable icon = pm.getApplicationIcon(entry.packageName);
                        iconView.setImageDrawable(icon);
                    } catch (Exception ignored) {
                        iconView.setBackground(roundRect(density, Color.rgb(30, 68, 128), 0, 0, 10));
                    }
                    iconView.setContentDescription(entry.label);
                    LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                        dp(density, 38), dp(density, 38)
                    );
                    iconParams.setMarginEnd(dp(density, 12));
                    row.addView(iconView, iconParams);

                    LinearLayout textCol = new LinearLayout(activity);
                    textCol.setOrientation(LinearLayout.VERTICAL);

                    TextView labelView = new TextView(activity);
                    labelView.setText(entry.label);
                    labelView.setTextSize(15);
                    labelView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    labelView.setTextColor(Color.rgb(234, 243, 255));
                    labelView.setSingleLine(true);
                    textCol.addView(labelView);

                    TextView pkgView = new TextView(activity);
                    pkgView.setText(entry.packageName);
                    pkgView.setTextSize(11);
                    pkgView.setTextColor(Color.rgb(122, 148, 188));
                    pkgView.setSingleLine(true);
                    pkgView.setTextDirection(View.TEXT_DIRECTION_LTR);
                    textCol.addView(pkgView);

                    row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1f));

                    TextView openTag = new TextView(activity);
                    openTag.setText(getOpenText(lang));
                    openTag.setTextSize(12);
                    openTag.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                    openTag.setTextColor(Color.rgb(98, 214, 255));
                    openTag.setPadding(dp(density, 10), 0, dp(density, 4), 0);
                    row.addView(openTag, new LinearLayout.LayoutParams(-2, -2));

                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            boolean opened = AppLaunchSkill.launchAppEntry(activity, entry);
                            dialog.dismiss();
                            if (listener != null) {
                                listener.onAppLaunched(entry.label, opened);
                            }
                        }
                    });

                    LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                    rowParams.bottomMargin = dp(density, 8);
                    listContainer.addView(row, rowParams);
                }
            }
        };

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                renderResults.run();
            }
        });

        if (initialQuery != null && initialQuery.trim().length() > 0) {
            searchInput.setText(initialQuery.trim());
            searchInput.setSelection(initialQuery.trim().length());
        } else {
            renderResults.run();
        }

        dialog.setContentView(sheet);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(
                (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.92f),
                ViewGroup.LayoutParams.WRAP_CONTENT
            );
            win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
    }

    private static String getTitleText(com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return "Installed Apps";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return "インストール済みアプリ";
        return "التطبيقات المثبتة";
    }

    private static String getTotalSubtitle(int count, com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return count + " apps ready to open";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return count + "個のアプリを起動できます";
        return count + " تطبيقاً جاهزاً للفتح";
    }

    private static String getMatchSubtitle(int count, com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return count + " matching result(s)";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return count + "件一致しました";
        return count + " نتيجة مطابقة للبحث";
    }

    private static String getCloseText(com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return "Close";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return "閉じる";
        return "إغلاق";
    }

    private static String getSearchHint(com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return "Search by name (AR / EN / 日本語)...";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return "アプリ名で検索 (AR / EN / 日本語)...";
        return "ابحث بالاسم (عربي / EN / 日本語)...";
    }

    private static String getEmptyText(com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return "No installed app matches this name.";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return "一致するアプリが見つかりませんでした。";
        return "لا يوجد تطبيق مطابق لهذا الاسم.";
    }

    private static String getOpenText(com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return "Open";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return "開く";
        return "فتح";
    }

    private static int dp(float density, int v) {
        return (int) (v * density + 0.5f);
    }

    private static GradientDrawable roundRect(float density, int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(density, radiusDp));
        if (strokeDp > 0) {
            d.setStroke(dp(density, strokeDp), stroke);
        }
        return d;
    }
}
