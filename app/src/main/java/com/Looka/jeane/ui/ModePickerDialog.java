package com.Looka.jeane.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.view.Window;
import android.widget.ListView;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.AssistantMode;

/**
 * Pure-Java assistant mode picker dialog supporting AR / EN / JA
 * and explicit RTL / LTR layout direction.
 */
public final class ModePickerDialog {

    public interface OnModeSelectedListener {
        void onModeSelected(AssistantMode mode);
    }

    private ModePickerDialog() {
    }

    public static void show(
        final Activity activity,
        final AssistantMode currentMode,
        final AppLanguage uiLang,
        final OnModeSelectedListener listener
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        final AppLanguage lang = uiLang != null ? uiLang : AppLanguage.ARABIC;
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        final int layoutDir = isRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR;

        final AssistantMode[] modes = AssistantMode.values();
        final String[] labels = new String[modes.length];
        int checked = 0;
        for (int i = 0; i < modes.length; i++) {
            labels[i] = modes[i].getDisplayName(lang);
            if (modes[i] == currentMode) {
                checked = i;
            }
        }

        String title;
        String cancelText;
        if (lang == AppLanguage.ENGLISH) {
            title = "Select Assistant Mode";
            cancelText = "Cancel";
        } else if (lang == AppLanguage.JAPANESE) {
            title = "アシスタントモードを選択";
            cancelText = "キャンセル";
        } else {
            title = "اختر وضع المساعد";
            cancelText = "إلغاء";
        }

        final AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(title)
            .setSingleChoiceItems(labels, checked, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    d.dismiss();
                    if (which >= 0 && which < modes.length && listener != null) {
                        listener.onModeSelected(modes[which]);
                    }
                }
            })
            .setNegativeButton(cancelText, null)
            .create();

        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                Window window = dialog.getWindow();
                if (window != null && window.getDecorView() != null) {
                    window.getDecorView().setLayoutDirection(layoutDir);
                }
                ListView listView = dialog.getListView();
                if (listView != null) {
                    listView.setLayoutDirection(layoutDir);
                }
            }
        });

        dialog.show();
    }
}
