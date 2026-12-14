package dev.wut.os;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Local presentation settings. None of these values alter Android keyguard or Doze. */
public final class LockSettingsActivity extends Activity {
    enum Choice {
        WALLPAPER(R.string.lock_wallpaper, R.array.wallpapers),
        POSITION(R.string.lock_position, R.array.lock_positions),
        FORMAT(R.string.lock_format, R.array.lock_formats),
        SIZE(R.string.lock_size, R.array.lock_sizes),
        FACE(R.string.lock_face, R.array.lock_faces),
        COLOR(R.string.lock_color, R.array.lock_colors),
        SPEED(R.string.lock_speed, R.array.lock_speeds),
        AFTER(R.string.lock_after, R.array.lock_returns),
        SCHEDULE(R.string.lock_schedule, R.array.lock_schedules);

        final int title, labels;
        Choice(int title, int labels) {
            this.title = title;
            this.labels = labels;
        }

        int value(Context context) {
            if (this == SPEED) return Motion.level(context);
            return Ui.prefs(context).getInt("preview." + name(), 0);
        }

        void select(Context context, int i) {
            if (this == SPEED) Motion.setLevel(context, i);
            else Ui.prefs(context).edit().putInt("preview." + name(), i).apply();
        }
    }

    enum Toggle {
        SAMPLE(R.string.lock_sample, false),
        SLEEP_AOD(R.string.lock_sleep_aod, false),
        WAKE(R.string.lock_wake_animation, true),
        SLEEP(R.string.lock_sleep_animation, true),
        EXIT(R.string.lock_unlock_animation, true),
        DOUBLE_WAKE(R.string.lock_double_wake, true),
        DOUBLE_SLEEP(R.string.lock_double_sleep, false);

        final int title;
        final boolean initial;

        Toggle(int title, boolean initial) {
            this.title = title;
            this.initial = initial;
        }

        boolean enabled(Context context) {
            return Ui.prefs(context).getBoolean("preview." + name(), initial);
        }
    }

    private LinearLayout content;
    private AlertDialog picker;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        content = Ui.page(this, getString(R.string.lock_settings_title));
        note(R.string.lock_settings_notice);
        content.addView(Ui.button(this, getString(R.string.lock_open),
                v -> startActivity(new Intent(this, LockActivity.class))));

        heading(R.string.lock_personalize);
        choice(Choice.WALLPAPER);
        choice(Choice.POSITION);
        choice(Choice.FORMAT);
        choice(Choice.SIZE);
        choice(Choice.FACE);
        choice(Choice.COLOR);
        toggle(Toggle.SAMPLE);

        heading(R.string.lock_transitions);
        choice(Choice.SPEED);
        toggle(Toggle.WAKE);
        toggle(Toggle.SLEEP);
        toggle(Toggle.EXIT);
        choice(Choice.AFTER);
        toggle(Toggle.DOUBLE_SLEEP);
        toggle(Toggle.DOUBLE_WAKE);

        heading(R.string.lock_ambient);
        toggle(Toggle.SLEEP_AOD);
        choice(Choice.SCHEDULE);
        note(R.string.lock_ambient_notice);
        heading(R.string.lock_android);
        note(R.string.lock_unsupported);
    }

    @Override protected void onDestroy() {
        if (picker != null) picker.dismiss();
        super.onDestroy();
    }

    private void heading(int title) {
        TextView text = Ui.text(this, getString(title), 19, Ui.ink(this));
        text.setPadding(0, dp(24), 0, dp(8));
        content.addView(text);
    }

    private void note(int label) {
        TextView text = Ui.text(this, getString(label), 14, Ui.muted(this));
        text.setPadding(0, dp(4), 0, dp(14));
        content.addView(text);
    }

    private void choice(Choice setting) {
        String[] labels = getResources().getStringArray(setting.labels);
        if (setting == Choice.WALLPAPER) {
            String[] choices = new String[labels.length + 1];
            choices[0] = getString(R.string.lock_follow_home);
            System.arraycopy(labels, 0, choices, 1, labels.length);
            labels = choices;
        }
        final String[] options = labels;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(10), dp(16), dp(10));
        row.setBackground(Ui.ripple(this, Ui.surface(this), 18));
        row.setFocusable(true);
        TextView name = Ui.text(this, getString(setting.title), 16, Ui.ink(this));
        TextView value = Ui.text(this, labels[setting.value(this)], 14, Ui.muted(this));
        row.addView(name);
        row.addView(value);
        row.setOnClickListener(v -> picker = new AlertDialog.Builder(this)
                .setTitle(setting.title)
                .setSingleChoiceItems(options, setting.value(this), (dialog, index) -> {
                    setting.select(this, index);
                    value.setText(options[index]);
                    dialog.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null).show());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(4);
        content.addView(row, params);
    }

    private void toggle(Toggle setting) {
        Switch control = new Switch(this);
        control.setText(setting.title);
        control.setChecked(setting.enabled(this));
        control.setTextColor(Ui.ink(this));
        control.setTextSize(16);
        control.setMinHeight(dp(56));
        control.setSwitchPadding(dp(12));
        control.setGravity(Gravity.CENTER_VERTICAL);
        int[][] states = {{android.R.attr.state_checked}, {}};
        control.setThumbTintList(new ColorStateList(states,
                new int[]{Ui.accent(this), Ui.muted(this)}));
        control.setTrackTintList(new ColorStateList(states,
                new int[]{Ui.dark(this) ? 0xff316a60 : 0xff9bcfc2,
                        Ui.dark(this) ? 0xff414854 : 0xffc8cfd6}));
        control.setOnCheckedChangeListener((v, checked) ->
                Ui.prefs(this).edit().putBoolean("preview." + setting.name(), checked).apply());
        content.addView(control, new LinearLayout.LayoutParams(-1, -2));
    }

    private int dp(int n) { return Ui.dp(this, n); }
}
