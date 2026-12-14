package com.android.server.inputmethod;

import java.util.HashMap;
import java.util.Map;

/** Host fixture limited to the settings read by WutInitialIme. */
final class InputMethodSettings {
    static final class Candidate {
        boolean system = true;
        boolean auxiliary;
        boolean isSystem() { return system; }
        boolean isAuxiliaryIme() { return auxiliary; }
    }

    String selected;
    String defaultDevice;
    String enabled = "";
    final Map<String, Candidate> methods = new HashMap<>();

    String getSelectedInputMethod() { return selected; }
    String getSelectedDefaultDeviceInputMethod() { return defaultDevice; }
    String getEnabledInputMethodsStr() { return enabled; }
    Map<String, Candidate> getMethodMap() { return methods; }
}
