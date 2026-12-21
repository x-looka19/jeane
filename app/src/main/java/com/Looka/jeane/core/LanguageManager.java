package com.Looka.jeane.core;

import android.content.Intent;
import android.os.Build;
import android.speech.RecognizerIntent;
import java.util.ArrayList;

public class LanguageManager {

    private AppLanguage manualLanguage = null; // null = AUTO
    private AppLanguage lastDetected = AppLanguage.ARABIC;
    private String currentTurnTag = null;
    private boolean advancedAutoSwitchEnabled = true;

    public boolean isAutoMode() {
        return manualLanguage == null;
    }

    public AppLanguage getManualLanguage() {
        return manualLanguage;
    }

    public AppLanguage getLastDetected() {
        return lastDetected;
    }

    public boolean isAdvancedAutoSwitchEnabled() {
        return advancedAutoSwitchEnabled;
    }

    public void disableAdvancedAutoSwitch() {
        advancedAutoSwitchEnabled = false;
    }

    public void enableAdvancedAutoSwitch() {
        advancedAutoSwitchEnabled = true;
    }

    public void cycleMode() {
        if (manualLanguage == null) {
            manualLanguage = AppLanguage.ARABIC;
        } else if (manualLanguage == AppLanguage.ARABIC) {
            manualLanguage = AppLanguage.ENGLISH;
        } else if (manualLanguage == AppLanguage.ENGLISH) {
            manualLanguage = AppLanguage.JAPANESE;
        } else {
            manualLanguage = null;
            // Allow retrying auto-switch whenever user returns to AUTO mode
            advancedAutoSwitchEnabled = true;
        }
    }

    public void setManualLanguage(AppLanguage lang) {
        manualLanguage = lang;
        if (lang != null) {
            lastDetected = lang;
        } else {
            advancedAutoSwitchEnabled = true;
        }
    }

    public String getModeButtonLabel() {
        if (manualLanguage == null) {
            return "اللغة: تلقائي  •  عربي / EN / 日本語";
        }
        return "اللغة: " + manualLanguage.getDisplayName();
    }

    public void resetDetection() {
        currentTurnTag = null;
    }

    public AppLanguage onLanguageDetected(String bcp47Tag) {
        if (bcp47Tag == null || bcp47Tag.trim().isEmpty()) {
            return null;
        }
        currentTurnTag = bcp47Tag;
        AppLanguage mapped = AppLanguage.fromTag(bcp47Tag);
        if (mapped != null) {
            lastDetected = mapped;
        }
        return mapped;
    }

    public AppLanguage resolveReplyLanguage(String rawText) {
        AppLanguage byScript = AppLanguage.detectFromText(rawText, null);
        if (byScript == AppLanguage.JAPANESE || byScript == AppLanguage.ARABIC) {
            lastDetected = byScript;
            return byScript;
        }

        AppLanguage byTag = AppLanguage.fromTag(currentTurnTag);
        if (byTag != null) {
            lastDetected = byTag;
            return byTag;
        }

        if (byScript == AppLanguage.ENGLISH) {
            lastDetected = AppLanguage.ENGLISH;
            return AppLanguage.ENGLISH;
        }

        if (manualLanguage != null) {
            lastDetected = manualLanguage;
            return manualLanguage;
        }

        return lastDetected;
    }

    public Intent buildRecognitionIntent(String callingPackage, boolean useCompatibilityFallback) {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
        intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, callingPackage);

        // Generous silence thresholds so the recognizer doesn't cut off early with ERROR_NO_MATCH
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3000L);
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L);
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L);

        boolean useAutoSwitch = manualLanguage == null
            && !useCompatibilityFallback
            && advancedAutoSwitchEnabled
            && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE;

        AppLanguage initialLang = manualLanguage != null ? manualLanguage : lastDetected;
        String langTag = initialLang.getSpeechTag();
        if ((useCompatibilityFallback || useAutoSwitch) && initialLang == AppLanguage.ARABIC) {
            // Broader Arabic tag works consistently across devices and auto-switch packs
            langTag = "ar-SA";
        }

        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag);

        if (useAutoSwitch) {
            ArrayList<String> allowed = new ArrayList<String>();
            allowed.add("ar-SA");
            allowed.add("en-US");
            allowed.add("ja-JP");

            intent.putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true);
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
                allowed);
            intent.putExtra(
                RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH,
                RecognizerIntent.LANGUAGE_SWITCH_BALANCED);
            intent.putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,
                allowed);
        }

        return intent;
    }
}
