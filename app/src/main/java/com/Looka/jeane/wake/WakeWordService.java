package com.Looka.jeane.wake;

import android.Manifest;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;
import com.Looka.jeane.MainActivity;
import com.Looka.jeane.R;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.widget.JeanneWidgetProvider;
import java.util.ArrayList;

/**
 * Optional foreground microphone service listening continuously for the
 * "JEANNE" wake word with progressive error backoff and clean PAUSE/RESUME
 * coordination with MainActivity's active listening and TTS.
 * Pure Java, zero external libraries, zero Firebase dependencies.
 */
public class WakeWordService extends Service {

    private static final String TAG = "WakeWordService";

    public static final String ACTION_START = "com.Looka.jeane.wake.START";
    public static final String ACTION_STOP = "com.Looka.jeane.wake.STOP";
    public static final String ACTION_PAUSE = "com.Looka.jeane.wake.PAUSE";
    public static final String ACTION_RESUME = "com.Looka.jeane.wake.RESUME";
    public static final String ACTION_UPDATE_LANG = "com.Looka.jeane.wake.UPDATE_LANG";
    public static final String ACTION_STATE_CHANGED = "com.Looka.jeane.wake.STATE_CHANGED";

    public static final String EXTRA_WAKE_TRIGGERED = "com.Looka.jeane.wake.TRIGGERED";
    public static final String EXTRA_WAKE_COMMAND = "com.Looka.jeane.wake.COMMAND";
    public static final String EXTRA_WAKE_FROM_LOCK = "com.Looka.jeane.wake.FROM_LOCK";
    public static final String EXTRA_LANG_CODE = "com.Looka.jeane.wake.LANG_CODE";

    private static final String CHANNEL_ID = "jeanne_wake_channel";
    private static final int NOTIFICATION_ID = 4102;

    private static final long RESTART_NORMAL_MS = 500L;
    private static final long SCREEN_OFF_BASE_MS = 1500L;
    private static final long SCREEN_OFF_MAX_MS = 3000L;
    private static final long RESUME_SETTLE_MS = 450L;
    private static final long MAX_BACKOFF_MS = 25000L;
    private static final long PARTIAL_WAKELOCK_TIMEOUT_MS = 10L * 60L * 1000L;

    private static volatile boolean running = false;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private PowerManager.WakeLock partialWakeLock;
    private boolean isPaused = false;
    private boolean isListeningNow = false;
    private boolean isStopping = false;
    private int errorStreak = 0;
    private int screenOffIdleStreak = 0;
    private AppLanguage activeLanguage = AppLanguage.ARABIC;

    private final Runnable restartRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isStopping && !isPaused) {
                startRecognitionLoop();
            }
        }
    };

    public static boolean isRunning() {
        return running;
    }

    public static boolean startService(Context context, AppLanguage language) {
        if (context == null) return false;
        if (language != null) {
            WakeWordPrefs.setLanguage(context, language);
        }
        WakeWordPrefs.setEnabled(context, true);

        Intent intent = new Intent(context, WakeWordService.class);
        intent.setAction(ACTION_START);
        if (language != null) {
            intent.putExtra(EXTRA_LANG_CODE, language.getCode());
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Unable to start WakeWordService", e);
            return false;
        }
    }

    public static void stopService(Context context) {
        if (context == null) return;
        WakeWordPrefs.setEnabled(context, false);
        Intent intent = new Intent(context, WakeWordService.class);
        intent.setAction(ACTION_STOP);
        try {
            context.stopService(intent);
        } catch (RuntimeException ignored) {}
    }

    public static void sendControlAction(Context context, String action) {
        if (context == null || action == null) return;
        if (!running && !WakeWordPrefs.isEnabled(context)) return;
        Intent intent = new Intent(context, WakeWordService.class);
        intent.setAction(action);
        try {
            context.startService(intent);
        } catch (RuntimeException e) {
            Log.w(TAG, "Failed to send control action: " + action, e);
        }
    }

    public static void updateLanguage(Context context, AppLanguage language) {
        if (context == null || language == null) return;
        WakeWordPrefs.setLanguage(context, language);
        if (!running) return;
        Intent intent = new Intent(context, WakeWordService.class);
        intent.setAction(ACTION_UPDATE_LANG);
        intent.putExtra(EXTRA_LANG_CODE, language.getCode());
        try {
            context.startService(intent);
        } catch (RuntimeException ignored) {}
    }

    @Override
    public void onCreate() {
        super.onCreate();
        activeLanguage = WakeWordPrefs.getLanguage(this);
        ensureNotificationChannel();
        running = true;
        broadcastStateChanged();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;

        if (intent != null && intent.hasExtra(EXTRA_LANG_CODE)) {
            AppLanguage parsed = AppLanguage.fromTag(intent.getStringExtra(EXTRA_LANG_CODE));
            if (parsed != null) {
                activeLanguage = parsed;
                WakeWordPrefs.setLanguage(this, parsed);
            }
        }

        if (ACTION_STOP.equals(action)) {
            isStopping = true;
            WakeWordPrefs.setEnabled(this, false);
            stopSelfCleanly();
            return START_NOT_STICKY;
        }

        if (!hasRecordAudioPermission()) {
            Log.w(TAG, "RECORD_AUDIO permission missing; stopping WakeWordService.");
            WakeWordPrefs.setEnabled(this, false);
            stopSelfCleanly();
            return START_NOT_STICKY;
        }

        if (!enterForegroundSafely()) {
            stopSelfCleanly();
            return START_NOT_STICKY;
        }

        if (ACTION_PAUSE.equals(action)) {
            isPaused = true;
            screenOffIdleStreak = 0;
            teardownRecognizer();
            mainHandler.removeCallbacks(restartRunnable);
            releasePartialWakeLock();
            updateNotification();
            return START_STICKY;
        }

        if (ACTION_RESUME.equals(action)) {
            isPaused = false;
            errorStreak = 0;
            screenOffIdleStreak = 0;
            updateNotification();
            scheduleRestart(RESUME_SETTLE_MS);
            return START_STICKY;
        }

        if (ACTION_UPDATE_LANG.equals(action)) {
            updateNotification();
            if (!isPaused) {
                teardownRecognizer();
                scheduleRestart(computeIdleRestartMs());
            }
            return START_STICKY;
        }

        // ACTION_START or sticky restart
        isStopping = false;
        isPaused = false;
        errorStreak = 0;
        screenOffIdleStreak = 0;
        updateNotification();
        scheduleRestart(RESTART_NORMAL_MS);
        return START_STICKY;
    }

    private boolean hasRecordAudioPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private boolean enterForegroundSafely() {
        Notification notification = buildNotification();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                );
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
            return true;
        } catch (RuntimeException e) {
            Log.e(TAG, "startForeground failed", e);
            return false;
        }
    }

    private void ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getChannelName(activeLanguage),
                NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getListeningText(activeLanguage));
            channel.setShowBadge(false);
            nm.createNotificationChannel(channel);
        }
    }

    private void updateNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try {
                nm.notify(NOTIFICATION_ID, buildNotification());
            } catch (RuntimeException ignored) {}
        }
    }

    private Notification buildNotification() {
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }

        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(this, 100, openIntent, piFlags);

        Intent stopIntent = new Intent(this, WakeWordService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 101, stopIntent, piFlags);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        builder.setSmallIcon(R.drawable.ic_jeanne_notif)
            .setContentTitle(getNotificationTitle(activeLanguage))
            .setContentText(isPaused ? getPausedText(activeLanguage) : getListeningText(activeLanguage))
            .setOngoing(true)
            .setContentIntent(contentPi)
            .addAction(
                new Notification.Action.Builder(
                    android.R.drawable.ic_media_pause,
                    getStopButtonText(activeLanguage),
                    stopPi
                ).build()
            );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            builder.setVisibility(Notification.VISIBILITY_PUBLIC);
        }
        return builder.build();
    }

    private void startRecognitionLoop() {
        if (isStopping || isPaused || isListeningNow) return;
        if (!hasRecordAudioPermission()) {
            WakeWordPrefs.setEnabled(this, false);
            stopSelfCleanly();
            return;
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            scheduleRestart(5000L);
            return;
        }

        if (recognizer == null) {
            try {
                recognizer = SpeechRecognizer.createSpeechRecognizer(this);
                recognizer.setRecognitionListener(new WakeRecognitionListener());
            } catch (RuntimeException e) {
                Log.w(TAG, "createSpeechRecognizer failed", e);
                scheduleRestart(computeBackoffMs(false));
                return;
            }
        }

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 4);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLanguage.getSpeechTag());
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeLanguage.getSpeechTag());

        acquirePartialWakeLock();
        try {
            isListeningNow = true;
            recognizer.startListening(intent);
        } catch (RuntimeException e) {
            isListeningNow = false;
            teardownRecognizer();
            scheduleRestart(computeBackoffMs(false));
        }
    }

    private void teardownRecognizer() {
        isListeningNow = false;
        if (recognizer != null) {
            try {
                recognizer.cancel();
            } catch (RuntimeException ignored) {}
            try {
                recognizer.destroy();
            } catch (RuntimeException ignored) {}
            recognizer = null;
        }
    }

    private void scheduleRestart(long delayMs) {
        mainHandler.removeCallbacks(restartRunnable);
        if (!isStopping && !isPaused) {
            mainHandler.postDelayed(restartRunnable, delayMs);
        }
    }

    private long computeBackoffMs(boolean networkError) {
        errorStreak++;
        long base = networkError ? 3000L : 1500L;
        int shift = Math.min(errorStreak - 1, 4);
        long delay = base << shift;
        return Math.min(delay, MAX_BACKOFF_MS);
    }

    private long computeIdleRestartMs() {
        if (isScreenInteractive()) {
            screenOffIdleStreak = 0;
            return RESTART_NORMAL_MS;
        }
        long delay = SCREEN_OFF_BASE_MS + (long) screenOffIdleStreak * 500L;
        if (screenOffIdleStreak < 3) {
            screenOffIdleStreak++;
        }
        return Math.min(delay, SCREEN_OFF_MAX_MS);
    }

    private boolean isScreenInteractive() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (RuntimeException ignored) {
            return true;
        }
    }

    private void acquirePartialWakeLock() {
        try {
            if (partialWakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm == null) return;
                partialWakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "jeanne:wake_word_partial"
                );
                partialWakeLock.setReferenceCounted(false);
            }
            // Always use a bounded timeout; refreshed whenever active listening starts.
            partialWakeLock.acquire(PARTIAL_WAKELOCK_TIMEOUT_MS);
        } catch (RuntimeException e) {
            Log.w(TAG, "Unable to acquire partial WakeLock", e);
        }
    }

    private void releasePartialWakeLock() {
        if (partialWakeLock != null) {
            try {
                if (partialWakeLock.isHeld()) {
                    partialWakeLock.release();
                }
            } catch (RuntimeException ignored) {}
            partialWakeLock = null;
        }
    }

    @SuppressWarnings("deprecation")
    private void wakeScreenBriefly() {
        // On Android 8.1+ (O_MR1), MainActivity uses setTurnScreenOn(true) + setShowWhenLocked(true).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            return;
        }
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm == null || pm.isInteractive()) return;
            PowerManager.WakeLock screenLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                    | PowerManager.ACQUIRE_CAUSES_WAKEUP
                    | PowerManager.ON_AFTER_RELEASE,
                "jeanne:wake_screen_brief"
            );
            screenLock.setReferenceCounted(false);
            screenLock.acquire(4000L);
        } catch (RuntimeException e) {
            Log.w(TAG, "Unable to wake screen briefly", e);
        }
    }

    private boolean isDeviceLocked() {
        try {
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isKeyguardLocked();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private void onWakeWordDetected(String trailingCommand) {
        isPaused = true;
        errorStreak = 0;
        screenOffIdleStreak = 0;
        teardownRecognizer();
        mainHandler.removeCallbacks(restartRunnable);
        releasePartialWakeLock();
        updateNotification();
        wakeScreenBriefly();

        Intent launch = new Intent(this, MainActivity.class);
        launch.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );
        launch.putExtra(EXTRA_WAKE_TRIGGERED, true);
        launch.putExtra(EXTRA_WAKE_FROM_LOCK, isDeviceLocked());
        if (trailingCommand != null && !trailingCommand.trim().isEmpty()) {
            launch.putExtra(EXTRA_WAKE_COMMAND, trailingCommand.trim());
        }
        try {
            startActivity(launch);
        } catch (RuntimeException e) {
            Log.w(TAG, "Failed to open MainActivity from wake word", e);
            isPaused = false;
            scheduleRestart(2000L);
        }
    }

    private void stopSelfCleanly() {
        isStopping = true;
        mainHandler.removeCallbacks(restartRunnable);
        teardownRecognizer();
        releasePartialWakeLock();
        running = false;
        broadcastStateChanged();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE);
            } else {
                stopForeground(true);
            }
        } catch (RuntimeException ignored) {}
        stopSelf();
    }

    private void broadcastStateChanged() {
        Intent state = new Intent(ACTION_STATE_CHANGED);
        state.setPackage(getPackageName());
        sendBroadcast(state);
        JeanneWidgetProvider.refreshAll(this);
    }

    @Override
    public void onDestroy() {
        isStopping = true;
        mainHandler.removeCallbacks(restartRunnable);
        teardownRecognizer();
        releasePartialWakeLock();
        running = false;
        broadcastStateChanged();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private final class WakeRecognitionListener implements RecognitionListener {
        @Override
        public void onReadyForSpeech(Bundle params) {
            errorStreak = 0;
        }

        @Override
        public void onBeginningOfSpeech() {}

        @Override
        public void onRmsChanged(float rmsdB) {}

        @Override
        public void onBufferReceived(byte[] buffer) {}

        @Override
        public void onEndOfSpeech() {
            isListeningNow = false;
        }

        @Override
        public void onError(int error) {
            isListeningNow = false;
            if (isStopping || isPaused) return;

            if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                WakeWordPrefs.setEnabled(WakeWordService.this, false);
                stopSelfCleanly();
                return;
            }

            if (error == SpeechRecognizer.ERROR_NO_MATCH
                    || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                errorStreak = 0;
                scheduleRestart(computeIdleRestartMs());
                return;
            }

            boolean networkError = error == SpeechRecognizer.ERROR_NETWORK
                || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT;

            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    || error == SpeechRecognizer.ERROR_CLIENT
                    || error == SpeechRecognizer.ERROR_AUDIO) {
                teardownRecognizer();
            }

            scheduleRestart(computeBackoffMs(networkError));
        }

        @Override
        public void onResults(Bundle results) {
            isListeningNow = false;
            errorStreak = 0;
            if (isStopping || isPaused) return;

            if (results != null) {
                ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (list != null) {
                    for (int i = 0; i < list.size(); i++) {
                        WakeWordMatcher.WakeMatch match = WakeWordMatcher.match(list.get(i));
                        if (match.matched) {
                            onWakeWordDetected(match.command);
                            return;
                        }
                    }
                }
            }

            scheduleRestart(computeIdleRestartMs());
        }

        @Override
        public void onPartialResults(Bundle partialResults) {}

        @Override
        public void onEvent(int eventType, Bundle params) {}
    }

    // --- Localized Notification Strings ---

    private String getChannelName(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "JEANNE Wake Word";
        if (lang == AppLanguage.JAPANESE) return "JEANNE ウェイクワード";
        return "استماع JEANNE لكلمة التنبيه";
    }

    private String getNotificationTitle(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "JEANNE • Wake Word";
        if (lang == AppLanguage.JAPANESE) return "JEANNE • 待機中";
        return "JEANNE • الاستماع الدائم";
    }

    private String getListeningText(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Listening for \"JEANNE\" in the background";
        if (lang == AppLanguage.JAPANESE) return "「ジャンヌ」の呼びかけを待機しています";
        return "أستمع الآن لكلمة التنبيه «جين / JEANNE»";
    }

    private String getPausedText(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Paused while JEANNE is active";
        if (lang == AppLanguage.JAPANESE) return "操作中のため一時停止中";
        return "متوقفة مؤقتاً أثناء التحدث أو الاستماع";
    }

    private String getStopButtonText(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Stop";
        if (lang == AppLanguage.JAPANESE) return "停止";
        return "إيقاف";
    }
}
