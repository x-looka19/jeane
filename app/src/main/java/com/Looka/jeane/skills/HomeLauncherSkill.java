package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;

/**
 * Handles navigating to the Home Launcher or opening default Home app settings
 * so the user can choose JEANNE as their Home Launcher.
 * Pure Java, no lambdas.
 */
public class HomeLauncherSkill implements Skill {

    @Override
    public boolean canHandle(String normalizedCommand) {
        return isHomeSettingsCommand(normalizedCommand) || isGoHomeCommand(normalizedCommand);
    }

    private boolean isHomeSettingsCommand(String normalized) {
        return CommandText.containsAnyPhrase(normalized,
            "تعيين الشاشه الرئيسيه",
            "تغيير اللانشر",
            "اعدادات الشاشه الرئيسيه",
            "تعيين كمنصه رئيسيه",
            "اجعلي جين رئيسيه",
            "اجعل جين رئيسيه",
            "set as home",
            "default launcher",
            "default home",
            "change launcher",
            "home settings",
            "home app settings",
            "ホームアプリ設定",
            "ホーム設定",
            "ランチャー設定");
    }

    private boolean isGoHomeCommand(String normalized) {
        String trimmed = normalized.trim();
        if (trimmed.equals("الرئيسيه")
                || trimmed.equals("هوم")
                || trimmed.equals("لانشر")
                || trimmed.equals("home")
                || trimmed.equals("launcher")
                || trimmed.equals("homelauncher")) {
            return true;
        }
        return CommandText.containsAnyPhrase(normalized,
            "الشاشه الرئيسيه",
            "الصفحه الرئيسيه",
            "هوم لانشر",
            "الهوم لانشر",
            "ارجع للرئيسيه",
            "اذهب للرئيسيه",
            "افتح الرئيسيه",
            "افتح اللانشر",
            "go home",
            "go to home",
            "open home",
            "home screen",
            "home launcher",
            "ホーム画面",
            "ホームに戻る");
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        if (isHomeSettingsCommand(normalizedCommand)) {
            Intent settingsIntent = new Intent(Settings.ACTION_HOME_SETTINGS);
            boolean opened = IntentLauncher.launch(context, settingsIntent);
            if (!opened) {
                opened = IntentLauncher.launch(context, new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
            }
            if (language == AppLanguage.ENGLISH) {
                return opened
                    ? "Opening Home app settings so you can choose your launcher."
                    : "Couldn't open Home app settings.";
            }
            if (language == AppLanguage.JAPANESE) {
                return opened
                    ? "ホームアプリ設定を開きます。"
                    : "ホームアプリ設定を開けませんでした。";
            }
            return opened
                ? "أفتح إعدادات الشاشة الرئيسية لتختار اللانشر الافتراضي."
                : "تعذر فتح إعدادات الشاشة الرئيسية.";
        }

        Intent homeIntent = new Intent(Intent.ACTION_MAIN);
        homeIntent.addCategory(Intent.CATEGORY_HOME);
        homeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        boolean opened = IntentLauncher.launch(context, homeIntent);
        if (language == AppLanguage.ENGLISH) {
            return opened ? "Going to Home." : "Couldn't open Home.";
        }
        if (language == AppLanguage.JAPANESE) {
            return opened ? "ホーム画面に戻ります。" : "ホーム画面を開けませんでした。";
        }
        return opened ? "حاضر، أنتقل إلى الشاشة الرئيسية." : "تعذر فتح الشاشة الرئيسية.";
    }
}
