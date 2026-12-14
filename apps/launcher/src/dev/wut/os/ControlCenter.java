package dev.wut.os;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Date;

import static dev.wut.os.Ui.*;

/** Home-only controls. Android owns the global shade, settings and device state. */
final class ControlCenter {
    private final Activity home;
    private final LockStatus status;
    private TextView handle;
    private TextView summary;
    private Dialog panel;
    private boolean started;
    private ConnectivityManager.NetworkCallback changes;

    private void listen() {
        if (!started || !showing() || changes != null) return;
        ConnectivityManager manager = home.getSystemService(ConnectivityManager.class);
        if (manager == null) return;
        changes = new ConnectivityManager.NetworkCallback() {
            @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                if (changes == this) refresh();
            }
            @Override public void onLost(Network network) {
                if (changes == this) refresh();
            }
        };
        try {
            manager.registerDefaultNetworkCallback(changes, new Handler(Looper.getMainLooper()));
        } catch (RuntimeException restricted) {
            changes = null; // Battery and clock broadcasts still refresh the summary.
        }
    }

    private void detachNetwork() {
        if (changes == null) return;
        try {
            home.getSystemService(ConnectivityManager.class).unregisterNetworkCallback(changes);
        } catch (IllegalArgumentException | SecurityException unavailable) {
            // Already removed by Android.
        }
        changes = null;
    }

    ControlCenter(Activity home) {
        this.home = home;
        status = new LockStatus(home, this::refresh);
    }

    void start() {
        started = true;
        status.start();
        listen();
        refresh();
    }

    void stop() { started = false; detachNetwork(); status.stop(); }
    void detach() { handle = null; }
    boolean showing() { return panel != null && panel.isShowing(); }
    void close() { if (panel != null) panel.dismiss(); }

    private int px(int value) { return dp(home, value); }

    View handle() {
        handle = text(home, "", 14, Color.WHITE);
        handle.setId(R.id.control_toggle);
        handle.setGravity(Gravity.CENTER);
        handle.setSingleLine();
        handle.setAutoSizeTextTypeUniformWithConfiguration(11, 16, 1, TypedValue.COMPLEX_UNIT_SP);
        handle.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_battery, 0, R.drawable.ic_expand, 0);
        handle.setCompoundDrawableTintList(ColorStateList.valueOf(MINT));
        handle.setBackground(ripple(home, 0x88101627, 24));
        handle.setPadding(px(7), 0, px(7), 0);
        handle.setFocusable(true);
        handle.setOnClickListener(v -> show());
        refresh();
        return handle;
    }

    private void refresh() {
        if (handle != null) {
            int level = status.percent;
            handle.setText(level >= 0 ? home.getString(R.string.lock_battery, level) : "");
            String label = home.getString(R.string.control_open);
            if (level >= 0) label = home.getString(R.string.lock_separator, label,
                    home.getString(R.string.control_level, level));
            handle.setContentDescription(label);
        }
        if (summary != null) {
            String time = DateFormat.getTimeFormat(home).format(new Date());
            String info = status.summary(false);
            summary.setText(info.isEmpty() ? time : home.getString(R.string.lock_separator, time, info));
        }
    }

    void show() {
        if (showing() || home.isFinishing() || home.isDestroyed()) return;
        Dialog dialog = new Dialog(home);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setTitle(R.string.control_title);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        window.setWindowAnimations(0);

        ScrollView sheet = new ScrollView(home);
        sheet.setBackground(round(home, bg(home), 28));
        sheet.setClipToOutline(true);
        LinearLayout body = column(home);
        body.setPadding(px(14), px(12), px(14), px(16));
        sheet.addView(body, MATCH, WRAP);
        LinearLayout title = new LinearLayout(home);
        title.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = text(home, home.getString(R.string.control_title), 22, ink(home));
        heading.setPadding(px(6), 0, 0, 0);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        title.addView(heading, new LinearLayout.LayoutParams(0, WRAP, 1));
        title.addView(icon(home, R.drawable.ic_close, R.string.lock_close, ink(home), surface(home),
                v -> dialog.dismiss()), px(48), px(48));
        body.addView(title, MATCH, WRAP);
        TextView state = text(home, "", 14, muted(home));
        state.setPadding(px(6), px(4), px(6), px(12));
        body.addView(state, MATCH, WRAP);

        boolean all = Build.VERSION.SDK_INT >= 33;
        TextView[] shortcuts = {
            tile(R.drawable.ic_wifi, R.string.lock_wifi,
                    () -> settings(Build.VERSION.SDK_INT >= 29 ? Settings.Panel.ACTION_WIFI : null,
                            new Intent(Settings.ACTION_WIFI_SETTINGS))),
            tile(R.drawable.ic_bluetooth, R.string.control_bluetooth,
                    () -> settings(null, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))),
            tile(R.drawable.ic_brightness, R.string.control_brightness,
                    () -> settings(null, new Intent(Settings.ACTION_DISPLAY_SETTINGS))),
            tile(R.drawable.ic_sound, R.string.sound,
                    () -> settings(Build.VERSION.SDK_INT >= 29 ? Settings.Panel.ACTION_VOLUME : null,
                            new Intent(Settings.ACTION_SOUND_SETTINGS))),
            tile(R.drawable.ic_notifications, all ? R.string.control_notifications : R.string.control_app_notifications,
                    () -> settings(Build.VERSION.SDK_INT >= 33 ? Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS : null,
                            new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, home.getPackageName()))),
            tile(R.drawable.ic_update, R.string.updates_title, () -> UpdateActivity.open(home)),
            tile(R.drawable.ic_recents, R.string.recents_title, () -> Navigation.recents(home)),
            tile(R.drawable.ic_tune, R.string.settings,
                    () -> home.startActivity(new Intent(home, SettingsActivity.class)))
        };
        int width = Math.max(1, Math.min(560, home.getResources().getConfiguration().screenWidthDp - 24));
        int columns = width >= 300 * home.getResources().getConfiguration().fontScale ? 2 : 1;
        for (int i = 0; i < shortcuts.length; i += columns) {
            LinearLayout row = new LinearLayout(home);
            for (int col = 0; col < columns && i + col < shortcuts.length; col++) {
                LinearLayout.LayoutParams item = new LinearLayout.LayoutParams(0, MATCH, 1);
                item.setMargins(px(4), px(4), px(4), px(4));
                row.addView(shortcuts[i + col], item);
            }
            body.addView(row, MATCH, WRAP);
        }
        TextView hint = text(home, home.getString(R.string.control_hint), 14, muted(home));
        hint.setPadding(px(6), px(12), px(6), px(4));
        body.addView(hint, MATCH, WRAP);
        panel = dialog;
        summary = state;
        refresh();
        dialog.setContentView(sheet);
        dialog.setOnDismissListener(d -> {
            if (panel == dialog) {
                detachNetwork();
                panel = null;
                summary = null;
            }
        });
        window.setLayout(px(width), WRAP);
        dialog.show();
        listen();
        int duration = Motion.duration(home);
        if (duration > 0 && prefs(home).getInt("performance", 1) != 0) {
            sheet.setTranslationY(-px(24));
            sheet.setAlpha(.8f);
            sheet.animate().translationY(0f).alpha(1f).setDuration(duration).start();
        }
    }

    private TextView tile(int image, int label, Runnable action) {
        TextView tile = button(home, home.getString(label), v -> {
            close();
            action.run();
        });
        tile.setMinHeight(px(84));
        tile.setTextColor(ink(home));
        tile.setCompoundDrawablesRelativeWithIntrinsicBounds(0, image, 0, 0);
        tile.setCompoundDrawableTintList(ColorStateList.valueOf(accent(home)));
        tile.setCompoundDrawablePadding(px(6));
        return tile;
    }

    private void settings(String preferred, Intent fallback) {
        if (preferred != null) {
            try {
                home.startActivity(new Intent(preferred));
                return;
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                // Some Android builds omit the inline panels or the all-apps screen.
            }
        }
        SettingsActivity.open(home, fallback);
    }
}
