package dev.wut.tasks;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** Ephemeral identities. Never accept an ID supplied by a client or persist the task list. */
final class TaskPolicy {
    static final String HOME = "dev.wut.os";
    static final String SELF = "dev.wut.tasks";

    static boolean caller(String name, boolean systemApp, boolean sameUser, boolean unlocked) {
        return HOME.equals(name) && systemApp && sameUser && unlocked;
    }

    static final class Key {
        final int id, user;
        final String component;
        final long active;

        Key(int id, int user, String component, long active) {
            this.id = id;
            this.user = user;
            this.component = component;
            this.active = active;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Key)) return false;
            Key k = (Key) other;
            return id == k.id && user == k.user && active == k.active && component.equals(k.component);
        }

        @Override public int hashCode() { return Objects.hash(id, user, component, active); }
    }

    static boolean eligible(int user, int display, int task, int ownTask, String pkg,
            boolean standard, boolean visible, boolean sensitive, int currentUser) {
        return user == currentUser && display == 0 && task >= 0 && task != ownTask
                && pkg != null && !pkg.isEmpty() && !HOME.equals(pkg) && !SELF.equals(pkg)
                && !"com.android.systemui".equals(pkg) && standard && !visible && !sensitive;
    }

    private final Set<Key> locked = new HashSet<>();

    void retain(Set<Key> current) { locked.retainAll(current); }
    boolean locked(Key key) { return locked.contains(key); }
    void toggle(Key key) { if (!locked.remove(key)) locked.add(key); }

    boolean allow(Key selected, Set<Key> current, boolean remove) {
        return selected != null && current.contains(selected) && (!remove || !locked(selected));
    }
}
