
package com.Looka.jeane;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.text.Layout;
import android.text.BidiFormatter;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int AUDIO_PERMISSION = 701;
    private final int BG = Color.rgb(8, 11, 20);
    private final int BLUE = Color.rgb(57, 139, 255);
    private final int WHITE = Color.WHITE;
    private final int MUTED = Color.rgb(160, 170, 190);

    private TextView status;
    private LinearLayout chatContainer;
    private ScrollView scroll;
    private Button listen;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean testArabic = true;

    private int dp(int v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    @Override
    public void onCreate(Bundle saved) {
        super.onCreate(saved);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        makeUI();
        setupSpeech();
        setupTTS();
    }

    private void makeUI() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(22), dp(18), dp(16));
        root.setBackgroundColor(BG);

        TextView title = new TextView(this);
        title.setText("JEANNE");
        title.setTextSize(30);
        title.setTextColor(BLUE);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(55)));

        TextView subtitle = new TextView(this);
        subtitle.setText("YOUR PERSONAL ASSISTANT");
        subtitle.setTextSize(11);
        subtitle.setTextColor(MUTED);
        subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle, new LinearLayout.LayoutParams(-1, dp(28)));

        status = new TextView(this);
        status.setText("جاري تجهيز JEANNE...");
        status.setTextSize(14);
        status.setTextColor(BLUE);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(12), 0, dp(12));
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

scroll = new ScrollView(this);
scroll.setFillViewport(true);
scroll.setBackground(shape(Color.rgb(15, 20, 34), 18));

chatContainer = new LinearLayout(this);
chatContainer.setOrientation(LinearLayout.VERTICAL);
chatContainer.setPadding(dp(12), dp(16), dp(12), dp(16));

scroll.addView(chatContainer);

LinearLayout.LayoutParams logParams =
    new LinearLayout.LayoutParams(-1, 0, 1f);
logParams.bottomMargin = dp(14);
root.addView(scroll, logParams);

addMessage("JEANNE",
    "مرحباً Looka! أنا جاهزة للاستماع إليك.");

        listen = new Button(this);
        listen.setText("🎙  تحدث مع JEANNE");
        styleButton(listen, BLUE, BG);
        listen.setOnClickListener(new View.OnClickListener() {
				public void onClick(View v) {
					startListening();
				}
			});
        root.addView(listen, buttonParams());

        Button test = new Button(this);
        test.setText("اختبار الصوت  •  عربي / English");
        styleButton(test, Color.rgb(24, 32, 50), WHITE);
        test.setOnClickListener(new View.OnClickListener() {
				public void onClick(View v) {
					if (testArabic)
						speak("مرحباً، هذا اختبار الصوت العربي.");
					else
						speak("Hello Looka, this is JEANNE.");
					testArabic = !testArabic;
				}
			});
        root.addView(test, buttonParams());

        setContentView(root);
    }

    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-1, dp(52));
        p.topMargin = dp(9);
        return p;
    }

    private void styleButton(Button b, int background, int foreground) {
        b.setBackground(shape(background, 14));
        b.setTextColor(foreground);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    }

    private void setupSpeech() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return;

        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
				public void onReadyForSpeech(Bundle p) {
					setStatus("أستمع إليك...");
				}

				public void onBeginningOfSpeech() {}
				public void onRmsChanged(float rms) {}
				public void onBufferReceived(byte[] b) {}

				public void onEndOfSpeech() {
					setStatus("أحلل كلامك...");
				}

				public void onError(int code) {
					listen.setEnabled(true);
					setStatus("تعذر فهم الكلام. رمز الخطأ: " + code);
				}

				public void onResults(Bundle results) {
					listen.setEnabled(true);
					ArrayList<String> list =
						results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);
					if (list != null && !list.isEmpty())
						command(list.get(0));
					else
						setStatus("لم ألتقط كلاماً واضحاً.");
				}

				public void onPartialResults(Bundle p) {}
				public void onEvent(int type, Bundle p) {}
			});
    }

    private void setupTTS() {
        tts = new TextToSpeech(this,
            new TextToSpeech.OnInitListener() {
                public void onInit(int result) {
                    ttsReady = result == TextToSpeech.SUCCESS;
                    if (ttsReady)
                        setStatus("JEANNE جاهزة يا Looka.");
                    else
                        setStatus("تعذر تشغيل محرك الصوت.");
                }
            });
    }

    private void startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
			!= PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                AUDIO_PERMISSION);
            return;
        }

        if (recognizer == null) {
            setStatus("خدمة التعرف على الكلام غير متاحة.");
            return;
        }

        if (tts != null) tts.stop();

        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
				   RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-DZ");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());

        listen.setEnabled(false);

        try {
            recognizer.startListening(i);
        } catch (Exception e) {
            listen.setEnabled(true);
            setStatus("تعذر بدء الاستماع.");
        }
    }

    private String norm(String t) {
        t = t.toLowerCase(Locale.ROOT);
        t = t.replaceAll("[\\u064B-\\u0652\\u0640]", "");
        t = t.replaceAll("[\\u0622\\u0623\\u0625]", "\u0627");
        t = t.replace('\u0649', '\u064A');
        t = t.replace('\u0629', '\u0647');
        t = t.replaceAll("[^\\p{L}\\p{N}\\s]", " ");
        t = t.replaceAll("\\s+", " ").trim();
        return " " + t + " ";
    }

    private boolean has(String s, String... words) {
        for (String w : words) {
            if (s.contains(" " + norm(w).trim() + " "))
                return true;
        }
        return false;
    }

    private boolean launch(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void command(String raw) {
        addMessage("YOU", raw);

        String s = norm(raw);
        String reply;

        if (has(s, "اعدادات", "الاعدادات", "settings")) {
            reply = launch(new Intent(
							   android.provider.Settings.ACTION_SETTINGS))
                ? "حاضر، أفتح الإعدادات."
                : "تعذر فتح الإعدادات.";

        } else if (has(s, "يوتيوب", "اليوتيوب", "youtube")) {
            Intent yt = getPackageManager()
                .getLaunchIntentForPackage(
				"com.google.android.youtube");

            if (yt != null && launch(yt))
                reply = "حاضر، أفتح يوتيوب.";
            else if (launch(new Intent(Intent.ACTION_VIEW,
									   Uri.parse("https://www.youtube.com"))))
                reply = "سأفتح يوتيوب في المتصفح.";
            else
                reply = "تعذر فتح يوتيوب.";

        } else if (has(s, "كاميرا", "الكاميرا", "camera")) {
            reply = launch(new Intent(
							   "android.media.action.IMAGE_CAPTURE"))
                ? "حاضر، أفتح الكاميرا."
                : "تعذر فتح الكاميرا.";

        } else if (has(s, "اسمك", "من انت", "who are you", "your name")) {
            reply = "أنا JEANNE، مساعدتك الصوتية.";

        } else if (has(s, "مرحبا", "السلام عليكم", "سلام",
					   "اهلا", "هاي", "hello", "hi", "hey")) {
            reply = "مرحباً Looka! كيف أستطيع مساعدتك؟";

        } else {
            reply = "سمعتك يا Looka. هذه النسخة تدعم أوامر محدودة حالياً.";
        }

        addMessage("JEANNE", reply);
        setStatus("آخر أمر: " + raw);
        speak(reply);
    }

    private void addMessage(String sender, String message) {

    boolean isUser = sender.equals("YOU");

    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(isUser ? Gravity.RIGHT : Gravity.LEFT);

    LinearLayout bubble = new LinearLayout(this);
    bubble.setOrientation(LinearLayout.VERTICAL);
    bubble.setPadding(dp(14), dp(10), dp(14), dp(10));

    bubble.setBackground(shape(
        isUser
        ? Color.rgb(39, 49, 65)
        : Color.rgb(20, 42, 74), 16));

    TextView name = new TextView(this);
    name.setText(sender);
    name.setTextSize(11);
    name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
    name.setTextColor(isUser ? MUTED : BLUE);

    TextView content = new TextView(this);
    content.setText(BidiFormatter.getInstance(true).unicodeWrap(message));
    content.setTextSize(16);
    content.setTextColor(WHITE);
    content.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
    content.setGravity(Gravity.START);
    content.setMaxWidth(dp(270));
    content.setPadding(0, dp(5), 0, 0);

    bubble.addView(name);
    bubble.addView(content);

    row.addView(bubble);

    LinearLayout.LayoutParams params =
        new LinearLayout.LayoutParams(-1, -2);
    params.bottomMargin = dp(12);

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

    private boolean hasArabic(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0600' && c <= '\u06FF') return true;
        }
        return false;
    }

    private void speak(String s) {
        if (!ttsReady || tts == null) return;

        boolean ar = hasArabic(s);
        Locale loc = ar ? new Locale("ar") : Locale.US;

        if (tts.isLanguageAvailable(loc) < TextToSpeech.LANG_AVAILABLE) {
            setStatus(ar
					  ? "صوت العربية غير مثبت."
					  : "صوت الإنجليزية غير مثبت.");
            return;
        }

        tts.setLanguage(loc);
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "JEANNE");
    }

    @Override
    public void onRequestPermissionsResult(
		int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(
            requestCode, permissions, results);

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
        if (recognizer != null) recognizer.cancel();
        if (listen != null) listen.setEnabled(true);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (recognizer != null) recognizer.destroy();

        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }

        super.onDestroy();
    }
}

