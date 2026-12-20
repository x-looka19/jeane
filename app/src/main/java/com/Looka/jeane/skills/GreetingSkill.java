package com.Looka.jeane.skills;

import android.content.Context;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;

public class GreetingSkill implements Skill {

    @Override
    public boolean canHandle(String normalizedCommand) {
        return CommandText.containsAny(
                normalizedCommand,
                "مرحبا", "السلام عليكم", "سلام",
                "اهلا", "هاي", "hello", "hi", "hey")
            || CommandText.containsAnyPhrase(
                normalizedCommand,
                "こんにちは", "こんばんは", "おはよう", "やあ", "はじめまして");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        if (language == AppLanguage.ENGLISH) {
            return "Hello Looka! How can I help you?";
        }
        if (language == AppLanguage.JAPANESE) {
            return "こんにちはLooka！何かお手伝いできますか？";
        }
        return "مرحباً Looka! كيف أستطيع مساعدتك؟";
    }
}
