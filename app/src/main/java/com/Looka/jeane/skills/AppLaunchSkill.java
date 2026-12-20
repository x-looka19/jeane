package com.Looka.jeane.skills;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;
import java.util.List;

/**
 * Searches installed apps via {@link AppMatcher} and opens them directly
 * from spoken or typed names in Arabic, English, and Japanese.
 * Pure Java, zero lambdas.
 */
public class AppLaunchSkill implements Skill {

    private static final String TAG = "AppLaunchSkill";

    private static final String[] SEARCH_AR_PREFIXES = new String[]{
        "ابحث لي عن تطبيق", "ابحث عن تطبيق", "ابحث عن برنامج", "ابحث عن",
        "دور لي على تطبيق", "دور على تطبيق", "دور على برنامج", "دور على",
        "فتش عن تطبيق", "فتش عن", "وين تطبيق", "اين تطبيق", "هل عندي تطبيق", "هل عندي"
    };

    private static final String[] SEARCH_EN_PREFIXES = new String[]{
        "search for app", "search app", "find the app", "find app", "look for app",
        "search for", "where is app", "where is", "do i have"
    };

    private static final String[] SEARCH_JA_MARKERS = new String[]{
        "アプリを検索", "アプリを探して", "を検索して", "を検索", "を探して", "はどこ"
    };

    private static final String[] OPEN_AR_PREFIXES = new String[]{
        "ممكن تفتح لي", "ممكن تفتحلي", "ممكن تفتح", "تقدر تفتح لي", "تقدر تفتح",
        "اريد فتح", "ابغي افتح", "ابغى افتح", "عايز افتح", "بغيت نفتح", "بغيت افتح",
        "ابحث وافتح", "افتح لي تطبيق", "افتحلي تطبيق", "افتح تطبيق", "افتح برنامج",
        "افتح لي", "افتحلي", "افتحي لي", "افتحي", "افتح",
        "شغل لي", "شغلي", "شغل", "ابدا", "اذهب الي", "اذهب الى", "تطبيق", "برنامج"
    };

    private static final String[] OPEN_EN_PREFIXES = new String[]{
        "can you open the", "can you open", "could you open the", "could you open",
        "please open the", "please open", "find and open", "open up the", "open up",
        "open app", "open the", "open", "launch the", "launch", "start app", "start",
        "switch to", "go to", "run"
    };

    private static final String[] OPEN_JA_SUFFIXES = new String[]{
        "を開いてください", "を開いて", "をひらいて", "を起動してください", "を起動して", "を起動",
        "開いて", "ひらいて", "起動して", "起動", "きどう", "アプリ"
    };

    private String pendingPickerQuery = null;

    /**
     * Returns and clears the search query if the last handled command asked to
     * list/search apps or returned ambiguous candidates.
     */
    public String consumePendingPickerQuery() {
        String q = pendingPickerQuery;
        pendingPickerQuery = null;
        return q;
    }

    private static final String[] STRICT_OPEN_AR_PREFIXES = new String[]{
        "ممكن تفتح لي", "ممكن تفتحلي", "ممكن تفتح", "تقدر تفتح لي", "تقدر تفتح",
        "اريد فتح", "ابغي افتح", "ابغى افتح", "عايز افتح", "بغيت نفتح", "بغيت افتح",
        "ابحث وافتح", "افتح لي تطبيق", "افتحلي تطبيق", "افتح تطبيق", "افتح برنامج",
        "افتح لي", "افتحلي", "افتحي لي", "افتحي", "افتح"
    };

    private static final String[] STRICT_OPEN_EN_PREFIXES = new String[]{
        "can you open the app", "can you open app", "could you open app",
        "please open app", "open app", "launch app", "start app", "find and open"
    };

    private static final String[] AMBIGUOUS_NON_APP_WORDS = new String[]{
        "quiz", "story", "poem", "essay", "summary", "code", "review", "explanation",
        "explain", "explaining", "conversation", "chat", "discussion", "lesson",
        "example", "exercise", "problem", "question", "guide", "tutorial", "plan",
        "analysis", "translation", "script", "function", "program", "test", "loop",
        "اختبار", "قصه", "قصة", "مقال", "ملخص", "شرح", "كود", "مراجعه", "مراجعة",
        "محادثه", "محادثة", "درس", "مثال", "تمرين", "سؤال", "خطه", "خطة", "تحليل", "ترجمه", "ترجمة"
    };

    @Override
    public boolean canHandle(String normalizedCommand) {
        if (normalizedCommand == null) return false;
        if (isListAppsCommand(normalizedCommand)) return true;
        if (isSearchAppsCommand(normalizedCommand)) return true;
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty()) return false;

        for (int i = 0; i < STRICT_OPEN_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(STRICT_OPEN_AR_PREFIXES[i]).trim();
            if (trimmed.equals(p) || trimmed.startsWith(p + " ")) {
                String tail = trimmed.length() > p.length() ? trimmed.substring(p.length()).trim() : "";
                if (tail.isEmpty() || !isConversationalNonAppTarget(tail)) {
                    return true;
                }
            }
        }
        for (int i = 0; i < STRICT_OPEN_EN_PREFIXES.length; i++) {
            String p = STRICT_OPEN_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                return true;
            }
        }
        if (CommandText.containsAnyPhrase(normalizedCommand, OPEN_JA_SUFFIXES)) {
            return true;
        }
        // Ambiguous prefixes ("open", "start", "run", "شغل", "برنامج", etc.) require a short app-like target
        String ambiguousTarget = extractAmbiguousTarget(trimmed);
        return ambiguousTarget != null && !ambiguousTarget.isEmpty()
            && !isConversationalNonAppTarget(ambiguousTarget)
            && ambiguousTarget.split("\\s+").length <= 3;
    }

    /**
     * Context-aware check used by SkillRegistry so ambiguous prefixes like
     * "run a quiz" or "start something" only trigger AppLaunchSkill when an
     * installed app actually matches the target name.
     */
    public boolean canHandle(Context context, String normalizedCommand) {
        if (normalizedCommand == null) return false;
        if (isListAppsCommand(normalizedCommand) || isSearchAppsCommand(normalizedCommand)) {
            return true;
        }
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty()) return false;

        for (int i = 0; i < STRICT_OPEN_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(STRICT_OPEN_AR_PREFIXES[i]).trim();
            if (trimmed.equals(p) || trimmed.startsWith(p + " ")) {
                String tail = trimmed.length() > p.length() ? trimmed.substring(p.length()).trim() : "";
                if (tail.isEmpty() || !isConversationalNonAppTarget(tail)) {
                    return true;
                }
                return context != null && !AppMatcher.search(context, stripFillers(tail), 54).isEmpty();
            }
        }
        for (int i = 0; i < STRICT_OPEN_EN_PREFIXES.length; i++) {
            String p = STRICT_OPEN_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                return true;
            }
        }
        if (CommandText.containsAnyPhrase(normalizedCommand, OPEN_JA_SUFFIXES)) {
            return true;
        }

        String ambiguousTarget = extractAmbiguousTarget(trimmed);
        if (ambiguousTarget == null || ambiguousTarget.isEmpty()) {
            return false;
        }
        if (isConversationalNonAppTarget(ambiguousTarget)) {
            return false;
        }
        if (ambiguousTarget.split("\\s+").length > 3) {
            return false;
        }
        if (context == null) {
            return true;
        }
        return !AppMatcher.search(context, stripFillers(ambiguousTarget), 64).isEmpty();
    }

    private String extractAmbiguousTarget(String trimmed) {
        for (int i = 0; i < OPEN_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(OPEN_AR_PREFIXES[i]).trim();
            if (trimmed.startsWith(p + " ")) {
                return trimmed.substring(p.length()).trim();
            }
        }
        for (int i = 0; i < OPEN_EN_PREFIXES.length; i++) {
            String p = OPEN_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                return trimmed.substring(p.length()).trim();
            }
        }
        return null;
    }

    private boolean isConversationalNonAppTarget(String target) {
        String clean = stripFillers(target);
        if (clean.isEmpty()) return true;
        if (clean.startsWith("a ") || clean.startsWith("an ") || clean.startsWith("my ")
                || clean.startsWith("some ") || clean.startsWith("this ") || clean.startsWith("that ")
                || clean.startsWith("about ") || clean.startsWith("with ")) {
            return true;
        }
        if (clean.endsWith("ing") && clean.split("\\s+").length >= 2) {
            return true;
        }
        String[] words = clean.split("\\s+");
        for (int i = 0; i < words.length; i++) {
            for (int j = 0; j < AMBIGUOUS_NON_APP_WORDS.length; j++) {
                if (words[i].equals(AMBIGUOUS_NON_APP_WORDS[j])) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        pendingPickerQuery = null;

        if (isListAppsCommand(normalizedCommand)) {
            pendingPickerQuery = "";
            return listInstalledApps(context, language);
        }

        if (isSearchAppsCommand(normalizedCommand)) {
            String query = extractSearchQuery(normalizedCommand);
            pendingPickerQuery = query;
            return searchAndSummarize(context, query, language);
        }

        String targetQuery = extractOpenTargetName(normalizedCommand);
        if (targetQuery.isEmpty()) {
            pendingPickerQuery = "";
            if (language == AppLanguage.ENGLISH) {
                return "Which app would you like me to open? I opened your apps list.";
            }
            if (language == AppLanguage.JAPANESE) {
                return "どのアプリを開きますか？アプリ一覧を表示します。";
            }
            return "ما اسم التطبيق الذي تريد فتحه؟ عرضت لك قائمة التطبيقات.";
        }

        return findAndLaunch(context, targetQuery, language, true);
    }

    /**
     * Read-only check indicating whether the normalized utterance would match an
     * installed app via direct name launch, without launching any Intent.
     */
    public boolean matchesDirectAppName(Context context, String normalizedCommand) {
        if (context == null || normalizedCommand == null) return false;
        String trimmed = normalizedCommand.trim();
        if (!isEligibleDirectAppQuery(trimmed)) {
            return false;
        }
        return !AppMatcher.search(context, trimmed, 80).isEmpty();
    }

    /**
     * Allows opening an app directly when the user speaks ONLY its name
     * (e.g., "WhatsApp", "كالكوليتر", "Google Chrome", "電卓") without saying "open".
     */
    public String tryLaunchByDirectName(Context context, String normalizedCommand, AppLanguage language) {
        pendingPickerQuery = null;
        if (normalizedCommand == null) return null;
        String trimmed = normalizedCommand.trim();
        if (!isEligibleDirectAppQuery(trimmed)) {
            return null;
        }
        return findAndLaunch(context, trimmed, language, false);
    }

    private boolean isEligibleDirectAppQuery(String trimmed) {
        if (trimmed.length() < 2 || trimmed.length() > 36) {
            return false;
        }
        if (looksLikeQuestionOrGeneralSentence(trimmed)) {
            return false;
        }
        // Keep bare weather words routed to live WeatherService
        if (trimmed.equals("طقس") || trimmed.equals("الطقس")
                || trimmed.equals("جو") || trimmed.equals("الجو")
                || trimmed.equals("weather") || trimmed.equals("forecast")
                || trimmed.equals("天気")) {
            return false;
        }
        return true;
    }

    private boolean looksLikeQuestionOrGeneralSentence(String trimmed) {
        String[] words = trimmed.split("\\s+");
        if (words.length > 4) {
            return true;
        }
        String[] questionStarts = new String[]{
            "ما ", "ماذا ", "كيف ", "لماذا ", "متي ", "اين ", "من ", "هل ", "كم ", "اشرح ", "اكتب ", "قولي ", "قل لي ",
            "what ", "how ", "why ", "when ", "where ", "who ", "can ", "could ", "would ", "is ", "are ", "do ", "tell "
        };
        for (int i = 0; i < questionStarts.length; i++) {
            if (trimmed.startsWith(questionStarts[i])) {
                return true;
            }
        }
        return false;
    }

    private boolean isListAppsCommand(String normalizedCommand) {
        String trimmed = normalizedCommand.trim();
        if (trimmed.equals("التطبيقات") || trimmed.equals("تطبيقات")
                || trimmed.equals("apps") || trimmed.equals("アプリ")) {
            return true;
        }
        return CommandText.containsAnyPhrase(
                normalizedCommand,
                "التطبيقات المثبته", "كل التطبيقات", "قائمه التطبيقات", "تطبيقاتي", "عرض التطبيقات",
                "افتح التطبيقات", "افتح قائمه التطبيقات", "ارني التطبيقات",
                "list apps", "all apps", "my apps", "show apps", "installed apps", "open apps",
                "アプリ一覧", "アプリリスト", "すべてのアプリ");
    }

    private boolean isSearchAppsCommand(String normalizedCommand) {
        String trimmed = normalizedCommand.trim();
        for (int i = 0; i < SEARCH_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(SEARCH_AR_PREFIXES[i]).trim();
            if (trimmed.equals(p) || trimmed.startsWith(p + " ")) {
                return true;
            }
        }
        for (int i = 0; i < SEARCH_EN_PREFIXES.length; i++) {
            String p = SEARCH_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                return true;
            }
        }
        return CommandText.containsAnyPhrase(normalizedCommand, SEARCH_JA_MARKERS);
    }

    private String listInstalledApps(Context context, AppLanguage language) {
        List<AppMatcher.AppEntry> apps = AppMatcher.loadInstalledApps(context);
        if (apps.isEmpty()) {
            if (language == AppLanguage.ENGLISH) {
                return "I couldn't find any launchable apps on this device.";
            }
            if (language == AppLanguage.JAPANESE) {
                return "起動可能なアプリが見つかりませんでした。";
            }
            return "لم أجد تطبيقات قابلة للفتح على هذا الجهاز.";
        }

        int previewCount = Math.min(8, apps.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < previewCount; i++) {
            if (i > 0) sb.append(language == AppLanguage.JAPANESE ? "、" : "، ");
            sb.append(apps.get(i).label);
        }
        if (apps.size() > previewCount) {
            sb.append("...");
        }

        if (language == AppLanguage.ENGLISH) {
            return "Found " + apps.size() + " installed apps, including: " + sb.toString();
        }
        if (language == AppLanguage.JAPANESE) {
            return apps.size() + "個のアプリが見つかりました。例: " + sb.toString();
        }
        return "وجدت " + apps.size() + " تطبيقاً مثبتاً، منها: " + sb.toString();
    }

    private String searchAndSummarize(Context context, String query, AppLanguage language) {
        List<AppMatcher.ScoredApp> matches = AppMatcher.search(context, query, 54);
        if (matches.isEmpty()) {
            if (language == AppLanguage.ENGLISH) {
                return "No installed apps matched \"" + query + "\".";
            }
            if (language == AppLanguage.JAPANESE) {
                return "「" + query + "」に一致するアプリは見つかりませんでした。";
            }
            return "لم أجد تطبيقات مطابقة لـ \"" + query + "\" على الهاتف.";
        }

        int previewCount = Math.min(5, matches.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < previewCount; i++) {
            if (i > 0) sb.append(language == AppLanguage.JAPANESE ? "、" : "، ");
            sb.append(matches.get(i).entry.label);
        }
        if (language == AppLanguage.ENGLISH) {
            return "Found " + matches.size() + " matching app(s): " + sb.toString();
        }
        if (language == AppLanguage.JAPANESE) {
            return matches.size() + "件のアプリが見つかりました: " + sb.toString();
        }
        return "وجدت " + matches.size() + " نتيجة مطابقة: " + sb.toString();
    }

    private String extractSearchQuery(String normalizedCommand) {
        String s = normalizedCommand.trim();
        for (int i = 0; i < SEARCH_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(SEARCH_AR_PREFIXES[i]).trim();
            if (s.startsWith(p + " ")) {
                s = s.substring(p.length()).trim();
                break;
            }
            if (s.equals(p)) {
                return "";
            }
        }
        for (int i = 0; i < SEARCH_EN_PREFIXES.length; i++) {
            String p = SEARCH_EN_PREFIXES[i];
            if (s.startsWith(p + " ")) {
                s = s.substring(p.length()).trim();
                break;
            }
        }
        for (int i = 0; i < SEARCH_JA_MARKERS.length; i++) {
            String suf = CommandText.normalize(SEARCH_JA_MARKERS[i]).trim();
            if (!suf.isEmpty() && s.contains(suf)) {
                s = s.replace(suf, " ").trim();
            }
        }
        return stripFillers(s);
    }

    private String extractOpenTargetName(String normalizedCommand) {
        String s = normalizedCommand.trim();
        for (int i = 0; i < OPEN_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(OPEN_AR_PREFIXES[i]).trim();
            if (s.startsWith(p + " ")) {
                s = s.substring(p.length()).trim();
                break;
            }
        }
        for (int i = 0; i < OPEN_EN_PREFIXES.length; i++) {
            String p = OPEN_EN_PREFIXES[i];
            if (s.startsWith(p + " ")) {
                s = s.substring(p.length()).trim();
                break;
            }
        }
        for (int i = 0; i < OPEN_JA_SUFFIXES.length; i++) {
            String suf = CommandText.normalize(OPEN_JA_SUFFIXES[i]).trim();
            if (!suf.isEmpty() && s.contains(suf)) {
                s = s.replace(suf, " ").trim();
            }
        }
        return stripFillers(s);
    }

    private String stripFillers(String input) {
        String s = input.trim();
        String[] fillers = new String[]{
            "تطبيق", "برنامج", "من فضلك", "لو سمحت", "الان", "في الهاتف", "على الهاتف",
            "please", "the", "app", "application", "on my phone"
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

    public static boolean launchAppEntry(Context context, AppMatcher.AppEntry entry) {
        Intent explicit = new Intent(Intent.ACTION_MAIN);
        explicit.addCategory(Intent.CATEGORY_LAUNCHER);
        explicit.setComponent(new ComponentName(entry.packageName, entry.activityName));
        explicit.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (IntentLauncher.launch(context, explicit)) {
            Log.d(TAG, "Launched via explicit component: " + entry.packageName + "/" + entry.activityName);
            return true;
        }
        Intent fallback = context.getPackageManager().getLaunchIntentForPackage(entry.packageName);
        if (fallback != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            boolean ok = IntentLauncher.launch(context, fallback);
            Log.d(TAG, "Launched via getLaunchIntentForPackage(" + entry.packageName + "): " + ok);
            return ok;
        }
        Log.w(TAG, "Failed to resolve launch intent for: " + entry.packageName);
        return false;
    }

    private String findAndLaunch(
        Context context,
        String rawQuery,
        AppLanguage language,
        boolean replyOnNotFound
    ) {
        int minScore = replyOnNotFound ? 54 : 80;
        List<AppMatcher.ScoredApp> matches = AppMatcher.search(context, rawQuery, minScore);

        if (!matches.isEmpty()) {
            AppMatcher.ScoredApp top = matches.get(0);

            // If explicit open had several very close low-confidence candidates, show picker
            if (replyOnNotFound && matches.size() > 1 && top.score < 84
                    && (top.score - matches.get(1).score) <= 4) {
                pendingPickerQuery = rawQuery;
                if (language == AppLanguage.ENGLISH) {
                    return "I found several apps matching \"" + rawQuery + "\". Please pick one.";
                }
                if (language == AppLanguage.JAPANESE) {
                    return "「" + rawQuery + "」に近いアプリが複数見つかりました。選んでください。";
                }
                return "وجدت عدة تطبيقات قريبة من \"" + rawQuery + "\"، اختر التطبيق الذي تريده.";
            }

            boolean opened = launchAppEntry(context, top.entry);
            if (opened) {
                if (language == AppLanguage.ENGLISH) {
                    return "Opening " + top.entry.label + ".";
                }
                if (language == AppLanguage.JAPANESE) {
                    return top.entry.label + "を開きます。";
                }
                return "حاضر، أفتح " + top.entry.label + ".";
            }
            if (language == AppLanguage.ENGLISH) {
                return "Couldn't open " + top.entry.label + ".";
            }
            if (language == AppLanguage.JAPANESE) {
                return top.entry.label + "を開けませんでした。";
            }
            return "تعذر فتح " + top.entry.label + ".";
        }

        if (!replyOnNotFound) {
            return null;
        }

        pendingPickerQuery = "";
        int totalApps = AppMatcher.loadInstalledApps(context).size();
        if (language == AppLanguage.ENGLISH) {
            return "I couldn't find an app named \"" + rawQuery + "\". Here are the " + totalApps + " installed apps.";
        }
        if (language == AppLanguage.JAPANESE) {
            return "「" + rawQuery + "」というアプリは見つかりませんでした。利用可能な" + totalApps + "件を表示します。";
        }
        return "لم أجد تطبيقاً باسم \"" + rawQuery + "\". هذه قائمة التطبيقات المثبتة (" + totalApps + ").";
    }
}
