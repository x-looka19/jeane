package com.Looka.jeane.memory;

import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import java.util.List;

/**
 * Lightweight trilingual parser/handler for Batch C features:
 * IdeaInbox (save, polish via SELF_DEV, open inbox),
 * Adaptive Routines (create, list, delete, run multi-step with depth guard),
 * and Conversation History (open history dialog).
 * Keeps MainActivity concise. Pure Java, zero lambdas, zero Firebase imports.
 */
public final class IdeaAndRoutineHandler {

    private IdeaAndRoutineHandler() {}

    public static final class ActionResult {
        public final String reply;
        public final boolean sensitiveWhenLocked;
        public final boolean openIdeaInbox;
        public final boolean openHistory;
        public final String polishIdeaId;
        public final String polishAiPrompt;
        public final List<String> routineSteps;

        ActionResult(
            String reply,
            boolean sensitiveWhenLocked,
            boolean openIdeaInbox,
            boolean openHistory,
            String polishIdeaId,
            String polishAiPrompt,
            List<String> routineSteps
        ) {
            this.reply = reply;
            this.sensitiveWhenLocked = sensitiveWhenLocked;
            this.openIdeaInbox = openIdeaInbox;
            this.openHistory = openHistory;
            this.polishIdeaId = polishIdeaId;
            this.polishAiPrompt = polishAiPrompt;
            this.routineSteps = routineSteps;
        }
    }

    private static final String[] SAVE_IDEA_AR = new String[]{
        "سجلي فكره", "سجل فكره", "احفظي فكره", "احفظ فكره", "اضف فكره", "اضيفي فكره", "فكره جديده"
    };
    private static final String[] SAVE_IDEA_EN = new String[]{
        "save idea", "save an idea", "add idea", "add an idea", "new idea", "record idea"
    };
    private static final String[] SAVE_IDEA_JA = new String[]{
        "アイデアを保存", "アイデア保存", "アイデアを追加", "アイデアメモ"
    };

    private static final String[] POLISH_IDEA_AR = new String[]{
        "حضري فكره", "حضر فكره", "صقل فكره", "اصقلي فكره", "جهزي فكره", "جهز فكره", "طوري فكره"
    };
    private static final String[] POLISH_IDEA_EN = new String[]{
        "polish idea", "polish an idea", "prepare idea", "refine idea", "spec idea"
    };
    private static final String[] POLISH_IDEA_JA = new String[]{
        "アイデアを整理", "アイデアを仕上げて", "アイデアを仕様化"
    };

    private static final String[] SHOW_IDEAS_PHRASES = new String[]{
        "اعرضي افكاري", "اعرض افكاري", "عرض افكاري", "صندوق الافكار", "افكاري المحفوظه",
        "اعرضي صندوق الافكار", "افتح صندوق الافكار", "افتحي صندوق الافكار",
        "show ideas", "show my ideas", "open idea inbox", "idea inbox", "my ideas", "list ideas",
        "アイデアを表示", "アイデア一覧", "アイデアボックス", "保存したアイデア"
    };

    private static final String[] SHOW_HISTORY_PHRASES = new String[]{
        "سجل المحادثات", "المحادثات السابقه", "تاريخ المحادثات", "اعرضي سجل المحادثات",
        "اعرض سجل المحادثات", "افتح سجل المحادثات", "افتحي سجل المحادثات", "جلساتي السابقه",
        "chat history", "conversation history", "show history", "open history", "past chats", "saved chats",
        "会話履歴", "チャット履歴", "過去の会話", "履歴を表示"
    };

    private static final String[] SHOW_ROUTINES_PHRASES = new String[]{
        "اعرضي الروتينات", "اعرض الروتينات", "عرض الروتينات", "قائمه الروتينات", "روتيناتي",
        "show routines", "show my routines", "list routines", "my routines",
        "ルーティン一覧", "ルーティンを表示", "ルーチン一覧"
    };

    private static final String[] CREATE_ROUTINE_AR = new String[]{
        "تعلمي روتين", "تعلم روتين", "انشئي روتين", "انشئ روتين", "سجلي روتين", "احفظي روتين", "اضف روتين", "اضيفي روتين"
    };
    private static final String[] CREATE_ROUTINE_EN = new String[]{
        "create routine", "create a routine", "learn routine", "add routine", "save routine", "new routine"
    };
    private static final String[] CREATE_ROUTINE_JA = new String[]{
        "ルーティン作成", "ルーチン作成", "ルーティン登録", "ルーティンを保存"
    };

    private static final String[] DELETE_ROUTINE_AR = new String[]{
        "احذفي روتين", "احذف روتين", "امسحي روتين", "امسح روتين", "حذف روتين", "مسح روتين", "ازاله روتين"
    };
    private static final String[] DELETE_ROUTINE_EN = new String[]{
        "delete routine", "remove routine", "clear routine"
    };
    private static final String[] DELETE_ROUTINE_JA = new String[]{
        "ルーティン削除", "ルーチン削除", "ルーティンを削除"
    };

    private static final String[] RUN_ROUTINE_AR = new String[]{
        "شغلي روتين", "شغل روتين", "نفذي روتين", "نفذ روتين", "ابدئي روتين", "ابدا روتين", "تشغيل روتين"
    };
    private static final String[] RUN_ROUTINE_EN = new String[]{
        "run routine", "start routine", "execute routine", "trigger routine"
    };
    private static final String[] RUN_ROUTINE_JA = new String[]{
        "ルーティン実行", "ルーチン実行", "ルーティンを実行", "ルーティン開始"
    };

    public static ActionResult handle(
        IdeaInboxStore ideaStore,
        RoutineStore routineStore,
        String rawCommand,
        String normalizedCommand,
        int routineDepth,
        AppLanguage lang
    ) {
        if (rawCommand == null) return null;
        String raw = rawCommand.trim();
        String norm = normalizedCommand != null ? normalizedCommand.trim() : CommandText.normalize(raw).trim();
        if (norm.isEmpty()) return null;

        // 1. Open Chat History (sensitive when locked)
        if (norm.split("\\s+").length <= 6
                && CommandText.containsAnyPhrase(normalizedCommand, SHOW_HISTORY_PHRASES)) {
            return new ActionResult(
                text(lang, "أفتح سجل المحادثات.", "Opening chat history.", "会話履歴を開きます。"),
                true, false, true, null, null, null
            );
        }

        // 2. Open Idea Inbox (sensitive when locked)
        if (norm.split("\\s+").length <= 6
                && CommandText.containsAnyPhrase(normalizedCommand, SHOW_IDEAS_PHRASES)) {
            return new ActionResult(
                text(lang, "أفتح صندوق الأفكار.", "Opening your Idea Inbox.", "アイデアボックスを開きます。"),
                true, true, false, null, null, null
            );
        }

        // 3. Polish Idea (saves + sends to AI with SELF_DEV instruction)
        String polishBody = extractAfterPrefix(raw, norm, POLISH_IDEA_AR, POLISH_IDEA_EN, POLISH_IDEA_JA);
        if (polishBody != null) {
            if (polishBody.isEmpty()) {
                return simpleReply(text(lang,
                    "اذكر الفكرة بعد «حضّري فكرة:».",
                    "Share the idea after \"polish idea:\".",
                    "「アイデアを整理:」の後に内容を入力してください。"), true);
            }
            IdeaInboxStore.AddResult res = ideaStore != null ? ideaStore.addIdea(polishBody) : null;
            String ideaId = (res != null && res.entry != null) ? res.entry.id : null;
            String prompt = buildPolishPrompt(polishBody, lang);
            String reply = text(lang,
                "حفظت الفكرة وجاري صقلها وتحويلها لمواصفة وبرومبت جاهز...",
                "Idea saved. Turning it into a concise spec and copy-ready prompt...",
                "アイデアを保存しました。仕様と実装プロンプトに整理しています...");
            return new ActionResult(reply, true, false, false, ideaId, prompt, null);
        }

        // 4. Save Idea (raw)
        String saveBody = extractAfterPrefix(raw, norm, SAVE_IDEA_AR, SAVE_IDEA_EN, SAVE_IDEA_JA);
        if (saveBody != null) {
            if (saveBody.isEmpty()) {
                return simpleReply(text(lang,
                    "اذكر الفكرة بعد «سجّلي فكرة:».",
                    "Share the idea after \"save idea:\".",
                    "「アイデアを保存:」の後に内容を入力してください。"), true);
            }
            if (ideaStore == null) {
                return simpleReply(text(lang, "تعذر حفظ الفكرة.", "Couldn't save the idea.", "保存できませんでした。"), true);
            }
            IdeaInboxStore.AddResult res = ideaStore.addIdea(saveBody);
            if (res.status == IdeaInboxStore.STATUS_FULL) {
                return simpleReply(text(lang,
                    "صندوق الأفكار ممتلئ (" + IdeaInboxStore.MAX_IDEAS + "). احذف بعض الأفكار أولاً.",
                    "Idea Inbox is full (" + IdeaInboxStore.MAX_IDEAS + "). Please delete some ideas first.",
                    "アイデアボックスが上限（" + IdeaInboxStore.MAX_IDEAS + "件）です。"), true);
            }
            return simpleReply(text(lang,
                "تم حفظ الفكرة (" + ideaStore.getCount() + "/" + IdeaInboxStore.MAX_IDEAS + "). يمكنك قول «حضّري فكرة: ...» لصقلها أو «اعرضي أفكاري».",
                "Idea saved (" + ideaStore.getCount() + "/" + IdeaInboxStore.MAX_IDEAS + "). Say \"polish idea: ...\" to refine it or \"show ideas\".",
                "アイデアを保存しました（" + ideaStore.getCount() + "/" + IdeaInboxStore.MAX_IDEAS + "件）。"), true);
        }

        // 5. Show Routines
        if (norm.split("\\s+").length <= 5
                && CommandText.containsAnyPhrase(normalizedCommand, SHOW_ROUTINES_PHRASES)) {
            return simpleReply(formatRoutinesList(routineStore, lang), false);
        }

        // 6. Create Routine
        String createTail = extractAfterPrefix(raw, norm, CREATE_ROUTINE_AR, CREATE_ROUTINE_EN, CREATE_ROUTINE_JA);
        if (createTail != null) {
            return handleCreateRoutine(routineStore, createTail, lang);
        }

        // 7. Delete Routine
        String deleteName = extractAfterPrefix(raw, norm, DELETE_ROUTINE_AR, DELETE_ROUTINE_EN, DELETE_ROUTINE_JA);
        if (deleteName != null) {
            if (deleteName.isEmpty() || routineStore == null) {
                return simpleReply(text(lang,
                    "اذكر اسم الروتين المراد حذفه.",
                    "Specify the routine name to delete.",
                    "削除するルーティン名を指定してください。"), true);
            }
            boolean removed = routineStore.removeByName(deleteName);
            if (removed) {
                return simpleReply(text(lang,
                    "تم حذف روتين \"" + deleteName + "\".",
                    "Deleted routine \"" + deleteName + "\".",
                    "ルーティン「" + deleteName + "」を削除しました。"), true);
            }
            return simpleReply(text(lang,
                "لم أجد روتيناً باسم \"" + deleteName + "\".",
                "No routine named \"" + deleteName + "\" found.",
                "「" + deleteName + "」というルーティンは見つかりません。"), true);
        }

        // 8. Run Routine (explicit command OR direct saved name, with strict depth guard!)
        String runName = extractAfterPrefix(raw, norm, RUN_ROUTINE_AR, RUN_ROUTINE_EN, RUN_ROUTINE_JA);
        if (runName != null) {
            if (routineDepth > 0) {
                return simpleReply(text(lang,
                    "تم إيقاف استدعاء روتين داخل روتين لمنع التكرار اللانهائي.",
                    "Blocked nested routine execution to prevent an infinite loop.",
                    "無限ループを防ぐため、ルーティン内のネスト実行を停止しました。"), false);
            }
            if (routineStore == null || runName.isEmpty()) {
                return simpleReply(text(lang,
                    "اذكر اسم الروتين الذي تريد تشغيله.",
                    "Specify which routine to run.",
                    "実行するルーティン名を指定してください。"), false);
            }
            RoutineStore.RoutineEntry r = routineStore.findByName(runName);
            if (r == null) {
                return simpleReply(text(lang,
                    "لم أجد روتيناً باسم \"" + runName + "\". قل «اعرضي الروتينات» للتحقق.",
                    "Routine \"" + runName + "\" not found. Say \"show routines\" to see saved ones.",
                    "「" + runName + "」は見つかりませんでした。「ルーティン一覧」で確認できます。"), false);
            }
            return new ActionResult(
                text(lang,
                    "أشغّل روتين \"" + r.name + "\" (" + r.steps.size() + " خطوات).",
                    "Running routine \"" + r.name + "\" (" + r.steps.size() + " steps).",
                    "ルーティン「" + r.name + "」（" + r.steps.size() + "ステップ）を実行します。"),
                false, false, false, null, null, r.steps
            );
        }

        // Direct routine-name match (ONLY at depth 0 so routines cannot recurse!)
        if (routineDepth == 0 && routineStore != null) {
            RoutineStore.RoutineEntry direct = routineStore.findByName(norm);
            if (direct != null) {
                return new ActionResult(
                    text(lang,
                        "أشغّل روتين \"" + direct.name + "\" (" + direct.steps.size() + " خطوات).",
                        "Running routine \"" + direct.name + "\" (" + direct.steps.size() + " steps).",
                        "ルーティン「" + direct.name + "」（" + direct.steps.size() + "ステップ）を実行します。"),
                    false, false, false, null, null, direct.steps
                );
            }
        }

        return null;
    }

    public static String buildPolishPrompt(String rawIdea, AppLanguage lang) {
        String replyLangName = lang != null ? lang.getDisplayName() : "Arabic";
        return "Act in SELF_DEV mode for the JEANNE Android project "
            + "(Pure Java without lambdas, zero external libraries, Firebase strictly isolated inside ai/, "
            + "least-privilege permissions, trilingual ar/en/ja with RTL/LTR). "
            + "Turn the following raw idea into: (1) a short 2-4 bullet specification, and "
            + "(2) a clean copy-ready implementation prompt. Respond in " + replyLangName + ":\n\n"
            + rawIdea;
    }

    private static ActionResult handleCreateRoutine(RoutineStore store, String tail, AppLanguage lang) {
        if (store == null) {
            return simpleReply(text(lang, "تعذر حفظ الروتين.", "Couldn't save routine.", "保存できませんでした。"), true);
        }
        int colon = tail.indexOf(':');
        if (colon < 0) colon = tail.indexOf('：');
        if (colon <= 0 || colon >= tail.length() - 1) {
            return simpleReply(text(lang,
                "استخدم الصيغة: تعلّمي روتين [الاسم]: [أمر 1]، ثم [أمر 2].",
                "Use format: create routine [name]: [step 1], then [step 2].",
                "形式: ルーティン作成 [名前]: [手順1]、[手順2]"), true);
        }
        String name = tail.substring(0, colon).trim();
        String stepsPart = tail.substring(colon + 1).trim();
        List<String> steps = RoutineStore.parseSteps(stepsPart);
        if (name.isEmpty() || steps.isEmpty()) {
            return simpleReply(text(lang,
                "تأكد من كتابة اسم الروتين وخطوة واحدة على الأقل.",
                "Please include a routine name and at least one step.",
                "ルーティン名と1つ以上の手順を指定してください。"), true);
        }
        int status = store.saveRoutine(name, steps);
        if (status == RoutineStore.STATUS_FULL) {
            return simpleReply(text(lang,
                "وصلت للحد الأقصى للروتينات (" + RoutineStore.MAX_ROUTINES + ").",
                "Routine limit reached (" + RoutineStore.MAX_ROUTINES + ").",
                "ルーティンの上限（" + RoutineStore.MAX_ROUTINES + "件）に達しました。"), true);
        }
        if (status == RoutineStore.STATUS_UPDATED) {
            return simpleReply(text(lang,
                "تم تحديث روتين \"" + name + "\" (" + steps.size() + " خطوات).",
                "Updated routine \"" + name + "\" (" + steps.size() + " steps).",
                "ルーティン「" + name + "」を更新しました（" + steps.size() + "ステップ）。"), true);
        }
        return simpleReply(text(lang,
            "تم حفظ روتين \"" + name + "\" (" + steps.size() + " خطوات). قل «شغّلي روتين " + name + "».",
            "Saved routine \"" + name + "\" (" + steps.size() + " steps). Say \"run routine " + name + "\".",
            "ルーティン「" + name + "」を保存しました（" + steps.size() + "ステップ）。"), true);
    }

    private static String formatRoutinesList(RoutineStore store, AppLanguage lang) {
        if (store == null || store.getCount() == 0) {
            return text(lang,
                "لا توجد روتينات محفوظة. جرّب: «تعلّمي روتين الصباح: كم شحن البطارية، ثم ملخص اليوم».",
                "No saved routines yet. Try: \"create routine morning: battery level, then daily briefing\".",
                "保存されたルーティンはありません。「ルーティン作成 朝: バッテリー残量、今日のまとめ」を試してください。");
        }
        List<RoutineStore.RoutineEntry> list = store.getRoutines();
        StringBuilder sb = new StringBuilder();
        sb.append(text(lang,
            "الروتينات المحفوظة (" + list.size() + "/" + RoutineStore.MAX_ROUTINES + "):",
            "Saved routines (" + list.size() + "/" + RoutineStore.MAX_ROUTINES + "):",
            "保存済みルーティン（" + list.size() + "/" + RoutineStore.MAX_ROUTINES + "件）:"));
        for (int i = 0; i < list.size(); i++) {
            RoutineStore.RoutineEntry r = list.get(i);
            sb.append("\n• ").append(r.name).append(" (").append(r.steps.size()).append("): ");
            for (int s = 0; s < r.steps.size(); s++) {
                if (s > 0) sb.append(lang == AppLanguage.JAPANESE ? " → " : " ← ");
                sb.append(r.steps.get(s));
            }
        }
        return sb.toString();
    }

    private static String extractAfterPrefix(
        String raw,
        String normTrimmed,
        String[] arPrefixes,
        String[] enPrefixes,
        String[] jaPrefixes
    ) {
        for (int i = 0; i < arPrefixes.length; i++) {
            String p = CommandText.normalize(arPrefixes[i]).trim();
            if (normTrimmed.equals(p)) return "";
            if (normTrimmed.startsWith(p + " ")) {
                return extractTailFromRaw(raw, normTrimmed, p);
            }
        }
        for (int i = 0; i < enPrefixes.length; i++) {
            String p = enPrefixes[i];
            if (normTrimmed.equals(p)) return "";
            if (normTrimmed.startsWith(p + " ")) {
                return extractTailFromRaw(raw, normTrimmed, p);
            }
        }
        for (int i = 0; i < jaPrefixes.length; i++) {
            String p = jaPrefixes[i];
            if (raw.equals(p)) return "";
            if (raw.startsWith(p)) {
                return raw.substring(p.length()).replaceFirst("^[:：\\s、]+", "").trim();
            }
            if (normTrimmed.startsWith(p + " ")) {
                return normTrimmed.substring(p.length()).trim();
            }
        }
        return null;
    }

    private static String extractTailFromRaw(String raw, String normTrimmed, String prefixNorm) {
        int wordCount = prefixNorm.split("\\s+").length;
        String[] rawWords = raw.trim().split("\\s+");
        if (rawWords.length > wordCount) {
            StringBuilder sb = new StringBuilder();
            for (int i = wordCount; i < rawWords.length; i++) {
                if (i > wordCount) sb.append(' ');
                sb.append(rawWords[i]);
            }
            return sb.toString().replaceFirst("^[:：\\s]+", "").trim();
        }
        return normTrimmed.substring(prefixNorm.length()).trim();
    }

    private static ActionResult simpleReply(String reply, boolean sensitive) {
        return new ActionResult(reply, sensitive, false, false, null, null, null);
    }

    private static String text(AppLanguage lang, String ar, String en, String ja) {
        if (lang == AppLanguage.ENGLISH) return en;
        if (lang == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
