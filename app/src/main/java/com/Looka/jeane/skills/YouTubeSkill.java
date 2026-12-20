package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;

public class YouTubeSkill implements Skill {

    private static final String YOUTUBE_PACKAGE = "com.google.android.youtube";
    private static final String YOUTUBE_URL = "https://www.youtube.com";

    @Override
    public boolean canHandle(String normalizedCommand) {
        return CommandText.containsAny(
            normalizedCommand, "يوتيوب", "اليوتيوب", "youtube");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand) {
        Intent yt = context.getPackageManager()
            .getLaunchIntentForPackage(YOUTUBE_PACKAGE);

        if (yt != null && IntentLauncher.launch(context, yt)) {
            return "حاضر، أفتح يوتيوب.";
        } else if (IntentLauncher.launch(
                context, new Intent(Intent.ACTION_VIEW, Uri.parse(YOUTUBE_URL)))) {
            return "سأفتح يوتيوب في المتصفح.";
        } else {
            return "تعذر فتح يوتيوب.";
        }
    }
}
