package com.Looka.jeane.skills;

import android.content.Context;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;

public class IdentitySkill implements Skill {

    @Override
    public boolean canHandle(String normalizedCommand) {
        return CommandText.containsAny(
                normalizedCommand, "اسمك", "من انت", "who are you", "your name")
            || CommandText.containsAnyPhrase(
                normalizedCommand, "名前", "あなたは誰", "誰ですか", "君は誰");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        if (language == AppLanguage.ENGLISH) {
            return "I'm JEANNE, your personal assistant — calm, helpful, and always here for tasks, study, or a quick chat.";
        }
        if (language == AppLanguage.JAPANESE) {
            return "私はJEANNE。日々のタスクから勉強、ちょっとした会話までそばで支えるパーソナルアシスタントだよ。";
        }
        return "أنا JEANNE، مساعدتك الشخصية — هادئة، ذكية، وموجودة دائماً لمساعدتك في المهام أو الدراسة أو الحديث.";
    }
}
