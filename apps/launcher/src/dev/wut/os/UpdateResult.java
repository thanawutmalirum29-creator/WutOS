package dev.wut.os;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;

/** Private explicit PendingIntent receiver. Never launch a prompt over another app. */
public final class UpdateResult extends BroadcastReceiver {
    @SuppressWarnings("deprecation")
    @Override public void onReceive(Context context, Intent intent) {
        SharedPreferences prefs = UpdateSource.preferences(context);
        int id = prefs.getInt(UpdateInstall.SESSION, -1);
        if (id < 0 || !UpdateInstall.action(id).equals(intent.getAction())
                || intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != id) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent prompt = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (prompt != null && UpdateActivity.confirm(prompt)) return;
            UpdateInstall.abandon(context, id);
            status = PackageInstaller.STATUS_FAILURE_ABORTED;
        }
        prefs.edit().putInt(UpdateInstall.STATUS, status).apply();
        UpdateActivity.report();
    }
}
