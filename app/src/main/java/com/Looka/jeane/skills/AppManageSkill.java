package com.Looka.jeane.skills;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.view.Window;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.List;

/**
 * Installs apps via Google Play Store search and uninstalls installed apps
 * strictly after an in-app confirmation AlertDialog that launches the official
 * system Intent.ACTION_DELETE screen.
 * Pure Java, zero lambdas.
 */
public class AppManageSkill implements Skill {

    public interface OnUninstallResultListener {
        void onResult(String statusMessage);
    }

    private static final String[] INSTALL_AR_PREFIXES = new String[]{
        "حمل لي تطبيق", "حمل لي برنامج", "نزل لي تطبيق", "نزل لي برنامج",
        "تحميل تطبيق", "تحميل برنامج", "تنزيل تطبيق", "تنزيل برنامج", "تثبيت تطبيق", "تثبيت برنامج",
        "حمل تطبيق", "حمل برنامج", "نزل تطبيق", "نزل برنامج", "ثبت تطبيق", "ثبت برنامج",
        "حمل", "نزل", "ثبت"
    };

    private static final String[] INSTALL_EN_PREFIXES = new String[]{
        "install the app", "install app", "download the app", "download app",
        "get the app", "get app", "install"
    };

    private static final String[] INSTALL_JA_SUFFIXES = new String[]{
        "アプリをインストールして", "アプリをインストール", "をインストールして",
        "をインストール", "インストールして", "アプリをダウンロードして",
        "アプリをダウンロード", "をダウンロードして", "をダウンロード"
    };

    private static final String[] UNINSTALL_AR_PREFIXES = new String[]{
        "الغاء تثبيت تطبيق", "الغاء تثبيت برنامج", "الغاء تثبيت",
        "الغي تثبيت تطبيق", "الغي تثبيت برنامج", "الغي تثبيت",
        "الغ تثبيت تطبيق", "الغ تثبيت برنامج", "الغ تثبيت",
        "ازاله تطبيق", "ازاله برنامج", "ازل تطبيق", "ازل برنامج",
        "حذف تطبيق", "حذف برنامج", "احذف تطبيق", "احذف برنامج",
        "امسح تطبيق", "امسح برنامج", "احذف", "امسح", "ازل"
    };

    private static final String[] UNINSTALL_EN_PREFIXES = new String[]{
        "uninstall the app", "uninstall app", "uninstall",
        "delete the app", "delete app", "remove the app", "remove app"
    };

    private static final String[] UNINSTALL_JA_SUFFIXES = new String[]{
        "アプリをアンインストールして", "アプリをアンインストール",
        "をアンインストールして", "をアンインストール", "アンインストールして",
        "アプリを削除して", "アプリを削除", "アプリを消して"
    };

    private static final String[] NON_APP_TARGETS = new String[]{
        "المحادثه", "محادثه", "الدردشه", "دردشه", "الشات", "الذاكره", "ذاكره",
        "الرساله", "رساله", "الرسائل", "رسائل", "الملف", "ملف", "الملفات",
        "الصوره", "صوره", "الصور", "الفيديو", "فيديو", "الاغنيه", "اغنيه",
        "الكتاب", "كتاب", "الدرس", "درس", "المذكره", "مذكره", "الملاحظه", "ملاحظه",
        "الرقم", "رقم", "المنبه", "منبه", "التحديث", "تحديث", "الكل", "كل", "شيء",
        "النص", "الكود", "السطر", "الصفحه", "الامر", "الاوامر", "الاختصار",
        "chat", "message", "messages", "memory", "memories", "history", "conversation",
        "file", "files", "pdf", "mp3", "photo", "photos", "image", "video", "song",
        "music", "book", "note", "notes", "alarm", "contact", "update", "it", "this", "that", "all"
    };

    private List<AppMatcher.AppEntry> pendingUninstallMatches = null;

    public List<AppMatcher.AppEntry> consumePendingUninstallMatches() {
        List<AppMatcher.AppEntry> list = pendingUninstallMatches;
        pendingUninstallMatches = null;
        return list;
    }

    @Override
    public boolean canHandle(String normalizedCommand) {
        if (normalizedCommand == null) return false;
        String installQuery = extractInstallQuery(normalizedCommand);
        if (installQuery != null && !installQuery.isEmpty()) {
            return true;
        }
        String uninstallQuery = extractUninstallQuery(normalizedCommand);
        return uninstallQuery != null && !uninstallQuery.isEmpty();
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        pendingUninstallMatches = null;

        String uninstallQuery = extractUninstallQuery(normalizedCommand);
        if (uninstallQuery != null && !uninstallQuery.isEmpty()) {
            return prepareUninstall(context, uninstallQuery, language);
        }

        String installQuery = extractInstallQuery(normalizedCommand);
        if (installQuery != null && !installQuery.isEmpty()) {
            return openPlayStoreSearch(context, installQuery, language);
        }

        return text(language,
            "اذكر اسم التطبيق الذي تريد تحميله أو حذفه.",
            "Please specify the app name to install or uninstall.",
            "インストールまたはアンインストールするアプリ名を指定してください。");
    }

    private String openPlayStoreSearch(Context context, String query, AppLanguage language) {
        String encoded;
        try {
            encoded = URLEncoder.encode(query, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            encoded = Uri.encode(query);
        }

        Intent marketIntent = new Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://search?q=" + encoded + "&c=apps")
        );
        if (IntentLauncher.launch(context, marketIntent)) {
            return text(language,
                "فتحت متجر Google Play للبحث عن \"" + query + "\".",
                "Opening Google Play to search for \"" + query + "\".",
                "Google Playで「" + query + "」を検索しています。");
        }

        Intent webIntent = new Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/search?q=" + encoded + "&c=apps")
        );
        if (IntentLauncher.launch(context, webIntent)) {
            return text(language,
                "فتحت صفحة متجر Google Play في المتصفح للبحث عن \"" + query + "\".",
                "Opening Google Play in the browser for \"" + query + "\".",
                "ブラウザでGoogle Playを開いて「" + query + "」を検索します。");
        }

        return text(language,
            "تعذر فتح متجر التطبيقات للبحث عن \"" + query + "\".",
            "Couldn't open the Play Store for \"" + query + "\".",
            "Playストアを開けませんでした。");
    }

    private String prepareUninstall(Context context, String query, AppLanguage language) {
        List<AppMatcher.ScoredApp> scored = AppMatcher.search(context, query, 54);
        if (scored.isEmpty()) {
            return text(language,
                "لم أجد تطبيقاً مثبتاً باسم \"" + query + "\" لإلغاء تثبيته.",
                "Couldn't find an installed app matching \"" + query + "\" to uninstall.",
                "「" + query + "」に一致するインストール済みアプリが見つかりませんでした。");
        }

        java.util.ArrayList<AppMatcher.AppEntry> entries = new java.util.ArrayList<AppMatcher.AppEntry>();
        AppMatcher.ScoredApp top = scored.get(0);
        if (scored.size() == 1 || (top.score >= 88 && (top.score - scored.get(1).score) >= 8)) {
            entries.add(top.entry);
            pendingUninstallMatches = entries;
            return text(language,
                "تأكيد إلغاء تثبيت \"" + top.entry.label + "\"؟ اضغط تأكيد لفتح شاشة النظام.",
                "Confirm uninstalling \"" + top.entry.label + "\"? Tap confirm to open the system dialog.",
                "「" + top.entry.label + "」をアンインストールしますか？確認をタップしてください。");
        }

        int limit = Math.min(5, scored.size());
        for (int i = 0; i < limit; i++) {
            entries.add(scored.get(i).entry);
        }
        pendingUninstallMatches = entries;
        return text(language,
            "وجدت أكثر من تطبيق مطابق لـ \"" + query + "\". اختر التطبيق المراد إلغاء تثبيته.",
            "Found multiple apps matching \"" + query + "\". Please select one to uninstall.",
            "「" + query + "」に近いアプリが複数見つかりました。アンインストールするアプリを選んでください。");
    }

    public static void showUninstallConfirmDialog(
        final Activity activity,
        final List<AppMatcher.AppEntry> matches,
        final AppLanguage uiLang,
        final OnUninstallResultListener listener
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()
                || matches == null || matches.isEmpty()) {
            return;
        }
        final AppLanguage lang = uiLang != null ? uiLang : AppLanguage.ARABIC;

        if (matches.size() == 1) {
            showSingleConfirmDialog(activity, matches.get(0), lang, listener);
            return;
        }

        final String[] labels = new String[matches.size()];
        for (int i = 0; i < matches.size(); i++) {
            labels[i] = matches.get(i).label;
        }

        String title = staticText(lang,
            "اختر التطبيق لإلغاء التثبيت",
            "Choose App to Uninstall",
            "アンインストールするアプリを選択");
        String cancel = staticText(lang, "إلغاء", "Cancel", "キャンセル");

        final AlertDialog picker = new AlertDialog.Builder(activity)
            .setTitle(title)
            .setItems(labels, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    dialog.dismiss();
                    if (which >= 0 && which < matches.size()) {
                        showSingleConfirmDialog(activity, matches.get(which), lang, listener);
                    }
                }
            })
            .setNegativeButton(cancel, null)
            .create();

        applyDirectionOnShow(picker, lang);
        picker.show();
    }

    private static void showSingleConfirmDialog(
        final Activity activity,
        final AppMatcher.AppEntry entry,
        final AppLanguage lang,
        final OnUninstallResultListener listener
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || entry == null) {
            return;
        }

        String title = staticText(lang,
            "تأكيد إلغاء التثبيت",
            "Confirm Uninstall",
            "アンインストールの確認");
        String message = staticText(lang,
            "هل تريد فتح شاشة النظام لإلغاء تثبيت \"" + entry.label + "\"؟",
            "Open the Android system screen to uninstall \"" + entry.label + "\"?",
            "「" + entry.label + "」のアンインストール画面を開きますか？");
        String confirm = staticText(lang, "إلغاء التثبيت", "Uninstall", "アンインストール");
        String cancel = staticText(lang, "إلغاء", "Cancel", "キャンセル");

        final AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(confirm, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    Intent deleteIntent = new Intent(
                        Intent.ACTION_DELETE,
                        Uri.parse("package:" + entry.packageName)
                    );
                    boolean launched = IntentLauncher.launch(activity, deleteIntent);
                    AppMatcher.invalidateCache();
                    if (listener != null) {
                        if (launched) {
                            listener.onResult(staticText(lang,
                                "فتحت شاشة النظام لإلغاء تثبيت " + entry.label + ".",
                                "Opened system uninstall screen for " + entry.label + ".",
                                entry.label + "のアンインストール画面を開きました。"));
                        } else {
                            listener.onResult(staticText(lang,
                                "تعذر فتح شاشة إلغاء تثبيت " + entry.label + ".",
                                "Couldn't open uninstall screen for " + entry.label + ".",
                                entry.label + "のアンインストール画面を開けませんでした。"));
                        }
                    }
                }
            })
            .setNegativeButton(cancel, null)
            .create();

        applyDirectionOnShow(dialog, lang);
        dialog.show();
    }

    private static void applyDirectionOnShow(final AlertDialog dialog, final AppLanguage lang) {
        final int dir = (lang == AppLanguage.ARABIC)
            ? View.LAYOUT_DIRECTION_RTL
            : View.LAYOUT_DIRECTION_LTR;
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                Window window = dialog.getWindow();
                if (window != null && window.getDecorView() != null) {
                    window.getDecorView().setLayoutDirection(dir);
                }
            }
        });
    }

    private String extractInstallQuery(String normalizedCommand) {
        String trimmed = normalizedCommand.trim();
        for (int i = 0; i < INSTALL_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(INSTALL_AR_PREFIXES[i]).trim();
            if (trimmed.startsWith(p + " ")) {
                String tail = stripTargetFillers(trimmed.substring(p.length()).trim());
                boolean isShortVerb = p.equals("حمل") || p.equals("نزل") || p.equals("ثبت");
                if (isValidTarget(tail, isShortVerb ? 3 : 5)) {
                    return tail;
                }
                return null;
            }
        }
        for (int i = 0; i < INSTALL_EN_PREFIXES.length; i++) {
            String p = INSTALL_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                String tail = stripTargetFillers(trimmed.substring(p.length()).trim());
                boolean isShortVerb = p.equals("install");
                if (isValidTarget(tail, isShortVerb ? 3 : 5)) {
                    return tail;
                }
                return null;
            }
        }
        for (int i = 0; i < INSTALL_JA_SUFFIXES.length; i++) {
            String suf = CommandText.normalize(INSTALL_JA_SUFFIXES[i]).trim();
            if (!suf.isEmpty() && trimmed.contains(suf)) {
                String tail = stripTargetFillers(trimmed.replace(suf, " ").trim());
                if (isValidTarget(tail, 5)) {
                    return tail;
                }
            }
        }
        return null;
    }

    private String extractUninstallQuery(String normalizedCommand) {
        String trimmed = normalizedCommand.trim();
        for (int i = 0; i < UNINSTALL_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(UNINSTALL_AR_PREFIXES[i]).trim();
            if (trimmed.startsWith(p + " ")) {
                String tail = stripTargetFillers(trimmed.substring(p.length()).trim());
                boolean isShortVerb = p.equals("احذف") || p.equals("امسح") || p.equals("ازل");
                if (isValidTarget(tail, isShortVerb ? 3 : 5)) {
                    return tail;
                }
                return null;
            }
        }
        for (int i = 0; i < UNINSTALL_EN_PREFIXES.length; i++) {
            String p = UNINSTALL_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                String tail = stripTargetFillers(trimmed.substring(p.length()).trim());
                if (isValidTarget(tail, 4)) {
                    return tail;
                }
                return null;
            }
        }
        for (int i = 0; i < UNINSTALL_JA_SUFFIXES.length; i++) {
            String suf = CommandText.normalize(UNINSTALL_JA_SUFFIXES[i]).trim();
            if (!suf.isEmpty() && trimmed.contains(suf)) {
                String tail = stripTargetFillers(trimmed.replace(suf, " ").trim());
                if (isValidTarget(tail, 5)) {
                    return tail;
                }
            }
        }
        return null;
    }

    private String stripTargetFillers(String input) {
        String s = input.trim();
        String[] fillers = new String[]{
            "من المتجر", "من متجر بلاي", "من جوجل بلاي", "من بلاي ستور", "من الهاتف", "من جهازي",
            "تطبيق", "برنامج", "من فضلك", "لو سمحت",
            "from play store", "from google play", "on my phone", "from my phone",
            "please", "the", "app", "application"
        };
        for (int i = 0; i < fillers.length; i++) {
            String f = CommandText.normalize(fillers[i]).trim();
            if (s.startsWith(f + " ")) {
                s = s.substring(f.length()).trim();
            }
            if (s.endsWith(" " + f)) {
                s = s.substring(0, s.length() - f.length()).trim();
            }
        }
        return s.replaceAll("\\s+", " ").trim();
    }

    private boolean isValidTarget(String target, int maxWords) {
        if (target == null || target.isEmpty() || target.length() < 2) return false;
        String[] words = target.split("\\s+");
        if (words.length > maxWords) return false;
        for (int i = 0; i < words.length; i++) {
            for (int j = 0; j < NON_APP_TARGETS.length; j++) {
                if (words[i].equals(CommandText.normalize(NON_APP_TARGETS[j]).trim())) {
                    return false;
                }
            }
        }
        return true;
    }

    private String text(AppLanguage language, String ar, String en, String ja) {
        return staticText(language, ar, en, ja);
    }

    private static String staticText(AppLanguage language, String ar, String en, String ja) {
        if (language == AppLanguage.ENGLISH) return en;
        if (language == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
