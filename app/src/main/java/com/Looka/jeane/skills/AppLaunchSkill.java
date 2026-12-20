package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AppLaunchSkill implements Skill {

    private static final String[] AR_PREFIXES = new String[]{
        "افتحلي", "افتح لي", "افتح", "شغلي", "شغل لي", "شغل", "ابدا", "تطبيق", "برنامج"
    };

    private static final String[] EN_PREFIXES = new String[]{
        "open app", "open the", "open", "launch the", "launch", "start app", "start", "run"
    };

    private static final String[] JA_SUFFIXES = new String[]{
        "を開いてください", "を開いて", "をひらいて", "を起動してください", "を起動して", "を起動",
        "開いて", "ひらいて", "起動して", "起動", "きどう", "アプリ"
    };

    // Common multilingual aliases so Arabic/Japanese names find English-labeled apps and vice versa
    private static final Map<String, String[]> ALIASES = buildAliases();

    private static Map<String, String[]> buildAliases() {
        Map<String, String[]> map = new HashMap<String, String[]>();
        map.put("واتساب", new String[]{"whatsapp"});
        map.put("واتس", new String[]{"whatsapp"});
        map.put("ワッツアップ", new String[]{"whatsapp"});
        map.put("تلغرام", new String[]{"telegram"});
        map.put("تيليجرام", new String[]{"telegram"});
        map.put("テレグラム", new String[]{"telegram"});
        map.put("انستغرام", new String[]{"instagram"});
        map.put("انستقرام", new String[]{"instagram"});
        map.put("インスタ", new String[]{"instagram"});
        map.put("インスタグラム", new String[]{"instagram"});
        map.put("فيسبوك", new String[]{"facebook"});
        map.put("فيس", new String[]{"facebook"});
        map.put("フェイスブック", new String[]{"facebook"});
        map.put("تيك توك", new String[]{"tiktok"});
        map.put("تيكتوك", new String[]{"tiktok"});
        map.put("ティックトック", new String[]{"tiktok"});
        map.put("كروم", new String[]{"chrome"});
        map.put("المتصفح", new String[]{"chrome", "browser", "firefox", "brave", "edge"});
        map.put("متصفح", new String[]{"chrome", "browser", "firefox", "brave", "edge"});
        map.put("クローム", new String[]{"chrome"});
        map.put("ブラウザ", new String[]{"chrome", "browser"});
        map.put("خرائط", new String[]{"maps", "google maps"});
        map.put("الخرائط", new String[]{"maps", "google maps"});
        map.put("خريطه", new String[]{"maps"});
        map.put("マップ", new String[]{"maps"});
        map.put("地図", new String[]{"maps"});
        map.put("جيميل", new String[]{"gmail"});
        map.put("بريد", new String[]{"gmail", "mail", "email"});
        map.put("البريد", new String[]{"gmail", "mail", "email"});
        map.put("メール", new String[]{"gmail", "mail"});
        map.put("اله حاسبه", new String[]{"calculator", "calc"});
        map.put("الحاسبه", new String[]{"calculator", "calc"});
        map.put("حاسبه", new String[]{"calculator", "calc"});
        map.put("電卓", new String[]{"calculator", "calc"});
        map.put("الساعه", new String[]{"clock"});
        map.put("ساعه", new String[]{"clock"});
        map.put("المنبه", new String[]{"clock", "alarm"});
        map.put("منبه", new String[]{"clock", "alarm"});
        map.put("時計", new String[]{"clock"});
        map.put("التقويم", new String[]{"calendar"});
        map.put("تقويم", new String[]{"calendar"});
        map.put("カレンダー", new String[]{"calendar"});
        map.put("الرسائل", new String[]{"messages", "sms", "messaging"});
        map.put("رسائل", new String[]{"messages", "sms", "messaging"});
        map.put("メッセージ", new String[]{"messages"});
        map.put("الهاتف", new String[]{"phone", "dialer", "dial"});
        map.put("هاتف", new String[]{"phone", "dialer", "dial"});
        map.put("اتصال", new String[]{"phone", "dialer"});
        map.put("電話", new String[]{"phone"});
        map.put("جهات الاتصال", new String[]{"contacts"});
        map.put("الاسماء", new String[]{"contacts"});
        map.put("連絡先", new String[]{"contacts"});
        map.put("الصور", new String[]{"photos", "gallery"});
        map.put("صور", new String[]{"photos", "gallery"});
        map.put("المعرض", new String[]{"gallery", "photos"});
        map.put("معرض", new String[]{"gallery", "photos"});
        map.put("フォト", new String[]{"photos", "gallery"});
        map.put("ギャラリー", new String[]{"gallery", "photos"});
        map.put("الملفات", new String[]{"files", "file manager", "my files"});
        map.put("ملفات", new String[]{"files", "file manager", "my files"});
        map.put("ファイル", new String[]{"files"});
        map.put("متجر بلاي", new String[]{"play store", "google play"});
        map.put("بلاي ستور", new String[]{"play store"});
        map.put("プレイストア", new String[]{"play store"});
        map.put("سبوتيفاي", new String[]{"spotify"});
        map.put("スポティファイ", new String[]{"spotify"});
        map.put("موسيقى", new String[]{"music", "spotify", "yt music"});
        map.put("الموسيقى", new String[]{"music", "spotify", "yt music"});
        map.put("音楽", new String[]{"music", "spotify"});
        map.put("ديسكورد", new String[]{"discord"});
        map.put("نتفليكس", new String[]{"netflix"});
        map.put("تويتر", new String[]{"twitter", "x"});
        map.put("ترجمه", new String[]{"translate"});
        map.put("الترجمه", new String[]{"translate"});
        map.put("翻訳", new String[]{"translate"});
        map.put("ملاحظات", new String[]{"notes", "keep", "keep notes"});
        map.put("الملاحظات", new String[]{"notes", "keep", "keep notes"});
        map.put("メモ", new String[]{"notes", "keep"});
        map.put("درايف", new String[]{"drive", "google drive"});
        map.put("يوتيوب", new String[]{"youtube"});
        map.put("ユーチューブ", new String[]{"youtube"});
        map.put("اعدادات", new String[]{"settings"});
        map.put("設定", new String[]{"settings"});
        map.put("كاميرا", new String[]{"camera"});
        map.put("カメラ", new String[]{"camera"});
        return map;
    }

    private static class AppEntry {
        final String packageName;
        final String label;
        final String normalizedLabel;
        final String normalizedPkg;

        AppEntry(String packageName, String label, String normalizedLabel, String normalizedPkg) {
            this.packageName = packageName;
            this.label = label;
            this.normalizedLabel = normalizedLabel;
            this.normalizedPkg = normalizedPkg;
        }
    }

    @Override
    public boolean canHandle(String normalizedCommand) {
        if (isListAppsCommand(normalizedCommand)) {
            return true;
        }
        String trimmed = normalizedCommand.trim();
        for (int i = 0; i < AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(AR_PREFIXES[i]).trim();
            if (trimmed.equals(p) || trimmed.startsWith(p + " ")) {
                return true;
            }
        }
        for (int i = 0; i < EN_PREFIXES.length; i++) {
            String p = EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                return true;
            }
        }
        return CommandText.containsAnyPhrase(normalizedCommand, JA_SUFFIXES);
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        if (isListAppsCommand(normalizedCommand)) {
            return listInstalledApps(context, language);
        }

        String targetQuery = extractTargetName(normalizedCommand);
        if (targetQuery.isEmpty()) {
            if (language == AppLanguage.ENGLISH) {
                return "Which app would you like me to open?";
            }
            if (language == AppLanguage.JAPANESE) {
                return "どのアプリを開きますか？";
            }
            return "ما اسم التطبيق الذي تريد فتحه؟";
        }

        return findAndLaunch(context, targetQuery, language, true);
    }

    // Allows launching an app even when the user says only its name without "open"
    public String tryLaunchByDirectName(Context context, String normalizedCommand, AppLanguage language) {
        String trimmed = normalizedCommand.trim();
        if (trimmed.length() < 2 || trimmed.length() > 32) {
            return null;
        }
        return findAndLaunch(context, trimmed, language, false);
    }

    private boolean isListAppsCommand(String normalizedCommand) {
        return CommandText.containsAny(
                normalizedCommand,
                "التطبيقات", "كل التطبيقات", "قائمه التطبيقات",
                "list apps", "all apps", "my apps", "what apps", "show apps")
            || CommandText.containsAnyPhrase(
                normalizedCommand,
                "アプリ一覧", "アプリリスト", "すべてのアプリ");
    }

    private List<AppEntry> loadInstalledApps(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
        Map<String, AppEntry> unique = new HashMap<String, AppEntry>();
        String ownPkg = context.getPackageName();

        for (int i = 0; i < resolved.size(); i++) {
            ResolveInfo info = resolved.get(i);
            if (info.activityInfo == null) continue;
            String pkg = info.activityInfo.packageName;
            if (pkg == null || pkg.equals(ownPkg) || unique.containsKey(pkg)) continue;

            CharSequence labelSeq = info.loadLabel(pm);
            String label = labelSeq != null ? labelSeq.toString().trim() : pkg;
            String normLabel = CommandText.normalize(label).trim();
            String normPkg = CommandText.normalize(pkg.replace('.', ' ').replace('_', ' ')).trim();
            unique.put(pkg, new AppEntry(pkg, label, normLabel, normPkg));
        }

        List<AppEntry> list = new ArrayList<AppEntry>(unique.values());
        Collections.sort(list, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return list;
    }

    private String listInstalledApps(Context context, AppLanguage language) {
        List<AppEntry> apps = loadInstalledApps(context);
        if (apps.isEmpty()) {
            if (language == AppLanguage.ENGLISH) {
                return "I couldn't find any launchable apps on this device.";
            }
            if (language == AppLanguage.JAPANESE) {
                return "起動可能なアプリが見つかりませんでした。";
            }
            return "لم أجد تطبيقات قابلة للفتح على هذا الجهاز.";
        }

        int previewCount = Math.min(10, apps.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < previewCount; i++) {
            if (i > 0) sb.append(language == AppLanguage.JAPANESE ? "、" : "، ");
            sb.append(apps.get(i).label);
        }
        if (apps.size() > previewCount) {
            sb.append("...");
        }

        if (language == AppLanguage.ENGLISH) {
            return "I can access " + apps.size() + " apps, including: " + sb.toString();
        }
        if (language == AppLanguage.JAPANESE) {
            return apps.size() + "個のアプリにアクセスできます。例: " + sb.toString();
        }
        return "يمكنني الوصول إلى " + apps.size() + " تطبيقاً، منها: " + sb.toString();
    }

    private String extractTargetName(String normalizedCommand) {
        String s = normalizedCommand.trim();

        for (int i = 0; i < AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(AR_PREFIXES[i]).trim();
            if (s.startsWith(p + " ")) {
                s = s.substring(p.length()).trim();
                break;
            }
        }
        for (int i = 0; i < EN_PREFIXES.length; i++) {
            String p = EN_PREFIXES[i];
            if (s.startsWith(p + " ")) {
                s = s.substring(p.length()).trim();
                break;
            }
        }
        for (int i = 0; i < JA_SUFFIXES.length; i++) {
            String suf = CommandText.normalize(JA_SUFFIXES[i]).trim();
            if (!suf.isEmpty() && s.contains(suf)) {
                s = s.replace(suf, " ").trim();
            }
        }

        // Strip common filler words
        String[] fillers = new String[]{"تطبيق", "برنامج", "من فضلك", "لو سمحت", "please", "app", "application"};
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

    private List<String> expandCandidates(String query) {
        List<String> candidates = new ArrayList<String>();
        candidates.add(query);
        String stripped = query;
        if (stripped.startsWith("ال") && stripped.length() > 3) {
            stripped = stripped.substring(2);
            candidates.add(stripped);
        }

        String[] directAliases = ALIASES.get(query);
        if (directAliases != null) {
            for (int i = 0; i < directAliases.length; i++) {
                candidates.add(directAliases[i]);
            }
        }
        String[] strippedAliases = ALIASES.get(stripped);
        if (strippedAliases != null) {
            for (int i = 0; i < strippedAliases.length; i++) {
                candidates.add(strippedAliases[i]);
            }
        }
        return candidates;
    }

    private String findAndLaunch(
        Context context, String rawQuery, AppLanguage language, boolean replyOnNotFound
    ) {
        List<AppEntry> apps = loadInstalledApps(context);
        List<String> candidates = expandCandidates(rawQuery);

        AppEntry best = null;
        int bestScore = 0;

        for (int i = 0; i < apps.size(); i++) {
            AppEntry entry = apps.get(i);
            for (int c = 0; c < candidates.size(); c++) {
                String q = candidates.get(c).toLowerCase(Locale.ROOT).trim();
                if (q.isEmpty()) continue;

                int score = scoreMatch(entry, q, c > 0);
                if (score > bestScore) {
                    bestScore = score;
                    best = entry;
                }
            }
        }

        if (best != null && bestScore >= (replyOnNotFound ? 50 : 80)) {
            Intent launchIntent = context.getPackageManager()
                .getLaunchIntentForPackage(best.packageName);
            boolean opened = launchIntent != null && IntentLauncher.launch(context, launchIntent);
            if (opened) {
                if (language == AppLanguage.ENGLISH) {
                    return "Opening " + best.label + ".";
                }
                if (language == AppLanguage.JAPANESE) {
                    return best.label + "を開きます。";
                }
                return "حاضر، أفتح " + best.label + ".";
            }
            if (language == AppLanguage.ENGLISH) {
                return "Couldn't open " + best.label + ".";
            }
            if (language == AppLanguage.JAPANESE) {
                return best.label + "を開けませんでした。";
            }
            return "تعذر فتح " + best.label + ".";
        }

        if (!replyOnNotFound) {
            return null;
        }

        if (language == AppLanguage.ENGLISH) {
            return "I couldn't find an app named \"" + rawQuery + "\" on this device.";
        }
        if (language == AppLanguage.JAPANESE) {
            return "この端末に「" + rawQuery + "」というアプリは見つかりませんでした。";
        }
        return "لم أجد تطبيقاً باسم \"" + rawQuery + "\" على هذا الجهاز.";
    }

    private int scoreMatch(AppEntry entry, String query, boolean isAlias) {
        String label = entry.normalizedLabel;
        int aliasPenalty = isAlias ? 4 : 0;

        if (label.equals(query)) {
            return 100 - aliasPenalty;
        }
        if (query.length() >= 2 && (" " + label + " ").contains(" " + query + " ")) {
            return 90 - aliasPenalty;
        }
        if (query.length() >= 2 && label.startsWith(query)) {
            return 82 - aliasPenalty;
        }
        if (query.length() >= 3 && entry.normalizedPkg.contains(" " + query + " ")) {
            return 74 - aliasPenalty;
        }
        if (query.length() >= 2 && label.contains(query)) {
            return 66 - aliasPenalty;
        }
        if (label.length() >= 2 && query.contains(label)) {
            return 56 - aliasPenalty;
        }
        if (query.length() >= 3 && entry.normalizedPkg.contains(query)) {
            return 52 - aliasPenalty;
        }
        return 0;
    }
}
