package dev.wut.os;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Build;

/** Only fixed, user-initiated destinations. Never forward intent data or task identifiers. */
final class Navigation {
    static boolean system(Context host) {
        return "wutos_cf_x86_64_phone".equals(Build.PRODUCT)
                && (host.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) != 0;
    }

    static void home(Activity host) {
        host.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setClassName(host, "dev.wut.os.HomeActivity")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    static void recents(Activity host) {
        if (system(host)) {
            try {
                // The system companion validates the caller. No result carries task data.
                host.startActivityForResult(new Intent().setClassName(
                        "dev.wut.tasks", "dev.wut.tasks.TasksActivity"), 73);
                return;
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                // Home stays usable on older images.
            }
        }
        host.startActivity(new Intent().setClassName(host, "dev.wut.os.RecentsActivity"));
    }

    private Navigation() {}
}
