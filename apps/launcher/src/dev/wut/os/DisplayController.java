package dev.wut.os;

/**
 * Main-thread state machine for the foreground APK preview. These are visual scenes,
 * never an assertion that Android locked the device or powered off the panel.
 * Every transition invalidates callbacks from the previous scene.
 */
final class DisplayController {
    // Only these visual choices survive recreation. Never persist an authentication state.
    enum Scene { LOCK, SLEEP, AMBIENT }

    enum State {
        BOOTING, SCREEN_OFF, ALWAYS_ON_DISPLAY, WAKING, LOCKED, AUTHENTICATING,
        UNLOCKING, HOME, APP_ACTIVE, SLEEPING, CHARGING
    }

    private State state = State.BOOTING;
    private long generation;
    private boolean active;
    private boolean charging;

    State state() { return state; }
    long generation() { return generation; }

    private boolean move(State next) {
        if (next == state) return false;
        state = next;
        generation++;
        return true;
    }

    private State lock() { return charging ? State.CHARGING : State.LOCKED; }

    boolean faceVisible() {
        return state == State.LOCKED || state == State.CHARGING || state == State.WAKING;
    }

    /** A real lock, interrupted preview or lost foreground always invalidates animation work. */
    void suspend(boolean interactive) {
        active = false;
        move(interactive ? State.APP_ACTIVE : State.SCREEN_OFF);
    }

    Scene scene() {
        if (state == State.ALWAYS_ON_DISPLAY) return Scene.AMBIENT;
        if (state == State.SLEEPING || state == State.SCREEN_OFF) return Scene.SLEEP;
        return Scene.LOCK;
    }

    boolean resume(boolean interactive, boolean keyguard, Scene requested, boolean ambientAllowed) {
        if (!interactive || keyguard) {
            suspend(false);
            return false;
        }
        if (active) return false;
        active = true;
        // An expired AOD stays dark even when time or battery changed while paused.
        if (requested == Scene.LOCK) move(State.WAKING);
        else move(requested == Scene.AMBIENT && ambientAllowed
                ? State.ALWAYS_ON_DISPLAY : State.SCREEN_OFF);
        return true;
    }

    boolean power(boolean pluggedIn) {
        charging = pluggedIn;
        // A battery broadcast must never wake a sleeping preview or interrupt authentication.
        return (state == State.LOCKED || state == State.CHARGING) && move(lock());
    }

    boolean sleep() {
        return active && (faceVisible() || state == State.ALWAYS_ON_DISPLAY
                || state == State.UNLOCKING) && move(State.SLEEPING);
    }

    boolean wake() {
        return active && (state == State.SCREEN_OFF || state == State.ALWAYS_ON_DISPLAY
                || state == State.SLEEPING) && move(State.WAKING);
    }

    static boolean ambientAllowed(int hour, int from, int until, int batteryPercent) {
        if (batteryPercent >= 0 && batteryPercent <= 15) return false;
        if (from == until) return true;
        return from < until ? hour >= from && hour < until : hour >= from || hour < until;
    }

    boolean ambient(boolean allowed) {
        if (!active) return false;
        if (!allowed) return state == State.ALWAYS_ON_DISPLAY && move(State.SCREEN_OFF);
        return (faceVisible() || state == State.SCREEN_OFF) && move(State.ALWAYS_ON_DISPLAY);
    }

    boolean authenticate() {
        return active && faceVisible() && move(State.AUTHENTICATING);
    }

    boolean authResult(long ticket, boolean success) {
        return active && state == State.AUTHENTICATING && ticket == generation
                && move(success ? State.UNLOCKING : lock());
    }

    /** Exiting a design preview never counts as an authentication result. */
    boolean previewExit() {
        return active && faceVisible() && move(State.UNLOCKING);
    }

    boolean complete(long ticket, boolean returnHome, boolean sleepToAmbient) {
        if (!active || ticket != generation) return false;
        switch (state) {
            case WAKING: return move(lock());
            case SLEEPING: return move(sleepToAmbient ? State.ALWAYS_ON_DISPLAY : State.SCREEN_OFF);
            case UNLOCKING:
                active = false;
                return move(returnHome ? State.HOME : State.APP_ACTIVE);
            default: return false;
        }
    }
}
