package com.Looka.jeane.core;

import java.util.regex.Pattern;

/**
 * Pure-Java sanitizer that strips Markdown and fenced code blocks before
 * passing assistant responses to Android TextToSpeech.
 */
public final class TtsTextSanitizer {

    private static final Pattern CODE_FENCE_PATTERN = Pattern.compile("```[\\s\\S]*?```");
    private static final Pattern MARKDOWN_HEADING_PATTERN = Pattern.compile("(?m)^#{1,6}\\s+");
    private static final Pattern MARKDOWN_BULLET_PATTERN = Pattern.compile("(?m)^\\s*[-*•]\\s+");

    private TtsTextSanitizer() {
    }

    public static String sanitize(String raw, AppLanguage language) {
        if (raw == null) return "";
        boolean hadCodeBlock = raw.contains("```");
        String cleaned = raw;

        if (hadCodeBlock) {
            cleaned = CODE_FENCE_PATTERN.matcher(cleaned).replaceAll(" ");
            int strayFence = cleaned.indexOf("```");
            if (strayFence >= 0) {
                cleaned = cleaned.substring(0, strayFence);
            }
        }

        cleaned = MARKDOWN_HEADING_PATTERN.matcher(cleaned).replaceAll("");
        cleaned = MARKDOWN_BULLET_PATTERN.matcher(cleaned).replaceAll("");
        cleaned = cleaned.replace("`", "").replace("**", "").replace("__", "");
        cleaned = cleaned.replaceAll("\\s+", " ").trim();

        if (hadCodeBlock && cleaned.length() < 12) {
            if (language == AppLanguage.ENGLISH) {
                return "I have sent the code in the chat.";
            }
            if (language == AppLanguage.JAPANESE) {
                return "コードをチャットに表示しました。";
            }
            return "أرسلت لك الكود جاهزاً في المحادثة.";
        }
        return cleaned;
    }
}
