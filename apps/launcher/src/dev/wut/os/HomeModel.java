package dev.wut.os;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Persist flattened Android component names, never positions in a changing package list. */
final class HomeModel {
    static final int DOCK_SIZE = 4;

    static List<String> resolve(String stored, List<String> available, int limit) {
        Set<String> known = new HashSet<>(available);
        List<String> result = new ArrayList<>();
        for (String id : stored == null ? available : java.util.Arrays.asList(stored.split(","))) {
            if (result.size() >= limit) break;
            if (known.remove(id)) result.add(id);
        }
        return result;
    }

    static String query(String value) { return value.trim().toLowerCase(Locale.ROOT); }

    static boolean matches(String label, String packageName, String query) {
        String normalized = query(query);
        return query(label).contains(normalized) || query(packageName).contains(normalized);
    }

    enum Swipe { NONE, CONTROLS, DRAWER }

    static Swipe swipe(float dxDp, float dyDp, boolean canOpenControls, boolean canOpenDrawer) {
        if (canOpenControls && dyDp >= 60 && Math.abs(dxDp) * 2 < dyDp) return Swipe.CONTROLS;
        if (canOpenDrawer && dyDp < -90 && Math.abs(dxDp) < 70) return Swipe.DRAWER;
        return Swipe.NONE;
    }

    static int columns(int widthDp, float scale) {
        return Math.max(2, Math.min(9, (int) (widthDp / (78 * Math.max(1, scale)))));
    }

    /** A bounded local list of launcher components, never Android task IDs. */
    static final class History {
        static final int LIMIT = 20;
        final List<String> order = new ArrayList<>();
        final Set<String> locked = new HashSet<>();

        History(String stored, Set<String> pins) {
            for (String id : stored.split(",")) {
                if (order.size() == LIMIT) break;
                if (!id.isEmpty() && !order.contains(id)) {
                    order.add(id);
                    if (pins.contains(id)) locked.add(id);
                }
            }
        }

        void remember(String id) {
            if (id.isEmpty() || id.contains(",")) return;
            order.remove(id);
            order.add(0, id);
            if (order.size() > LIMIT) {
                // Never evict a lock. If all slots are locked, the new entry falls out.
                for (int i = order.size() - 1; i >= 0; i--) {
                    if (remove(order.get(i))) break;
                }
            }
        }

        boolean remove(String id) { return !locked.contains(id) && order.remove(id); }
        void clearUnlocked() { order.retainAll(locked); }

        void toggleLock(String id) {
            if (order.contains(id) && !locked.remove(id)) locked.add(id);
        }

        void retain(Set<String> available) {
            order.retainAll(available);
            locked.retainAll(available);
        }
    }
}
