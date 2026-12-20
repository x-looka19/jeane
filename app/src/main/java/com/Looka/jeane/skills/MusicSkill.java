package com.Looka.jeane.skills;

import android.app.SearchManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.KeyEvent;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * Handles trilingual (AR / EN / JA) music search/playback via
 * {@link MediaStore#INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH} with safe YouTube search
 * fallback, media transport controls via {@link AudioManager#dispatchMediaKeyEvent},
 * and media stream volume controls via {@link AudioManager#adjustStreamVolume}.
 * Pure Java, zero external libraries, zero extra permissions.
 */
public class MusicSkill implements Skill {

    private static final int ACTION_NONE = 0;
    private static final int ACTION_VOLUME_UP = 1;
    private static final int ACTION_VOLUME_DOWN = 2;
    private static final int ACTION_VOLUME_MUTE = 3;
    private static final int ACTION_VOLUME_UNMUTE = 4;
    private static final int ACTION_PLAY_PAUSE = 5;
    private static final int ACTION_PAUSE = 6;
    private static final int ACTION_RESUME = 7;
    private static final int ACTION_NEXT = 8;
    private static final int ACTION_PREV = 9;
    private static final int ACTION_SEARCH_PLAY = 10;

    @Override
    public boolean canHandle(String normalizedCommand) {
        return detectAction(normalizedCommand) != ACTION_NONE;
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        int action = detectAction(normalizedCommand);
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);

        switch (action) {
            case ACTION_VOLUME_UP:
                return adjustVolume(audio, AudioManager.ADJUST_RAISE, ACTION_VOLUME_UP, language);
            case ACTION_VOLUME_DOWN:
                return adjustVolume(audio, AudioManager.ADJUST_LOWER, ACTION_VOLUME_DOWN, language);
            case ACTION_VOLUME_MUTE:
                return adjustVolume(audio, resolveMuteDirection(true), ACTION_VOLUME_MUTE, language);
            case ACTION_VOLUME_UNMUTE:
                return adjustVolume(audio, resolveMuteDirection(false), ACTION_VOLUME_UNMUTE, language);
            case ACTION_PLAY_PAUSE:
                return sendMediaKey(audio, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, ACTION_PLAY_PAUSE, language);
            case ACTION_PAUSE:
                return sendMediaKey(audio, KeyEvent.KEYCODE_MEDIA_PAUSE, ACTION_PAUSE, language);
            case ACTION_RESUME:
                return sendMediaKey(audio, KeyEvent.KEYCODE_MEDIA_PLAY, ACTION_RESUME, language);
            case ACTION_NEXT:
                return sendMediaKey(audio, KeyEvent.KEYCODE_MEDIA_NEXT, ACTION_NEXT, language);
            case ACTION_PREV:
                return sendMediaKey(audio, KeyEvent.KEYCODE_MEDIA_PREVIOUS, ACTION_PREV, language);
            case ACTION_SEARCH_PLAY:
                String query = extractMusicQuery(rawCommand, normalizedCommand);
                return playMusicFromSearch(context, query, language);
            default:
                return buildUnavailableReply(language);
        }
    }

    private int detectAction(String norm) {
        if (norm == null) return ACTION_NONE;
        String trimmed = norm.trim();
        if (trimmed.isEmpty()) return ACTION_NONE;

        // 1. Volume controls (check unmute before mute so "unmute" isn't shadowed by "mute")
        if (isUnmuteCommand(norm)) return ACTION_VOLUME_UNMUTE;
        if (isMuteCommand(norm)) return ACTION_VOLUME_MUTE;
        if (isVolumeUpCommand(norm)) return ACTION_VOLUME_UP;
        if (isVolumeDownCommand(norm)) return ACTION_VOLUME_DOWN;

        // 2. Media transport controls
        if (isNextCommand(norm)) return ACTION_NEXT;
        if (isPrevCommand(norm)) return ACTION_PREV;
        if (isPlayPauseToggleCommand(norm)) return ACTION_PLAY_PAUSE;
        if (isPauseCommand(norm)) return ACTION_PAUSE;
        if (isResumeCommand(norm)) return ACTION_RESUME;

        // 3. Music search / playback (never hijack plain "open youtube" or device toggles)
        if (isMusicSearchCommand(norm)) return ACTION_SEARCH_PLAY;

        return ACTION_NONE;
    }

    private boolean isUnmuteCommand(String norm) {
        String trimmed = norm.trim();
        if (trimmed.equals("unmute") || trimmed.equals("ミュート解除") || trimmed.equals("消音解除")) {
            return true;
        }
        return CommandText.containsAnyPhrase(norm,
            "الغي الكتم", "الغاء الكتم", "فك الكتم", "الغي كتم الصوت", "فك كتم الصوت",
            "ارجع الصوت", "اعد الصوت",
            "unmute volume", "unmute music", "unmute audio", "unmute sound",
            "ミュート解除", "消音解除", "ミュートを解除");
    }

    private boolean isMuteCommand(String norm) {
        String trimmed = norm.trim();
        if (trimmed.equals("اكتم") || trimmed.equals("mute") || trimmed.equals("ミュート") || trimmed.equals("消音")) {
            return true;
        }
        return CommandText.containsAnyPhrase(norm,
            "اكتم الصوت", "كتم الصوت", "اكتم الموسيقى", "اكتم الاغنيه",
            "mute volume", "mute music", "mute audio", "mute sound", "mute media",
            "音を消して", "音楽を消音");
    }

    private boolean isVolumeUpCommand(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "ارفع الصوت", "علي الصوت", "زيد الصوت", "زود الصوت",
            "ارفع صوت الموسيقى", "ارفع صوت الاغنيه", "ارفع مستوى الصوت",
            "volume up", "turn up volume", "turn up the volume", "raise volume",
            "increase volume", "turn it up", "louder",
            "音量を上げて", "音を大きくして", "音量アップ", "ボリュームを上げて", "ボリュームアップ");
    }

    private boolean isVolumeDownCommand(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "اخفض الصوت", "خفض الصوت", "وطي الصوت", "نقص الصوت", "قلل الصوت",
            "اخفض صوت الموسيقى", "اخفض صوت الاغنيه", "اخفض مستوى الصوت",
            "volume down", "turn down volume", "turn down the volume", "lower volume",
            "decrease volume", "turn it down", "quieter",
            "音量を下げて", "音を小さくして", "音量ダウン", "ボリュームを下げて", "ボリュームダウン");
    }

    private boolean isNextCommand(String norm) {
        String trimmed = norm.trim();
        if (trimmed.equals("التالي") || trimmed.equals("تخطي") || trimmed.equals("اللي بعده")
                || trimmed.equals("شغل اللي بعده") || trimmed.equals("skip") || trimmed.equals("next")
                || trimmed.equals("スキップ") || trimmed.equals("次へ")) {
            return true;
        }
        return CommandText.containsAnyPhrase(norm,
            "الاغنيه التاليه", "المقطع التالي", "غير الاغنيه", "تخطي الاغنيه",
            "next song", "next track", "next music", "skip song", "skip track", "skip music",
            "次の曲", "次のトラック");
    }

    private boolean isPrevCommand(String norm) {
        String trimmed = norm.trim();
        if (trimmed.equals("السابق") || trimmed.equals("الاغنيه اللي قبل") || trimmed.equals("رجع الاغنيه")
                || trimmed.equals("previous") || trimmed.equals("prev") || trimmed.equals("前へ")) {
            return true;
        }
        return CommandText.containsAnyPhrase(norm,
            "الاغنيه السابقه", "المقطع السابق", "ارجع للاغنيه السابقه",
            "previous song", "previous track", "prev song", "prev track", "last song", "go back track",
            "前の曲", "前のトラック", "一つ前の曲");
    }

    private boolean isPlayPauseToggleCommand(String norm) {
        return CommandText.containsAnyPhrase(norm,
            "ايقاف تشغيل", "شغل وقف", "وقف شغل", "تبديل التشغيل",
            "play pause", "toggle music", "toggle playback",
            "再生一時停止", "再生 一時停止");
    }

    private boolean isPauseCommand(String norm) {
        String trimmed = norm.trim();
        if (trimmed.equals("pause") || trimmed.equals("ايقاف مؤقت") || trimmed.equals("一時停止")) {
            return true;
        }
        return CommandText.containsAnyPhrase(norm,
            "وقف الموسيقى", "اوقف الموسيقى", "ايقاف الموسيقى",
            "وقف الاغنيه", "اوقف الاغنيه", "ايقاف الاغنيه",
            "وقف التشغيل", "اوقف التشغيل", "وقف الصوت",
            "pause music", "pause song", "pause track", "pause playback", "stop music",
            "音楽を止めて", "音楽を停止", "曲を止めて", "再生を止めて", "停止して");
    }

    private boolean isResumeCommand(String norm) {
        String trimmed = norm.trim();
        if (trimmed.equals("resume") || trimmed.equals("再開して")) {
            return true;
        }
        return CommandText.containsAnyPhrase(norm,
            "كمل الموسيقى", "استأنف الموسيقى", "استانف الموسيقى",
            "كمل الاغنيه", "كمل التشغيل", "استأنف التشغيل", "استانف التشغيل",
            "resume music", "resume playback", "resume song", "continue music",
            "音楽を再開", "再生を再開", "続きを再生");
    }

    private boolean isMusicSearchCommand(String norm) {
        // Explicit "open youtube" without music intent must stay in YouTubeSkill.
        if (isPlainYouTubeOpen(norm)) {
            return false;
        }

        // Direct device/app controls must never trigger music playback.
        if (CommandText.containsAnyPhrase(norm,
                "واي فاي", "الواي فاي", "بلوتوث", "البلوتوث", "كاميرا", "الكاميرا",
                "منبه", "المنبه", "مؤقت", "المؤقت", "اعدادات", "الاعدادات",
                "wifi", "bluetooth", "camera", "alarm", "timer", "settings", "flashlight",
                "カメラ", "設定", "アラーム", "タイマー")) {
            return false;
        }

        if (CommandText.containsAnyPhrase(norm,
                "شغل موسيقى", "شغلي موسيقى", "شغل اغنيه", "شغلي اغنيه", "شغل اغاني", "شغلي اغاني",
                "شغل انشوده", "شغلي انشوده", "شغل بودكاست", "شغل قران", "شغل تلاوه",
                "شغل مقطع", "شغلي مقطع", "شغل يوتيوب ميوزك", "افتح يوتيوب ميوزك",
                "اسمعني", "اسمعنا", "ابحث عن اغنيه", "ابحث عن موسيقى", "اريد سماع",
                "play music", "play song", "play a song", "play some music", "play artist",
                "play album", "play playlist", "play youtube music", "listen to ",
                "音楽を再生", "音楽をかけて", "音楽を流して", "曲を再生", "曲をかけて", "曲を流して",
                "を流して", "を再生して", "聴きたい")) {
            return true;
        }

        String trimmed = norm.trim();
        if (trimmed.startsWith("play ") && trimmed.length() > 5) {
            return true;
        }
        if (trimmed.startsWith("شغل ") || trimmed.startsWith("شغلي ")) {
            return CommandText.containsAnyPhrase(norm,
                "موسيقى", "موسيقي", "اغنيه", "اغاني", "نشيد", "انشوده",
                "جاز", "روك", "بوب", "كلاسيك", "راب", "لوفاي", "lofi", "jazz", "rock", "pop",
                "music", "song", "track", "playlist");
        }
        return false;
    }

    private boolean isPlainYouTubeOpen(String norm) {
        if (CommandText.containsAnyPhrase(norm, "يوتيوب ميوزك", "youtube music", "yt music")) {
            return false;
        }
        boolean hasYouTube = CommandText.containsAnyPhrase(norm, "يوتيوب", "youtube", "ユーチューブ", "ようつべ");
        boolean hasMusicWord = CommandText.containsAnyPhrase(norm,
            "موسيقى", "موسيقي", "اغنيه", "اغاني", "music", "song", "track", "音楽", "曲");
        return hasYouTube && !hasMusicWord;
    }

    private String extractMusicQuery(String rawCommand, String normalizedCommand) {
        String raw = rawCommand != null ? rawCommand.trim() : "";
        String lower = raw.toLowerCase(Locale.ROOT);

        String[] arPrefixes = new String[]{
            "شغلي أغنية ", "شغل أغنية ", "شغلي اغنية ", "شغل اغنية ",
            "شغلي أغاني ", "شغل أغاني ", "شغلي اغاني ", "شغل اغاني ",
            "شغلي موسيقى ", "شغل موسيقى ", "شغلي أنشودة ", "شغل أنشودة ",
            "ابحث عن أغنية ", "ابحث عن اغنية ", "ابحث عن موسيقى ",
            "اسمعني ", "اسمعنا ", "أريد سماع ", "اريد سماع ",
            "شغلي ", "شغل "
        };
        for (int i = 0; i < arPrefixes.length; i++) {
            if (raw.startsWith(arPrefixes[i])) {
                String tail = raw.substring(arPrefixes[i].length()).trim();
                return cleanQueryTail(tail);
            }
        }

        String[] enPrefixes = new String[]{
            "play the song ", "play a song ", "play some music ", "play music ",
            "play song ", "play artist ", "play album ", "play playlist ",
            "listen to ", "play "
        };
        for (int i = 0; i < enPrefixes.length; i++) {
            if (lower.startsWith(enPrefixes[i])) {
                String tail = raw.substring(enPrefixes[i].length()).trim();
                return cleanQueryTail(tail);
            }
        }

        String[] jaSuffixes = new String[]{
            "を再生して", "を流して", "をかけて", "を聴きたい", "の音楽を再生", "を再生"
        };
        for (int i = 0; i < jaSuffixes.length; i++) {
            int idx = raw.indexOf(jaSuffixes[i]);
            if (idx > 0) {
                return cleanQueryTail(raw.substring(0, idx));
            }
        }

        if (CommandText.containsAnyPhrase(normalizedCommand, "موسيقى", "music", "音楽")) {
            return "";
        }
        return cleanQueryTail(raw);
    }

    private String cleanQueryTail(String s) {
        if (s == null) return "";
        String cleaned = s.replaceAll("[.!؟?。]+$", "").trim();
        cleaned = cleaned.replaceAll("^(?:على يوتيوب|في يوتيوب|on youtube|on spotify)\\s*$", "").trim();
        cleaned = cleaned.replaceAll("\\s+(?:على يوتيوب|في يوتيوب|on youtube|on spotify)$", "").trim();
        if (cleaned.equalsIgnoreCase("music")
                || cleaned.equalsIgnoreCase("song")
                || cleaned.equalsIgnoreCase("some music")
                || cleaned.equalsIgnoreCase("youtube music")
                || cleaned.equals("موسيقى")
                || cleaned.equals("الموسيقى")
                || cleaned.equals("اغنية")
                || cleaned.equals("أغنية")
                || cleaned.equals("يوتيوب ميوزك")
                || cleaned.equals("音楽")
                || cleaned.equals("曲")) {
            return "";
        }
        return cleaned;
    }

    private String playMusicFromSearch(Context context, String query, AppLanguage language) {
        String searchQuery = (query != null && !query.isEmpty()) ? query : "music";

        Intent mediaIntent = new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH);
        mediaIntent.putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*");
        mediaIntent.putExtra(SearchManager.QUERY, searchQuery);

        if (mediaIntent.resolveActivity(context.getPackageManager()) != null
                && IntentLauncher.launch(context, mediaIntent)) {
            if (query == null || query.isEmpty()) {
                if (language == AppLanguage.ENGLISH) return "Sure, starting your music.";
                if (language == AppLanguage.JAPANESE) return "了解、音楽を再生するね。";
                return "حاضر، أشغّل لك الموسيقى.";
            }
            if (language == AppLanguage.ENGLISH) return "Playing " + query + ".";
            if (language == AppLanguage.JAPANESE) return query + "を再生するね。";
            return "حاضر، أبحث وأشغّل " + query + ".";
        }

        // Safe fallback: open YouTube search in browser or YouTube app
        String ytQuery = (query != null && !query.isEmpty()) ? query : "music";
        try {
            String encoded = URLEncoder.encode(ytQuery, "UTF-8");
            Intent ytFallback = new Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + encoded)
            );
            if (IntentLauncher.launch(context, ytFallback)) {
                if (language == AppLanguage.ENGLISH) {
                    return "No music player answered, so I opened YouTube search for " + ytQuery + ".";
                }
                if (language == AppLanguage.JAPANESE) {
                    return "音楽アプリが見つからなかったので、YouTubeで「" + ytQuery + "」を検索するね。";
                }
                return "لم أجد مشغّل موسيقى متاحاً، ففتحت لك بحث يوتيوب عن " + ytQuery + ".";
            }
        } catch (Exception ignored) {}

        return buildUnavailableReply(language);
    }

    private String sendMediaKey(AudioManager audio, int keyCode, int action, AppLanguage language) {
        if (audio == null) return buildUnavailableReply(language);
        try {
            long now = SystemClock.uptimeMillis();
            audio.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
            audio.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
        } catch (Exception e) {
            return buildUnavailableReply(language);
        }

        if (language == AppLanguage.ENGLISH) {
            switch (action) {
                case ACTION_NEXT: return "Skipped to the next track.";
                case ACTION_PREV: return "Back to the previous track.";
                case ACTION_PAUSE: return "Paused playback.";
                case ACTION_RESUME: return "Resuming playback.";
                default: return "Toggled playback.";
            }
        }
        if (language == AppLanguage.JAPANESE) {
            switch (action) {
                case ACTION_NEXT: return "次の曲にスキップしたよ。";
                case ACTION_PREV: return "前の曲に戻したよ。";
                case ACTION_PAUSE: return "一時停止したよ。";
                case ACTION_RESUME: return "再生を再開するね。";
                default: return "再生と一時停止を切り替えたよ。";
            }
        }
        switch (action) {
            case ACTION_NEXT: return "حاضر، انتقلت إلى المقطع التالي.";
            case ACTION_PREV: return "رجعت إلى المقطع السابق.";
            case ACTION_PAUSE: return "تم إيقاف التشغيل مؤقتاً.";
            case ACTION_RESUME: return "أستأنف التشغيل الآن.";
            default: return "بدّلت حالة التشغيل.";
        }
    }

    private int resolveMuteDirection(boolean mute) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return mute ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE;
        }
        return AudioManager.ADJUST_LOWER;
    }

    private String adjustVolume(AudioManager audio, int direction, int action, AppLanguage language) {
        if (audio == null) return buildUnavailableReply(language);
        try {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
        } catch (Exception e) {
            return buildUnavailableReply(language);
        }

        if (language == AppLanguage.ENGLISH) {
            switch (action) {
                case ACTION_VOLUME_UP: return "Turned the volume up.";
                case ACTION_VOLUME_DOWN: return "Turned the volume down.";
                case ACTION_VOLUME_MUTE: return "Media audio muted.";
                default: return "Media audio unmuted.";
            }
        }
        if (language == AppLanguage.JAPANESE) {
            switch (action) {
                case ACTION_VOLUME_UP: return "音量を上げたよ。";
                case ACTION_VOLUME_DOWN: return "音量を下げたよ。";
                case ACTION_VOLUME_MUTE: return "ミュートにしたよ。";
                default: return "ミュートを解除したよ。";
            }
        }
        switch (action) {
            case ACTION_VOLUME_UP: return "رفعت صوت الوسائط.";
            case ACTION_VOLUME_DOWN: return "خفضت صوت الوسائط.";
            case ACTION_VOLUME_MUTE: return "تم كتم صوت الوسائط.";
            default: return "تم إلغاء كتم الصوت.";
        }
    }

    private String buildUnavailableReply(AppLanguage language) {
        if (language == AppLanguage.ENGLISH) {
            return "I couldn't control media playback on this device right now.";
        }
        if (language == AppLanguage.JAPANESE) {
            return "今はメディアを操作できなかったよ。";
        }
        return "تعذّر التحكم بالوسائط الآن على هذا الجهاز.";
    }
}
