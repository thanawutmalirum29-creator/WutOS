package dev.wut.os;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import static dev.wut.os.UpdatePolicy.App;
import static dev.wut.os.UpdatePolicy.Offer;

/** Only the scheduled checker can announce an eligible offer. A tap just opens the local UI. */
final class UpdateAlerts {
    static final String ENABLED = "alerts";
    static final String CHANNEL = "stable-updates";
    private static final int BASE = 0x575500;

    static boolean allowed(Context context) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return false;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        return channel == null || channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static synchronized void cancel(Context context, App app) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) manager.cancel(BASE + app.ordinal());
    }

    static void disable(Context context) {
        UpdateSource.preferences(context).edit().remove(ENABLED).apply();
        for (App app : App.values()) cancel(context, app);
    }

    static synchronized void publish(Context context, App app, UpdatePolicy.Release checked) {
        UpdateSource source = new UpdateSource(context);
        SharedPreferences prefs = source.prefs;
        if (!prefs.getBoolean(UpdateSource.AUTO, false) || !prefs.getBoolean(ENABLED, false)) return;
        Offer offer = new Offer(app, checked, UpdateInstall.current(context, app));
        if (!offer.canUpdate() || (app == App.OS && Navigation.system(context))) {
            cancel(context, app);
            return;
        }
        if (offer.refreshed(source.cached(app)) == null || !allowed(context)) return;
        String key = app + ".announced";
        String identity = checked.version + "/" + checked.hash;
        if (identity.equals(prefs.getString(key, ""))) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                context.getString(R.string.updates_channel), NotificationManager.IMPORTANCE_DEFAULT));
        int id = BASE + app.ordinal();
        Intent open = new Intent(context, UpdateActivity.class)
                .putExtra("browserFirst", app == App.BROWSER)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent target = PendingIntent.getActivity(context, id, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        String title = context.getString(app == App.OS ? R.string.updates_os : R.string.updates_browser);
        Notification notice = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_update)
                .setContentTitle(context.getString(R.string.updates_available, title, checked.version))
                .setContentText(context.getString(R.string.updates_review))
                .setCategory(Notification.CATEGORY_RECOMMENDATION)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true).setOnlyAlertOnce(true).setContentIntent(target).build();
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return;
        manager.notify(id, notice);
        prefs.edit().putString(key, identity).apply();
    }

    private UpdateAlerts() {}
}
