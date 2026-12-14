package dev.wut.tasks;

import java.util.Collections;
import java.util.Set;
import static dev.wut.tasks.TaskPolicy.*;

public final class TaskPolicyTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) {
        check(caller(HOME, true, true, true));
        check(!caller("other", true, true, true));
        check(!caller(null, true, true, true));
        check(!caller(HOME, false, true, true));
        check(!caller(HOME, true, false, true));
        check(!caller(HOME, true, true, false));
        for (int flags = 0; flags < 128; ++flags) {
            boolean allowed = eligible(flags & 1, flags & 2, (flags & 4) == 0 ? 23 : -1,
                    (flags & 8) == 0 ? 27 : 23, "example", (flags & 16) == 0,
                    (flags & 32) != 0, (flags & 64) != 0, 0);
            check(allowed == (flags == 0));
        }
        for (String pkg : new String[]{HOME, SELF, "com.android.systemui", null, ""}) {
            check(!eligible(0, 0, 23, 27, pkg, true, false, false, 0));
        }
        TaskPolicy policy = new TaskPolicy();
        Key shown = new Key(23, 0, "example/.Main", 100);
        Set<Key> now = Collections.singleton(new Key(23, 0, "example/.Main", 100));
        check(policy.allow(shown, now, true));
        policy.toggle(shown);
        check(!policy.allow(shown, now, true) && policy.allow(shown, now, false));
        policy.toggle(shown);
        for (Key other : new Key[]{new Key(24, 0, shown.component, 100),
                new Key(23, 10, shown.component, 100), new Key(23, 0, "other/.Main", 100),
                new Key(23, 0, shown.component, 101)}) {
            check(!policy.allow(other, now, true) && !policy.allow(other, now, false));
        }
        policy.toggle(shown);
        policy.retain(Collections.emptySet());
        check(!policy.locked(shown) && !policy.allow(shown, Collections.emptySet(), true));
        System.out.println("WutTasks caller, 128 eligibility combinations, stale ID and lock checks passed.");
    }
}
