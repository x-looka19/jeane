package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;

public class SettingsSkill implements Skill {

    @Override
    public boolean canHandle(String normalizedCommand) {
        return CommandText.containsAny(
            normalizedCommand, "اعدادات", "الاعدادات", "settings");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand) {
        return IntentLauncher.launch(context, new Intent(Settings.ACTION_SETTINGS))
            ? "حاضر، أفتح الإعدادات."
            : "تعذر فتح الإعدادات.";
    }
}
