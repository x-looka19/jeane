package com.Looka.jeane.skills;

import android.content.Context;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;

public class GreetingSkill implements Skill {

    @Override
    public boolean canHandle(String normalizedCommand) {
        if (normalizedCommand == null) return false;
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty()) return false;

        if (trimmed.equals("こんにちは") || trimmed.equals("こんばんは")
                || trimmed.equals("おはよう") || trimmed.equals("おはようございます")
                || trimmed.equals("やあ") || trimmed.equals("はじめまして")
                || trimmed.equals("おはようジャンヌ") || trimmed.equals("こんにちはジャンヌ")
                || trimmed.equals("こんばんはジャンヌ")) {
            return true;
        }

        String[] words = trimmed.split("\\s+");
        if (words.length > 3) {
            return false;
        }

        if (trimmed.equals("السلام عليكم") || trimmed.equals("سلام عليكم")
                || trimmed.equals("السلام عليكم ورحمه الله")
                || trimmed.equals("مرحبا") || trimmed.equals("سلام")
                || trimmed.equals("اهلا") || trimmed.equals("اهلا بك")
                || trimmed.equals("اهلا جين") || trimmed.equals("مرحبا جين")
                || trimmed.equals("هاي") || trimmed.equals("هاي جين")
                || trimmed.equals("hello") || trimmed.equals("hi") || trimmed.equals("hey")
                || trimmed.equals("hello jeanne") || trimmed.equals("hi jeanne")
                || trimmed.equals("hey jeanne") || trimmed.equals("hey there")
                || trimmed.equals("hi there") || trimmed.equals("hello there")) {
            return true;
        }
        return false;
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        if (language == AppLanguage.ENGLISH) {
            return "Hey Looka! Good to hear you — what can I help with today?";
        }
        if (language == AppLanguage.JAPANESE) {
            return "やあLooka！お疲れさま。今日は何を手伝おうか？";
        }
        return "أهلاً Looka! يومك سعيد، كيف أقدر أساعدك اليوم؟";
    }
}
