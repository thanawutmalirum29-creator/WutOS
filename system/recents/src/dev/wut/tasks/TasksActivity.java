package dev.wut.tasks;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ActivityTaskManager;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.app.WindowConfiguration;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.RemoteException;
import android.os.UserHandle;
import android.os.UserManager;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.wut.tasks.TaskPolicy.Key;

/** Android 17 Cuttlefish only. Android's global Overview and gesture service remain Quickstep. */
public final class TasksActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TaskPolicy policy;
    private LinearLayout list;
    private AlertDialog confirm;
    private volatile int generation;
    private boolean busy;

    private boolean authorized() {
        if (!"wutos_cf_x86_64_phone".equals(Build.PRODUCT)
                || !TaskPolicy.HOME.equals(getCallingPackage())
                || getDisplayId() != Display.DEFAULT_DISPLAY) return false;
        try {
            ApplicationInfo home = getPackageManager().getApplicationInfo(TaskPolicy.HOME, 0);
            UserManager users = getSystemService(UserManager.class);
            KeyguardManager guard = getSystemService(KeyguardManager.class);
            return TaskPolicy.caller(getCallingPackage(), home.isSystemApp(),
                    UserHandle.getUserId(home.uid) == UserHandle.myUserId(),
                    users.isUserUnlocked() && users.isUserForeground()
                    && !guard.isDeviceLocked() && !guard.isKeyguardLocked()
                    && getSystemService(ActivityManager.class).getLockTaskModeState()
                        == ActivityManager.LOCK_TASK_MODE_NONE);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            return false;
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!authorized()) { finish(); return; }
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        policy = (TaskPolicy) getLastNonConfigurationInstance();
        if (policy == null) policy = new TaskPolicy();
        LinearLayout root = column();
        root.setFilterTouchesWhenObscured(true);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            int side = dp(Math.max(12, (getResources().getConfiguration().screenWidthDp - 640) / 2));
            view.setPadding(side + bars.left, bars.top, side + bars.right, bars.bottom);
            return WindowInsets.CONSUMED;
        });
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(button(R.string.back, v -> finish()));
        TextView heading = label(getString(R.string.title), 22);
        heading.setAccessibilityHeading(true);
        bar.addView(heading, weight());
        bar.addView(button(R.string.home, v -> {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .setClassName(TaskPolicy.HOME, TaskPolicy.HOME + ".HomeActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        }));
        root.addView(bar, MATCH_PARENT, WRAP_CONTENT);
        ScrollView scroll = new ScrollView(this);
        list = column();
        scroll.addView(list, MATCH_PARENT, WRAP_CONTENT);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    @Override public Object onRetainNonConfigurationInstance() { return policy; }

    @Override protected void onResume() {
        super.onResume();
        if (list != null) load(Collections.emptyList(), false);
    }

    @Override protected void onPause() {
        ++generation;
        if (confirm != null) confirm.dismiss();
        if (list != null) list.removeAllViews();
        super.onPause();
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    // The API can include managed profiles. Filter before resolving any application label.
    private Map<Key, String> tasks(boolean labels) {
        Map<Key, String> result = new LinkedHashMap<>();
        int user = UserHandle.myUserId();
        for (ActivityManager.RecentTaskInfo t : ActivityTaskManager.getInstance().getRecentTasks(
                64, ActivityManager.RECENT_IGNORE_UNAVAILABLE, user)) {
            ComponentName component = t.realActivity;
            if (component == null || t.baseIntent == null) continue;
            String pkg = component.getPackageName();
            if (!TaskPolicy.eligible(t.userId, t.displayId, t.taskId, getTaskId(), pkg,
                    t.getActivityType() == WindowConfiguration.ACTIVITY_TYPE_STANDARD,
                    t.isVisible || t.isFocused || t.isVisibleRequested,
                    t.isRealActivityAppLockEnabled || t.isTopActivityNoDisplay
                    || (t.baseIntent.getFlags() & Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS) != 0,
                    user)) continue;
            String title = pkg;
            if (labels) {
                try {
                    ApplicationInfo info = getPackageManager().getApplicationInfo(pkg, 0);
                    title = info.loadSafeLabel(getPackageManager(), 600,
                            ApplicationInfo.SAFE_LABEL_FLAG_TRIM | ApplicationInfo.SAFE_LABEL_FLAG_FIRST_LINE)
                            .toString();
                } catch (PackageManager.NameNotFoundException unavailable) {
                    continue;
                }
            }
            result.put(new Key(t.taskId, user, component.flattenToString(), t.lastActiveTime), title);
        }
        return result;
    }

    private void load(List<Key> chosen, boolean remove) {
        if (!authorized()) { finish(); return; }
        int token = ++generation;
        busy = true;
        worker.execute(() -> {
            try {
                boolean changed = false;
                for (Key key : chosen) {
                    if (generation != token || !authorized()) return;
                    Map<Key, String> now = tasks(false);
                    if (generation != token || !authorized()) return;
                    if (!policy.allow(key, now.keySet(), remove)) { changed = true; continue; }
                    if (remove) {
                        if (!ActivityTaskManager.getInstance().removeTask(key.id)) changed = true;
                    } else {
                        int status = ActivityTaskManager.getService().startActivityFromRecents(key.id, null);
                        if (ActivityManager.isStartResultSuccessful(status)) {
                            runOnUiThread(this::finish);
                            return;
                        }
                        changed = true;
                    }
                }
                Map<Key, String> rows = tasks(true);
                boolean stale = changed;
                runOnUiThread(() -> {
                    if (generation != token) return;
                    if (!authorized()) { finish(); return; }
                    busy = false;
                    if (stale) Toast.makeText(this, R.string.changed, Toast.LENGTH_SHORT).show();
                    render(rows);
                });
            } catch (RemoteException | RuntimeException unavailable) {
                runOnUiThread(() -> {
                    if (generation != token) return;
                    Toast.makeText(this, R.string.changed, Toast.LENGTH_SHORT).show();
                    finish();
                });
            }
        });
    }

    private void requestRemoval(List<Key> chosen) {
        if (busy || chosen.isEmpty()) return;
        String message = chosen.size() == 1
                ? getString(R.string.confirm_one, ComponentName.unflattenFromString(
                        chosen.get(0).component).getPackageName())
                : getString(R.string.confirm, chosen.size());
        confirm = new AlertDialog.Builder(this)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.remove, (d, i) -> load(chosen, true)).create();
        confirm.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        confirm.show();
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
    }

    private void render(Map<Key, String> rows) {
        policy.retain(rows.keySet());
        list.removeAllViews();
        list.addView(label(getString(rows.isEmpty() ? R.string.empty : R.string.scope), 16));
        List<Key> unlocked = new ArrayList<>();
        for (Key key : rows.keySet()) if (!policy.locked(key)) unlocked.add(key);
        if (!unlocked.isEmpty()) list.addView(button(R.string.clear, v -> requestRemoval(unlocked)));
        for (Map.Entry<Key, String> row : rows.entrySet()) {
            Key key = row.getKey();
            boolean locked = policy.locked(key);
            String pkg = key.component.substring(0, key.component.indexOf('/'));
            String name = row.getValue() + "\n" + pkg;
            Button open = button(R.string.title, v -> {
                if (!busy) load(Collections.singletonList(key), false);
            });
            open.setText(name);
            open.setAllCaps(false);
            list.addView(open, MATCH_PARENT, WRAP_CONTENT);
            LinearLayout actions = new LinearLayout(this);
            Button lock = button(locked ? R.string.unlock : R.string.lock, v -> {
                if (!busy) { policy.toggle(key); render(rows); }
            });
            lock.setContentDescription(getString(R.string.action, lock.getText(), name));
            actions.addView(lock, weight());
            if (!locked) {
                Button drop = button(R.string.remove, v -> requestRemoval(Collections.singletonList(key)));
                drop.setContentDescription(getString(R.string.action, drop.getText(), name));
                actions.addView(drop, weight());
            }
            list.addView(actions, MATCH_PARENT, WRAP_CONTENT);
        }
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1); }
    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }
    private TextView label(String text, int sp) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sp);
        view.setPadding(dp(8), dp(10), dp(8), dp(10));
        return view;
    }
    private Button button(int label, View.OnClickListener action) {
        Button button = new Button(this);
        button.setText(label);
        button.setMinHeight(dp(48));
        button.setOnClickListener(action);
        return button;
    }
}
