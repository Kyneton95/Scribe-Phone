package au.local.scribephone;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Expanded floating dictation slip styled as a perforated Risograph memo card. */
final class PanelView extends LinearLayout {
    interface Listener {
        void onRecordToggle();
        void onCommit();
        void onEdit();
        void onCopy();
        void onClear();
        void onRetry();
        void onSettings();
        void onHide();
        void onClose();
    }

    private static final DateTimeFormatter STAMP_DATE =
            DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);

    private final Context context;
    private final Listener listener;
    private final TextView dateStamp;
    private final TextView subtitle;
    private final TextView intro;
    private final TextView draftView;
    private final TextView answerText;
    private final TextView statusText;
    private final TextView retry;
    private final TextView errorText;
    private final TextView savedText;
    private final TextView noticeText;
    private final TextView fileLabel;
    private final TextView commitBtn;
    private final TextView editBtn;
    private final TextView copyBtn;
    private final TextView clearBtn;
    private final TextView confirmText;
    private final TextView confirmCancel;
    private final TextView confirmClear;
    private final LinearLayout confirmBar;
    private final ImageButton recordBtn;
    private final WaveformView wave;
    private final ScrollView scroll;

    // Perforated memo card canvas paints
    private final Paint cardFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tearLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path cardPath = new Path();
    private final Path shadowPath = new Path();
    private final Path tearPath = new Path();
    private final RectF arcRect = new RectF();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideSaved;
    private final Runnable hideNotice;
    private final ValueAnimator recordPulse;
    private String lastDraft = "";
    private boolean listening;
    private boolean confirmingClear;
    private boolean hasDraft;
    private boolean hasFolder;
    private int lastPending;

    PanelView(Context context, Listener listener) {
        super(context);
        this.context = context;
        this.listener = listener;
        setOrientation(VERTICAL);
        setWillNotDraw(false);
        setBackground(null);
        setClipChildren(false);
        setClipToPadding(false);

        // Extra bottom padding clears the scalloped tear-off teeth + subtle shadow lip
        setPadding(Ui.dp(context, 17), Ui.dp(context, 13),
                Ui.dp(context, 20), Ui.dp(context, 25));

        cardFill.setStyle(Paint.Style.FILL);
        cardFill.setColor(Ui.SURFACE);

        cardShadow.setStyle(Paint.Style.FILL);
        cardShadow.setColor(Ui.SHADOW_INK);

        cardBorder.setStyle(Paint.Style.STROKE);
        cardBorder.setColor(Ui.LINE_SOFT);
        cardBorder.setStrokeWidth(Ui.dpf(context, 1.25f));
        cardBorder.setStrokeJoin(Paint.Join.ROUND);

        grainPaint.setStyle(Paint.Style.FILL);
        grainPaint.setColor(Ui.alpha(Ui.PINE, 13));

        tearLinePaint.setStyle(Paint.Style.STROKE);
        tearLinePaint.setColor(Ui.LINE_MUTED);
        tearLinePaint.setStrokeWidth(Ui.dpf(context, 1f));
        tearLinePaint.setPathEffect(new DashPathEffect(
                new float[]{Ui.dpf(context, 4f), Ui.dpf(context, 4f)}, 0f));

        // Subtle muted swipe grip
        View grip = new View(context);
        grip.setBackground(Ui.rounded(Ui.LINE_MUTED, 2, context));
        LayoutParams gripLp = new LayoutParams(Ui.dp(context, 38), Ui.dp(context, 3.5f));
        gripLp.gravity = Gravity.CENTER_HORIZONTAL;
        gripLp.topMargin = Ui.dp(context, 1);
        addView(grip, gripLp);
        swipeToMinimize(grip);

        // Header: stamped marigold medallion + Scribe wordmark + date stamp + compact icon keys
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams headerLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        headerLp.topMargin = Ui.dp(context, 10);
        addView(header, headerLp);

        FrameLayout avatar = new FrameLayout(context);
        avatar.setBackground(shapeCircle(Ui.outline(Ui.MARIGOLD, Ui.LINE_SOFT, 1.2f, 18, context)));
        ImageView markIcon = new ImageView(context);
        markIcon.setImageResource(R.drawable.ic_scribe_mark);
        markIcon.setColorFilter(Ui.PINE);
        avatar.addView(markIcon, new FrameLayout.LayoutParams(
                Ui.dp(context, 18), Ui.dp(context, 18), Gravity.CENTER));
        header.addView(avatar, new LayoutParams(Ui.dp(context, 36), Ui.dp(context, 36)));

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(VERTICAL);
        LayoutParams titleLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        titleLp.leftMargin = Ui.dp(context, 9);
        header.addView(titleCol, titleLp);

        LinearLayout nameRow = new LinearLayout(context);
        nameRow.setOrientation(HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        titleCol.addView(nameRow);

        TextView title = Ui.text(context, "Scribe", 16.5f, Ui.PINE, true);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setLetterSpacing(-0.01f);
        title.setSingleLine(true);
        nameRow.addView(title);

        dateStamp = Ui.mono(context, todayStamp(), 9f, Ui.SURFACE_CREAM, true);
        dateStamp.setSingleLine(true);
        dateStamp.setPadding(Ui.dp(context, 5), Ui.dp(context, 2),
                Ui.dp(context, 5), Ui.dp(context, 2));
        dateStamp.setBackground(Ui.rounded(Ui.PINE, 4, context));
        LayoutParams stampLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        stampLp.leftMargin = Ui.dp(context, 6);
        nameRow.addView(dateStamp, stampLp);

        subtitle = Ui.text(context, "Ready", 11.5f, Ui.MUTED, false);
        subtitle.setSingleLine(true);
        titleCol.addView(subtitle);

        ImageButton settings = Ui.icon(context, R.drawable.ic_settings, Ui.INK_SOFT, 38f,
                "Settings");
        settings.setOnClickListener(v -> listener.onSettings());
        LayoutParams iconLp1 = new LayoutParams(Ui.dp(context, 38), Ui.dp(context, 38));
        iconLp1.leftMargin = Ui.dp(context, 4);
        header.addView(settings, iconLp1);

        ImageButton minimize = Ui.icon(context, R.drawable.ic_minimize, Ui.PINE, 40f,
                "Minimize card");
        minimize.setOnClickListener(v -> listener.onClose());
        LayoutParams iconLp2 = new LayoutParams(Ui.dp(context, 40), Ui.dp(context, 40));
        iconLp2.leftMargin = Ui.dp(context, 4);
        header.addView(minimize, iconLp2);

        ImageButton close = Ui.icon(context, R.drawable.ic_close, Ui.PINE, 40f,
                "Close Scribe");
        close.setOnClickListener(v -> listener.onHide());
        LayoutParams iconLp3 = new LayoutParams(Ui.dp(context, 40), Ui.dp(context, 40));
        iconLp3.leftMargin = Ui.dp(context, 4);
        header.addView(close, iconLp3);

        swipeToMinimize(avatar);
        swipeToMinimize(titleCol);

        View divider = Ui.dashedRule(context);
        LayoutParams dividerLp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(context, 2));
        dividerLp.topMargin = Ui.dp(context, 11);
        addView(divider, dividerLp);

        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, Ui.dp(context, 10), 0, Ui.dp(context, 4));
        int availableHeight = Ui.screenHeight(context) - Ui.statusBar(context)
                - Ui.navigationBar(context);
        int scrollHeight = Math.max(Ui.dp(context, 104),
                Math.min(Ui.dp(context, 214), availableHeight - Ui.dp(context, 276)));
        LayoutParams scrollLp = new LayoutParams(LayoutParams.MATCH_PARENT, scrollHeight);
        addView(scroll, scrollLp);

        GestureDetector minimizeFling = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onFling(MotionEvent e1, MotionEvent e2,
                                                     float velocityX, float velocityY) {
                        if (e1 == null || e2 == null) return false;
                        float dy = e2.getRawY() - e1.getRawY();
                        if (scroll.getScrollY() == 0 && dy > Ui.dp(context, 36)
                                && velocityY > 900
                                && Math.abs(velocityY) > Math.abs(velocityX) * 1.2f) {
                            listener.onClose();
                            return true;
                        }
                        return false;
                    }
                });
        scroll.setOnTouchListener((v, event) -> {
            minimizeFling.onTouchEvent(event);
            return false;
        });

        LinearLayout chat = new LinearLayout(context);
        chat.setOrientation(VERTICAL);
        scroll.addView(chat, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        intro = Ui.text(context,
                "Tap the coral key and speak. Pause while you think — Scribe stitches your pauses onto this slip, ready to file into today’s note.",
                13, Ui.INK_SOFT, false);
        intro.setPadding(Ui.dp(context, 14), Ui.dp(context, 13),
                Ui.dp(context, 14), Ui.dp(context, 13));
        intro.setBackground(Ui.ruledPaper(context, 13f, 24f, 34f));
        intro.setLineSpacing(Ui.dp(context, 4), 1.08f);
        chat.addView(intro);

        draftView = Ui.text(context, "", 15.5f, Ui.PINE, false);
        draftView.setTextIsSelectable(false);
        draftView.setPadding(Ui.dp(context, 15), Ui.dp(context, 12),
                Ui.dp(context, 15), Ui.dp(context, 14));
        draftView.setBackground(Ui.ruledPaper(context, 13f, 25f, 35f));
        draftView.setLineSpacing(Ui.dp(context, 5), 1.06f);
        draftView.setVisibility(GONE);
        chat.addView(draftView, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        answerText = Ui.text(context, "", 13, Ui.PINE, false);
        answerText.setTextIsSelectable(true);
        answerText.setPadding(Ui.dp(context, 13), Ui.dp(context, 10),
                Ui.dp(context, 13), Ui.dp(context, 11));
        answerText.setBackground(Ui.outline(Ui.MARIGOLD_WASH, Ui.alpha(Ui.OCHRE, 92),
                1f, 12f, context));
        answerText.setLineSpacing(Ui.dp(context, 3), 1.08f);
        answerText.setVisibility(GONE);
        LayoutParams answerLp = new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT);
        answerLp.topMargin = Ui.dp(context, 9);
        chat.addView(answerText, answerLp);

        noticeText = Ui.text(context, "", 12, Ui.PINE, true);
        noticeText.setPadding(Ui.dp(context, 11), Ui.dp(context, 8),
                Ui.dp(context, 11), Ui.dp(context, 8));
        noticeText.setBackground(Ui.outline(Ui.SAGE_WASH, Ui.alpha(Ui.SAGE, 100),
                1f, 10f, context));
        noticeText.setRotation(-0.5f);
        noticeText.setVisibility(GONE);
        hideNotice = () -> noticeText.setVisibility(GONE);
        LayoutParams noticeLp = new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT);
        noticeLp.topMargin = Ui.dp(context, 9);
        chat.addView(noticeText, noticeLp);

        errorText = Ui.text(context, "", 12, Ui.DANGER, false);
        errorText.setPadding(Ui.dp(context, 11), Ui.dp(context, 8),
                Ui.dp(context, 11), Ui.dp(context, 8));
        errorText.setBackground(Ui.outline(Ui.CORAL_WASH, Ui.alpha(Ui.CORAL, 95),
                1f, 10f, context));
        errorText.setVisibility(GONE);
        LayoutParams errorLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        errorLp.topMargin = Ui.dp(context, 8);
        chat.addView(errorText, errorLp);

        savedText = Ui.text(context, "", 12, Ui.SAGE, true);
        savedText.setPadding(Ui.dp(context, 11), Ui.dp(context, 8),
                Ui.dp(context, 11), Ui.dp(context, 8));
        savedText.setBackground(Ui.outline(Ui.SAGE_WASH, Ui.alpha(Ui.SAGE, 90),
                1f, 10f, context));
        savedText.setVisibility(GONE);
        hideSaved = () -> savedText.setVisibility(GONE);
        LayoutParams savedLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        savedLp.topMargin = Ui.dp(context, 8);
        chat.addView(savedText, savedLp);

        // Live riso waveform + status row
        LinearLayout statusRow = new LinearLayout(context);
        statusRow.setOrientation(HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusRow.setPadding(Ui.dp(context, 10), Ui.dp(context, 7),
                Ui.dp(context, 10), Ui.dp(context, 7));
        statusRow.setBackground(Ui.outline(Ui.SURFACE_ALT, Ui.LINE_FAINT, 1f, 11f, context));
        LayoutParams statusLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = Ui.dp(context, 10);
        chat.addView(statusRow, statusLp);

        wave = new WaveformView(context);
        statusRow.addView(wave, new LayoutParams(Ui.dp(context, 64), Ui.dp(context, 22)));
        statusText = Ui.mono(context, "READY", 10.5f, Ui.INK_SOFT, false);
        statusText.setMaxLines(2);
        LayoutParams statusTextLp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        statusTextLp.leftMargin = Ui.dp(context, 9);
        statusRow.addView(statusText, statusTextLp);
        retry = Ui.mono(context, "RETRY", 10.5f, Ui.SAGE, true);
        retry.setPadding(Ui.dp(context, 8), Ui.dp(context, 4),
                Ui.dp(context, 4), Ui.dp(context, 4));
        retry.setVisibility(GONE);
        retry.setOnClickListener(v -> listener.onRetry());
        statusRow.addView(retry);

        fileLabel = Ui.mono(context, "", 10f, Ui.MUTED, false);
        LayoutParams fileLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        fileLp.topMargin = Ui.dp(context, 9);
        addView(fileLabel, fileLp);

        // Primary tactile deck: Coral REC key + Marigold Commit key
        LinearLayout primary = new LinearLayout(context);
        primary.setOrientation(HORIZONTAL);
        primary.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams primaryLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        primaryLp.topMargin = Ui.dp(context, 8);
        addView(primary, primaryLp);

        recordBtn = new ImageButton(context);
        recordBtn.setImageResource(R.drawable.ic_mic);
        recordBtn.setColorFilter(Ui.SURFACE_CREAM);
        recordBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        recordBtn.setAdjustViewBounds(false);
        recordBtn.setPadding(Ui.dp(context, 15), Ui.dp(context, 14),
                Ui.dp(context, 15), Ui.dp(context, 16));
        recordBtn.setBackground(Ui.tactileButton(Ui.CORAL, Ui.CORAL_DEEP,
                Ui.alpha(Ui.PINE, 65), 14f, context));
        recordBtn.setContentDescription("Start dictation");
        Ui.tactilePress(recordBtn);
        recordBtn.setOnClickListener(v -> listener.onRecordToggle());
        primary.addView(recordBtn, new LayoutParams(Ui.dp(context, 58), Ui.dp(context, 52)));

        commitBtn = new TextView(context);
        commitBtn.setText("Add to today’s note");
        commitBtn.setTextSize(13.5f);
        commitBtn.setTextColor(Ui.PINE);
        commitBtn.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        commitBtn.setGravity(Gravity.CENTER);
        commitBtn.setPadding(Ui.dp(context, 12), 0, Ui.dp(context, 12), Ui.dp(context, 2));
        commitBtn.setBackground(Ui.tactileButton(Ui.MARIGOLD, Ui.MARIGOLD_DEEP,
                Ui.alpha(Ui.PINE, 65), 14f, context));
        commitBtn.setOnClickListener(v -> {
            if (commitBtn.getTag() != null && Boolean.TRUE.equals(commitBtn.getTag())) {
                listener.onSettings();
            } else {
                listener.onCommit();
            }
        });
        Ui.tactilePress(commitBtn);
        LayoutParams commitLp = new LayoutParams(0, Ui.dp(context, 52), 1f);
        commitLp.leftMargin = Ui.dp(context, 10);
        primary.addView(commitBtn, commitLp);

        // Secondary chips: Edit / Copy / Clear with muted thin hairlines
        LinearLayout secondary = new LinearLayout(context);
        secondary.setOrientation(HORIZONTAL);
        secondary.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams secondaryLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        secondaryLp.topMargin = Ui.dp(context, 8);
        addView(secondary, secondaryLp);

        editBtn = chip("Edit", R.drawable.ic_edit, Ui.INK_SOFT, Ui.SURFACE_CREAM,
                Ui.LINE_MUTED, v -> listener.onEdit());
        copyBtn = chip("Copy", R.drawable.ic_copy, Ui.INK_SOFT, Ui.SURFACE_CREAM,
                Ui.LINE_MUTED, v -> listener.onCopy());
        clearBtn = chip("Clear", R.drawable.ic_trash, Ui.DANGER, Ui.CORAL_WASH,
                Ui.alpha(Ui.CORAL, 78), v -> toggleClearConfirm());
        secondary.addView(editBtn, chipLp(6));
        secondary.addView(copyBtn, chipLp(6));
        secondary.addView(clearBtn, chipLp(0));

        confirmBar = new LinearLayout(context);
        confirmBar.setOrientation(HORIZONTAL);
        confirmBar.setGravity(Gravity.CENTER_VERTICAL);
        confirmBar.setPadding(Ui.dp(context, 11), Ui.dp(context, 8),
                Ui.dp(context, 6), Ui.dp(context, 8));
        confirmBar.setBackground(Ui.outline(Ui.CORAL_WASH, Ui.alpha(Ui.CORAL, 90),
                1f, 11f, context));
        confirmBar.setVisibility(GONE);
        LayoutParams confirmLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        confirmLp.topMargin = Ui.dp(context, 8);
        addView(confirmBar, confirmLp);
        confirmText = Ui.text(context, "Clear this draft and audio?", 12, Ui.PINE, false);
        confirmBar.addView(confirmText, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        confirmCancel = Ui.text(context, "Cancel", 12, Ui.MUTED, true);
        confirmCancel.setPadding(Ui.dp(context, 8), Ui.dp(context, 6),
                Ui.dp(context, 8), Ui.dp(context, 6));
        confirmCancel.setOnClickListener(v -> setClearConfirm(false));
        confirmBar.addView(confirmCancel);
        confirmClear = Ui.text(context, "Clear", 12, Ui.DANGER, true);
        confirmClear.setPadding(Ui.dp(context, 8), Ui.dp(context, 6),
                Ui.dp(context, 8), Ui.dp(context, 6));
        confirmClear.setOnClickListener(v -> {
            setClearConfirm(false);
            listener.onClear();
        });
        confirmBar.addView(confirmClear);

        recordPulse = ValueAnimator.ofFloat(1f, 1.045f);
        recordPulse.setDuration(780);
        recordPulse.setRepeatMode(ValueAnimator.REVERSE);
        recordPulse.setRepeatCount(ValueAnimator.INFINITE);
        recordPulse.setInterpolator(new LinearInterpolator());
        recordPulse.addUpdateListener(a -> {
            float s = (float) a.getAnimatedValue();
            recordBtn.setScaleX(s);
            recordBtn.setScaleY(s);
        });
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float shadowDx = Ui.dpf(context, 2.5f);
        float shadowDy = Ui.dpf(context, 3.5f);
        float pad = Ui.dpf(context, 1.5f);
        float left = pad;
        float top = pad;
        float right = w - shadowDx - pad;
        float bottom = h - shadowDy - pad;
        float corner = Ui.dpf(context, 18f);
        float toothR = Ui.dpf(context, 4.2f);
        float toothPitch = Ui.dpf(context, 14.5f);
        float tearY = bottom - toothR - Ui.dpf(context, 5.5f);

        buildPerforatedPath(cardPath, left, top, right, bottom, corner, toothR, toothPitch);

        // Soft muted pine offset shadow behind the perforated slip
        shadowPath.set(cardPath);
        shadowPath.offset(shadowDx, shadowDy);
        canvas.drawPath(shadowPath, cardShadow);

        // Cotton paper fill
        canvas.drawPath(cardPath, cardFill);

        // Subtle Risograph stipple dots clipped cleanly to the card silhouette
        canvas.save();
        canvas.clipPath(cardPath);
        float step = Ui.dpf(context, 16f);
        float dotR = Ui.dpf(context, 0.7f);
        for (float x = left + step * 0.6f; x < right; x += step) {
            for (float y = top + step * 0.6f; y < tearY; y += step) {
                canvas.drawCircle(x, y, dotR, grainPaint);
            }
        }
        canvas.restore();

        // Delicate dashed perforation line just above the scalloped tear-off edge
        tearPath.reset();
        tearPath.moveTo(left + Ui.dpf(context, 10f), tearY);
        tearPath.lineTo(right - Ui.dpf(context, 10f), tearY);
        canvas.drawPath(tearPath, tearLinePaint);

        // Refined muted soy-ink perimeter
        canvas.drawPath(cardPath, cardBorder);
    }

    private void buildPerforatedPath(Path path, float left, float top, float right, float bottom,
                                     float corner, float toothR, float pitch) {
        path.reset();
        float bodyBottom = bottom - toothR;
        path.moveTo(left + corner, top);
        path.lineTo(right - corner, top);
        arcRect.set(right - 2 * corner, top, right, top + 2 * corner);
        path.arcTo(arcRect, -90f, 90f, false);
        path.lineTo(right, bodyBottom);

        // Scalloped tear-off edge from right to left (inward semicircular notches)
        float innerWidth = (right - left) - Ui.dpf(context, 12f);
        int count = Math.max(4, Math.round(innerWidth / pitch));
        float step = innerWidth / count;
        float startX = right - Ui.dpf(context, 6f);

        path.lineTo(startX, bodyBottom);
        for (int i = 0; i < count; i++) {
            float segRight = startX - i * step;
            float segCenter = segRight - step / 2f;
            float notchRight = segCenter + toothR;
            float notchLeft = segCenter - toothR;
            path.lineTo(notchRight, bodyBottom);
            arcRect.set(notchLeft, bodyBottom - toothR, notchRight, bodyBottom + toothR);
            path.arcTo(arcRect, 0f, -180f, false);
            path.lineTo(segRight - step, bodyBottom);
        }

        path.lineTo(left, bodyBottom);
        path.lineTo(left, top + corner);
        arcRect.set(left, top, left + 2 * corner, top + 2 * corner);
        path.arcTo(arcRect, 180f, 90f, false);
        path.close();
    }

    void render(boolean listening, boolean busy, String draft, String status, String error,
                int pending, boolean commitRequested, String fileName, boolean hasFolder) {
        this.listening = listening;
        this.hasDraft = draft != null && !draft.trim().isEmpty();
        this.hasFolder = hasFolder;
        this.lastPending = pending;

        if (listening) {
            dateStamp.setText("ON AIR");
            dateStamp.setBackground(Ui.rounded(Ui.CORAL, 4, context));
            dateStamp.setTextColor(Ui.SURFACE_CREAM);
        } else {
            dateStamp.setText(todayStamp());
            dateStamp.setBackground(Ui.rounded(Ui.PINE, 4, context));
            dateStamp.setTextColor(Ui.SURFACE_CREAM);
        }

        subtitle.setText(listening ? "Listening" : busy ? "Transcribing"
                : hasDraft ? "Draft ready" : "Ready");

        String safeDraft = draft == null ? "" : draft.trim();
        if (!safeDraft.equals(lastDraft)) {
            lastDraft = safeDraft;
            draftView.setText(safeDraft);
            if (!safeDraft.isEmpty()) {
                draftView.setAlpha(0.6f);
                draftView.animate().alpha(1f).setDuration(180).start();
                scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
            }
        }
        draftView.setVisibility(this.hasDraft ? VISIBLE : GONE);
        intro.setVisibility(this.hasDraft ? GONE : VISIBLE);

        String statusLabel = (status == null || status.isEmpty()) ? "Ready" : status;
        statusText.setText(statusLabel.toUpperCase(Locale.ENGLISH));
        wave.setActive(listening);

        errorText.setVisibility(error != null && !error.isEmpty() ? VISIBLE : GONE);
        if (error != null && !error.isEmpty()) errorText.setText(error);

        retry.setVisibility((pending > 0 && !listening) || (error != null && !error.isEmpty())
                ? VISIBLE : GONE);
        retry.setText(pending > 0 ? "RETRY " + pending : "RETRY");

        fileLabel.setText(hasFolder
                ? "TODAY · " + fileName
                : "NO NOTES FOLDER YET · TAP SETTINGS");

        boolean commitEnabled = (this.hasDraft || listening || pending > 0) && !busy;
        commitBtn.setEnabled(commitEnabled);
        commitBtn.setAlpha(commitEnabled ? 1f : 0.42f);
        boolean chooseFolder = this.hasDraft && !hasFolder;
        commitBtn.setTag(chooseFolder);
        commitBtn.setText(commitRequested ? "Finishing…"
                : chooseFolder ? "Choose notes folder"
                : listening ? "Finish & add to note"
                : "Add to today’s note");

        boolean editable = this.hasDraft && !listening && !busy;
        editBtn.setAlpha(editable ? 1f : 0.38f);
        editBtn.setEnabled(editable);
        copyBtn.setAlpha(this.hasDraft ? 1f : 0.38f);
        copyBtn.setEnabled(this.hasDraft);
        clearBtn.setAlpha((this.hasDraft || pending > 0) && !listening && !busy ? 1f : 0.38f);
        clearBtn.setEnabled((this.hasDraft || pending > 0) && !listening && !busy);

        recordBtn.setImageResource(listening ? R.drawable.ic_stop : R.drawable.ic_mic);
        recordBtn.setContentDescription(listening ? "Stop dictation" : "Start dictation");
        recordBtn.setBackground(Ui.tactileButton(
                listening ? Ui.CORAL_DEEP : Ui.CORAL,
                listening ? Ui.PINE_DEEP : Ui.CORAL_DEEP,
                Ui.alpha(Ui.PINE, 70), 14f, context));
        setRecordPulse(listening);
    }

    void setLevel(float level) {
        wave.setLevel(level);
    }

    void showSaved(String fileName) {
        savedText.setText("✓  Added to " + fileName);
        savedText.setVisibility(VISIBLE);
        savedText.setAlpha(0f);
        savedText.setTranslationY(Ui.dp(context, 6));
        savedText.animate().alpha(1f).translationY(0f).setDuration(220).start();
        handler.removeCallbacks(hideSaved);
        handler.postDelayed(hideSaved, 5200);
    }

    /** Show bark's confirmation ("Added milk to the shopping list") as a neat ink stamp. */
    void showNotice(String notice) {
        if (notice == null || notice.trim().isEmpty()) return;
        String clean = notice.trim();
        SpannableStringBuilder sb = new SpannableStringBuilder("LOGGED  " + clean);
        sb.setSpan(new TypefaceSpan("monospace"), 0, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(0.84f), 0, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new ForegroundColorSpan(Ui.SAGE), 0, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        noticeText.setText(sb);
        noticeText.setVisibility(VISIBLE);
        noticeText.setAlpha(0f);
        noticeText.setTranslationY(Ui.dp(context, 6));
        noticeText.animate().alpha(1f).translationY(0f).setDuration(200).start();
        handler.removeCallbacks(hideNotice);
        handler.postDelayed(hideNotice, 6500);
    }

    /** Show an answer to a planner question on a warm marigold slip. */
    void showAnswer(String answer) {
        if (answer == null || answer.trim().isEmpty()) return;
        String clean = answer.trim();
        String prefix = "PLANNER\n";
        SpannableStringBuilder sb = new SpannableStringBuilder(prefix + clean);
        sb.setSpan(new TypefaceSpan("monospace"), 0, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(0.78f), 0, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new ForegroundColorSpan(Ui.OCHRE), 0, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        answerText.setText(sb);
        answerText.setVisibility(VISIBLE);
        answerText.setAlpha(0f);
        answerText.setTranslationY(Ui.dp(context, 6));
        answerText.animate().alpha(1f).translationY(0f).setDuration(200).start();
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    void clearAnswer() {
        answerText.setText("");
        answerText.setVisibility(GONE);
    }

    void setClearConfirm(boolean show) {
        confirmingClear = show;
        confirmBar.setVisibility(show ? VISIBLE : GONE);
        clearBtn.setText(show ? "Clear?" : "Clear");
        if (show) {
            confirmBar.setAlpha(0f);
            confirmBar.animate().alpha(1f).setDuration(160).start();
        }
    }

    boolean isClearConfirming() {
        return confirmingClear;
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        recordPulse.cancel();
        super.onDetachedFromWindow();
    }

    private void swipeToMinimize(View target) {
        target.setOnTouchListener(new View.OnTouchListener() {
            private float startX;
            private float startY;

            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = event.getRawX();
                        startY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dy = event.getRawY() - startY;
                        if (dy > 0) view.setTranslationY(Math.min(dy, Ui.dp(context, 38)));
                        return true;
                    case MotionEvent.ACTION_UP:
                        float movedY = event.getRawY() - startY;
                        float movedX = Math.abs(event.getRawX() - startX);
                        view.setTranslationY(0);
                        if (movedY > Ui.dp(context, 52) && movedX < movedY) {
                            listener.onClose();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        view.setTranslationY(0);
                        return true;
                }
                return false;
            }
        });
    }

    private void toggleClearConfirm() {
        setClearConfirm(!confirmingClear);
    }

    private void setRecordPulse(boolean on) {
        if (on) {
            if (!recordPulse.isStarted()) recordPulse.start();
        } else {
            recordPulse.cancel();
            recordBtn.setScaleX(1f);
            recordBtn.setScaleY(1f);
        }
    }

    private TextView chip(String text, int iconRes, int textColor, int fillColor, int borderColor,
                          OnClickListener click) {
        TextView v = new TextView(context);
        v.setText(text);
        v.setTextSize(12f);
        v.setTextColor(textColor);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setGravity(Gravity.CENTER);
        v.setPadding(Ui.dp(context, 8), Ui.dp(context, 7),
                Ui.dp(context, 8), Ui.dp(context, 7));
        v.setBackground(Ui.outline(fillColor, borderColor, 1f, 10f, context));
        int size = Ui.dp(context, 13.5f);
        Drawable icon = context.getDrawable(iconRes);
        if (icon != null) {
            icon.setTint(textColor);
            icon.setBounds(0, 0, size, size);
            v.setCompoundDrawables(icon, null, null, null);
            v.setCompoundDrawablePadding(Ui.dp(context, 5));
        }
        v.setOnClickListener(click);
        Ui.touchAnimation(v);
        return v;
    }

    private LayoutParams chipLp(int endMargin) {
        LayoutParams lp = new LayoutParams(0, Ui.dp(context, 36), 1f);
        lp.rightMargin = Ui.dp(context, endMargin);
        return lp;
    }

    private static String todayStamp() {
        return LocalDate.now().format(STAMP_DATE).toUpperCase(Locale.ENGLISH);
    }

    private static GradientDrawable shapeCircle(GradientDrawable gradient) {
        gradient.setShape(GradientDrawable.OVAL);
        return gradient;
    }
}
