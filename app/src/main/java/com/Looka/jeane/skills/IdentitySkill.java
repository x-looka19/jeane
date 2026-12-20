package com.Looka.jeane.skills;

import android.content.Context;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.Skill;

public class IdentitySkill implements Skill {

    @Override
    public boolean canHandle(String normalizedCommand) {
        return CommandText.containsAny(
            normalizedCommand, "اسمك", "من انت", "who are you", "your name");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand) {
        return "أنا JEANNE، مساعدتك الصوتية.";
    }
}
