package com.android.systemui.wutos;

/**
 * Diagnostic state only. Android still owns unlocking, occlusion, AOD and panel power.
 * One collector supplies complete snapshots, so no timer can replay an old transition.
 */
public final class DisplayController {
    public enum Phase {
        BOOTING, SCREEN_OFF, ALWAYS_ON_DISPLAY, DOZE_TRANSITION, DOZE_PULSE,
        WAKING, LOCKED, AUTHENTICATING,
        UNLOCKING, HOME, APP_ACTIVE, SLEEPING
    }

    public enum Power { ASLEEP, WAKING, AWAKE, SLEEPING }
    public enum Entry { SHOWING, BOUNCER, DISMISSING, GONE }
    public enum Doze {
        OFF(Phase.SCREEN_OFF), AOD(Phase.ALWAYS_ON_DISPLAY),
        TRANSITION(Phase.DOZE_TRANSITION), PULSE(Phase.DOZE_PULSE);

        private final Phase phase;

        Doze(Phase phase) {
            this.phase = phase;
        }
    }

    private Phase phase = Phase.BOOTING;
    private boolean charging;
    private int level = -1;
    private long changes;

    public synchronized void update(Power power, Doze doze, Entry entry, boolean home,
            boolean isCharging, int batteryLevel) {
        Phase next;
        switch (power) {
            case SLEEPING:
                next = Phase.SLEEPING;
                break;
            case ASLEEP:
                next = doze.phase;
                break;
            case WAKING:
                next = Phase.WAKING;
                break;
            case AWAKE:
            default:
                switch (entry) {
                    case GONE:
                        next = home ? Phase.HOME : Phase.APP_ACTIVE;
                        break;
                    case BOUNCER:
                        next = Phase.AUTHENTICATING;
                        break;
                    case DISMISSING:
                        next = Phase.UNLOCKING;
                        break;
                    default:
                        next = Phase.LOCKED;
                }
        }
        // Charging is concurrent with every phase. Never hide a locked state under it.
        if (phase != next || charging != isCharging || level != batteryLevel) {
            phase = next;
            charging = isCharging;
            level = batteryLevel;
            changes++;
        }
    }

    public synchronized Phase phase() {
        return phase;
    }

    public synchronized long changes() {
        return changes;
    }

    public synchronized String describe() {
        return "WutDisplay phase=" + phase + " CHARGING=" + charging + " level=" + level
                + " changes=" + changes;
    }
}
