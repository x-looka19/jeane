package com.Looka.jeane.skills;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.memory.LocalMemoryStore;
import com.Looka.jeane.weather.WeatherService;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Generates a concise trilingual (AR/EN/JA) daily morning/evening briefing
 * safe to run over the lock screen. Reuses DeviceControlSkill status helpers,
 * LocalMemoryStore, and WeatherService with a fast timeout and graceful fallback.
 * Pure Java, zero lambdas, zero Firebase imports.
 */
public class DailyBriefingSkill {

    private static final long WEATHER_TIMEOUT_MS = 4500L;

    public interface BriefingCallback {
        void onReady(String briefingText, AppLanguage language);
    }

    private static final String[] BRIEFING_PHRASES = new String[]{
        "ملخص اليوم", "ملخصي اليومي", "ملخصي الصباحي", "ملخص الصباح",
        "ملخص المساء", "ملخصي المسائي", "اعطني ملخصي الصباحي",
        "اعطني ملخص اليوم", "اعطيني ملخص اليوم", "اعطيني ملخصي",
        "تقرير اليوم", "التقرير اليومي", "نشره اليوم", "موجز اليوم",
        "daily briefing", "morning briefing", "evening briefing",
        "today briefing", "todays briefing", "my briefing",
        "daily summary", "morning summary", "evening summary",
        "give me my briefing", "give me a briefing", "todays summary",
        "今日のまとめ", "今日のブリーフィング", "朝のまとめ", "夜のまとめ",
        "デイリーブリーフィング", "今日のレポート"
    };

    private static final String[] EXPLANATORY_STARTS = new String[]{
        "ما هو ", "ما هي ", "لماذا ", "اشرح ", "what is ", "why ", "explain "
    };

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingTimeout = null;
    private int requestSeq = 0;

    public static boolean isBriefingCommand(String normalizedCommand) {
        if (normalizedCommand == null) return false;
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty() || trimmed.split("\\s+").length > 8) {
            return false;
        }
        for (int i = 0; i < EXPLANATORY_STARTS.length; i++) {
            String p = CommandText.normalize(EXPLANATORY_STARTS[i]).trim() + " ";
            if (trimmed.startsWith(p)) {
                return false;
            }
        }
        return CommandText.containsAnyPhrase(normalizedCommand, BRIEFING_PHRASES);
    }

    public void cancelActive() {
        requestSeq++;
        if (pendingTimeout != null) {
            mainHandler.removeCallbacks(pendingTimeout);
            pendingTimeout = null;
        }
    }

    public void buildBriefing(
        final Context context,
        final LocalMemoryStore memoryStore,
        final WeatherService weatherService,
        final AppLanguage language,
        final BriefingCallback callback
    ) {
        if (callback == null) return;
        cancelActive();

        final int reqId = requestSeq;
        final AppLanguage lang = language != null ? language : AppLanguage.ARABIC;
        final String dateTimeSentence = formatDateTimeSentence(lang);
        final String batterySentence = DeviceControlSkill.readBatteryStatusSummary(context, lang);
        final String internetSentence = DeviceControlSkill.readInternetStatusSummary(context, lang);
        final String memorySentence = formatMemorySnippet(memoryStore, lang);

        boolean canFetchWeather = weatherService != null
            && DeviceControlSkill.isInternetConnected(context)
            && WeatherService.hasLocationPermission(context);

        if (!canFetchWeather) {
            String fallbackWeather = formatFallbackWeather(context, lang);
            callback.onReady(
                assembleBriefing(dateTimeSentence, batterySentence, internetSentence, memorySentence, fallbackWeather, lang),
                lang
            );
            return;
        }

        final AtomicBoolean delivered = new AtomicBoolean(false);
        final Runnable timeoutRunnable = new Runnable() {
            @Override
            public void run() {
                if (reqId != requestSeq) return;
                if (!delivered.compareAndSet(false, true)) return;
                pendingTimeout = null;
                weatherService.cancelActive();
                String weatherNote = staticText(lang,
                    "لم أتمكن من جلب الطقس بسرعة الآن.",
                    "Weather wasn't available quickly right now.",
                    "天気はすぐに取得できませんでした。");
                callback.onReady(
                    assembleBriefing(dateTimeSentence, batterySentence, internetSentence, memorySentence, weatherNote, lang),
                    lang
                );
            }
        };
        pendingTimeout = timeoutRunnable;
        mainHandler.postDelayed(timeoutRunnable, WEATHER_TIMEOUT_MS);

        weatherService.fetchWeatherForCurrentLocation(context, lang, new WeatherService.WeatherCallback() {
            @Override
            public void onSuccess(String reportText, AppLanguage replyLanguage) {
                if (reqId != requestSeq) return;
                if (!delivered.compareAndSet(false, true)) return;
                if (pendingTimeout != null) {
                    mainHandler.removeCallbacks(pendingTimeout);
                    pendingTimeout = null;
                }
                String weatherLine = compactWeatherReport(reportText);
                callback.onReady(
                    assembleBriefing(dateTimeSentence, batterySentence, internetSentence, memorySentence, weatherLine, lang),
                    lang
                );
            }

            @Override
            public void onError(String userMessage) {
                if (reqId != requestSeq) return;
                if (!delivered.compareAndSet(false, true)) return;
                if (pendingTimeout != null) {
                    mainHandler.removeCallbacks(pendingTimeout);
                    pendingTimeout = null;
                }
                String weatherNote = staticText(lang,
                    "الطقس غير متاح حالياً.",
                    "Weather is unavailable right now.",
                    "現在の天気は取得できませんでした。");
                callback.onReady(
                    assembleBriefing(dateTimeSentence, batterySentence, internetSentence, memorySentence, weatherNote, lang),
                    lang
                );
            }
        });
    }

    private String formatDateTimeSentence(AppLanguage lang) {
        Date now = new Date();
        try {
            if (lang == AppLanguage.ENGLISH) {
                String dateStr = new SimpleDateFormat("EEEE, MMMM d", Locale.ENGLISH).format(now);
                String timeStr = new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(now);
                return "Here's your briefing. It's " + dateStr + ", " + timeStr + ".";
            }
            if (lang == AppLanguage.JAPANESE) {
                String dateStr = new SimpleDateFormat("M月d日（E）", Locale.JAPANESE).format(now);
                String timeStr = new SimpleDateFormat("H:mm", Locale.JAPANESE).format(now);
                return "今日のまとめです。現在は" + dateStr + "の" + timeStr + "です。";
            }
            String dateStr = new SimpleDateFormat("EEEE d MMMM", new Locale("ar")).format(now);
            String timeStr = new SimpleDateFormat("h:mm a", new Locale("ar")).format(now);
            return "إليك ملخص اليوم. التاريخ " + dateStr + "، والساعة " + timeStr + ".";
        } catch (Exception e) {
            String fallback = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(now);
            return staticText(lang,
                "إليك ملخص اليوم. الوقت الآن " + fallback + ".",
                "Here's your briefing. Current time is " + fallback + ".",
                "今日のまとめです。現在は" + fallback + "です。");
        }
    }

    private String formatMemorySnippet(LocalMemoryStore store, AppLanguage lang) {
        if (store == null) return "";
        List<String> facts = store.getFacts();
        if (facts.isEmpty()) return "";
        String first = facts.get(facts.size() - 1);
        if (first.length() > 70) {
            first = first.substring(0, 70).trim() + "...";
        }
        if (lang == AppLanguage.ENGLISH) {
            return "From your memory (" + facts.size() + " saved), a note to keep in mind: " + first + ".";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "記憶している情報（" + facts.size() + "件）の例: " + first + "。";
        }
        return "من ذاكرتك (" + facts.size() + " محفوظات)، أذكّرك بـ: " + first + ".";
    }

    private String formatFallbackWeather(Context context, AppLanguage lang) {
        if (!DeviceControlSkill.isInternetConnected(context)) {
            return staticText(lang,
                "تخطيت الطقس لعدم توفر اتصال بالإنترنت.",
                "Skipped weather while offline.",
                "オフラインのため天気はスキップしました。");
        }
        return staticText(lang,
            "لتضمين الطقس في الملخص، امنح إذن الموقع.",
            "Enable location permission to include weather in your briefing.",
            "天気を含めるには位置情報の許可を有効にしてください。");
    }

    private String compactWeatherReport(String reportText) {
        if (reportText == null) return "";
        String clean = reportText.replaceAll("\\s+", " ").trim();
        if (clean.length() > 140) {
            return clean.substring(0, 140).trim() + "...";
        }
        return clean;
    }

    private String assembleBriefing(
        String dateTime,
        String battery,
        String internet,
        String memory,
        String weather,
        AppLanguage lang
    ) {
        String sep = (lang == AppLanguage.JAPANESE) ? "" : " ";
        StringBuilder sb = new StringBuilder();
        sb.append(dateTime);
        sb.append(sep).append(battery);
        sb.append(sep).append(internet);
        if (weather != null && !weather.isEmpty()) {
            sb.append(sep).append(weather);
        }
        if (memory != null && !memory.isEmpty()) {
            sb.append(sep).append(memory);
        }
        return sb.toString().trim();
    }

    private static String staticText(AppLanguage language, String ar, String en, String ja) {
        if (language == AppLanguage.ENGLISH) return en;
        if (language == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
