package com.Looka.jeane.skills;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.Window;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;
import com.Looka.jeane.memory.QuickNotesStore;
import java.util.List;

/**
 * Smart clipboard reader/actions (translate or summarize via AiGateway) and
 * local timestamped quick notes backed by {@link QuickNotesStore}.
 * Always treated as sensitive while the device is locked.
 * Pure Java, zero lambdas, zero Firebase imports.
 */
public class ClipboardNoteSkill implements Skill {

    public interface OnClearNotesResultListener {
        void onResult(String statusMessage);
    }

    private static final int ACTION_NONE = 0;
    private static final int ACTION_CLIPBOARD_READ = 1;
    private static final int ACTION_CLIPBOARD_TRANSLATE = 2;
    private static final int ACTION_CLIPBOARD_SUMMARIZE = 3;
    private static final int ACTION_NOTE_SAVE = 4;
    private static final int ACTION_NOTES_SHOW = 5;
    private static final int ACTION_NOTES_CLEAR = 6;

    private static final int MAX_CLIPBOARD_CHARS_FOR_AI = 3500;
    private static final int MAX_CLIPBOARD_CHARS_FOR_SPEECH = 420;
    private static final int MAX_NOTES_SHOWN = 6;

    private static final String[] CLIP_READ_PHRASES = new String[]{
        "اقرئي الحافظه", "اقرا الحافظه", "اقراي الحافظه", "اقرئ الحافظه",
        "ما نسخته", "ماذا نسخت", "ايش نسخت", "وش نسخت", "محتوي الحافظه",
        "اعرضي الحافظه", "اعرض الحافظه", "عرض الحافظه", "افتح الحافظه",
        "read clipboard", "read my clipboard", "what did i copy",
        "whats in my clipboard", "what is in my clipboard",
        "show clipboard", "show my clipboard", "check clipboard", "clipboard content",
        "クリップボードを読んで", "クリップボードを確認", "クリップボードを表示",
        "コピーした内容", "コピーしたもの"
    };

    private static final String[] CLIP_READ_EXACT = new String[]{
        "الحافظه", "clipboard", "クリップボード"
    };

    private static final String[] CLIP_TRANSLATE_PHRASES = new String[]{
        "ترجمي الحافظه", "ترجم الحافظه", "ترجمي ما نسخته", "ترجم ما نسخته",
        "ترجمي المنسوخ", "ترجم المنسوخ", "ترجمه الحافظه",
        "translate clipboard", "translate my clipboard", "translate what i copied",
        "translate copied text", "translate the clipboard",
        "クリップボードを翻訳", "コピーした内容を翻訳", "コピーを翻訳"
    };

    private static final String[] CLIP_SUMMARIZE_PHRASES = new String[]{
        "لخصي الحافظه", "لخص الحافظه", "لخصي ما نسخته", "لخص ما نسخته",
        "لخصي المنسوخ", "لخص المنسوخ", "تلخيص الحافظه",
        "summarize clipboard", "summarize my clipboard", "summarize what i copied",
        "summarize copied text", "summarize the clipboard", "summary of clipboard",
        "クリップボードを要約", "コピーした内容を要約", "コピーを要約"
    };

    private static final String[] NOTE_SAVE_AR_PREFIXES = new String[]{
        "سجلي لي ملاحظه", "سجل لي ملاحظه", "احفظي لي ملاحظه", "احفظ لي ملاحظه",
        "سجلي ملاحظه", "سجل ملاحظه", "احفظي ملاحظه", "احفظ ملاحظه",
        "اكتبي ملاحظه", "اكتب ملاحظه", "اضف ملاحظه", "اضيفي ملاحظه",
        "دوني ملاحظه", "دون ملاحظه", "ملاحظه جديده", "ملاحظه"
    };

    private static final String[] NOTE_SAVE_EN_PREFIXES = new String[]{
        "take a quick note", "take a note", "save a quick note", "save a note",
        "save note", "add a note", "add note", "write a note", "write note",
        "new note", "quick note", "note"
    };

    private static final String[] NOTE_SAVE_JA_PREFIXES = new String[]{
        "メモして", "メモを保存して", "メモを保存", "メモを追加して", "メモを追加",
        "ノートに保存して", "ノートに保存", "メモ"
    };

    private static final String[] NOTES_SHOW_PHRASES = new String[]{
        "اعرضي ملاحظاتي", "اعرض ملاحظاتي", "عرض ملاحظاتي", "عرض الملاحظات",
        "اعرضي الملاحظات", "اعرض الملاحظات", "ما هي ملاحظاتي", "وش ملاحظاتي",
        "اقرئي ملاحظاتي", "اقرا ملاحظاتي", "قائمه الملاحظات", "ملاحظاتي المحفوظه",
        "show my notes", "show notes", "list my notes", "list notes",
        "read my notes", "read notes", "view my notes", "view notes",
        "メモを表示", "メモを見せて", "メモ一覧", "ノートを表示", "メモを読んで", "メモ確認"
    };

    private static final String[] NOTES_SHOW_EXACT = new String[]{
        "ملاحظاتي", "my notes", "notes", "メモ一覧"
    };

    private static final String[] NOTES_CLEAR_PHRASES = new String[]{
        "امسحي الملاحظات", "امسح الملاحظات", "امسحي كل الملاحظات", "امسح كل الملاحظات",
        "امسحي جميع الملاحظات", "امسح جميع الملاحظات", "امسحي ملاحظاتي", "امسح ملاحظاتي",
        "احذفي الملاحظات", "احذف الملاحظات", "احذفي كل الملاحظات", "احذف كل الملاحظات",
        "احذفي جميع الملاحظات", "احذف جميع الملاحظات", "احذفي ملاحظاتي", "احذف ملاحظاتي",
        "مسح الملاحظات", "حذف الملاحظات", "مسح كل الملاحظات", "مسح جميع الملاحظات",
        "clear notes", "clear my notes", "clear all notes",
        "delete all notes", "delete my notes", "delete notes", "remove all notes",
        "メモを削除", "メモを消して", "メモを全削除", "メモをクリア", "すべてのメモを削除"
    };

    private static final String[] EXPLANATORY_STARTS = new String[]{
        "ما هو ", "ما هي ", "ماهو ", "ماهي ", "لماذا ", "اشرح ", "عرف ", "كيف ",
        "what is ", "why is ", "why does ", "explain ", "how does ", "how do "
    };

    private QuickNotesStore notesStore;
    private String pendingAiPrompt = null;
    private boolean pendingClearNotesConfirm = false;

    public void attachNotesStore(QuickNotesStore store) {
        this.notesStore = store;
    }

    public String consumePendingAiPrompt() {
        String p = pendingAiPrompt;
        pendingAiPrompt = null;
        return p;
    }

    public boolean consumePendingClearNotesConfirm() {
        boolean pending = pendingClearNotesConfirm;
        pendingClearNotesConfirm = false;
        return pending;
    }

    @Override
    public boolean canHandle(String normalizedCommand) {
        return detectAction(null, normalizedCommand) != ACTION_NONE;
    }

    public boolean canHandleRaw(String rawCommand, String normalizedCommand) {
        return detectAction(rawCommand, normalizedCommand) != ACTION_NONE;
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        pendingAiPrompt = null;
        pendingClearNotesConfirm = false;

        int action = detectAction(rawCommand, normalizedCommand);
        switch (action) {
            case ACTION_CLIPBOARD_READ:
                return readClipboard(context, language);
            case ACTION_CLIPBOARD_TRANSLATE:
                return prepareClipboardAiAction(context, true, language);
            case ACTION_CLIPBOARD_SUMMARIZE:
                return prepareClipboardAiAction(context, false, language);
            case ACTION_NOTE_SAVE:
                return saveQuickNote(context, rawCommand, normalizedCommand, language);
            case ACTION_NOTES_SHOW:
                return showQuickNotes(context, language);
            case ACTION_NOTES_CLEAR:
                return prepareClearNotes(context, language);
            default:
                return "";
        }
    }

    private QuickNotesStore getStore(Context context) {
        if (notesStore == null && context != null) {
            notesStore = new QuickNotesStore(context);
        }
        return notesStore;
    }

    private int detectAction(String rawCommand, String normalizedCommand) {
        if (normalizedCommand == null) return ACTION_NONE;
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty()) return ACTION_NONE;

        if (startsWithExplanatory(trimmed)) {
            return ACTION_NONE;
        }

        // Check clipboard AI actions before generic read
        if (CommandText.containsAnyPhrase(normalizedCommand, CLIP_TRANSLATE_PHRASES)) {
            return ACTION_CLIPBOARD_TRANSLATE;
        }
        if (CommandText.containsAnyPhrase(normalizedCommand, CLIP_SUMMARIZE_PHRASES)) {
            return ACTION_CLIPBOARD_SUMMARIZE;
        }
        if (isExactAny(trimmed, CLIP_READ_EXACT)
                || (trimmed.split("\\s+").length <= 6
                    && CommandText.containsAnyPhrase(normalizedCommand, CLIP_READ_PHRASES))) {
            return ACTION_CLIPBOARD_READ;
        }

        // Check clear notes before save/show
        if (trimmed.split("\\s+").length <= 6
                && CommandText.containsAnyPhrase(normalizedCommand, NOTES_CLEAR_PHRASES)) {
            return ACTION_NOTES_CLEAR;
        }

        // Check show notes
        if (isExactAny(trimmed, NOTES_SHOW_EXACT)
                || (trimmed.split("\\s+").length <= 6
                    && CommandText.containsAnyPhrase(normalizedCommand, NOTES_SHOW_PHRASES))) {
            return ACTION_NOTES_SHOW;
        }

        // Check save note
        if (extractNoteBody(rawCommand, trimmed) != null) {
            return ACTION_NOTE_SAVE;
        }

        return ACTION_NONE;
    }

    private boolean startsWithExplanatory(String trimmed) {
        for (int i = 0; i < EXPLANATORY_STARTS.length; i++) {
            String p = CommandText.normalize(EXPLANATORY_STARTS[i]).trim() + " ";
            if (trimmed.startsWith(p)) {
                return true;
            }
        }
        return trimmed.contains("とは") || trimmed.contains("を説明");
    }

    private boolean isExactAny(String trimmed, String[] values) {
        for (int i = 0; i < values.length; i++) {
            if (trimmed.equals(CommandText.normalize(values[i]).trim())) {
                return true;
            }
        }
        return false;
    }

    private String readClipboardText(Context context) {
        if (context == null) return "";
        try {
            ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return "";
            ClipData clip = cm.getPrimaryClip();
            if (clip == null || clip.getItemCount() == 0) return "";
            ClipData.Item item = clip.getItemAt(0);
            if (item == null) return "";
            CharSequence seq = item.coerceToText(context);
            return seq != null ? seq.toString().trim() : "";
        } catch (RuntimeException ignored) {
            return "";
        }
    }

    private String readClipboard(Context context, AppLanguage language) {
        String copied = readClipboardText(context);
        if (copied.isEmpty()) {
            return emptyClipboardMessage(language);
        }
        String display = copied;
        if (display.length() > MAX_CLIPBOARD_CHARS_FOR_SPEECH) {
            display = display.substring(0, MAX_CLIPBOARD_CHARS_FOR_SPEECH).trim() + "...";
        }
        if (language == AppLanguage.ENGLISH) {
            return "Your clipboard contains: " + display;
        }
        if (language == AppLanguage.JAPANESE) {
            return "クリップボードの内容: " + display;
        }
        return "المحتوى المنسوخ في الحافظة هو: " + display;
    }

    private String prepareClipboardAiAction(Context context, boolean translate, AppLanguage language) {
        String copied = readClipboardText(context);
        if (copied.isEmpty()) {
            return emptyClipboardMessage(language);
        }
        String payload = copied.length() > MAX_CLIPBOARD_CHARS_FOR_AI
            ? copied.substring(0, MAX_CLIPBOARD_CHARS_FOR_AI)
            : copied;

        if (translate) {
            pendingAiPrompt =
                "Translate the following clipboard text naturally and accurately. "
                + "If it is Arabic, translate it to English. If it is English or Japanese, translate it to Arabic. "
                + "Output only the clean translation suitable for spoken TTS:\n\n" + payload;
            return staticText(language,
                "جاري ترجمة نص الحافظة...",
                "Translating your clipboard text...",
                "クリップボードの内容を翻訳しています...");
        }

        pendingAiPrompt =
            "Summarize the following clipboard text clearly in 2 to 4 concise bullet points "
            + "and one short takeaway sentence, replying in " + language.getDisplayName() + ":\n\n" + payload;
        return staticText(language,
            "جاري تلخيص نص الحافظة...",
            "Summarizing your clipboard text...",
            "クリップボードの内容を要約しています...");
    }

    private String emptyClipboardMessage(AppLanguage language) {
        return staticText(language,
            "الحافظة فارغة حالياً.",
            "Your clipboard is currently empty.",
            "クリップボードは現在空です。");
    }

    private String saveQuickNote(
        Context context,
        String rawCommand,
        String normalizedCommand,
        AppLanguage language
    ) {
        String body = extractNoteBody(rawCommand, normalizedCommand != null ? normalizedCommand.trim() : "");
        if (body == null || body.isEmpty()) {
            return staticText(language,
                "اذكر نص الملاحظة بعد عبارة «سجّلي ملاحظة:».",
                "Say the note text after \"take a note:\".",
                "「メモして:」の後に内容を入力してください。");
        }
        QuickNotesStore store = getStore(context);
        if (store == null) {
            return staticText(language,
                "تعذر حفظ الملاحظة حالياً.",
                "Couldn't save the note right now.",
                "メモを保存できませんでした。");
        }
        int status = store.addNote(body);
        if (status == QuickNotesStore.STATUS_FULL) {
            return staticText(language,
                "وصلت الملاحظات السريعة للحد الأقصى (" + QuickNotesStore.MAX_NOTES + "). امسح بعض الملاحظات أولاً.",
                "Quick notes reached the limit (" + QuickNotesStore.MAX_NOTES + "). Please clear notes first.",
                "クイックメモが上限（" + QuickNotesStore.MAX_NOTES + "件）に達しています。先に整理してください。");
        }
        if (status == QuickNotesStore.STATUS_EMPTY) {
            return staticText(language,
                "لا يمكن حفظ ملاحظة فارغة.",
                "Cannot save an empty note.",
                "空のメモは保存できません。");
        }
        if (language == AppLanguage.ENGLISH) {
            return "Note saved (" + store.getCount() + "/" + QuickNotesStore.MAX_NOTES + "): " + body;
        }
        if (language == AppLanguage.JAPANESE) {
            return "メモを保存しました（" + store.getCount() + "/" + QuickNotesStore.MAX_NOTES + "件）: " + body;
        }
        return "تم حفظ الملاحظة (" + store.getCount() + "/" + QuickNotesStore.MAX_NOTES + "): " + body;
    }

    private String showQuickNotes(Context context, AppLanguage language) {
        QuickNotesStore store = getStore(context);
        if (store == null) {
            return staticText(language,
                "تعذر قراءة الملاحظات حالياً.",
                "Couldn't read notes right now.",
                "メモを読み込めませんでした。");
        }
        List<QuickNotesStore.QuickNote> list = store.getNotes();
        if (list.isEmpty()) {
            return staticText(language,
                "لا توجد ملاحظات سريعة محفوظة حالياً.",
                "You don't have any saved quick notes yet.",
                "保存されているメモはまだありません。");
        }

        int showCount = Math.min(MAX_NOTES_SHOWN, list.size());
        StringBuilder sb = new StringBuilder();
        if (language == AppLanguage.ENGLISH) {
            sb.append("You have ").append(list.size()).append(" quick note(s).");
        } else if (language == AppLanguage.JAPANESE) {
            sb.append("保存されたメモは").append(list.size()).append("件です。");
        } else {
            sb.append("لديك ").append(list.size()).append(" ملاحظة سريعة:");
        }
        for (int i = 0; i < showCount; i++) {
            QuickNotesStore.QuickNote n = list.get(i);
            String when = QuickNotesStore.formatTimestamp(n.timestampMs, language);
            sb.append("\n").append(i + 1).append(". ").append(n.text);
            if (!when.isEmpty()) {
                sb.append(" (").append(when).append(")");
            }
        }
        if (list.size() > showCount) {
            int more = list.size() - showCount;
            if (language == AppLanguage.ENGLISH) {
                sb.append("\nAnd ").append(more).append(" more.");
            } else if (language == AppLanguage.JAPANESE) {
                sb.append("\nほか").append(more).append("件。");
            } else {
                sb.append("\nو ").append(more).append(" ملاحظة أخرى.");
            }
        }
        return sb.toString();
    }

    private String prepareClearNotes(Context context, AppLanguage language) {
        QuickNotesStore store = getStore(context);
        if (store == null || store.getCount() == 0) {
            return staticText(language,
                "لا توجد ملاحظات لمسحها.",
                "There are no notes to clear.",
                "削除するメモはありません。");
        }
        pendingClearNotesConfirm = true;
        return staticText(language,
            "هل تريد تأكيد مسح جميع الملاحظات السريعة (" + store.getCount() + ")؟",
            "Please confirm clearing all " + store.getCount() + " quick notes.",
            store.getCount() + "件のメモをすべて削除してよろしいですか？");
    }

    public static void showClearNotesConfirmDialog(
        final Activity activity,
        final QuickNotesStore store,
        final AppLanguage uiLang,
        final OnClearNotesResultListener listener
    ) {
        if (activity == null || store == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        final AppLanguage lang = uiLang != null ? uiLang : AppLanguage.ARABIC;
        final int count = store.getCount();
        String title = staticText(lang,
            "تأكيد مسح الملاحظات",
            "Confirm Clear Notes",
            "メモ全削除の確認");
        String msg = staticText(lang,
            "سيتم حذف جميع الملاحظات السريعة (" + count + "). لا يمكن التراجع عن ذلك.",
            "This will delete all " + count + " quick note(s). This cannot be undone.",
            count + "件のメモをすべて削除します。元に戻せません。");
        String confirm = staticText(lang, "مسح الكل", "Clear All", "すべて削除");
        String cancel = staticText(lang, "إلغاء", "Cancel", "キャンセル");

        final AlertDialog dialog = new AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton(confirm, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    store.clearAll();
                    if (listener != null) {
                        listener.onResult(staticText(lang,
                            "تم مسح جميع الملاحظات السريعة.",
                            "All quick notes have been cleared.",
                            "すべてのメモを削除しました。"));
                    }
                }
            })
            .setNegativeButton(cancel, null)
            .create();

        final int dir = (lang == AppLanguage.ARABIC)
            ? View.LAYOUT_DIRECTION_RTL
            : View.LAYOUT_DIRECTION_LTR;
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                Window window = dialog.getWindow();
                if (window != null && window.getDecorView() != null) {
                    window.getDecorView().setLayoutDirection(dir);
                }
            }
        });
        dialog.show();
    }

    private String extractNoteBody(String rawCommand, String normTrimmed) {
        String safeRaw = rawCommand != null ? rawCommand.trim() : "";

        // Raw-first check for colon syntax ("سجلي ملاحظة: ...", "take a note: ...", "メモして: ...")
        int colonIdx = safeRaw.indexOf(':');
        if (colonIdx < 0) colonIdx = safeRaw.indexOf('：');
        if (colonIdx > 0 && colonIdx < 28) {
            String headNorm = CommandText.normalize(safeRaw.substring(0, colonIdx)).trim();
            if (isNoteSaveHeader(headNorm)) {
                String body = safeRaw.substring(colonIdx + 1).trim();
                return body.isEmpty() ? null : body;
            }
        }

        for (int i = 0; i < NOTE_SAVE_AR_PREFIXES.length; i++) {
            String p = CommandText.normalize(NOTE_SAVE_AR_PREFIXES[i]).trim();
            if (p.equals("ملاحظه")) continue; // bare word without colon can be conversational
            if (normTrimmed.startsWith(p + " ")) {
                return extractTailFromRawOrNorm(safeRaw, normTrimmed, p);
            }
        }
        for (int i = 0; i < NOTE_SAVE_EN_PREFIXES.length; i++) {
            String p = NOTE_SAVE_EN_PREFIXES[i];
            if (p.equals("note")) continue; // bare "note" without colon can be conversational
            if (normTrimmed.startsWith(p + " ")) {
                return extractTailFromRawOrNorm(safeRaw, normTrimmed, p);
            }
        }
        for (int i = 0; i < NOTE_SAVE_JA_PREFIXES.length; i++) {
            String p = NOTE_SAVE_JA_PREFIXES[i];
            if (p.equals("メモ")) continue;
            if (!safeRaw.isEmpty() && safeRaw.startsWith(p)) {
                String tail = safeRaw.substring(p.length()).replaceFirst("^[:：\\s、]+", "").trim();
                if (!tail.isEmpty()) return tail;
            }
            if (normTrimmed.startsWith(p + " ")) {
                String tail = normTrimmed.substring(p.length()).trim();
                if (!tail.isEmpty()) return tail;
            }
        }
        return null;
    }

    private boolean isNoteSaveHeader(String headNorm) {
        if (isExactAny(headNorm, NOTE_SAVE_AR_PREFIXES)) return true;
        if (isExactAny(headNorm, NOTE_SAVE_EN_PREFIXES)) return true;
        return isExactAny(headNorm, NOTE_SAVE_JA_PREFIXES);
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
                String res = sb.toString().replaceFirst("^[:：\\s]+", "").trim();
                if (!res.isEmpty()) return res;
            }
        }
        String tail = normTrimmed.substring(prefixNorm.length()).trim();
        return tail.isEmpty() ? null : tail;
    }

    private static String staticText(AppLanguage language, String ar, String en, String ja) {
        if (language == AppLanguage.ENGLISH) return en;
        if (language == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
