package com.android.systemui.wutos;

/**
 * Diagnostic state only. Android still owns unlocking, occlusion, AOD and panel power.
 * One collector supplies complete snapshots, so no timer can replay an old transition.
 */
public final class DisplayController {
    public enum Phase {
        BOOTING, SCREEN_OFF, ALWAYS_ON_DISPLAY, WAKING, LOCKED, AUTHENTICATING,
        UNLOCKING, HOME, APP_ACTIVE, SLEEPING
    }

    public enum Power { ASLEEP, WAKING, AWAKE, SLEEPING }
    public enum Entry { SHOWING, BOUNCER, DISMISSING, GONE }

    private Phase phase = Phase.BOOTING;
    private boolean charging;
    private long changes;

    public synchronized void update(Power power, boolean aod, Entry entry, boolean home,
            boolean isCharging) {
        Phase next;
        switch (power) {
            case SLEEPING:
                next = Phase.SLEEPING;
                break;
            case ASLEEP:
                next = aod ? Phase.ALWAYS_ON_DISPLAY : Phase.SCREEN_OFF;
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
        if (phase != next || charging != isCharging) {
            phase = next;
            charging = isCharging;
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
        return "WutDisplay phase=" + phase + " CHARGING=" + charging + " changes=" + changes;
    }
}
