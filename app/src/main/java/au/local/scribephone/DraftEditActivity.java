package au.local.scribephone;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Reliable full-screen editor for the current draft (overlay windows cannot host an IME). */
public class DraftEditActivity extends Activity {
    private SessionStore store;
    private EditText editor;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = SessionStore.get(this);
        Window window = getWindow();
        // PhoneWindow#getInsetsController() dereferences mDecor.
        window.getDecorView();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.setDecorFitsSystemWindows(false);
        android.view.WindowInsetsController controller = window.getInsetsController();
        if (controller != null) {
            controller.setSystemBarsAppearance(
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        }
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        build();
    }

    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.addView(new PaperView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        root.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 22);
        body.setPadding(pad, Ui.dp(this, 22), pad, Ui.dp(this, 24));
        body.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(pad + bars.left, Ui.dp(this, 22) + bars.top,
                    pad + bars.right, Ui.dp(this, 24) + bars.bottom);
            return insets;
        });
        scroll.addView(body, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        android.widget.ImageButton close = Ui.icon(this, R.drawable.ic_close, Ui.PINE, 40f,
                "Discard changes");
        close.setOnClickListener(v -> finish());
        header.addView(close);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titlesLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titlesLp.leftMargin = Ui.dp(this, 10);
        header.addView(titles, titlesLp);
        TextView title = Ui.text(this, "Edit draft", 21, Ui.PINE, true);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        titles.addView(title);
        titles.addView(Ui.text(this, "Save edits without changing today’s note",
                11, Ui.MUTED, false));

        TextView save = new TextView(this);
        save.setText("Save draft");
        save.setTextSize(13f);
        save.setTextColor(Ui.SURFACE_CREAM);
        save.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        save.setGravity(Gravity.CENTER);
        save.setPadding(Ui.dp(this, 18), Ui.dp(this, 10),
                Ui.dp(this, 18), Ui.dp(this, 12));
        save.setBackground(Ui.tactileButton(Ui.PINE, Ui.PINE_DEEP,
                Ui.alpha(Ui.PINE, 90), 12f, this));
        save.setOnClickListener(v -> save());
        Ui.tactilePress(save);
        header.addView(save);

        View rule = Ui.dashedRule(this);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 2));
        ruleLp.topMargin = Ui.dp(this, 16);
        body.addView(rule, ruleLp);

        TextView hint = Ui.text(this,
                "Edit the text, or empty the slip to clear the draft.",
                12, Ui.MUTED, false);
        hint.setLineSpacing(Ui.dp(this, 3), 1.1f);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = Ui.dp(this, 14);
        body.addView(hint, hintLp);

        editor = new EditText(this);
        editor.setText(store.draft);
        editor.setHint("Your words will appear here…");
        editor.setHintTextColor(Ui.MUTED);
        editor.setTextColor(Ui.PINE);
        editor.setTextSize(16f);
        editor.setLineSpacing(Ui.dp(this, 6), 1.08f);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editor.setMinLines(10);
        editor.setPadding(Ui.dp(this, 16), Ui.dp(this, 14),
                Ui.dp(this, 16), Ui.dp(this, 16));
        editor.setBackground(Ui.ruledPaper(this, 15f, 26f, 38f));
        LinearLayout.LayoutParams editorLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        editorLp.topMargin = Ui.dp(this, 10);
        body.addView(editor, editorLp);

        TextView footer = Ui.text(this,
                "Use Add to today’s note to add the saved draft.",
                11, Ui.MUTED, false);
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(Ui.dp(this, 2), 1.1f);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = Ui.dp(this, 14);
        body.addView(footer, footerLp);

        editor.postDelayed(() -> {
            editor.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT);
        }, 220);
    }

    private void save() {
        if (store.active || store.busy) {
            android.widget.Toast.makeText(this, "Wait for the current phrase to finish.",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            store.setDraft(editor.getText().toString());
            Ui.haptic(editor);
            finish();
        } catch (Exception e) {
            android.widget.Toast.makeText(this,
                    e.getMessage() == null ? "Could not save the draft." : e.getMessage(),
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }
}
