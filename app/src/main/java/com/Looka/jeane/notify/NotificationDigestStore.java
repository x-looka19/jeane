package com.Looka.jeane.notify;

import com.Looka.jeane.core.AppLanguage;
import java.util.ArrayList;
import java.util.List;

/**
 * Strictly in-memory ring buffer storing up to 25 recent non-ongoing
 * notifications for privacy (never persisted to disk).
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public final class NotificationDigestStore {

    public static final int MAX_ITEMS = 25;
    private static final int MAX_TEXT_CHARS = 180;

    public static final class NotificationItem {
        public final String key;
        public final String packageName;
        public final String appName;
        public final String title;
        public final String text;
        public final long timestampMs;

        public NotificationItem(
            String key,
            String packageName,
            String appName,
            String title,
            String text,
            long timestampMs
        ) {
            this.key = key != null ? key : "";
            this.packageName = packageName != null ? packageName : "";
            this.appName = appName != null ? appName : "";
            this.title = title != null ? title : "";
            this.text = text != null ? text : "";
            this.timestampMs = timestampMs;
        }
    }

    private static final List<NotificationItem> ITEMS = new ArrayList<NotificationItem>();

    private NotificationDigestStore() {}

    public static synchronized void add(NotificationItem item) {
        if (item == null || item.key.isEmpty()) return;
        for (int i = ITEMS.size() - 1; i >= 0; i--) {
            if (item.key.equals(ITEMS.get(i).key)) {
                ITEMS.remove(i);
            }
        }
        String cleanTitle = trimText(item.title, 80);
        String cleanText = trimText(item.text, MAX_TEXT_CHARS);
        NotificationItem clean = new NotificationItem(
            item.key,
            item.packageName,
            trimText(item.appName, 40),
            cleanTitle,
            cleanText,
            item.timestampMs
        );
        ITEMS.add(0, clean);
        while (ITEMS.size() > MAX_ITEMS) {
            ITEMS.remove(ITEMS.size() - 1);
        }
    }

    public static synchronized void removeByKey(String key) {
        if (key == null || key.isEmpty()) return;
        for (int i = ITEMS.size() - 1; i >= 0; i--) {
            if (key.equals(ITEMS.get(i).key)) {
                ITEMS.remove(i);
            }
        }
    }

    public static synchronized void clear() {
        ITEMS.clear();
    }

    public static synchronized int count() {
        return ITEMS.size();
    }

    public static synchronized List<NotificationItem> snapshot() {
        return new ArrayList<NotificationItem>(ITEMS);
    }

    public static String buildReadSummary(AppLanguage lang, int maxCount) {
        List<NotificationItem> list = snapshot();
        if (list.isEmpty()) {
            return text(
                lang,
                "لا توجد إشعارات جديدة حالياً.",
                "You have no new notifications right now.",
                "現在、新しい通知はありません。"
            );
        }
        int limit = Math.min(list.size(), Math.max(1, maxCount));
        StringBuilder sb = new StringBuilder();
        if (lang == AppLanguage.ENGLISH) {
            sb.append("You have ").append(list.size()).append(" notifications. Latest: ");
        } else if (lang == AppLanguage.JAPANESE) {
            sb.append("通知が").append(list.size()).append("件あります。最新: ");
        } else {
            sb.append("لديك ").append(list.size()).append(" إشعارات. أحدثها: ");
        }

        for (int i = 0; i < limit; i++) {
            NotificationItem item = list.get(i);
            if (i > 0) sb.append(lang == AppLanguage.JAPANESE ? "。" : "؛ ");
            String app = item.appName.isEmpty() ? item.packageName : item.appName;
            sb.append(app);
            if (!item.title.isEmpty()) {
                sb.append(": ").append(item.title);
            }
            if (!item.text.isEmpty() && !item.text.equals(item.title)) {
                sb.append(" - ").append(item.text);
            }
        }
        return sb.toString();
    }

    public static String buildAiDigestPrompt(AppLanguage lang) {
        List<NotificationItem> list = snapshot();
        if (list.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (lang == AppLanguage.ENGLISH) {
            sb.append("Summarize these recent phone notifications in 2 to 3 concise, natural sentences suitable for spoken TTS. Group similar apps and highlight anything urgent:\n\n");
        } else if (lang == AppLanguage.JAPANESE) {
            sb.append("次の最近のスマホ通知を、音声読み上げに適した2〜3文で簡潔に要約してください。同じアプリはまとめ、重要なものを優先してください:\n\n");
        } else {
            sb.append("لخّص الإشعارات التالية في جملتين إلى ثلاث جمل مختصرة وطبيعية مناسبة للقراءة الصوتية، مع تجميع المتشابه وإبراز المهم:\n\n");
        }
        int limit = Math.min(list.size(), 15);
        for (int i = 0; i < limit; i++) {
            NotificationItem item = list.get(i);
            String app = item.appName.isEmpty() ? item.packageName : item.appName;
            sb.append("- ").append(app);
            if (!item.title.isEmpty()) {
                sb.append(" | ").append(item.title);
            }
            if (!item.text.isEmpty() && !item.text.equals(item.title)) {
                sb.append(": ").append(item.text);
            }
            sb.append("\n");
        }
        return sb.toString().trim();
    }

    private static String trimText(String s, int maxLen) {
        if (s == null) return "";
        String clean = s.replace('\n', ' ').replace('\r', ' ').replaceAll("\\s+", " ").trim();
        if (clean.length() > maxLen) {
            return clean.substring(0, maxLen - 1).trim() + "…";
        }
        return clean;
    }

    private static String text(AppLanguage lang, String ar, String en, String ja) {
        if (lang == AppLanguage.ENGLISH) return en;
        if (lang == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
