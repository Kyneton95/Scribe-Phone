package au.local.scribephone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.view.View;

/** Tactile cotton-stock paper sheet with fine Risograph stipple dots and a muted rule. */
final class PaperView extends View {
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rulePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    PaperView(Context context) {
        super(context);
        setBackgroundColor(Ui.PAPER);
        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(Ui.alpha(Ui.PINE, 16));

        rulePaint.setStyle(Paint.Style.STROKE);
        rulePaint.setColor(Ui.alpha(Ui.CORAL, 34));
        rulePaint.setStrokeWidth(Ui.dpf(context, 1f));
        rulePaint.setPathEffect(new DashPathEffect(
                new float[]{Ui.dpf(context, 4f), Ui.dpf(context, 4f)}, 0f));
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        canvas.drawColor(Ui.PAPER);

        // Fine cotton-paper Risograph grid stipple
        float step = Ui.dpf(getContext(), 20f);
        float radius = Ui.dpf(getContext(), 0.75f);
        for (float x = step * 0.75f; x < w; x += step) {
            for (float y = step * 0.75f; y < h; y += step) {
                canvas.drawCircle(x, y, radius, dotPaint);
            }
        }

        // Delicate stitched coral margin rule on the far left
        float marginX = Ui.dpf(getContext(), 11f);
        canvas.drawLine(marginX, 0, marginX, h, rulePaint);
    }
}
