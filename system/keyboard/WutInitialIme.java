package com.android.server.inputmethod;

/** Cuttlefish setup policy. Called under ImfLock by InputMethodManagerService. */
final class WutInitialIme {
    static final String ID = "dev.wut.os/.WutKeyboard";

    private WutInitialIme() {}

    static boolean isFreshOwner(String product, int userId, boolean safeMode, boolean unlocked,
            InputMethodSettings settings) {
        if (!"wutos_cf_x86_64_phone".equals(product) || userId != 0 || safeMode || !unlocked
                || settings.getSelectedInputMethod() != null
                || settings.getSelectedDefaultDeviceInputMethod() != null
                || !settings.getEnabledInputMethodsStr().isEmpty()) {
            return false;
        }
        final var candidate = settings.getMethodMap().get(ID);
        return candidate != null && candidate.isSystem() && !candidate.isAuxiliaryIme();
    }
}
