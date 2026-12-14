package dev.wut.os;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static dev.wut.os.Ui.*;

/** Local launch history only. Components are resolved against this user's current launcher list. */
public final class RecentsActivity extends Activity {
    private static final String ENABLED = "enabled";
    private final Map<String, AppCatalog.App> apps = new LinkedHashMap<>();
    private AppCatalog catalog;
    private LinearLayout page;
    private SharedPreferences store;
    private HomeModel.History history;

    private static SharedPreferences store(Context c) {
        return c.getSharedPreferences("launches", MODE_PRIVATE);
    }

    private static HomeModel.History read(SharedPreferences p) {
        return new HomeModel.History(p.getString("order", ""),
                p.getStringSet("locked", Collections.emptySet()));
    }

    private static void write(SharedPreferences p, HomeModel.History h) {
        p.edit().putString("order", TextUtils.join(",", h.order)).putStringSet("locked", h.locked).apply();
    }

    static void remember(Activity c, ComponentName component) {
        if (Navigation.system(c)) return;
        SharedPreferences p = store(c);
        if (!p.getBoolean(ENABLED, true)) return;
        HomeModel.History h = read(p);
        h.remember(component.flattenToString());
        write(p, h);
    }

    static boolean launch(Activity host, AppCatalog.App app) {
        if (UpdatePolicy.App.BROWSER.id.equals(app.component.getPackageName())) {
            return Browser.open(host);
        }
        try {
            host.startActivity(Intent.makeMainActivity(app.component)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            remember(host, app.component);
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(host, R.string.no_launch, Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        store = store(this);
        catalog = new AppCatalog(this);
        page = Ui.page(this, getString(R.string.recents_title));
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        catalog.refresh(prefs(this).getInt("performance", 1), list -> {
            apps.clear();
            for (AppCatalog.App app : list) apps.put(app.id, app);
            history = read(store);
            history.retain(apps.keySet());
            save();
        });
    }

    private void save() {
        write(store, history);
        render();
    }

    private void render() {
        page.removeAllViews();
        page.addView(text(this, getString(R.string.recents_scope), 15, muted(this)));
        Switch enabled = new Switch(this);
        enabled.setText(R.string.recents_record);
        enabled.setTextColor(ink(this));
        enabled.setMinHeight(dp(this, 52));
        enabled.setSwitchPadding(dp(this, 12));
        enabled.setChecked(store.getBoolean(ENABLED, true));
        enabled.setOnCheckedChangeListener((v, checked) -> {
            store.edit().putBoolean(ENABLED, checked).apply();
            if (!checked) {
                history.locked.clear();
                history.clearUnlocked();
                save();
            }
        });
        page.addView(enabled, MATCH, WRAP);
        if (history.order.isEmpty()) {
            page.addView(text(this, getString(R.string.recents_empty), 16, muted(this)));
            return;
        }
        TextView clear = button(this, getString(R.string.recents_clear), v -> {
            history.clearUnlocked();
            save();
        });
        clear.setEnabled(history.order.size() > history.locked.size());
        if (!clear.isEnabled()) clear.setTextColor(muted(this));
        page.addView(clear);
        for (String id : history.order) row(apps.get(id));
    }

    private void row(AppCatalog.App app) {
        int side = dp(this, 48);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView image = new ImageView(this);
        catalog.icon(app, image);
        row.addView(image, side * 3 / 4, side * 3 / 4);
        TextView name = button(this, app.label, v -> {
            if (launch(this, app)) finish();
            else refresh();
        });
        name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setTextColor(ink(this));
        name.setBackground(ripple(this, 0, 12));
        row.addView(name, new LinearLayout.LayoutParams(0, WRAP, 1));
        boolean locked = history.locked.contains(app.id);
        android.widget.ImageButton pin = icon(this, locked ? R.drawable.ic_lock : R.drawable.ic_unlock,
                R.string.recents_title, locked ? accent(this) : muted(this), 0, v -> {
                    history.toggleLock(app.id);
                    save();
                });
        pin.setContentDescription(getString(locked ? R.string.recents_unlock : R.string.recents_lock, app.label));
        row.addView(pin, side, side);
        if (!locked) {
            android.widget.ImageButton remove = icon(this, R.drawable.ic_close, R.string.remove,
                    muted(this), 0, v -> {
                        history.remove(app.id);
                        save();
                    });
            remove.setContentDescription(getString(R.string.recents_remove, app.label));
            row.addView(remove, side, side);
        }
        int gap = dp(this, 8);
        row.setPadding(gap, gap, 0, gap);
        row.setBackground(round(this, surface(this), 20));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(MATCH, WRAP);
        layout.topMargin = gap;
        page.addView(row, layout);
    }

    @Override protected void onDestroy() {
        catalog.close();
        super.onDestroy();
    }
}
