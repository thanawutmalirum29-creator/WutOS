package dev.wut.os;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;

/** Runs on the host. The Android SDK is needed only for inlined constants at compile time. */
public final class KeyboardLayoutTest {
    private static void check(boolean condition, String why) {
        if (!condition) throw new AssertionError(why);
    }

    private static String letters(KeyboardLayout k, boolean thai) {
        k.language(thai);
        String[] normal = k.rows();
        check(normal == (thai ? KeyboardStandard.TH : KeyboardStandard.EN), "Browser layout drift");
        k.shift(1);
        String[] shifted = k.rows();
        check(normal.length == shifted.length, "Shift changed row count");
        for (int i = 0; i < normal.length; i++) {
            check(normal[i].length() == shifted[i].length(), "Shift changed column count");
            check(shifted[i].equals(thai ? KeyboardStandard.UPPER[i] : normal[i].toUpperCase(java.util.Locale.ROOT)),
                    "Incorrect Shift row");
        }
        check(k.afterKey() && !k.shifted(), "Shift should reset after typing");
        k.shift(1000);
        k.shift(1000 + KeyboardStandard.SHIFT_MS - 1);
        check(k.locked() && !k.afterKey() && k.shifted(), "Double tap did not lock Shift");
        k.shift(2000);
        check(!k.locked() && !k.shifted(), "Tap should release Shift lock");
        k.shift(3000);
        k.shift(3000 + KeyboardStandard.SHIFT_MS);
        check(!k.locked() && !k.shifted(), "Slow second tap locked Shift");
        return String.join("", normal) + String.join("", shifted);
    }

    private static void verifyLayout() {
        KeyboardLayout k = new KeyboardLayout();
        String en = letters(k, false);
        k.toggleNumbers();
        check(k.rows() == KeyboardStandard.NUM, "Expected browser numbers");
        String ascii = en + String.join("", k.rows()) + " ,.";
        k.toggleSymbols();
        check(k.rows() == KeyboardStandard.SYM, "Expected browser symbols");
        ascii += String.join("", k.rows());
        for (char c = 32; c < 127; c++) check(ascii.indexOf(c) != -1, "Missing ASCII " + c);
        String th = letters(k, true);
        StringBuilder accessibleThai = new StringBuilder(th);
        for (char c : th.toCharArray()) accessibleThai.append(KeyboardLayout.alternatives(c, false));
        for (char c = 'ก'; c <= '๛'; c++) {
            if (c > '\u0e3a' && c < '฿') continue; // unassigned Unicode range
            check(accessibleThai.indexOf(String.valueOf(c)) != -1, "Missing Thai character " + c);
        }
        check(KeyboardLayout.label('้').equals("◌้"), "Tone mark needs a visible base on keycap");
        check(accessibleThai.indexOf("◌") == -1, "Dotted circle must never be typed");
        check(KeyboardLayout.alternatives('A', false).contains("Á"), "Uppercase alternatives");
        check(KeyboardLayout.alternatives('a', true).isEmpty(), "Honor forced ASCII");
        check(KeyboardLayout.alternatives('-', true).equals("_"), "Preserve valid ASCII alternates");
        k.shift(4000);
        k.toggleNumbers();
        check(!k.letters() && !k.shifted() && !k.locked(), "Numbers must clear Shift");
        k.toggleSymbols();
        k.toggleNumbers();
        check(k.thai() && k.letters(), "Return from symbols lost Thai");
        for (int kind : new int[]{InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_NUMBER,
                InputType.TYPE_CLASS_DATETIME}) {
            k.start(kind);
            check(k.rows() == KeyboardStandard.NUM, "Expected numeric keys");
            k.toggleNumbers();
            check(k.thai() && k.letters(), "Return from keypad lost Thai");
        }
        k.start(InputType.TYPE_CLASS_TEXT);
        check(k.thai() && k.letters(), "Expected Thai keyboard");
    }

    private static void verifySizing() {
        for (int height : new int[]{280, 320, 480, 640, 800, 1280}) {
            int compact = KeyboardLayout.height(height, 0);
            int normal = KeyboardLayout.height(height, 1);
            int tall = KeyboardLayout.height(height, 2);
            check(compact < normal && normal < tall, "Height option ignored");
            check(compact >= 23 && tall * 6 < height, "Thai layout exceeds height budget");
        }
    }

    private static void verifyClipboard() {
        int text = InputType.TYPE_CLASS_TEXT;
        int number = InputType.TYPE_CLASS_NUMBER;
        int incognito = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING;
        check(KeyboardLayout.clipboardAllowed(text, 0), "Normal text");
        check(KeyboardLayout.clipboardAllowed(text | InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT, 0), "Web text");
        check(KeyboardLayout.clipboardAllowed(number | InputType.TYPE_NUMBER_FLAG_SIGNED, 0), "Numbers");
        check(!KeyboardLayout.clipboardAllowed(InputType.TYPE_NULL, 0), "Unknown editor");
        check(!KeyboardLayout.clipboardAllowed(text, incognito | EditorInfo.IME_ACTION_SEND), "Private editor");
        for (int password : new int[]{InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD}) {
            check(!KeyboardLayout.clipboardAllowed(text | password | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
                    EditorInfo.IME_ACTION_DONE), "Text password");
        }
        check(!KeyboardLayout.clipboardAllowed(number | InputType.TYPE_NUMBER_VARIATION_PASSWORD, 0), "PIN");
    }

    public static void main(String[] args) {
        verifyLayout();
        verifySizing();
        verifyClipboard();
        System.out.println("KeyboardLayoutTest passed (Kedmanee, printable ASCII, Shift lock, alternates, height, clipboard policy)");
    }
}
