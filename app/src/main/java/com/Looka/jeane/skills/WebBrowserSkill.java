package com.Looka.jeane.skills;

import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Opens websites (direct URLs, domains, or known site names), performs explicit
 * web searches via Intent.ACTION_WEB_SEARCH with browser fallback, and supports
 * site-specific search (Wikipedia, GitHub, Reddit, StackOverflow, MDN, etc.).
 * Pure Java, zero lambdas.
 */
public class WebBrowserSkill implements Skill {

    private static final Pattern DOMAIN_PATTERN =
        Pattern.compile("(?i)(?:https?://)?(?:www\\.)?([a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.(?:com|org|net|io|dev|edu|gov|co|me|ai|app|info|jp|dz|fr|uk|de|tv|wiki)(?:/[^\\s]*)?)");

    private static final String[] WEB_SEARCH_AR_PREFIXES = new String[]{
        "ابحث في جوجل عن", "ابحث في قوقل عن", "ابحث في الانترنت عن", "ابحث في النت عن",
        "ابحث في الويب عن", "ابحث في المتصفح عن", "ابحث على جوجل عن", "ابحث على قوقل عن",
        "ابحث على الانترنت عن", "ابحث على النت عن", "دور في جوجل عن", "دور في النت عن",
        "ابحث في جوجل", "ابحث في قوقل", "ابحث في النت", "ابحث في الانترنت",
        "غوغل عن", "جوجل عن"
    };

    private static final String[] WEB_SEARCH_EN_PREFIXES = new String[]{
        "search the web for", "search on google for", "search on the web for",
        "search google for", "google search for", "search web for", "search online for",
        "search internet for", "search browser for", "web search for",
        "google search", "google for", "google"
    };

    private static final String[] WEB_SEARCH_JA_MARKERS = new String[]{
        "をググって", "ググって", "googleで検索して", "googleで検索",
        "グーグルで検索して", "グーグルで検索", "ネットで検索して", "ネットで検索",
        "ウェブで検索して", "ウェブで検索"
    };

    private static final String[] OPEN_SITE_AR_PREFIXES = new String[]{
        "افتح موقع", "افتح رابط", "افتح صفحه", "افتح صفحة", "ادخل موقع", "زور موقع", "افتح الموقع"
    };

    private static final String[] OPEN_SITE_EN_PREFIXES = new String[]{
        "open website", "open the website", "open site", "open the site",
        "open url", "open link", "go to website", "go to site", "visit website", "visit"
    };

    private static final String[] OPEN_KNOWN_AR_PREFIXES = new String[]{
        "افتح لي", "افتح"
    };

    private static final String[] OPEN_KNOWN_EN_PREFIXES = new String[]{
        "open the", "open", "go to"
    };

    private static final String[] SITE_NAMES = new String[]{
        "wikipedia", "github", "reddit", "stackoverflow", "mdn", "duckduckgo", "bing", "bbc", "cnn"
    };

    @Override
    public boolean canHandle(String normalizedCommand) {
        if (normalizedCommand == null) return false;
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty()) return false;

        // Guard against conversational questions
        if (isConversationalQuestion(trimmed)) {
            return false;
        }

        // Keep YouTube exclusively for YouTubeSkill
        if (CommandText.containsAnyPhrase(normalizedCommand, "يوتيوب", "اليوتيوب", "youtube", "ユーチューブ")) {
            return false;
        }

        if (matchSiteSearch(normalizedCommand, normalizedCommand, AppLanguage.ARABIC) != null) {
            return true;
        }
        if (extractWebSearchQuery(normalizedCommand, normalizedCommand) != null) {
            return true;
        }
        if (hasOpenSitePrefix(trimmed)) {
            return true;
        }
        if (matchKnownSiteOpen(trimmed, AppLanguage.ARABIC) != null) {
            return true;
        }
        // Handle normalized domain fragments written without dots only after explicit open prefixes
        return false;
    }

    /**
     * Context/raw-aware overload so direct URLs/domains like "github.com" or
     * "https://example.org" are recognized accurately even though normalizedCommand
     * strips punctuation.
     */
    public boolean canHandleRaw(String rawCommand, String normalizedCommand) {
        if (rawCommand != null) {
            String rawTrim = rawCommand.trim();
            if (isConversationalQuestion(normalizedCommand != null ? normalizedCommand.trim() : "")) {
                return false;
            }
            if (CommandText.containsAnyPhrase(
                    normalizedCommand != null ? normalizedCommand : "",
                    "يوتيوب", "اليوتيوب", "youtube", "ユーチューブ")) {
                return false;
            }
            if (extractDirectUrl(rawTrim) != null) {
                if (rawTrim.toLowerCase(Locale.ROOT).startsWith("http://")
                        || rawTrim.toLowerCase(Locale.ROOT).startsWith("https://")
                        || rawTrim.toLowerCase(Locale.ROOT).startsWith("www.")
                        || rawTrim.split("\\s+").length <= 4) {
                    return true;
                }
            }
        }
        return canHandle(normalizedCommand);
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        String safeRaw = rawCommand != null ? rawCommand.trim() : "";
        String safeNorm = normalizedCommand != null ? normalizedCommand : CommandText.normalize(safeRaw);
        String trimmed = safeNorm.trim();

        // 1. Site-specific search (e.g. "search wikipedia for quantum")
        SiteSearch siteSearch = matchSiteSearch(safeRaw, safeNorm, language);
        if (siteSearch != null) {
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(siteSearch.url));
            if (IntentLauncher.launch(context, view)) {
                return text(language,
                    "أبحث في " + siteSearch.siteLabel + " عن \"" + siteSearch.query + "\".",
                    "Searching " + siteSearch.siteLabel + " for \"" + siteSearch.query + "\".",
                    siteSearch.siteLabel + "で「" + siteSearch.query + "」を検索しています。");
            }
            return text(language,
                "تعذر فتح المتصفح للبحث في " + siteSearch.siteLabel + ".",
                "Couldn't open the browser to search " + siteSearch.siteLabel + ".",
                siteSearch.siteLabel + "を検索できませんでした。");
        }

        // 2. General web search
        String webQuery = extractWebSearchQuery(safeRaw, safeNorm);
        if (webQuery != null && !webQuery.isEmpty()) {
            Intent searchIntent = new Intent(Intent.ACTION_WEB_SEARCH);
            searchIntent.putExtra(SearchManager.QUERY, webQuery);
            if (IntentLauncher.launch(context, searchIntent)) {
                return text(language,
                    "أبحث في الويب عن \"" + webQuery + "\".",
                    "Searching the web for \"" + webQuery + "\".",
                    "ウェブで「" + webQuery + "」を検索しています。");
            }
            String fallbackUrl = "https://www.google.com/search?q=" + encode(webQuery);
            if (IntentLauncher.launch(context, new Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))) {
                return text(language,
                    "فتحت بحث Google عن \"" + webQuery + "\".",
                    "Opened Google search for \"" + webQuery + "\".",
                    "Googleで「" + webQuery + "」を検索します。");
            }
            return text(language,
                "تعذر تنفيذ البحث في المتصفح.",
                "Couldn't perform web search.",
                "ウェブ検索を実行できませんでした。");
        }

        // 3. Direct URL / domain in raw command
        String directUrl = extractDirectUrl(safeRaw);
        if (directUrl != null) {
            return launchUrl(context, directUrl, displayHost(directUrl), language);
        }

        // 4. Known site by name (e.g. "افتح ويكيبيديا", "open website reddit", "ウィキペディアを開いて")
        KnownSite known = matchKnownSiteOpen(trimmed, language);
        if (known != null) {
            return launchUrl(context, known.url, known.label, language);
        }

        // 5. Explicit "open website <something>" where <something> wasn't a domain or known site
        String siteTail = extractOpenSiteTail(safeRaw, trimmed);
        if (siteTail != null && !siteTail.isEmpty()) {
            String url = guessWebsiteUrl(siteTail);
            return launchUrl(context, url, siteTail, language);
        }

        return text(language,
            "اذكر رابط الموقع أو عبارة البحث التي تريدها.",
            "Please provide a website URL or search query.",
            "開くサイトのURLまたは検索ワードを指定してください。");
    }

    private String launchUrl(Context context, String url, String label, AppLanguage language) {
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        if (IntentLauncher.launch(context, view)) {
            return text(language,
                "أفتح " + label + " في المتصفح.",
                "Opening " + label + " in the browser.",
                "ブラウザで" + label + "を開きます。");
        }
        return text(language,
            "تعذر فتح الموقع " + label + ".",
            "Couldn't open " + label + ".",
            label + "を開けませんでした。");
    }

    private boolean isConversationalQuestion(String trimmed) {
        String[] starts = new String[]{
            "ما هو ", "ما هي ", "ماهو ", "ماهي ", "ماذا ", "لماذا ", "كيف ", "اشرح ", "اكتب ",
            "what ", "why ", "how ", "who ", "when ", "explain ", "write ", "tell me "
        };
        for (int i = 0; i < starts.length; i++) {
            String p = CommandText.normalize(starts[i]).trim() + " ";
            if (trimmed.startsWith(p)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasOpenSitePrefix(String trimmed) {
        for (int i = 0; i < OPEN_SITE_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(OPEN_SITE_AR_PREFIXES[i]).trim();
            if (trimmed.startsWith(p + " ")) return true;
        }
        for (int i = 0; i < OPEN_SITE_EN_PREFIXES.length; i++) {
            if (trimmed.startsWith(OPEN_SITE_EN_PREFIXES[i] + " ")) return true;
        }
        return trimmed.contains("のサイトを開いて") || trimmed.contains("サイトを開いて");
    }

    private String extractOpenSiteTail(String raw, String trimmed) {
        for (int i = 0; i < OPEN_SITE_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(OPEN_SITE_AR_PREFIXES[i]).trim();
            if (trimmed.startsWith(p + " ")) {
                return trimmed.substring(p.length()).trim();
            }
        }
        for (int i = 0; i < OPEN_SITE_EN_PREFIXES.length; i++) {
            String p = OPEN_SITE_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                return trimmed.substring(p.length()).trim();
            }
        }
        if (raw.contains("のサイトを開いて")) {
            return raw.replace("のサイトを開いて", "").trim();
        }
        if (raw.contains("サイトを開いて")) {
            return raw.replace("サイトを開いて", "").trim();
        }
        return null;
    }

    private String extractDirectUrl(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        Matcher m = DOMAIN_PATTERN.matcher(raw);
        if (m.find()) {
            String matched = m.group(0).trim();
            if (matched.endsWith(".") || matched.endsWith(",") || matched.endsWith("?") || matched.endsWith("؟")) {
                matched = matched.substring(0, matched.length() - 1);
            }
            if (!matched.toLowerCase(Locale.ROOT).startsWith("http://")
                    && !matched.toLowerCase(Locale.ROOT).startsWith("https://")) {
                matched = "https://" + matched;
            }
            return matched;
        }
        return null;
    }

    private String displayHost(String url) {
        try {
            String host = Uri.parse(url).getHost();
            if (host != null && !host.isEmpty()) {
                return host.startsWith("www.") ? host.substring(4) : host;
            }
        } catch (RuntimeException ignored) {}
        return url;
    }

    private String guessWebsiteUrl(String tail) {
        KnownSite known = resolveSiteByName(tail, AppLanguage.ENGLISH);
        if (known != null) return known.url;
        String compact = tail.toLowerCase(Locale.ROOT).replace(" ", "");
        if (compact.contains(".")) {
            return compact.startsWith("http") ? compact : "https://" + compact;
        }
        return "https://www.google.com/search?q=" + encode(tail);
    }

    private KnownSite matchKnownSiteOpen(String trimmed, AppLanguage language) {
        // Check explicit "open site ..." first (allows broader site list)
        String explicitSite = extractOpenSiteTail(trimmed, trimmed);
        if (explicitSite != null && !explicitSite.isEmpty()) {
            KnownSite s = resolveSiteByName(explicitSite, language);
            if (s != null) return s;
        }

        // Check Japanese "<site>を開いて"
        if (trimmed.contains("を開いて") || trimmed.contains("をひらいて")) {
            String target = trimmed.replace("を開いて", "").replace("をひらいて", "").trim();
            KnownSite s = resolveWebFirstSite(target, language);
            if (s != null) return s;
        }

        // Check "افتح <web-first site>" / "open <web-first site>"
        for (int i = 0; i < OPEN_KNOWN_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(OPEN_KNOWN_AR_PREFIXES[i]).trim();
            if (trimmed.startsWith(p + " ")) {
                String tail = trimmed.substring(p.length()).trim();
                KnownSite s = resolveWebFirstSite(tail, language);
                if (s != null) return s;
            }
        }
        for (int i = 0; i < OPEN_KNOWN_EN_PREFIXES.length; i++) {
            String p = OPEN_KNOWN_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                String tail = trimmed.substring(p.length()).trim();
                KnownSite s = resolveWebFirstSite(tail, language);
                if (s != null) return s;
            }
        }
        return null;
    }

    private KnownSite resolveWebFirstSite(String name, AppLanguage language) {
        KnownSite candidate = resolveSiteByName(name, language);
        if (candidate == null) return null;
        for (int i = 0; i < SITE_NAMES.length; i++) {
            if (candidate.key.equals(SITE_NAMES[i])) {
                return candidate;
            }
        }
        return null;
    }

    private KnownSite resolveSiteByName(String rawName, AppLanguage language) {
        if (rawName == null) return null;
        String n = CommandText.normalize(rawName).trim();
        if (n.equals("ويكيبيديا") || n.equals("wikipedia") || n.equals("wiki") || n.equals("ウィキペディア")) {
            String sub = language == AppLanguage.ARABIC ? "ar" : (language == AppLanguage.JAPANESE ? "ja" : "en");
            return new KnownSite("wikipedia", "Wikipedia", "https://" + sub + ".wikipedia.org");
        }
        if (n.equals("جيتهاب") || n.equals("جيت هاب") || n.equals("غيتهاب") || n.equals("github") || n.equals("ギットハブ")) {
            return new KnownSite("github", "GitHub", "https://github.com");
        }
        if (n.equals("ريديت") || n.equals("reddit") || n.equals("レディット")) {
            return new KnownSite("reddit", "Reddit", "https://www.reddit.com");
        }
        if (n.equals("ستاك اوفر فلو") || n.equals("stackoverflow") || n.equals("stack overflow")) {
            return new KnownSite("stackoverflow", "Stack Overflow", "https://stackoverflow.com");
        }
        if (n.equals("mdn")) {
            return new KnownSite("mdn", "MDN", "https://developer.mozilla.org");
        }
        if (n.equals("duckduckgo") || n.equals("دك دك جو")) {
            return new KnownSite("duckduckgo", "DuckDuckGo", "https://duckduckgo.com");
        }
        if (n.equals("bing") || n.equals("بينج")) {
            return new KnownSite("bing", "Bing", "https://www.bing.com");
        }
        if (n.equals("bbc") || n.equals("بي بي سي")) {
            return new KnownSite("bbc", "BBC", "https://www.bbc.com");
        }
        if (n.equals("cnn")) {
            return new KnownSite("cnn", "CNN", "https://www.cnn.com");
        }
        if (n.equals("google") || n.equals("جوجل") || n.equals("قوقل") || n.equals("グーグル")) {
            return new KnownSite("google", "Google", "https://www.google.com");
        }
        if (n.equals("amazon") || n.equals("امازون") || n.equals("アマゾン")) {
            return new KnownSite("amazon", "Amazon", "https://www.amazon.com");
        }
        if (n.equals("twitter") || n.equals("تويتر") || n.equals("x")) {
            return new KnownSite("twitter", "X", "https://x.com");
        }
        if (n.equals("linkedin") || n.equals("لينكد ان") || n.equals("لينكدإن")) {
            return new KnownSite("linkedin", "LinkedIn", "https://www.linkedin.com");
        }
        if (n.equals("facebook") || n.equals("فيسبوك") || n.equals("فيس بوك")) {
            return new KnownSite("facebook", "Facebook", "https://www.facebook.com");
        }
        if (n.equals("instagram") || n.equals("انستغرام") || n.equals("انستقرام") || n.equals("انستجرام")) {
            return new KnownSite("instagram", "Instagram", "https://www.instagram.com");
        }
        if (n.equals("netflix") || n.equals("نتفليكس")) {
            return new KnownSite("netflix", "Netflix", "https://www.netflix.com");
        }
        if (n.equals("chatgpt") || n.equals("شات جي بي تي")) {
            return new KnownSite("chatgpt", "ChatGPT", "https://chatgpt.com");
        }
        return null;
    }

    private String extractWebSearchQuery(String raw, String norm) {
        String trimmed = norm.trim();
        for (int i = 0; i < WEB_SEARCH_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(WEB_SEARCH_AR_PREFIXES[i]).trim();
            if (trimmed.startsWith(p + " ")) {
                return extractTailFromRawOrNorm(raw, trimmed, p);
            }
        }
        for (int i = 0; i < WEB_SEARCH_EN_PREFIXES.length; i++) {
            String p = WEB_SEARCH_EN_PREFIXES[i];
            if (trimmed.startsWith(p + " ")) {
                return extractTailFromRawOrNorm(raw, trimmed, p);
            }
        }
        for (int i = 0; i < WEB_SEARCH_JA_MARKERS.length; i++) {
            String m = CommandText.normalize(WEB_SEARCH_JA_MARKERS[i]).trim();
            if (!m.isEmpty() && raw.toLowerCase(Locale.ROOT).contains(m)) {
                String q = raw.replaceAll("(?i)" + Pattern.quote(WEB_SEARCH_JA_MARKERS[i]), "").trim();
                if (!q.isEmpty()) return q;
            }
            if (!m.isEmpty() && trimmed.contains(m)) {
                String q = trimmed.replace(m, "").trim();
                if (!q.isEmpty()) return q;
            }
        }
        return null;
    }

    private String extractTailFromRawOrNorm(String raw, String normTrimmed, String prefixNorm) {
        int wordCount = prefixNorm.split("\\s+").length;
        if (raw != null && !raw.isEmpty()) {
            String[] rawWords = raw.trim().split("\\s+");
            if (rawWords.length > wordCount) {
                StringBuilder sb = new StringBuilder();
                for (int i = wordCount; i < rawWords.length; i++) {
                    if (i > wordCount) sb.append(' ');
                    sb.append(rawWords[i]);
                }
                String res = sb.toString().trim();
                if (!res.isEmpty()) return res;
            }
        }
        return normTrimmed.substring(prefixNorm.length()).trim();
    }

    private SiteSearch matchSiteSearch(String raw, String norm, AppLanguage language) {
        String trimmed = norm.trim();
        String[][] patterns = new String[][]{
            {"wikipedia", "Wikipedia", "ابحث في ويكيبيديا عن", "search wikipedia for", "ウィキペディアで検索"},
            {"wikipedia", "Wikipedia", "ابحث في ويكيبيديا", "search wikipedia", ""},
            {"github", "GitHub", "ابحث في جيتهاب عن", "search github for", "githubで検索"},
            {"github", "GitHub", "ابحث في جيت هاب عن", "search github", "ギットハブで検索"},
            {"github", "GitHub", "ابحث في غيتهاب عن", "", ""},
            {"reddit", "Reddit", "ابحث في ريديت عن", "search reddit for", "redditで検索"},
            {"reddit", "Reddit", "ابحث في ريديت", "search reddit", "レディットで検索"},
            {"stackoverflow", "Stack Overflow", "ابحث في ستاك اوفر فلو عن", "search stackoverflow for", ""},
            {"stackoverflow", "Stack Overflow", "", "search stack overflow for", ""},
            {"mdn", "MDN", "ابحث في mdn عن", "search mdn for", ""},
            {"amazon", "Amazon", "ابحث في امازون عن", "search amazon for", "アマゾンで検索"},
            {"bing", "Bing", "ابحث في بينج عن", "search bing for", ""},
            {"duckduckgo", "DuckDuckGo", "ابحث في duckduckgo عن", "search duckduckgo for", ""}
        };

        for (int i = 0; i < patterns.length; i++) {
            String key = patterns[i][0];
            String label = patterns[i][1];
            String ar = patterns[i][2];
            String en = patterns[i][3];
            String ja = patterns[i][4];

            String query = null;
            if (!ar.isEmpty()) {
                String arNorm = CommandText.normalize(ar).trim();
                if (trimmed.startsWith(arNorm + " ")) {
                    query = extractTailFromRawOrNorm(raw, trimmed, arNorm);
                }
            }
            if (query == null && !en.isEmpty() && trimmed.startsWith(en + " ")) {
                query = extractTailFromRawOrNorm(raw, trimmed, en);
            }
            if (query == null && !ja.isEmpty() && raw != null
                    && raw.toLowerCase(Locale.ROOT).contains(ja.toLowerCase(Locale.ROOT))) {
                query = raw.replaceAll("(?i)" + Pattern.quote(ja), "").replace("について", "").trim();
            }
            if (query != null && !query.isEmpty()) {
                String url = buildSiteSearchUrl(key, query, language);
                return new SiteSearch(label, query, url);
            }
        }
        return null;
    }

    private String buildSiteSearchUrl(String key, String query, AppLanguage language) {
        String encoded = encode(query);
        if ("wikipedia".equals(key)) {
            String sub = language == AppLanguage.ARABIC ? "ar" : (language == AppLanguage.JAPANESE ? "ja" : "en");
            return "https://" + sub + ".wikipedia.org/w/index.php?search=" + encoded;
        }
        if ("github".equals(key)) return "https://github.com/search?q=" + encoded;
        if ("reddit".equals(key)) return "https://www.reddit.com/search/?q=" + encoded;
        if ("stackoverflow".equals(key)) return "https://stackoverflow.com/search?q=" + encoded;
        if ("mdn".equals(key)) return "https://developer.mozilla.org/search?q=" + encoded;
        if ("amazon".equals(key)) return "https://www.amazon.com/s?k=" + encoded;
        if ("bing".equals(key)) return "https://www.bing.com/search?q=" + encoded;
        if ("duckduckgo".equals(key)) return "https://duckduckgo.com/?q=" + encoded;
        return "https://www.google.com/search?q=" + encoded;
    }

    private String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return Uri.encode(value);
        }
    }

    private String text(AppLanguage language, String ar, String en, String ja) {
        if (language == AppLanguage.ENGLISH) return en;
        if (language == AppLanguage.JAPANESE) return ja;
        return ar;
    }

    private static final class KnownSite {
        final String key;
        final String label;
        final String url;

        KnownSite(String key, String label, String url) {
            this.key = key;
            this.label = label;
            this.url = url;
        }
    }

    private static final class SiteSearch {
        final String siteLabel;
        final String query;
        final String url;

        SiteSearch(String siteLabel, String query, String url) {
            this.siteLabel = siteLabel;
            this.query = query;
            this.url = url;
        }
    }
}
