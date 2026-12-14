package dev.wut.os;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** Opt-in checks and optional Wi-Fi prefetch. Only the foreground UI starts installation. */
public final class UpdateJob extends JobService {
    private static final int ID = 0x575554;
    private UpdateSource active;

    public static void restore(Context context) {
        if (!UpdateSource.preferences(context).getBoolean(UpdateSource.AUTO, false)) return;
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        try {
            if (scheduler != null && scheduler.getPendingJob(ID) == null) schedule(context);
        } catch (IllegalArgumentException | IllegalStateException | SecurityException unavailable) {
            // A restricted user or OEM scheduler must not prevent Home from opening.
        }
    }

    static boolean schedule(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler == null) return false;
        SharedPreferences prefs = UpdateSource.preferences(context);
        if (!prefs.getBoolean(UpdateSource.AUTO, false)) {
            try {
                scheduler.cancel(ID);
            } catch (IllegalStateException | SecurityException restricted) {
                return false;
            }
            return true;
        }
        JobInfo.Builder job = new JobInfo.Builder(ID, new ComponentName(context, UpdateJob.class))
                .setPersisted(true).setRequiresBatteryNotLow(true).setPeriodic(TimeUnit.DAYS.toMillis(1));
        if (Build.VERSION.SDK_INT >= 28 && prefs.getBoolean(UpdateSource.WIFI, false)) {
            job.setRequiredNetwork(new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build());
        } else {
            job.setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
        }
        try {
            return scheduler.schedule(job.build()) == JobScheduler.RESULT_SUCCESS;
        } catch (IllegalArgumentException | IllegalStateException | SecurityException unavailable) {
            return false;
        }
    }

    @Override public boolean onStartJob(JobParameters params) {
        UpdateSource source = new UpdateSource(this, true);
        if (!source.prefs.getBoolean(UpdateSource.AUTO, false) || source.network() == null)
            return false;
        active = source;
        new Thread(() -> {
            for (UpdatePolicy.App app : UpdatePolicy.App.values()) {
                if (!source.prefs.getBoolean(UpdateSource.AUTO, false)) break;
                try {
                    if (app == UpdatePolicy.App.OS && Navigation.system(this)) continue;
                    UpdatePolicy.Release release = source.refresh(app);
                    source.prefetch(release);
                    source.checkActive();
                    UpdateAlerts.publish(this, app, release);
                } catch (UpdateSource.RateLimited limit) {
                    break;
                } catch (IOException | RuntimeException failure) {
                    // Keep the last checked metadata and wait for the next scheduled run.
                }
            }
            new Handler(Looper.getMainLooper()).post(() -> {
                if (active != source) return;
                active = null;
                jobFinished(params, false);
            });
        }, "WutUpdateCheck").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        if (active != null) active.stop();
        active = null;
        return false;
    }
}
