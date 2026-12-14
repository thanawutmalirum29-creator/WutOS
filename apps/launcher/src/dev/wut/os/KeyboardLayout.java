package dev.wut.os;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import java.util.Locale;

/** Native IME state for Wut Browser's keyboard standard. No editor or typed-text references. */
final class KeyboardLayout {
    private static final String[] CAPS = KeyboardStandard.EN.clone();
    static {
        for (int i = 0; i < CAPS.length; i++) CAPS[i] = CAPS[i].toUpperCase(Locale.ROOT);
    }

    private enum Page { LETTERS, NUMBERS, SYMBOLS }
    private Page page = Page.LETTERS;
    private boolean thai, shifted, locked;
    private long lastShift;

    void start(int inputType) {
        int kind = inputType & InputType.TYPE_MASK_CLASS;
        boolean numeric = kind == InputType.TYPE_CLASS_NUMBER || kind == InputType.TYPE_CLASS_PHONE
                || kind == InputType.TYPE_CLASS_DATETIME;
        select(numeric ? Page.NUMBERS : Page.LETTERS);
    }

    private void select(Page target) {
        page = target;
        locked = shifted = false;
    }

    void language(boolean useThai) {
        thai = useThai;
        select(Page.LETTERS);
    }

    void toggleNumbers() {
        select(letters() ? Page.NUMBERS : Page.LETTERS);
    }

    void toggleSymbols() {
        if (!letters()) select(symbols() ? Page.NUMBERS : Page.SYMBOLS);
    }

    boolean thai() { return thai; }
    boolean letters() { return page == Page.LETTERS; }
    boolean symbols() { return page == Page.SYMBOLS; }
    boolean shifted() { return shifted; }
    boolean locked() { return locked; }

    void shift(long now) {
        if (!letters()) return;
        locked = shifted && !locked && now - lastShift < KeyboardStandard.SHIFT_MS;
        shifted = locked || !shifted;
        lastShift = now;
    }

    boolean afterKey() {
        if (locked || !shifted) return false;
        shifted = false;
        return true;
    }

    String[] rows() {
        if (page == Page.NUMBERS) return KeyboardStandard.NUM;
        if (symbols()) return KeyboardStandard.SYM;
        if (thai) return shifted ? KeyboardStandard.UPPER : KeyboardStandard.TH;
        return shifted ? CAPS : KeyboardStandard.EN;
    }

    /** Dotted circles on the keycaps supply a base for combining marks, never part of the output. */
    static String label(char ch) {
        return Character.getType(ch) == Character.NON_SPACING_MARK ? "\u25cc" + ch : String.valueOf(ch);
    }

    static String alternatives(char key, boolean forceAscii) {
        String options = KeyboardStandard.alternatives(String.valueOf(key));
        if (!forceAscii || options.isEmpty()) return options;
        StringBuilder filtered = new StringBuilder();
        for (int i = 0; i < options.length(); i++) {
            if (options.charAt(i) < 128) filtered.append(options.charAt(i));
        }
        return filtered.toString();
    }

    static int height(int screenHeightDp, int size) {
        int standard = Math.max(28, Math.min(52, screenHeightDp / 12));
        return Math.round(standard * (size == 0 ? .85f : size == 2 ? 1.15f : 1f));
    }

    static boolean clipboardAllowed(int inputType, int options) {
        if ((options & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) return false;
        int kind = inputType & InputType.TYPE_MASK_CLASS;
        int variation = inputType & InputType.TYPE_MASK_VARIATION;
        if (kind == InputType.TYPE_CLASS_TEXT) {
            return variation != InputType.TYPE_TEXT_VARIATION_PASSWORD
                    && variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    && variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
        }
        if (kind == InputType.TYPE_CLASS_NUMBER) return variation != InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        return kind == InputType.TYPE_CLASS_DATETIME || kind == InputType.TYPE_CLASS_PHONE;
    }
}
