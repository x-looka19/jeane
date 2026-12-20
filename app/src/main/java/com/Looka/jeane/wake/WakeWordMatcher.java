package com.Looka.jeane.wake;

import com.Looka.jeane.core.CommandText;
import java.util.Locale;

/**
 * Matches the "JEANNE" wake word across English, Arabic, and Japanese
 * spelling/pronunciation variants, and extracts any command spoken immediately after.
 * Pure Java, zero external libraries, zero lambdas.
 */
public final class WakeWordMatcher {

    public static final class WakeMatch {
        public final boolean matched;
        public final String command;

        public WakeMatch(boolean matched, String command) {
            this.matched = matched;
            this.command = command != null ? command : "";
        }
    }

    // High-confidence phrases matched anywhere in the utterance.
    private static final String[] WAKE_PHRASES_LATIN_AR = new String[]{
        "okay jeanne", "ok jeanne", "hey jeanne", "hi jeanne", "hello jeanne",
        "hey jean", "ok jean", "hey jane", "ok jane", "hey genie", "ok genie",
        "يا جين", "هاي جين", "اهلا جين", "أهلاً جين", "مرحبا جين", "مرحباً جين",
        "يا جان", "يا جيان", "جي ان", "جي إن", "جي آن",
        "jeanne", "جين"
    };

    // Ambiguous single-word variants matched only at start of utterance to cut false positives.
    private static final String[] LEADING_ONLY_LATIN_AR = new String[]{
        "jean", "jane", "genie", "جان", "جيان", "جون"
    };

    private static final String[] WAKE_PHRASES_JA = new String[]{
        "ねぇジャンヌ", "ねえジャンヌ", "はいジャンヌ", "オッケージャンヌ", "おーいジャンヌ",
        "ジャンヌ", "ジーン"
    };

    private static final String[] LEADING_ONLY_JA = new String[]{
        "ジャン"
    };

    private WakeWordMatcher() {}

    public static WakeMatch match(String rawTranscript) {
        if (rawTranscript == null) return new WakeMatch(false, "");
        String raw = rawTranscript.trim();
        if (raw.isEmpty()) return new WakeMatch(false, "");

        // 1. Check high-confidence Japanese wake phrases (no spaces required)
        for (int i = 0; i < WAKE_PHRASES_JA.length; i++) {
            String phrase = WAKE_PHRASES_JA[i];
            int idx = raw.indexOf(phrase);
            if (idx >= 0) {
                String trailing = raw.substring(idx + phrase.length());
                return new WakeMatch(true, cleanTrailingCommand(trailing));
            }
        }
        // Ambiguous short Japanese variant only at start of utterance
        for (int i = 0; i < LEADING_ONLY_JA.length; i++) {
            String phrase = LEADING_ONLY_JA[i];
            if (raw.startsWith(phrase)) {
                String trailing = raw.substring(phrase.length());
                return new WakeMatch(true, cleanTrailingCommand(trailing));
            }
        }

        // 2. Check high-confidence English & Arabic variants using normalized tokens
        String normText = normalizeForMatch(raw);
        for (int i = 0; i < WAKE_PHRASES_LATIN_AR.length; i++) {
            String phrase = WAKE_PHRASES_LATIN_AR[i];
            String normPhrase = normalizeForMatch(phrase);
            if (normPhrase.isEmpty()) continue;

            int wordPos = findPhraseWordIndex(normText, normPhrase);
            if (wordPos >= 0) {
                int phraseWordCount = normPhrase.split("\\s+").length;
                String trailing = extractTrailingWords(raw, wordPos + phraseWordCount);
                return new WakeMatch(true, cleanTrailingCommand(trailing));
            }
        }

        // 3. Ambiguous single-word variants only at index 0 (e.g., "Jane what time is it")
        for (int i = 0; i < LEADING_ONLY_LATIN_AR.length; i++) {
            String normPhrase = normalizeForMatch(LEADING_ONLY_LATIN_AR[i]);
            if (normPhrase.isEmpty()) continue;
            if (findPhraseWordIndex(normText, normPhrase) == 0) {
                String trailing = extractTrailingWords(raw, 1);
                return new WakeMatch(true, cleanTrailingCommand(trailing));
            }
        }

        return new WakeMatch(false, "");
    }

    private static String normalizeForMatch(String input) {
        String n = CommandText.normalize(input);
        return n.trim().toLowerCase(Locale.ROOT);
    }

    private static int findPhraseWordIndex(String normalizedText, String normalizedPhrase) {
        if (normalizedText.isEmpty() || normalizedPhrase.isEmpty()) return -1;
        String[] textWords = normalizedText.split("\\s+");
        String[] phraseWords = normalizedPhrase.split("\\s+");
        if (phraseWords.length > textWords.length) return -1;

        for (int i = 0; i <= textWords.length - phraseWords.length; i++) {
            boolean allMatch = true;
            for (int j = 0; j < phraseWords.length; j++) {
                if (!textWords[i + j].equals(phraseWords[j])) {
                    allMatch = false;
                    break;
                }
            }
            if (allMatch) {
                return i;
            }
        }
        return -1;
    }

    private static String extractTrailingWords(String raw, int startWordIndex) {
        String cleaned = raw.replaceAll("[,،:;!?؟。.]+", " ").replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) return "";
        String[] words = cleaned.split("\\s+");
        if (startWordIndex >= words.length) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = startWordIndex; i < words.length; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(words[i]);
        }
        return sb.toString().trim();
    }

    private static String cleanTrailingCommand(String trailing) {
        if (trailing == null) return "";
        return trailing.replaceAll("^[\\s,،:;!?؟。.\\-]+|[\\s,،:;!?؟。.\\-]+$", "").trim();
    }
}
