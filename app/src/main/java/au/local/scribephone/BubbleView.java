package au.local.scribephone;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Floating Risograph enamel-token trigger: warm marigold when idle, coral when
 * recording, with muted soy-ink linework, dashed pulse rings, and a sage draft badge.
 */
final class BubbleView extends View {
    interface Listener {
        void onTap();
        void onLongPress();
        void onDragStart();
        void onDrag(float dx, float dy);
        void onDragEnd();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable markIcon;
    private final Drawable stopIcon;
    private final ValueAnimator pulse;
    private final int slop;
    private Listener listener;
    private boolean recording;
    private boolean hasDraft;
    private float phase;
    private float downRawX, downRawY;
    private boolean dragging;
    private boolean longPressed;
    private boolean pressed;
    private final Runnable longPressRunnable = this::fireLongPress;

    BubbleView(Context context) {
        super(context);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        setClickable(true);
        setFocusable(true);
        markIcon = context.getDrawable(R.drawable.ic_scribe_mark);
        stopIcon = context.getDrawable(R.drawable.ic_stop);
        slop = Ui.touchSlop(context);

        dashStroke.setStyle(Paint.Style.STROKE);
        dashStroke.setStrokeWidth(Ui.dpf(context, 1.4f));
        dashStroke.setPathEffect(new DashPathEffect(
                new float[]{Ui.dpf(context, 4.5f), Ui.dpf(context, 3.5f)}, 0f));

        pulse = ValueAnimator.ofFloat(0f, 1f);
        pulse.setDuration(4200);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setInterpolator(new LinearInterpolator());
        pulse.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            if (recording) invalidate();
        });
        setContentDescription("Scribe. Tap to start/stop, hold to open panel.");
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    void setRecording(boolean recording) {
        if (this.recording == recording) return;
        this.recording = recording;
        setContentDescription(recording
                ? "Scribe is listening. Tap to stop, hold to open panel."
                : "Scribe. Tap to dictate, hold to open panel.");
        animate().scaleX(1.07f).scaleY(1.07f).setDuration(130).withEndAction(() ->
                animate().scaleX(1f).scaleY(1f).setDuration(200).start()).start();
        invalidate();
    }

    void setHasDraft(boolean hasDraft) {
        if (this.hasDraft == hasDraft) return;
        this.hasDraft = hasDraft;
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!pulse.isStarted()) pulse.start();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(longPressRunnable);
        pulse.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w == 0 || h == 0) return;
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) * 0.34f;
        float t = (float) (SystemClock.uptimeMillis() % 100000) / 1000f;

        if (recording) {
            r *= 1f + 0.035f * (float) Math.sin(t * 5.2f);
        }

        // Expanding dashed coral registration rings while listening
        if (recording) {
            float ringMax = Math.min(w, h) / 2f - Ui.dpf(getContext(), 2f);
            for (int i = 0; i < 2; i++) {
                float p = (phase + i * 0.5f) % 1f;
                float ring = Math.min(ringMax, r + Ui.dpf(getContext(), 4f) + p * Ui.dpf(getContext(), 13f));
                dashStroke.setColor(Ui.alpha(Ui.CORAL, (int) (170 * (1f - p))));
                canvas.drawCircle(cx, cy, ring, dashStroke);
            }
        }

        // Soft tinted riso offset shadow (muted pine, not harsh solid black)
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.alpha(Ui.PINE, 56));
        canvas.drawCircle(cx + Ui.dpf(getContext(), 1.5f), cy + Ui.dpf(getContext(), 2.8f), r, paint);

        // Main enamel token body
        paint.setColor(recording ? Ui.CORAL : Ui.MARIGOLD);
        paint.setShadowLayer(Ui.dpf(getContext(), 9f), 0f, Ui.dpf(getContext(), 3.5f),
                Ui.alpha(Ui.PINE, 54));
        canvas.drawCircle(cx, cy, r, paint);
        paint.clearShadowLayer();

        // Refined muted soy-ink outer rim (thin & warm, never heavy black)
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Ui.dpf(getContext(), 1.4f));
        stroke.setColor(recording ? Ui.alpha(Ui.CORAL_DEEP, 190) : Ui.alpha(Ui.PINE, 130));
        canvas.drawCircle(cx, cy, r, stroke);

        // Delicate inner registration hairline
        stroke.setStrokeWidth(Ui.dpf(getContext(), 0.85f));
        stroke.setColor(recording ? Ui.alpha(Ui.SURFACE_CREAM, 75) : Ui.alpha(Ui.PINE, 42));
        canvas.drawCircle(cx, cy, r * 0.83f, stroke);

        // Center emblem: scribe mark when idle, crisp stop glyph when recording
        Drawable glyph = recording ? stopIcon : markIcon;
        if (glyph != null) {
            int iconSize = Math.round(r * (recording ? 0.72f : 0.86f));
            glyph.setBounds(
                    Math.round(cx - iconSize / 2f),
                    Math.round(cy - iconSize / 2f),
                    Math.round(cx + iconSize / 2f),
                    Math.round(cy + iconSize / 2f));
            glyph.setTint(recording ? Ui.SURFACE_CREAM : Ui.PINE);
            glyph.draw(canvas);
        }

        // Sage ink stamp dot when a draft is waiting
        if (hasDraft) {
            float bx = cx + r * 0.72f;
            float by = cy - r * 0.72f;
            float br = Ui.dpf(getContext(), 5.2f);
            paint.setColor(Ui.SURFACE_CREAM);
            canvas.drawCircle(bx, by, br + Ui.dpf(getContext(), 1.6f), paint);
            paint.setColor(Ui.SAGE);
            canvas.drawCircle(bx, by, br, paint);
            stroke.setStrokeWidth(Ui.dpf(getContext(), 1.1f));
            stroke.setColor(Ui.alpha(Ui.PINE, 125));
            canvas.drawCircle(bx, by, br, stroke);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = event.getRawX();
                downRawY = event.getRawY();
                dragging = false;
                longPressed = false;
                pressed = true;
                animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start();
                postDelayed(longPressRunnable, 430);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getRawX() - downRawX;
                float dy = event.getRawY() - downRawY;
                if (!dragging && Math.hypot(dx, dy) > slop) {
                    dragging = true;
                    removeCallbacks(longPressRunnable);
                    if (listener != null) listener.onDragStart();
                }
                if (dragging && listener != null) listener.onDrag(dx, dy);
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPressRunnable);
                animate().scaleX(1f).scaleY(1f).setDuration(200).start();
                if (dragging) {
                    if (listener != null) listener.onDragEnd();
                } else if (!longPressed) {
                    performClick();
                }
                dragging = false;
                pressed = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPressRunnable);
                animate().scaleX(1f).scaleY(1f).setDuration(170).start();
                if (dragging && listener != null) listener.onDragEnd();
                dragging = false;
                pressed = false;
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void fireLongPress() {
        if (!pressed || dragging || longPressed) return;
        longPressed = true;
        animate().scaleX(0.88f).scaleY(0.88f).setDuration(85).withEndAction(() ->
                animate().scaleX(1f).scaleY(1f).setDuration(220).start()).start();
        if (listener != null) listener.onLongPress();
    }

    @Override public boolean performClick() {
        super.performClick();
        if (listener != null) listener.onTap();
        return true;
    }
}
