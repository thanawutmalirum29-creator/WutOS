package dev.wut.os;

import java.util.EnumSet;
import java.util.concurrent.atomic.AtomicInteger;
import static dev.wut.os.CloudPolicy.*;

public final class CloudPolicyTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Cloud routing decision");
    }

    public static void main(String[] args) throws InterruptedException {
        EnumSet<Capability> caps = EnumSet.of(Capability.BROWSER);
        Session original = new Session("fixture", caps);
        Session replacement = new Session("fixture", caps);
        caps.add(Capability.FILE_TRANSFER);
        for (Capability capability : Capability.values()) {
            check(Request.local(capability).claim(original, 0) == Route.LOCAL);
            if (capability != Capability.BROWSER) {
                check(Request.remote(capability, original).claim(original, 0) == Route.UNAVAILABLE);
            }
        }
        Request missing = Request.remote(Capability.BROWSER, original);
        check(missing.claim(null, 1) == Route.UNAVAILABLE);
        Request changed = Request.remote(Capability.BROWSER, original);
        changed.approve(10);
        check(changed.claim(replacement, 11) == Route.UNAVAILABLE);
        check(changed.claim(original, 12) == Route.DENIED);
        Request expired = Request.remote(Capability.BROWSER, original);
        expired.approve(1);
        check(expired.claim(original, 60_001L) == Route.DENIED);
        Request canceled = Request.remote(Capability.BROWSER, original);
        canceled.approve(1);
        canceled.cancel();
        check(canceled.claim(original, 2) == Route.DENIED);
        Request invalidTime = Request.remote(Capability.BROWSER, original);
        invalidTime.approve(5);
        check(invalidTime.claim(original, 4) == Route.DENIED);

        Request request = Request.remote(Capability.BROWSER, original);
        check(request.claim(original, 0) == Route.NEEDS_CONSENT);
        request.approve(1);
        check(Request.remote(Capability.BROWSER, original).claim(original, 1) == Route.NEEDS_CONSENT);
        AtomicInteger dispatched = new AtomicInteger();
        Runnable claim = () -> {
            if (request.claim(original, 60_000L) == Route.REMOTE) dispatched.incrementAndGet();
        };
        Thread a = new Thread(claim);
        Thread b = new Thread(claim);
        a.start();
        b.start();
        a.join();
        b.join();
        check(dispatched.get() == 1);
        check(request.claim(original, 60_000L) == Route.DENIED);
        System.out.println("Cloud policy passed offline, session, consent, expiry and one-use checks");
    }
}
