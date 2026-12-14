package dev.wut.os;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;


/** Wut Browser is a separate app. Use the launch entry point even on versions without URL handling. */
public final class Browser {
    private static final String PACKAGE = "dev.wut.browser";

    private Browser() {}

    private static Intent launcher(Context context) {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(PACKAGE);
        for (ResolveInfo result : context.getPackageManager().queryIntentActivities(query, 0)) {
            if (result.activityInfo != null && result.activityInfo.exported
                    && PACKAGE.equals(result.activityInfo.packageName)) {
                return Intent.makeMainActivity(new ComponentName(PACKAGE, result.activityInfo.name))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            }
        }
        return null;
    }

    public static boolean available(Context context) {
        return launcher(context) != null;
    }

    // A WebView APK can be present while Android has no active provider. The official
    // browser needs the provider for startup. This query does not initialize a WebView.
    private static boolean ready(Activity activity) {
        if (!UpdatePolicy.trusted(UpdatePolicy.App.BROWSER,
                UpdateInstall.current(activity, UpdatePolicy.App.BROWSER))) {
            UpdateActivity.browser(activity);
            return false;
        }
        try {
            if (android.webkit.WebView.getCurrentWebViewPackage() != null) return true;
        } catch (RuntimeException unavailable) {
            // An unavailable provider must not take down Home.
        }
        new android.app.AlertDialog.Builder(activity).setTitle(R.string.tools_browser)
                .setMessage(R.string.browser_webview)
                .setPositiveButton(R.string.updates_settings, (d, i) -> SettingsActivity.open(activity,
                        new Intent(android.provider.Settings.ACTION_APPLICATION_SETTINGS)))
                .setNegativeButton(R.string.cancel, null).show();
        return false;
    }

    public static boolean open(Activity activity) {
        try {
            Intent intent = launcher(activity);
            if (intent != null) {
                if (!ready(activity)) return false;
                activity.startActivity(intent);
                RecentsActivity.remember(activity, intent.getComponent());
                return true;
            }
        } catch (android.content.ActivityNotFoundException | SecurityException ignored) {
            // The app may have been disabled or removed since the last package query.
        }
        UpdateActivity.browser(activity);
        return false;
    }

    private static boolean handlesWebLinks(Context context, String scheme) {
        Intent probe = new Intent(Intent.ACTION_VIEW, Uri.parse(scheme + "://example.invalid/"))
                .addCategory(Intent.CATEGORY_BROWSABLE).setPackage(PACKAGE);
        for (ResolveInfo result : context.getPackageManager().queryIntentActivities(
                probe, PackageManager.MATCH_DEFAULT_ONLY)) {
            // A deep link matching only one host, port or path is not a general web handler.
            if (result.activityInfo != null && result.activityInfo.exported
                    && PACKAGE.equals(result.activityInfo.packageName)
                    && (result.match & IntentFilter.MATCH_CATEGORY_MASK) == IntentFilter.MATCH_CATEGORY_SCHEME) {
                return true;
            }
        }
        return false;
    }

    public static void chooseDefault(Activity activity) {
        if (!available(activity)) { UpdateActivity.browser(activity); return; }
        if (!ready(activity)) return;
        if (!handlesWebLinks(activity, "http") || !handlesWebLinks(activity, "https")) {
            new android.app.AlertDialog.Builder(activity).setTitle(R.string.tools_browser)
                .setMessage(R.string.browser_hint)
                .setPositiveButton(R.string.updates_title, (d,i) -> UpdateActivity.browser(activity))
                .setNegativeButton(R.string.cancel, null).show();
            return;
        }
        SettingsActivity.open(activity, new Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
    }
}
