package dev.wut.os;

import static dev.wut.os.UpdatePolicy.App;
import static dev.wut.os.UpdatePolicy.Offer;
import static dev.wut.os.UpdatePolicy.Package;
import static dev.wut.os.UpdatePolicy.Release;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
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
    private final ArrayDeque<Offer> queue = new ArrayDeque<>();
    private UpdateSource local, active;
    private SharedPreferences prefs;
    private LinearLayout page;
    private TextView message;
    private ProgressBar progress;
    private Offer afterPermission, waitingForNetwork;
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
        for (App app : App.values()) UpdateAlerts.cancel(this, app);
        if (afterPermission != null) {
            Offer offer = afterPermission;
            afterPermission = null;
            if (getPackageManager().canRequestPackageInstalls()) begin(offer);
            else stop(R.string.updates_declined);
        } else if (waitingForNetwork != null) {
            resumeIfConnected();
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

    private Offer offer(App app) {
        return new Offer(app, local.cached(app), UpdateInstall.current(this, app));
    }

    private void render() {
        page.removeAllViews();
        if (!result.isEmpty()) line(page, result, 16, Ui.accent(this));
        line(page, getString(R.string.updates_notice), 14, Ui.muted(this));
        boolean first = getIntent().getBooleanExtra("browserFirst", false);
        Offer browser = offer(App.BROWSER);
        Offer os = Navigation.system(this) ? null : offer(App.OS);
        if (first) card(browser);
        button(page, R.string.updates_check, this::check);
        if (browser.canUpdate() || (os != null && os.canUpdate())) {
            button(page, R.string.updates_all, () -> {
                queue.clear();
                // Browser first. A successful self-update can replace this process.
                if (browser.canUpdate()) queue.add(browser);
                if (os != null && os.canUpdate()) queue.add(os);
                begin(queue.removeFirst());
            });
        }
        option(UpdateSource.WIFI, R.string.updates_wifi);
        option(UpdateSource.AUTO, R.string.updates_auto);
        if (prefs.getBoolean(UpdateSource.AUTO, false)) {
            option(UpdateSource.PREFETCH, R.string.updates_prefetch);
            option(UpdateAlerts.ENABLED, R.string.updates_alerts);
            if (!UpdateAlerts.allowed(this)) {
                line(page, getString(R.string.updates_alerts_off), 14, Ui.muted(this));
                button(page, R.string.updates_settings, () -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                    } catch (ActivityNotFoundException | SecurityException unavailable) {
                        stop(R.string.unavailable);
                    }
                });
            }
        }
        line(page, getString(R.string.updates_daily), 13, Ui.muted(this));
        if (os != null) card(os);
        else line(page, getString(R.string.updates_system), 14, Ui.muted(this));
        if (!first) card(browser);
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
        control.setChecked(prefs.getBoolean(key, false)
                && (!UpdateAlerts.ENABLED.equals(key) || UpdateAlerts.allowed(this)));
        control.setOnCheckedChangeListener((view, checked) -> {
            if (UpdateAlerts.ENABLED.equals(key)) {
                if (!checked) UpdateAlerts.disable(this);
                else if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 84);
                    return;
                } else if (UpdateAlerts.allowed(this)) {
                    prefs.edit().putBoolean(key, true).apply();
                }
                render();
                return;
            }
            SharedPreferences.Editor edit = prefs.edit().putBoolean(key, checked);
            if (UpdateSource.AUTO.equals(key) && !checked) edit.remove(UpdateSource.PREFETCH);
            edit.apply();
            if (UpdateSource.AUTO.equals(key) && !checked) UpdateAlerts.disable(this);
            if (!UpdateJob.schedule(this) && prefs.getBoolean(UpdateSource.AUTO, false)) {
                prefs.edit().putBoolean(UpdateSource.AUTO, false).remove(UpdateSource.PREFETCH).apply();
                UpdateAlerts.disable(this);
                stop(R.string.updates_schedule_failed);
            } else if (UpdateSource.AUTO.equals(key)) {
                render();
            }
        });
        page.addView(control, new LinearLayout.LayoutParams(-1, -2));
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != 84) return;
        if (results.length == 1 && results[0] == PackageManager.PERMISSION_GRANTED
                && prefs.getBoolean(UpdateSource.AUTO, false) && UpdateAlerts.allowed(this)) {
            prefs.edit().putBoolean(UpdateAlerts.ENABLED, true).apply();
        } else UpdateAlerts.disable(this);
        if (active == null && prefs.getInt(UpdateInstall.SESSION, -1) < 0) render();
    }

    private void card(Offer offer) {
        App app = offer.app;
        LinearLayout card = Ui.column(this);
        card.setBackground(Ui.round(this, Ui.surface(this), 22));
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        lp.bottomMargin = dp(8);
        page.addView(card, lp);
        line(card, title(app), 20, Ui.ink(this));
        if (app == App.OS) line(card, getString(R.string.updates_bundle), 13, Ui.muted(this));
        Package installed = offer.installed;
        line(card, installed == null ? getString(R.string.updates_missing)
                : getString(R.string.updates_current, installed.version, installed.code),
                15, Ui.ink(this));
        Release release = offer.release;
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
                begin(offer);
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

    private void rateLimited(UpdateSource source, UpdateSource.RateLimited limit) {
        runOnUiThread(() -> {
            if (active != source) return;
            String time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
                    .format(new Date(limit.until));
            stop(getString(R.string.updates_limited, time));
        });
    }

    private void stop(int label) { stop(getString(label)); }

    private void stop(String status) {
        disconnectListener();
        if (active != null) active.stop();
        active = null;
        queue.clear();
        result = status;
        render();
    }

    private void check() {
        UpdateSource source = start(getString(R.string.updates_checking), android.R.string.cancel);
        worker.execute(() -> {
            int state = R.string.updates_done;
            for (App app : App.values()) {
                try {
                    if (app == App.OS && Navigation.system(this)) continue;
                    source.refresh(app);
                } catch (UpdateSource.RateLimited limit) {
                    rateLimited(source, limit);
                    return;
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

    private void begin(Offer offer) {
        App app = offer.app;
        UpdateSource source = start(getString(R.string.updates_preparing, title(app)),
                R.string.updates_pause);
        worker.execute(() -> {
            Offer attempt = offer;
            try {
                // Also revalidate after Settings or a network change.
                Release release = source.refresh(app);
                if (release == null) {
                    finishTask(source, R.string.updates_none);
                    return;
                }
                Offer selected = offer.refreshed(release);
                if (selected == null) {
                    finishTask(source, R.string.updates_changed);
                    return;
                }
                attempt = selected;
                if (!selected.stillEligible(UpdateInstall.current(this, app))) {
                    finishTask(source, R.string.updates_unavailable);
                    return;
                }
                File apk = source.download(release, percent -> runOnUiThread(() -> {
                    if (active != source) return;
                    progress.setIndeterminate(false);
                    progress.setProgress(percent);
                    message.setText(getString(R.string.updates_progress, title(app), percent));
                }));
                // Never resubmit an installer operation as a connectivity retry.
                attempt = null;
                source.checkActive();
                if (!getPackageManager().canRequestPackageInstalls()) {
                    UpdateInstall.inspect(this, selected, apk);
                    runOnUiThread(() -> {
                        if (active == source) permission(selected);
                    });
                    return;
                }
                UpdateInstall.stage(this, source, selected, apk);
                runOnUiThread(() -> {
                    if (active != source) return;
                    active = null;
                    if (visible.get() == this) reconcile();
                });
            } catch (UpdateSource.RateLimited limit) {
                rateLimited(source, limit);
            } catch (SecurityException rejected) {
                finishTask(source, R.string.updates_rejected);
            } catch (IOException io) {
                Offer retry = attempt;
                runOnUiThread(() -> {
                    if (active != source) return;
                    if (retry != null && source.needsReconnect()) waitForNetwork(retry);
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

    private void waitForNetwork(Offer offer) {
        message.setText(prefs.getBoolean(UpdateSource.WIFI, false)
                ? R.string.updates_wifi_wait : R.string.updates_disconnected);
        ConnectivityManager manager = getSystemService(ConnectivityManager.class);
        if (manager == null) {
            stop(R.string.updates_failed);
            return;
        }
        waitingForNetwork = offer;
        reconnect = new ConnectivityManager.NetworkCallback() {
            @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                runOnUiThread(() -> {
                    if (reconnect == this) resumeIfConnected();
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

    private void resumeIfConnected() {
        if (waitingForNetwork != null && visible.get() == this && local.network() != null)
            begin(waitingForNetwork);
    }

    private void disconnectListener() {
        waitingForNetwork = null;
        if (reconnect == null) return;
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(reconnect);
        reconnect = null;
    }

    private void permission(Offer offer) {
        Release release = offer.release;
        active = null;
        dialog = new AlertDialog.Builder(this).setTitle(R.string.updates_permission)
                .setMessage(getString(R.string.updates_explain, title(release.app), release.version))
                .setNegativeButton(android.R.string.cancel, (d, i) -> stop(R.string.updates_declined))
                .setOnCancelListener(d -> stop(R.string.updates_declined))
                .setPositiveButton(R.string.updates_settings, (d, i) -> {
                    afterPermission = offer;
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
            UpdateAlerts.cancel(this, app);
            result = getString(R.string.updates_confirmed, title(app));
            if (!queue.isEmpty()) begin(queue.removeFirst());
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
