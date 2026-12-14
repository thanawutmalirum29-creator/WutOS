package dev.wut.os;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Current user only. No usage access, package history or QUERY_ALL_PACKAGES. */
final class AppCatalog {
    static final class App {
        final String id, label;
        final ComponentName component;
        App(ComponentName component, String label) {
            this.component = component;
            this.id = component.flattenToString();
            this.label = label;
        }
    }

    private final Context context;
    private final PackageManager pm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final LruCache<String, Drawable.ConstantState> icons = new LruCache<>(36);
    private final Set<String> pending = new HashSet<>();
    private final Map<String, List<java.lang.ref.WeakReference<ImageView>>> waiting = new HashMap<>();
    private volatile int generation;
    private boolean turbo;

    AppCatalog(Context c) {
        context = c.getApplicationContext();
        pm = context.getPackageManager();
    }

    void refresh(int mode, Consumer<List<App>> deliver) {
        final int token = ++generation;
        turbo = mode == 2;
        icons.evictAll();
        icons.resize(turbo ? 72 : mode == 0 ? 12 : 32);
        waiting.clear();
        pending.clear();
        worker.execute(() -> {
            Map<String, App> unique = new LinkedHashMap<>();
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo info : pm.queryIntentActivities(intent, 0)) {
                if (generation != token) return;
                if (info.activityInfo == null || !info.activityInfo.exported ||
                        context.getPackageName().equals(info.activityInfo.packageName)) continue;
                ComponentName name = new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
                try {
                    App app = new App(name, info.loadLabel(pm).toString().trim());
                    unique.put(app.id, app);
                } catch (RuntimeException removed) {
                    // The package may have disappeared while its label was loading.
                }
            }
            List<App> list = new ArrayList<>(unique.values());
            Collator collator = Collator.getInstance();
            list.sort((a,b) -> collator.compare(a.label, b.label));
            main.post(() -> {
                if (generation != token) return;
                deliver.accept(list);
                if (turbo) for (int i = 0; i < Math.min(list.size(), 18); i++) icon(list.get(i), null);
            });
        });
    }

    void icon(App app, ImageView target) {
        Drawable.ConstantState cached = icons.get(app.id);
        if (target != null) {
            target.setTag(app.id);
            target.setImageDrawable(cached != null ? cached.newDrawable(context.getResources()) : null);
        }
        if (cached != null) return;
        if (target != null) waiting.computeIfAbsent(app.id, k -> new ArrayList<>())
                .add(new java.lang.ref.WeakReference<>(target));
        if (!pending.add(app.id)) return;
        final int token = generation;
        worker.execute(() -> {
            if (token != generation) return;
            Drawable loaded;
            try { loaded = pm.getActivityIcon(app.component); }
            catch (PackageManager.NameNotFoundException | RuntimeException e) { loaded = pm.getDefaultActivityIcon(); }
            Drawable.ConstantState state = loaded.getConstantState();
            main.post(() -> {
                if (generation != token) return;
                pending.remove(app.id);
                if (state != null) icons.put(app.id, state);
                List<java.lang.ref.WeakReference<ImageView>> views = waiting.remove(app.id);
                if (views != null) for (java.lang.ref.WeakReference<ImageView> ref : views) {
                    ImageView view = ref.get();
                    if (view != null && app.id.equals(view.getTag()))
                        view.setImageDrawable(state == null ? pm.getDefaultActivityIcon()
                                : state.newDrawable(context.getResources()));
                }
            });
        });
    }

    void trim() { icons.trimToSize(8); }
    void close() {
        generation++;
        worker.shutdownNow();
        main.removeCallbacksAndMessages(null);
        waiting.clear();
        icons.evictAll();
    }
}
