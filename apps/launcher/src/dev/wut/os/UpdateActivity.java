package dev.wut.os;

import static dev.wut.os.UpdatePolicy.App;
import static dev.wut.os.UpdatePolicy.Package;
import static dev.wut.os.UpdatePolicy.Release;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.text.DateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Foreground update center. Opening this screen is local. Only the user's actions start requests. */
public final class UpdateActivity extends Activity {
    private static WeakReference<UpdateActivity> visible = new WeakReference<>(null);
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ArrayDeque<App> queue = new ArrayDeque<>();
    private UpdateSource local, active;
    private SharedPreferences prefs;
    private LinearLayout page;
    private TextView message;
    private ProgressBar progress;
    private Release afterPermission;
    private AlertDialog dialog;
    private ConnectivityManager.NetworkCallback reconnect;
    private String result = "";

    public static void open(Activity activity) {
        activity.startActivity(new Intent(activity, UpdateActivity.class));
    }

    public static void browser(Activity activity) {
        activity.startActivity(new Intent(activity, UpdateActivity.class)
                .putExtra("browserFirst", true));
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        local = new UpdateSource(this);
        prefs = local.prefs;
        page = Ui.page(this, getString(R.string.updates_title));
    }

    @Override protected void onResume() {
        super.onResume();
        visible = new WeakReference<>(this);
        if (afterPermission != null) {
            Release release = afterPermission;
            afterPermission = null;
            if (getPackageManager().canRequestPackageInstalls()) begin(release.app, release);
            else stop(R.string.updates_declined);
        } else if (active == null) {
            reconcile();
        }
    }

    @Override protected void onPause() {
        if (visible.get() == this) visible.clear();
        super.onPause();
    }

    @Override protected void onStop() {
        disconnectListener();
        if (active != null) stop(R.string.updates_paused);
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        worker.shutdownNow();
        super.onDestroy();
    }

    private String title(App app) {
        return getString(app == App.BROWSER ? R.string.updates_browser : R.string.updates_os);
    }

    private int dp(int n) { return Ui.dp(this, n); }

    private TextView line(LinearLayout parent, String value, int sp, int color) {
        TextView view = Ui.text(this, value, sp, color);
        view.setPadding(0, dp(4), 0, dp(4));
        parent.addView(view);
        return view;
    }

    private void button(LinearLayout parent, int label, Runnable task) {
        parent.addView(Ui.button(this, getString(label), v -> task.run()));
    }

    private void render() {
        page.removeAllViews();
        if (!result.isEmpty()) line(page, result, 16, Ui.accent(this));
        line(page, getString(R.string.updates_notice), 14, Ui.muted(this));
        boolean first = getIntent().getBooleanExtra("browserFirst", false);
        if (first) card(App.BROWSER);
        button(page, R.string.updates_check, this::check);
        boolean any = false;
        for (App app : App.values()) {
            Release stable = local.cached(app);
            Package installed = UpdateInstall.current(this, app);
            if (stable != null && installed != null && UpdatePolicy.available(stable, installed))
                any = true;
        }
        if (any) button(page, R.string.updates_all, this::all);
        option(UpdateSource.WIFI, R.string.updates_wifi);
        option(UpdateSource.AUTO, R.string.updates_auto);
        if (prefs.getBoolean(UpdateSource.AUTO, false)) {
            option(UpdateSource.PREFETCH, R.string.updates_prefetch);
        }
        line(page, getString(R.string.updates_daily), 13, Ui.muted(this));
        card(App.OS);
        if (!first) card(App.BROWSER);
        line(page, getString(R.string.updates_scope), 14, Ui.muted(this));
    }

    private void option(String key, int title) {
        Switch control = new Switch(this);
        control.setTextColor(Ui.ink(this));
        control.setText(title);
        control.setTextSize(16);
        control.setMinHeight(dp(52));
        control.setGravity(Gravity.CENTER_VERTICAL);
        control.setSwitchPadding(dp(12));
        control.setChecked(prefs.getBoolean(key, false));
        control.setOnCheckedChangeListener((view, checked) -> {
            SharedPreferences.Editor edit = prefs.edit().putBoolean(key, checked);
            if (UpdateSource.AUTO.equals(key) && !checked) edit.remove(UpdateSource.PREFETCH);
            edit.apply();
            if (!UpdateJob.schedule(this) && prefs.getBoolean(UpdateSource.AUTO, false)) {
                prefs.edit().putBoolean(UpdateSource.AUTO, false).apply();
                stop(R.string.updates_schedule_failed);
            } else if (UpdateSource.AUTO.equals(key)) {
                render();
            }
        });
        page.addView(control, new LinearLayout.LayoutParams(-1, -2));
    }

    private void card(App app) {
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.round(this, Ui.surface(this), 22));
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        lp.bottomMargin = dp(8);
        page.addView(card, lp);
        line(card, title(app), 20, Ui.ink(this));
        if (app == App.OS) line(card, getString(R.string.updates_bundle), 13, Ui.muted(this));
        Package installed = UpdateInstall.current(this, app);
        line(card, installed == null ? getString(R.string.updates_missing)
                : getString(R.string.updates_current, installed.version, installed.code),
                15, Ui.ink(this));
        Release release = local.cached(app);
        long checked = prefs.getLong(app + ".checked", 0);
        if (release != null) {
            line(card, getString(R.string.updates_latest, release.version,
                    Formatter.formatShortFileSize(this, release.size)), 15, Ui.ink(this));
        } else {
            line(card, getString(checked == 0 ? R.string.updates_untested : R.string.updates_none),
                    14, Ui.muted(this));
        }
        if (checked != 0) line(card, getString(R.string.updates_checked,
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(new Date(checked))), 13, Ui.muted(this));
        if (release != null) {
            button(card, R.string.updates_notes, () -> notes(release));
        }
        if (!UpdatePolicy.trusted(app, installed)) {
            line(card, getString(R.string.updates_untrusted), 14, Ui.muted(this));
        } else if (release != null && !UpdatePolicy.available(release, installed)) {
            line(card, getString(R.string.updates_current_ok), 14, Ui.accent(this));
        } else if (release != null || installed == null) {
            int label = installed == null ? R.string.updates_get : R.string.updates_update;
            if (release != null && local.file(release).length() > 0) {
                long bytes = local.file(release).length();
                if (bytes < release.size) {
                    label = R.string.updates_resume;
                    line(card, getString(R.string.updates_saved, bytes * 100 / release.size),
                            14, Ui.muted(this));
                } else label = R.string.updates_install;
            }
            button(card, label, () -> {
                queue.clear();
                begin(app, null);
            });
        }
    }

    private void notes(Release release) {
        String body = release.notes.isEmpty() ? getString(R.string.updates_no_notes) : release.notes;
        dialog = new AlertDialog.Builder(this).setTitle(title(release.app) + " " + release.version)
                .setMessage(body + "\n\nSHA-256\n" + release.hash)
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private UpdateSource start(String description, int cancel) {
        disconnectListener();
        page.removeAllViews();
        message = line(page, description, 18, Ui.ink(this));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        page.addView(progress, new LinearLayout.LayoutParams(-1, dp(24)));
        button(page, cancel, () -> stop(R.string.updates_paused));
        active = new UpdateSource(this);
        return active;
    }

    private void stop(int label) {
        disconnectListener();
        if (active != null) active.stop();
        active = null;
        queue.clear();
        result = getString(label);
        render();
    }

    private void check() {
        UpdateSource source = start(getString(R.string.updates_checking), android.R.string.cancel);
        worker.execute(() -> {
            int state = R.string.updates_done;
            for (App app : App.values()) {
                try {
                    source.refresh(app);
                } catch (SecurityException unverified) {
                    state = R.string.updates_rejected;
                } catch (IOException | RuntimeException error) {
                    state = networkMessage(source);
                }
            }
            final int report = state;
            runOnUiThread(() -> {
                if (active == source) stop(report);
            });
        });
    }

    private int networkMessage(UpdateSource source) {
        return source.network() == null && prefs.getBoolean(UpdateSource.WIFI, false)
                ? R.string.updates_wifi_wait : R.string.updates_failed;
    }

    private void all() {
        queue.clear();
        // Browser first. A successful self-update can replace this process.
        for (App app : App.values()) {
            Release release = local.cached(app);
            Package current = UpdateInstall.current(this, app);
            if (release != null && current != null && UpdatePolicy.available(release, current))
                queue.add(app);
        }
        if (queue.isEmpty()) render();
        else begin(queue.removeFirst(), null);
    }

    private void begin(App app, Release approved) {
        Release previous = local.cached(app);
        UpdateSource source = start(getString(R.string.updates_preparing, title(app)),
                R.string.updates_pause);
        worker.execute(() -> {
            try {
                Release release = approved != null ? approved : source.refresh(app);
                if (release == null) {
                    finishTask(source, R.string.updates_none);
                    return;
                }
                if (previous != null && !previous.hash.equals(release.hash)) {
                    finishTask(source, R.string.updates_changed);
                    return;
                }
                if (!UpdatePolicy.available(release, UpdateInstall.current(this, app))) {
                    finishTask(source, R.string.updates_unavailable);
                    return;
                }
                File apk = source.download(release, percent -> runOnUiThread(() -> {
                    if (active != source) return;
                    progress.setIndeterminate(false);
                    progress.setProgress(percent);
                    message.setText(getString(R.string.updates_progress, title(app), percent));
                }));
                source.checkActive();
                UpdateInstall.inspect(this, release, apk);
                if (!getPackageManager().canRequestPackageInstalls()) {
                    runOnUiThread(() -> {
                        if (active == source) permission(release);
                    });
                    return;
                }
                UpdateInstall.stage(this, source, release, apk);
                runOnUiThread(() -> {
                    if (active != source) return;
                    active = null;
                    if (visible.get() == this) reconcile();
                });
            } catch (SecurityException rejected) {
                finishTask(source, R.string.updates_rejected);
            } catch (IOException io) {
                runOnUiThread(() -> {
                    if (active != source) return;
                    if (source.network() == null) waitForNetwork(app);
                    else stop(R.string.updates_failed);
                });
            } catch (RuntimeException failed) {
                finishTask(source, R.string.updates_failed);
            }
        });
    }

    private void finishTask(UpdateSource source, int text) {
        runOnUiThread(() -> {
            if (active == source) stop(text);
        });
    }

    private void waitForNetwork(App app) {
        message.setText(prefs.getBoolean(UpdateSource.WIFI, false)
                ? R.string.updates_wifi_wait : R.string.updates_disconnected);
        ConnectivityManager manager = getSystemService(ConnectivityManager.class);
        if (manager == null) {
            stop(R.string.updates_failed);
            return;
        }
        reconnect = new ConnectivityManager.NetworkCallback() {
            @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                runOnUiThread(() -> {
                    if (reconnect == this && visible.get() == UpdateActivity.this
                            && local.network() != null) begin(app, null);
                });
            }
        };
        try {
            manager.registerDefaultNetworkCallback(reconnect);
        } catch (RuntimeException unavailable) {
            reconnect = null;
            stop(R.string.updates_failed);
        }
    }

    private void disconnectListener() {
        if (reconnect == null) return;
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(reconnect);
        reconnect = null;
    }

    private void permission(Release release) {
        active = null;
        dialog = new AlertDialog.Builder(this).setTitle(R.string.updates_permission)
                .setMessage(getString(R.string.updates_explain, title(release.app), release.version))
                .setNegativeButton(android.R.string.cancel, (d, i) -> stop(R.string.updates_declined))
                .setOnCancelListener(d -> stop(R.string.updates_declined))
                .setPositiveButton(R.string.updates_settings, (d, i) -> {
                    afterPermission = release;
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + getPackageName())));
                    } catch (ActivityNotFoundException | SecurityException unavailable) {
                        afterPermission = null;
                        stop(R.string.updates_declined);
                    }
                }).show();
    }

    static boolean confirm(Intent prompt) {
        UpdateActivity activity = visible.get();
        if (activity == null || activity.isFinishing()) return false;
        try {
            activity.startActivity(prompt);
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    static void report() {
        UpdateActivity activity = visible.get();
        if (activity != null && activity.active == null) activity.reconcile();
    }

    private void reconcile() {
        int id = prefs.getInt(UpdateInstall.SESSION, -1);
        if (id < 0) {
            render();
            return;
        }
        App app = App.valueOf(prefs.getString("product", App.OS.name()));
        if (UpdateInstall.installed(this, app)) {
            UpdateInstall.clear(prefs);
            result = getString(R.string.updates_confirmed, title(app));
            if (!queue.isEmpty()) begin(queue.removeFirst(), null);
            else render();
        } else if (prefs.getInt(UpdateInstall.STATUS, UpdateInstall.WAITING)
                == UpdateInstall.WAITING
                && getPackageManager().getPackageInstaller().getSessionInfo(id) != null) {
            page.removeAllViews();
            line(page, getString(R.string.updates_waiting), 16, Ui.ink(this));
            button(page, android.R.string.cancel, () -> {
                UpdateInstall.abandon(this, id);
                UpdateInstall.clear(prefs);
                stop(R.string.updates_declined);
            });
        } else {
            UpdateInstall.clear(prefs);
            stop(R.string.updates_not_installed);
        }
    }
}
