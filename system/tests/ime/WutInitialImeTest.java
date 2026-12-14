package com.android.server.inputmethod;

public final class WutInitialImeTest {
    private static final String PRODUCT = "wutos_cf_x86_64_phone";
    private static final String OTHER = "example/.Keyboard";

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static boolean eligible(InputMethodSettings settings) {
        return WutInitialIme.isFreshOwner(PRODUCT, 0, false, true, settings);
    }

    public static void main(String[] args) {
        InputMethodSettings s = new InputMethodSettings();
        check(!eligible(s), "missing keyboard");
        InputMethodSettings.Candidate ime = new InputMethodSettings.Candidate();
        s.methods.put(WutInitialIme.ID, ime);
        check(eligible(s), "fresh owner");
        check(!WutInitialIme.isFreshOwner("aosp", 0, false, true, s), "other product");
        check(!WutInitialIme.isFreshOwner(PRODUCT, 10, false, true, s), "secondary user");
        check(!WutInitialIme.isFreshOwner(PRODUCT, 0, true, true, s), "safe mode");
        check(!WutInitialIme.isFreshOwner(PRODUCT, 0, false, false, s), "locked storage");
        ime.auxiliary = true;
        check(!eligible(s), "auxiliary service");
        ime.auxiliary = false;
        ime.system = false;
        check(!eligible(s), "untrusted user package");
        ime.system = true;
        s.defaultDevice = OTHER;
        check(!eligible(s), "virtual device selection");
        s.defaultDevice = null;
        s.selected = OTHER;
        check(!eligible(s), "user choice");
        s.selected = "";
        check(!eligible(s), "cleared choice");
        s.selected = null;
        s.enabled = OTHER;
        check(!eligible(s), "preserve restored IMEs");
        s.enabled += ":" + WutInitialIme.ID;
        s.selected = WutInitialIme.ID;
        check(!eligible(s), "do not seed twice");
        System.out.println("Initial IME eligibility checks passed.");
    }
}
