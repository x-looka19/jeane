package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;

public class CameraSkill implements Skill {

    private static final String ACTION_IMAGE_CAPTURE = "android.media.action.IMAGE_CAPTURE";

    @Override
    public boolean canHandle(String normalizedCommand) {
        return CommandText.containsAny(
            normalizedCommand, "كاميرا", "الكاميرا", "camera");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand) {
        return IntentLauncher.launch(context, new Intent(ACTION_IMAGE_CAPTURE))
            ? "حاضر، أفتح الكاميرا."
            : "تعذر فتح الكاميرا.";
    }
}
