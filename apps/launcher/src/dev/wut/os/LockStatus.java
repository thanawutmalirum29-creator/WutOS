package dev.wut.os;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Build;

/** Foreground-only updates. Android sends TIME_TICK each minute without polling or alarms. */
final class LockStatus extends BroadcastReceiver {
    private final Context context;
    private final Runnable update;
    int percent = -1;
    private int status = BatteryManager.BATTERY_STATUS_UNKNOWN;

    LockStatus(Context context, Runnable update) {
        this.context = context;
        this.update = update;
    }

    void start() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        Intent sticky;
        if (Build.VERSION.SDK_INT >= 33)
            sticky = context.registerReceiver(this, filter, Context.RECEIVER_NOT_EXPORTED);
        else sticky = context.registerReceiver(this, filter);
        if (sticky != null) readBattery(sticky);
    }

    void stop() {
        context.unregisterReceiver(this);
    }

    @Override public void onReceive(Context ignored, Intent event) {
        if (Intent.ACTION_BATTERY_CHANGED.equals(event.getAction())) {
            int oldPercent = percent;
            int oldStatus = status;
            readBattery(event);
            if (oldPercent == percent && oldStatus == status) return;
        }
        update.run();
    }

    private void readBattery(Intent event) {
        status = event.getIntExtra(BatteryManager.EXTRA_STATUS,
                BatteryManager.BATTERY_STATUS_UNKNOWN);
        int level = event.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = event.getIntExtra(BatteryManager.EXTRA_SCALE, 0);
        percent = level < 0 || scale <= 0 ? -1 : Math.round(100f * level / scale);
    }

    boolean charging() {
        return status == BatteryManager.BATTERY_STATUS_CHARGING;
    }

    String summary(boolean ambient) {
        String level = percent >= 0 ? context.getString(R.string.lock_battery, percent) : "";
        if (charging()) level = join(level, context.getString(R.string.lock_charging));
        if (status == BatteryManager.BATTERY_STATUS_FULL)
            level = join(level, context.getString(R.string.lock_full));
        return ambient ? level : join(level, connection());
    }

    private String join(String a, String b) {
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return context.getString(R.string.lock_separator, a, b);
    }

    private String connection() {
        ConnectivityManager manager = context.getSystemService(ConnectivityManager.class);
        if (manager == null) return "";
        try {
            Network network = manager.getActiveNetwork();
            if (network == null) return context.getString(R.string.lock_offline);
            NetworkCapabilities caps = manager.getNetworkCapabilities(network);
            if (caps == null) return "";
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
                return context.getString(R.string.lock_wifi);
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))
                return context.getString(R.string.lock_mobile);
            return context.getString(R.string.lock_connected);
        } catch (SecurityException denied) {
            return "";
        }
    }
}
