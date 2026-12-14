package dev.wut.os;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.NotificationManager;
import android.app.job.JobScheduler;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;

import static dev.wut.os.UpdatePolicy.App.OS;

/** Test APK only. Exercise the target's real notification and installer code with a local next APK. */
public final class SelfUpdate extends Instrumentation {
    private String phase;

    @Override public void onCreate(Bundle extras) {
        super.onCreate(extras);
        phase = extras.getString("phase");
        start();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private UpdatePolicy.Release cache(UpdateSource source) throws Exception {
        MessageDigest hash = UpdatePolicy.sha256();
        File tmp = new File(getTargetContext().getCacheDir(), "next.apk");
        try (InputStream in = getContext().getAssets().open("next.apk");
                FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] block = new byte[16384];
            for (int n; (n = in.read(block)) >= 0;) {
                hash.update(block, 0, n);
                out.write(block, 0, n);
            }
        }
        String next = getTargetContext().getPackageManager()
                .getPackageArchiveInfo(tmp.getPath(), 0).versionName;
        UpdatePolicy.Release release = new UpdatePolicy.Release(OS, "v" + next, false, false,
                OS.url(next), "sha256:" + UpdatePolicy.hex(hash.digest()), tmp.length(), "");
        File file = source.file(release);
        check(file.getParentFile().isDirectory() || file.getParentFile().mkdirs(), "cache directory");
        check(tmp.renameTo(file), "cache candidate");
        source.prefs.edit().putString("OS.version", next).putString("OS.hash", release.hash)
                .putLong("OS.size", release.size).apply();
        return release;
    }

    private void alerts(Context c, UpdateSource source, UpdatePolicy.Release release) {
        SharedPreferences p = source.prefs;
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        check(!p.getBoolean(UpdateSource.AUTO, false) && !p.getBoolean(UpdateAlerts.ENABLED, false),
                "unexpected opt-in");
        UpdateAlerts.publish(c, OS, release);
        check(!p.contains("OS.announced"), "alert without opt-in");
        p.edit().putBoolean(UpdateSource.AUTO, true).putBoolean(UpdateAlerts.ENABLED, true).apply();
        check(UpdateJob.schedule(c) && c.getSystemService(JobScheduler.class).getAllPendingJobs()
                .stream().anyMatch(job -> job.isPeriodic() && job.isPersisted()), "persistent daily job");
        UpdateAlerts.publish(c, OS, release);
        if ("denied".equals(phase)) {
            check(!UpdateAlerts.allowed(c) && !p.contains("OS.announced"), "permission denial ignored");
        } else {
            check(UpdateAlerts.allowed(c), "notifications unavailable");
            for (int i = 0; i < 50 && manager.getActiveNotifications().length == 0; ++i) SystemClock.sleep(100);
            StatusBarNotification[] notices = manager.getActiveNotifications();
            check(notices.length == 1 && notices[0].getNotification().contentIntent.isImmutable()
                    && notices[0].getNotification().contentIntent.isActivity()
                    && UpdateAlerts.CHANNEL.equals(notices[0].getNotification().getChannelId()),
                    "missing or unsafe update notice");
            UpdateAlerts.cancel(c, OS);
            UpdateAlerts.publish(c, OS, release);
            SystemClock.sleep(300);
            check(manager.getActiveNotifications().length == 0, "same release repeated");
        }
        p.edit().putBoolean(UpdateSource.AUTO, false).apply();
        UpdateAlerts.disable(c);
        check(UpdateJob.schedule(c) && c.getSystemService(JobScheduler.class).getAllPendingJobs()
                .isEmpty(), "daily job left active");
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            Context c = getTargetContext();
            UpdateSource source = new UpdateSource(c);
            if ("denied".equals(phase) || "allowed".equals(phase)) {
                alerts(c, source, cache(source));
            } else {
                // Release metadata can expire or change independently of an Android session.
                // Use the committed session and the installed package as the two sources of truth.
                UpdatePolicy.Package installed = UpdateInstall.current(c, OS);
                if ("confirm".equals(phase)) {
                    SharedPreferences p = source.prefs;
                    check(p.getInt(UpdateInstall.SESSION, -1) >= 0, "missing persisted session");
                    check(OS.name().equals(p.getString("product", "")), "unexpected product");
                    check(new UpdatePolicy.Package(OS.id, p.getString("expected", ""),
                            p.getLong("code", -1), p.getString("certificate", "")).matches(installed),
                            "installed version, code or signer differs from committed session");
                }
                Activity center = startActivitySync(new Intent(c, UpdateActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                waitForIdleSync();
                if ("stage".equals(phase)) {
                    check(c.getPackageManager().canRequestPackageInstalls(), "source not allowed");
                    UpdatePolicy.Release release = source.cached(OS);
                    check(release != null, "missing staged release");
                    UpdatePolicy.Offer offer = new UpdatePolicy.Offer(OS, release, installed);
                    check(source.prefs.edit().remove("OS.version").commit(), "expire release metadata");
                    UpdateInstall.stage(c, source, offer, source.download(release, ignored -> {}));
                    // The host confirms in Android. The package replacement kills this process.
                    SystemClock.sleep(120000);
                    throw new AssertionError("self replacement timed out");
                }
                check("confirm".equals(phase) && source.cached(OS) == null
                        && !source.prefs.contains(UpdateInstall.SESSION)
                        && source.prefs.getLong("OS.floor", 0) == installed.code,
                        "post-replacement reconciliation");
                runOnMainSync(center::finish);
            }
            result.putString("stream", "Self-update " + phase + " passed");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
