package au.local.scribephone;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.TextView;

/** Programmatic styling helpers for Scribe's refined Risograph Memo theme. */
final class Ui {
    // Cotton stock & warm paper surfaces
    static final int PAPER = Color.rgb(245, 239, 228);        // #F5EFE4
    static final int PAPER_DEEP = Color.rgb(235, 227, 212);   // #EBE3D4
    static final int SURFACE = Color.rgb(248, 243, 234);      // #F8F3EA (memo card)
    static final int SURFACE_CREAM = Color.rgb(255, 253, 248);// #FFFDF8 (ruled writing sheet)
    static final int SURFACE_ALT = Color.rgb(238, 231, 218);  // #EEE7DA (subtle cotton chip)

    // Deep botanical pine soy-ink & muted registers (avoid harsh pure black)
    static final int PINE = Color.rgb(24, 52, 45);            // #18342D
    static final int PINE_DEEP = Color.rgb(15, 34, 29);       // #0F221D (lip shade)
    static final int INK = PINE;
    static final int INK_SOFT = Color.rgb(59, 84, 77);        // #3B544D
    static final int MUTED = Color.rgb(110, 128, 122);        // #6E807A

    // Muted linework tokens (thin, translucent soy-ink rules instead of thick black lines)
    static final int LINE_FAINT = alpha(PINE, 22);            // ~9%  ruled paper lines
    static final int LINE_MUTED = alpha(PINE, 52);            // ~20% cards, chips, dividers
    static final int LINE_SOFT = alpha(PINE, 88);             // ~35% focal card / stamp rims
    static final int SHADOW_INK = alpha(PINE, 36);            // ~14% soft offset riso shadow

    // Risograph spot inks
    static final int CORAL = Color.rgb(227, 79, 58);          // #E34F3A (REC / live accent)
    static final int CORAL_DEEP = Color.rgb(184, 57, 40);     // #B83928 (tactile lip)
    static final int CORAL_WASH = Color.rgb(252, 236, 232);   // #FCECE8 (soft danger wash)

    static final int MARIGOLD = Color.rgb(240, 186, 46);      // #F0BA2E (commit / stamp / active)
    static final int MARIGOLD_DEEP = Color.rgb(201, 149, 26); // #C9951A (tactile lip)
    static final int MARIGOLD_WASH = Color.rgb(253, 244, 216);// #FDF4D8 (planner reply slip)

    static final int SAGE = Color.rgb(45, 110, 92);           // #2D6E5C (logged / ready stamp)
    static final int SAGE_WASH = Color.rgb(228, 241, 235);    // #E4F1EB

    // Semantic aliases preserved for existing call sites
    static final int PENCIL = MARIGOLD;
    static final int TERRACOTTA = CORAL;
    static final int OCHRE = Color.rgb(166, 116, 24);
    static final int BRICK = CORAL;
    static final int VIOLET = PINE;
    static final int BLUE = CORAL;
    static final int MINT = SAGE;
    static final int PEACH = OCHRE;
    static final int DANGER = Color.rgb(194, 56, 40);
    static final int TEXT = PINE;
    static final int SURFACE_2 = SURFACE_ALT;
    static final int BG = PAPER;
    static final int BG_2 = PAPER_DEEP;

    private Ui() {
    }

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static float dpf(Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    static GradientDrawable rounded(int color, float radiusDp, Context context) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dpf(context, radiusDp));
        return d;
    }

    static GradientDrawable outline(int fill, int stroke, float radiusDp, Context context) {
        return outline(fill, stroke, 1f, radiusDp, context);
    }

    static GradientDrawable outline(int fill, int stroke, float strokeDp, float radiusDp,
                                    Context context) {
        GradientDrawable d = rounded(fill, radiusDp, context);
        d.setStroke(Math.max(1, dp(context, strokeDp)), stroke);
        return d;
    }

    /**
     * Tactile Risograph keycap: a subtle darker bottom lip + crisp muted 1dp outline
     * instead of heavy comic borders. Pairs with {@link #tactilePress(View)}.
     */
    static Drawable tactileButton(int fill, int lipColor, int strokeColor, float radiusDp,
                                  Context context) {
        int lip = dp(context, 2.5f);
        GradientDrawable base = rounded(lipColor, radiusDp, context);
        GradientDrawable face = outline(fill, strokeColor, 1f, radiusDp, context);
        LayerDrawable layer = new LayerDrawable(new Drawable[]{base, face});
        layer.setLayerInset(0, 0, lip, 0, 0);
        layer.setLayerInset(1, 0, 0, 0, lip);
        return layer;
    }

    /** Clean cotton card with a whisper-thin muted pine edge and gentle bottom lip. */
    static Drawable memoBlock(int fill, int strokeColor, float radiusDp, Context context) {
        int lip = dp(context, 2f);
        GradientDrawable shadow = rounded(SHADOW_INK, radiusDp, context);
        GradientDrawable face = outline(fill, strokeColor, 1f, radiusDp, context);
        LayerDrawable layer = new LayerDrawable(new Drawable[]{shadow, face});
        layer.setLayerInset(0, dp(context, 1), lip, 0, 0);
        layer.setLayerInset(1, 0, 0, dp(context, 1), lip);
        return layer;
    }

    /** Subtle ruled writing paper background for live drafts and full-screen editing. */
    static Drawable ruledPaper(Context context, float radiusDp, float lineStepDp, float firstLineDp) {
        return new RuledPaperDrawable(context, radiusDp, lineStepDp, firstLineDp);
    }

    /** Thin horizontal dashed registration line. */
    static View dashedRule(Context context) {
        return new DashedRuleView(context);
    }

    static RippleDrawable ripple(int radiusDp, Context context) {
        GradientDrawable content = rounded(Color.TRANSPARENT, radiusDp, context);
        return new RippleDrawable(ColorStateList.valueOf(alpha(PINE, 30)), content, null);
    }

    static TextView text(Context context, CharSequence value, float sizeSp, int color,
                         boolean medium) {
        TextView v = new TextView(context);
        v.setText(value);
        v.setTextSize(sizeSp);
        v.setTextColor(color);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        v.setLineSpacing(dp(context, 2), 1.08f);
        return v;
    }

    static TextView mono(Context context, CharSequence value, float sizeSp, int color,
                         boolean bold) {
        TextView v = new TextView(context);
        v.setText(value);
        v.setTextSize(sizeSp);
        v.setTextColor(color);
        v.setTypeface(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL);
        v.setLetterSpacing(0.06f);
        return v;
    }

    static TextView serif(Context context, CharSequence value, float sizeSp, int color,
                          boolean bold) {
        TextView v = new TextView(context);
        v.setText(value);
        v.setTextSize(sizeSp);
        v.setTextColor(color);
        v.setTypeface(Typeface.SERIF, bold ? Typeface.BOLD : Typeface.NORMAL);
        return v;
    }

    static ImageButton icon(Context context, int res, int tint, float sizeDp, String description) {
        ImageButton b = new ImageButton(context);
        b.setImageResource(res);
        b.setColorFilter(tint);
        b.setBackground(outline(SURFACE_CREAM, LINE_MUTED, 1f, 10f, context));
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        int pad = dp(context, sizeDp >= 44f ? 12 : 10);
        b.setPadding(pad, pad, pad, pad);
        b.setContentDescription(description);
        b.setMinimumWidth(dp(context, sizeDp));
        b.setMinimumHeight(dp(context, sizeDp));
        b.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                dp(context, sizeDp), dp(context, sizeDp)));
        touchAnimation(b);
        return b;
    }

    static void touchAnimation(View view) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(150).start();
                    break;
            }
            return false;
        });
    }

    /** Physical keycap press animation that depresses subtly into the bottom lip. */
    static void tactilePress(View view) {
        final float dip = dpf(view.getContext(), 2f);
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().translationY(dip).scaleX(0.985f).scaleY(0.985f)
                            .setDuration(75).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().translationY(0f).scaleX(1f).scaleY(1f)
                            .setDuration(140).start();
                    break;
            }
            return false;
        });
    }

    static void haptic(View view) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
    }

    static int screenWidth(Context context) {
        int width = 0;
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            Rect bounds = wm.getCurrentWindowMetrics().getBounds();
            width = bounds.width();
        } catch (Exception ignored) {
        }
        int display = context.getResources().getDisplayMetrics().widthPixels;
        if (width <= 0) width = display;
        return Math.max(1, Math.max(width, display));
    }

    static int screenHeight(Context context) {
        int height = 0;
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            Rect bounds = wm.getCurrentWindowMetrics().getBounds();
            height = bounds.height();
        } catch (Exception ignored) {
        }
        int display = context.getResources().getDisplayMetrics().heightPixels;
        if (height <= 0) height = display;
        return Math.max(1, Math.max(height, display));
    }

    static int statusBar(Context context) {
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            WindowInsets insets = wm.getCurrentWindowMetrics().getWindowInsets();
            return Math.max(0, insets.getInsets(WindowInsets.Type.statusBars()).top);
        } catch (Exception ignored) {
            return 0;
        }
    }

    static int navigationBar(Context context) {
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            WindowInsets insets = wm.getCurrentWindowMetrics().getWindowInsets();
            return Math.max(0, insets.getInsets(WindowInsets.Type.navigationBars()).bottom);
        } catch (Exception ignored) {
            return 0;
        }
    }

    static int touchSlop(Context context) {
        return ViewConfiguration.get(context).getScaledTouchSlop();
    }

    static String shorten(String text, int max) {
        if (text == null) return "";
        String s = text.trim();
        if (s.length() <= max) return s;
        return s.substring(0, Math.max(0, max - 1)).trim() + "…";
    }

    static int alpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static final class DashedRuleView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DashedRuleView(Context context) {
            super(context);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(LINE_MUTED);
            paint.setStrokeWidth(dpf(context, 1f));
            float dash = dpf(context, 4.5f);
            float gap = dpf(context, 4f);
            paint.setPathEffect(new DashPathEffect(new float[]{dash, gap}, 0f));
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        @Override protected void onDraw(Canvas canvas) {
            float y = getHeight() / 2f;
            canvas.drawLine(0f, y, getWidth(), y, paint);
        }
    }

    private static final class RuledPaperDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rulePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint marginPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float radius;
        private final float lineStep;
        private final float firstLine;
        private final float marginX;
        private final float inset;

        RuledPaperDrawable(Context context, float radiusDp, float lineStepDp, float firstLineDp) {
            radius = dpf(context, radiusDp);
            lineStep = dpf(context, lineStepDp);
            firstLine = dpf(context, firstLineDp);
            marginX = dpf(context, 10f);
            inset = dpf(context, 0.75f);

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(SURFACE_CREAM);

            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setColor(LINE_MUTED);
            borderPaint.setStrokeWidth(dpf(context, 1f));

            rulePaint.setStyle(Paint.Style.STROKE);
            rulePaint.setColor(LINE_FAINT);
            rulePaint.setStrokeWidth(dpf(context, 0.85f));

            marginPaint.setStyle(Paint.Style.STROKE);
            marginPaint.setColor(alpha(CORAL, 34));
            marginPaint.setStrokeWidth(dpf(context, 1f));
        }

        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
            canvas.drawRoundRect(rect, radius, radius, fillPaint);

            // Subtle horizontal ruled memo lines
            float x1 = rect.left + marginX;
            float x2 = rect.right - marginX;
            for (float y = rect.top + firstLine; y < rect.bottom - marginX * 0.6f; y += lineStep) {
                canvas.drawLine(x1, y, x2, y, rulePaint);
            }

            // Whisper-faint coral margin tick at the top-left
            canvas.drawLine(rect.left + marginX * 0.6f, rect.top + radius * 0.6f,
                    rect.left + marginX * 0.6f, rect.bottom - radius * 0.6f, marginPaint);

            canvas.drawRoundRect(rect, radius, radius, borderPaint);
        }

        @Override public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
        }

        @Override public void setColorFilter(ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
