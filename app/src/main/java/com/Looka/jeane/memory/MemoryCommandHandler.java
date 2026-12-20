package com.Looka.jeane.memory;

import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import java.util.List;
import java.util.Locale;

/**
 * Parses and executes local memory commands in Arabic, English, and Japanese:
 * learn custom aliases, remember facts/preferences, recall memory, and forget/delete.
 * Pure Java, zero lambdas.
 */
public final class MemoryCommandHandler {

    private MemoryCommandHandler() {}

    public static final class MemoryResult {
        public final String reply;
        public final boolean memoryChanged;
        public final boolean openManager;

        MemoryResult(String reply, boolean memoryChanged) {
            this(reply, memoryChanged, false);
        }

        MemoryResult(String reply, boolean memoryChanged, boolean openManager) {
            this.reply = reply;
            this.memoryChanged = memoryChanged;
            this.openManager = openManager;
        }
    }

    public static MemoryResult handle(
        LocalMemoryStore store,
        String rawCommand,
        String normalizedCommand,
        AppLanguage lang
    ) {
        if (store == null || rawCommand == null) return null;
        String raw = rawCommand.trim();
        String norm = normalizedCommand != null ? normalizedCommand.trim() : CommandText.normalize(raw).trim();

        // 1. Wipe all memory
        if (isForgetAllCommand(norm)) {
            store.clearAll();
            if (lang == AppLanguage.ENGLISH) {
                return new MemoryResult("Done. I have cleared all saved memories and custom commands.", true);
            }
            if (lang == AppLanguage.JAPANESE) {
                return new MemoryResult("保存されていた記憶とカスタムコマンドをすべて削除しました。", true);
            }
            return new MemoryResult("تم مسح جميع الذكريات والأوامر المخصصة من ذاكرتي المحلية.", true);
        }

        // 2. Forget specific fact or command
        String forgetQuery = extractForgetTarget(raw, norm);
        if (forgetQuery != null) {
            if (forgetQuery.isEmpty()) {
                if (lang == AppLanguage.ENGLISH) {
                    return new MemoryResult("Tell me what you want me to forget, or say \"forget everything\".", false);
                }
                if (lang == AppLanguage.JAPANESE) {
                    return new MemoryResult("何を忘れるか教えてください。「全部忘れて」で全削除できます。", false);
                }
                return new MemoryResult("أخبرني ماذا تريد أن أنسى، أو قل «انسَي كل شيء» لمسح الذاكرة كاملة.", false);
            }
            int removed = store.forgetMatching(forgetQuery);
            if (removed > 0) {
                if (lang == AppLanguage.ENGLISH) {
                    return new MemoryResult("Forgotten. I removed " + removed + " matching item(s) for \"" + forgetQuery + "\".", true);
                }
                if (lang == AppLanguage.JAPANESE) {
                    return new MemoryResult("「" + forgetQuery + "」に関連する" + removed + "件を忘れました。", true);
                }
                return new MemoryResult("حاضر، نسيت وحذفت " + removed + " عنصر مطابق لـ \"" + forgetQuery + "\".", true);
            }
            if (lang == AppLanguage.ENGLISH) {
                return new MemoryResult("I didn't find any saved memory matching \"" + forgetQuery + "\".", false);
            }
            if (lang == AppLanguage.JAPANESE) {
                return new MemoryResult("「" + forgetQuery + "」に一致する記憶は見つかりませんでした。", false);
            }
            return new MemoryResult("لم أجد في ذاكرتي ما يطابق \"" + forgetQuery + "\".", false);
        }

        // 3. Open Memory Manager dialog
        if (isOpenManagerCommand(norm)) {
            if (lang == AppLanguage.ENGLISH) {
                return new MemoryResult("Opening your local memory manager.", false, true);
            }
            if (lang == AppLanguage.JAPANESE) {
                return new MemoryResult("ローカルメモリ管理画面を開きます。", false, true);
            }
            return new MemoryResult("أفتح نافذة إدارة الذاكرة المحلية.", false, true);
        }

        // 4. Recall / show saved memory
        if (isRecallCommand(norm)) {
            return new MemoryResult(formatMemoryList(store, lang), false);
        }

        // 4. Learn custom command ("تعلمي أن X يعني Y" / "learn that X means Y" / "when I say X do Y")
        String[] learned = extractLearnAliasPair(raw);
        if (learned != null) {
            store.learnCommand(learned[0], learned[1]);
            if (lang == AppLanguage.ENGLISH) {
                return new MemoryResult("Learned! Whenever you say \"" + learned[0] + "\", I will run \"" + learned[1] + "\".", true);
            }
            if (lang == AppLanguage.JAPANESE) {
                return new MemoryResult("覚えました！「" + learned[0] + "」と言われたら「" + learned[1] + "」を実行します。", true);
            }
            return new MemoryResult("تعلّمت! عندما تقول «" + learned[0] + "» سأنفّذ «" + learned[1] + "».", true);
        }

        // 5. Remember explicit fact/preference ("تذكري أن ..." / "remember that ..." / "覚えて ...")
        String fact = extractExplicitFact(raw);
        if (fact != null && !fact.isEmpty()) {
            boolean added = store.saveFact(fact);
            if (lang == AppLanguage.ENGLISH) {
                return new MemoryResult(added ? ("Got it, I'll remember: " + fact) : ("I already remember: " + fact), added);
            }
            if (lang == AppLanguage.JAPANESE) {
                return new MemoryResult(added ? ("覚えました: " + fact) : ("それはもう覚えています: " + fact), added);
            }
            return new MemoryResult(added ? ("حسناً، سأتذكر دائماً: " + fact) : ("أتذكر ذلك بالفعل: " + fact), added);
        }

        return null;
    }

    /**
     * Silently extracts lightweight self-preferences if the user introduces them naturally
     * (e.g., "اسمي محمد" or "my name is Sara") while still letting AI reply naturally.
     */
    public static boolean captureImplicitPreference(LocalMemoryStore store, String rawCommand) {
        if (store == null || rawCommand == null) return false;
        String raw = rawCommand.trim();
        if (raw.length() < 4 || raw.length() > 70) return false;
        if (raw.contains("؟") || raw.contains("?")) return false;

        String lower = raw.toLowerCase(Locale.ROOT);
        if (raw.startsWith("اسمي ") || raw.startsWith("أنا اسمي ") || raw.startsWith("انا اسمي ")
                || raw.startsWith("مدينتي ") || raw.startsWith("لغتي المفضلة ")
                || raw.startsWith("أفضل ") || raw.startsWith("افضل ")
                || lower.startsWith("my name is ") || lower.startsWith("i live in ")
                || lower.startsWith("my city is ") || lower.startsWith("i prefer ")
                || raw.startsWith("私の名前は") || raw.startsWith("私は")) {
            return store.saveFact(raw.replaceAll("[.!。]+$", "").trim());
        }
        return false;
    }

    private static boolean isForgetAllCommand(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "انسي كل شي", "انسي كل شيء", "انس كل شي", "انس كل شيء",
            "امسح الذاكره", "امسحي الذاكره", "مسح الذاكره", "احذف الذاكره", "احذفي الذاكره",
            "احذف كل الذكريات", "احذفي كل الذكريات", "صفر الذاكره", "تصفير الذاكره",
            "forget everything", "forget all", "clear memory", "clear all memory",
            "delete all memory", "wipe memory", "reset memory",
            "全部忘れて", "すべて忘れて", "記憶を消して", "メモリをクリア");
    }

    private static String extractForgetTarget(String raw, String norm) {
        String[] arPrefixes = new String[]{
            "انسَي أن ", "انسي أن ", "انسَي ان ", "انسي ان ", "انس أن ", "انس ان ",
            "انسَي أمر ", "انسي أمر ", "انسَي امر ", "انسي امر ",
            "احذفي من الذاكرة ", "احذف من الذاكرة ", "احذفي أمر ", "احذف أمر ", "احذف امر ",
            "انسَي ", "انسي ", "انسَ ", "انس "
        };
        for (int i = 0; i < arPrefixes.length; i++) {
            String p = arPrefixes[i];
            if (raw.startsWith(p)) {
                String tail = raw.substring(p.length()).replaceAll("[؟?!.,،。]+$", "").trim();
                // Avoid hijacking "انس المحادثة" (handled by clear chat)
                String nt = CommandText.normalize(tail).trim();
                if (nt.equals("المحادثه") || nt.equals("الشات")) return null;
                return tail;
            }
        }

        String lower = raw.toLowerCase(Locale.ROOT);
        String[] enPrefixes = new String[]{
            "remove from memory ", "delete from memory ", "forget about ", "forget that ", "forget "
        };
        for (int i = 0; i < enPrefixes.length; i++) {
            String p = enPrefixes[i];
            if (lower.startsWith(p)) {
                String tail = raw.substring(p.length()).replaceAll("[?!.,]+$", "").trim();
                if (tail.equalsIgnoreCase("chat") || tail.equalsIgnoreCase("conversation")) return null;
                return tail;
            }
        }

        int jaIdx = raw.indexOf("を忘れて");
        if (jaIdx > 0) {
            return raw.substring(0, jaIdx).trim();
        }
        return null;
    }

    private static boolean isOpenManagerCommand(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "اداره الذاكره", "إدارة الذاكرة", "افتح الذاكره", "افتحي الذاكره",
            "فتح الذاكره", "تعديل الذاكره", "تنظيم الذاكره", "اعدادات الذاكره",
            "التحكم في الذاكره", "نافذه الذاكره", "مدير الذاكره",
            "manage memory", "open memory", "memory manager", "edit memory",
            "memory settings", "open my memory", "manage my memory",
            "メモリ管理", "メモリを開く", "記憶管理", "記憶を管理", "メモリ設定", "メモリ編集");
    }

    private static boolean isRecallCommand(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "ماذا تتذكرين", "ماذا تتذكر", "شو تتذكري", "وش تتذكرين", "ذاكرتي",
            "اعرض الذاكره", "اعرضي الذاكره", "ما في ذاكرتك", "اوامري المخصصه", "الاوامر المخصصه",
            "ما هي اوامري", "الاشياء التي تتذكرينها",
            "what do you remember", "show memory", "my memory", "list memories",
            "custom commands", "my custom commands", "show my commands",
            "何を覚えている", "記憶を見せて", "メモリを見せて", "カスタムコマンド");
    }

    private static String[] extractLearnAliasPair(String raw) {
        String clean = raw.replaceAll("[.!。]+$", "").trim();

        // Arabic: "تعلمي أن X يعني Y" / "عندما أقول X افعلي Y"
        String[] arStarts = new String[]{
            "تعلّمي أن ", "تعلمي أن ", "تعلّمي ان ", "تعلمي ان ", "تعلم أن ", "تعلم ان ",
            "احفظي أن ", "احفظ ان ", "إذا قلت ", "اذا قلت ", "عندما أقول ", "عندما اقول "
        };
        String[] arMids = new String[]{
            " يعني ", " تعني ", " معناه ", " معناها ", " افعلي ", " افعل ", " نفذي ", " نفذ ", " شغلي ", " افتحي ", " ="
        };
        for (int i = 0; i < arStarts.length; i++) {
            if (clean.startsWith(arStarts[i])) {
                String rest = clean.substring(arStarts[i].length()).trim();
                for (int j = 0; j < arMids.length; j++) {
                    int idx = rest.indexOf(arMids[j]);
                    if (idx > 0) {
                        String trig = stripQuotes(rest.substring(0, idx));
                        String act = stripQuotes(rest.substring(idx + arMids[j].length()));
                        if (!trig.isEmpty() && !act.isEmpty()) {
                            return new String[]{trig, act};
                        }
                    }
                }
            }
        }

        // English: "learn that X means Y" / "when I say X do Y"
        String lower = clean.toLowerCase(Locale.ROOT);
        String[] enStarts = new String[]{
            "learn that ", "when i say ", "whenever i say ", "if i say ", "map "
        };
        String[] enMids = new String[]{
            " means ", " do ", " run ", " execute ", " to ", " -> ", " = "
        };
        for (int i = 0; i < enStarts.length; i++) {
            if (lower.startsWith(enStarts[i])) {
                String rest = clean.substring(enStarts[i].length()).trim();
                String restLower = rest.toLowerCase(Locale.ROOT);
                for (int j = 0; j < enMids.length; j++) {
                    int idx = restLower.indexOf(enMids[j]);
                    if (idx > 0) {
                        String trig = stripQuotes(rest.substring(0, idx));
                        String act = stripQuotes(rest.substring(idx + enMids[j].length()));
                        if (!trig.isEmpty() && !act.isEmpty()) {
                            return new String[]{trig, act};
                        }
                    }
                }
            }
        }

        // Japanese: "XとはYという意味" / "Xと言ったらYして"
        int jaMeanIdx = clean.indexOf("とは");
        if (jaMeanIdx > 0) {
            int endIdx = clean.indexOf("という意味", jaMeanIdx + 2);
            if (endIdx > jaMeanIdx + 2) {
                String trig = stripQuotes(clean.substring(0, jaMeanIdx));
                String act = stripQuotes(clean.substring(jaMeanIdx + 2, endIdx));
                if (!trig.isEmpty() && !act.isEmpty()) {
                    return new String[]{trig, act};
                }
            }
        }
        int jaSayIdx = clean.indexOf("と言ったら");
        if (jaSayIdx > 0) {
            String trig = stripQuotes(clean.substring(0, jaSayIdx));
            String act = stripQuotes(clean.substring(jaSayIdx + 5).replaceAll("(?:を実行して|をして|して)$", ""));
            if (!trig.isEmpty() && !act.isEmpty()) {
                return new String[]{trig, act};
            }
        }

        return null;
    }

    private static String extractExplicitFact(String raw) {
        String clean = raw.replaceAll("[.!。]+$", "").trim();
        String[] arPrefixes = new String[]{
            "تذكري أن ", "تذكري ان ", "تذكر أن ", "تذكر ان ", "تذكري ", "تذكر ",
            "احفظي أن ", "احفظي ان ", "احفظ أن ", "احفظ ان ", "احفظي ", "سجلي أن ", "سجل أن ",
            "تعلّمي أن ", "تعلمي أن ", "تعلمي ان ", "تعلم ان "
        };
        for (int i = 0; i < arPrefixes.length; i++) {
            if (clean.startsWith(arPrefixes[i])) {
                return clean.substring(arPrefixes[i].length()).trim();
            }
        }

        String lower = clean.toLowerCase(Locale.ROOT);
        String[] enPrefixes = new String[]{
            "remember that ", "remember ", "save that ", "note that ", "learn that "
        };
        for (int i = 0; i < enPrefixes.length; i++) {
            if (lower.startsWith(enPrefixes[i])) {
                return clean.substring(enPrefixes[i].length()).trim();
            }
        }

        int jaEnd = clean.indexOf("を覚えて");
        if (jaEnd > 0) {
            return clean.substring(0, jaEnd).trim();
        }
        int jaEnd2 = clean.indexOf("と覚えて");
        if (jaEnd2 > 0) {
            return clean.substring(0, jaEnd2).trim();
        }
        return null;
    }

    private static String formatMemoryList(LocalMemoryStore store, AppLanguage lang) {
        List<String> facts = store.getFacts();
        List<LocalMemoryStore.CustomCommand> aliases = store.getAliases();

        if (facts.isEmpty() && aliases.isEmpty()) {
            if (lang == AppLanguage.ENGLISH) {
                return "My local memory is empty right now. Teach me with \"remember that...\" or \"learn that X means Y\".";
            }
            if (lang == AppLanguage.JAPANESE) {
                return "ローカルメモリはまだ空です。「〜を覚えて」や「XとはYという意味」で教えられます。";
            }
            return "ذاكرتي المحلية فارغة حالياً. يمكنك تعليمي بقول «تذكري أن ...» أو «تعلّمي أن كذا يعني كذا».";
        }

        StringBuilder sb = new StringBuilder();
        if (!facts.isEmpty()) {
            if (lang == AppLanguage.ENGLISH) sb.append("Saved facts:\n");
            else if (lang == AppLanguage.JAPANESE) sb.append("覚えていること:\n");
            else sb.append("تفضيلات وحقائق محفوظة:\n");

            for (int i = 0; i < facts.size(); i++) {
                sb.append("• ").append(facts.get(i)).append('\n');
            }
        }

        if (!aliases.isEmpty()) {
            if (sb.length() > 0) sb.append('\n');
            if (lang == AppLanguage.ENGLISH) sb.append("Custom commands:\n");
            else if (lang == AppLanguage.JAPANESE) sb.append("カスタムコマンド:\n");
            else sb.append("أوامر مخصصة تعلّمتها:\n");

            for (int i = 0; i < aliases.size(); i++) {
                LocalMemoryStore.CustomCommand c = aliases.get(i);
                sb.append("• ").append(c.trigger).append(" ← ").append(c.targetAction).append('\n');
            }
        }

        if (lang == AppLanguage.ENGLISH) {
            sb.append("\nSay \"forget ...\" to delete one item or \"forget everything\" to clear all.");
        } else if (lang == AppLanguage.JAPANESE) {
            sb.append("\n「〜を忘れて」で個別削除、「全部忘れて」で全削除できます。");
        } else {
            sb.append("\nقل «انسَي ...» لحذف عنصر أو «انسَي كل شيء» لمسح الذاكرة.");
        }
        return sb.toString().trim();
    }

    private static String stripQuotes(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("^[\"«»“”'「『\\s]+|[\"«»“”'」』\\s]+$", "").trim();
    }
}
