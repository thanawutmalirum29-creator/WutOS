package dev.wut.os;

import static dev.wut.os.DisplayController.State.*;

public final class DisplayControllerTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        DisplayController d = new DisplayController();
        check(d.state() == BOOTING);
        check(!d.resume(false, false));
        check(!d.resume(true, true));
        check(d.state() == SCREEN_OFF && !d.wake() && !d.previewExit());
        check(d.resume(true, false));
        check(!d.resume(true, false));
        for (int i = 0; i < 10000; i++) {
            long waking = d.generation();
            check(d.state() == WAKING && d.sleep());
            check(!d.sleep() && !d.complete(waking, true));
            long sleeping = d.generation();
            check(d.state() == SLEEPING && d.wake());
            check(!d.wake() && !d.complete(sleeping, true));
        }
        check(d.complete(d.generation(), false) && d.state() == LOCKED);
        check(d.power(true) && d.state() == CHARGING);
        check(!d.power(true));
        check(d.authenticate() && d.state() == AUTHENTICATING);
        long first = d.generation();
        check(!d.power(false) && !d.previewExit() && !d.ambient(true));
        check(!d.complete(first, true) && d.authResult(first, false));
        check(d.state() == LOCKED);
        check(d.authenticate() && !d.authResult(first, true));
        long second = d.generation();
        d.suspend(false);
        check(d.state() == SCREEN_OFF && !d.authResult(second, true));
        check(d.resume(true, false));
        check(d.authenticate() && d.authResult(d.generation(), true));
        check(d.state() == UNLOCKING);
        long exiting = d.generation();
        d.suspend(true);
        check(d.state() == APP_ACTIVE && !d.complete(exiting, true));
        check(d.resume(true, false));
        check(d.ambient(true) && d.state() == ALWAYS_ON_DISPLAY);
        check(!d.power(true) && d.state() == ALWAYS_ON_DISPLAY);
        check(d.ambient(false) && d.state() == SCREEN_OFF);
        check(!d.power(false) && d.state() == SCREEN_OFF);
        check(d.wake() && d.complete(d.generation(), false) && d.state() == LOCKED);
        check(d.sleep() && d.complete(d.generation(), true) && d.state() == SCREEN_OFF);
        check(d.wake() && d.previewExit() && d.complete(d.generation(), true));
        check(d.state() == HOME && !d.previewExit());
        check(d.resume(true, false) && d.previewExit() && d.complete(d.generation(), false));
        check(d.state() == APP_ACTIVE);
        for (int hour = 0; hour < 24; hour++) {
            check(DisplayController.ambientAllowed(hour, 0, 0, 16));
            check(!DisplayController.ambientAllowed(hour, 0, 0, 15));
            check(DisplayController.ambientAllowed(hour, 7, 22, 50) == (hour >= 7 && hour < 22));
            check(DisplayController.ambientAllowed(hour, 22, 7, 50) == (hour >= 22 || hour < 7));
        }
        check(new DisplayController().state() == BOOTING);
        System.out.println("DisplayController passed (10,000 interrupted cycles, auth, power, AOD)");
    }
}
