package com.Looka.jeane;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.BidiFormatter;
import android.text.Editable;
import android.text.InputType;
import android.text.NoCopySpan;
import android.text.Selection;
import android.text.SpanWatcher;
import android.text.Spanned;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.Looka.jeane.ai.AiGateway;
import com.Looka.jeane.ai.AppCheckHelper;
import com.Looka.jeane.ai.FirebaseAiGateway;
import com.Looka.jeane.comm.CommunicationHelper;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.AssistantMode;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.LanguageManager;
import com.Looka.jeane.core.SkillRegistry;
import com.Looka.jeane.core.SkillResponse;
import com.Looka.jeane.core.TtsTextSanitizer;
import com.Looka.jeane.memory.ConversationHistoryStore;
import com.Looka.jeane.memory.IdeaAndRoutineHandler;
import com.Looka.jeane.memory.IdeaInboxStore;
import com.Looka.jeane.memory.LocalMemoryStore;
import com.Looka.jeane.memory.MemoryCommandHandler;
import com.Looka.jeane.memory.QuickNotesStore;
import com.Looka.jeane.memory.RoutineStore;
import com.Looka.jeane.memory.SafFoldersStore;
import com.Looka.jeane.notify.JeanneNotificationListenerService;
import com.Looka.jeane.overlay.FloatingOrbPrefs;
import com.Looka.jeane.overlay.FloatingOrbService;
import com.Looka.jeane.skills.AppManageSkill;
import com.Looka.jeane.skills.AppMatcher;
import com.Looka.jeane.skills.ClipboardNoteSkill;
import com.Looka.jeane.skills.DailyBriefingSkill;
import com.Looka.jeane.skills.ExternalAiBridgeSkill;
import com.Looka.jeane.skills.FileSearchSkill;
import com.Looka.jeane.skills.NotificationDigestSkill;
import com.Looka.jeane.ui.ContactPickerDialog;
import com.Looka.jeane.ui.FileResultsDialog;
import com.Looka.jeane.ui.HistoryDialog;
import com.Looka.jeane.ui.IdeaInboxDialog;
import com.Looka.jeane.ui.InstalledAppsDialog;
import com.Looka.jeane.ui.JeanneOrbView;
import com.Looka.jeane.ui.MemoryManagerDialog;
import com.Looka.jeane.ui.ModePickerDialog;
import com.Looka.jeane.ui.SettingsDialog;
import com.Looka.jeane.wake.WakeWordCoordinator;
import com.Looka.jeane.wake.WakeWordPrefs;
import com.Looka.jeane.wake.WakeWordService;
import com.Looka.jeane.weather.WeatherService;
import com.Looka.jeane.widget.JeanneWidgetProvider;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

public class MainActivity extends Activity {

    private static final int AUDIO_PERMISSION = 701;
    private static final int LOCATION_PERMISSION = 702;
    private static final int CONTACTS_PERMISSION = 703;
    private static final int WAKE_AUDIO_PERMISSION = 704;
    private static final int NOTIFICATION_PERMISSION = 705;
    private static final int REQ_ADD_SAF_FOLDER = 801;
    private static final int REQ_PICK_IMAGE = 802;
    private static final int REQ_CAPTURE_IMAGE = 803;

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
    private Button appsButton;
    private Button sendButton;
    private ImageButton memoryButton;
    private ImageButton settingsButton;
    private ImageButton attachImageButton;
    private Button modeButton;
    private Button wakeButton;
    private Button langButton;
    private Button testButton;
    private boolean wakeReceiverRegistered = false;
    private boolean awaitingSystemOverlay = false;
    private boolean uiInitialized = false;
    private final ExecutorService contactsExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "jeanne-contacts");
            t.setDaemon(true);
            return t;
        }
    });
    private final ExecutorService fileSearchExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "jeanne-files");
            t.setDaemon(true);
            return t;
        }
    });
    private final BroadcastReceiver wakeStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateWakeButton(getActiveUiLanguage());
            JeanneWidgetProvider.refreshAll(context);
        }
    };

    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean isListening = false;
    private boolean didCompatibilityRetry = false;
    private boolean currentTurnUsedFallback = false;
    private String lastPartialText = null;
    private Runnable pendingRetryRunnable = null;
    private Runnable pendingDispatchRunnable = null;
    private Runnable pendingWakeIntentRunnable = null;
    private int testVoiceIndex = 0;
    private int utteranceCounter = 0;
    private String activeUtteranceId = null;

    private final SkillRegistry skillRegistry = new SkillRegistry();
    private final LanguageManager languageManager = new LanguageManager();
    private final AiGateway aiGateway = new FirebaseAiGateway();
    private final WeatherService weatherService = new WeatherService();
    private final DailyBriefingSkill dailyBriefingSkill = new DailyBriefingSkill();
    private LocalMemoryStore memoryStore;
    private QuickNotesStore quickNotesStore;
    private IdeaInboxStore ideaInboxStore;
    private RoutineStore routineStore;
    private ConversationHistoryStore historyStore;
    private SafFoldersStore safFoldersStore;

    private String pendingWeatherRaw = null;
    private AppLanguage pendingWeatherLang = null;
    private CommunicationHelper.CommRequest pendingCommRequest = null;
    private AppLanguage pendingCommLang = null;
    private FileSearchSkill.SearchRequest pendingFolderSearchAfterPick = null;
    private String pendingImagePrompt = null;
    private AppLanguage pendingImageLang = null;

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
        memoryStore = new LocalMemoryStore(this);
        quickNotesStore = new QuickNotesStore(this);
        ideaInboxStore = new IdeaInboxStore(this);
        routineStore = new RoutineStore(this);
        historyStore = new ConversationHistoryStore(this);
        safFoldersStore = new SafFoldersStore(this);
        skillRegistry.attachQuickNotesStore(quickNotesStore);
        skillRegistry.attachSafFoldersStore(safFoldersStore);
        aiGateway.setMemoryContext(memoryStore.buildAiContextSummary());

        getWindow().setStatusBarColor(BG_TOP);
        getWindow().setNavigationBarColor(BG_BOTTOM);

        makeUI();
        uiInitialized = true;
        syncWidgetState(null);
        setupSpeech();
        setupTTS();
        handleWakeIntent(getIntent());
        handleWidgetIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleWakeIntent(intent);
        handleWidgetIntent(intent);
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
        stateBadge.setText(getOrbBadgeLabel(JeanneOrbView.OrbState.IDLE, getActiveUiLanguage()));
        stateBadge.setTextSize(12);
        stateBadge.setTextColor(MUTED);
        badgeRow.addView(stateBadge);

        brandCol.addView(badgeRow);
        header.addView(brandCol, new LinearLayout.LayoutParams(0, -2, 1f));

        memoryButton = new ImageButton(this);
        memoryButton.setImageResource(R.drawable.ic_memory);
        memoryButton.setScaleType(ImageButton.ScaleType.CENTER);
        memoryButton.setContentDescription(getMemoryButtonContentDesc(getActiveUiLanguage()));
        memoryButton.setBackground(roundedBox(PILL_BG, PILL_BORDER, 1, 24));
        memoryButton.setMinimumWidth(dp(48));
        memoryButton.setMinimumHeight(dp(48));
        memoryButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openMemoryManagerDialog(getActiveUiLanguage());
            }
        });
        LinearLayout.LayoutParams memParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        memParams.rightMargin = dp(4);
        header.addView(memoryButton, memParams);

        settingsButton = new ImageButton(this);
        settingsButton.setImageResource(R.drawable.ic_settings);
        settingsButton.setScaleType(ImageButton.ScaleType.CENTER);
        settingsButton.setContentDescription(getSettingsButtonContentDesc(getActiveUiLanguage()));
        settingsButton.setBackground(roundedBox(PILL_BG, PILL_BORDER, 1, 24));
        settingsButton.setMinimumWidth(dp(48));
        settingsButton.setMinimumHeight(dp(48));
        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettingsDialog();
            }
        });
        LinearLayout.LayoutParams setParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        setParams.rightMargin = dp(4);
        header.addView(settingsButton, setParams);

        appsButton = new Button(this);
        appsButton.setText(getAppsButtonLabel(getActiveUiLanguage()));
        appsButton.setContentDescription(getAppsButtonContentDesc(getActiveUiLanguage()));
        appsButton.setAllCaps(false);
        appsButton.setTextSize(12);
        appsButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        appsButton.setTextColor(CYAN_GLOW);
        appsButton.setBackground(roundedBox(PILL_BG, PILL_BORDER, 1, 24));
        appsButton.setPadding(dp(8), 0, dp(8), 0);
        appsButton.setMinWidth(dp(48));
        appsButton.setMinHeight(dp(48));
        appsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openInstalledAppsDialog("");
            }
        });
        LinearLayout.LayoutParams appsParams = new LinearLayout.LayoutParams(-2, dp(48));
        appsParams.rightMargin = dp(4);
        header.addView(appsButton, appsParams);

        langButton = new Button(this);
        langButton.setText(getCompactLangLabel());
        langButton.setContentDescription(getLangButtonContentDesc(getActiveUiLanguage()));
        langButton.setAllCaps(false);
        langButton.setTextSize(12);
        langButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        langButton.setTextColor(ACCENT_SOFT);
        langButton.setBackground(roundedBox(PILL_BG, PILL_BORDER, 1, 24));
        langButton.setPadding(dp(8), 0, dp(8), 0);
        langButton.setMinWidth(dp(48));
        langButton.setMinHeight(dp(48));
        langButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                languageManager.cycleMode();
                langButton.setText(getCompactLangLabel());
                AppLanguage uiLang = getActiveUiLanguage();
                refreshLocalizedUi(uiLang);
                WakeWordCoordinator.updateLanguage(MainActivity.this, uiLang);
                syncWidgetState(null);
                setStatus(getLanguageModeStatus(uiLang));
            }
        });
        LinearLayout.LayoutParams langParams = new LinearLayout.LayoutParams(-2, dp(48));
        header.addView(langButton, langParams);

        root.addView(header, new LinearLayout.LayoutParams(-1, -2));

        // 2. Hero Floating Water-Droplet Orb
        orb = new JeanneOrbView(this);
        orb.setContentDescription(getTalkButtonLabel(getActiveUiLanguage()));
        orb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                orb.pulseTap();
                toggleListening();
            }
        });
        LinearLayout.LayoutParams orbParams = new LinearLayout.LayoutParams(-1, dp(208));
        orbParams.topMargin = dp(2);
        root.addView(orb, orbParams);

        // Live Status Line
        status = new TextView(this);
        status.setText("جاري تجهيز JEANNE...");
        status.setTextSize(13);
        status.setTextColor(ACCENT_SOFT);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(10), 0, dp(10), dp(6));
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        // Compact Active Mode Selector Pill
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setGravity(Gravity.CENTER);

        modeButton = new Button(this);
        modeButton.setAllCaps(false);
        modeButton.setTextSize(12);
        modeButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        modeButton.setPadding(dp(16), 0, dp(16), 0);
        modeButton.setMinWidth(dp(96));
        modeButton.setMinHeight(dp(48));
        modeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final AppLanguage uiLang = getActiveUiLanguage();
                ModePickerDialog.show(
                    MainActivity.this,
                    aiGateway.getMode(),
                    uiLang,
                    new ModePickerDialog.OnModeSelectedListener() {
                        @Override
                        public void onModeSelected(AssistantMode mode) {
                            switchAssistantMode(mode, uiLang, true);
                        }
                    }
                );
            }
        });
        LinearLayout.LayoutParams modeBtnParams = new LinearLayout.LayoutParams(-2, dp(48));
        modeBtnParams.rightMargin = dp(8);
        modeRow.addView(modeButton, modeBtnParams);
        updateModeButton(getActiveUiLanguage());

        wakeButton = new Button(this);
        wakeButton.setAllCaps(false);
        wakeButton.setTextSize(12);
        wakeButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        wakeButton.setPadding(dp(14), 0, dp(14), 0);
        wakeButton.setMinWidth(dp(88));
        wakeButton.setMinHeight(dp(48));
        wakeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleWakeWordMode();
            }
        });
        modeRow.addView(wakeButton, new LinearLayout.LayoutParams(-2, dp(48)));
        updateWakeButton(getActiveUiLanguage());

        LinearLayout.LayoutParams modeRowParams = new LinearLayout.LayoutParams(-1, -2);
        modeRowParams.bottomMargin = dp(8);
        root.addView(modeRow, modeRowParams);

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

        AppLanguage startLang = getActiveUiLanguage();
        addMessage("JEANNE", getWelcomeMessage(startLang), startLang);

        // 4. Typed Command Input Row (fallback when mic/emulator audio is unavailable)
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);

        commandInput = new EditText(this);
        commandInput.setHint(getInputHint(startLang));
        commandInput.setHintTextColor(Color.rgb(112, 136, 178));
        commandInput.setTextColor(WHITE);
        commandInput.setTextSize(14);
        commandInput.setSingleLine(true);
        commandInput.setInputType(
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        );
        commandInput.setMaxLines(1);
        commandInput.setHorizontallyScrolling(true);
        commandInput.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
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
        inputParams.rightMargin = dp(6);
        inputRow.addView(commandInput, inputParams);

        attachImageButton = new ImageButton(this);
        attachImageButton.setImageResource(R.drawable.ic_image_attach);
        attachImageButton.setScaleType(ImageButton.ScaleType.CENTER);
        attachImageButton.setContentDescription(getImageButtonContentDesc(startLang));
        attachImageButton.setBackground(roundedBox(PILL_BG, PILL_BORDER, 1, 24));
        attachImageButton.setMinimumWidth(dp(48));
        attachImageButton.setMinimumHeight(dp(48));
        attachImageButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String prompt = (commandInput != null && commandInput.getText() != null)
                    ? commandInput.getText().toString().trim()
                    : "";
                showImageSourcePicker(prompt, getActiveUiLanguage());
            }
        });
        LinearLayout.LayoutParams attachParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        attachParams.rightMargin = dp(6);
        inputRow.addView(attachImageButton, attachParams);

        sendButton = new Button(this);
        sendButton.setText(getSendButtonLabel(startLang));
        sendButton.setContentDescription(getSendButtonLabel(startLang));
        sendButton.setAllCaps(false);
        sendButton.setTextSize(13);
        sendButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        sendButton.setTextColor(WHITE);
        sendButton.setBackground(roundedBox(Color.rgb(23, 59, 111), Color.rgb(63, 136, 232), 1, 24));
        sendButton.setPadding(dp(14), 0, dp(14), 0);
        sendButton.setMinWidth(dp(64));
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
        listen.setText(getTalkButtonLabel(startLang));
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
        testButton.setText(getTestButtonLabel(startLang));
        testButton.setContentDescription(getTestButtonContentDesc(startLang));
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
        return getTestButtonLabel(getActiveUiLanguage());
    }

    private String getTestButtonLabel(AppLanguage uiLang) {
        String code = testVoiceIndex == 0 ? "AR" : (testVoiceIndex == 1 ? "EN" : "JA");
        if (uiLang == AppLanguage.ENGLISH) return "Test " + code;
        if (uiLang == AppLanguage.JAPANESE) return "音声 " + code;
        return "اختبار " + code;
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
        AppLanguage uiLang = getActiveUiLanguage();

        if (newState == JeanneOrbView.OrbState.LISTENING) {
            stateDot.setBackground(roundedBox(CYAN_GLOW, 0, 0, 6));
            stateBadge.setText(getOrbBadgeLabel(newState, uiLang));
            stateBadge.setTextColor(CYAN_GLOW);
        } else if (newState == JeanneOrbView.OrbState.THINKING) {
            stateDot.setBackground(roundedBox(Color.rgb(122, 168, 255), 0, 0, 6));
            stateBadge.setText(getOrbBadgeLabel(newState, uiLang));
            stateBadge.setTextColor(Color.rgb(156, 195, 255));
        } else if (newState == JeanneOrbView.OrbState.SPEAKING) {
            stateDot.setBackground(roundedBox(Color.rgb(112, 224, 255), 0, 0, 6));
            stateBadge.setText(getOrbBadgeLabel(newState, uiLang));
            stateBadge.setTextColor(Color.rgb(142, 232, 255));
        } else {
            stateDot.setBackground(roundedBox(ACCENT, 0, 0, 6));
            stateBadge.setText(getOrbBadgeLabel(newState, uiLang));
            stateBadge.setTextColor(MUTED);
        }

        if (listen != null) {
            boolean showStop = newState == JeanneOrbView.OrbState.LISTENING;
            listen.setBackground(primaryPillDrawable(showStop));
            if (newState == JeanneOrbView.OrbState.THINKING) {
                listen.setText(getThinkingStatus(uiLang));
            } else if (showStop) {
                listen.setText(getStopListeningLabel(uiLang));
            } else {
                listen.setText(getTalkButtonLabel(uiLang));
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
        WakeWordCoordinator.resumeIfNeeded(this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
    }

    private void submitTypedCommand() {
        if (commandInput == null) return;
        final String raw = commandInput.getText() != null
            ? commandInput.getText().toString().trim()
            : "";
        if (raw.isEmpty()) return;

        clearCommandInputSafely();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.restartInput(commandInput);
            imm.hideSoftInputFromWindow(commandInput.getWindowToken(), 0);
        }

        cancelPendingRetry();
        aiGateway.cancelActive();
        weatherService.cancelActive();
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

    private void clearCommandInputSafely() {
        if (commandInput == null) return;
        commandInput.clearComposingText();
        Editable editable = commandInput.getText();
        if (editable != null) {
            BaseInputConnection.removeComposingSpans(editable);
            Object[] spans = editable.getSpans(0, editable.length(), Object.class);
            if (spans != null) {
                for (int i = 0; i < spans.length; i++) {
                    Object span = spans[i];
                    if (span instanceof TextWatcher
                            || span instanceof SpanWatcher
                            || span instanceof NoCopySpan) {
                        continue;
                    }
                    int flags = editable.getSpanFlags(span);
                    if ((flags & Spanned.SPAN_POINT_MARK_MASK) == Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) {
                        editable.removeSpan(span);
                    }
                }
            }
            Selection.removeSelection(editable);
            if (editable.length() > 0) {
                editable.delete(0, editable.length());
            }
        } else {
            commandInput.setText("");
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
                WakeWordCoordinator.resumeIfNeeded(MainActivity.this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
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
                    WakeWordCoordinator.resumeIfNeeded(MainActivity.this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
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
                                    if (utteranceId != null && utteranceId.equals(activeUtteranceId)) {
                                        activeUtteranceId = null;
                                        if (!isListening) {
                                            applyOrbState(JeanneOrbView.OrbState.IDLE);
                                            WakeWordCoordinator.resumeIfNeeded(MainActivity.this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
                                        }
                                    }
                                }
                            });
                        }

                        @Override
                        public void onError(final String utteranceId) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (utteranceId != null && utteranceId.equals(activeUtteranceId)) {
                                        activeUtteranceId = null;
                                        if (!isListening) {
                                            applyOrbState(JeanneOrbView.OrbState.IDLE);
                                            WakeWordCoordinator.resumeIfNeeded(MainActivity.this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
                                        }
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
            awaitingSystemOverlay = true;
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
        weatherService.cancelActive();
        WakeWordCoordinator.pauseIfNeeded(this);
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
            WakeWordCoordinator.resumeIfNeeded(this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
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
        executeCommandInternal(raw, 0, 0);
    }

    private void executeCommandInternal(final String raw, final int aliasDepth) {
        executeCommandInternal(raw, aliasDepth, 0);
    }

    private void executeCommandInternal(final String raw, final int aliasDepth, final int routineDepth) {
        final AppLanguage replyLang = languageManager.resolveReplyLanguage(raw);
        String normalized = CommandText.normalize(raw);

        if (isClearChatCommand(normalized)) {
            clearCurrentConversation(replyLang, raw);
            return;
        }

        if (isJeanneSettingsCommand(normalized)) {
            aiGateway.cancelActive();
            weatherService.cancelActive();
            if (WakeWordCoordinator.isDeviceLocked(this)) {
                runAfterUnlock(new Runnable() {
                    @Override
                    public void run() {
                        openSettingsDialog();
                    }
                }, replyLang);
            } else {
                String reply = replyLang == AppLanguage.ENGLISH
                    ? "Opening JEANNE settings."
                    : (replyLang == AppLanguage.JAPANESE
                        ? "JEANNEの設定を開きます。"
                        : "حاضر، أفتح إعدادات JEANNE.");
                addMessage("JEANNE", reply, replyLang);
                setStatus(getLastCommandStatus(replyLang, raw));
                speak(reply, replyLang);
                openSettingsDialog();
            }
            return;
        }

        if (isAnalyzeImageCommand(normalized)) {
            aiGateway.cancelActive();
            weatherService.cancelActive();
            final String extraPrompt = extractAnalyzeImagePrompt(raw, normalized);
            if (WakeWordCoordinator.isDeviceLocked(this)) {
                runAfterUnlock(new Runnable() {
                    @Override
                    public void run() {
                        showImageSourcePicker(extraPrompt, replyLang);
                    }
                }, replyLang);
            } else {
                showImageSourcePicker(extraPrompt, replyLang);
            }
            return;
        }

        if (memoryStore != null) {
            MemoryCommandHandler.MemoryResult memResult =
                MemoryCommandHandler.handle(memoryStore, raw, normalized, replyLang);
            if (memResult != null) {
                aiGateway.cancelActive();
                weatherService.cancelActive();
                if (memResult.memoryChanged) {
                    aiGateway.setMemoryContext(memoryStore.buildAiContextSummary());
                }
                addMessage("JEANNE", memResult.reply, replyLang);
                setStatus(getLastCommandStatus(replyLang, raw));
                speak(memResult.reply, replyLang);
                if (memResult.openManager) {
                    if (WakeWordCoordinator.isDeviceLocked(this)) {
                        runAfterUnlock(new Runnable() {
                            @Override
                            public void run() {
                                openMemoryManagerDialog(replyLang);
                            }
                        }, replyLang);
                    } else {
                        openMemoryManagerDialog(replyLang);
                    }
                }
                return;
            }

            if (aliasDepth == 0) {
                String mappedCommand = memoryStore.resolveAlias(normalized);
                if (mappedCommand != null && !mappedCommand.isEmpty()) {
                    executeCommandInternal(mappedCommand, 1);
                    return;
                }
            }
        }

        AssistantMode switchedMode = AssistantMode.parseSwitchCommand(normalized);
        if (switchedMode != null) {
            aiGateway.cancelActive();
            weatherService.cancelActive();
            switchAssistantMode(switchedMode, replyLang, true);
            return;
        }

        final IdeaAndRoutineHandler.ActionResult irResult = IdeaAndRoutineHandler.handle(
            ideaInboxStore, routineStore, raw, normalized, routineDepth, replyLang
        );
        if (irResult != null) {
            aiGateway.cancelActive();
            weatherService.cancelActive();
            dailyBriefingSkill.cancelActive();
            if (irResult.sensitiveWhenLocked && WakeWordCoordinator.isDeviceLocked(this)) {
                runAfterUnlock(new Runnable() {
                    @Override
                    public void run() {
                        handleIdeaOrRoutineResult(irResult, raw, replyLang, routineDepth);
                    }
                }, replyLang);
            } else {
                handleIdeaOrRoutineResult(irResult, raw, replyLang, routineDepth);
            }
            return;
        }

        final CommunicationHelper.CommRequest commReq = CommunicationHelper.parse(raw, normalized);
        if (commReq != null) {
            aiGateway.cancelActive();
            weatherService.cancelActive();
            if (WakeWordCoordinator.isDeviceLocked(this)) {
                runAfterUnlock(new Runnable() {
                    @Override
                    public void run() {
                        handleCommunicationRequest(commReq, replyLang);
                    }
                }, replyLang);
            } else {
                handleCommunicationRequest(commReq, replyLang);
            }
            return;
        }

        if (DailyBriefingSkill.isBriefingCommand(normalized)) {
            aiGateway.cancelActive();
            weatherService.cancelActive();
            dailyBriefingSkill.buildBriefing(
                this,
                memoryStore,
                weatherService,
                replyLang,
                new DailyBriefingSkill.BriefingCallback() {
                    @Override
                    public void onReady(String briefingText, AppLanguage language) {
                        if (isFinishing() || isDestroyed()) return;
                        addMessage("JEANNE", briefingText, language);
                        setStatus(getLastCommandStatus(language, raw));
                        speak(briefingText, language);
                    }
                }
            );
            return;
        }

        if (WakeWordCoordinator.isDeviceLocked(this)
                && skillRegistry.isSensitiveWhenLocked(this, raw, normalized)) {
            aiGateway.cancelActive();
            weatherService.cancelActive();
            dailyBriefingSkill.cancelActive();
            runAfterUnlock(new Runnable() {
                @Override
                public void run() {
                    dispatchLocalSkillNow(raw, replyLang);
                }
            }, replyLang);
            return;
        }

        if (dispatchLocalSkillNow(raw, replyLang)) {
            return;
        }

        if (WeatherService.isWeatherCommand(normalized)) {
            aiGateway.cancelActive();
            dailyBriefingSkill.cancelActive();
            handleWeatherRequest(raw, replyLang);
            return;
        }

        if (memoryStore != null && MemoryCommandHandler.captureImplicitPreference(memoryStore, raw)) {
            aiGateway.setMemoryContext(memoryStore.buildAiContextSummary());
        }

        weatherService.cancelActive();
        dailyBriefingSkill.cancelActive();
        askAiAndReply(raw, raw, replyLang);
    }

    private void askAiAndReply(
        final String promptForAi,
        final String displayCommand,
        final AppLanguage replyLang
    ) {
        askAiAndReply(promptForAi, displayCommand, replyLang, null);
    }

    private void askAiAndReply(
        final String promptForAi,
        final String displayCommand,
        final AppLanguage replyLang,
        final String savePolishedIdeaId
    ) {
        applyOrbState(JeanneOrbView.OrbState.THINKING);
        setStatus(getThinkingStatus(replyLang));
        aiGateway.ask(promptForAi, replyLang, new AiGateway.AiCallback() {
            @Override
            public void onSuccess(String replyText, AppLanguage actualReplyLanguage) {
                if (isFinishing() || isDestroyed()) return;
                AppLanguage lang = actualReplyLanguage != null ? actualReplyLanguage : replyLang;
                if (savePolishedIdeaId != null && ideaInboxStore != null) {
                    ideaInboxStore.updatePolishedText(savePolishedIdeaId, replyText);
                }
                addMessage("JEANNE", replyText, lang);
                setStatus(getLastReplyStatus(lang, displayCommand));
                speak(replyText, lang);
            }

            @Override
            public void onError(String userMessage) {
                if (isFinishing() || isDestroyed()) return;
                addMessage("JEANNE", userMessage, replyLang);
                setStatus(userMessage);
                if (!isListening) {
                    applyOrbState(JeanneOrbView.OrbState.IDLE);
                    WakeWordCoordinator.resumeIfNeeded(MainActivity.this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
                }
            }
        });
    }

    private void handleIdeaOrRoutineResult(
        final IdeaAndRoutineHandler.ActionResult result,
        final String raw,
        final AppLanguage replyLang,
        final int routineDepth
    ) {
        addMessage("JEANNE", result.reply, replyLang);
        setStatus(getLastCommandStatus(replyLang, raw));
        speak(result.reply, replyLang);

        if (result.openIdeaInbox && ideaInboxStore != null) {
            IdeaInboxDialog.show(this, ideaInboxStore, replyLang, new IdeaInboxDialog.IdeaInboxListener() {
                @Override
                public void onStatus(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        setStatus(message);
                    }
                }

                @Override
                public void onPolishRequested(IdeaInboxStore.IdeaEntry entry) {
                    if (isFinishing() || isDestroyed() || entry == null) return;
                    String prompt = IdeaAndRoutineHandler.buildPolishPrompt(entry.rawText, replyLang);
                    askAiAndReply(prompt, entry.title, replyLang, entry.id);
                }
            });
            return;
        }
        if (result.openHistory && historyStore != null) {
            HistoryDialog.show(this, historyStore, replyLang, new HistoryDialog.OnStatusListener() {
                @Override
                public void onStatus(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        setStatus(message);
                    }
                }
            });
            return;
        }
        if (result.polishAiPrompt != null && !result.polishAiPrompt.isEmpty()) {
            askAiAndReply(result.polishAiPrompt, raw, replyLang, result.polishIdeaId);
            return;
        }
        if (result.routineSteps != null && !result.routineSteps.isEmpty()) {
            runRoutineStepsSequentially(result.routineSteps, routineDepth + 1, replyLang);
        }
    }

    private void runRoutineStepsSequentially(
        final List<String> steps,
        final int nextRoutineDepth,
        final AppLanguage lang
    ) {
        boolean locked = WakeWordCoordinator.isDeviceLocked(this);
        for (int i = 0; i < steps.size(); i++) {
            final String step = steps.get(i);
            String stepNorm = CommandText.normalize(step);
            if (locked && skillRegistry.isSensitiveWhenLocked(this, step, stepNorm)) {
                runAfterUnlock(new Runnable() {
                    @Override
                    public void run() {
                        executeCommandInternal(step, 0, nextRoutineDepth);
                    }
                }, lang);
                return;
            }
            executeCommandInternal(step, 0, nextRoutineDepth);
        }
    }

    private void handleCommunicationRequest(
        final CommunicationHelper.CommRequest req,
        final AppLanguage lang
    ) {
        if (req.isPhoneNumber
                || (req.type == CommunicationHelper.ActionType.SMS && req.recipient.isEmpty())) {
            launchCommunicationIntent(req, req.recipient, req.phoneNumber, lang);
            return;
        }

        if (!CommunicationHelper.hasContactsPermission(this)) {
            pendingCommRequest = req;
            pendingCommLang = lang;
            applyOrbState(JeanneOrbView.OrbState.IDLE);
            String askMsg = lang == AppLanguage.ENGLISH
                ? "Allow Contacts permission to look up " + req.recipient + "."
                : (lang == AppLanguage.JAPANESE
                    ? req.recipient + "を検索するため、連絡先の許可をお願いします。"
                    : "اسمح بإذن جهات الاتصال للبحث عن " + req.recipient + ".");
            addMessage("JEANNE", askMsg, lang);
            setStatus(askMsg);
            awaitingSystemOverlay = true;
            requestPermissions(
                new String[]{Manifest.permission.READ_CONTACTS},
                CONTACTS_PERMISSION
            );
            return;
        }

        final String searchingMsg = lang == AppLanguage.ENGLISH
            ? "Searching contacts for " + req.recipient + "..."
            : (lang == AppLanguage.JAPANESE
                ? "「" + req.recipient + "」を連絡先から検索しています..."
                : "أبحث في جهات الاتصال عن " + req.recipient + "...");
        setStatus(searchingMsg);

        contactsExecutor.execute(new Runnable() {
            @Override
            public void run() {
                final List<CommunicationHelper.ContactMatch> matches =
                    CommunicationHelper.findContacts(getApplicationContext(), req.recipient);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        if (matches.isEmpty()) {
                            String notFound = lang == AppLanguage.ENGLISH
                                ? "I couldn't find a contact named \"" + req.recipient + "\". You can also say the phone number directly."
                                : (lang == AppLanguage.JAPANESE
                                    ? "「" + req.recipient + "」という連絡先は見つかりませんでした。電話番号を直接伝えても大丈夫です。"
                                    : "لم أجد جهة اتصال باسم \"" + req.recipient + "\". يمكنك أيضاً قول رقم الهاتف مباشرة.");
                            addMessage("JEANNE", notFound, lang);
                            setStatus(notFound);
                            speak(notFound, lang);
                            return;
                        }

                        if (matches.size() == 1) {
                            CommunicationHelper.ContactMatch only = matches.get(0);
                            launchCommunicationIntent(req, only.displayName, only.phoneNumber, lang);
                            return;
                        }

                        String chooseMsg = lang == AppLanguage.ENGLISH
                            ? "Found " + matches.size() + " contacts matching \"" + req.recipient + "\". Please choose one."
                            : (lang == AppLanguage.JAPANESE
                                ? "「" + req.recipient + "」に一致する連絡先が" + matches.size() + "件見つかりました。選んでください。"
                                : "وجدت " + matches.size() + " جهات اتصال مطابقة لـ \"" + req.recipient + "\"، اختر واحدة.");
                        addMessage("JEANNE", chooseMsg, lang);
                        setStatus(chooseMsg);
                        speak(chooseMsg, lang);
                        ContactPickerDialog.show(
                            MainActivity.this,
                            req.type,
                            req.recipient,
                            matches,
                            lang,
                            new ContactPickerDialog.OnContactSelectedListener() {
                                @Override
                                public void onContactSelected(CommunicationHelper.ContactMatch match) {
                                    if (isFinishing() || isDestroyed()) return;
                                    launchCommunicationIntent(req, match.displayName, match.phoneNumber, lang);
                                }
                            }
                        );
                    }
                });
            }
        });
    }

    private void launchCommunicationIntent(
        CommunicationHelper.CommRequest req,
        String displayName,
        String phoneNumber,
        AppLanguage lang
    ) {
        String label = (displayName != null && !displayName.isEmpty()) ? displayName : phoneNumber;
        if (req.type == CommunicationHelper.ActionType.CALL) {
            boolean opened = CommunicationHelper.openDialer(this, phoneNumber);
            String reply;
            if (lang == AppLanguage.ENGLISH) {
                reply = opened ? ("Opening the dialer to call " + label + ".") : "Couldn't open the phone dialer.";
            } else if (lang == AppLanguage.JAPANESE) {
                reply = opened ? (label + "に電話をかける画面を開きます。") : "電話アプリを開けませんでした。";
            } else {
                reply = opened ? ("حاضر، أفتح لوحة الاتصال لـ " + label + ".") : "تعذر فتح تطبيق الهاتف.";
            }
            addMessage("JEANNE", reply, lang);
            setStatus(reply);
            speak(reply, lang);
            return;
        }

        boolean opened = CommunicationHelper.openSmsComposer(this, phoneNumber, req.messageBody);
        String reply;
        if (lang == AppLanguage.ENGLISH) {
            if (!opened) {
                reply = "Couldn't open the messages app.";
            } else if (label.isEmpty()) {
                reply = "Opening your SMS message ready to send.";
            } else {
                reply = "Preparing a message to " + label + " ready to send.";
            }
        } else if (lang == AppLanguage.JAPANESE) {
            if (!opened) {
                reply = "メッセージアプリを開けませんでした。";
            } else if (label.isEmpty()) {
                reply = "メッセージ作成画面を開きます。";
            } else {
                reply = label + "へのメッセージ画面を開きます。";
            }
        } else {
            if (!opened) {
                reply = "تعذر فتح تطبيق الرسائل.";
            } else if (label.isEmpty()) {
                reply = "أفتح تطبيق الرسائل مع النص جاهزاً للإرسال.";
            } else {
                reply = "أجهّز رسالة نصية إلى " + label + " جاهزة للإرسال.";
            }
        }
        addMessage("JEANNE", reply, lang);
        setStatus(reply);
        speak(reply, lang);
    }

    private void openInstalledAppsDialog(String initialQuery) {
        final AppLanguage uiLang = getActiveUiLanguage();
        InstalledAppsDialog.show(this, initialQuery, uiLang, new InstalledAppsDialog.OnAppLaunchedListener() {
            @Override
            public void onAppLaunched(String appLabel, boolean opened) {
                if (isFinishing() || isDestroyed()) return;
                String msg;
                if (uiLang == AppLanguage.ENGLISH) {
                    msg = opened ? ("Opening " + appLabel + ".") : ("Couldn't open " + appLabel + ".");
                } else if (uiLang == AppLanguage.JAPANESE) {
                    msg = opened ? (appLabel + "を開きます。") : (appLabel + "を開けませんでした。");
                } else {
                    msg = opened ? ("حاضر، أفتح " + appLabel + ".") : ("تعذر فتح " + appLabel + ".");
                }
                addMessage("JEANNE", msg, uiLang);
                setStatus(msg);
                if (opened) {
                    speak(msg, uiLang);
                }
            }
        });
    }

    private void refreshLocalizedUi(AppLanguage uiLang) {
        if (memoryButton != null) {
            memoryButton.setContentDescription(getMemoryButtonContentDesc(uiLang));
        }
        if (settingsButton != null) {
            settingsButton.setContentDescription(getSettingsButtonContentDesc(uiLang));
        }
        if (appsButton != null) {
            appsButton.setText(getAppsButtonLabel(uiLang));
            appsButton.setContentDescription(getAppsButtonContentDesc(uiLang));
        }
        if (langButton != null) {
            langButton.setContentDescription(getLangButtonContentDesc(uiLang));
        }
        if (orb != null) {
            orb.setContentDescription(getTalkButtonLabel(uiLang));
        }
        if (commandInput != null) {
            commandInput.setHint(getInputHint(uiLang));
        }
        if (attachImageButton != null) {
            attachImageButton.setContentDescription(getImageButtonContentDesc(uiLang));
        }
        if (sendButton != null) {
            String sendText = getSendButtonLabel(uiLang);
            sendButton.setText(sendText);
            sendButton.setContentDescription(sendText);
        }
        if (testButton != null) {
            testButton.setText(getTestButtonLabel(uiLang));
            testButton.setContentDescription(getTestButtonContentDesc(uiLang));
        }
        updateModeButton(uiLang);
        updateWakeButton(uiLang);
        applyOrbState(orb != null ? orb.getState() : JeanneOrbView.OrbState.IDLE);
    }

    private String getAppsButtonLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Apps";
        if (lang == AppLanguage.JAPANESE) return "アプリ";
        return "التطبيقات";
    }

    private String getAppsButtonContentDesc(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Search installed apps";
        if (lang == AppLanguage.JAPANESE) return "インストール済みアプリを検索";
        return "البحث في التطبيقات المثبتة";
    }

    private String getLangButtonContentDesc(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Switch language mode";
        if (lang == AppLanguage.JAPANESE) return "言語モードを切り替え";
        return "تبديل وضع اللغة";
    }

    private String getLanguageModeStatus(AppLanguage uiLang) {
        if (languageManager.isAutoMode()) {
            if (uiLang == AppLanguage.ENGLISH) return "Language mode: Auto (AR / EN / 日本語)";
            if (uiLang == AppLanguage.JAPANESE) return "言語モード: 自動検出 (AR / EN / 日本語)";
            return "وضع اللغة: تعرّف تلقائي (عربي / EN / 日本語)";
        }
        String name = languageManager.getManualLanguage().getDisplayName();
        if (uiLang == AppLanguage.ENGLISH) return "Language mode: " + name;
        if (uiLang == AppLanguage.JAPANESE) return "言語モード: " + name;
        return "وضع اللغة: " + name;
    }

    private String getWelcomeMessage(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            return "Hi Looka! Speak or type any question or command — e.g., Open Chrome, Apps, or ask anything in Arabic, English, or Japanese.";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "こんにちはLooka！何でも話しかけるか入力してください。「Chromeを開いて」や「アプリ一覧」、質問にも対応しています。";
        }
        return "مرحباً Looka! تحدّث أو اكتب أي سؤال أو أمر — مثل: افتح كروم، التطبيقات، أو اسألني أي شيء بالعربية أو الإنجليزية أو اليابانية.";
    }

    private String getInputHint(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Type a command... (AR / EN / 日本語)";
        if (lang == AppLanguage.JAPANESE) return "コマンドを入力... (AR / EN / 日本語)";
        return "اكتب أمراً هنا… (عربي / EN / 日本語)";
    }

    private String getSendButtonLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Send";
        if (lang == AppLanguage.JAPANESE) return "送信";
        return "إرسال";
    }

    private String getTalkButtonLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Talk to JEANNE";
        if (lang == AppLanguage.JAPANESE) return "JEANNEに話す";
        return "تحدث مع JEANNE";
    }

    private String getStopListeningLabel(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Stop listening";
        if (lang == AppLanguage.JAPANESE) return "停止";
        return "إيقاف الاستماع";
    }

    private String getTestButtonContentDesc(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Test voice in Arabic, English, and Japanese";
        if (lang == AppLanguage.JAPANESE) return "アラビア語・英語・日本語の音声テスト";
        return "اختبار الصوت بالعربية والإنجليزية واليابانية";
    }

    private String getOrbBadgeLabel(JeanneOrbView.OrbState state, AppLanguage lang) {
        if (state == JeanneOrbView.OrbState.LISTENING) {
            if (lang == AppLanguage.ENGLISH) return "Listening";
            if (lang == AppLanguage.JAPANESE) return "聞いています";
            return "أستمع إليك";
        }
        if (state == JeanneOrbView.OrbState.THINKING) {
            if (lang == AppLanguage.ENGLISH) return "Thinking...";
            if (lang == AppLanguage.JAPANESE) return "考えています...";
            return "أفكّر...";
        }
        if (state == JeanneOrbView.OrbState.SPEAKING) {
            if (lang == AppLanguage.ENGLISH) return "Speaking";
            if (lang == AppLanguage.JAPANESE) return "話しています";
            return "أتحدّث";
        }
        if (lang == AppLanguage.ENGLISH) return "Ready";
        if (lang == AppLanguage.JAPANESE) return "待機中";
        return "جاهزة";
    }

    private String getLastCommandStatus(AppLanguage lang, String raw) {
        if (lang == AppLanguage.ENGLISH) return "Last command (" + lang.getDisplayName() + "): " + raw;
        if (lang == AppLanguage.JAPANESE) return "最後のコマンド (" + lang.getDisplayName() + "): " + raw;
        return "آخر أمر (" + lang.getDisplayName() + "): " + raw;
    }

    private String getLastReplyStatus(AppLanguage lang, String raw) {
        if (lang == AppLanguage.ENGLISH) return "Last reply (" + lang.getDisplayName() + "): " + raw;
        if (lang == AppLanguage.JAPANESE) return "最後の応答 (" + lang.getDisplayName() + "): " + raw;
        return "آخر رد (" + lang.getDisplayName() + "): " + raw;
    }

    private AppLanguage getActiveUiLanguage() {
        AppLanguage manual = languageManager.getManualLanguage();
        if (manual != null) return manual;
        AppLanguage detected = languageManager.getLastDetected();
        return detected != null ? detected : AppLanguage.ARABIC;
    }

    private String getMemoryButtonContentDesc(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Manage local memory";
        if (lang == AppLanguage.JAPANESE) return "ローカルメモリ管理";
        return "إدارة الذاكرة المحلية";
    }

    private String getModeButtonLabel(AssistantMode mode, AppLanguage lang) {
        String badge = mode.getShortBadge(lang);
        if (lang == AppLanguage.ENGLISH) return "Mode: " + badge + " ▾";
        if (lang == AppLanguage.JAPANESE) return "モード: " + badge + " ▾";
        return "الوضع: " + badge + " ▾";
    }

    private void updateModeButton(AppLanguage lang) {
        if (modeButton == null) return;
        AssistantMode active = aiGateway.getMode();
        if (active == null) active = AssistantMode.NORMAL;
        modeButton.setText(getModeButtonLabel(active, lang));
        modeButton.setContentDescription(active.getDisplayName(lang));
        boolean specialized = active != AssistantMode.NORMAL;
        modeButton.setTextColor(specialized ? CYAN_GLOW : ACCENT_SOFT);
        modeButton.setBackground(roundedBox(
            specialized ? Color.rgb(18, 46, 88) : PILL_BG,
            specialized ? CYAN_GLOW : PILL_BORDER,
            1,
            24
        ));
    }

    private void switchAssistantMode(AssistantMode mode, AppLanguage lang, boolean speakReply) {
        AssistantMode target = mode != null ? mode : AssistantMode.NORMAL;
        aiGateway.setMode(target);
        updateModeButton(lang);
        String reply = target.getSwitchReply(lang);
        addMessage("JEANNE", reply, lang);
        setStatus(target.getDisplayName(lang));
        syncWidgetState(null);
        if (speakReply) {
            speak(reply, lang);
        }
    }

    private void openMemoryManagerDialog(final AppLanguage lang) {
        if (memoryStore == null) return;
        final AppLanguage uiLang = lang != null ? lang : getActiveUiLanguage();
        MemoryManagerDialog.show(
            this,
            memoryStore,
            uiLang,
            new MemoryManagerDialog.OnMemoryChangedListener() {
                @Override
                public void onMemoryChanged() {
                    if (isFinishing() || isDestroyed()) return;
                    aiGateway.setMemoryContext(memoryStore.buildAiContextSummary());
                    if (uiLang == AppLanguage.ENGLISH) {
                        setStatus("Local memory updated and synced.");
                    } else if (uiLang == AppLanguage.JAPANESE) {
                        setStatus("ローカルメモリを更新して同期しました。");
                    } else {
                        setStatus("تم تحديث الذاكرة المحلية ومزامنتها.");
                    }
                }
            }
        );
    }

    private void handleWeatherRequest(final String raw, final AppLanguage replyLang) {
        final String city = WeatherService.extractCityQuery(raw);
        WeatherService.WeatherCallback weatherCallback = new WeatherService.WeatherCallback() {
            @Override
            public void onSuccess(String reportText, AppLanguage actualLang) {
                if (isFinishing() || isDestroyed()) return;
                AppLanguage lang = actualLang != null ? actualLang : replyLang;
                addMessage("JEANNE", reportText, lang);
                setStatus("آخر طقس (" + lang.getDisplayName() + "): " + raw);
                speak(reportText, lang);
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
        };

        if (!city.isEmpty()) {
            applyOrbState(JeanneOrbView.OrbState.THINKING);
            setStatus(replyLang == AppLanguage.ENGLISH
                ? "Checking weather for " + city + "..."
                : (replyLang == AppLanguage.JAPANESE
                    ? city + "の天気を調べています..."
                    : "أتحقق من طقس " + city + "..."));
            weatherService.fetchWeatherForCity(city, replyLang, weatherCallback);
            return;
        }

        if (WeatherService.hasLocationPermission(this)) {
            applyOrbState(JeanneOrbView.OrbState.THINKING);
            setStatus(replyLang == AppLanguage.ENGLISH
                ? "Checking weather for your location..."
                : (replyLang == AppLanguage.JAPANESE
                    ? "現在地の天気を調べています..."
                    : "أتحقق من الطقس في موقعك الحالي..."));
            weatherService.fetchWeatherForCurrentLocation(this, replyLang, weatherCallback);
            return;
        }

        pendingWeatherRaw = raw;
        pendingWeatherLang = replyLang;
        applyOrbState(JeanneOrbView.OrbState.IDLE);
        String askPermMsg = replyLang == AppLanguage.ENGLISH
            ? "Allow location permission to check weather where you are."
            : (replyLang == AppLanguage.JAPANESE
                ? "現在地の天気を取得するため、位置情報を許可してください。"
                : "اسمح بإذن الموقع لمعرفة حالة الطقس في مكانك.");
        setStatus(askPermMsg);
        awaitingSystemOverlay = true;
        requestPermissions(
            new String[]{
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            },
            LOCATION_PERMISSION
        );
    }

    private void addMessage(String sender, String message, AppLanguage language) {
        boolean isUser = sender.equals("YOU");
        if (historyStore != null && ("YOU".equals(sender) || "JEANNE".equals(sender))) {
            historyStore.recordMessage(sender, message, language);
        }
        if (uiInitialized && "JEANNE".equals(sender) && message != null && !message.trim().isEmpty()) {
            syncWidgetState(message);
        }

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
            WakeWordCoordinator.resumeIfNeeded(this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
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
            WakeWordCoordinator.resumeIfNeeded(this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
            return;
        }

        String spokenText = TtsTextSanitizer.sanitize(s, target);
        if (spokenText.isEmpty()) {
            applyOrbState(JeanneOrbView.OrbState.IDLE);
            WakeWordCoordinator.resumeIfNeeded(this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
            return;
        }

        activeUtteranceId = "JEANNE_" + (++utteranceCounter);
        WakeWordCoordinator.pauseIfNeeded(this);
        applyOrbState(JeanneOrbView.OrbState.SPEAKING);
        tts.setLanguage(target.getTtsLocale());
        tts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, activeUtteranceId);
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode, String[] permissions, int[] results
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        awaitingSystemOverlay = false;

        if (requestCode == AUDIO_PERMISSION &&
                results.length > 0 &&
                results[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else if (requestCode == AUDIO_PERMISSION) {
            setStatus("اسمح باستخدام الميكروفون أولاً.");
        } else if (requestCode == LOCATION_PERMISSION) {
            boolean granted = false;
            if (results != null) {
                for (int i = 0; i < results.length; i++) {
                    if (results[i] == PackageManager.PERMISSION_GRANTED) {
                        granted = true;
                        break;
                    }
                }
            }
            String weatherRaw = pendingWeatherRaw;
            AppLanguage weatherLang = pendingWeatherLang != null ? pendingWeatherLang : AppLanguage.ARABIC;
            pendingWeatherRaw = null;
            pendingWeatherLang = null;
            if (granted && weatherRaw != null) {
                handleWeatherRequest(weatherRaw, weatherLang);
            } else if (!granted) {
                String deniedMsg = weatherLang == AppLanguage.ENGLISH
                    ? "Location denied. You can still ask with a city name, e.g., \"weather in Paris\"."
                    : (weatherLang == AppLanguage.JAPANESE
                        ? "位置情報が拒否されました。「東京の天気」のように都市名で聞けます。"
                        : "تم رفض إذن الموقع. يمكنك سؤالي باسم المدينة مثل: الطقس في الجزائر.");
                addMessage("JEANNE", deniedMsg, weatherLang);
                setStatus(deniedMsg);
            }
        } else if (requestCode == CONTACTS_PERMISSION) {
            boolean granted = results != null && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED;
            CommunicationHelper.CommRequest req = pendingCommRequest;
            AppLanguage commLang = pendingCommLang != null ? pendingCommLang : AppLanguage.ARABIC;
            pendingCommRequest = null;
            pendingCommLang = null;
            if (granted && req != null) {
                handleCommunicationRequest(req, commLang);
            } else if (!granted) {
                String deniedMsg = commLang == AppLanguage.ENGLISH
                    ? "Contacts permission denied. You can still call or text by saying the phone number directly."
                    : (commLang == AppLanguage.JAPANESE
                        ? "連絡先が拒否されました。電話番号を直接言えば電話・SMS画面を開けます。"
                        : "تم رفض إذن جهات الاتصال. يمكنك الاتصال أو إرسال رسالة بذكر الرقم مباشرة.");
                addMessage("JEANNE", deniedMsg, commLang);
                setStatus(deniedMsg);
            }
        } else if (requestCode == WAKE_AUDIO_PERMISSION) {
            boolean granted = results != null && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                continueEnableWakeWord();
            } else {
                AppLanguage uiLang = getActiveUiLanguage();
                String msg = uiLang == AppLanguage.ENGLISH
                    ? "Microphone permission is required for wake-word listening."
                    : (uiLang == AppLanguage.JAPANESE
                        ? "ウェイクワード待機にはマイクの許可が必要です。"
                        : "يلزم إذن الميكروفون لتفعيل الاستماع الدائم لكلمة التنبيه.");
                setStatus(msg);
                updateWakeButton(uiLang);
            }
        } else if (requestCode == NOTIFICATION_PERMISSION) {
            boolean granted = results != null && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED;
            startWakeWordNow(granted);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        awaitingSystemOverlay = false;
        if (!wakeReceiverRegistered) {
            IntentFilter filter = new IntentFilter(WakeWordService.ACTION_STATE_CHANGED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(wakeStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(wakeStateReceiver, filter);
            }
            wakeReceiverRegistered = true;
        }
        updateWakeButton(getActiveUiLanguage());
        FloatingOrbService.sendHide(this);
    }

    @Override
    protected void onPause() {
        if (wakeReceiverRegistered) {
            try {
                unregisterReceiver(wakeStateReceiver);
            } catch (RuntimeException ignored) {}
            wakeReceiverRegistered = false;
        }
        cancelPendingRetry();
        isListening = false;
        lastPartialText = null;
        activeUtteranceId = null;
        if (recognizer != null) recognizer.cancel();
        if (listen != null) listen.setEnabled(true);
        applyOrbState(JeanneOrbView.OrbState.IDLE);
        if (!awaitingSystemOverlay) {
            WakeWordCoordinator.applyLockScreenWakeFlags(this, false);
            WakeWordCoordinator.sendResumeIfEnabled(this);
            FloatingOrbService.sendShow(this);
        }
        super.onPause();
    }

    private void toggleWakeWordMode() {
        AppLanguage uiLang = getActiveUiLanguage();
        if (WakeWordPrefs.isEnabled(this) || WakeWordService.isRunning()) {
            WakeWordService.stopService(this);
            updateWakeButton(uiLang);
            JeanneWidgetProvider.refreshAll(this);
            String offMsg = uiLang == AppLanguage.ENGLISH
                ? "Wake word listening stopped."
                : (uiLang == AppLanguage.JAPANESE
                    ? "ウェイクワード待機を停止しました。"
                    : "تم إيقاف الاستماع الدائم لكلمة التنبيه.");
            setStatus(offMsg);
            return;
        }
        continueEnableWakeWord();
    }

    private void continueEnableWakeWord() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            awaitingSystemOverlay = true;
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO},
                WAKE_AUDIO_PERMISSION
            );
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            awaitingSystemOverlay = true;
            requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS},
                NOTIFICATION_PERMISSION
            );
            return;
        }

        startWakeWordNow(true);
    }

    private void startWakeWordNow(boolean notificationsAllowed) {
        AppLanguage uiLang = getActiveUiLanguage();
        boolean started = WakeWordService.startService(this, uiLang);
        if (isListening || activeUtteranceId != null) {
            WakeWordCoordinator.sendPause(this);
        }
        updateWakeButton(uiLang);
        JeanneWidgetProvider.refreshAll(this);
        if (!started) {
            String err = uiLang == AppLanguage.ENGLISH
                ? "Couldn't start wake-word service."
                : (uiLang == AppLanguage.JAPANESE
                    ? "ウェイクワードサービスを開始できませんでした。"
                    : "تعذر تشغيل خدمة الاستماع الدائم.");
            setStatus(err);
            return;
        }
        if (uiLang == AppLanguage.ENGLISH) {
            setStatus(notificationsAllowed
                ? "Wake word ON — say \"JEANNE\" anytime."
                : "Wake word ON (notifications hidden).");
        } else if (uiLang == AppLanguage.JAPANESE) {
            setStatus(notificationsAllowed
                ? "待機モード ON —「ジャンヌ」と呼びかけてください。"
                : "待機モード ON（通知は非表示です）。");
        } else {
            setStatus(notificationsAllowed
                ? "تم تفعيل الاستماع الدائم — قل «جين» أو «JEANNE» في أي وقت."
                : "تم تفعيل الاستماع الدائم (الإشعار مخفي لعدم منح الإذن).");
        }
        WakeWordCoordinator.maybeShowBatteryOptimizationHint(this, uiLang);
    }

    private boolean dispatchLocalSkillNow(String raw, AppLanguage replyLang) {
        SkillResponse local = skillRegistry.dispatchLocalOnly(this, raw, replyLang);
        if (local == null) return false;
        aiGateway.cancelActive();
        weatherService.cancelActive();
        dailyBriefingSkill.cancelActive();
        addMessage("JEANNE", local.getText(), local.getLanguage());
        setStatus(getLastCommandStatus(local.getLanguage(), raw));
        speak(local.getText(), local.getLanguage());
        String pickerQuery = skillRegistry.consumePendingAppPickerQuery();
        if (pickerQuery != null) {
            openInstalledAppsDialog(pickerQuery);
        }
        List<AppMatcher.AppEntry> uninstallMatches = skillRegistry.consumePendingUninstallMatches();
        if (uninstallMatches != null && !uninstallMatches.isEmpty()) {
            final AppLanguage dialogLang = local.getLanguage();
            AppManageSkill.showUninstallConfirmDialog(
                this,
                uninstallMatches,
                dialogLang,
                new AppManageSkill.OnUninstallResultListener() {
                    @Override
                    public void onResult(String statusMessage) {
                        if (isFinishing() || isDestroyed()) return;
                        addMessage("JEANNE", statusMessage, dialogLang);
                        setStatus(statusMessage);
                        speak(statusMessage, dialogLang);
                    }
                }
            );
        }
        String clipboardAiPrompt = skillRegistry.consumePendingAiPrompt();
        if (clipboardAiPrompt != null && !clipboardAiPrompt.isEmpty()) {
            askAiAndReply(clipboardAiPrompt, raw, local.getLanguage());
        }
        if (skillRegistry.consumePendingClearNotesConfirm() && quickNotesStore != null) {
            final AppLanguage dialogLang = local.getLanguage();
            ClipboardNoteSkill.showClearNotesConfirmDialog(
                this,
                quickNotesStore,
                dialogLang,
                new ClipboardNoteSkill.OnClearNotesResultListener() {
                    @Override
                    public void onResult(String statusMessage) {
                        if (isFinishing() || isDestroyed()) return;
                        addMessage("JEANNE", statusMessage, dialogLang);
                        setStatus(statusMessage);
                        speak(statusMessage, dialogLang);
                    }
                }
            );
        }
        final FileSearchSkill.SearchRequest fileSearchReq = skillRegistry.consumePendingFileSearchRequest();
        final boolean needAddFolder = skillRegistry.consumePendingAddFolderRequest();
        if (needAddFolder) {
            pendingFolderSearchAfterPick = fileSearchReq;
            launchSafFolderPicker(local.getLanguage());
        } else if (fileSearchReq != null) {
            runFileSearch(fileSearchReq, local.getLanguage());
        }
        ExternalAiBridgeSkill.BridgeRequest missingExtAi = skillRegistry.consumePendingExternalAiFallback();
        if (missingExtAi != null) {
            final AppLanguage dialogLang = local.getLanguage();
            ExternalAiBridgeSkill.showMissingAppDialog(
                this,
                missingExtAi,
                dialogLang,
                new ExternalAiBridgeSkill.FallbackActionListener() {
                    @Override
                    public void onContinueWithJeanne(String prompt, AppLanguage lang) {
                        if (isFinishing() || isDestroyed()) return;
                        askAiAndReply(prompt, prompt, lang);
                    }

                    @Override
                    public void onStatus(String message) {
                        if (!isFinishing() && !isDestroyed()) {
                            setStatus(message);
                        }
                    }
                }
            );
        }
        if (skillRegistry.consumePendingNotificationSettingsPrompt()) {
            awaitingSystemOverlay = true;
            NotificationDigestSkill.showEnableListenerDialog(this, local.getLanguage());
        }
        String notifAiPrompt = skillRegistry.consumePendingNotificationDigestAiPrompt();
        if (notifAiPrompt != null && !notifAiPrompt.isEmpty()) {
            askAiAndReply(notifAiPrompt, raw, local.getLanguage());
        }
        return true;
    }

    private void runAfterUnlock(final Runnable action, final AppLanguage lang) {
        final String prompt = lang == AppLanguage.ENGLISH
            ? "Please unlock your phone first to continue."
            : (lang == AppLanguage.JAPANESE
                ? "続けるには先に画面ロックを解除してください。"
                : "افتح قفل الهاتف أولاً لإتمام هذا الإجراء.");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null && km.isKeyguardLocked()) {
                addMessage("JEANNE", prompt, lang);
                setStatus(prompt);
                speak(prompt, lang);
                awaitingSystemOverlay = true;
                km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                    @Override
                    public void onDismissSucceeded() {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                awaitingSystemOverlay = false;
                                if (!isFinishing() && !isDestroyed() && action != null) {
                                    action.run();
                                }
                            }
                        });
                    }

                    @Override
                    public void onDismissCancelled() {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                awaitingSystemOverlay = false;
                                if (!isFinishing() && !isDestroyed()) {
                                    setStatus(prompt);
                                }
                            }
                        });
                    }

                    @Override
                    public void onDismissError() {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                awaitingSystemOverlay = false;
                                if (!isFinishing() && !isDestroyed()) {
                                    setStatus(prompt);
                                }
                            }
                        });
                    }
                });
                return;
            }
        }

        if (WakeWordCoordinator.isDeviceLocked(this)) {
            addMessage("JEANNE", prompt, lang);
            setStatus(prompt);
            speak(prompt, lang);
            return;
        }
        if (action != null) {
            action.run();
        }
    }

    private void updateWakeButton(AppLanguage lang) {
        if (wakeButton == null) return;
        boolean on = WakeWordPrefs.isEnabled(this) || WakeWordService.isRunning();
        String label;
        if (lang == AppLanguage.ENGLISH) {
            label = on ? "● Wake: ON" : "○ Wake: OFF";
        } else if (lang == AppLanguage.JAPANESE) {
            label = on ? "● 待機: ON" : "○ 待機: OFF";
        } else {
            label = on ? "● جين: مفعّل" : "○ جين: متوقف";
        }
        wakeButton.setText(label);
        wakeButton.setContentDescription(label);
        wakeButton.setTextColor(on ? Color.rgb(122, 245, 210) : MUTED);
        wakeButton.setBackground(roundedBox(
            on ? Color.rgb(14, 52, 62) : PILL_BG,
            on ? Color.rgb(74, 216, 178) : PILL_BORDER,
            1,
            24
        ));
    }

    private void handleWakeIntent(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(WakeWordService.EXTRA_WAKE_TRIGGERED, false)) {
            return;
        }
        intent.removeExtra(WakeWordService.EXTRA_WAKE_TRIGGERED);
        final String wakeCmd = intent.getStringExtra(WakeWordService.EXTRA_WAKE_COMMAND);
        intent.removeExtra(WakeWordService.EXTRA_WAKE_COMMAND);
        final boolean fromLock = intent.getBooleanExtra(WakeWordService.EXTRA_WAKE_FROM_LOCK, false);
        intent.removeExtra(WakeWordService.EXTRA_WAKE_FROM_LOCK);

        // Allow showing over lock screen & turning screen on only when triggered via wake word.
        WakeWordCoordinator.applyLockScreenWakeFlags(this, true);

        if (orb == null) return;
        cancelPendingWakeIntent();
        if (wakeCmd != null && !wakeCmd.trim().isEmpty()) {
            final String cleanCmd = wakeCmd.trim();
            pendingWakeIntentRunnable = new Runnable() {
                @Override
                public void run() {
                    pendingWakeIntentRunnable = null;
                    if (!isFinishing() && !isDestroyed()) {
                        command(cleanCmd);
                    }
                }
            };
            orb.postDelayed(pendingWakeIntentRunnable, fromLock ? 240L : 150L);
        } else {
            pendingWakeIntentRunnable = new Runnable() {
                @Override
                public void run() {
                    pendingWakeIntentRunnable = null;
                    if (!isFinishing() && !isDestroyed()) {
                        startListening();
                    }
                }
            };
            orb.postDelayed(pendingWakeIntentRunnable, fromLock ? 320L : 220L);
        }
    }

    private void handleWidgetIntent(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(JeanneWidgetProvider.EXTRA_START_VOICE_FROM_WIDGET, false)) {
            return;
        }
        intent.removeExtra(JeanneWidgetProvider.EXTRA_START_VOICE_FROM_WIDGET);
        if (orb == null) return;
        cancelPendingWakeIntent();
        pendingWakeIntentRunnable = new Runnable() {
            @Override
            public void run() {
                pendingWakeIntentRunnable = null;
                if (!isFinishing() && !isDestroyed()) {
                    startListening();
                }
            }
        };
        orb.postDelayed(pendingWakeIntentRunnable, 180L);
    }

    private void syncWidgetState(String lastReply) {
        AppLanguage uiLang = getActiveUiLanguage();
        AssistantMode mode = aiGateway.getMode();
        if (mode == null) mode = AssistantMode.NORMAL;
        if (lastReply != null) {
            JeanneWidgetProvider.saveSnapshot(this, uiLang, mode, lastReply);
        } else {
            JeanneWidgetProvider.saveSnapshot(this, uiLang, mode);
        }
        JeanneWidgetProvider.refreshAll(this);
    }

    private boolean isJeanneSettingsCommand(String normalized) {
        if (normalized == null || normalized.isEmpty() || normalized.length() > 40) {
            return false;
        }
        return CommandText.containsAnyPhrase(
            normalized,
            "اعدادات جين", "إعدادات جين", "اعدادات jeanne", "إعدادات jeanne",
            "اعدادات المساعد", "إعدادات المساعد", "اعدادات التطبيق", "إعدادات التطبيق",
            "jeanne settings", "jean settings", "assistant settings", "app settings",
            "jeanne設定", "ジェーン設定", "ジャンヌ設定", "アプリ設定"
        );
    }

    private String getSettingsButtonContentDesc(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Open JEANNE settings";
        if (lang == AppLanguage.JAPANESE) return "JEANNE設定を開く";
        return "فتح إعدادات JEANNE";
    }

    private void clearCurrentConversation(AppLanguage replyLang, String statusSource) {
        aiGateway.clearHistory();
        if (historyStore != null) {
            historyStore.startNewSession();
        }
        JeanneWidgetProvider.clearLastReply(this);
        String reply = getClearChatReply(replyLang);
        addMessage("JEANNE", reply, replyLang);
        setStatus(statusSource != null ? getLastCommandStatus(replyLang, statusSource) : reply);
        speak(reply, replyLang);
    }

    private void openSettingsDialog() {
        final AppLanguage uiLang = getActiveUiLanguage();
        AssistantMode mode = aiGateway.getMode();
        if (mode == null) mode = AssistantMode.NORMAL;
        SettingsDialog.show(this, uiLang, mode, new SettingsDialog.SettingsActionListener() {
            @Override
            public void onSelectLanguage(AppLanguage language) {
                if (isFinishing() || isDestroyed()) return;
                languageManager.setManualLanguage(language);
                if (langButton != null) {
                    langButton.setText(getCompactLangLabel());
                }
                AppLanguage active = getActiveUiLanguage();
                refreshLocalizedUi(active);
                WakeWordCoordinator.updateLanguage(MainActivity.this, active);
                syncWidgetState(null);
                setStatus(getLanguageModeStatus(active));
            }

            @Override
            public void onOpenModePicker() {
                if (isFinishing() || isDestroyed()) return;
                final AppLanguage lang = getActiveUiLanguage();
                ModePickerDialog.show(
                    MainActivity.this,
                    aiGateway.getMode(),
                    lang,
                    new ModePickerDialog.OnModeSelectedListener() {
                        @Override
                        public void onModeSelected(AssistantMode selected) {
                            switchAssistantMode(selected, lang, true);
                        }
                    }
                );
            }

            @Override
            public void onTestVoice() {
                if (isFinishing() || isDestroyed()) return;
                AppLanguage lang = getActiveUiLanguage();
                if (lang == AppLanguage.ENGLISH) {
                    speak("Hello Looka, this is JEANNE.", AppLanguage.ENGLISH);
                } else if (lang == AppLanguage.JAPANESE) {
                    speak("こんにちは、Looka。これは日本語の音声テストです。", AppLanguage.JAPANESE);
                } else {
                    speak("مرحباً، هذا اختبار الصوت العربي.", AppLanguage.ARABIC);
                }
            }

            @Override
            public void onClearCurrentChat() {
                if (isFinishing() || isDestroyed()) return;
                clearCurrentConversation(getActiveUiLanguage(), null);
            }

            @Override
            public void onToggleWakeWord() {
                if (isFinishing() || isDestroyed()) return;
                toggleWakeWordMode();
            }

            @Override
            public void onOpenBatterySettings() {
                if (isFinishing() || isDestroyed()) return;
                try {
                    awaitingSystemOverlay = true;
                    startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                } catch (RuntimeException ignored) {
                    awaitingSystemOverlay = false;
                    AppLanguage lang = getActiveUiLanguage();
                    setStatus(lang == AppLanguage.ENGLISH
                        ? "Couldn't open battery settings on this device."
                        : (lang == AppLanguage.JAPANESE
                            ? "この端末でバッテリー設定を開けませんでした。"
                            : "تعذر فتح إعدادات البطارية على هذا الجهاز."));
                }
            }

            @Override
            public void onToggleFloatingOrb() {
                if (isFinishing() || isDestroyed()) return;
                AppLanguage lang = getActiveUiLanguage();
                if (!FloatingOrbService.canDrawOverlays(MainActivity.this)) {
                    awaitingSystemOverlay = true;
                    boolean opened = FloatingOrbService.openOverlayPermissionSettings(MainActivity.this);
                    if (!opened) awaitingSystemOverlay = false;
                    setStatus(lang == AppLanguage.ENGLISH
                        ? "Allow \"Display over other apps\" to enable the floating orb."
                        : (lang == AppLanguage.JAPANESE
                            ? "フローティングアイコンを使うには「他のアプリの上に表示」を許可してください。"
                            : "اسمح بعرض JEANNE فوق التطبيقات لتفعيل الأيقونة العائمة."));
                    return;
                }
                if (FloatingOrbPrefs.isEnabled(MainActivity.this) || FloatingOrbService.isRunning()) {
                    FloatingOrbService.stopService(MainActivity.this);
                    setStatus(lang == AppLanguage.ENGLISH
                        ? "Floating orb stopped."
                        : (lang == AppLanguage.JAPANESE
                            ? "フローティングアイコンを停止しました。"
                            : "تم إيقاف الأيقونة العائمة."));
                } else {
                    boolean ok = FloatingOrbService.startService(MainActivity.this);
                    if (ok) {
                        FloatingOrbService.sendHide(MainActivity.this);
                        setStatus(lang == AppLanguage.ENGLISH
                            ? "Floating orb ON — appears when you leave JEANNE."
                            : (lang == AppLanguage.JAPANESE
                                ? "フローティングアイコン ON — アプリを閉じると表示されます。"
                                : "تم تفعيل الأيقونة العائمة — ستظهر عند مغادرة JEANNE."));
                    } else {
                        setStatus(lang == AppLanguage.ENGLISH
                            ? "Couldn't start floating orb."
                            : (lang == AppLanguage.JAPANESE
                                ? "フローティングアイコンを開始できませんでした。"
                                : "تعذر تشغيل الأيقونة العائمة."));
                    }
                }
            }

            @Override
            public void onOpenNotificationListenerSettings() {
                if (isFinishing() || isDestroyed()) return;
                awaitingSystemOverlay = true;
                boolean opened = JeanneNotificationListenerService.openNotificationListenerSettings(MainActivity.this);
                if (!opened) {
                    awaitingSystemOverlay = false;
                    AppLanguage lang = getActiveUiLanguage();
                    setStatus(lang == AppLanguage.ENGLISH
                        ? "Couldn't open notification access settings."
                        : (lang == AppLanguage.JAPANESE
                            ? "通知アクセス設定を開けませんでした。"
                            : "تعذر فتح إعدادات قراءة الإشعارات."));
                }
            }

            @Override
            public void onOpenMemoryManager() {
                if (isFinishing() || isDestroyed()) return;
                openMemoryManagerDialog(getActiveUiLanguage());
            }

            @Override
            public void onOpenIdeaInbox() {
                if (isFinishing() || isDestroyed() || ideaInboxStore == null) return;
                final AppLanguage lang = getActiveUiLanguage();
                IdeaInboxDialog.show(MainActivity.this, ideaInboxStore, lang, new IdeaInboxDialog.IdeaInboxListener() {
                    @Override
                    public void onStatus(String message) {
                        if (!isFinishing() && !isDestroyed()) {
                            setStatus(message);
                        }
                    }

                    @Override
                    public void onPolishRequested(IdeaInboxStore.IdeaEntry entry) {
                        if (isFinishing() || isDestroyed() || entry == null) return;
                        String prompt = IdeaAndRoutineHandler.buildPolishPrompt(entry.rawText, lang);
                        askAiAndReply(prompt, entry.title, lang, entry.id);
                    }
                });
            }

            @Override
            public void onOpenHistory() {
                if (isFinishing() || isDestroyed() || historyStore == null) return;
                HistoryDialog.show(MainActivity.this, historyStore, getActiveUiLanguage(), new HistoryDialog.OnStatusListener() {
                    @Override
                    public void onStatus(String message) {
                        if (!isFinishing() && !isDestroyed()) {
                            setStatus(message);
                        }
                    }
                });
            }

            @Override
            public void onOpenInstalledApps() {
                if (isFinishing() || isDestroyed()) return;
                openInstalledAppsDialog("");
            }
        });
    }

    private void cancelPendingWakeIntent() {
        if (orb != null && pendingWakeIntentRunnable != null) {
            orb.removeCallbacks(pendingWakeIntentRunnable);
        }
        pendingWakeIntentRunnable = null;
    }

    private String getImageButtonContentDesc(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) return "Analyze photo or capture image";
        if (lang == AppLanguage.JAPANESE) return "画像を分析または撮影";
        return "تحليل صورة أو التقاط صورة بالكاميرا";
    }

    private boolean isAnalyzeImageCommand(String normalized) {
        if (normalized == null || normalized.isEmpty()) return false;
        return CommandText.containsAnyPhrase(
            normalized,
            "حلل صوره", "حلل صورة", "اشرح صوره", "اشرح صورة",
            "تحليل صوره", "تحليل صورة", "شرح صوره", "شرح صورة",
            "اقرا صوره", "اقرأ صورة", "افحص صوره", "افحص صورة",
            "analyze image", "analyze photo", "explain image", "explain photo",
            "describe image", "describe photo", "scan image",
            "画像を解説", "画像を分析", "画像を説明", "写真を解説", "写真を分析"
        );
    }

    private String extractAnalyzeImagePrompt(String raw, String normalized) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        String[] shortExact = new String[]{
            "حلل صورة", "حلّل صورة", "حلل صوره", "اشرح صورة", "اشرح صوره",
            "تحليل صورة", "analyze image", "analyze photo", "explain image",
            "画像を解説", "画像を分析"
        };
        for (int i = 0; i < shortExact.length; i++) {
            if (lower.equals(shortExact[i].toLowerCase(Locale.ROOT))) {
                return "";
            }
        }
        return trimmed;
    }

    private void showImageSourcePicker(final String optionalPrompt, final AppLanguage language) {
        final AppLanguage lang = language != null ? language : getActiveUiLanguage();
        final boolean isRtl = (lang == AppLanguage.ARABIC);
        pendingImagePrompt = optionalPrompt != null ? optionalPrompt.trim() : "";
        pendingImageLang = lang;

        String[] items = new String[]{
            lang == AppLanguage.ENGLISH
                ? "Capture photo with camera"
                : (lang == AppLanguage.JAPANESE ? "カメラで撮影する" : "التقاط صورة بالكاميرا"),
            lang == AppLanguage.ENGLISH
                ? "Choose image from device"
                : (lang == AppLanguage.JAPANESE ? "端末から画像を選ぶ" : "اختيار صورة من الجهاز")
        };

        final AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(lang == AppLanguage.ENGLISH
                ? "Analyze Image"
                : (lang == AppLanguage.JAPANESE ? "画像を分析" : "تحليل صورة بالذكاء الاصطناعي"))
            .setItems(items, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    if (which == 0) {
                        launchSystemCameraForVision(lang);
                    } else {
                        launchImageDocumentPicker(lang);
                    }
                }
            })
            .setNegativeButton(lang == AppLanguage.ENGLISH
                ? "Cancel"
                : (lang == AppLanguage.JAPANESE ? "キャンセル" : "إلغاء"), null)
            .create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                if (dialog.getWindow() != null && dialog.getWindow().getDecorView() != null
                        && Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
                    dialog.getWindow().getDecorView().setLayoutDirection(
                        isRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR
                    );
                }
            }
        });
        dialog.show();
    }

    private void launchSystemCameraForVision(AppLanguage lang) {
        try {
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            awaitingSystemOverlay = true;
            startActivityForResult(intent, REQ_CAPTURE_IMAGE);
        } catch (RuntimeException ignored) {
            awaitingSystemOverlay = false;
            setStatus(lang == AppLanguage.ENGLISH
                ? "No camera app available."
                : (lang == AppLanguage.JAPANESE ? "カメラアプリが見つかりません。" : "لا يوجد تطبيق كاميرا متاح."));
        }
    }

    private void launchImageDocumentPicker(AppLanguage lang) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            awaitingSystemOverlay = true;
            startActivityForResult(intent, REQ_PICK_IMAGE);
        } catch (RuntimeException ignored) {
            awaitingSystemOverlay = false;
            setStatus(lang == AppLanguage.ENGLISH
                ? "Couldn't open image picker."
                : (lang == AppLanguage.JAPANESE ? "画像ピッカーを開けませんでした。" : "تعذر فتح منتقي الصور."));
        }
    }

    private void launchSafFolderPicker(AppLanguage lang) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            awaitingSystemOverlay = true;
            startActivityForResult(intent, REQ_ADD_SAF_FOLDER);
        } catch (RuntimeException ignored) {
            awaitingSystemOverlay = false;
            setStatus(lang == AppLanguage.ENGLISH
                ? "Couldn't open folder picker on this device."
                : (lang == AppLanguage.JAPANESE ? "フォルダ選択を開けませんでした。" : "تعذر فتح منتقي المجلدات على هذا الجهاز."));
        }
    }

    private void runFileSearch(final FileSearchSkill.SearchRequest request, final AppLanguage lang) {
        if (safFoldersStore == null) return;
        FileSearchSkill.searchInBackground(
            this,
            safFoldersStore,
            request,
            fileSearchExecutor,
            new FileSearchSkill.SearchCallback() {
                @Override
                public void onResults(List<FileSearchSkill.FileEntry> results, boolean noFoldersConfigured) {
                    if (isFinishing() || isDestroyed()) return;
                    if (noFoldersConfigured) {
                        pendingFolderSearchAfterPick = request;
                        launchSafFolderPicker(lang);
                        return;
                    }
                    FileResultsDialog.show(
                        MainActivity.this,
                        results,
                        request != null ? request.displayLabel : "",
                        safFoldersStore.size(),
                        lang,
                        new FileResultsDialog.FileResultsListener() {
                            @Override
                            public void onAskJeanne(FileSearchSkill.FileEntry entry) {
                                askJeanneAboutFile(entry, lang);
                            }

                            @Override
                            public void onAddFolderRequested() {
                                pendingFolderSearchAfterPick = null;
                                launchSafFolderPicker(lang);
                            }

                            @Override
                            public void onStatus(String message) {
                                if (!isFinishing() && !isDestroyed()) {
                                    setStatus(message);
                                }
                            }
                        }
                    );
                }
            }
        );
    }

    private void askJeanneAboutFile(final FileSearchSkill.FileEntry entry, final AppLanguage lang) {
        if (entry == null) return;
        if (FileSearchSkill.isImageFile(entry)) {
            decodeImageAndAnalyze(entry.uri, entry.displayName, "", lang);
            return;
        }
        if (FileSearchSkill.isTextFile(entry)) {
            applyOrbState(JeanneOrbView.OrbState.THINKING);
            setStatus(getThinkingStatus(lang));
            fileSearchExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    final String preview = FileSearchSkill.readTextPreview(MainActivity.this, entry.uri, 6000);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing() || isDestroyed()) return;
                            if (preview.isEmpty()) {
                                applyOrbState(JeanneOrbView.OrbState.IDLE);
                                setStatus(lang == AppLanguage.ENGLISH
                                    ? "Couldn't read text from that file."
                                    : (lang == AppLanguage.JAPANESE ? "ファイルからテキストを読み取れませんでした。" : "تعذر قراءة النص من هذا الملف."));
                                return;
                            }
                            String prompt = lang == AppLanguage.ENGLISH
                                ? ("Explain or summarize this file (" + entry.displayName + "):\n\n" + preview)
                                : (lang == AppLanguage.JAPANESE
                                    ? ("このファイル (" + entry.displayName + ") の内容を簡潔に説明または要約してください:\n\n" + preview)
                                    : ("اشرح أو لخّص محتوى هذا الملف (" + entry.displayName + "):\n\n" + preview));
                            askAiAndReply(prompt, entry.displayName, lang);
                        }
                    });
                }
            });
        }
    }

    private void decodeImageAndAnalyze(
        final Uri uri,
        final String displayLabel,
        final String prompt,
        final AppLanguage lang
    ) {
        if (uri == null) return;
        applyOrbState(JeanneOrbView.OrbState.THINKING);
        setStatus(getThinkingStatus(lang));
        fileSearchExecutor.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap decoded = decodeBoundedBitmap(uri, 1024);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        if (decoded == null) {
                            applyOrbState(JeanneOrbView.OrbState.IDLE);
                            setStatus(lang == AppLanguage.ENGLISH
                                ? "Couldn't load the selected image."
                                : (lang == AppLanguage.JAPANESE ? "画像を読み込めませんでした。" : "تعذر تحميل الصورة المختارة."));
                            return;
                        }
                        sendImageToVisionAi(decoded, prompt, displayLabel, lang);
                    }
                });
            }
        });
    }

    private Bitmap decodeBoundedBitmap(Uri uri, int maxDimPx) {
        InputStream boundsStream = null;
        InputStream decodeStream = null;
        try {
            boundsStream = getContentResolver().openInputStream(uri);
            if (boundsStream == null) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(boundsStream, null, bounds);
            boundsStream.close();
            boundsStream = null;

            int sample = 1;
            int w = bounds.outWidth;
            int h = bounds.outHeight;
            if (w > maxDimPx || h > maxDimPx) {
                int halfW = w / 2;
                int halfH = h / 2;
                while ((halfW / sample) >= maxDimPx || (halfH / sample) >= maxDimPx) {
                    sample *= 2;
                }
            }

            decodeStream = getContentResolver().openInputStream(uri);
            if (decodeStream == null) return null;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeStream(decodeStream, null, opts);
        } catch (IOException ignored) {
            return null;
        } catch (RuntimeException ignored) {
            return null;
        } finally {
            if (boundsStream != null) {
                try { boundsStream.close(); } catch (IOException ignored) {}
            }
            if (decodeStream != null) {
                try { decodeStream.close(); } catch (IOException ignored) {}
            }
        }
    }

    private void sendImageToVisionAi(
        Bitmap bitmap,
        String prompt,
        final String displayLabel,
        final AppLanguage lang
    ) {
        final String label = (prompt != null && !prompt.trim().isEmpty())
            ? prompt.trim()
            : (displayLabel != null && !displayLabel.trim().isEmpty()
                ? displayLabel.trim()
                : (lang == AppLanguage.ENGLISH
                    ? "[Image analysis]"
                    : (lang == AppLanguage.JAPANESE ? "[画像分析]" : "[تحليل صورة]")));

        addMessage("YOU", label, lang);
        if (commandInput != null && prompt != null && !prompt.trim().isEmpty()) {
            commandInput.setText("");
        }
        applyOrbState(JeanneOrbView.OrbState.THINKING);
        setStatus(getThinkingStatus(lang));

        aiGateway.askWithImage(bitmap, prompt, lang, new AiGateway.AiCallback() {
            @Override
            public void onSuccess(String replyText, AppLanguage actualReplyLanguage) {
                if (isFinishing() || isDestroyed()) return;
                AppLanguage replyLang = actualReplyLanguage != null ? actualReplyLanguage : lang;
                addMessage("JEANNE", replyText, replyLang);
                setStatus(getLastReplyStatus(replyLang, label));
                speak(replyText, replyLang);
            }

            @Override
            public void onError(String userMessage) {
                if (isFinishing() || isDestroyed()) return;
                addMessage("JEANNE", userMessage, lang);
                setStatus(userMessage);
                if (!isListening) {
                    applyOrbState(JeanneOrbView.OrbState.IDLE);
                    WakeWordCoordinator.resumeIfNeeded(MainActivity.this, isListening, activeUtteranceId, tts != null && tts.isSpeaking());
                }
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        awaitingSystemOverlay = false;
        AppLanguage lang = pendingImageLang != null ? pendingImageLang : getActiveUiLanguage();

        if (requestCode == REQ_ADD_SAF_FOLDER) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && safFoldersStore != null) {
                SafFoldersStore.FolderEntry added = safFoldersStore.addFolder(this, data.getData());
                if (added != null) {
                    String okMsg = lang == AppLanguage.ENGLISH
                        ? ("Added folder: " + added.displayName)
                        : (lang == AppLanguage.JAPANESE
                            ? ("フォルダを追加しました: " + added.displayName)
                            : ("تمت إضافة المجلد: " + added.displayName));
                    addMessage("JEANNE", okMsg, lang);
                    setStatus(okMsg);
                    if (pendingFolderSearchAfterPick != null) {
                        FileSearchSkill.SearchRequest queued = pendingFolderSearchAfterPick;
                        pendingFolderSearchAfterPick = null;
                        runFileSearch(queued, lang);
                    }
                }
            } else {
                pendingFolderSearchAfterPick = null;
            }
            return;
        }

        if (requestCode == REQ_PICK_IMAGE) {
            String prompt = pendingImagePrompt != null ? pendingImagePrompt : "";
            pendingImagePrompt = null;
            pendingImageLang = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                decodeImageAndAnalyze(data.getData(), "", prompt, lang);
            }
            return;
        }

        if (requestCode == REQ_CAPTURE_IMAGE) {
            String prompt = pendingImagePrompt != null ? pendingImagePrompt : "";
            pendingImagePrompt = null;
            pendingImageLang = null;
            if (resultCode == RESULT_OK && data != null && data.getExtras() != null) {
                Object raw = data.getExtras().get("data");
                if (raw instanceof Bitmap) {
                    sendImageToVisionAi((Bitmap) raw, prompt, "", lang);
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        cancelPendingRetry();
        cancelPendingWakeIntent();
        aiGateway.cancelActive();
        weatherService.cancelActive();
        dailyBriefingSkill.cancelActive();
        contactsExecutor.shutdownNow();
        fileSearchExecutor.shutdownNow();
        if (recognizer != null) recognizer.destroy();

        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }

        super.onDestroy();
    }
}
