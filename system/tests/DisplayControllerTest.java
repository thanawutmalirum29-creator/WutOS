package com.android.systemui.wutos;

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
        c.update(Power.AWAKE, false, Entry.GONE, true, false);
        check(c.phase() == Phase.HOME, "home");
        c.update(Power.AWAKE, false, Entry.GONE, false, false);
        check(c.phase() == Phase.APP_ACTIVE, "app");
        for (int i = 0; i < 10000; ++i) {
            c.update(Power.SLEEPING, false, Entry.GONE, false, false);
            check(c.phase() == Phase.SLEEPING, "sleep from app");
            c.update(Power.WAKING, true, Entry.BOUNCER, false, false);
            check(c.phase() == Phase.WAKING, "interrupted sleep");
            c.update(Power.ASLEEP, false, Entry.DISMISSING, true, true);
            check(c.phase() == Phase.SCREEN_OFF, "sleep trumps late dismissal");
            c.update(Power.ASLEEP, true, Entry.SHOWING, false, true);
            check(c.phase() == Phase.ALWAYS_ON_DISPLAY, "AOD");
            c.update(Power.ASLEEP, false, Entry.SHOWING, false, false);
            check(c.phase() == Phase.SCREEN_OFF, "AOD paused");
            c.update(Power.AWAKE, false, Entry.BOUNCER, false, false);
            check(c.phase() == Phase.AUTHENTICATING, "bouncer");
            c.update(Power.AWAKE, false, Entry.SHOWING, false, false);
            check(c.phase() == Phase.LOCKED, "dismissal cancelled");
            long before = c.changes();
            c.update(Power.AWAKE, false, Entry.SHOWING, true, false);
            check(c.changes() == before, "background task change while locked");
            c.update(Power.AWAKE, false, Entry.SHOWING, true, true);
            check(c.phase() == Phase.LOCKED && c.changes() == before + 1, "charging when locked");
            c.update(Power.AWAKE, false, Entry.SHOWING, true, true);
            check(c.changes() == before + 1, "duplicate suppressed");
            c.update(Power.AWAKE, false, Entry.DISMISSING, true, true);
            check(c.phase() == Phase.UNLOCKING, "dismissing");
            c.update(Power.AWAKE, false, Entry.GONE, false, false);
            check(c.phase() == Phase.APP_ACTIVE, "return to app");
        }
        System.out.println("DisplayController passed 10,000 synthetic cycles.");
    }
}
