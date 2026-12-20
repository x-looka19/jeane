package com.Looka.jeane.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

public class JeanneOrbView extends View {

    public enum OrbState {
        IDLE,
        LISTENING,
        THINKING,
        SPEAKING
    }

    private static final int CONTOUR_POINTS = 120;
    private static final int WAVE_POINTS = 64;
    private static final int MOTE_COUNT = 7;
    private static final int NODE_COUNT = 9;
    private static final int RING_SEGMENTS = 72;
    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final float PERSPECTIVE_FOCAL = 4.2f;

    private OrbState state = OrbState.IDLE;

    // Smooth blended weights for fluid state morphing
    private float wListening = 0f;
    private float wThinking = 0f;
    private float wSpeaking = 0f;

    // Live microphone audio energy (fast attack, silky liquid decay)
    private float targetAudio = 0f;
    private float smoothAudio = 0f;

    // Elastic tap impulse
    private float tapEnergy = 0f;
    private float tapRipplePhase = -1f;

    // Clock & velocity physics
    private float timeSec = 0f;
    private long lastFrameNanos = 0L;
    private float prevFloatY = 0f;
    private float floatVelY = 0f;
    private ValueAnimator animator;
    private boolean viewVisible = true;
    private boolean windowVisible = true;

    // Geometry cached in onSizeChanged
    private float cx = 0f;
    private float cy = 0f;
    private float baseRadius = 0f;

    // Reusable drawing buffers (zero GC allocations per frame)
    private final float[] ptX = new float[CONTOUR_POINTS];
    private final float[] ptY = new float[CONTOUR_POINTS];
    private final float[] moteX = new float[MOTE_COUNT];
    private final float[] moteY = new float[MOTE_COUNT];
    private final float[] moteZ = new float[MOTE_COUNT];
    private final float[] moteR = new float[MOTE_COUNT];
    private final int[] moteAlpha = new int[MOTE_COUNT];
    private final float[] nodeX = new float[NODE_COUNT];
    private final float[] nodeY = new float[NODE_COUNT];
    private final float[] nodeZ = new float[NODE_COUNT];
    private final float[] nodeR = new float[NODE_COUNT];

    private final Path orbPath = new Path();
    private final Path wavePath = new Path();
    private final RectF specRect = new RectF();
    private final RectF bounceRect = new RectF();
    private final RectF shadowRect = new RectF();

    // Paints
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subsurfacePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowSidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerWavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vibLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint motePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint moteGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bouncePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotSpecPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nodeLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cometPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public JeanneOrbView(Context context) {
        super(context);
        init();
    }

    public JeanneOrbView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setClickable(true);
        setFocusable(true);
        setContentDescription("JEANNE 3D voice orb");

        shadowPaint.setStyle(Paint.Style.FILL);
        bodyPaint.setStyle(Paint.Style.FILL);
        subsurfacePaint.setStyle(Paint.Style.FILL);
        shadowSidePaint.setStyle(Paint.Style.FILL);
        innerWavePaint.setStyle(Paint.Style.FILL);

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeCap(Paint.Cap.ROUND);

        vibLinePaint.setStyle(Paint.Style.STROKE);
        vibLinePaint.setStrokeCap(Paint.Cap.ROUND);
        vibLinePaint.setStrokeJoin(Paint.Join.ROUND);

        grainPaint.setStyle(Paint.Style.FILL);
        motePaint.setStyle(Paint.Style.FILL);
        moteGlowPaint.setStyle(Paint.Style.FILL);

        rimPaint.setStyle(Paint.Style.STROKE);
        specPaint.setStyle(Paint.Style.FILL);
        bouncePaint.setStyle(Paint.Style.STROKE);
        bouncePaint.setStrokeCap(Paint.Cap.ROUND);

        dotSpecPaint.setStyle(Paint.Style.FILL);
        dotSpecPaint.setColor(Color.argb(235, 240, 250, 255));

        nodeLinePaint.setStyle(Paint.Style.STROKE);
        nodeLinePaint.setStrokeCap(Paint.Cap.ROUND);
        cometPaint.setStyle(Paint.Style.FILL);
    }

    public OrbState getState() {
        return state;
    }

    public void setState(OrbState newState) {
        if (newState == null) newState = OrbState.IDLE;
        this.state = newState;
        if (newState != OrbState.LISTENING) {
            targetAudio = 0f;
        }
        invalidate();
    }

    public void pulseTap() {
        tapEnergy = 1f;
        tapRipplePhase = 0f;
        invalidate();
    }

    public void setAudioLevel(float rmsDb) {
        float norm = (rmsDb + 1.8f) / 9.5f;
        if (norm < 0f) norm = 0f;
        if (norm > 1f) norm = 1f;
        targetAudio = norm;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cx = w * 0.5f;
        // Raised slightly to leave graceful space for the 3D floating drop shadow below
        cy = h * 0.44f;
        baseRadius = Math.min(w * 0.25f, h * 0.285f);

        if (baseRadius <= 1f) return;

        // 3D floating ambient sapphire glow behind droplet
        glowPaint.setShader(new RadialGradient(
            0f, 0f, baseRadius * 2.25f,
            new int[]{
                Color.argb(148, 42, 138, 255),
                Color.argb(72, 14, 68, 172),
                Color.argb(0, 6, 11, 24)
            },
            new float[]{0.0f, 0.48f, 1.0f},
            Shader.TileMode.CLAMP
        ));

        // 3D grounded elliptical shadow beneath floating orb
        shadowPaint.setShader(new RadialGradient(
            0f, 0f, 1f,
            new int[]{
                Color.argb(150, 2, 6, 18),
                Color.argb(95, 10, 44, 110),
                Color.argb(0, 6, 11, 24)
            },
            new float[]{0.0f, 0.55f, 1.0f},
            Shader.TileMode.CLAMP
        ));

        // Deep 3D volumetric sapphire water droplet body (off-center key light top-left)
        bodyPaint.setShader(new RadialGradient(
            -baseRadius * 0.34f, -baseRadius * 0.38f, baseRadius * 1.62f,
            new int[]{
                Color.rgb(98, 194, 255),   // bright specular water key
                Color.rgb(28, 104, 212),   // rich translucent royal blue
                Color.rgb(10, 38, 96),     // deep sapphire core
                Color.rgb(4, 15, 42),      // dark oceanic shadow
                Color.rgb(10, 44, 98)      // subtle subsurface bottom rim bounce
            },
            new float[]{0.0f, 0.24f, 0.58f, 0.84f, 1.0f},
            Shader.TileMode.CLAMP
        ));

        // 3D lower-right dark terminator shadow for convincing spherical volume
        shadowSidePaint.setShader(new RadialGradient(
            baseRadius * 0.42f, baseRadius * 0.38f, baseRadius * 1.15f,
            new int[]{
                Color.argb(130, 2, 8, 24),
                Color.argb(65, 4, 16, 44),
                Color.argb(0, 4, 16, 44)
            },
            new float[]{0.0f, 0.55f, 1.0f},
            Shader.TileMode.CLAMP
        ));

        // Bright subsurface cerulean scatter near bottom center-right (water caustic focusing)
        subsurfacePaint.setShader(new RadialGradient(
            baseRadius * 0.14f, baseRadius * 0.58f, baseRadius * 0.72f,
            new int[]{
                Color.argb(155, 78, 204, 255),
                Color.argb(68, 32, 132, 242),
                Color.argb(0, 12, 52, 128)
            },
            new float[]{0.0f, 0.48f, 1.0f},
            Shader.TileMode.CLAMP
        ));

        // 3D Fresnel glass rim highlight
        rimPaint.setShader(new LinearGradient(
            -baseRadius, -baseRadius, baseRadius, baseRadius,
            new int[]{
                Color.argb(225, 198, 238, 255),
                Color.argb(105, 62, 156, 255),
                Color.argb(38, 12, 42, 102),
                Color.argb(185, 92, 206, 255)
            },
            new float[]{0.0f, 0.32f, 0.68f, 1.0f},
            Shader.TileMode.CLAMP
        ));
        rimPaint.setStrokeWidth(Math.max(2f, baseRadius * 0.026f));

        // Glossy curved upper-left liquid meniscus specular reflection
        specPaint.setShader(new LinearGradient(
            -baseRadius * 0.48f, -baseRadius * 0.80f,
            baseRadius * 0.24f, -baseRadius * 0.18f,
            new int[]{
                Color.argb(215, 240, 250, 255),
                Color.argb(95, 156, 218, 255),
                Color.argb(0, 135, 205, 255)
            },
            new float[]{0.0f, 0.48f, 1.0f},
            Shader.TileMode.CLAMP
        ));

        // Subtle cool bottom-right Fresnel glass bounce arc
        bouncePaint.setShader(new LinearGradient(
            -baseRadius * 0.2f, baseRadius * 0.85f,
            baseRadius * 0.85f, baseRadius * 0.15f,
            new int[]{
                Color.argb(0, 96, 210, 255),
                Color.argb(165, 126, 224, 255),
                Color.argb(0, 96, 210, 255)
            },
            new float[]{0.0f, 0.52f, 1.0f},
            Shader.TileMode.CLAMP
        ));
        bouncePaint.setStrokeWidth(Math.max(2f, baseRadius * 0.030f));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        viewVisible = (getVisibility() == VISIBLE);
        windowVisible = (getWindowVisibility() == VISIBLE);
        updateAnimationVisibility();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopLoop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        windowVisible = (visibility == VISIBLE);
        updateAnimationVisibility();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        viewVisible = (visibility == VISIBLE) && (getVisibility() == VISIBLE);
        updateAnimationVisibility();
    }

    private void updateAnimationVisibility() {
        if (isAttachedToWindow() && windowVisible && viewVisible) {
            startLoop();
        } else {
            stopLoop();
        }
    }

    private void startLoop() {
        if (animator != null && animator.isRunning()) return;
        lastFrameNanos = System.nanoTime();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1000L);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                long now = System.nanoTime();
                float dt = (now - lastFrameNanos) / 1_000_000_000f;
                lastFrameNanos = now;
                if (dt > 0.05f) dt = 0.05f;
                if (dt <= 0f) return;
                timeSec += dt;

                // Fluid damped state morphing (snappier transitions between modes)
                float blendSpeed = Math.min(1f, dt * 6.5f);
                wListening += ((state == OrbState.LISTENING ? 1f : 0f) - wListening) * blendSpeed;
                wThinking += ((state == OrbState.THINKING ? 1f : 0f) - wThinking) * blendSpeed;
                wSpeaking += ((state == OrbState.SPEAKING ? 1f : 0f) - wSpeaking) * blendSpeed;

                // Asymmetric liquid audio smoothing
                float audioRate = targetAudio > smoothAudio ? 15f : 5.5f;
                smoothAudio += (targetAudio - smoothAudio) * Math.min(1f, dt * audioRate);

                // Tactile elastic tap ripple decay
                if (tapEnergy > 0.001f) {
                    tapEnergy *= (float) Math.pow(0.06, dt);
                } else {
                    tapEnergy = 0f;
                }
                if (tapRipplePhase >= 0f) {
                    tapRipplePhase += dt * 1.55f;
                    if (tapRipplePhase >= 1f) {
                        tapRipplePhase = -1f;
                    }
                }

                invalidate();
            }
        });
        animator.start();
    }

    private void stopLoop() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (baseRadius <= 1f) return;

        // 3D zero-gravity Lissajous buoyancy drift
        float normFloatX = (float) Math.sin(timeSec * 0.88f);
        float normFloatY = (float) (Math.sin(timeSec * 1.42f) * 0.82 + Math.cos(timeSec * 0.68f) * 0.18);
        float floatX = normFloatX * baseRadius * 0.09f;
        float floatY = normFloatY * baseRadius * 0.13f;

        // Velocity-coupled squash-and-stretch
        float rawVelY = (floatY - prevFloatY) / Math.max(1f, baseRadius * 0.04f);
        prevFloatY = floatY;
        floatVelY += (rawVelY - floatVelY) * 0.22f;
        float stretch = Math.max(-0.048f, Math.min(0.048f, Math.abs(floatVelY) * 0.085f));

        // Tactile tap wobble
        float tapWobble = tapEnergy * (float) Math.sin(timeSec * 25.0f) * 0.085f;

        // Dynamic scale with distinct breathing energy per state
        float breathe = 1f + (float) Math.sin(timeSec * (2.0f + wThinking * 1.4f)) * (0.030f + wThinking * 0.012f);
        float audioScale = smoothAudio * 0.11f * wListening;
        float speakPulse = wSpeaking * (float) (
            Math.sin(timeSec * 11.5) * 0.036 + Math.sin(timeSec * 18.2) * 0.018
        );
        float thinkPulse = wThinking * (float) (
            Math.sin(timeSec * 6.8) * 0.028 + Math.cos(timeSec * 12.6) * 0.012
        );
        float r = baseRadius * (breathe + audioScale + speakPulse + thinkPulse);

        // 1. Grounded 3D floating elliptical shadow below the droplet
        drawFloatingShadow(canvas, floatX, normFloatY, r);

        // Precompute 3D perspective orbiting satellite micro-droplets
        computeOrbitingMotes3D(r);

        canvas.save();
        canvas.translate(cx + floatX, cy + floatY);

        // 2. Ambient sapphire aura behind droplet
        float glowScale = 0.96f + 0.16f * wListening + 0.24f * wSpeaking
            + 0.14f * wThinking + smoothAudio * 0.22f + tapEnergy * 0.15f;
        canvas.save();
        canvas.scale(glowScale, glowScale);
        canvas.drawCircle(0f, 0f, baseRadius * 2.25f, glowPaint);
        canvas.restore();

        // 3. BACK 3D orbital wave/interference/echo rings (behind the droplet)
        draw3DRingsLayer(canvas, r, true);
        drawOrbitingMotesPass(canvas, true);

        // 4. Tactile expanding tap ripple
        if (tapRipplePhase >= 0f) {
            draw3DTapRipple(canvas, r, tapRipplePhase);
        }

        // 5. Organic 3D water droplet sphere body
        canvas.save();
        float sx = 1f - stretch * 0.52f + tapWobble;
        float sy = 1f + stretch - tapWobble * 0.78f;
        canvas.scale(sx, sy);

        buildDropletPath(r);

        // Volumetric base sphere fill
        canvas.drawPath(orbPath, bodyPaint);

        // Clipped 3D interior lighting, caustic parallax & active states
        canvas.save();
        canvas.clipPath(orbPath);

        // Subtle 3D parallax offset simulating refraction through curved water volume
        float parallaxX = -normFloatX * r * 0.11f;
        float parallaxY = -normFloatY * r * 0.09f;

        canvas.save();
        canvas.translate(parallaxX, parallaxY);
        canvas.drawCircle(0f, 0f, r * 1.15f, subsurfacePaint);
        drawLivingFluidCore(canvas, r);

        if (wListening > 0.02f) {
            drawListeningInnerWaves(canvas, r, wListening);
        }
        if (wThinking > 0.02f) {
            drawThinkingDistortion(canvas, r, wThinking);
        }
        if (wSpeaking > 0.02f) {
            drawSpeakingInnerOscillation(canvas, r, wSpeaking);
        }
        canvas.restore();

        // Lower-right volumetric dark terminator shadow (keeps strong 3D sphericity)
        canvas.drawCircle(0f, 0f, r * 1.35f, shadowSidePaint);

        canvas.restore();

        // Glossy 3D meniscus highlights, bottom Fresnel bounce & outer rim
        drawGlossy3DHighlights(canvas, r, normFloatX, normFloatY);
        canvas.drawPath(orbPath, rimPaint);

        canvas.restore();

        // 6. FRONT 3D orbital wave/interference/echo rings & front micro-droplets (in front of droplet!)
        draw3DRingsLayer(canvas, r, false);
        drawOrbitingMotesPass(canvas, false);

        canvas.restore();
    }

    private void drawFloatingShadow(Canvas canvas, float floatX, float normFloatY, float r) {
        // When orb rises (normFloatY < 0), shadow widens & softens; when orb dips, shadow tightens & darkens
        float heightFactor = (1f - normFloatY) * 0.5f; // 0 = low, 1 = high
        float shadowRx = r * (0.68f + heightFactor * 0.28f + smoothAudio * 0.12f * wListening);
        float shadowRy = r * (0.14f + heightFactor * 0.06f);
        float shadowCenterY = cy + baseRadius * 1.48f;
        float shadowCenterX = cx + floatX * 0.65f;

        canvas.save();
        canvas.translate(shadowCenterX, shadowCenterY);
        canvas.scale(shadowRx, shadowRy);
        shadowPaint.setAlpha((int) (185f - heightFactor * 75f));
        shadowRect.set(-1f, -1f, 1f, 1f);
        canvas.drawOval(shadowRect, shadowPaint);
        canvas.restore();
    }

    private void computeOrbitingMotes3D(float r) {
        float speedMul = 1f + wListening * 0.85f + wThinking * 2.5f + wSpeaking * 1.35f;
        for (int i = 0; i < MOTE_COUNT; i++) {
            float seed = i * (TWO_PI / MOTE_COUNT);
            float theta = seed + timeSec * (0.65f + (i % 3) * 0.20f) * speedMul;
            float orbitTiltX = 0.36f + (i % 3) * 0.22f; // tilted orbital planes
            float thinkJitter = wThinking * (float) Math.cos(timeSec * 14f + i * 2.3f) * 0.10f;
            float speakPulse = wSpeaking * (float) Math.sin(timeSec * 12f + i * 1.1f) * 0.08f;
            float orbitR = r * (1.26f + (i % 3) * 0.13f + thinkJitter + speakPulse
                + smoothAudio * 0.20f * wListening);

            // 3D position on tilted plane
            float x3 = (float) Math.cos(theta) * orbitR;
            float z3 = (float) Math.sin(theta) * orbitR;
            float y3 = z3 * (float) Math.sin(orbitTiltX) * ((i % 2 == 0) ? 1f : -1f)
                + (float) Math.sin(theta * 2f + timeSec * 1.1f) * r * 0.06f;

            float persp = PERSPECTIVE_FOCAL / (PERSPECTIVE_FOCAL + (z3 / Math.max(1f, r)));
            moteX[i] = x3 * persp;
            moteY[i] = y3 * persp;
            moteZ[i] = z3; // > 0 is behind the orb, <= 0 is in front
            float baseDot = r * (0.030f + (i % 2) * 0.020f + smoothAudio * 0.016f * wListening);
            moteR[i] = baseDot * persp;

            float depthFade = Math.max(0.30f, Math.min(1.0f, (persp - 0.65f) / 0.65f));
            moteAlpha[i] = (int) (depthFade * (175f + 55f * (0.5f + 0.5f * (float) Math.sin(timeSec * 2.6f + seed))));
        }
    }

    private void drawOrbitingMotesPass(Canvas canvas, boolean backPass) {
        for (int i = 0; i < MOTE_COUNT; i++) {
            boolean isBack = moteZ[i] > 0f;
            if (isBack != backPass) continue;

            int alpha = moteAlpha[i];
            if (alpha <= 5) continue;

            // Soft micro-halo
            moteGlowPaint.setColor(Color.argb((int) (alpha * 0.35f), 82, 194, 255));
            canvas.drawCircle(moteX[i], moteY[i], moteR[i] * 2.15f, moteGlowPaint);

            // Bright liquid droplet bead
            motePaint.setColor(backPass
                ? Color.argb(alpha, 96, 178, 255)
                : Color.argb(alpha, 195, 236, 255));
            canvas.drawCircle(moteX[i], moteY[i], moteR[i], motePaint);
        }
    }

    private void draw3DRingsLayer(Canvas canvas, float r, boolean backPass) {
        // IDLE subtle tilted halo ring
        float wIdle = Math.max(0f, 1f - wListening - wThinking - wSpeaking);
        if (wIdle > 0.03f) {
            float tilt = 0.30f + (float) Math.sin(timeSec * 0.7f) * 0.08f;
            drawTilted3DRing(
                canvas, r, r * 1.30f, tilt, (float) Math.sin(timeSec * 0.45f) * 0.22f,
                0f, 0f, Math.max(1.4f, r * 0.015f),
                Color.argb((int) (wIdle * 72f), 96, 190, 255),
                backPass
            );
        }

        // LISTENING: 3D tilted expanding liquid water waves
        if (wListening > 0.02f) {
            int count = 4;
            float speed = 0.72f + smoothAudio * 0.60f;
            for (int i = 0; i < count; i++) {
                float p = (timeSec * speed + i / (float) count) % 1f;
                float ringR = r * (1.04f + p * (0.95f + smoothAudio * 0.32f));
                float fade = (1f - p) * (1f - p);
                int alpha = (int) (wListening * fade * (170f + smoothAudio * 85f));
                if (alpha <= 3) continue;

                float tilt = 0.32f + i * 0.06f;
                float roll = (float) Math.sin(timeSec * 0.9f + i) * 0.16f;
                float warp = r * (0.032f + smoothAudio * 0.042f) * p;
                drawTilted3DRing(
                    canvas, r, ringR, tilt, roll, warp, timeSec * 5.0f + i * 1.4f,
                    Math.max(1.8f, r * (0.036f * (1f - p * 0.55f))),
                    Color.argb(alpha, 108, 214, 255),
                    backPass
                );
            }
        }

        // THINKING: 3-axis counter-rotating 3D gyroscopic interference rings + traveling sparks
        if (wThinking > 0.02f) {
            float rot1 = timeSec * 2.9f;
            float rot2 = -timeSec * 3.8f;
            float rot3 = timeSec * 4.5f;
            float tilt1 = 0.42f + (float) Math.sin(timeSec * 2.2f) * 0.15f;
            float tilt2 = -0.38f + (float) Math.cos(timeSec * 2.6f) * 0.14f;
            float tilt3 = 0.78f + (float) Math.sin(timeSec * 1.7f) * 0.12f;

            drawTilted3DPartialArcs(
                canvas, r, r * 1.26f, tilt1, rot1, 4, 0.70f,
                Math.max(2f, r * 0.026f),
                Color.argb((int) (wThinking * 185f), 132, 198, 255),
                backPass
            );
            drawTilted3DPartialArcs(
                canvas, r, r * 1.44f, tilt2, rot2, 3, 0.56f,
                Math.max(1.8f, r * 0.020f),
                Color.argb((int) (wThinking * 155f), 102, 224, 255),
                backPass
            );
            drawTilted3DPartialArcs(
                canvas, r, r * 1.15f, tilt3, rot3, 2, 0.42f,
                Math.max(1.6f, r * 0.017f),
                Color.argb((int) (wThinking * 165f), 184, 234, 255),
                backPass
            );

            drawRingCometSpark(canvas, r, r * 1.26f, tilt1, rot1, wThinking, backPass);
            drawRingCometSpark(canvas, r, r * 1.44f, tilt2, rot2 + 1.8f, wThinking, backPass);
            drawRingCometSpark(canvas, r, r * 1.15f, tilt3, rot3 + 3.2f, wThinking, backPass);
        }

        // SPEAKING: resonant 3D echo vibration rings
        if (wSpeaking > 0.02f) {
            int count = 3;
            for (int i = 0; i < count; i++) {
                float p = (timeSec * 1.6f + i / (float) count) % 1f;
                float ringR = r * (1.05f + p * 0.76f);
                float fade = (1f - p) * (1f - p);
                int alpha = (int) (wSpeaking * fade * 185f);
                if (alpha <= 3) continue;
                float tilt = 0.28f + (i - 1) * 0.12f;
                drawTilted3DRing(
                    canvas, r, ringR, tilt, (i - 1) * 0.18f,
                    r * 0.018f, timeSec * 14f + i,
                    Math.max(2f, r * (0.032f * (1f - p * 0.5f))),
                    Color.argb(alpha, 134, 228, 255),
                    backPass
                );
            }
        }
    }

    private void draw3DTapRipple(Canvas canvas, float r, float p) {
        float ringR = r * (1.02f + p * 0.96f);
        int alpha = (int) ((1f - p) * (1f - p) * 200f);
        if (alpha <= 3) return;
        drawTilted3DRing(
            canvas, r, ringR, 0.34f, 0f, 0f, 0f,
            Math.max(2f, r * 0.036f * (1f - p * 0.6f)),
            Color.argb(alpha, 168, 232, 255),
            false
        );
    }

    private void drawTilted3DRing(
        Canvas canvas, float orbR, float ringR, float tiltSin, float rollAngle,
        float warpAmp, float warpPhase, float strokeWidth, int color, boolean backPass
    ) {
        ringPaint.setStrokeWidth(strokeWidth);
        ringPaint.setColor(color);

        float cosRoll = (float) Math.cos(rollAngle);
        float sinRoll = (float) Math.sin(rollAngle);
        wavePath.reset();
        boolean inSegment = false;

        for (int i = 0; i <= RING_SEGMENTS; i++) {
            float a = (i / (float) RING_SEGMENTS) * TWO_PI;
            float zRaw = (float) Math.sin(a);
            boolean isBack = zRaw > 0f;

            if (isBack != backPass) {
                inSegment = false;
                continue;
            }

            float rr = ringR + (warpAmp > 0f ? (float) Math.sin(a * 4f + warpPhase) * warpAmp : 0f);
            float x3 = (float) Math.cos(a) * rr;
            float z3 = zRaw * rr;
            float y3 = z3 * tiltSin;

            // Subtle roll rotation
            float rx = x3 * cosRoll - y3 * sinRoll;
            float ry = x3 * sinRoll + y3 * cosRoll;

            float persp = PERSPECTIVE_FOCAL / (PERSPECTIVE_FOCAL + (z3 / Math.max(1f, orbR)));
            float px = rx * persp;
            float py = ry * persp;

            if (!inSegment) {
                wavePath.moveTo(px, py);
                inSegment = true;
            } else {
                wavePath.lineTo(px, py);
            }
        }
        canvas.drawPath(wavePath, ringPaint);
    }

    private void drawTilted3DPartialArcs(
        Canvas canvas, float orbR, float ringR, float tiltSin, float phaseOffset,
        int arcCount, float arcFraction, float strokeWidth, int color, boolean backPass
    ) {
        ringPaint.setStrokeWidth(strokeWidth);
        ringPaint.setColor(color);
        float span = (TWO_PI / arcCount) * arcFraction;

        for (int arc = 0; arc < arcCount; arc++) {
            float startA = phaseOffset + arc * (TWO_PI / arcCount);
            wavePath.reset();
            boolean inSeg = false;
            int steps = 18;
            for (int s = 0; s <= steps; s++) {
                float a = startA + (s / (float) steps) * span;
                float zRaw = (float) Math.sin(a);
                boolean isBack = zRaw > 0f;
                if (isBack != backPass) {
                    inSeg = false;
                    continue;
                }
                float jitter = (float) Math.sin(a * 6f + timeSec * 18f) * orbR * 0.020f;
                float rr = ringR + jitter;
                float x3 = (float) Math.cos(a) * rr;
                float z3 = zRaw * rr;
                float y3 = z3 * tiltSin;
                float persp = PERSPECTIVE_FOCAL / (PERSPECTIVE_FOCAL + (z3 / Math.max(1f, orbR)));
                float px = x3 * persp;
                float py = y3 * persp;
                if (!inSeg) {
                    wavePath.moveTo(px, py);
                    inSeg = true;
                } else {
                    wavePath.lineTo(px, py);
                }
            }
            canvas.drawPath(wavePath, ringPaint);
        }
    }

    private void drawRingCometSpark(
        Canvas canvas, float orbR, float ringR, float tiltSin, float angle, float weight, boolean backPass
    ) {
        float zRaw = (float) Math.sin(angle);
        boolean isBack = zRaw > 0f;
        if (isBack != backPass) return;

        float x3 = (float) Math.cos(angle) * ringR;
        float z3 = zRaw * ringR;
        float y3 = z3 * tiltSin;
        float persp = PERSPECTIVE_FOCAL / (PERSPECTIVE_FOCAL + (z3 / Math.max(1f, orbR)));
        float px = x3 * persp;
        float py = y3 * persp;

        int haloAlpha = (int) (weight * (backPass ? 75f : 120f));
        cometPaint.setColor(Color.argb(haloAlpha, 118, 226, 255));
        canvas.drawCircle(px, py, orbR * 0.095f * persp, cometPaint);

        int coreAlpha = (int) (weight * (backPass ? 165f : 240f));
        cometPaint.setColor(Color.argb(coreAlpha, 232, 248, 255));
        canvas.drawCircle(px, py, orbR * 0.036f * persp, cometPaint);
    }

    private void buildDropletPath(float r) {
        float idleWeight = Math.max(0.25f, 1f - 0.5f * (wListening + wThinking + wSpeaking));
        for (int i = 0; i < CONTOUR_POINTS; i++) {
            float a = (i / (float) CONTOUR_POINTS) * TWO_PI;

            // Suspended water droplet profile (slightly buoyant upper dome)
            float sinA = (float) Math.sin(a);
            float dropletBias = sinA < 0f
                ? (-sinA) * (-sinA) * 0.068f
                : -sinA * 0.016f;

            float idleWave = (float) (
                Math.sin(a * 2f + timeSec * 1.9f) * 0.026 +
                Math.cos(a * 3f - timeSec * 1.5f) * 0.018 +
                Math.sin(a * 4f + timeSec * 2.5f) * 0.008
            ) * idleWeight;

            float listenAmp = 0.046f + smoothAudio * 0.070f;
            float listenWave = (float) (
                Math.sin(a * 3f + timeSec * 5.2f) * listenAmp +
                Math.sin(a * 5f - timeSec * 3.8f) * (listenAmp * 0.48f)
            );

            float thinkWave = (float) (
                Math.sin(a * 7f + timeSec * 15.0f) * 0.036 +
                Math.cos(a * 11f - timeSec * 19.5f) * 0.026 +
                Math.sin(a * 15f + timeSec * 25.0f) * 0.014
            );

            float speakWave = (float) (
                Math.sin(a * 6f + timeSec * 18.0f) * 0.032 +
                Math.cos(a * 9f - timeSec * 23.0f) * 0.020 +
                Math.sin(a * 2f + timeSec * 11.0f) * 0.018
            );

            float tapWave = tapEnergy * (float) Math.sin(a * 4f - timeSec * 24f) * 0.055f;

            float offset = dropletBias + idleWave + tapWave
                + listenWave * wListening
                + thinkWave * wThinking
                + speakWave * wSpeaking;

            float rr = r * (1f + offset);
            ptX[i] = (float) Math.cos(a) * rr;
            ptY[i] = (float) Math.sin(a) * rr;
        }

        orbPath.reset();
        float startX = (ptX[CONTOUR_POINTS - 1] + ptX[0]) * 0.5f;
        float startY = (ptY[CONTOUR_POINTS - 1] + ptY[0]) * 0.5f;
        orbPath.moveTo(startX, startY);
        for (int i = 0; i < CONTOUR_POINTS; i++) {
            int next = (i + 1) % CONTOUR_POINTS;
            float midX = (ptX[i] + ptX[next]) * 0.5f;
            float midY = (ptY[i] + ptY[next]) * 0.5f;
            orbPath.quadTo(ptX[i], ptY[i], midX, midY);
        }
        orbPath.close();
    }

    private void drawLivingFluidCore(Canvas canvas, float r) {
        float flowX1 = (float) Math.cos(timeSec * 1.15f) * r * 0.24f;
        float flowY1 = (float) Math.sin(timeSec * 0.92f) * r * 0.20f + r * 0.14f;
        innerWavePaint.setColor(Color.argb(66, 56, 162, 255));
        canvas.drawCircle(flowX1, flowY1, r * 0.62f, innerWavePaint);

        float flowX2 = (float) Math.sin(timeSec * 1.38f + 1.4f) * r * 0.28f;
        float flowY2 = (float) Math.cos(timeSec * 1.08f + 0.8f) * r * 0.20f - r * 0.08f;
        innerWavePaint.setColor(Color.argb(54, 108, 214, 255));
        canvas.drawCircle(flowX2, flowY2, r * 0.42f, innerWavePaint);

        float idleFade = Math.max(0.25f, 1f - 0.7f * (wListening + wThinking + wSpeaking));
        drawFilledLiquidWave(
            canvas, r,
            r * (0.28f + (float) Math.sin(timeSec * 1.2f) * 0.06f),
            r * 0.065f,
            1.65f,
            timeSec * 2.1f,
            Color.argb((int) (idleFade * 70f), 64, 178, 255)
        );
    }

    private void drawListeningInnerWaves(Canvas canvas, float r, float weight) {
        // 1. Expanding concentric acoustic water ripples inside the droplet
        for (int i = 0; i < 3; i++) {
            float p = (timeSec * (0.95f + smoothAudio * 0.75f) + i / 3f) % 1f;
            float rippleR = r * (0.18f + p * (0.86f + smoothAudio * 0.14f));
            float fade = (1f - p) * (1f - p);
            int alpha = (int) (weight * fade * (120f + smoothAudio * 115f));
            if (alpha <= 4) continue;
            vibLinePaint.setStrokeWidth(Math.max(1.5f, r * (0.022f * (1f - p * 0.45f))));
            vibLinePaint.setColor(Color.argb(alpha, 152, 232, 255));
            canvas.drawCircle(0f, 0f, rippleR, vibLinePaint);
        }

        // 2. Layered breathing liquid waves driven by live RMS volume
        float ampBase = r * (0.11f + smoothAudio * 0.18f);
        drawFilledLiquidWave(canvas, r, r * 0.08f, ampBase, 2.4f, timeSec * 5.2f,
            Color.argb((int) (weight * 115f), 42, 168, 255));
        drawFilledLiquidWave(canvas, r, r * 0.24f, ampBase * 0.90f, 3.2f, -timeSec * 4.4f + 1.1f,
            Color.argb((int) (weight * 148f), 112, 222, 255));
        drawStrokedWaveCrest(canvas, r, r * 0.08f, ampBase, 2.4f, timeSec * 5.2f,
            Color.argb((int) (weight * 215f), 204, 242, 255), Math.max(2f, r * 0.022f));

        // 3. Responsive equatorial acoustic waveform arc across the droplet center
        wavePath.reset();
        float spanW = r * 1.66f;
        float left = -spanW * 0.5f;
        float eqAmp = r * (0.055f + smoothAudio * 0.24f);
        for (int i = 0; i <= WAVE_POINTS; i++) {
            float t = i / (float) WAVE_POINTS;
            float x = left + t * spanW;
            float env = (float) Math.sin(t * Math.PI);
            env = env * env;
            float curveY = env * r * 0.06f; // subtle 3D spherical curvature
            float wave = (float) (
                Math.sin(t * TWO_PI * 3.8f - timeSec * 10.5f) * 0.72 +
                Math.cos(t * TWO_PI * 7.2f + timeSec * 14.0f) * 0.28
            ) * eqAmp * env;
            float y = curveY + wave;
            if (i == 0) wavePath.moveTo(x, y);
            else wavePath.lineTo(x, y);
        }
        vibLinePaint.setStrokeWidth(Math.max(2f, r * 0.026f));
        vibLinePaint.setColor(Color.argb((int) (weight * (150f + smoothAudio * 95f)), 222, 248, 255));
        canvas.drawPath(wavePath, vibLinePaint);
    }

    private void drawFilledLiquidWave(
        Canvas canvas, float r, float yBase, float amp, float freq, float phase, int color
    ) {
        wavePath.reset();
        float left = -r * 1.32f;
        float width = r * 2.64f;
        wavePath.moveTo(left, r * 1.38f);
        for (int i = 0; i <= WAVE_POINTS; i++) {
            float t = i / (float) WAVE_POINTS;
            float x = left + t * width;
            float y = yBase
                + (float) Math.sin(t * TWO_PI * freq + phase) * amp
                + (float) Math.cos(t * TWO_PI * (freq * 0.5f) - phase * 0.72f) * (amp * 0.42f);
            wavePath.lineTo(x, y);
        }
        wavePath.lineTo(left + width, r * 1.38f);
        wavePath.close();
        innerWavePaint.setColor(color);
        canvas.drawPath(wavePath, innerWavePaint);
    }

    private void drawStrokedWaveCrest(
        Canvas canvas, float r, float yBase, float amp, float freq, float phase, int color, float stroke
    ) {
        wavePath.reset();
        float left = -r * 1.32f;
        float width = r * 2.64f;
        for (int i = 0; i <= WAVE_POINTS; i++) {
            float t = i / (float) WAVE_POINTS;
            float x = left + t * width;
            float y = yBase
                + (float) Math.sin(t * TWO_PI * freq + phase) * amp
                + (float) Math.cos(t * TWO_PI * (freq * 0.5f) - phase * 0.72f) * (amp * 0.42f);
            if (i == 0) wavePath.moveTo(x, y);
            else wavePath.lineTo(x, y);
        }
        vibLinePaint.setStrokeWidth(stroke);
        vibLinePaint.setColor(color);
        canvas.drawPath(wavePath, vibLinePaint);
    }

    private void drawThinkingDistortion(Canvas canvas, float r, float weight) {
        // 1. Sweeping translucent vertical refraction band through the core
        float sweepX = (float) Math.sin(timeSec * 2.4f) * r * 0.85f;
        innerWavePaint.setColor(Color.argb((int) (weight * 58f), 120, 214, 255));
        specRect.set(sweepX - r * 0.22f, -r * 1.1f, sweepX + r * 0.22f, r * 1.1f);
        canvas.drawRect(specRect, innerWavePaint);

        // 2. Internal 3D neural constellation nodes & trembling synapse connections
        for (int i = 0; i < NODE_COUNT; i++) {
            float seed = i * 2.09f;
            float lon = timeSec * (1.35f + (i % 3) * 0.35f) + seed;
            float lat = (float) Math.sin(timeSec * (0.9f + (i % 2) * 0.45f) + seed * 1.3f) * 1.05f;
            float orbit = r * (0.34f + (i % 3) * 0.16f);
            float x3 = (float) (Math.cos(lat) * Math.cos(lon)) * orbit;
            float y3 = (float) Math.sin(lat) * orbit * 0.85f;
            float z3 = (float) (Math.cos(lat) * Math.sin(lon)) * orbit;
            float persp = PERSPECTIVE_FOCAL / (PERSPECTIVE_FOCAL + (z3 / Math.max(1f, r)));
            nodeX[i] = x3 * persp;
            nodeY[i] = y3 * persp;
            nodeZ[i] = z3;
            nodeR[i] = r * (0.024f + 0.016f * (float) Math.abs(Math.sin(timeSec * 5f + seed))) * persp;
        }

        float maxLinkDist = r * 0.78f;
        float maxLinkDistSq = maxLinkDist * maxLinkDist;
        nodeLinePaint.setStrokeWidth(Math.max(1.2f, r * 0.012f));
        for (int i = 0; i < NODE_COUNT; i++) {
            for (int j = i + 1; j < NODE_COUNT; j++) {
                float dx = nodeX[i] - nodeX[j];
                float dy = nodeY[i] - nodeY[j];
                float dSq = dx * dx + dy * dy;
                if (dSq < maxLinkDistSq) {
                    float strength = 1f - (float) Math.sqrt(dSq) / maxLinkDist;
                    int alpha = (int) (weight * strength * 145f);
                    if (alpha > 6) {
                        nodeLinePaint.setColor(Color.argb(alpha, 146, 224, 255));
                        canvas.drawLine(nodeX[i], nodeY[i], nodeX[j], nodeY[j], nodeLinePaint);
                    }
                }
            }
        }

        for (int i = 0; i < NODE_COUNT; i++) {
            int glowA = (int) (weight * 90f);
            cometPaint.setColor(Color.argb(glowA, 96, 206, 255));
            canvas.drawCircle(nodeX[i], nodeY[i], nodeR[i] * 2.4f, cometPaint);
            int coreA = (int) (weight * 225f);
            cometPaint.setColor(Color.argb(coreA, 224, 246, 255));
            canvas.drawCircle(nodeX[i], nodeY[i], nodeR[i], cometPaint);
        }

        // 3. Subtle interference distortion scanlines
        for (int line = 0; line < 4; line++) {
            wavePath.reset();
            float left = -r * 1.24f;
            float width = r * 2.48f;
            float yOff = (line - 1.5f) * r * 0.23f;
            for (int i = 0; i <= WAVE_POINTS; i++) {
                float t = i / (float) WAVE_POINTS;
                float x = left + t * width;
                float jitter = (float) (
                    Math.sin(t * 28f + timeSec * (17f + line * 3.4f)) * 0.088 +
                    Math.cos(t * 45f - timeSec * (22f + line * 2.6f)) * 0.052
                ) * r;
                float y = yOff + jitter;
                if (i == 0) wavePath.moveTo(x, y);
                else wavePath.lineTo(x, y);
            }
            vibLinePaint.setStrokeWidth(Math.max(1.6f, r * (line == 1 || line == 2 ? 0.022f : 0.013f)));
            int alpha = (int) (weight * (line == 1 ? 185f : 112f));
            vibLinePaint.setColor(Color.argb(alpha, 152, 218, 255));
            canvas.drawPath(wavePath, vibLinePaint);
        }

        // 4. Shimmering micro-turbulence grains
        for (int k = 0; k < 14; k++) {
            float seed = k * 1.73f;
            float frameStep = (float) Math.floor(timeSec * 16f + k * 0.35f);
            float fx = (float) Math.sin(frameStep * 12.9898f + seed * 78.233f) * r * 0.72f;
            float fy = (float) Math.cos(frameStep * 39.3468f + seed * 11.135f) * r * 0.64f;
            float dotR = r * (0.016f + 0.020f * (float) Math.abs(Math.sin(timeSec * 10f + seed)));
            int alpha = (int) (weight * (75f + 95f * (float) Math.abs(Math.cos(frameStep + seed))));
            grainPaint.setColor(Color.argb(alpha, 192, 234, 255));
            canvas.drawCircle(fx, fy, dotR, grainPaint);
        }
    }

    private void drawSpeakingInnerOscillation(Canvas canvas, float r, float weight) {
        float envMod = 0.70f + 0.30f * (float) Math.sin(timeSec * 8.4f);
        for (int layer = 0; layer < 4; layer++) {
            wavePath.reset();
            float left = -r * 1.08f;
            float width = r * 2.16f;
            float freq = 3.2f + layer * 1.6f;
            float speed = 13.5f + layer * 4.2f;
            float amp = r * (0.31f - layer * 0.055f) * envMod;

            for (int i = 0; i <= WAVE_POINTS; i++) {
                float t = i / (float) WAVE_POINTS;
                float x = left + t * width;
                float env = (float) Math.sin(t * Math.PI);
                env = env * env;
                float y = (float) (
                    Math.sin(t * TWO_PI * freq - timeSec * speed + layer * 1.0f) * 0.76 +
                    Math.sin(t * TWO_PI * (freq * 1.75f) + timeSec * (speed * 0.68f)) * 0.24
                ) * amp * env;
                if (i == 0) wavePath.moveTo(x, y);
                else wavePath.lineTo(x, y);
            }

            vibLinePaint.setStrokeWidth(Math.max(1.8f, r * (layer == 0 ? 0.036f : 0.019f)));
            int alpha = (int) (weight * (layer == 0 ? 240f : layer == 1 ? 170f : layer == 2 ? 125f : 88f));
            vibLinePaint.setColor(Color.argb(alpha, 130 + layer * 22, 234 - layer * 10, 255));
            canvas.drawPath(wavePath, vibLinePaint);
        }
    }

    private void drawGlossy3DHighlights(Canvas canvas, float r, float normFloatX, float normFloatY) {
        // Primary moving meniscus reflection following 3D float sway
        float shiftX = normFloatX * r * 0.05f;
        float shiftY = normFloatY * r * 0.03f;
        canvas.save();
        canvas.rotate(-28f);
        specRect.set(-r * 0.46f + shiftX, -r * 0.80f + shiftY, r * 0.26f + shiftX, -r * 0.34f + shiftY);
        canvas.drawOval(specRect, specPaint);
        canvas.restore();

        // Crisp 3D droplet pinpoint glint
        canvas.drawCircle(-r * 0.46f + shiftX, -r * 0.31f + shiftY, r * 0.058f, dotSpecPaint);
        // Subtle second tiny reflection beside main glint
        dotSpecPaint.setAlpha(135);
        canvas.drawCircle(-r * 0.34f + shiftX, -r * 0.47f + shiftY, r * 0.026f, dotSpecPaint);
        dotSpecPaint.setAlpha(235);

        // Cool bottom-right Fresnel bounce arc on glass edge
        bounceRect.set(-r * 0.86f, -r * 0.86f, r * 0.86f, r * 0.86f);
        canvas.drawArc(bounceRect, 22f, 68f, false, bouncePaint);
    }
}
