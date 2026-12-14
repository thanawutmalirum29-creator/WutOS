package dev.wut.os.ime.test;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;

/** Drive the installed Wut Keyboard through Android, without linking any IME implementation. */
public final class KeyboardInstrumentation extends Instrumentation {
    private static final String WUT = "dev.wut.os";
    private static final String[] CLIPBOARD = {"Copy", "Cut", "Paste", "Select all"};
    private UiAutomation ui;

    @Override public void onCreate(Bundle extras) {
        super.onCreate(extras);
        start();
    }

    @Override public void onStart() {
        Bundle report = new Bundle();
        try {
            check(getTargetContext().getPackageManager().getPackageUid(WUT, 0) != android.os.Process.myUid(),
                    "Editor must run under its own UID");
            ui = getUiAutomation();
            AccessibilityServiceInfo info = ui.getServiceInfo();
            info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
            ui.setServiceInfo(info);
            EditorActivity app = (EditorActivity) startActivitySync(new Intent(getTargetContext(),
                    EditorActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            try {
                await("Editor window focus", () -> onMain(app::hasWindowFocus));
                focus(app.plain);
                click(keys("w", true), "w");
                await("Plain input", () -> onMain(() -> app.plain.length() == 1));
                click(keys("w", true), "Thai");
                click(keys("ก", true), "ก");
                click(keys("ก", true), "◌้");
                await("Thai combining mark", () -> onMain(() -> "wก้".contentEquals(app.plain.getText())));
                click(keys("ก", true), "English");
                checkDelete(app.plain);
                focus(app.password);
                click(keys("w", false), "w");
                await("Password input", () -> onMain(() -> app.password.length() == 1));
                focus(app.pin);
                click(keys("7", false), "7");
                await("PIN input", () -> onMain(() -> app.pin.length() == 1));
                focus(app.plain);
                keys("w", true);
            } finally {
                runOnMainSync(app::finish);
            }
            report.putString("stream", "Wut Keyboard passed / separate UID, English, Thai, repeat, "
                    + "multi-touch cancellation, password, PIN, clipboard controls restored");
            finish(Activity.RESULT_OK, report);
        } catch (Throwable failure) {
            report.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, report);
        }
    }

    private void focus(EditText field) {
        runOnMainSync(() -> {
            field.requestFocus();
            field.getContext().getSystemService(InputMethodManager.class).showSoftInput(field, 0);
        });
        await("Active editor", () -> onMain(() -> field.hasFocus() &&
                field.getContext().getSystemService(InputMethodManager.class).isActive(field)));
    }

    // Only inspect the keyboard window. Never dump UI, capture a screenshot or read the clipboard.
    private Map<String, AccessibilityNodeInfo> keys(String glyph, boolean clipboard) {
        Map<String, AccessibilityNodeInfo> keys = new HashMap<>();
        await("Expected keyboard page and clipboard policy for " + (clipboard ? "plain text" :
                glyph.equals("7") ? "PIN" : "password"), () -> {
            if (Build.VERSION.SDK_INT >= 34) ui.clearCache();
            else ui.setServiceInfo(ui.getServiceInfo()); // Flush stale nodes on older Android releases.
            for (AccessibilityWindowInfo window : ui.getWindows()) {
                if (window.getType() != AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
                keys.clear();
                if (!collect(window.getRoot(), keys) || !keys.containsKey(glyph)
                        || !keys.containsKey("Backspace") || !keys.containsKey("Keyboard settings")
                        || !keys.containsKey("Move left") || !keys.containsKey("Move right")) continue;
                for (String label : CLIPBOARD) if (keys.containsKey(label) != clipboard) return false;
                return true;
            }
            return false;
        });
        return keys;
    }

    private boolean collect(AccessibilityNodeInfo node, Map<String, AccessibilityNodeInfo> keys) {
        if (node == null) return false; // A partial tree cannot prove a control is absent.
        if (node.isVisibleToUser() && node.isEnabled() && node.isClickable()
                && WUT.contentEquals(node.getPackageName())) {
            CharSequence label = node.getContentDescription();
            if (label == null) label = node.getText();
            if (label != null) keys.put(label.toString(), node);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            if (!collect(node.getChild(i), keys)) return false;
        }
        return true;
    }

    private void click(Map<String, AccessibilityNodeInfo> keys, String label) {
        AccessibilityNodeInfo key = keys.get(label);
        check(key != null && key.performAction(AccessibilityNodeInfo.ACTION_CLICK), "Keyboard click");
    }

    private void checkDelete(EditText plain) {
        // Use ASCII so deleting one grapheme cannot be mistaken for a repeat.
        Rect bounds = seedDelete(plain);
        long down = SystemClock.uptimeMillis();
        touch(bounds, down, MotionEvent.ACTION_DOWN, 0);
        try {
            await("First delete", () -> onMain(() -> plain.length() < 7));
            await("Sustained delete", () -> onMain(() -> plain.length() <= 4));
        } finally {
            touch(bounds, down, MotionEvent.ACTION_UP, 0);
        }
        bounds = seedDelete(plain);
        down = SystemClock.uptimeMillis();
        touch(bounds, down, MotionEvent.ACTION_DOWN, 0);
        touch(bounds, down, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 0, 1);
        touch(bounds, down, MotionEvent.ACTION_POINTER_UP, 0, 1);
        try {
            await("Immediate delete", () -> onMain(() -> plain.length() == 6));
            // Keep the other finger down beyond the repeat threshold and several intervals.
            SystemClock.sleep(1000);
        } finally {
            touch(bounds, down, MotionEvent.ACTION_UP, 1);
        }
        check(onMain(() -> plain.length() == 6), "Backspace transferred to the second finger");
    }

    private Rect seedDelete(EditText field) {
        // Keep the same live input connection. Replacing the Editable from the app can make
        // Android invalidate that connection just before the first injected pointer.
        runOnMainSync(field::selectAll);
        Map<String, AccessibilityNodeInfo> english = keys("w", true);
        for (int i = 1; i <= 7; i++) {
            click(english, "w");
            int count = i;
            await("Prepare hold through IME", () -> onMain(() -> field.length() == count
                    && field.getSelectionStart() == count && field.getSelectionEnd() == count));
        }
        try {
            ui.waitForIdle(250, 5000);
        } catch (TimeoutException failure) {
            throw new AssertionError("Keyboard did not settle before touch", failure);
        }
        // The Thai and English layouts have different heights. A node can already be
        // clickable while the input window is still moving to its new screen location.
        Rect bounds = new Rect();
        await("Stable Backspace touch bounds", () -> {
            Rect next = new Rect();
            keys("w", true).get("Backspace").getBoundsInScreen(next);
            boolean ready = next.width() > 4 && next.height() > 4 && next.equals(bounds);
            bounds.set(next);
            return ready;
        });
        check(onMain(() -> field.hasWindowFocus() && field.hasFocus()
                && field.getSelectionStart() == 7 && field.getSelectionEnd() == 7
                && field.getContext().getSystemService(InputMethodManager.class).isActive(field)),
                "Editor lost input before delete");
        return bounds;
    }

    private void touch(Rect bounds, long down, int action, int... ids) {
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[ids.length];
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[ids.length];
        for (int i = 0; i < ids.length; i++) {
            coords[i] = new MotionEvent.PointerCoords();
            coords[i].x = bounds.centerX() + ids[i];
            coords[i].y = bounds.centerY();
            coords[i].pressure = 1;
            props[i] = new MotionEvent.PointerProperties();
            props[i].id = ids[i];
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
        }
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, ids.length,
                props, coords, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            check(ui.injectInputEvent(event, true), "Touch injection");
        } finally {
            event.recycle();
        }
    }

    private boolean onMain(BooleanSupplier condition) {
        AtomicBoolean value = new AtomicBoolean();
        runOnMainSync(() -> value.set(condition.getAsBoolean()));
        return value.get();
    }

    private static void await(String label, BooleanSupplier condition) {
        long deadline = SystemClock.elapsedRealtime() + 30000;
        while (!condition.getAsBoolean()) {
            check(SystemClock.elapsedRealtime() < deadline, label);
            SystemClock.sleep(100);
        }
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
