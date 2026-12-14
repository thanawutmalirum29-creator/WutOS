package dev.wut.os;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.Bundle;
import android.widget.Toast;
import java.util.*;
import static dev.wut.os.Ui.*;

/** A single user-chosen widget. Android owns binding permission and provider configuration. */
final class WidgetSlot {
    private static final int HOST = 1001, BIND = 31, CONFIGURE = 32;
    private final Activity owner;
    private AppWidgetHost host;
    private AppWidgetManager manager;
    private boolean started, listening;
    private final SharedPreferences prefs;
    private final Runnable redraw;
    private int pending;
    private AppWidgetHostView active;

    WidgetSlot(Activity a, Bundle state, Runnable redraw) {
        this.owner = a;
        this.redraw = redraw;
        this.prefs = prefs(a);
        pending = state == null ? 0 : state.getInt("widget-request");
    }

    void save(Bundle out) { out.putInt("widget-request", pending); }
    // Most launches have no widget. Avoid creating a host or registering callbacks in that case.
    private void prepare() {
        if (host == null) {
            host = new AppWidgetHost(owner, HOST);
            manager = AppWidgetManager.getInstance(owner);
        }
    }

    private void listen(boolean enabled) {
        if (enabled == listening) return;
        if (enabled) {
            prepare();
            host.startListening();
        } else {
            host.stopListening();
        }
        listening = enabled;
    }

    void start() {
        started = true;
        listen(has());
    }

    void stop() {
        started = false;
        listen(false);
        active = null;
    }

    boolean has() { return prefs.contains("widget-id"); }

    AppWidgetHostView bind(int width) {
        if (!has()) return null;
        prepare();
        int id = prefs.getInt("widget-id", 0);
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(id);
        if (info == null) return null;
        if (active == null) {
            active = host.createView(owner, id, info);
            active.updateAppWidgetSize(null, width, 136, width, 136);
        }
        if (active.getParent() instanceof android.view.ViewGroup)
            ((android.view.ViewGroup) active.getParent()).removeView(active);
        return active;
    }

    void edit() {
        prepare();
        if (has()) {
            new AlertDialog.Builder(owner).setTitle(R.string.widgets)
                    .setItems(new String[]{owner.getString(R.string.widget_add), owner.getString(R.string.widget_remove)},
                        (d, i) -> { if (i == 0) choose(); else replace(0); }).show();
        } else choose();
    }

    private void replace(int id) {
        int old = prefs.getInt("widget-id", 0);
        if (id == 0) prefs.edit().remove("widget-id").apply();
        else prefs.edit().putInt("widget-id", id).apply();
        active = null;
        if (old != 0 && old != id) host.deleteAppWidgetId(old);
        pending = 0;
        listen(started && id != 0);
        redraw.run();
    }

    private void choose() {
        List<AppWidgetProviderInfo> providers = new ArrayList<>(manager.getInstalledProviders());
        providers.removeIf(p -> (p.widgetCategory & AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) == 0);
        if (providers.isEmpty()) {
            Toast.makeText(owner, R.string.widget_none, Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[providers.size()];
        for (int i = 0; i < labels.length; ++i) labels[i] = providers.get(i).loadLabel(owner.getPackageManager());
        new AlertDialog.Builder(owner).setTitle(R.string.widget_choose).setItems(labels, (d,i) -> {
            cancel();
            AppWidgetProviderInfo provider = providers.get(i);
            try {
                pending = host.allocateAppWidgetId();
                if (manager.bindAppWidgetIdIfAllowed(pending, provider.getProfile(), provider.provider, null)) {
                    configure();
                } else {
                    owner.startActivityForResult(new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.getProfile()), BIND);
                }
            } catch (RuntimeException e) { unavailable(); }
        }).show();
    }

    private void configure() {
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(pending);
        if (info == null) { unavailable(); return; }
        if (info.configure == null) { replace(pending); return; }
        try { host.startAppWidgetConfigureActivityForResult(owner, pending, 0, CONFIGURE, null); }
        catch (ActivityNotFoundException | SecurityException e) { unavailable(); }
    }

    private void cancel() {
        if (pending != 0) host.deleteAppWidgetId(pending);
        pending = 0;
    }
    private void unavailable() {
        cancel();
        Toast.makeText(owner, R.string.unavailable, Toast.LENGTH_SHORT).show();
    }

    void result(int request, int result) {
        if (pending == 0 || (request != BIND && request != CONFIGURE)) return;
        prepare();
        if (result != Activity.RESULT_OK) { cancel(); return; }
        if (request == BIND) configure();
        else replace(pending);
    }
}
