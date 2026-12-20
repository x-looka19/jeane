package com.Looka.jeane;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.BidiFormatter;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.Looka.jeane.ai.AiGateway;
import com.Looka.jeane.ai.AppCheckHelper;
import com.Looka.jeane.ai.FirebaseAiGateway;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.LanguageManager;
import com.Looka.jeane.core.SkillRegistry;
import com.Looka.jeane.core.SkillResponse;
import com.Looka.jeane.ui.JeanneOrbView;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int AUDIO_PERMISSION = 701;

    // Deep-ocean contemporary glass palette
    private static final int BG_TOP = Color.rgb(10, 22, 46);
    private static final int BG_MID = Color.rgb(6, 11, 24);
    private static final int BG_BOTTOM = Color.rgb(4, 8, 18);

    private static final int SURFACE_GLASS = Color.argb(215, 11, 20, 38);
    private static final int SURFACE_BORDER = Color.rgb(28, 49, 86);
    private static final int PILL_BG = Color.rgb(15, 29, 54);
    private static final int PILL_BORDER = Color.rgb(40, 72, 122);

    private static final int BUBBLE_USER = Color.rgb(24, 42, 72);
    private static final int BUBBLE_USER_BORDER = Color.rgb(40, 68, 112);
    private static final int BUBBLE_BOT = Color.rgb(13, 37, 74);
    private static final int BUBBLE_BOT_BORDER = Color.rgb(36, 86, 152);

    private static final int ACCENT = Color.rgb(59, 158, 255);
    private static final int ACCENT_SOFT = Color.rgb(148, 206, 255);
    private static final int CYAN_GLOW = Color.rgb(98, 214, 255);
    private static final int WHITE = Color.rgb(234, 243, 255);
    private static final int MUTED = Color.rgb(140, 160, 192);

    private JeanneOrbView orb;
    private View stateDot;
    private TextView stateBadge;
    private TextView status;
    private LinearLayout chatContainer;
    private ScrollView scroll;
    private EditText commandInput;
    private Button listen;
    private Button langButton;
    private Button testButton;

    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean isListening = false;
    private boolean didCompatibilityRetry = false;
    private boolean currentTurnUsedFallback = false;
    private String lastPartialText = null;
    private Runnable pendingRetryRunnable = null;
    private Runnable pendingDispatchRunnable = null;
    private int testVoiceIndex = 0;
    private int utteranceCounter = 0;
    private String activeUtteranceId = null;

    private final SkillRegistry skillRegistry = new SkillRegistry();
    private final LanguageManager languageManager = new LanguageManager();
    private final AiGateway aiGateway = new FirebaseAiGateway();

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable roundedBox(int fill, int stroke, int strokeDp, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            d.setStroke(dp(strokeDp), stroke);
        }
        return d;
    }

    private GradientDrawable bubbleShape(int fill, int stroke, boolean isUser) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        float r = dp(18);
        float tight = dp(5);
        if (isUser) {
            d.setCornerRadii(new float[]{r, r, r, r, tight, tight, r, r});
        } else {
            d.setCornerRadii(new float[]{r, r, r, r, r, r, tight, tight});
        }
        d.setStroke(dp(1), stroke);
        return d;
    }

    private GradientDrawable primaryPillDrawable(boolean listening) {
        int[] colors = listening
            ? new int[]{Color.rgb(20, 74, 138), Color.rgb(10, 42, 86)}
            : new int[]{Color.rgb(34, 114, 224), Color.rgb(15, 68, 154)};
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        d.setCornerRadius(dp(26));
        d.setStroke(dp(1), listening ? CYAN_GLOW : Color.rgb(98, 178, 255));
        return d;
    }

    @Override
    public void onCreate(Bundle saved) {
        super.onCreate(saved);
        AppCheckHelper.configureAppCheck(this, getIntent());

        getWindow().setStatusBarColor(BG_TOP);
        getWindow().setNavigationBarColor(BG_BOTTOM);

        makeUI();
        setupSpeech();
        setupTTS();
    }

    private void makeUI() {
        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{BG_TOP, BG_MID, BG_BOTTOM}
        );
        root.setBackground(bg);

        final int basePadH = dp(18);
        final int basePadTop = dp(16);
        final int basePadBottom = dp(16);
        root.setPadding(basePadH, basePadTop, basePadH, basePadBottom);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int top = insets.getSystemWindowInsetTop();
                    int bottom = insets.getSystemWindowInsetBottom();
                    int left = insets.getSystemWindowInsetLeft();
                    int right = insets.getSystemWindowInsetRight();
                    v.setPadding(
                        basePadH + left,
                        basePadTop + top,
                        basePadH + right,
                        basePadBottom + bottom
                    );
                    return insets;
                }
            });
        }

        // 1. Minimalist Top Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout brandCol = new LinearLayout(this);
        brandCol.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("JEANNE");
        title.setTextSize(22);
        title.setTextColor(WHITE);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            title.setLetterSpacing(0.18f);
        }
        brandCol.addView(title);

        LinearLayout badgeRow = new LinearLayout(this);
        badgeRow.setOrientation(LinearLayout.HORIZONTAL);
        badgeRow.setGravity(Gravity.CENTER_VERTICAL);
        badgeRow.setPadding(0, dp(3), 0, 0);

        stateDot = new View(this);
        stateDot.setBackground(roundedBox(ACCENT, 0, 0, 6));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(7), dp(7));
        dotParams.rightMargin = dp(6);
        badgeRow.addView(stateDot, dotParams);

        stateBadge = new TextView(this);
        stateBadge.setText("جاهزة");
        stateBadge.setTextSize(12);
        stateBadge.setTextColor(MUTED);
        badgeRow.addView(stateBadge);

        brandCol.addView(badgeRow);
        header.addView(brandCol, new LinearLayout.LayoutParams(0, -2, 1f));

        langButton = new Button(this);
        langButton.setText(getCompactLangLabel());
        langButton.setContentDescription("تبديل وضع اللغة");
        langButton.setAllCaps(false);
        langButton.setTextSize(12);
        langButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        langButton.setTextColor(ACCENT_SOFT);
        langButton.setBackground(roundedBox(PILL_BG, PILL_BORDER, 1, 24));
        langButton.setPadding(dp(14), 0, dp(14), 0);
        langButton.setMinWidth(dp(48));
        langButton.setMinHeight(dp(48));
        langButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                languageManager.cycleMode();
                langButton.setText(getCompactLangLabel());
                if (languageManager.isAutoMode()) {
                    setStatus("وضع اللغة: تعرّف تلقائي (عربي / EN / 日本語)");
                } else {
                    setStatus("وضع اللغة: " + languageManager.getManualLanguage().getDisplayName());
                }
            }
        });
        LinearLayout.LayoutParams langParams = new LinearLayout.LayoutParams(-2, dp(48));
        header.addView(langButton, langParams);

        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // 2. Hero Floating Water-Droplet Orb
        orb = new JeanneOrbView(this);
        orb.setContentDescription("تحدث مع JEANNE");
        orb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                orb.pulseTap();
                toggleListening();
            }
        });
        LinearLayout.LayoutParams orbParams = new LinearLayout.LayoutParams(-1, dp(228));
        orbParams.topMargin = dp(2);
        root.addView(orb, orbParams);

        // Live Status Line
        status = new TextView(this);
        status.setText("جاري تجهيز JEANNE...");
        status.setTextSize(13);
        status.setTextColor(ACCENT_SOFT);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(10), 0, dp(10), dp(10));
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        // 3. Contemporary Glass Conversation Container
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackground(roundedBox(SURFACE_GLASS, SURFACE_BORDER, 1, 22));

        chatContainer = new LinearLayout(this);
        chatContainer.setOrientation(LinearLayout.VERTICAL);
        chatContainer.setPadding(dp(14), dp(14), dp(14), dp(12));
        scroll.addView(chatContainer);

        LinearLayout.LayoutParams logParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        logParams.bottomMargin = dp(10);
        root.addView(scroll, logParams);

        addMessage(
            "JEANNE",
            "مرحباً Looka! تحدّث أو اكتب أي سؤال أو أمر — مثل: افتح كروم، التطبيقات، أو اسألني أي شيء بالعربية أو الإنجليزية أو اليابانية.",
            AppLanguage.ARABIC
        );

        // 4. Typed Command Input Row (fallback when mic/emulator audio is unavailable)
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);

        commandInput = new EditText(this);
        commandInput.setHint("اكتب أمراً هنا… (عربي / EN / 日本語)");
        commandInput.setHintTextColor(Color.rgb(112, 136, 178));
        commandInput.setTextColor(WHITE);
        commandInput.setTextSize(14);
        commandInput.setSingleLine(true);
        commandInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        commandInput.setBackground(roundedBox(Color.rgb(12, 23, 43), Color.rgb(31, 56, 99), 1, 24));
        commandInput.setPadding(dp(16), 0, dp(16), 0);
        commandInput.setMinimumHeight(dp(48));
        commandInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEND
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    submitTypedCommand();
                    return true;
                }
                return false;
            }
        });
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
        inputParams.rightMargin = dp(8);
        inputRow.addView(commandInput, inputParams);

        Button sendButton = new Button(this);
        sendButton.setText("إرسال");
        sendButton.setContentDescription("إرسال الأمر المكتوب");
        sendButton.setAllCaps(false);
        sendButton.setTextSize(13);
        sendButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sendButton.setTextColor(WHITE);
        sendButton.setBackground(roundedBox(Color.rgb(23, 59, 111), Color.rgb(63, 136, 232), 1, 24));
        sendButton.setPadding(dp(16), 0, dp(16), 0);
        sendButton.setMinWidth(dp(68));
        sendButton.setMinHeight(dp(48));
        sendButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submitTypedCommand();
            }
        });
        inputRow.addView(sendButton, new LinearLayout.LayoutParams(-2, dp(48)));

        LinearLayout.LayoutParams inputRowParams = new LinearLayout.LayoutParams(-1, -2);
        inputRowParams.bottomMargin = dp(9);
        root.addView(inputRow, inputRowParams);

        // 5. Floating Bottom Voice Control Dock
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);

        listen = new Button(this);
        listen.setText("تحدث مع JEANNE");
        listen.setAllCaps(false);
        listen.setTextSize(15);
        listen.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        listen.setTextColor(Color.WHITE);
        listen.setBackground(primaryPillDrawable(false));
        listen.setMinimumHeight(dp(50));
        listen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleListening();
            }
        });
        LinearLayout.LayoutParams listenParams = new LinearLayout.LayoutParams(0, dp(50), 1f);
        listenParams.rightMargin = dp(10);
        dock.addView(listen, listenParams);

        testButton = new Button(this);
        testButton.setText(getTestButtonLabel());
        testButton.setContentDescription("اختبار الصوت بالعربية والإنجليزية واليابانية");
        testButton.setAllCaps(false);
        testButton.setTextSize(13);
        testButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        testButton.setTextColor(ACCENT_SOFT);
        testButton.setBackground(roundedBox(PILL_BG, PILL_BORDER, 1, 26));
        testButton.setPadding(dp(16), 0, dp(16), 0);
        testButton.setMinWidth(dp(86));
        testButton.setMinHeight(dp(50));
        testButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runVoiceTest();
            }
        });
        dock.addView(testButton, new LinearLayout.LayoutParams(-2, dp(50)));

        root.addView(dock, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
        applyOrbState(JeanneOrbView.OrbState.IDLE);
    }

    private String getCompactLangLabel() {
        if (languageManager.isAutoMode()) {
            return "تلقائي • AUTO";
        }
        AppLanguage manual = languageManager.getManualLanguage();
        if (manual == AppLanguage.ARABIC) return "العربية";
        if (manual == AppLanguage.ENGLISH) return "English";
        return "日本語";
    }

    private String getTestButtonLabel() {
        if (testVoiceIndex == 0) return "اختبار AR";
        if (testVoiceIndex == 1) return "اختبار EN";
        return "اختبار JA";
    }

    private void runVoiceTest() {
        if (isListening) {
            cancelListening();
        }
        if (testVoiceIndex == 0) {
            speak("مرحباً، هذا اختبار الصوت العربي.", AppLanguage.ARABIC);
        } else if (testVoiceIndex == 1) {
            speak("Hello Looka, this is JEANNE.", AppLanguage.ENGLISH);
        } else {
            speak("こんにちは、Looka。これは日本語の音声テストです。", AppLanguage.JAPANESE);
        }
        testVoiceIndex = (testVoiceIndex + 1) % 3;
        testButton.setText(getTestButtonLabel());
    }

    private void applyOrbState(JeanneOrbView.OrbState newState) {
        if (orb != null) {
            orb.setState(newState);
        }
        if (stateDot == null || stateBadge == null) return;

        if (newState == JeanneOrbView.OrbState.LISTENING) {
            stateDot.setBackground(roundedBox(CYAN_GLOW, 0, 0, 6));
            stateBadge.setText("أستمع إليك");
            stateBadge.setTextColor(CYAN_GLOW);
        } else if (newState == JeanneOrbView.OrbState.THINKING) {
            stateDot.setBackground(roundedBox(Color.rgb(122, 168, 255), 0, 0, 6));
            stateBadge.setText("أفكّر...");
            stateBadge.setTextColor(Color.rgb(156, 195, 255));
        } else if (newState == JeanneOrbView.OrbState.SPEAKING) {
            stateDot.setBackground(roundedBox(Color.rgb(112, 224, 255), 0, 0, 6));
            stateBadge.setText("أتحدّث");
            stateBadge.setTextColor(Color.rgb(142, 232, 255));
        } else {
            stateDot.setBackground(roundedBox(ACCENT, 0, 0, 6));
            stateBadge.setText("جاهزة");
            stateBadge.setTextColor(MUTED);
        }

        if (listen != null) {
            boolean showStop = newState == JeanneOrbView.OrbState.LISTENING;
            listen.setBackground(primaryPillDrawable(showStop));
            if (newState == JeanneOrbView.OrbState.THINKING) {
                listen.setText("أحلل كلامك...");
            } else if (showStop) {
                listen.setText("إيقاف الاستماع");
            } else {
                listen.setText("تحدث مع JEANNE");
            }
        }
    }

    private void toggleListening() {
        if (isListening) {
            cancelListening();
        } else {
            startListening();
        }
    }

    private void cancelListening() {
        cancelPendingRetry();
        isListening = false;
        lastPartialText = null;
        if (recognizer != null) {
            recognizer.cancel();
        }
        if (listen != null) {
            listen.setEnabled(true);
        }
        applyOrbState(JeanneOrbView.OrbState.IDLE);
        setStatus("تم إيقاف الاستماع.");
    }

    private void submitTypedCommand() {
        if (commandInput == null) return;
        final String raw = commandInput.getText() != null
            ? commandInput.getText().toString().trim()
            : "";
        if (raw.isEmpty()) return;

        commandInput.setText("");
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(commandInput.getWindowToken(), 0);
        }

        cancelPendingRetry();
        aiGateway.cancelActive();
        if (isListening) {
            isListening = false;
            if (recognizer != null) recognizer.cancel();
            if (listen != null) listen.setEnabled(true);
        }
        if (tts != null) {
            activeUtteranceId = null;
            tts.stop();
        }

        if (orb != null) {
            orb.pulseTap();
        }
        applyOrbState(JeanneOrbView.OrbState.THINKING);
        addMessage("YOU", raw, AppLanguage.detectFromText(raw, AppLanguage.ARABIC));
        setStatus("أحلل أمرك...");

        pendingDispatchRunnable = new Runnable() {
            @Override
            public void run() {
                pendingDispatchRunnable = null;
                executeCommandInternal(raw);
            }
        };
        if (orb != null) {
            orb.postDelayed(pendingDispatchRunnable, 420L);
        } else {
            executeCommandInternal(raw);
        }
    }

    private void cancelPendingRetry() {
        if (pendingRetryRunnable != null && orb != null) {
            orb.removeCallbacks(pendingRetryRunnable);
        }
        pendingRetryRunnable = null;
        if (pendingDispatchRunnable != null && orb != null) {
            orb.removeCallbacks(pendingDispatchRunnable);
        }
        pendingDispatchRunnable = null;
    }

    private void recreateSpeechRecognizer() {
        if (recognizer != null) {
            try {
                recognizer.destroy();
            } catch (Exception ignored) {}
            recognizer = null;
        }
        setupSpeech();
    }

    private String formatSpeechError(int code) {
        if (code == SpeechRecognizer.ERROR_NO_MATCH) {
            return "لم يصل صوت واضح للميكروفون (خطأ 7). إن كنت على المحاكي اكتب أمرك في الخانة أدناه.";
        }
        if (code == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
            return "لم أسمع صوتاً، اضغط وتحدّث أو اكتب أمرك أدناه.";
        }
        if (code == SpeechRecognizer.ERROR_AUDIO) {
            return "مشكلة في التقاط الصوت من الميكروفون.";
        }
        if (code == SpeechRecognizer.ERROR_NETWORK || code == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
            return "تحقّق من اتصال الإنترنت لخدمة التعرّف على الكلام.";
        }
        if (code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
            return "محرك الكلام مشغول، حاول بعد لحظة.";
        }
        if (code == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            return "اسمح باستخدام الميكروفون أولاً.";
        }
        if (code == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                || code == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
            return "حزمة اللغة غير متوفرة حالياً على هذا الجهاز.";
        }
        return "تعذر فهم الكلام. رمز الخطأ: " + code;
    }

    private void setupSpeech() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return;

        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) {
                isListening = true;
                applyOrbState(JeanneOrbView.OrbState.LISTENING);
                setStatus(currentTurnUsedFallback
                    ? "أستمع إليك (الوضع المتوافق)..."
                    : "أستمع إليك...");
            }

            public void onBeginningOfSpeech() {}

            public void onRmsChanged(float rms) {
                if (orb != null && isListening) {
                    orb.setAudioLevel(rms);
                }
            }

            public void onBufferReceived(byte[] b) {}

            public void onEndOfSpeech() {
                isListening = false;
                applyOrbState(JeanneOrbView.OrbState.THINKING);
                setStatus("أحلل كلامك...");
            }

            public void onError(int code) {
                isListening = false;

                // 1. Recover partial text if recognizer actually heard words before ERROR_NO_MATCH
                if (code == SpeechRecognizer.ERROR_NO_MATCH
                        && lastPartialText != null && !lastPartialText.trim().isEmpty()) {
                    String recovered = lastPartialText.trim();
                    lastPartialText = null;
                    listen.setEnabled(true);
                    command(recovered);
                    return;
                }

                // 2. Automatically fall back once to broader compatibility mode if auto-switch failed
                boolean isLangOrMatchError = code == SpeechRecognizer.ERROR_NO_MATCH
                    || code == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED
                    || code == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE;

                if (isLangOrMatchError && !currentTurnUsedFallback && !didCompatibilityRetry) {
                    didCompatibilityRetry = true;
                    if (languageManager.isAutoMode()) {
                        languageManager.disableAdvancedAutoSwitch();
                    }
                    setStatus("أعيد ضبط التعرّف للوضع المتوافق...");
                    applyOrbState(JeanneOrbView.OrbState.THINKING);
                    recreateSpeechRecognizer();
                    cancelPendingRetry();
                    pendingRetryRunnable = new Runnable() {
                        @Override
                        public void run() {
                            pendingRetryRunnable = null;
                            startListeningInternal(true);
                        }
                    };
                    orb.postDelayed(pendingRetryRunnable, 220L);
                    return;
                }

                // 3. Reset stuck recognizer on busy or client errors
                if (code == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                        || code == SpeechRecognizer.ERROR_CLIENT) {
                    recreateSpeechRecognizer();
                }

                lastPartialText = null;
                listen.setEnabled(true);
                applyOrbState(JeanneOrbView.OrbState.IDLE);
                setStatus(formatSpeechError(code));
            }

            public void onResults(Bundle results) {
                isListening = false;
                listen.setEnabled(true);
                String tag = results.getString(SpeechRecognizer.DETECTED_LANGUAGE);
                if (tag != null) {
                    languageManager.onLanguageDetected(tag);
                }
                ArrayList<String> list =
                    results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (list != null && !list.isEmpty() && list.get(0) != null
                        && !list.get(0).trim().isEmpty()) {
                    lastPartialText = null;
                    command(list.get(0));
                } else if (lastPartialText != null && !lastPartialText.trim().isEmpty()) {
                    String recovered = lastPartialText.trim();
                    lastPartialText = null;
                    command(recovered);
                } else {
                    lastPartialText = null;
                    applyOrbState(JeanneOrbView.OrbState.IDLE);
                    setStatus("لم ألتقط كلاماً واضحاً.");
                }
            }

            @Override
            public void onLanguageDetection(Bundle results) {
                if (results == null) return;
                String tag = results.getString(SpeechRecognizer.DETECTED_LANGUAGE);
                AppLanguage detected = languageManager.onLanguageDetected(tag);
                if (detected != null) {
                    setStatus("اللغة المكتشفة: " + detected.getDisplayName());
                }
            }

            public void onPartialResults(Bundle partialResults) {
                if (partialResults == null) return;
                ArrayList<String> partials =
                    partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (partials != null && !partials.isEmpty()) {
                    String text = partials.get(0);
                    if (text != null && !text.trim().isEmpty()) {
                        lastPartialText = text.trim();
                        setStatus("أسمع: " + lastPartialText);
                    }
                }
            }

            public void onEvent(int type, Bundle p) {}
        });
    }

    private void setupTTS() {
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            public void onInit(int result) {
                ttsReady = result == TextToSpeech.SUCCESS;
                if (ttsReady) {
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override
                        public void onStart(final String utteranceId) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (utteranceId != null && utteranceId.equals(activeUtteranceId)) {
                                        applyOrbState(JeanneOrbView.OrbState.SPEAKING);
                                    }
                                }
                            });
                        }

                        @Override
                        public void onDone(final String utteranceId) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (utteranceId != null && utteranceId.equals(activeUtteranceId)
                                            && !isListening) {
                                        applyOrbState(JeanneOrbView.OrbState.IDLE);
                                    }
                                }
                            });
                        }

                        @Override
                        public void onError(final String utteranceId) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (utteranceId != null && utteranceId.equals(activeUtteranceId)
                                            && !isListening) {
                                        applyOrbState(JeanneOrbView.OrbState.IDLE);
                                    }
                                }
                            });
                        }
                    });
                    setStatus("JEANNE جاهزة يا Looka.");
                } else {
                    setStatus("تعذر تشغيل محرك الصوت.");
                }
            }
        });
    }

    private void startListening() {
        didCompatibilityRetry = false;
        startListeningInternal(false);
    }

    private void startListeningInternal(boolean useCompatibilityFallback) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                AUDIO_PERMISSION);
            return;
        }

        if (recognizer == null) {
            setupSpeech();
        }
        if (recognizer == null) {
            setStatus("خدمة التعرف على الكلام غير متاحة.");
            return;
        }

        if (tts != null) {
            activeUtteranceId = null;
            tts.stop();
        }

        cancelPendingRetry();
        aiGateway.cancelActive();
        lastPartialText = null;
        currentTurnUsedFallback = useCompatibilityFallback;
        languageManager.resetDetection();
        Intent i = languageManager.buildRecognitionIntent(getPackageName(), useCompatibilityFallback);

        isListening = true;
        applyOrbState(JeanneOrbView.OrbState.LISTENING);
        listen.setEnabled(true);

        try {
            recognizer.startListening(i);
        } catch (Exception e) {
            isListening = false;
            applyOrbState(JeanneOrbView.OrbState.IDLE);
            setStatus("تعذر بدء الاستماع.");
        }
    }

    private void command(String raw) {
        applyOrbState(JeanneOrbView.OrbState.THINKING);
        addMessage("YOU", raw, AppLanguage.detectFromText(raw, AppLanguage.ARABIC));
        executeCommandInternal(raw);
    }

    private boolean isClearChatCommand(String normalized) {
        return CommandText.containsAnyPhrase(normalized, new String[]{
            "امسح المحادثه",
            "امسحي المحادثه",
            "مسح المحادثه",
            "محادثه جديده",
            "انس المحادثه",
            "clear chat",
            "reset chat",
            "new chat",
            "会話リセット",
            "チャットをクリア",
            "会話をリセット"
        });
    }

    private String getClearChatReply(AppLanguage language) {
        if (language == AppLanguage.ENGLISH) {
            return "Conversation cleared. What would you like to talk about?";
        }
        if (language == AppLanguage.JAPANESE) {
            return "会話をリセットしました。何か話しましょうか？";
        }
        return "تم مسح سجل المحادثة. عن ماذا تود أن نتحدث الآن؟";
    }

    private String getThinkingStatus(AppLanguage language) {
        if (language == AppLanguage.ENGLISH) return "Thinking...";
        if (language == AppLanguage.JAPANESE) return "考えています...";
        return "أفكّر في إجابتك...";
    }

    private void executeCommandInternal(final String raw) {
        final AppLanguage replyLang = languageManager.resolveReplyLanguage(raw);
        String normalized = CommandText.normalize(raw);

        if (isClearChatCommand(normalized)) {
            aiGateway.clearHistory();
            String reply = getClearChatReply(replyLang);
            addMessage("JEANNE", reply, replyLang);
            setStatus("آخر أمر (" + replyLang.getDisplayName() + "): " + raw);
            speak(reply, replyLang);
            return;
        }

        SkillResponse local = skillRegistry.dispatchLocalOnly(this, raw, replyLang);
        if (local != null) {
            aiGateway.cancelActive();
            addMessage("JEANNE", local.getText(), local.getLanguage());
            setStatus("آخر أمر (" + local.getLanguage().getDisplayName() + "): " + raw);
            speak(local.getText(), local.getLanguage());
            return;
        }

        applyOrbState(JeanneOrbView.OrbState.THINKING);
        setStatus(getThinkingStatus(replyLang));
        aiGateway.ask(raw, replyLang, new AiGateway.AiCallback() {
            @Override
            public void onSuccess(String replyText, AppLanguage actualReplyLanguage) {
                if (isFinishing() || isDestroyed()) return;
                AppLanguage lang = actualReplyLanguage != null ? actualReplyLanguage : replyLang;
                addMessage("JEANNE", replyText, lang);
                setStatus("آخر رد (" + lang.getDisplayName() + "): " + raw);
                speak(replyText, lang);
            }

            @Override
            public void onError(String userMessage) {
                if (isFinishing() || isDestroyed()) return;
                addMessage("JEANNE", userMessage, replyLang);
                setStatus(userMessage);
                if (!isListening) {
                    applyOrbState(JeanneOrbView.OrbState.IDLE);
                }
            }
        });
    }

    private void addMessage(String sender, String message, AppLanguage language) {
        boolean isUser = sender.equals("YOU");

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(isUser ? Gravity.RIGHT : Gravity.LEFT);

        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(14), dp(10), dp(14), dp(11));
        bubble.setBackground(bubbleShape(
            isUser ? BUBBLE_USER : BUBBLE_BOT,
            isUser ? BUBBLE_USER_BORDER : BUBBLE_BOT_BORDER,
            isUser
        ));

        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = new TextView(this);
        name.setText(sender);
        name.setTextSize(10);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setTextColor(isUser ? MUTED : CYAN_GLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            name.setLetterSpacing(0.10f);
        }
        metaRow.addView(name);

        if (language != null) {
            TextView langTag = new TextView(this);
            langTag.setText(language.getCode().toUpperCase(Locale.ROOT));
            langTag.setTextSize(9);
            langTag.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            langTag.setTextColor(isUser ? MUTED : ACCENT_SOFT);
            langTag.setPadding(dp(8), 0, 0, 0);
            metaRow.addView(langTag);
        }

        bubble.addView(metaRow);

        TextView content = new TextView(this);
        boolean isRtl = language != null
            ? language.isRtl()
            : AppLanguage.detectFromText(message, AppLanguage.ARABIC).isRtl();
        content.setText(BidiFormatter.getInstance(isRtl).unicodeWrap(message));
        content.setTextSize(15);
        content.setLineSpacing(dp(2), 1.0f);
        content.setTextColor(WHITE);
        content.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        content.setGravity(Gravity.START);
        content.setMaxWidth(dp(268));
        content.setPadding(0, dp(4), 0, 0);

        bubble.addView(content);
        row.addView(bubble);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(10);
        chatContainer.addView(row, params);

        scroll.post(new Runnable() {
            public void run() {
                scroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void setStatus(String s) {
        if (status != null) status.setText(s);
    }

    private void speak(String s, AppLanguage language) {
        if (!ttsReady || tts == null) {
            applyOrbState(JeanneOrbView.OrbState.IDLE);
            return;
        }

        AppLanguage target = language != null
            ? language
            : AppLanguage.detectFromText(s, AppLanguage.ARABIC);

        if (tts.isLanguageAvailable(target.getTtsLocale()) < TextToSpeech.LANG_AVAILABLE) {
            if (target == AppLanguage.JAPANESE) {
                setStatus("صوت اليابانية غير مثبت.");
            } else if (target == AppLanguage.ENGLISH) {
                setStatus("صوت الإنجليزية غير مثبت.");
            } else {
                setStatus("صوت العربية غير مثبت.");
            }
            applyOrbState(JeanneOrbView.OrbState.IDLE);
            return;
        }

        activeUtteranceId = "JEANNE_" + (++utteranceCounter);
        applyOrbState(JeanneOrbView.OrbState.SPEAKING);
        tts.setLanguage(target.getTtsLocale());
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, activeUtteranceId);
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode, String[] permissions, int[] results
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, results);

        if (requestCode == AUDIO_PERMISSION &&
                results.length > 0 &&
                results[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else if (requestCode == AUDIO_PERMISSION) {
            setStatus("اسمح باستخدام الميكروفون أولاً.");
        }
    }

    @Override
    protected void onPause() {
        cancelPendingRetry();
        isListening = false;
        lastPartialText = null;
        activeUtteranceId = null;
        if (recognizer != null) recognizer.cancel();
        if (listen != null) listen.setEnabled(true);
        applyOrbState(JeanneOrbView.OrbState.IDLE);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        cancelPendingRetry();
        aiGateway.cancelActive();
        if (recognizer != null) recognizer.destroy();

        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }

        super.onDestroy();
    }
}
