package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;

public class YouTubeSkill implements Skill {

    private static final String YOUTUBE_PACKAGE = "com.google.android.youtube";
    private static final String YOUTUBE_URL = "https://www.youtube.com";

    @Override
    public boolean canHandle(String normalizedCommand) {
        if (CommandText.containsAnyPhrase(normalizedCommand,
                "يوتيوب ميوزك", "youtube music", "yt music")) {
            return false;
        }
        String trimmed = normalizedCommand.trim();
        if (trimmed.split("\\s+").length > 4) {
            return false;
        }
        return CommandText.containsAny(
                normalizedCommand, "يوتيوب", "اليوتيوب", "youtube")
            || CommandText.containsAnyPhrase(
                normalizedCommand, "ユーチューブ", "ようつべ", "youtube");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        Intent yt = context.getPackageManager()
            .getLaunchIntentForPackage(YOUTUBE_PACKAGE);

        if (yt != null && IntentLauncher.launch(context, yt)) {
            if (language == AppLanguage.ENGLISH) return "Opening YouTube.";
            if (language == AppLanguage.JAPANESE) return "YouTubeを開きます。";
            return "حاضر، أفتح يوتيوب.";
        } else if (IntentLauncher.launch(
                context, new Intent(Intent.ACTION_VIEW, Uri.parse(YOUTUBE_URL)))) {
            if (language == AppLanguage.ENGLISH) return "Opening YouTube in the browser.";
            if (language == AppLanguage.JAPANESE) return "ブラウザでYouTubeを開きます。";
            return "سأفتح يوتيوب في المتصفح.";
        } else {
            if (language == AppLanguage.ENGLISH) return "Couldn't open YouTube.";
            if (language == AppLanguage.JAPANESE) return "YouTubeを開けませんでした。";
            return "تعذر فتح يوتيوب.";
        }
    }
}
