package au.local.scribephone;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Playful 9-bar Risograph equalizer alternating coral and deep pine ink. */
final class WaveformView extends View {
    private static final int BARS = 9;
    private static final float[] IDLE_PROFILE = {
            0.22f, 0.34f, 0.24f, 0.42f, 0.28f, 0.38f, 0.22f, 0.32f, 0.20f
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator animator;
    private float phase;
    private boolean active;
    private float level;

    WaveformView(Context context) {
        super(context);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Ui.dpf(context, 3.2f));
        animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
        animator.setDuration(860);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            if (active) invalidate();
        });
    }

    void setActive(boolean active) {
        if (this.active == active) {
            if (active && !animator.isStarted()) animator.start();
            return;
        }
        this.active = active;
        if (active && !animator.isStarted()) animator.start();
        if (!active) animator.cancel();
        invalidate();
    }

    void setLevel(float level) {
        this.level = Math.max(0f, Math.min(1f, level));
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;
        if (active && !animator.isStarted()) animator.start();

        float barW = Ui.dpf(getContext(), 3.2f);
        float gap = Ui.dpf(getContext(), 3.4f);
        float total = barW * BARS + gap * (BARS - 1);
        float x = Math.max(barW / 2f, (w - total) / 2f + barW / 2f);
        float bottom = h - Ui.dpf(getContext(), 3f);
        float maxH = Math.max(Ui.dpf(getContext(), 6f), h - Ui.dpf(getContext(), 6f));

        paint.setStrokeWidth(barW);
        for (int i = 0; i < BARS; i++) {
            float energy;
            if (active) {
                float wave = 0.5f + 0.5f * (float) Math.sin(phase + i * 0.85f);
                energy = 0.24f + 0.52f * wave + level * 0.45f;
                paint.setColor((i % 2 == 0) ? Ui.CORAL : Ui.PINE);
            } else {
                energy = IDLE_PROFILE[i % IDLE_PROFILE.length];
                paint.setColor((i % 2 == 0)
                        ? Ui.alpha(Ui.CORAL, 110)
                        : Ui.alpha(Ui.PINE, 88));
            }
            float barH = Math.max(Ui.dpf(getContext(), 3f), maxH * Math.min(1f, energy));
            canvas.drawLine(x, bottom - barH, x, bottom, paint);
            x += barW + gap;
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (active && !animator.isStarted()) animator.start();
    }

    @Override protected void onDetachedFromWindow() {
        animator.cancel();
        super.onDetachedFromWindow();
    }
}
