package com.Looka.jeane.skills;

import android.content.Context;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;

public class GreetingSkill implements Skill {

    @Override
    public boolean canHandle(String normalizedCommand) {
        return CommandText.containsAny(
            normalizedCommand,
            "مرحبا", "السلام عليكم", "سلام",
            "اهلا", "هاي", "hello", "hi", "hey");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand) {
        return "مرحباً Looka! كيف أستطيع مساعدتك؟";
    }
}
