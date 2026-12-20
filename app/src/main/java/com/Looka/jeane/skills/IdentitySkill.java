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
            return "I am JEANNE, your voice assistant.";
        }
        if (language == AppLanguage.JAPANESE) {
            return "私はJEANNE、あなたの音声アシスタントです。";
        }
        return "أنا JEANNE، مساعدتك الصوتية.";
    }
}
