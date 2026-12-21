package com.Looka.jeane.core;

/**
 * Specialized assistant modes layered over AiGateway.
 * Pure Java, zero Firebase dependencies, zero lambdas.
 */
public enum AssistantMode {
    NORMAL,
    EXPLAIN,
    SUMMARIZE,
    QUIZ,
    CODE_REVIEW,
    TRANSLATE,
    SELF_DEV;

    public String getDisplayName(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            switch (this) {
                case EXPLAIN: return "Explain Mode";
                case SUMMARIZE: return "Summarize Mode";
                case QUIZ: return "Quiz Mode";
                case CODE_REVIEW: return "Code Review Mode";
                case TRANSLATE: return "Translate Mode";
                case SELF_DEV: return "Self-Dev Mode";
                default: return "Normal Mode";
            }
        }
        if (lang == AppLanguage.JAPANESE) {
            switch (this) {
                case EXPLAIN: return "解説モード";
                case SUMMARIZE: return "要約モード";
                case QUIZ: return "クイズモード";
                case CODE_REVIEW: return "コードレビューモード";
                case TRANSLATE: return "翻訳モード";
                case SELF_DEV: return "自己開発モード";
                default: return "通常モード";
            }
        }
        switch (this) {
            case EXPLAIN: return "وضع الشرح";
            case SUMMARIZE: return "وضع التلخيص";
            case QUIZ: return "وضع الاختبار";
            case CODE_REVIEW: return "وضع البرمجة ومراجعة الكود";
            case TRANSLATE: return "وضع المترجم الفوري";
            case SELF_DEV: return "وضع المطور الذاتي";
            default: return "الوضع العادي";
        }
    }

    public String getShortBadge(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            switch (this) {
                case EXPLAIN: return "Explain";
                case SUMMARIZE: return "Summarize";
                case QUIZ: return "Quiz";
                case CODE_REVIEW: return "Code";
                case TRANSLATE: return "Translate";
                case SELF_DEV: return "Self-Dev";
                default: return "Normal";
            }
        }
        if (lang == AppLanguage.JAPANESE) {
            switch (this) {
                case EXPLAIN: return "解説";
                case SUMMARIZE: return "要約";
                case QUIZ: return "クイズ";
                case CODE_REVIEW: return "コード";
                case TRANSLATE: return "翻訳";
                case SELF_DEV: return "開発";
                default: return "通常";
            }
        }
        switch (this) {
            case EXPLAIN: return "شرح";
            case SUMMARIZE: return "تلخيص";
            case QUIZ: return "اختبار";
            case CODE_REVIEW: return "برمجة";
            case TRANSLATE: return "ترجمة";
            case SELF_DEV: return "تطوير";
            default: return "عادي";
        }
    }

    public String getSwitchReply(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            switch (this) {
                case EXPLAIN: return "Explain mode active. Send any topic and I'll break it down step by step with an example.";
                case SUMMARIZE: return "Summarize mode active. Send text or a topic for focused bullet points and a quick takeaway.";
                case QUIZ: return "Quiz mode active. Tell me the topic and I'll ask one question at a time.";
                case CODE_REVIEW: return "Code review mode active. Paste code to spot bugs, improvements, and why they matter.";
                case TRANSLATE: return "Translate mode active. Speak or type anything to translate instantly between Arabic, English, and Japanese.";
                case SELF_DEV: return "Self-Dev mode active. Share any rough idea and I'll turn it into a concise spec and copy-ready prompt for JEANNE.";
                default: return "Back to normal mode.";
            }
        }
        if (lang == AppLanguage.JAPANESE) {
            switch (this) {
                case EXPLAIN: return "解説モードにしました。トピックを送れば例を交えて分かりやすく説明します。";
                case SUMMARIZE: return "要約モードにしました。文章やテーマを送れば要点と結論をまとめます。";
                case QUIZ: return "クイズモードにしました。テーマを教えてくれれば1問ずつ出題します。";
                case CODE_REVIEW: return "コードレビューモードにしました。コードを送ればバグや改善点と理由を伝えます。";
                case TRANSLATE: return "翻訳モードにしました。アラビア語・英語・日本語をすぐに翻訳します。";
                case SELF_DEV: return "自己開発モードにしました。アイデアを送ればJEANNE向けの仕様と実装用プロンプトに整理します。";
                default: return "通常モードに戻しました。";
            }
        }
        switch (this) {
            case EXPLAIN: return "تم تفعيل وضع الشرح. أرسل أي موضوع وسأبسطه خطوة بخطوة مع مثال.";
            case SUMMARIZE: return "تم تفعيل وضع التلخيص. أرسل النص أو الموضوع لألخصه في نقاط مركزة وخلاصة.";
            case QUIZ: return "تم تفعيل وضع الاختبار. أخبرني بالموضوع وسأطرح سؤالاً واحداً في كل دور مع تصحيح إجابتك.";
            case CODE_REVIEW: return "تم تفعيل وضع البرمجة ومراجعة الكود. ألصق الكود وسأكشف الأخطاء وأقترح التحسين مع السبب.";
            case TRANSLATE: return "تم تفعيل وضع المترجم الفوري. اكتب أو انطق أي نص وسأترجمه فوراً بين العربية والإنجليزية واليابانية.";
            case SELF_DEV: return "تم تفعيل وضع المطور الذاتي. شاركني أي فكرة وسأحوّلها إلى مواصفة مختصرة وبرومبت تنفيذي جاهز لـ JEANNE.";
            default: return "تمت العودة إلى الوضع العادي.";
        }
    }

    /**
     * System-prompt guidance appended for the active mode.
     * Written to stay crisp, readable, and free of unnecessary bloat.
     */
    public String getSystemInstruction() {
        switch (this) {
            case EXPLAIN:
                return "Active mode: EXPLAIN. Break the concept down simply step by step using short numbered steps and include one clear, concrete example. Avoid filler and unnecessary verbosity.";
            case SUMMARIZE:
                return "Active mode: SUMMARIZE. Return concise, high-signal bullet points covering only the key ideas, followed by one short takeaway sentence. Avoid long paragraphs or filler.";
            case QUIZ:
                return "Active mode: QUIZ. Ask exactly ONE interactive question per turn and wait for the user's answer. When the user answers, grade it briefly (correct or not), give a one-sentence explanation, and then ask the next single question.";
            case CODE_REVIEW:
                return "Active mode: CODE_REVIEW. Briefly list concrete bugs or risks, suggest cleaner improvements, and explain why each change matters. Use fenced code blocks (```...```) only for focused corrected snippets and keep prose concise and readable.";
            case TRANSLATE:
                return "Active mode: TRANSLATE. Translate the user's input immediately, naturally, and accurately between Arabic, English, and Japanese. Unless the user explicitly specifies another target language, translate Arabic input to English, and translate English or Japanese input to Arabic. Output ONLY the clean translation suitable for spoken TTS, with no introductions, quotes, explanations, or extra commentary.";
            case SELF_DEV:
                return "Active mode: SELF_DEV. Act as a senior architect helping design upgrades for JEANNE while respecting its strict constraints: Pure Java only (no Kotlin, no lambda arrows), zero external libraries, Firebase strictly isolated inside ai/, minimal least-privilege Android permissions, and trilingual ar/en/ja support with RTL/LTR. Convert any rough idea into: (1) a crisp 2-4 bullet specification (files, data, lock-screen safety), and (2) a ready-to-copy implementation prompt.";
            default:
                return "Active mode: NORMAL. Reply in 1 to 3 concise, natural sentences suitable for spoken TTS unless the user explicitly asks for more detail. Avoid markdown formatting or code fences unless asked for code.";
        }
    }

    /**
     * Detects explicit trilingual commands to switch assistant modes.
     * Returns null for normal questions or long code snippets.
     */
    public static AssistantMode parseSwitchCommand(String normalized) {
        if (normalized == null) return null;
        String norm = normalized.trim();
        if (norm.isEmpty()) return null;

        // Guard against misclassifying pasted code or long questions as mode-switch commands
        if (norm.length() > 48 || norm.contains("```")) {
            return null;
        }

        if (CommandText.containsAnyPhrase(norm,
                "الوضع العادي", "وضع عادي", "مود عادي", "نمط عادي",
                "اخرج من الوضع", "اخرجي من الوضع", "خروج من الوضع",
                "الغاء الوضع", "الغي الوضع", "ايقاف الوضع", "ارجع للوضع العادي", "عد للوضع العادي",
                "normal mode", "default mode", "exit mode", "leave mode", "quit mode", "reset mode",
                "通常モード", "ノーマルモード", "モード終了", "モードを終了", "通常に戻す")) {
            return NORMAL;
        }

        if (CommandText.containsAnyPhrase(norm,
                "وضع الشرح", "مود الشرح", "نمط الشرح", "فعل وضع الشرح", "فعلي وضع الشرح",
                "explain mode", "explanation mode", "study explain mode",
                "解説モード", "説明モード")) {
            return EXPLAIN;
        }

        if (CommandText.containsAnyPhrase(norm,
                "وضع التلخيص", "مود التلخيص", "نمط التلخيص", "فعل وضع التلخيص", "فعلي وضع التلخيص",
                "summarize mode", "summary mode", "summarizer mode",
                "要約モード", "まとめモード")) {
            return SUMMARIZE;
        }

        if (CommandText.containsAnyPhrase(norm,
                "وضع الاختبار", "مود الاختبار", "نمط الاختبار", "وضع الكويز", "مود الكويز",
                "فعل وضع الاختبار", "فعلي وضع الاختبار",
                "quiz mode", "test mode", "practice quiz mode",
                "クイズモード", "テストモード", "問題モード")) {
            return QUIZ;
        }

        if (CommandText.containsAnyPhrase(norm,
                "وضع البرمجه", "وضع البرمجة", "مود البرمجه", "نمط البرمجه",
                "وضع مراجعه الكود", "وضع الكود", "مود الكود",
                "code review mode", "coding mode", "code mode", "review code mode",
                "コードレビューモード", "プログラミングモード", "コーディングモード")) {
            return CODE_REVIEW;
        }

        // Allow short direct phrase "مراجعة الكود" / "code review" / "コードレビュー" as a switch command
        if (norm.length() <= 24 && CommandText.containsAnyPhrase(norm,
                "مراجعه الكود", "مراجعة الكود", "code review", "コードレビュー")) {
            return CODE_REVIEW;
        }

        if (CommandText.containsAnyPhrase(norm,
                "وضع الترجمه", "وضع الترجمة", "مود الترجمه", "نمط الترجمه",
                "وضع المترجم", "مترجم فوري", "المترجم الفوري",
                "فعل وضع الترجمه", "فعلي وضع الترجمه", "شغل وضع الترجمه",
                "translate mode", "translation mode", "translator mode", "live translator",
                "翻訳モード", "通訳モード", "リアルタイム翻訳")) {
            return TRANSLATE;
        }

        if (CommandText.containsAnyPhrase(norm,
                "وضع المطور الذاتي", "وضع المطور", "مود المطور", "نمط المطور",
                "وضع التطوير الذاتي", "وضع تطوير التطبيق", "وضع الافكار",
                "self dev mode", "self developer mode", "selfdev mode", "developer mode", "idea mode",
                "自己開発モード", "開発モード", "アイデアモード")) {
            return SELF_DEV;
        }

        return null;
    }
}
