package com.android.systemui.wutos;

import com.android.systemui.wutos.DisplayController.Doze;
import com.android.systemui.wutos.DisplayController.Entry;
import com.android.systemui.wutos.DisplayController.Phase;
import com.android.systemui.wutos.DisplayController.Power;

public final class DisplayControllerTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        DisplayController c = new DisplayController();
        check(c.phase() == Phase.BOOTING, "fresh process");
        check(c.describe().equals("WutDisplay phase=BOOTING CHARGING=false level=-1 changes=0"),
                "unknown reading before callback");
        c.update(Power.AWAKE, Doze.OFF, Entry.GONE, true, false, 80);
        check(c.phase() == Phase.HOME, "home");
        c.update(Power.AWAKE, Doze.OFF, Entry.GONE, true, false, 10);
        check(c.describe().equals("WutDisplay phase=HOME CHARGING=false level=10 changes=2"),
                "level change alone visible to smoke");
        c.update(Power.AWAKE, Doze.OFF, Entry.GONE, false, false, 80);
        check(c.phase() == Phase.APP_ACTIVE, "app");
        for (int i = 0; i < 10000; ++i) {
            c.update(Power.SLEEPING, Doze.OFF, Entry.GONE, false, false, 80);
            check(c.phase() == Phase.SLEEPING, "sleep from app");
            c.update(Power.WAKING, Doze.AOD, Entry.BOUNCER, false, false, 80);
            check(c.phase() == Phase.WAKING, "interrupted sleep");
            c.update(Power.ASLEEP, Doze.OFF, Entry.DISMISSING, true, true, 80);
            check(c.phase() == Phase.SCREEN_OFF, "sleep trumps late dismissal");
            c.update(Power.ASLEEP, Doze.AOD, Entry.SHOWING, false, true, 80);
            check(c.phase() == Phase.ALWAYS_ON_DISPLAY, "AOD");
            c.update(Power.ASLEEP, Doze.TRANSITION, Entry.DISMISSING, false, false, 80);
            check(c.phase() == Phase.DOZE_TRANSITION, "AOD pausing");
            c.update(Power.ASLEEP, Doze.OFF, Entry.SHOWING, false, false, 80);
            check(c.phase() == Phase.SCREEN_OFF, "AOD paused");
            c.update(Power.ASLEEP, Doze.PULSE, Entry.GONE, true, false, 80);
            check(c.phase() == Phase.DOZE_PULSE, "pulse while asleep");
            c.update(Power.WAKING, Doze.PULSE, Entry.GONE, true, false, 80);
            check(c.phase() == Phase.WAKING, "wake during pulse");
            c.update(Power.AWAKE, Doze.PULSE, Entry.BOUNCER, false, false, 80);
            check(c.phase() == Phase.AUTHENTICATING, "bouncer");
            c.update(Power.AWAKE, Doze.OFF, Entry.SHOWING, false, false, 80);
            check(c.phase() == Phase.LOCKED, "dismissal cancelled");
            long before = c.changes();
            c.update(Power.AWAKE, Doze.OFF, Entry.SHOWING, true, false, 80);
            check(c.changes() == before, "background task change while locked");
            c.update(Power.AWAKE, Doze.OFF, Entry.SHOWING, true, true, 80);
            check(c.phase() == Phase.LOCKED && c.changes() == before + 1, "charging when locked");
            c.update(Power.AWAKE, Doze.OFF, Entry.SHOWING, true, true, 80);
            check(c.changes() == before + 1, "duplicate suppressed");
            c.update(Power.AWAKE, Doze.OFF, Entry.DISMISSING, true, true, 80);
            check(c.phase() == Phase.UNLOCKING, "dismissing");
            c.update(Power.AWAKE, Doze.OFF, Entry.GONE, false, false, 80);
            check(c.phase() == Phase.APP_ACTIVE, "return to app");
        }
        System.out.println("DisplayController passed 10,000 synthetic cycles.");
    }
}
