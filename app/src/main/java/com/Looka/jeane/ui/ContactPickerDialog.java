package com.Looka.jeane.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.Looka.jeane.comm.CommunicationHelper;
import java.util.List;

/**
 * Deep-ocean glass dialog shown when multiple contacts match a spoken
 * call or SMS command. Pure Java, zero lambdas.
 */
public final class ContactPickerDialog {

    public interface OnContactSelectedListener {
        void onContactSelected(CommunicationHelper.ContactMatch match);
    }

    private ContactPickerDialog() {}

    public static void show(
        final Activity activity,
        final CommunicationHelper.ActionType actionType,
        final String query,
        final List<CommunicationHelper.ContactMatch> contacts,
        final OnContactSelectedListener listener
    ) {
        show(activity, actionType, query, contacts, com.Looka.jeane.core.AppLanguage.ARABIC, listener);
    }

    public static void show(
        final Activity activity,
        final CommunicationHelper.ActionType actionType,
        final String query,
        final List<CommunicationHelper.ContactMatch> contacts,
        final com.Looka.jeane.core.AppLanguage language,
        final OnContactSelectedListener listener
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (contacts == null || contacts.isEmpty()) return;

        final com.Looka.jeane.core.AppLanguage lang =
            language != null ? language : com.Looka.jeane.core.AppLanguage.ARABIC;
        final boolean isRtl = (lang == com.Looka.jeane.core.AppLanguage.ARABIC);

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final float density = activity.getResources().getDisplayMetrics().density;

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setLayoutDirection(isRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        sheet.setPadding(dp(density, 18), dp(density, 16), dp(density, 18), dp(density, 16));
        sheet.setBackground(roundRect(density, Color.rgb(10, 20, 40), Color.rgb(42, 82, 140), 1, 24));

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(activity);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(activity);
        title.setText(getTitleText(actionType, lang));
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Color.rgb(234, 243, 255));
        titleCol.addView(title);

        TextView subtitle = new TextView(activity);
        subtitle.setText(getSubtitleText(contacts.size(), query, lang));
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

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(0, dp(density, 12), 0, 0);
        scroll.addView(listContainer);

        for (int i = 0; i < contacts.size(); i++) {
            final CommunicationHelper.ContactMatch match = contacts.get(i);

            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(density, 56));
            row.setPadding(dp(density, 14), dp(density, 10), dp(density, 14), dp(density, 10));
            row.setBackground(roundRect(density, Color.rgb(16, 30, 56), Color.rgb(30, 58, 98), 1, 16));
            row.setClickable(true);
            row.setFocusable(true);

            LinearLayout textCol = new LinearLayout(activity);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView nameView = new TextView(activity);
            nameView.setText(match.displayName);
            nameView.setTextSize(15);
            nameView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            nameView.setTextColor(Color.rgb(234, 243, 255));
            nameView.setSingleLine(true);
            textCol.addView(nameView);

            TextView numView = new TextView(activity);
            numView.setText(match.phoneNumber);
            numView.setTextSize(12);
            numView.setTextColor(Color.rgb(138, 168, 210));
            numView.setSingleLine(true);
            numView.setTextDirection(View.TEXT_DIRECTION_LTR);
            textCol.addView(numView);

            row.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView actionPill = new TextView(activity);
            actionPill.setText(getActionText(actionType, lang));
            actionPill.setTextSize(12);
            actionPill.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            actionPill.setTextColor(Color.rgb(98, 214, 255));
            actionPill.setPadding(dp(density, 12), 0, dp(density, 4), 0);
            row.addView(actionPill, new LinearLayout.LayoutParams(-2, -2));

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                    if (listener != null) {
                        listener.onContactSelected(match);
                    }
                }
            });

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = dp(density, 8);
            listContainer.addView(row, rowParams);
        }

        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, -2);
        sheet.addView(scroll, scrollParams);

        dialog.setContentView(sheet);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(
                (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.92f),
                ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
        dialog.show();
    }

    private static String getTitleText(
        CommunicationHelper.ActionType actionType,
        com.Looka.jeane.core.AppLanguage lang
    ) {
        boolean isCall = actionType == CommunicationHelper.ActionType.CALL;
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) {
            return isCall ? "Choose a contact to call" : "Choose a contact to message";
        }
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) {
            return isCall ? "電話する連絡先を選択" : "メッセージを送る連絡先を選択";
        }
        return isCall ? "اختر جهة اتصال للاتصال" : "اختر جهة اتصال للرسالة";
    }

    private static String getSubtitleText(int count, String query, com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) {
            return count + " matches for \"" + query + "\"";
        }
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) {
            return "「" + query + "」に" + count + "件一致しました";
        }
        return count + " نتائج مطابقة لـ \"" + query + "\"";
    }

    private static String getCloseText(com.Looka.jeane.core.AppLanguage lang) {
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return "Close";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return "閉じる";
        return "إغلاق";
    }

    private static String getActionText(
        CommunicationHelper.ActionType actionType,
        com.Looka.jeane.core.AppLanguage lang
    ) {
        boolean isCall = actionType == CommunicationHelper.ActionType.CALL;
        if (lang == com.Looka.jeane.core.AppLanguage.ENGLISH) return isCall ? "Call" : "SMS";
        if (lang == com.Looka.jeane.core.AppLanguage.JAPANESE) return isCall ? "発信" : "送信";
        return isCall ? "اتصال" : "رسالة";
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
