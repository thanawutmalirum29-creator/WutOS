package dev.wut.os;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.SystemClock;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Offline Android adapter for the Wut Browser keyboard. No input history or clipboard reads. */
public final class WutKeyboard extends InputMethodService {
    private final KeyboardLayout layout = new KeyboardLayout();
    private final ArrayList<Button> glyphs = new ArrayList<>();
    private FrameLayout frame;
    private LinearLayout keyboard, tools;
    private ImageButton shiftKey, deleteKey;
    private View pressed;
    private SharedPreferences preferences;
    private int keyHeight, background, surface, secondary, ink, accent;
    private boolean preferredThai, localeSet, forceAscii, settingsOpen, choicesOpen;
    private boolean sound, haptics;

    @Override public boolean onEvaluateFullscreenMode() {
        // Keep the actual editor visible in landscape. No extracted text panel.
        return false;
    }

    @Override public View onCreateInputView() {
        preferences = getSharedPreferences("wut_keyboard", MODE_PRIVATE);
        frame = new FrameLayout(this);
        keyboard = new LinearLayout(this);
        keyboard.setOrientation(LinearLayout.VERTICAL);
        keyboard.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        keyboard.setPadding(dp(3), 0, dp(3), dp(4));
        int width = getResources().getConfiguration().screenWidthDp > 800 ? dp(800) : MATCH_PARENT;
        frame.addView(keyboard, new FrameLayout.LayoutParams(width, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        return frame;
    }

    @Override protected void onCurrentInputMethodSubtypeChanged(InputMethodSubtype subtype) {
        super.onCurrentInputMethodSubtypeChanged(subtype);
        if (subtype == null) return;
        preferredThai = subtype.getLanguageTag().startsWith("th");
        localeSet = true;
        if (keyboard != null && isInputViewShown()) bindEditor();
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (!localeSet) {
            InputMethodSubtype subtype = getSystemService(InputMethodManager.class).getCurrentInputMethodSubtype();
            preferredThai = subtype == null
                    ? "th".equals(getResources().getConfiguration().getLocales().get(0).getLanguage())
                    : subtype.getLanguageTag().startsWith("th");
            localeSet = true;
        }
        bindEditor();
    }

    private void bindEditor() {
        EditorInfo info = getCurrentInputEditorInfo();
        forceAscii = info != null && (info.imeOptions & EditorInfo.IME_FLAG_FORCE_ASCII) != 0;
        layout.language(preferredThai && !forceAscii);
        layout.start(info == null ? InputType.TYPE_NULL : info.inputType);
        settingsOpen = false;
        rebuild();
    }

    private void applyAppearance() {
        Configuration config = getResources().getConfiguration();
        int theme = preferences.getInt("theme", 0);
        boolean night = theme >= 2 || (theme == 0 &&
                (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        background = theme == 3 ? 0xff000000 : night ? 0xff171929 : 0xffe6e8f1;
        surface = theme == 3 ? 0xff171929 : night ? 0xff32364d : 0xffffffff;
        secondary = theme == 3 ? 0xff10121e : night ? 0xff272a40 : 0xffd3d7eb;
        ink = night ? 0xfff4f3ff : 0xff1e2031;
        accent = night ? 0xff6c57d5 : 0xff5944bf;
        keyHeight = dp(KeyboardLayout.height(config.screenHeightDp, preferences.getInt("height", 1)));
        sound = preferences.getInt("sound", 0) == 1;
        haptics = preferences.getInt("haptics", 0) == 1;
        frame.setBackgroundColor(background);
    }

    private void rebuild() {
        cancelPress();
        glyphs.clear();
        shiftKey = deleteKey = null;
        choicesOpen = false;
        keyboard.removeAllViews();
        applyAppearance();
        tools = row(Math.min(keyHeight, dp(44)));
        if (settingsOpen) {
            settings();
            return;
        }
        toolbar();
        String[] rows = layout.rows();
        for (int y = 0; y < rows.length; y++) {
            LinearLayout line = row(keyHeight);
            boolean last = y == rows.length - 1;
            if (last && layout.letters()) {
                shiftKey = icon(line, R.drawable.ime_shift, R.string.ime_shift, 1.45f, secondary, v -> {
                    layout.shift(SystemClock.uptimeMillis());
                    updateGlyphs();
                });
            } else if (last) {
                key(line, layout.symbols() ? "123" : "=\\<", 1.45f, 15, secondary, v -> {
                    layout.toggleSymbols();
                    rebuild();
                }).setContentDescription(getString(layout.symbols() ? R.string.ime_numbers : R.string.ime_extra));
            }
            for (int x = 0; x < rows[y].length(); x++) {
                final int i = y, j = x;
                glyphs.add(key(line, "", 1, 21, surface, v -> type(layout.rows()[i].charAt(j))));
            }
            if (last) {
                deleteKey = icon(line, R.drawable.ime_backspace, R.string.ime_delete, 1.45f, secondary,
                        v -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL));
                deleteKey.setOnTouchListener(this::touch);
            }
        }
        updateGlyphs();
        LinearLayout bottom = row(keyHeight);
        int lang = layout.thai() ? R.string.ime_thai : R.string.ime_english;
        key(bottom, layout.letters() ? "?123" : (layout.thai() ? "กขค" : "ABC"),
                1.45f, 15, secondary, v -> {
                    layout.toggleNumbers();
                    rebuild();
                }).setContentDescription(getString(layout.letters() ? R.string.ime_symbols : lang));
        if (!forceAscii) {
            icon(bottom, R.drawable.ime_language, layout.thai() ? R.string.ime_english : R.string.ime_thai,
                    1, secondary, v -> {
                        preferredThai = !preferredThai;
                        layout.language(preferredThai);
                        rebuild();
                    });
        }
        bindGlyph(key(bottom, ",", 1, 20, surface, v -> type(',')), ',');
        key(bottom, layout.thai() ? "ไทย" : "English", 4, 15, secondary, v -> type(' '))
                .setContentDescription(getString(R.string.ime_space));
        bindGlyph(key(bottom, ".", 1, 20, surface, v -> type('.')), '.');
        int action = actionLabel();
        if (action == R.string.ime_enter) {
            icon(bottom, R.drawable.ime_enter, action, 1.45f, accent, v -> enter());
        } else {
            key(bottom, getString(action), 1.65f, 15, accent, v -> enter());
        }
    }

    private void toolbar() {
        choicesOpen = false;
        tools.removeAllViews();
        if (canUseClipboard()) {
            tool(R.drawable.ime_copy, R.string.ime_copy, v -> clipboard(android.R.id.copy));
            tool(R.drawable.ime_cut, R.string.ime_cut, v -> clipboard(android.R.id.cut));
            tool(R.drawable.ime_paste, R.string.ime_paste, v -> clipboard(android.R.id.paste));
            tool(R.drawable.ime_select_all, R.string.ime_all, v -> clipboard(android.R.id.selectAll));
        }
        tool(R.drawable.ime_arrowleft, R.string.ime_left, v -> arrow(KeyEvent.KEYCODE_DPAD_LEFT));
        tool(R.drawable.ime_arrowright, R.string.ime_right, v -> arrow(KeyEvent.KEYCODE_DPAD_RIGHT));
        tool(R.drawable.ime_system_keyboard, R.string.ime_picker,
                v -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        tool(R.drawable.ic_tune, R.string.ime_settings, v -> { settingsOpen = true; rebuild(); });
        tool(R.drawable.ime_hide, R.string.ime_hide, v -> requestHideSelf(0));
    }

    private void settings() {
        heading(tools, getString(R.string.ime_name) + "  " + KeyboardStandard.VERSION, 5);
        tool(R.drawable.ic_close, R.string.ime_close, v -> { settingsOpen = false; rebuild(); });
        option("theme", R.string.ime_mode, 0, R.string.ime_system, R.string.ime_light,
                R.string.ime_dark, R.string.ime_black);
        option("height", R.string.ime_height, 1, R.string.ime_compact, R.string.ime_standard, R.string.ime_tall);
        option("haptics", R.string.ime_haptics, 0, R.string.ime_disabled, R.string.ime_enabled);
        option("sound", R.string.ime_sound, 0, R.string.ime_disabled, R.string.ime_enabled);
    }

    private void heading(LinearLayout row, String text, int weight) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(ink);
        label.setMaxLines(1);
        label.setGravity(Gravity.CENTER);
        label.setAutoSizeTextTypeUniformWithConfiguration(10, 15, 1, TypedValue.COMPLEX_UNIT_SP);
        row.addView(label, new LinearLayout.LayoutParams(0, MATCH_PARENT, weight));
    }

    private void option(String name, int label, int fallback, int... choices) {
        LinearLayout line = row(keyHeight);
        heading(line, getString(label), 1);
        int selected = preferences.getInt(name, fallback);
        for (int i = 0; i < choices.length; i++) {
            final int value = i;
            key(line, getString(choices[i]), 4f / choices.length, 14, i == selected ? accent : surface, v -> {
                preferences.edit().putInt(name, value).apply();
                rebuild();
            }).setSelected(i == selected);
        }
    }

    private void updateGlyphs() {
        int index = 0;
        for (String row : layout.rows()) {
            for (int x = 0; x < row.length(); x++) {
                bindGlyph(glyphs.get(index++), row.charAt(x));
            }
        }
        if (shiftKey != null) {
            paint(shiftKey, layout.shifted() ? accent : secondary);
            shiftKey.setSelected(layout.shifted());
            shiftKey.setContentDescription(getString(layout.locked() ? R.string.ime_shift_lock :
                    layout.shifted() ? R.string.ime_shift_on : R.string.ime_shift));
        }
    }

    private void bindGlyph(Button key, char ch) {
        key.setText(KeyboardLayout.label(ch));
        key.setEnabled(!forceAscii || ch < 128);
        key.setAlpha(key.isEnabled() ? 1f : .38f);
        String choices = KeyboardLayout.alternatives(ch, forceAscii);
        key.setOnLongClickListener(choices.isEmpty() ? null : v -> {
            tools.removeAllViews();
            choicesOpen = true;
            for (int i = 0; i < choices.length(); i++) {
                char choice = choices.charAt(i);
                key(tools, KeyboardLayout.label(choice), 1, 21, surface, ignored -> type(choice));
            }
            tool(R.drawable.ic_close, R.string.ime_close, ignored -> toolbar());
            return true;
        });
        key.setLongClickable(!choices.isEmpty());
        key.setOnTouchListener(choices.isEmpty() ? null : this::touch);
    }

    private void type(char ch) {
        InputConnection connection = getCurrentInputConnection();
        if (connection == null || (forceAscii && ch >= 128)) return;
        connection.commitText(String.valueOf(ch), 1);
        if (layout.afterKey()) updateGlyphs();
    }

    private void arrow(int keyCode) {
        InputConnection connection = getCurrentInputConnection();
        if (connection == null) return;
        if (!layout.shifted()) {
            sendDownUpKeyEvents(keyCode);
            return;
        }
        // Let the editor move (and account for graphemes) without reading its contents.
        long now = SystemClock.uptimeMillis();
        int shift = KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
        send(connection, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, shift);
        try {
            send(connection, now, KeyEvent.ACTION_DOWN, keyCode, shift);
            send(connection, now, KeyEvent.ACTION_UP, keyCode, shift);
        } finally {
            send(connection, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0);
        }
        if (layout.afterKey()) updateGlyphs();
    }

    private static void send(InputConnection connection, long down, int action, int code, int modifiers) {
        connection.sendKeyEvent(new KeyEvent(down, SystemClock.uptimeMillis(), action, code, 0, modifiers,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
    }

    private boolean canUseClipboard() {
        EditorInfo info = getCurrentInputEditorInfo();
        return info != null && KeyboardLayout.clipboardAllowed(info.inputType, info.imeOptions);
    }

    private void clipboard(int action) {
        InputConnection connection = getCurrentInputConnection();
        if (connection != null && canUseClipboard()) connection.performContextMenuAction(action);
    }

    private int actionLabel() {
        EditorInfo info = getCurrentInputEditorInfo();
        if (info == null || (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) {
            return R.string.ime_enter;
        }
        switch (info.imeOptions & EditorInfo.IME_MASK_ACTION) {
            case EditorInfo.IME_ACTION_GO: return R.string.ime_go;
            case EditorInfo.IME_ACTION_SEARCH: return R.string.ime_search;
            case EditorInfo.IME_ACTION_SEND: return R.string.ime_send;
            case EditorInfo.IME_ACTION_NEXT: return R.string.ime_next;
            case EditorInfo.IME_ACTION_DONE: return R.string.ime_done;
            case EditorInfo.IME_ACTION_PREVIOUS: return R.string.ime_prev;
            default: return R.string.ime_enter;
        }
    }

    private void enter() {
        if (actionLabel() != R.string.ime_enter && sendDefaultEditorAction(true)) return;
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
    }

    /** Match the shared hold timing while retaining native click and long-click accessibility actions. */
    private boolean touch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancelPress();
                pressed = v;
                v.setPressed(true);
                boolean delete = v == deleteKey;
                if (delete) v.performClick();
                if (pressed == v) v.postDelayed(hold,
                        delete ? KeyboardStandard.REPEAT_DELAY_MS : KeyboardStandard.HOLD_MS);
                break;
            case MotionEvent.ACTION_MOVE:
                if (pressed == v && !inside(v, event)) cancelPress();
                break;
            case MotionEvent.ACTION_UP:
                if (pressed == v) {
                    cancelPress();
                    // The final position can be outside even without an intervening MOVE.
                    if (v != deleteKey && inside(v, event)) v.performClick();
                }
                break;
            // A second finger on this key must never inherit a hold or a repeating delete.
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
                if (pressed == v) cancelPress();
                break;
            default: break;
        }
        return true;
    }

    private static boolean inside(View key, MotionEvent event) {
        return event.getX() >= 0 && event.getX() < key.getWidth()
                && event.getY() >= 0 && event.getY() < key.getHeight();
    }

    private final Runnable hold = new Runnable() {
        @Override public void run() {
            View target = pressed;
            if (target == null || !target.isPressed() || !target.isAttachedToWindow() || !isInputViewShown()) {
                cancelPress();
                return;
            }
            if (target == deleteKey) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                if (pressed == target) target.postDelayed(this, KeyboardStandard.REPEAT_MS);
            } else {
                cancelPress();
                target.performLongClick();
            }
        }
    };

    private void cancelPress() {
        if (pressed == null) return;
        pressed.removeCallbacks(hold);
        pressed.setPressed(false);
        pressed = null;
    }

    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        cancelPress();
        super.onStartInput(info, restarting);
    }

    @Override public void onFinishInput() {
        cancelPress();
        super.onFinishInput();
    }

    @Override public void onFinishInputView(boolean finishingInput) {
        cancelPress();
        super.onFinishInputView(finishingInput);
    }

    @Override public void onWindowHidden() {
        cancelPress();
        super.onWindowHidden();
    }

    @Override public void onDestroy() {
        cancelPress();
        super.onDestroy();
    }

    private LinearLayout row(int height) {
        LinearLayout line = new LinearLayout(this);
        keyboard.addView(line, new LinearLayout.LayoutParams(MATCH_PARENT, height));
        return line;
    }

    private Button key(LinearLayout row, String label, float weight, int size, int color, View.OnClickListener click) {
        Button b = new Button(this, null, 0);
        b.setAllCaps(false);
        b.setTypeface(Typeface.SANS_SERIF);
        b.setMaxLines(1);
        b.setGravity(Gravity.CENTER);
        b.setAutoSizeTextTypeUniformWithConfiguration(10, size, 1, TypedValue.COMPLEX_UNIT_SP);
        b.setText(label);
        configure(row, b, weight, color, click);
        return b;
    }

    private ImageButton icon(LinearLayout row, int icon, int label, float weight, int color, View.OnClickListener click) {
        ImageButton b = new ImageButton(this, null, 0);
        b.setImageResource(icon);
        b.setScaleType(ImageButton.ScaleType.CENTER_INSIDE);
        b.setContentDescription(getString(label));
        configure(row, b, weight, color, click);
        return b;
    }

    private void tool(int icon, int label, View.OnClickListener click) {
        icon(tools, icon, label, 1, background, click);
    }

    private void configure(LinearLayout row, View button, float weight, int color, View.OnClickListener click) {
        button.setHapticFeedbackEnabled(haptics);
        button.setSoundEffectsEnabled(sound);
        button.setOnClickListener(v -> {
            // Discard tap callbacks queued on the previous page or the previous editor.
            if (row.getParent() != keyboard || !v.isAttachedToWindow() || !isInputViewShown()) return;
            if (pressed != v) cancelPress();
            if (choicesOpen) toolbar();
            if (haptics) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            click.onClick(v);
        });
        paint(button, color);
        row.addView(button, new LinearLayout.LayoutParams(0, MATCH_PARENT, weight));
    }

    private void paint(View key, int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(8));
        shape.setColor(color);
        if (key == shiftKey && layout.locked()) shape.setStroke(dp(2), 0xff77ecd0);
        // The visual gutters stay inside the touch target.
        InsetDrawable cap = new InsetDrawable(shape, dp(2));
        int textColor = color == accent ? 0xffffffff : ink;
        key.setBackground(new RippleDrawable(ColorStateList.valueOf((textColor & 0xffffff) | 0x33000000), cap, null));
        if (key instanceof ImageButton) ((ImageButton) key).setImageTintList(ColorStateList.valueOf(textColor));
        else ((Button) key).setTextColor(textColor);
        key.setPadding(dp(2), 0, dp(2), 0);
    }

    private int dp(int amount) {
        return Math.round(amount * getResources().getDisplayMetrics().density);
    }
}
