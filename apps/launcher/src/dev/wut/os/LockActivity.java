package dev.wut.os;

import static dev.wut.os.DisplayController.Scene;
import static dev.wut.os.DisplayController.State;
import static dev.wut.os.LockSettingsActivity.Choice;
import static dev.wut.os.LockSettingsActivity.Toggle;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.widget.Toast;

import java.util.Calendar;

/** A private, user-opened design preview. Never shown over the Android keyguard. */
public final class LockActivity extends Activity {
    private final DisplayController controller = new DisplayController();
    private KeyguardManager keyguard;
    private PowerManager power;
    private LockPreview preview;
    private LockStatus status;
    private LockAuth auth;
    private boolean foreground;
    private Scene scene = Scene.LOCK;
    private long pendingTicket = -1;
    private boolean pendingSuccess;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        keyguard = getSystemService(KeyguardManager.class);
        power = getSystemService(PowerManager.class);
        auth = new LockAuth(this, this::onConfirmation);
        status = new LockStatus(this, this::tick);
        preview = new LockPreview(this);
        Ui.attach(this, preview, true);
        if (saved != null) {
            scene = saved.getBoolean("sleep") ? Scene.SLEEP
                    : saved.getBoolean("ambient") ? Scene.AMBIENT : Scene.LOCK;
        }
    }

    private boolean locked() {
        return keyguard.isDeviceLocked() || keyguard.isKeyguardLocked();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!power.isInteractive() || locked()) {
            controller.suspend(false);
            finish();
            return;
        }
        foreground = true;
        status.start();
        controller.power(status.charging());
        if (controller.state() == State.AUTHENTICATING) {
            if (pendingTicket >= 0) onConfirmation(pendingTicket, pendingSuccess);
            return;
        }
        boolean allowed = scene == Scene.AMBIENT && ambientAllowed();
        controller.resume(true, false, scene, allowed);
        if (scene == Scene.AMBIENT && !allowed) message(R.string.lock_aod_blocked);
        display(scene == Scene.LOCK ? duration(Toggle.WAKE) : 0);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("ambient", scene == Scene.AMBIENT);
        out.putBoolean("sleep", scene == Scene.SLEEP);
    }

    @Override protected void onPause() {
        if (foreground) {
            foreground = false;
            status.stop();
        }
        preview.cancelMotion();
        // A system credential prompt can pause or stop this Activity before returning its result.
        if (controller.state() != State.AUTHENTICATING || !power.isInteractive()) {
            controller.suspend(power.isInteractive());
            auth.cancel();
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        controller.suspend(false);
        auth.cancel();
        super.onDestroy();
    }

    private void tick() {
        if (!foreground) return;
        if (controller.power(status.charging()) && status.charging()) preview.charging();
        boolean ambient = scene == Scene.AMBIENT;
        if (ambient && !ambientAllowed() && controller.ambient(false)) {
            display(0);
            message(R.string.lock_aod_blocked);
        } else if (ambient || controller.faceVisible()) {
            preview.tick(status, ambient);
        }
    }

    private boolean ambientAllowed() {
        int schedule = Choice.SCHEDULE.value(this);
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int start = schedule == 1 ? 7 : schedule == 2 ? 22 : 0;
        int end = schedule == 1 ? 22 : schedule == 2 ? 7 : 0;
        return DisplayController.ambientAllowed(hour, start, end, status.percent);
    }

    void ambient() {
        if (!ambientAllowed()) {
            message(R.string.lock_aod_blocked);
            return;
        }
        if (controller.ambient(true)) display(0);
    }

    void sleep() {
        if (controller.sleep()) display(duration(Toggle.SLEEP));
    }

    void wake() {
        if (controller.wake()) display(duration(Toggle.WAKE));
    }

    void doubleTap() {
        if (scene != Scene.LOCK && Toggle.DOUBLE_WAKE.enabled(this)) wake();
        else if (controller.faceVisible() && Toggle.DOUBLE_SLEEP.enabled(this)) sleep();
    }

    private void display(int duration) {
        scene = controller.scene();
        boolean dark = scene == Scene.SLEEP;
        boolean ambient = scene == Scene.AMBIENT;
        preview.scene(dark, ambient, keyguard.isDeviceSecure());
        if (!dark) preview.tick(status, ambient);
        long ticket = controller.generation();
        preview.transition(dark, ambient, duration, () -> {
            if (!foreground || ticket != controller.generation()) return;
            // Check the schedule and latest battery at the end of the fade, even at speed Off.
            boolean autoAmbient = controller.state() == State.SLEEPING
                    && Toggle.SLEEP_AOD.enabled(this) && ambientAllowed();
            if (controller.complete(ticket, false, autoAmbient) && autoAmbient) display(0);
        });
    }

    private int duration(Toggle effect) {
        return effect.enabled(this) ? Motion.duration(this) : 0;
    }

    void previewExit() {
        if (controller.previewExit()) leave();
    }

    private void leave() {
        long ticket = controller.generation();
        boolean home = Choice.AFTER.value(this) == 1;
        preview.transition(true, false, duration(Toggle.EXIT), () -> {
            if (!foreground || !controller.complete(ticket, home, false)) return;
            if (home && power.isInteractive() && !locked()) {
                startActivity(new Intent(this, HomeActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            }
            finish();
        });
    }

    void authenticate() {
        if (!foreground || !power.isInteractive() || locked() || !controller.authenticate()) return;
        preview.transition(false, false, 0, () -> {});
        long ticket = controller.generation();
        try {
            auth.test(ticket);
        } catch (ActivityNotFoundException | SecurityException | IllegalStateException
                | IllegalArgumentException unavailable) {
            onConfirmation(ticket, false);
        }
    }

    private void onConfirmation(long ticket, boolean confirmed) {
        if (controller.generation() != ticket || controller.state() != State.AUTHENTICATING) return;
        if (!foreground) {
            pendingTicket = ticket;
            pendingSuccess = confirmed;
            return;
        }
        pendingTicket = -1;
        boolean accepted = confirmed && power.isInteractive() && !locked();
        if (!controller.authResult(ticket, accepted)) return;
        if (accepted) leave();
        else {
            preview.tick(status, false);
            message(R.string.lock_auth_cancel);
        }
    }

    @Override protected void onActivityResult(int request, int code, Intent data) {
        super.onActivityResult(request, code, data);
        if (request == LockAuth.CONFIRM) auth.onLegacyResult(code);
    }

    void camera() { launch(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); }
    void dial() { launch(new Intent(Intent.ACTION_DIAL)); }

    private void launch(Intent intent) {
        if (!controller.faceVisible() || locked() || !power.isInteractive()) return;
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            message(R.string.lock_unsupported_action);
        }
    }

    private void message(int label) {
        Toast.makeText(this, label, Toast.LENGTH_SHORT).show();
    }
}
