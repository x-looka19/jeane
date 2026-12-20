package com.Looka.jeane.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.memory.LocalMemoryStore;
import java.util.List;

/**
 * Deep-ocean glass dialog for viewing, adding, deleting, and clearing
 * device-local facts/preferences and learned custom commands.
 * Pure Java, zero lambdas, zero external libraries.
 */
public final class MemoryManagerDialog {

    public interface OnMemoryChangedListener {
        void onMemoryChanged();
    }

    private static final int TAB_FACTS = 0;
    private static final int TAB_COMMANDS = 1;

    private static final int BG_SHEET = Color.rgb(10, 20, 40);
    private static final int BORDER_SHEET = Color.rgb(42, 82, 140);
    private static final int BG_ROW = Color.rgb(16, 30, 56);
    private static final int BORDER_ROW = Color.rgb(30, 58, 98);
    private static final int BG_TAB_ACTIVE = Color.rgb(24, 60, 118);
    private static final int BORDER_TAB_ACTIVE = Color.rgb(98, 214, 255);
    private static final int BG_TAB_INACTIVE = Color.rgb(14, 26, 48);
    private static final int BORDER_TAB_INACTIVE = Color.rgb(34, 62, 108);
    private static final int BG_BTN_SECONDARY = Color.rgb(18, 36, 68);
    private static final int BORDER_BTN_SECONDARY = Color.rgb(46, 88, 146);
    private static final int BG_BTN_ADD = Color.rgb(23, 66, 128);
    private static final int BORDER_BTN_ADD = Color.rgb(86, 178, 255);
    private static final int BG_BTN_DANGER = Color.rgb(58, 22, 34);
    private static final int BORDER_BTN_DANGER = Color.rgb(168, 66, 88);
    private static final int TEXT_PRIMARY = Color.rgb(234, 243, 255);
    private static final int TEXT_SECONDARY = Color.rgb(140, 168, 208);
    private static final int TEXT_ACCENT = Color.rgb(148, 206, 255);
    private static final int TEXT_CYAN = Color.rgb(98, 214, 255);
    private static final int TEXT_DANGER = Color.rgb(255, 148, 164);

    private MemoryManagerDialog() {}

    public static void show(
        final Activity activity,
        final LocalMemoryStore store,
        final AppLanguage language,
        final OnMemoryChangedListener listener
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

        // Header row
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleCol = new LinearLayout(activity);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(activity);
        title.setText(getTitle(lang));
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
            activity, density, getCloseLabel(lang),
            TEXT_ACCENT, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 20, 12
        );
        closeBtn.setContentDescription(getCloseLabel(lang));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        header.addView(closeBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));
        sheet.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // Tab switcher row
        LinearLayout tabRow = new LinearLayout(activity);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tabRowParams = new LinearLayout.LayoutParams(-1, -2);
        tabRowParams.topMargin = dp(density, 12);
        tabRowParams.bottomMargin = dp(density, 10);

        final Button factsTabBtn = makePillButton(
            activity, density, "", TEXT_PRIMARY, BG_TAB_ACTIVE, BORDER_TAB_ACTIVE, 18, 12
        );
        final Button commandsTabBtn = makePillButton(
            activity, density, "", TEXT_SECONDARY, BG_TAB_INACTIVE, BORDER_TAB_INACTIVE, 18, 12
        );

        LinearLayout.LayoutParams tabFactsParams = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
        setEndMargin(tabFactsParams, dp(density, 6), isRtl);
        tabRow.addView(factsTabBtn, tabFactsParams);

        LinearLayout.LayoutParams tabCmdParams = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
        setStartMargin(tabCmdParams, dp(density, 6), isRtl);
        tabRow.addView(commandsTabBtn, tabCmdParams);
        sheet.addView(tabRow, tabRowParams);

        // Scrollable list area
        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        final LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer);

        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, dp(density, 290));
        sheet.addView(scroll, scrollParams);

        // Footer actions: Add + Clear All
        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(-1, -2);
        footerParams.topMargin = dp(density, 12);

        final Button addBtn = makePillButton(
            activity, density, getAddButtonLabel(lang),
            TEXT_PRIMARY, BG_BTN_ADD, BORDER_BTN_ADD, 22, 13
        );
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
        setEndMargin(addParams, dp(density, 8), isRtl);
        footer.addView(addBtn, addParams);

        final Button clearAllBtn = makePillButton(
            activity, density, getClearAllLabel(lang),
            TEXT_DANGER, BG_BTN_DANGER, BORDER_BTN_DANGER, 22, 13
        );
        clearAllBtn.setContentDescription(getClearAllLabel(lang));
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(-2, dp(density, 48));
        footer.addView(clearAllBtn, clearParams);
        sheet.addView(footer, footerParams);

        final int[] activeTab = new int[]{TAB_FACTS};
        final Runnable[] renderRef = new Runnable[1];

        renderRef[0] = new Runnable() {
            @Override
            public void run() {
                int factCount = store.getFactCount();
                int aliasCount = store.getAliasCount();
                int total = factCount + aliasCount;

                subtitle.setText(getSubtitle(lang, factCount, aliasCount));
                factsTabBtn.setText(getFactsTabLabel(lang, factCount));
                commandsTabBtn.setText(getCommandsTabLabel(lang, aliasCount));

                boolean factsActive = activeTab[0] == TAB_FACTS;
                factsTabBtn.setTextColor(factsActive ? TEXT_PRIMARY : TEXT_SECONDARY);
                factsTabBtn.setBackground(roundRect(
                    density,
                    factsActive ? BG_TAB_ACTIVE : BG_TAB_INACTIVE,
                    factsActive ? BORDER_TAB_ACTIVE : BORDER_TAB_INACTIVE,
                    1, 18
                ));
                commandsTabBtn.setTextColor(!factsActive ? TEXT_PRIMARY : TEXT_SECONDARY);
                commandsTabBtn.setBackground(roundRect(
                    density,
                    !factsActive ? BG_TAB_ACTIVE : BG_TAB_INACTIVE,
                    !factsActive ? BORDER_TAB_ACTIVE : BORDER_TAB_INACTIVE,
                    1, 18
                ));

                clearAllBtn.setEnabled(total > 0);
                clearAllBtn.setAlpha(total > 0 ? 1.0f : 0.42f);

                listContainer.removeAllViews();

                if (factsActive) {
                    List<String> facts = store.getFacts();
                    if (facts.isEmpty()) {
                        addEmptyView(activity, density, listContainer, getEmptyFactsText(lang));
                    } else {
                        for (int i = 0; i < facts.size(); i++) {
                            final String fact = facts.get(i);
                            addFactRow(activity, density, listContainer, fact, lang, isRtl, new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    if (store.removeFact(fact)) {
                                        if (listener != null) listener.onMemoryChanged();
                                        renderRef[0].run();
                                    }
                                }
                            });
                        }
                    }
                } else {
                    List<LocalMemoryStore.CustomCommand> aliases = store.getAliases();
                    if (aliases.isEmpty()) {
                        addEmptyView(activity, density, listContainer, getEmptyCommandsText(lang));
                    } else {
                        for (int i = 0; i < aliases.size(); i++) {
                            final LocalMemoryStore.CustomCommand cmd = aliases.get(i);
                            addCommandRow(activity, density, listContainer, cmd, lang, isRtl, new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    if (store.removeAlias(cmd.normalizedTrigger)) {
                                        if (listener != null) listener.onMemoryChanged();
                                        renderRef[0].run();
                                    }
                                }
                            });
                        }
                    }
                }
            }
        };

        factsTabBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activeTab[0] = TAB_FACTS;
                renderRef[0].run();
            }
        });

        commandsTabBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activeTab[0] = TAB_COMMANDS;
                renderRef[0].run();
            }
        });

        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddDialog(activity, store, activeTab[0], lang, isRtl, listener, renderRef[0]);
            }
        });

        clearAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showClearAllConfirm(activity, store, lang, listener, renderRef[0]);
            }
        });

        renderRef[0].run();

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

    private static void showAddDialog(
        final Activity activity,
        final LocalMemoryStore store,
        final int tab,
        final AppLanguage lang,
        final boolean isRtl,
        final OnMemoryChangedListener listener,
        final Runnable onSaved
    ) {
        if (activity.isFinishing() || activity.isDestroyed()) return;

        final Dialog addDialog = new Dialog(activity);
        addDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        final float density = activity.getResources().getDisplayMetrics().density;

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(density, 18), dp(density, 16), dp(density, 18), dp(density, 16));
        card.setBackground(roundRect(density, BG_SHEET, BORDER_SHEET, 1, 22));
        applyDirection(card, isRtl);

        TextView title = new TextView(activity);
        title.setText(tab == TAB_FACTS ? getAddFactTitle(lang) : getAddCommandTitle(lang));
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(TEXT_PRIMARY);
        card.addView(title);

        final EditText firstInput = makeInput(
            activity, density,
            tab == TAB_FACTS ? getFactHint(lang) : getTriggerHint(lang)
        );
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(-1, dp(density, 48));
        p1.topMargin = dp(density, 12);
        card.addView(firstInput, p1);

        final EditText secondInput;
        if (tab == TAB_COMMANDS) {
            secondInput = makeInput(activity, density, getActionHint(lang));
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(-1, dp(density, 48));
            p2.topMargin = dp(density, 10);
            card.addView(secondInput, p2);
        } else {
            secondInput = null;
        }

        final TextView errorView = new TextView(activity);
        errorView.setTextSize(12);
        errorView.setTextColor(TEXT_DANGER);
        errorView.setVisibility(View.GONE);
        LinearLayout.LayoutParams errParams = new LinearLayout.LayoutParams(-1, -2);
        errParams.topMargin = dp(density, 8);
        card.addView(errorView, errParams);

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actParams = new LinearLayout.LayoutParams(-1, -2);
        actParams.topMargin = dp(density, 14);

        Button cancelBtn = makePillButton(
            activity, density, getCancelLabel(lang),
            TEXT_ACCENT, BG_BTN_SECONDARY, BORDER_BTN_SECONDARY, 20, 13
        );
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0, dp(density, 48), 1f);
        setEndMargin(cancelParams, dp(density, 8), isRtl);
        actions.addView(cancelBtn, cancelParams);

        Button saveBtn = makePillButton(
            activity, density, getSaveLabel(lang),
            TEXT_PRIMARY, BG_BTN_ADD, BORDER_BTN_ADD, 20, 13
        );
        actions.addView(saveBtn, new LinearLayout.LayoutParams(0, dp(density, 48), 1f));
        card.addView(actions, actParams);

        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addDialog.dismiss();
            }
        });

        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String v1 = firstInput.getText() != null ? firstInput.getText().toString().trim() : "";
                int status;
                if (tab == TAB_FACTS) {
                    status = store.addFactStrict(v1);
                } else {
                    String v2 = (secondInput != null && secondInput.getText() != null)
                        ? secondInput.getText().toString().trim() : "";
                    status = store.saveAliasStrict(v1, v2);
                }

                if (status == LocalMemoryStore.STATUS_ADDED || status == LocalMemoryStore.STATUS_UPDATED) {
                    addDialog.dismiss();
                    if (listener != null) listener.onMemoryChanged();
                    if (onSaved != null) onSaved.run();
                    return;
                }

                String err;
                if (status == LocalMemoryStore.STATUS_EMPTY) {
                    err = getEmptyInputError(lang, tab);
                } else if (status == LocalMemoryStore.STATUS_DUPLICATE) {
                    err = getDuplicateFactError(lang);
                } else {
                    err = getFullLimitError(lang, tab);
                }
                errorView.setText(err);
                errorView.setVisibility(View.VISIBLE);
            }
        });

        addDialog.setContentView(card);
        Window win = addDialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(
                (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.88f),
                ViewGroup.LayoutParams.WRAP_CONTENT
            );
            win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        addDialog.show();
    }

    private static void showClearAllConfirm(
        final Activity activity,
        final LocalMemoryStore store,
        final AppLanguage lang,
        final OnMemoryChangedListener listener,
        final Runnable onCleared
    ) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        int total = store.getFactCount() + store.getAliasCount();
        new AlertDialog.Builder(activity)
            .setTitle(getConfirmClearTitle(lang))
            .setMessage(getConfirmClearMessage(lang, total))
            .setPositiveButton(getClearAllLabel(lang), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    store.clearAll();
                    if (listener != null) listener.onMemoryChanged();
                    if (onCleared != null) onCleared.run();
                }
            })
            .setNegativeButton(getCancelLabel(lang), null)
            .show();
    }

    private static void addFactRow(
        Activity activity,
        float density,
        LinearLayout container,
        String fact,
        AppLanguage lang,
        boolean isRtl,
        View.OnClickListener onDelete
    ) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(density, 52));
        row.setPadding(dp(density, 12), dp(density, 8), dp(density, 12), dp(density, 8));
        row.setBackground(roundRect(density, BG_ROW, BORDER_ROW, 1, 16));

        TextView text = new TextView(activity);
        text.setText(fact);
        text.setTextSize(14);
        text.setTextColor(TEXT_PRIMARY);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1f);
        setEndMargin(textParams, dp(density, 8), isRtl);
        row.addView(text, textParams);

        Button delBtn = makePillButton(
            activity, density, getDeleteLabel(lang),
            TEXT_DANGER, BG_BTN_DANGER, BORDER_BTN_DANGER, 14, 12
        );
        delBtn.setContentDescription(getDeleteLabel(lang) + ": " + fact);
        delBtn.setPadding(dp(density, 10), 0, dp(density, 10), 0);
        delBtn.setMinWidth(dp(density, 56));
        delBtn.setOnClickListener(onDelete);
        row.addView(delBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.bottomMargin = dp(density, 8);
        container.addView(row, rowParams);
    }

    private static void addCommandRow(
        Activity activity,
        float density,
        LinearLayout container,
        LocalMemoryStore.CustomCommand cmd,
        AppLanguage lang,
        boolean isRtl,
        View.OnClickListener onDelete
    ) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(density, 56));
        row.setPadding(dp(density, 12), dp(density, 8), dp(density, 12), dp(density, 8));
        row.setBackground(roundRect(density, BG_ROW, BORDER_ROW, 1, 16));

        String arrow = isRtl ? " ← " : " → ";
        TextView text = new TextView(activity);
        text.setText(cmd.trigger + arrow + cmd.targetAction);
        text.setTextSize(14);
        text.setTextColor(TEXT_PRIMARY);
        text.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, -2, 1f);
        setEndMargin(textParams, dp(density, 8), isRtl);
        row.addView(text, textParams);

        Button delBtn = makePillButton(
            activity, density, getDeleteLabel(lang),
            TEXT_DANGER, BG_BTN_DANGER, BORDER_BTN_DANGER, 14, 12
        );
        delBtn.setContentDescription(getDeleteLabel(lang) + ": " + cmd.trigger);
        delBtn.setPadding(dp(density, 10), 0, dp(density, 10), 0);
        delBtn.setMinWidth(dp(density, 56));
        delBtn.setOnClickListener(onDelete);
        row.addView(delBtn, new LinearLayout.LayoutParams(-2, dp(density, 48)));

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.bottomMargin = dp(density, 8);
        container.addView(row, rowParams);
    }

    private static void addEmptyView(Activity activity, float density, LinearLayout container, String msg) {
        TextView empty = new TextView(activity);
        empty.setText(msg);
        empty.setTextSize(14);
        empty.setTextColor(TEXT_SECONDARY);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(density, 12), dp(density, 42), dp(density, 12), dp(density, 42));
        container.addView(empty, new LinearLayout.LayoutParams(-1, -2));
    }

    private static EditText makeInput(Activity activity, float density, String hint) {
        EditText input = new EditText(activity);
        input.setHint(hint);
        input.setHintTextColor(Color.rgb(112, 136, 178));
        input.setTextColor(TEXT_PRIMARY);
        input.setTextSize(14);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMaxLines(1);
        input.setHorizontallyScrolling(true);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setPadding(dp(density, 14), 0, dp(density, 14), 0);
        input.setMinimumHeight(dp(density, 48));
        input.setBackground(roundRect(density, BG_TAB_INACTIVE, BORDER_TAB_INACTIVE, 1, 18));
        return input;
    }

    private static Button makePillButton(
        Activity activity,
        float density,
        String label,
        int textColor,
        int fill,
        int stroke,
        int radiusDp,
        int textSizeSp
    ) {
        Button b = new Button(activity);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(textSizeSp);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setTextColor(textColor);
        b.setBackground(roundRect(density, fill, stroke, 1, radiusDp));
        b.setPadding(dp(density, 12), 0, dp(density, 12), 0);
        b.setMinWidth(dp(density, 48));
        b.setMinHeight(dp(density, 48));
        return b;
    }

    private static void applyDirection(View v, boolean isRtl) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            v.setLayoutDirection(isRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        }
    }

    private static void setEndMargin(LinearLayout.LayoutParams params, int px, boolean isRtl) {
        if (isRtl) {
            params.leftMargin = px;
        } else {
            params.rightMargin = px;
        }
    }

    private static void setStartMargin(LinearLayout.LayoutParams params, int px, boolean isRtl) {
        if (isRtl) {
            params.rightMargin = px;
        } else {
            params.leftMargin = px;
        }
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

    // --- Localized Strings (AR / EN / JA) ---

    private static String getTitle(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Local Memory";
        if (lang == AppLanguage.JAPANESE) return "ローカルメモリ";
        return "الذاكرة المحلية";
    }

    private static String getSubtitle(AppLanguage lang, int facts, int aliases) {
        if (lang == AppLanguage.ENGLISH) {
            return facts + " facts • " + aliases + " custom commands";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "情報 " + facts + "件 • コマンド " + aliases + "件";
        }
        return facts + " معلومة • " + aliases + " أمر مخصص";
    }

    private static String getFactsTabLabel(AppLanguage lang, int count) {
        if (lang == AppLanguage.ENGLISH) {
            return "Facts (" + count + "/" + LocalMemoryStore.MAX_FACTS + ")";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "情報 (" + count + "/" + LocalMemoryStore.MAX_FACTS + ")";
        }
        return "المعلومات (" + count + "/" + LocalMemoryStore.MAX_FACTS + ")";
    }

    private static String getCommandsTabLabel(AppLanguage lang, int count) {
        if (lang == AppLanguage.ENGLISH) {
            return "Commands (" + count + "/" + LocalMemoryStore.MAX_ALIASES + ")";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "コマンド (" + count + "/" + LocalMemoryStore.MAX_ALIASES + ")";
        }
        return "الأوامر (" + count + "/" + LocalMemoryStore.MAX_ALIASES + ")";
    }

    private static String getEmptyFactsText(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            return "No saved facts yet.\nTap \"Add\" or say \"remember that...\".";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "保存された情報はありません。\n「追加」または「〜を覚えて」で登録できます。";
        }
        return "لا توجد معلومات أو تفضيلات محفوظة بعد.\nاضغط «إضافة» أو قل «تذكري أن ...».";
    }

    private static String getEmptyCommandsText(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            return "No custom commands yet.\nTap \"Add\" or say \"when I say X do Y\".";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "カスタムコマンドはありません。\n「追加」または「XとはYという意味」で登録できます。";
        }
        return "لا توجد أوامر مخصصة بعد.\nاضغط «إضافة» أو قل «تعلّمي أن X يعني Y».";
    }

    private static String getCloseLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Close";
        if (lang == AppLanguage.JAPANESE) return "閉じる";
        return "إغلاق";
    }

    private static String getDeleteLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Delete";
        if (lang == AppLanguage.JAPANESE) return "削除";
        return "حذف";
    }

    private static String getAddButtonLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Add";
        if (lang == AppLanguage.JAPANESE) return "追加";
        return "إضافة";
    }

    private static String getClearAllLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Clear All";
        if (lang == AppLanguage.JAPANESE) return "すべて削除";
        return "مسح الكل";
    }

    private static String getCancelLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Cancel";
        if (lang == AppLanguage.JAPANESE) return "キャンセル";
        return "إلغاء";
    }

    private static String getSaveLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Save";
        if (lang == AppLanguage.JAPANESE) return "保存";
        return "حفظ";
    }

    private static String getAddFactTitle(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Add Fact or Preference";
        if (lang == AppLanguage.JAPANESE) return "情報を追加";
        return "إضافة معلومة أو تفضيل";
    }

    private static String getAddCommandTitle(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Add Custom Command";
        if (lang == AppLanguage.JAPANESE) return "カスタムコマンドを追加";
        return "إضافة أمر مخصص";
    }

    private static String getFactHint(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "e.g. I prefer short answers";
        if (lang == AppLanguage.JAPANESE) return "例: 短い回答が好き";
        return "مثال: أفضل الإجابات المختصرة";
    }

    private static String getTriggerHint(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Phrase you say (e.g. music)";
        if (lang == AppLanguage.JAPANESE) return "話す言葉 (例: 動画)";
        return "العبارة (مثال: شغّل فيديو)";
    }

    private static String getActionHint(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Actual command (e.g. open youtube)";
        if (lang == AppLanguage.JAPANESE) return "実行コマンド (例: YouTubeを開く)";
        return "الأمر الفعلي (مثال: افتح يوتيوب)";
    }

    private static String getEmptyInputError(AppLanguage lang, int tab) {
        if (lang == AppLanguage.ENGLISH) {
            return tab == TAB_FACTS ? "Please enter a non-empty fact." : "Please fill in both phrase and command.";
        }
        if (lang == AppLanguage.JAPANESE) {
            return tab == TAB_FACTS ? "内容を入力してください。" : "言葉とコマンドの両方を入力してください。";
        }
        return tab == TAB_FACTS ? "يرجى كتابة معلومة قبل الحفظ." : "يرجى إدخال العبارة والأمر الفعلي معاً.";
    }

    private static String getDuplicateFactError(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "This item is already saved.";
        if (lang == AppLanguage.JAPANESE) return "この情報はすでに保存されています。";
        return "هذه المعلومة محفوظة بالفعل.";
    }

    private static String getFullLimitError(AppLanguage lang, int tab) {
        int max = tab == TAB_FACTS ? LocalMemoryStore.MAX_FACTS : LocalMemoryStore.MAX_ALIASES;
        if (lang == AppLanguage.ENGLISH) {
            return "Limit reached (" + max + "). Delete an item first.";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "上限（" + max + "件）に達しました。不要な項目を削除してください。";
        }
        return "تم بلوغ الحد الأقصى (" + max + "). احذف عنصراً أولاً.";
    }

    private static String getConfirmClearTitle(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Clear All Local Memory?";
        if (lang == AppLanguage.JAPANESE) return "すべての記憶を削除しますか？";
        return "مسح جميع بيانات الذاكرة؟";
    }

    private static String getConfirmClearMessage(AppLanguage lang, int total) {
        if (lang == AppLanguage.ENGLISH) {
            return "This will permanently delete all " + total + " saved facts and custom commands.";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "保存されている " + total + " 件の情報とカスタムコマンドを完全に削除します。";
        }
        return "سيتم حذف جميع العناصر المحفوظة (" + total + " عنصر) نهائياً ولا يمكن التراجع.";
    }
}
