package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;

public class SettingsSkill implements Skill {

    @Override
    public boolean canHandle(String normalizedCommand) {
        return CommandText.containsAny(
                normalizedCommand, "اعدادات", "الاعدادات", "settings")
            || CommandText.containsAnyPhrase(
                normalizedCommand, "設定", "せってい");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        boolean opened = IntentLauncher.launch(context, new Intent(Settings.ACTION_SETTINGS));
        if (language == AppLanguage.ENGLISH) {
            return opened ? "Opening Settings." : "Couldn't open Settings.";
        }
        if (language == AppLanguage.JAPANESE) {
            return opened ? "設定を開きます。" : "設定を開けませんでした。";
        }
        return opened ? "حاضر، أفتح الإعدادات." : "تعذر فتح الإعدادات.";
    }
}
