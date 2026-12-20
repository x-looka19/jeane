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
        if (normalizedCommand == null) return false;
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty()) return false;

        if (trimmed.equals("اعدادات") || trimmed.equals("الاعدادات")
                || trimmed.equals("settings") || trimmed.equals("setting")
                || trimmed.equals("設定") || trimmed.equals("せってい")) {
            return true;
        }

        if (CommandText.containsAnyPhrase(normalizedCommand,
                "افتح الاعدادات", "افتح اعدادات", "اذهب للاعدادات", "اذهب الي الاعدادات",
                "اذهب الى الاعدادات", "ادخل الاعدادات", "عرض الاعدادات",
                "open settings", "open the settings", "go to settings",
                "show settings", "device settings", "system settings",
                "設定を開いて", "設定を開く", "せっていをひらいて")) {
            return trimmed.split("\\s+").length <= 5;
        }

        return false;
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
