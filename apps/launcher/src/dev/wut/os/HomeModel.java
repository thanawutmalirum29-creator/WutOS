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

    static int columns(int widthDp, float scale) {
        return Math.max(2, Math.min(9, (int) (widthDp / (78 * Math.max(1, scale)))));
    }
}
