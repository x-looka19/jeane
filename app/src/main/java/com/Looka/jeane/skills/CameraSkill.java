package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;

public class CameraSkill implements Skill {

    private static final String ACTION_IMAGE_CAPTURE = "android.media.action.IMAGE_CAPTURE";

    @Override
    public boolean canHandle(String normalizedCommand) {
        if (CommandText.containsAnyPhrase(normalizedCommand, "سناب", "snapchat", "انستا", "instagram")) {
            return false;
        }
        String trimmed = normalizedCommand.trim();
        if (trimmed.split("\\s+").length > 4) {
            return false;
        }
        return CommandText.containsAny(
                normalizedCommand, "كاميرا", "الكاميرا", "camera")
            || CommandText.containsAnyPhrase(
                normalizedCommand, "カメラ");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        boolean opened = IntentLauncher.launch(context, new Intent(ACTION_IMAGE_CAPTURE));
        if (language == AppLanguage.ENGLISH) {
            return opened ? "Opening the camera." : "Couldn't open the camera.";
        }
        if (language == AppLanguage.JAPANESE) {
            return opened ? "カメラを開きます。" : "カメラを開けませんでした。";
        }
        return opened ? "حاضر، أفتح الكاميرا." : "تعذر فتح الكاميرا.";
    }
}
