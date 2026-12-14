package dev.wut.os;

import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import static dev.wut.os.Ui.*;

public final class SettingsActivity extends Activity {
    private LinearLayout page;
    private final List<TextView> entries = new ArrayList<>();
    private final List<View> headings = new ArrayList<>();
    private TextView empty, homeRow;

    static void open(Activity a, Intent intent) {
        try { a.startActivity(intent); }
        catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(a, R.string.unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    static boolean isHome(Activity a) {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = a.getSystemService(RoleManager.class);
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME))
                return roles.isRoleHeld(RoleManager.ROLE_HOME);
        }
        android.content.pm.ResolveInfo home = a.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        return home != null && home.activityInfo != null && a.getPackageName().equals(home.activityInfo.packageName);
    }

    static void chooseHome(Activity a) {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = a.getSystemService(RoleManager.class);
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME)
                    && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                try {
                    a.startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 50);
                    return;
                } catch (ActivityNotFoundException | SecurityException ignored) { /* OEM fallback */ }
            }
        }
        open(a, new Intent(Settings.ACTION_HOME_SETTINGS));
    }

    static EditText search(Activity a, int hint, java.util.function.Consumer<String> callback) {
        EditText input = new EditText(a);
        input.setHint(hint);
        input.setTextSize(16);
        input.setSingleLine();
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTextColor(ink(a));
        input.setHintTextColor(muted(a));
        int p = dp(a, 16);
        input.setPadding(p, dp(a, 8), p, dp(a, 8));
        input.setMinHeight(dp(a, 52));
        input.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        input.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(muted(a)));
        input.setCompoundDrawablePadding(dp(a, 12));
        input.setBackground(round(a, surface(a), 28));
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) { callback.accept(s.toString()); }
            public void afterTextChanged(Editable e) {}
        });
        return input;
    }

    private void group(int id) {
        TextView t = text(this, getString(id), 14, accent(this));
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(this, 10), dp(this, 24), 0, dp(this, 8));
        headings.add(t);
        page.addView(t);
    }

    private void row(int title, String value, Runnable action) {
        String name = getString(title);
        TextView t = button(this, value == null ? name : name + "  ·  " + value, v -> action.run());
        t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        t.setTextColor(ink(this));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_chevron, 0);
        t.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(muted(this)));
        t.setCompoundDrawablePadding(dp(this, 6));
        entries.add(t);
        page.addView(t);
    }

    private void system(int id, String action) { row(id, null, () -> open(this, new Intent(action))); }
    private void launch(int id, Class<?> cls) { row(id, null, () -> startActivity(new Intent(this, cls))); }
    private void choice(int id, String key, String[] options) {
        int selected = prefs(this).getInt(key, 0);
        row(id, options[selected], () -> new AlertDialog.Builder(this).setTitle(id)
                .setSingleChoiceItems(options, selected, (d,i) -> {
                    prefs(this).edit().putInt(key, i).apply();
                    d.dismiss();
                    recreate();
                }).setNegativeButton(R.string.cancel, null).show());
    }

    private void filter(String query) {
        int count = 0;
        for (View h : headings) h.setVisibility(query.isEmpty() ? View.VISIBLE : View.GONE);
        for (TextView row : entries) {
            boolean show = HomeModel.matches(row.getText().toString(), "", query);
            row.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) count++;
        }
        empty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page = Ui.page(this, getString(R.string.settings));
        page.setFocusableInTouchMode(true);
        page.requestFocus();
        page.addView(search(this, R.string.settings_search, this::filter), MATCH, WRAP);
        group(R.string.personal);
        row(R.string.set_home, null, () -> chooseHome(this));
        homeRow = entries.get(entries.size() - 1);
        choice(R.string.appearance, "theme", getResources().getStringArray(R.array.themes));
        if (Build.VERSION.SDK_INT >= 31) {
            boolean on = prefs(this).getBoolean("dynamic", false);
            row(R.string.dynamic, getString(on ? R.string.on_label : R.string.off_label), () -> {
                prefs(this).edit().putBoolean("dynamic", !on).apply();
                recreate();
            });
        }
        choice(R.string.wallpaper, "wallpaper", getResources().getStringArray(R.array.wallpapers));
        choice(R.string.sort, "order", new String[]{getString(R.string.alphabet), getString(R.string.reverse)});
        launch(R.string.lock_settings_title, LockSettingsActivity.class);
        launch(R.string.lock_open, LockActivity.class);
        group(R.string.tools);
        launch(R.string.tools_files, FilesActivity.class);
        launch(R.string.tools_performance, PerformanceActivity.class);
        row(R.string.tools_browser, null, () -> Browser.open(this));
        system(R.string.keyboard_enable, Settings.ACTION_INPUT_METHOD_SETTINGS);
        row(R.string.keyboard_pick, null, () -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        row(R.string.browser_default, null, () -> Browser.chooseDefault(this));
        row(R.string.updates_title, null, () -> UpdateActivity.open(this));
        row(R.string.backup_title, null, () -> startActivityForResult(new Intent(this, BackupActivity.class), 51));
        group(R.string.device);
        system(R.string.display, Settings.ACTION_DISPLAY_SETTINGS);
        system(R.string.sound, Settings.ACTION_SOUND_SETTINGS);
        system(R.string.battery, Settings.ACTION_BATTERY_SAVER_SETTINGS);
        system(R.string.storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS);
        system(R.string.applications, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS);
        system(R.string.network, Settings.ACTION_WIRELESS_SETTINGS);
        system(R.string.language, Settings.ACTION_LOCALE_SETTINGS);
        system(R.string.privacy, Settings.ACTION_PRIVACY_SETTINGS);
        system(R.string.security, Settings.ACTION_SECURITY_SETTINGS);
        system(R.string.about, Settings.ACTION_DEVICE_INFO_SETTINGS);
        empty = text(this, getString(R.string.no_settings), 16, muted(this));
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        page.addView(empty);
    }

    @Override protected void onResume() {
        super.onResume();
        // The user may have switched Home through Android Settings, with no activity result.
        homeRow.setText(isHome(this) ? R.string.is_home : R.string.set_home);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if ((request == 50 || request == 51) && result == RESULT_OK) recreate();
    }
}
