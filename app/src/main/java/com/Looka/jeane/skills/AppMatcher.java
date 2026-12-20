package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import com.Looka.jeane.core.CommandText;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Discovers installed launchable apps and performs ranked matching across
 * Arabic/English/Japanese labels, multilingual aliases, Arabic-to-Latin
 * phonetic transliteration, token overlap, and bounded Levenshtein fuzzy matching.
 * Pure Java, zero lambdas.
 */
public final class AppMatcher {

    private static final long CACHE_TTL_MS = 5000L;

    public static final class AppEntry {
        public final String packageName;
        public final String activityName;
        public final String label;
        public final String normalizedLabel;
        public final String compactLabel;
        public final String normalizedPkg;
        public final String[] labelTokens;
        public final String latinSkeleton;

        AppEntry(
            String packageName,
            String activityName,
            String label,
            String normalizedLabel,
            String normalizedPkg
        ) {
            this.packageName = packageName;
            this.activityName = activityName;
            this.label = label;
            this.normalizedLabel = normalizedLabel;
            this.compactLabel = normalizedLabel.replace(" ", "");
            this.normalizedPkg = normalizedPkg;
            this.labelTokens = splitTokens(normalizedLabel);
            this.latinSkeleton = toPhoneticSkeleton(normalizedLabel);
        }
    }

    public static final class ScoredApp {
        public final AppEntry entry;
        public final int score;

        ScoredApp(AppEntry entry, int score) {
            this.entry = entry;
            this.score = score;
        }
    }

    private static final Map<String, String[]> ALIASES = buildAliases();
    private static List<AppEntry> cachedApps = null;
    private static long cachedAtMs = 0L;
    private static String cachedOwnPkg = null;

    private AppMatcher() {}

    public static synchronized void invalidateCache() {
        cachedApps = null;
        cachedAtMs = 0L;
    }

    public static synchronized List<AppEntry> loadInstalledApps(Context context) {
        long now = System.currentTimeMillis();
        String ownPkg = context.getPackageName();
        if (cachedApps != null && ownPkg.equals(cachedOwnPkg) && (now - cachedAtMs) < CACHE_TTL_MS) {
            return cachedApps;
        }

        PackageManager pm = context.getPackageManager();
        Map<String, AppEntry> unique = new HashMap<String, AppEntry>();

        Intent launcherIntent = new Intent(Intent.ACTION_MAIN, null);
        launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        addResolvedApps(pm, launcherIntent, ownPkg, unique);

        Intent infoIntent = new Intent(Intent.ACTION_MAIN, null);
        infoIntent.addCategory(Intent.CATEGORY_INFO);
        addResolvedApps(pm, infoIntent, ownPkg, unique);

        List<AppEntry> list = new ArrayList<AppEntry>(unique.values());
        Collections.sort(list, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        cachedApps = list;
        cachedAtMs = now;
        cachedOwnPkg = ownPkg;
        return list;
    }

    private static void addResolvedApps(
        PackageManager pm,
        Intent queryIntent,
        String ownPkg,
        Map<String, AppEntry> unique
    ) {
        List<ResolveInfo> resolved = pm.queryIntentActivities(queryIntent, 0);
        if (resolved == null) return;
        for (int i = 0; i < resolved.size(); i++) {
            ResolveInfo info = resolved.get(i);
            if (info == null || info.activityInfo == null) continue;
            String pkg = info.activityInfo.packageName;
            String act = info.activityInfo.name;
            if (pkg == null || act == null || pkg.equals(ownPkg) || unique.containsKey(pkg)) continue;

            CharSequence labelSeq = info.loadLabel(pm);
            String label = labelSeq != null ? labelSeq.toString().trim() : pkg;
            String normLabel = CommandText.normalize(label).trim();
            String normPkg = CommandText.normalize(pkg.replace('.', ' ').replace('_', ' ')).trim();
            unique.put(pkg, new AppEntry(pkg, act, label, normLabel, normPkg));
        }
    }

    public static List<ScoredApp> search(Context context, String rawQuery, int minScore) {
        return searchInList(loadInstalledApps(context), rawQuery, minScore);
    }

    public static List<ScoredApp> searchInList(List<AppEntry> apps, String rawQuery, int minScore) {
        List<ScoredApp> results = new ArrayList<ScoredApp>();
        String normalizedQuery = CommandText.normalize(rawQuery).trim();
        if (normalizedQuery.isEmpty()) {
            for (int i = 0; i < apps.size(); i++) {
                results.add(new ScoredApp(apps.get(i), 100));
            }
            return results;
        }

        List<String> candidates = expandCandidates(normalizedQuery);
        for (int i = 0; i < apps.size(); i++) {
            AppEntry entry = apps.get(i);
            int best = 0;
            for (int c = 0; c < candidates.size(); c++) {
                String q = candidates.get(c);
                if (q == null || q.isEmpty()) continue;
                int score = scoreMatch(entry, q, c > 0);
                if (score > best) {
                    best = score;
                }
            }
            if (best >= minScore) {
                results.add(new ScoredApp(entry, best));
            }
        }

        Collections.sort(results, new Comparator<ScoredApp>() {
            @Override
            public int compare(ScoredApp a, ScoredApp b) {
                if (b.score != a.score) return b.score - a.score;
                return a.entry.label.compareToIgnoreCase(b.entry.label);
            }
        });
        return results;
    }

    public static List<String> expandCandidates(String normalizedQuery) {
        List<String> candidates = new ArrayList<String>();
        addUnique(candidates, normalizedQuery);

        // Strip Arabic definite article "ال"
        String stripped = normalizedQuery;
        if (stripped.startsWith("ال") && stripped.length() > 3) {
            stripped = stripped.substring(2).trim();
            addUnique(candidates, stripped);
        }

        // Also strip "ال" from each word (e.g., "جوجل الكروم" -> "جوجل كروم")
        String[] words = normalizedQuery.split("\\s+");
        if (words.length > 1) {
            StringBuilder withoutAl = new StringBuilder();
            boolean changed = false;
            for (int i = 0; i < words.length; i++) {
                String w = words[i];
                if (w.startsWith("ال") && w.length() > 3) {
                    w = w.substring(2);
                    changed = true;
                }
                if (i > 0) withoutAl.append(' ');
                withoutAl.append(w);
            }
            if (changed) {
                addUnique(candidates, withoutAl.toString());
            }
        }

        // Lookup full-phrase aliases
        addAliases(candidates, normalizedQuery);
        addAliases(candidates, stripped);

        // Lookup compact alias (e.g., "واتس اب" <-> "واتساب")
        String compact = normalizedQuery.replace(" ", "");
        addAliases(candidates, compact);
        if (compact.startsWith("ال") && compact.length() > 4) {
            addAliases(candidates, compact.substring(2));
        }

        // Phonetic Arabic-to-Latin transliteration for spoken English app names
        if (containsArabic(normalizedQuery)) {
            String translit = transliterateArabicToLatin(stripped);
            if (translit.length() >= 2) {
                addUnique(candidates, translit);
            }
        }

        return candidates;
    }

    private static void addAliases(List<String> out, String key) {
        if (key == null || key.isEmpty()) return;
        String[] values = ALIASES.get(key);
        if (values == null) return;
        for (int i = 0; i < values.length; i++) {
            addUnique(out, values[i]);
        }
    }

    private static void addUnique(List<String> list, String value) {
        if (value == null) return;
        String v = value.toLowerCase(Locale.ROOT).trim();
        if (v.isEmpty()) return;
        if (!list.contains(v)) {
            list.add(v);
        }
    }

    private static int scoreMatch(AppEntry entry, String query, boolean isDerived) {
        String label = entry.normalizedLabel;
        String compactQuery = query.replace(" ", "");
        int penalty = isDerived ? 3 : 0;

        // 1. Exact full match
        if (label.equals(query) || (!compactQuery.isEmpty() && entry.compactLabel.equals(compactQuery))) {
            return 100 - penalty;
        }

        // 2. Exact whole-word match inside label (e.g., "chrome" in "google chrome")
        if (query.length() >= 2 && (" " + label + " ").contains(" " + query + " ")) {
            return 92 - penalty;
        }

        // 3. Label starts with query
        if (query.length() >= 2 && label.startsWith(query)) {
            return 86 - penalty;
        }
        if (compactQuery.length() >= 3 && entry.compactLabel.startsWith(compactQuery)) {
            return 82 - penalty;
        }

        // 4. Reverse whole-word match (user said "google chrome", label is "chrome")
        if (label.length() >= 3 && (" " + query + " ").contains(" " + label + " ")) {
            return 84 - penalty;
        }

        // 5. Phonetic consonant skeleton match (great for spoken Arabic -> English app names)
        String qSkel = toPhoneticSkeleton(query);
        if (qSkel.length() >= 3 && entry.latinSkeleton.length() >= 3) {
            if (entry.latinSkeleton.equals(qSkel)) {
                return 86 - penalty;
            }
            if (entry.latinSkeleton.startsWith(qSkel) || qSkel.startsWith(entry.latinSkeleton)) {
                int minLen = Math.min(entry.latinSkeleton.length(), qSkel.length());
                int maxLen = Math.max(entry.latinSkeleton.length(), qSkel.length());
                if (minLen >= 3 && (float) minLen / maxLen >= 0.6f) {
                    return 76 - penalty;
                }
            }
        }

        // 6. Token overlap scoring for multi-word queries
        String[] queryTokens = splitTokens(query);
        if (queryTokens.length > 0 && entry.labelTokens.length > 0) {
            int matchedTokens = 0;
            for (int i = 0; i < queryTokens.length; i++) {
                String qt = queryTokens[i];
                if (qt.length() < 2) continue;
                for (int j = 0; j < entry.labelTokens.length; j++) {
                    String lt = entry.labelTokens[j];
                    if (lt.equals(qt) || (qt.length() >= 3 && lt.startsWith(qt))) {
                        matchedTokens++;
                        break;
                    }
                }
            }
            if (matchedTokens == entry.labelTokens.length && matchedTokens > 0) {
                return 80 - penalty;
            }
            if (matchedTokens > 0 && matchedTokens == queryTokens.length) {
                return 78 - penalty;
            }
            if (matchedTokens > 0 && queryTokens.length >= 2) {
                int ratioScore = 50 + (matchedTokens * 24 / Math.max(queryTokens.length, entry.labelTokens.length));
                return Math.min(74, ratioScore) - penalty;
            }
        }

        // 7. Package token match (e.g., "com.whatsapp" -> "whatsapp")
        if (query.length() >= 3 && (" " + entry.normalizedPkg + " ").contains(" " + query + " ")) {
            return 74 - penalty;
        }

        // 8. Substring match
        if (query.length() >= 3 && label.contains(query)) {
            return 68 - penalty;
        }
        if (compactQuery.length() >= 3 && entry.compactLabel.contains(compactQuery)) {
            return 64 - penalty;
        }
        if (query.length() >= 3 && entry.normalizedPkg.contains(query)) {
            return 54 - penalty;
        }

        // 9. Bounded Levenshtein fuzzy match for speech-recognition typos
        if (compactQuery.length() >= 4 && entry.compactLabel.length() >= 4) {
            float sim = similarity(compactQuery, entry.compactLabel);
            if (sim >= 0.72f) {
                return (int) (58 + sim * 22) - penalty;
            }
            for (int j = 0; j < entry.labelTokens.length; j++) {
                String lt = entry.labelTokens[j];
                if (lt.length() >= 4) {
                    float tSim = similarity(compactQuery, lt);
                    if (tSim >= 0.75f) {
                        return (int) (55 + tSim * 20) - penalty;
                    }
                }
            }
        }

        if (qSkel.length() >= 4 && entry.latinSkeleton.length() >= 4) {
            float sSim = similarity(qSkel, entry.latinSkeleton);
            if (sSim >= 0.75f) {
                return (int) (54 + sSim * 20) - penalty;
            }
        }

        return 0;
    }

    private static String[] splitTokens(String normalized) {
        if (normalized == null || normalized.trim().isEmpty()) return new String[0];
        return normalized.trim().split("\\s+");
    }

    private static boolean containsArabic(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0600' && c <= '\u06FF') return true;
        }
        return false;
    }

    /**
     * Converts spoken Arabic phonetic spelling (e.g., "كالكوليتر", "سيتينغز", "فوتوز")
     * into an approximate lowercase Latin string for cross-script app matching.
     */
    public static String transliterateArabicToLatin(String input) {
        if (input == null || input.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case ' ': sb.append(' '); break;
                case 'ا': case 'أ': case 'إ': case 'آ': case 'ع': sb.append('a'); break;
                case 'ب': case 'پ': sb.append('b'); break;
                case 'ت': case 'ط': sb.append('t'); break;
                case 'ث': case 'س': case 'ص': sb.append('s'); break;
                case 'ج': case 'چ': sb.append('g'); break;
                case 'ح': case 'ه': case 'ة': sb.append('h'); break;
                case 'خ': sb.append("kh"); break;
                case 'د': case 'ض': sb.append('d'); break;
                case 'ذ': case 'ز': case 'ظ': sb.append('z'); break;
                case 'ر': sb.append('r'); break;
                case 'ش': sb.append("sh"); break;
                case 'غ': sb.append('g'); break;
                case 'ف': case 'ڤ': sb.append('f'); break;
                case 'ق': case 'ك': case 'گ': sb.append('k'); break;
                case 'ل': sb.append('l'); break;
                case 'م': sb.append('m'); break;
                case 'ن': sb.append('n'); break;
                case 'و': sb.append('w'); break;
                case 'ي': case 'ى': sb.append('y'); break;
                default:
                    if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                        sb.append(c);
                    }
                    break;
            }
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    /**
     * Produces a rough consonant skeleton collapsing vowels and equivalent sounds
     * so "calculator" / "كالكوليتر" / "calc" align reliably.
     */
    private static String toPhoneticSkeleton(String input) {
        if (input == null || input.isEmpty()) return "";
        String s = containsArabic(input) ? transliterateArabicToLatin(input) : input.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        char prev = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 'a' || c > 'z') {
                if (c < '0' || c > '9') continue;
            }
            // Drop internal vowels to tolerate Arabic vowel omissions
            if (c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'h') {
                continue;
            }
            char norm = c;
            if (c == 'c' || c == 'q') norm = 'k';
            else if (c == 'p') norm = 'b';
            else if (c == 'v') norm = 'f';
            else if (c == 'j') norm = 'g';
            else if (c == 'w') norm = 'w';
            else if (c == 'y') norm = 'y';
            else if (c == 'z') norm = 's';

            if (norm != prev) {
                sb.append(norm);
                prev = norm;
            }
        }
        return sb.toString();
    }

    private static float similarity(String a, String b) {
        int max = Math.max(a.length(), b.length());
        if (max == 0) return 1.0f;
        int dist = levenshtein(a, b);
        return 1.0f - ((float) dist / (float) max);
    }

    private static int levenshtein(String a, String b) {
        int n = a.length();
        int m = b.length();
        int[] prev = new int[m + 1];
        int[] curr = new int[m + 1];
        for (int j = 0; j <= m; j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= n; i++) {
            curr[0] = i;
            char ca = a.charAt(i - 1);
            for (int j = 1; j <= m; j++) {
                int cost = ca == b.charAt(j - 1) ? 0 : 1;
                int del = prev[j] + 1;
                int ins = curr[j - 1] + 1;
                int sub = prev[j - 1] + cost;
                curr[j] = Math.min(Math.min(del, ins), sub);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[m];
    }

    private static Map<String, String[]> buildAliases() {
        Map<String, String[]> map = new HashMap<String, String[]>();
        map.put("واتساب", new String[]{"whatsapp"});
        map.put("واتس اب", new String[]{"whatsapp"});
        map.put("واتس", new String[]{"whatsapp"});
        map.put("ワッツアップ", new String[]{"whatsapp"});
        map.put("تلغرام", new String[]{"telegram"});
        map.put("تيليجرام", new String[]{"telegram"});
        map.put("تليجرام", new String[]{"telegram"});
        map.put("تليغرام", new String[]{"telegram"});
        map.put("テレグラム", new String[]{"telegram"});
        map.put("انستغرام", new String[]{"instagram"});
        map.put("انستقرام", new String[]{"instagram"});
        map.put("انستجرام", new String[]{"instagram"});
        map.put("انستا", new String[]{"instagram"});
        map.put("インスタ", new String[]{"instagram"});
        map.put("インスタグラム", new String[]{"instagram"});
        map.put("فيسبوك", new String[]{"facebook"});
        map.put("فيس بوك", new String[]{"facebook"});
        map.put("فيس", new String[]{"facebook"});
        map.put("フェイスブック", new String[]{"facebook"});
        map.put("ماسنجر", new String[]{"messenger"});
        map.put("ميسنجر", new String[]{"messenger"});
        map.put("تيك توك", new String[]{"tiktok"});
        map.put("تيكتوك", new String[]{"tiktok"});
        map.put("ティックトック", new String[]{"tiktok"});
        map.put("كروم", new String[]{"chrome"});
        map.put("جوجل كروم", new String[]{"chrome"});
        map.put("قوقل كروم", new String[]{"chrome"});
        map.put("المتصفح", new String[]{"chrome", "browser", "firefox", "brave", "edge"});
        map.put("متصفح", new String[]{"chrome", "browser", "firefox", "brave", "edge"});
        map.put("فايرفوكس", new String[]{"firefox"});
        map.put("بريف", new String[]{"brave"});
        map.put("ايدج", new String[]{"edge"});
        map.put("クローム", new String[]{"chrome"});
        map.put("ブラウザ", new String[]{"chrome", "browser"});
        map.put("جوجل", new String[]{"google"});
        map.put("قوقل", new String[]{"google"});
        map.put("グーグル", new String[]{"google"});
        map.put("خرائط", new String[]{"maps", "google maps"});
        map.put("الخرائط", new String[]{"maps", "google maps"});
        map.put("خرائط جوجل", new String[]{"maps", "google maps"});
        map.put("جوجل ماب", new String[]{"maps", "google maps"});
        map.put("مابس", new String[]{"maps", "google maps"});
        map.put("خريطه", new String[]{"maps"});
        map.put("マップ", new String[]{"maps"});
        map.put("地図", new String[]{"maps"});
        map.put("جيميل", new String[]{"gmail"});
        map.put("جي ميل", new String[]{"gmail"});
        map.put("بريد", new String[]{"gmail", "mail", "email"});
        map.put("البريد", new String[]{"gmail", "mail", "email"});
        map.put("ايميل", new String[]{"gmail", "mail", "email"});
        map.put("メール", new String[]{"gmail", "mail"});
        map.put("اله حاسبه", new String[]{"calculator", "calc"});
        map.put("الحاسبه", new String[]{"calculator", "calc"});
        map.put("حاسبه", new String[]{"calculator", "calc"});
        map.put("كالكوليتر", new String[]{"calculator", "calc"});
        map.put("كالك", new String[]{"calculator", "calc"});
        map.put("電卓", new String[]{"calculator", "calc"});
        map.put("الساعه", new String[]{"clock"});
        map.put("ساعه", new String[]{"clock"});
        map.put("المنبه", new String[]{"clock", "alarm"});
        map.put("منبه", new String[]{"clock", "alarm"});
        map.put("كلوك", new String[]{"clock"});
        map.put("時計", new String[]{"clock"});
        map.put("التقويم", new String[]{"calendar"});
        map.put("تقويم", new String[]{"calendar"});
        map.put("كالندر", new String[]{"calendar"});
        map.put("カレンダー", new String[]{"calendar"});
        map.put("الرسائل", new String[]{"messages", "sms", "messaging"});
        map.put("رسائل", new String[]{"messages", "sms", "messaging"});
        map.put("الرسايل", new String[]{"messages", "sms", "messaging"});
        map.put("مسجز", new String[]{"messages", "sms"});
        map.put("メッセージ", new String[]{"messages"});
        map.put("الهاتف", new String[]{"phone", "dialer", "dial"});
        map.put("هاتف", new String[]{"phone", "dialer", "dial"});
        map.put("تلفون", new String[]{"phone", "dialer", "dial"});
        map.put("تليفون", new String[]{"phone", "dialer", "dial"});
        map.put("فون", new String[]{"phone", "dialer"});
        map.put("اتصال", new String[]{"phone", "dialer"});
        map.put("電話", new String[]{"phone"});
        map.put("جهات الاتصال", new String[]{"contacts"});
        map.put("الاسماء", new String[]{"contacts"});
        map.put("اسماء", new String[]{"contacts"});
        map.put("كونتاكتس", new String[]{"contacts"});
        map.put("連絡先", new String[]{"contacts"});
        map.put("الصور", new String[]{"photos", "gallery"});
        map.put("صور", new String[]{"photos", "gallery"});
        map.put("فوتوز", new String[]{"photos", "gallery"});
        map.put("فوتو", new String[]{"photos", "gallery"});
        map.put("المعرض", new String[]{"gallery", "photos"});
        map.put("معرض", new String[]{"gallery", "photos"});
        map.put("الاستوديو", new String[]{"gallery", "photos"});
        map.put("جاليري", new String[]{"gallery", "photos"});
        map.put("フォト", new String[]{"photos", "gallery"});
        map.put("ギャラリー", new String[]{"gallery", "photos"});
        map.put("الملفات", new String[]{"files", "file manager", "my files"});
        map.put("ملفات", new String[]{"files", "file manager", "my files"});
        map.put("مدير الملفات", new String[]{"files", "file manager", "my files"});
        map.put("فايلز", new String[]{"files", "file manager"});
        map.put("ファイル", new String[]{"files"});
        map.put("متجر بلاي", new String[]{"play store", "google play"});
        map.put("بلاي ستور", new String[]{"play store", "google play"});
        map.put("جوجل بلاي", new String[]{"play store", "google play"});
        map.put("متجر", new String[]{"play store", "google play", "store"});
        map.put("المتجر", new String[]{"play store", "google play", "store"});
        map.put("プレイストア", new String[]{"play store"});
        map.put("سبوتيفاي", new String[]{"spotify"});
        map.put("سبوتفاي", new String[]{"spotify"});
        map.put("スポティファイ", new String[]{"spotify"});
        map.put("موسيقى", new String[]{"music", "spotify", "yt music"});
        map.put("الموسيقى", new String[]{"music", "spotify", "yt music"});
        map.put("يوتيوب ميوزك", new String[]{"yt music", "youtube music"});
        map.put("音楽", new String[]{"music", "spotify"});
        map.put("ديسكورد", new String[]{"discord"});
        map.put("نتفليكس", new String[]{"netflix"});
        map.put("تويتر", new String[]{"twitter", "x"});
        map.put("اكس", new String[]{"x", "twitter"});
        map.put("سناب", new String[]{"snapchat"});
        map.put("سناب شات", new String[]{"snapchat"});
        map.put("ريديت", new String[]{"reddit"});
        map.put("لينكد ان", new String[]{"linkedin"});
        map.put("فايبر", new String[]{"viber"});
        map.put("ايمو", new String[]{"imo"});
        map.put("لاين", new String[]{"line"});
        map.put("ساوند كلاود", new String[]{"soundcloud"});
        map.put("شازم", new String[]{"shazam"});
        map.put("شازام", new String[]{"shazam"});
        map.put("ترجمه", new String[]{"translate"});
        map.put("الترجمه", new String[]{"translate"});
        map.put("翻訳", new String[]{"translate"});
        map.put("ملاحظات", new String[]{"notes", "keep", "keep notes"});
        map.put("الملاحظات", new String[]{"notes", "keep", "keep notes"});
        map.put("كيب", new String[]{"keep", "keep notes", "notes"});
        map.put("メモ", new String[]{"notes", "keep"});
        map.put("درايف", new String[]{"drive", "google drive"});
        map.put("جوجل درايف", new String[]{"drive", "google drive"});
        map.put("مستندات", new String[]{"docs", "google docs"});
        map.put("في ال سي", new String[]{"vlc"});
        map.put("يوتيوب", new String[]{"youtube"});
        map.put("يوتوب", new String[]{"youtube"});
        map.put("ユーチューブ", new String[]{"youtube"});
        map.put("طقس", new String[]{"weather"});
        map.put("الطقس", new String[]{"weather"});
        map.put("天気", new String[]{"weather"});
        map.put("اعدادات", new String[]{"settings"});
        map.put("الاعدادات", new String[]{"settings"});
        map.put("سيتينغز", new String[]{"settings"});
        map.put("سيتينق", new String[]{"settings"});
        map.put("設定", new String[]{"settings"});
        map.put("كاميرا", new String[]{"camera"});
        map.put("الكاميرا", new String[]{"camera"});
        map.put("カメラ", new String[]{"camera"});
        map.put("جيميني", new String[]{"gemini"});
        map.put("شات جي بي تي", new String[]{"chatgpt"});
        map.put("زوم", new String[]{"zoom"});
        map.put("كانفا", new String[]{"canva"});
        map.put("كاب كات", new String[]{"capcut"});
        map.put("دولينجو", new String[]{"duolingo"});
        map.put("اوبر", new String[]{"uber"});
        map.put("امازون", new String[]{"amazon"});
        map.put("باي بال", new String[]{"paypal"});
        map.put("بنترست", new String[]{"pinterest"});
        map.put("بينترست", new String[]{"pinterest"});
        map.put("تويتش", new String[]{"twitch"});
        map.put("روبلكس", new String[]{"roblox"});
        map.put("ماين كرافت", new String[]{"minecraft"});
        map.put("ببجي", new String[]{"pubg"});
        map.put("فري فاير", new String[]{"free fire"});
        return map;
    }
}
