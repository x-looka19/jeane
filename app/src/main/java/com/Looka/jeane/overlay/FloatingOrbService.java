package com.Looka.jeane.overlay;

import android.animation.ValueAnimator;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.Looka.jeane.MainActivity;
import com.Looka.jeane.ui.JeanneOrbView;
import com.Looka.jeane.widget.JeanneWidgetProvider;

/**
 * Lightweight optional floating mini-orb overlay over other apps.
 * - OFF by default and requires explicit SYSTEM_ALERT_WINDOW grant.
 * - Drag & drop with automatic edge snapping.
 * - Drag down to the close (×) circle to dismiss and disable preference.
 * - Quick tap opens MainActivity with EXTRA_START_VOICE_FROM_WIDGET.
 * - Smart SHOW/HIDE avoids showing two orbs while MainActivity is visible.
 * - Pauses JeanneOrbView animation when hidden or screen is off.
 * Pure Java, zero lambdas, zero external libraries, zero Firebase dependencies.
 */
public class FloatingOrbService extends Service {

    public static final String ACTION_START = "com.Looka.jeane.overlay.START";
    public static final String ACTION_STOP = "com.Looka.jeane.overlay.STOP";
    public static final String ACTION_SHOW = "com.Looka.jeane.overlay.SHOW";
    public static final String ACTION_HIDE = "com.Looka.jeane.overlay.HIDE";

    private static final int ORB_SIZE_DP = 60;
    private static final int CLOSE_SIZE_DP = 56;
    private static final int CLOSE_BOTTOM_MARGIN_DP = 44;

    private static volatile boolean running = false;

    private WindowManager windowManager;
    private PowerManager powerManager;
    private FrameLayout orbContainer;
    private JeanneOrbView miniOrb;
    private WindowManager.LayoutParams orbParams;

    private FrameLayout closeTarget;
    private TextView closeIcon;
    private WindowManager.LayoutParams closeParams;

    private ValueAnimator snapAnimator;
    private boolean isHiddenByApp = false;
    private boolean screenReceiverRegistered = false;
    private int touchSlop;
    private int orbSizePx;
    private int closeSizePx;
    private boolean closeHighlighted = false;

    private final BroadcastReceiver screenStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                updateOrbVisibility();
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                updateOrbVisibility();
            }
        }
    };

    public static boolean isRunning() {
        return running;
    }

    public static boolean canDrawOverlays(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        return Settings.canDrawOverlays(context);
    }

    public static boolean openOverlayPermissionSettings(Context context) {
        if (context == null) return false;
        try {
            Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + context.getPackageName())
            );
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (RuntimeException ignored) {
            try {
                Intent fallback = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(fallback);
                return true;
            } catch (RuntimeException ignored2) {
                return false;
            }
        }
    }

    public static boolean startService(Context context) {
        if (context == null || !canDrawOverlays(context)) {
            return false;
        }
        FloatingOrbPrefs.setEnabled(context, true);
        try {
            Intent intent = new Intent(context, FloatingOrbService.class);
            intent.setAction(ACTION_START);
            context.startService(intent);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static void stopService(Context context) {
        if (context == null) return;
        FloatingOrbPrefs.setEnabled(context, false);
        try {
            Intent intent = new Intent(context, FloatingOrbService.class);
            intent.setAction(ACTION_STOP);
            context.startService(intent);
        } catch (RuntimeException ignored) {}
    }

    public static void sendShow(Context context) {
        if (context == null || !FloatingOrbPrefs.isEnabled(context) || !canDrawOverlays(context)) {
            return;
        }
        try {
            Intent intent = new Intent(context, FloatingOrbService.class);
            intent.setAction(ACTION_SHOW);
            context.startService(intent);
        } catch (RuntimeException ignored) {}
    }

    public static void sendHide(Context context) {
        if (context == null || !running) return;
        try {
            Intent intent = new Intent(context, FloatingOrbService.class);
            intent.setAction(ACTION_HIDE);
            context.startService(intent);
        } catch (RuntimeException ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (!canDrawOverlays(this)) {
            stopSelf();
            return;
        }
        running = true;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        float density = getResources().getDisplayMetrics().density;
        orbSizePx = dp(density, ORB_SIZE_DP);
        closeSizePx = dp(density, CLOSE_SIZE_DP);

        buildCloseTarget(density);
        buildFloatingOrb(density);
        registerScreenReceiver();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!canDrawOverlays(this)) {
            FloatingOrbPrefs.setEnabled(this, false);
            stopSelf();
            return START_NOT_STICKY;
        }
        String action = intent != null ? intent.getAction() : ACTION_START;
        if (ACTION_STOP.equals(action)) {
            FloatingOrbPrefs.setEnabled(this, false);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_HIDE.equals(action)) {
            isHiddenByApp = true;
            updateOrbVisibility();
            return START_STICKY;
        }
        if (ACTION_SHOW.equals(action) || ACTION_START.equals(action)) {
            isHiddenByApp = false;
            updateOrbVisibility();
            return START_STICKY;
        }
        return START_STICKY;
    }

    private int overlayWindowType() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        }
        return WindowManager.LayoutParams.TYPE_PHONE;
    }

    private void buildCloseTarget(float density) {
        closeTarget = new FrameLayout(this);
        closeTarget.setBackground(buildCloseBg(density, false));
        closeTarget.setVisibility(View.GONE);

        closeIcon = new TextView(this);
        closeIcon.setText("×");
        closeIcon.setTextSize(24);
        closeIcon.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        closeIcon.setTextColor(Color.rgb(255, 196, 206));
        closeIcon.setGravity(Gravity.CENTER);
        closeTarget.addView(closeIcon, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));

        closeParams = new WindowManager.LayoutParams(
            closeSizePx,
            closeSizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        );
        closeParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        closeParams.y = dp(density, CLOSE_BOTTOM_MARGIN_DP);

        try {
            windowManager.addView(closeTarget, closeParams);
        } catch (RuntimeException ignored) {
            closeTarget = null;
        }
    }

    private void buildFloatingOrb(final float density) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int defaultY = dm.heightPixels / 3;
        boolean parkedRight = FloatingOrbPrefs.isParkedRight(this);
        int savedY = FloatingOrbPrefs.getSavedY(this, defaultY);
        int clampedY = clampY(savedY, dm.heightPixels);

        orbContainer = new FrameLayout(this);
        miniOrb = new JeanneOrbView(this);
        miniOrb.setClickable(false);
        miniOrb.setFocusable(false);
        miniOrb.setContentDescription("JEANNE floating orb");
        orbContainer.addView(miniOrb, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));

        orbParams = new WindowManager.LayoutParams(
            orbSizePx,
            orbSizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        );
        orbParams.gravity = Gravity.TOP | Gravity.LEFT;
        orbParams.x = parkedRight ? Math.max(0, dm.widthPixels - orbSizePx) : 0;
        orbParams.y = clampedY;

        orbContainer.setOnTouchListener(new View.OnTouchListener() {
            private float downRawX;
            private float downRawY;
            private int startX;
            private int startY;
            private boolean dragging;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (orbContainer == null || orbParams == null || windowManager == null) {
                    return false;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        cancelSnapAnimator();
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = orbParams.x;
                        startY = orbParams.y;
                        dragging = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (!dragging && (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop)) {
                            dragging = true;
                            showCloseTarget(true);
                        }
                        if (dragging) {
                            DisplayMetrics m = getResources().getDisplayMetrics();
                            orbParams.x = Math.round(startX + dx);
                            orbParams.y = clampY(Math.round(startY + dy), m.heightPixels);
                            safeUpdateOrbLayout();
                            boolean nearClose = isOverCloseTarget(orbParams.x, orbParams.y, m, density);
                            highlightCloseTarget(density, nearClose);
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (!dragging) {
                            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                                openMainWithVoice();
                            }
                            return true;
                        }
                        DisplayMetrics m = getResources().getDisplayMetrics();
                        boolean shouldClose = (event.getActionMasked() == MotionEvent.ACTION_UP)
                            && isOverCloseTarget(orbParams.x, orbParams.y, m, density);
                        showCloseTarget(false);
                        highlightCloseTarget(density, false);
                        if (shouldClose) {
                            FloatingOrbPrefs.setEnabled(FloatingOrbService.this, false);
                            stopSelf();
                            return true;
                        }
                        snapToNearestEdge(m.widthPixels, m.heightPixels);
                        return true;

                    default:
                        return false;
                }
            }
        });

        try {
            windowManager.addView(orbContainer, orbParams);
        } catch (RuntimeException ignored) {
            orbContainer = null;
            stopSelf();
            return;
        }
        updateOrbVisibility();
    }

    private void openMainWithVoice() {
        try {
            Intent launch = new Intent(this, MainActivity.class);
            launch.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            launch.putExtra(JeanneWidgetProvider.EXTRA_START_VOICE_FROM_WIDGET, true);
            startActivity(launch);
        } catch (RuntimeException ignored) {}
    }

    private void snapToNearestEdge(int screenW, int screenH) {
        if (orbContainer == null || orbParams == null) return;
        final int fromX = orbParams.x;
        final boolean toRight = (fromX + orbSizePx / 2) >= (screenW / 2);
        final int toX = toRight ? Math.max(0, screenW - orbSizePx) : 0;
        orbParams.y = clampY(orbParams.y, screenH);
        FloatingOrbPrefs.savePosition(this, toRight, orbParams.y);

        cancelSnapAnimator();
        snapAnimator = ValueAnimator.ofInt(fromX, toX);
        snapAnimator.setDuration(180L);
        snapAnimator.setInterpolator(new DecelerateInterpolator());
        snapAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                if (orbContainer == null || orbParams == null) return;
                orbParams.x = (Integer) animation.getAnimatedValue();
                safeUpdateOrbLayout();
            }
        });
        snapAnimator.start();
    }

    private boolean isOverCloseTarget(int orbX, int orbY, DisplayMetrics dm, float density) {
        float orbCenterX = orbX + (orbSizePx / 2f);
        float orbCenterY = orbY + (orbSizePx / 2f);
        float closeCenterX = dm.widthPixels / 2f;
        float closeCenterY = dm.heightPixels - dp(density, CLOSE_BOTTOM_MARGIN_DP) - (closeSizePx / 2f);
        float dx = orbCenterX - closeCenterX;
        float dy = orbCenterY - closeCenterY;
        float threshold = dp(density, 72);
        return (dx * dx + dy * dy) <= (threshold * threshold);
    }

    private void showCloseTarget(boolean visible) {
        if (closeTarget != null) {
            closeTarget.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    private void highlightCloseTarget(float density, boolean highlight) {
        if (closeTarget == null || closeHighlighted == highlight) return;
        closeHighlighted = highlight;
        closeTarget.setBackground(buildCloseBg(density, highlight));
        closeTarget.setScaleX(highlight ? 1.14f : 1.0f);
        closeTarget.setScaleY(highlight ? 1.14f : 1.0f);
    }

    private GradientDrawable buildCloseBg(float density, boolean highlight) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(highlight ? Color.argb(235, 146, 32, 54) : Color.argb(220, 42, 20, 32));
        d.setStroke(dp(density, 2), highlight ? Color.rgb(255, 130, 152) : Color.rgb(180, 74, 96));
        return d;
    }

    private void updateOrbVisibility() {
        if (orbContainer == null) return;
        boolean interactive = isScreenInteractive();
        boolean shouldShow = !isHiddenByApp && interactive;
        int target = shouldShow ? View.VISIBLE : View.GONE;
        if (orbContainer.getVisibility() != target) {
            orbContainer.setVisibility(target);
        }
        if (miniOrb != null) {
            miniOrb.setVisibility(target);
        }
    }

    private boolean isScreenInteractive() {
        if (powerManager == null) return true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
            return powerManager.isInteractive();
        }
        return true;
    }

    private int clampY(int y, int screenH) {
        int minY = 24;
        int maxY = Math.max(minY, screenH - orbSizePx - 48);
        return Math.max(minY, Math.min(y, maxY));
    }

    private void safeUpdateOrbLayout() {
        if (windowManager == null || orbContainer == null || orbParams == null) return;
        try {
            windowManager.updateViewLayout(orbContainer, orbParams);
        } catch (RuntimeException ignored) {}
    }

    private void cancelSnapAnimator() {
        if (snapAnimator != null) {
            snapAnimator.cancel();
            snapAnimator = null;
        }
    }

    private void registerScreenReceiver() {
        if (screenReceiverRegistered) return;
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(screenStateReceiver, filter);
            }
            screenReceiverRegistered = true;
        } catch (RuntimeException ignored) {}
    }

    @Override
    public void onDestroy() {
        running = false;
        cancelSnapAnimator();
        if (screenReceiverRegistered) {
            try {
                unregisterReceiver(screenStateReceiver);
            } catch (RuntimeException ignored) {}
            screenReceiverRegistered = false;
        }
        if (windowManager != null) {
            if (orbContainer != null) {
                try {
                    windowManager.removeView(orbContainer);
                } catch (RuntimeException ignored) {}
            }
            if (closeTarget != null) {
                try {
                    windowManager.removeView(closeTarget);
                } catch (RuntimeException ignored) {}
            }
        }
        orbContainer = null;
        miniOrb = null;
        closeTarget = null;
        closeIcon = null;
        super.onDestroy();
    }

    private static int dp(float density, int v) {
        return (int) (v * density + 0.5f);
    }
}
