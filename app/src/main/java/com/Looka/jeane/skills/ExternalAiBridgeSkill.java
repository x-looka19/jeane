package com.Looka.jeane.skills;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.view.Window;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;
import java.util.Locale;

/**
 * Play-Policy-safe bridge forwarding explicit user questions to ChatGPT,
 * Gemini, or Claude via Intent.ACTION_SEND (text/plain) with setPackage(...).
 * Offers a graceful Play Store or "Continue with JEANNE" dialog if missing.
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public class ExternalAiBridgeSkill implements Skill {

    public enum TargetApp {
        CHATGPT("ChatGPT", "com.openai.chatgpt"),
        GEMINI("Gemini", "com.google.android.apps.bard"),
        CLAUDE("Claude", "com.anthropic.claude");

        public final String displayName;
        public final String packageName;

        TargetApp(String displayName, String packageName) {
            this.displayName = displayName;
            this.packageName = packageName;
        }
    }

    public static final class BridgeRequest {
        public final TargetApp target;
        public final String prompt;

        public BridgeRequest(TargetApp target, String prompt) {
            this.target = target;
            this.prompt = prompt != null ? prompt.trim() : "";
        }
    }

    public interface FallbackActionListener {
        void onContinueWithJeanne(String prompt, AppLanguage lang);
        void onStatus(String message);
    }

    private BridgeRequest pendingMissingFallback = null;

    public BridgeRequest consumePendingMissingFallback() {
        BridgeRequest req = pendingMissingFallback;
        pendingMissingFallback = null;
        return req;
    }

    public String getName() {
        return "ExternalAiBridgeSkill";
    }

    @Override
    public boolean canHandle(String normalized) {
        return canHandleRaw(null, normalized);
    }

    public boolean canHandleRaw(String rawCommand, String normalized) {
        return parseRequest(rawCommand, normalized) != null;
    }

    @Override
    public String execute(Context context, String rawCommand, String normalized, AppLanguage language) {
        pendingMissingFallback = null;
        BridgeRequest req = parseRequest(rawCommand, normalized);
        if (req == null) {
            return text(
                language,
                "لم أتعرف على المساعد الخارجي المطلوب.",
                "Couldn't recognize that external assistant request.",
                "外部アシスタントのリクエストを認識できませんでした。"
            );
        }

        if (req.prompt.isEmpty()) {
            return text(
                language,
                "اذكر السؤال الذي تريد إرساله إلى " + req.target.displayName + ".",
                "Please include the question you want to send to " + req.target.displayName + ".",
                req.target.displayName + "に送る質問を教えてください。"
            );
        }

        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        sendIntent.putExtra(Intent.EXTRA_TEXT, req.prompt);
        sendIntent.setPackage(req.target.packageName);
        sendIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        PackageManager pm = context.getPackageManager();
        boolean canSend = (sendIntent.resolveActivity(pm) != null);
        if (canSend) {
            try {
                context.startActivity(sendIntent);
                return text(
                    language,
                    "حاضر، أرسلت سؤالك إلى " + req.target.displayName + ".",
                    "Sent your question to " + req.target.displayName + ".",
                    req.target.displayName + "に質問を送りました。"
                );
            } catch (RuntimeException ignored) {
                // Fall through to missing-app / fallback dialog.
            }
        }

        pendingMissingFallback = req;
        return text(
            language,
            "تطبيق " + req.target.displayName + " غير مثبّت حالياً. يمكنك فتحه في المتجر أو متابعة السؤال مع JEANNE.",
            req.target.displayName + " isn't installed right now. You can open it on Google Play or continue with JEANNE.",
            req.target.displayName + "はインストールされていません。ストアを開くか、JEANNEで続けて回答できます。"
        );
    }

    public static void showMissingAppDialog(
        final Activity activity,
        final BridgeRequest request,
        final AppLanguage language,
        final FallbackActionListener listener
    ) {
        if (activity == null || request == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        final AppLanguage lang = language != null ? language : AppLanguage.ARABIC;
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(text(
                lang,
                request.target.displayName + " غير مثبّت",
                request.target.displayName + " not installed",
                request.target.displayName + " が未インストール"
            ))
            .setMessage(text(
                lang,
                "هل ترغب في فتح صفحة " + request.target.displayName + " على المتجر أم متابعة السؤال مع JEANNE مباشرة؟",
                "Would you like to open " + request.target.displayName + " on the Play Store or ask JEANNE directly?",
                request.target.displayName + "をストアで開きますか？それともJEANNEに直接質問しますか？"
            ))
            .setPositiveButton(text(lang, "متابعة مع JEANNE", "Ask JEANNE", "JEANNEで続ける"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    if (listener != null) {
                        listener.onContinueWithJeanne(request.prompt, lang);
                    }
                }
            })
            .setNeutralButton(text(lang, "فتح المتجر", "Open Store", "ストアを開く"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    openStorePage(activity, request.target.packageName, lang, listener);
                }
            })
            .setNegativeButton(text(lang, "إلغاء", "Cancel", "キャンセル"), null)
            .create();

        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                Window w = dialog.getWindow();
                if (w != null && w.getDecorView() != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
                    w.getDecorView().setLayoutDirection(isRtl ? android.view.View.LAYOUT_DIRECTION_RTL : android.view.View.LAYOUT_DIRECTION_LTR);
                }
            }
        });
        dialog.show();
    }

    private static void openStorePage(
        Context context,
        String packageName,
        AppLanguage lang,
        FallbackActionListener listener
    ) {
        try {
            Intent market = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + packageName));
            market.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(market);
            return;
        } catch (RuntimeException ignored) {}

        try {
            Intent web = new Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=" + packageName)
            );
            web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(web);
        } catch (RuntimeException ignored) {
            if (listener != null) {
                listener.onStatus(text(
                    lang,
                    "تعذر فتح المتجر على هذا الجهاز.",
                    "Couldn't open the app store on this device.",
                    "この端末でストアを開けませんでした。"
                ));
            }
        }
    }

    private BridgeRequest parseRequest(String rawCommand, String normalized) {
        String raw = (rawCommand != null && !rawCommand.trim().isEmpty())
            ? rawCommand.trim()
            : (normalized != null ? normalized.trim() : "");
        if (raw.isEmpty()) return null;
        String lowerRaw = raw.toLowerCase(Locale.ROOT);
        String norm = normalized != null ? normalized : CommandText.normalize(raw);

        // 1. Arabic explicit commands ("اسأل شات جي بي تي عن ...", "اسأل كلود عن ...", "اسأل جيميني عن ...")
        String[] arAskPrefixes = new String[]{
            "اسال ", "اسأل ", "اسالي ", "اسألي ", "سؤال ل", "وجه سؤال ل"
        };
        for (int i = 0; i < arAskPrefixes.length; i++) {
            String prefix = arAskPrefixes[i];
            String normPrefix = CommandText.normalize(prefix).trim() + " ";
            if (norm.trim().startsWith(normPrefix)) {
                String restRaw = stripPrefixIgnoreCase(raw, prefix);
                String restNorm = norm.trim().substring(normPrefix.length()).trim();
                BridgeRequest arReq = matchArabicTargetAndExtract(restRaw, restNorm);
                if (arReq != null) return arReq;
            }
        }

        // 2. English explicit commands ("ask chatgpt ...", "ask claude ...", "ask gemini ...")
        if (lowerRaw.startsWith("ask ")) {
            String afterAsk = raw.substring(4).trim();
            BridgeRequest enReq = matchEnglishTarget(afterAsk);
            if (enReq != null) return enReq;
        } else if (lowerRaw.startsWith("send to ")) {
            String afterSend = raw.substring(8).trim();
            BridgeRequest enReq = matchEnglishTarget(afterSend);
            if (enReq != null) return enReq;
        }

        // 3. Japanese explicit commands ("ChatGPTに聞いて ...", "...についてChatGPTに聞いて")
        BridgeRequest jaReq = matchJapaneseRequest(raw);
        if (jaReq != null) return jaReq;

        return null;
    }

    private BridgeRequest matchArabicTargetAndExtract(String restRaw, String restNorm) {
        String[][] table = new String[][]{
            {"شات جي بي تي", "CHATGPT"},
            {"شات جيبي تي", "CHATGPT"},
            {"شات جي بي", "CHATGPT"},
            {"chat gpt", "CHATGPT"},
            {"chatgpt", "CHATGPT"},
            {"جي بي تي", "CHATGPT"},
            {"كلود", "CLAUDE"},
            {"claude", "CLAUDE"},
            {"جيميني", "GEMINI"},
            {"جيميناي", "GEMINI"},
            {"جيمني", "GEMINI"},
            {"gemini", "GEMINI"}
        };

        for (int i = 0; i < table.length; i++) {
            String alias = table[i][0];
            if (restNorm.startsWith(alias)) {
                TargetApp target = TargetApp.valueOf(table[i][1]);
                String prompt = extractAfterArabicAlias(restRaw, alias);
                return new BridgeRequest(target, prompt);
            }
        }
        return null;
    }

    private String extractAfterArabicAlias(String rawAfterAsk, String alias) {
        String trimmed = rawAfterAsk.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        String aliasLower = alias.toLowerCase(Locale.ROOT);
        int idx = lower.indexOf(aliasLower);
        String remainder;
        if (idx >= 0) {
            remainder = trimmed.substring(idx + aliasLower.length()).trim();
        } else {
            // Handle hamza/spelling differences in Arabic alias by stripping leading words matching alias count
            int aliasWords = alias.trim().split("\\s+").length;
            String[] words = trimmed.split("\\s+");
            if (words.length <= aliasWords) {
                return "";
            }
            StringBuilder sb = new StringBuilder();
            for (int i = aliasWords; i < words.length; i++) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(words[i]);
            }
            remainder = sb.toString().trim();
        }

        if (remainder.startsWith("عن ")) {
            remainder = remainder.substring(3).trim();
        } else if (remainder.startsWith("ان ") || remainder.startsWith("أن ")) {
            remainder = remainder.substring(3).trim();
        } else if (remainder.startsWith(":") || remainder.startsWith("：")) {
            remainder = remainder.substring(1).trim();
        }
        return remainder;
    }

    private BridgeRequest matchEnglishTarget(String afterAsk) {
        String lower = afterAsk.toLowerCase(Locale.ROOT);
        TargetApp target = null;
        int offset = 0;
        if (lower.startsWith("chatgpt")) {
            target = TargetApp.CHATGPT;
            offset = 7;
        } else if (lower.startsWith("chat gpt")) {
            target = TargetApp.CHATGPT;
            offset = 8;
        } else if (lower.startsWith("claude")) {
            target = TargetApp.CLAUDE;
            offset = 6;
        } else if (lower.startsWith("gemini")) {
            target = TargetApp.GEMINI;
            offset = 6;
        }
        if (target == null) return null;

        // Require word boundary after target app name
        if (offset < afterAsk.length()) {
            char next = afterAsk.charAt(offset);
            if (Character.isLetterOrDigit(next)) {
                return null;
            }
        }

        String rest = afterAsk.substring(offset).trim();
        String lowerRest = rest.toLowerCase(Locale.ROOT);
        if (lowerRest.startsWith("about ")) {
            rest = rest.substring(6).trim();
        } else if (lowerRest.startsWith("to ")) {
            rest = rest.substring(3).trim();
        } else if (lowerRest.startsWith(":")) {
            rest = rest.substring(1).trim();
        }
        return new BridgeRequest(target, rest);
    }

    private BridgeRequest matchJapaneseRequest(String raw) {
        String[][] targets = new String[][]{
            {"chatgpt", "CHATGPT"},
            {"チャットgpt", "CHATGPT"},
            {"claude", "CLAUDE"},
            {"クロード", "CLAUDE"},
            {"gemini", "GEMINI"},
            {"ジェミニ", "GEMINI"}
        };
        String[] verbs = new String[]{"に聞いて", "にきいて", "へ質問", "に質問"};
        String lower = raw.toLowerCase(Locale.ROOT);

        for (int t = 0; t < targets.length; t++) {
            String alias = targets[t][0];
            for (int v = 0; v < verbs.length; v++) {
                String token = alias + verbs[v];
                int idx = lower.indexOf(token);
                if (idx >= 0) {
                    String before = raw.substring(0, idx).trim();
                    String after = raw.substring(idx + token.length()).trim();
                    if (after.startsWith(":") || after.startsWith("：") || after.startsWith("、")) {
                        after = after.substring(1).trim();
                    }
                    String prompt = !after.isEmpty() ? after : before;
                    if (prompt.endsWith("について")) {
                        prompt = prompt.substring(0, prompt.length() - 4).trim();
                    }
                    return new BridgeRequest(TargetApp.valueOf(targets[t][1]), prompt);
                }
            }
        }
        return null;
    }

    private String stripPrefixIgnoreCase(String raw, String prefix) {
        if (raw.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
            return raw.substring(prefix.length()).trim();
        }
        int sp = raw.indexOf(' ');
        if (sp >= 0 && sp + 1 < raw.length()) {
            return raw.substring(sp + 1).trim();
        }
        return "";
    }

    private static String text(AppLanguage lang, String ar, String en, String ja) {
        if (lang == AppLanguage.ENGLISH) return en;
        if (lang == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
