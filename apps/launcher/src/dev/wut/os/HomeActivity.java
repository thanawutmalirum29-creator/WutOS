package dev.wut.os;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import static dev.wut.os.Ui.*;

/** Home never consumes a launch target supplied by a caller. */
public final class HomeActivity extends Activity {
    private final Map<String, AppCatalog.App> apps = new LinkedHashMap<>();
    private SharedPreferences prefs;
    private AppCatalog catalog;
    private WidgetSlot widgets;
    private Folders folders;
    private int width, mode, signature;
    private boolean drawer, loaded, dirty;
    private String query = "";
    private List<String> dock = new ArrayList<>();
    private LinearLayout dockView;
    private ScrollView homeScroll;
    private AppGrid grid;
    private TextView empty;
    private float downX, downY;
    private ControlCenter controls;
    private View header;
    private boolean canOpenDrawer, canOpenControls;

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            dirty = true;
            if (hasWindowFocus()) reload();
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = prefs(this);
        UpdateJob.restore(this);
        width = getResources().getConfiguration().screenWidthDp;
        mode = prefs.getInt("performance", 1);
        catalog = new AppCatalog(this);
        controls = new ControlCenter(this);
        folders = new Folders(this, this::home);
        widgets = new WidgetSlot(this, state, this::home);
        IntentFilter changes = new IntentFilter();
        changes.addAction(Intent.ACTION_PACKAGE_ADDED);
        changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addAction(Intent.ACTION_PACKAGE_CHANGED);
        changes.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(packages, changes, RECEIVER_NOT_EXPORTED);
        else registerReceiver(packages, changes);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        signature = signature();
        reload();
        if (!prefs.getBoolean("welcome", false)) welcome();
        else if (state != null && state.getBoolean("drawer")) {
            query = state.getString("query", "");
            showDrawer(false);
        } else {
            home();
            if (state != null && state.getBoolean("controls")) controls.show();
        }
    }

    private void reload() {
        dirty = false;
        catalog.refresh(mode, result -> {
            loaded = true;
            apps.clear();
            for (AppCatalog.App app : result) apps.put(app.id, app);
            resolveDock();
            if (drawer) grid.filter();
            else if (dockView != null) populateDock();
        });
    }

    private void resolveDock() {
        dock = HomeModel.resolve(prefs.getString("dock", null), new ArrayList<>(apps.keySet()), HomeModel.DOCK_SIZE);
    }

    private int signature() {
        return Objects.hash(prefs.getInt("wallpaper",0), prefs.getInt("theme",0),
                prefs.getBoolean("dynamic",false), prefs.getInt("order",0), prefs.getInt("performance",1),
                prefs.getString("dock", "-"), prefs.getStringSet("folders", Collections.emptySet()));
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        controls.close();
        if (prefs.getBoolean("welcome", false) && drawer) home();
        else if (homeScroll != null) homeScroll.scrollTo(0, 0);
    }
    @Override protected void onStart() {
        super.onStart();
        widgets.start();
        controls.start();
        if (widgets.has() && !drawer && dockView != null) home();
    }
    @Override protected void onResume() {
        super.onResume();
        int current = signature();
        if (signature != current) {
            signature = current;
            resolveDock();
            int next = prefs.getInt("performance", 1);
            if (mode != next) { mode = next; dirty = true; }
            if (drawer) showDrawer(false); else home();
        }
        if (dirty) reload();
    }
    @Override protected void onStop() {
        controls.stop();
        widgets.stop();
        super.onStop();
    }
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (catalog != null) catalog.trim();
    }
    @Override protected void onDestroy() {
        controls.close();
        unregisterReceiver(packages);
        catalog.close();
        super.onDestroy();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("controls", controls.showing());
        out.putBoolean("drawer", drawer);
        out.putString("query", query);
        widgets.save(out);
        super.onSaveInstanceState(out);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        widgets.result(request, result);
    }

    @Override public void onBackPressed() { back(); }
    private void back() {
        if (drawer) home();
        else if (!SettingsActivity.isHome(this)) finish();
    }
    private int px(int value) { return dp(this, value); }
    private LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, WRAP, 1); }
    private void launch(Class<?> cls) { startActivity(new Intent(this, cls)); }

    private String editionLabel() {
        boolean system = Navigation.system(this);
        try {
            String version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return getString(system ? R.string.edition_system : R.string.edition, version);
        } catch (PackageManager.NameNotFoundException unavailable) {
            return getString(R.string.app_name);
        }
    }

    private void welcome() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(wallpaper(this));
        LinearLayout panel = column(this);
        panel.setGravity(Gravity.CENTER);
        int side = px(Math.max(20, (width - 450) / 2));
        panel.setPadding(side, px(24), side, px(24));
        scroll.addView(panel, MATCH, WRAP);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.wut_icon);
        panel.addView(mark, px(86), px(86));
        panel.addView(new Space(this), 1, px(22));
        LinearLayout card = column(this);
        card.setPadding(px(22), px(24), px(22), px(18));
        card.setBackground(round(this, 0xf0101627, 32));
        panel.addView(card, MATCH, WRAP);
        TextView edition = text(this, editionLabel(), 14, MINT);
        card.addView(edition);
        TextView title = text(this, getString(R.string.welcome), 30, Color.WHITE);
        title.setPadding(0, px(8), 0, px(12));
        card.addView(title);
        card.addView(text(this, getString(R.string.intro), 17, Color.WHITE));
        TextView note = text(this, getString(R.string.disclaimer), 14, 0xffc3d2e6);
        note.setPadding(0, px(12), 0, px(24));
        card.addView(note);
        TextView go = button(this, getString(R.string.start), v -> {
            prefs.edit().putBoolean("welcome", true).apply();
            home();
        });
        go.setTextColor(0xff0c2930);
        go.setBackground(ripple(this, MINT, 28));
        card.addView(go);
        TextView set = button(this, getString(R.string.set_home), v -> {
            prefs.edit().putBoolean("welcome", true).apply();
            home();
            if (!SettingsActivity.isHome(this)) SettingsActivity.chooseHome(this);
        });
        set.setTextColor(Color.WHITE);
        set.setBackground(ripple(this, 0x20ffffff, 28));
        if (!SettingsActivity.isHome(this)) card.addView(set);
        if (!Browser.available(this)) {
            TextView browser = button(this, getString(R.string.browser_get), v -> UpdateActivity.browser(this));
            browser.setTextColor(MINT);
            browser.setBackground(ripple(this, 0, 24));
            card.addView(browser);
        }
        attach(this, scroll, true);
    }

    private void home() {
        boolean returning = drawer;
        View focused = getCurrentFocus();
        if (focused != null) getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(focused.getWindowToken(), 0);
        drawer = false;
        query = "";
        grid = null;
        empty = null;
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackground(wallpaper(this));
        homeScroll = scroll;
        LinearLayout page = column(this);
        int side = Math.max(18, (width - 540) / 2);
        float scale = getResources().getConfiguration().fontScale;
        boolean compact = getResources().getConfiguration().screenHeightDp < 480 && width >= 480;
        boolean pair = HomeModel.columns(width - side * 2, scale) < 4;
        boolean tight = compact || pair;
        int inset = px(tight ? 8 : 16);
        page.setPadding(px(side), inset, px(side), inset);
        scroll.addView(page, MATCH, WRAP);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.TOP);
        header = top;
        LinearLayout clock = column(this);
        if (compact) {
            clock.setOrientation(LinearLayout.HORIZONTAL);
            clock.setGravity(Gravity.CENTER_VERTICAL);
        }
        clock.setPadding(px(8), px(tight ? 0 : 12), 0, 0);
        TextClock time = new TextClock(this);
        time.setTextColor(Color.WHITE);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        time.setLetterSpacing(-.055f);
        time.setIncludeFontPadding(false);
        time.setSingleLine();
        time.setAutoSizeTextTypeUniformWithConfiguration(compact ? 16 : 28, compact ? 42 : 86, 2, TypedValue.COMPLEX_UNIT_SP);
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        clock.addView(time, compact ? px(118) : MATCH, px(compact ? 48 : pair ? 78 : 97));
        TextClock date = new TextClock(this);
        String format = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM");
        date.setFormat24Hour(format);
        date.setFormat12Hour(format);
        date.setTextColor(0xffd9f8f6);
        date.setTextSize(18);
        date.setPadding(px(4), 0, 0, 0);
        if (compact) clock.addView(date, weight());
        else if (!pair) clock.addView(date);
        top.addView(clock, weight());
        // Share the clock's height. In short landscape windows use a single row.
        LinearLayout actions = column(this);
        LinearLayout buttons = new LinearLayout(this);
        buttons.addView(icon(this, R.drawable.ic_grid, R.string.widgets, Color.WHITE, 0x29000000,
                v -> widgets.edit()), px(48), px(48));
        buttons.addView(new Space(this), px(8), 1);
        buttons.addView(icon(this, R.drawable.ic_tune, R.string.settings, Color.WHITE, 0x3bffffff,
                v -> launch(SettingsActivity.class)), px(48), px(48));
        actions.addView(buttons, px(104), px(48));
        if (compact) actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(new Space(this), px(8), px(8));
        actions.addView(controls.handle(), px(104), px(48));
        top.addView(actions, WRAP, WRAP);
        page.addView(top, MATCH, WRAP);
        if (pair && !compact) {
            date.setPadding(px(12), 0, px(4), 0);
            page.addView(date, MATCH, WRAP);
        }
        View widget = widgets.bind(Math.max(100, width - side * 2));
        if (widget != null) {
            page.addView(new Space(this), 1, px(14));
            page.addView(widget, MATCH, px(136));
        }
        View space = new View(this);
        space.setOnLongClickListener(v -> { widgets.edit(); return true; });
        space.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(space, new LinearLayout.LayoutParams(MATCH, px(tight ? 12 : 32), 1));
        folderRow(page);
        LinearLayout tools = new LinearLayout(this);
        tool(tools, R.drawable.ic_folder, R.string.files_short, 0xffffd497, v -> launch(FilesActivity.class));
        tool(tools, R.drawable.ic_pulse, R.string.monitor_short, 0xff9bd9ff, v -> launch(PerformanceActivity.class));
        if (pair) {
            page.addView(tools, MATCH, WRAP);
            page.addView(new Space(this), 1, px(14));
            tools = new LinearLayout(this);
        }
        tool(tools, R.drawable.ic_lock, R.string.lock_short, 0xffc7baff, v -> launch(LockActivity.class));
        tool(tools, R.drawable.ic_globe, R.string.browser_short, MINT, v -> Browser.open(this));
        page.addView(tools, MATCH, WRAP);
        TextView search = text(this, getString(R.string.search_short), 15, Color.WHITE);
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        search.setCompoundDrawablePadding(px(6));
        search.setGravity(Gravity.CENTER);
        search.setPadding(px(18), 0, px(20), 0);
        search.setBackground(ripple(this, 0x2cffffff, 26));
        search.setOnClickListener(v -> showDrawer(true));
        search.setFocusable(true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(px(Math.min(300, width - 2 * side)), WRAP);
        sp.gravity = Gravity.CENTER_HORIZONTAL;
        int margin = px(tight ? 8 : 12);
        sp.setMargins(0, margin, 0, margin);
        LinearLayout shortcuts = new LinearLayout(this);
        shortcuts.setGravity(Gravity.CENTER);
        search.setMinHeight(px(48));
        shortcuts.addView(search, weight());
        shortcuts.addView(new Space(this), px(8), 1);
        shortcuts.addView(icon(this, R.drawable.ic_recents, R.string.recents_title,
                Color.WHITE, 0x2cffffff, v -> Navigation.recents(this)), px(48), px(48));
        page.addView(shortcuts, sp);
        dockView = new LinearLayout(this);
        dockView.setGravity(Gravity.CENTER);
        int dockInset = px(tight ? 6 : 10);
        dockView.setPadding(px(4), dockInset, px(4), dockInset);
        dockView.setBackground(round(this, 0x2bdae8ff, 32));
        page.addView(dockView, MATCH, WRAP);
        populateDock();
        attach(this, scroll, true);
        if (mode != 0 && returning) Motion.enter(page);
    }

    private void tool(LinearLayout row, int image, int label, int fill, View.OnClickListener action) {
        LinearLayout cell = column(this);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView tile = new ImageView(this);
        tile.setImageResource(image);
        tile.setColorFilter(0xff18213a);
        tile.setPadding(px(12), px(12), px(12), px(12));
        tile.setBackground(round(this, fill, 17));
        cell.addView(tile, px(52), px(52));
        TextView caption = text(this, getString(label), 13, Color.WHITE);
        caption.setGravity(Gravity.CENTER);
        caption.setPadding(px(1), px(6), px(1), 0);
        caption.setShadowLayer(px(4), 0, px(1), 0xff041126);
        cell.addView(caption, MATCH, WRAP);
        cell.setBackground(ripple(this, 0, 18));
        cell.setOnClickListener(action);
        cell.setFocusable(true);
        row.addView(cell, weight());
    }

    private void populateDock() {
        dockView.removeAllViews();
        dock = HomeModel.resolve(prefs.getString("dock", null), new ArrayList<>(apps.keySet()), HomeModel.DOCK_SIZE);
        for (String id : dock) {
            AppCatalog.App app = apps.get(id);
            ImageButton b = icon(this, R.drawable.ic_grid, R.string.app_name, Color.WHITE, 0, v -> open(app));
            b.clearColorFilter();
            b.setScaleType(ImageView.ScaleType.FIT_CENTER);
            b.setPadding(px(3), px(2), px(3), px(2));
            b.setContentDescription(app.label);
            b.setOnLongClickListener(v -> { options(app, null); return true; });
            catalog.icon(app, b);
            dockView.addView(b, new LinearLayout.LayoutParams(0, px(54), 1));
        }
        FrameLayout last = new FrameLayout(this);
        last.addView(icon(this, R.drawable.ic_grid, R.string.drawer, 0xff19243b, MINT,
            v -> showDrawer(false)), new FrameLayout.LayoutParams(px(48), px(48), Gravity.CENTER));
        dockView.addView(last, new LinearLayout.LayoutParams(0, px(54), 1));
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            canOpenControls = canOpenDrawer = false;
            if (!drawer && homeScroll != null && !homeScroll.canScrollVertically(-1)) {
                int[] position = new int[2];
                header.getLocationInWindow(position);
                canOpenControls = downX >= position[0] && downX < position[0] + header.getWidth()
                        && downY >= position[1] && downY < position[1] + header.getHeight();
                // A scrollable desktop or widget takes precedence over the drawer gesture.
                canOpenDrawer = !widgets.has() && !homeScroll.canScrollVertically(1);
            }
        } else if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
            canOpenControls = canOpenDrawer = false;
        } else if (action == MotionEvent.ACTION_UP && (canOpenControls || canOpenDrawer)) {
            float density = getResources().getDisplayMetrics().density;
            HomeModel.Swipe swipe = HomeModel.swipe((event.getX() - downX) / density,
                    (event.getY() - downY) / density, canOpenControls, canOpenDrawer);
            canOpenControls = canOpenDrawer = false;
            if (!drawer && swipe != HomeModel.Swipe.NONE) {
                MotionEvent cancel = MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                if (swipe == HomeModel.Swipe.CONTROLS) controls.show();
                else showDrawer(false);
                return true;
            }
        }
        return super.dispatchTouchEvent(event);
    }

    private void showDrawer(boolean keyboard) {
        drawer = true;
        dockView = null;
        homeScroll = null;
        header = null;
        controls.detach();
        LinearLayout page = column(this);
        page.setBackgroundColor(bg(this));
        int side = px(Math.max(12, (width - 860) / 2));
        page.setPadding(side, px(10), side, px(8));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(icon(this, R.drawable.ic_back, R.string.back, ink(this), 0, v -> home()));
        TextView title = text(this, getString(R.string.all_apps), 26, ink(this));
        title.setPadding(px(8), 0, 0, 0);
        top.addView(title, weight());
        top.addView(icon(this, R.drawable.ic_recents, R.string.recents_title, ink(this), 0,
                v -> Navigation.recents(this)));
        top.addView(icon(this, R.drawable.ic_tune, R.string.settings, accent(this), surface(this),
                v -> launch(SettingsActivity.class)));
        page.addView(top);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, px(16), 0, px(8));
        EditText field = SettingsActivity.search(this, R.string.search_apps, q -> {
            query = q;
            if (grid != null) grid.filter();
        });
        row.addView(field, weight());
        ImageButton clear = icon(this, R.drawable.ic_close, R.string.clear, muted(this), 0, v -> field.setText(""));
        row.addView(clear);
        page.addView(row);
        TextView hint = text(this, getString(R.string.apps_hint), 13, muted(this));
        hint.setPadding(px(12), 0, px(12), px(12));
        page.addView(hint);
        empty = text(this, getString(R.string.no_apps), 16, muted(this));
        empty.setGravity(Gravity.CENTER);
        page.addView(empty);
        GridView view = new GridView(this);
        view.setNumColumns(HomeModel.columns(width - 24, getResources().getConfiguration().fontScale));
        view.setVerticalSpacing(px(10));
        view.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        view.setGravity(Gravity.CENTER);
        view.setVerticalScrollBarEnabled(false);
        grid = new AppGrid();
        view.setAdapter(grid);
        view.setOnItemClickListener((list,v,pos,id) -> open(grid.getItem(pos)));
        view.setOnItemLongClickListener((list,v,pos,id) -> { options(grid.getItem(pos), null); return true; });
        page.addView(view, new LinearLayout.LayoutParams(MATCH, 0, 1));
        field.setText(query);
        field.setSelection(field.length());
        grid.filter();
        page.setFocusableInTouchMode(true);
        page.requestFocus();
        attach(this, page);
        if (mode != 0) Motion.enter(view);
        if (keyboard) {
            field.requestFocus();
            field.post(() -> getSystemService(InputMethodManager.class).showSoftInput(field, 0));
        }
        field.setOnEditorActionListener((v,action,event) -> {
            if (grid != null && grid.getCount() == 1) { open(grid.getItem(0)); return true; }
            return false;
        });
    }

    private final class AppGrid extends BaseAdapter {
        final List<AppCatalog.App> filtered = new ArrayList<>();
        void filter() {
            filtered.clear();
            for (AppCatalog.App app : apps.values())
                if (HomeModel.matches(app.label, app.component.getPackageName(), query)) filtered.add(app);
            if (prefs.getInt("order", 0) == 1) Collections.reverse(filtered);
            empty.setVisibility(loaded && filtered.isEmpty() ? View.VISIBLE : View.GONE);
            notifyDataSetChanged();
        }
        @Override public int getCount() { return filtered.size(); }
        @Override public AppCatalog.App getItem(int i) { return filtered.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int pos, View recycled, ViewGroup parent) {
            LinearLayout cell = (LinearLayout) recycled;
            if (cell == null) {
                cell = column(HomeActivity.this);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(px(2), px(8), px(2), px(4));
                cell.addView(new ImageView(HomeActivity.this), px(52), px(52));
                TextView name = text(HomeActivity.this, "", 13, ink(HomeActivity.this));
                name.setPadding(0, px(6), 0, 0);
                name.setGravity(Gravity.CENTER_HORIZONTAL);
                name.setLines(2);
                name.setEllipsize(TextUtils.TruncateAt.END);
                cell.addView(name, MATCH, WRAP);
            }
            AppCatalog.App app = getItem(pos);
            catalog.icon(app, (ImageView) cell.getChildAt(0));
            ((TextView) cell.getChildAt(1)).setText(app.label);
            return cell;
        }
    }

    private void open(AppCatalog.App app) {
        if (!RecentsActivity.launch(this, app)) reload();
    }

    private void saveDock() {
        prefs.edit().putString("dock", TextUtils.join(",", dock)).apply();
        home();
    }

    private void options(AppCatalog.App app, String folder) {
        List<Integer> actions = new ArrayList<>();
        actions.add(dock.contains(app.id) ? R.string.dock_remove : R.string.dock_add);
        if (dock.indexOf(app.id) > 0) actions.add(R.string.dock_move);
        actions.add(folder == null ? R.string.add_folder : R.string.remove_folder);
        actions.add(R.string.details);
        String[] labels = new String[actions.size()];
        for (int i = 0; i < labels.length; ++i) labels[i] = getString(actions.get(i));
        new AlertDialog.Builder(this).setTitle(app.label).setItems(labels, (dialog,i) -> {
            int action = actions.get(i);
            if (action == R.string.details) {
                SettingsActivity.open(this, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", app.component.getPackageName(), null)));
            } else if (action == R.string.add_folder) folders.choose(app.id);
            else if (action == R.string.remove_folder) folders.remove(folder, app.id);
            else if (action == R.string.dock_add && dock.size() >= HomeModel.DOCK_SIZE) {
                List<String> existing = new ArrayList<>(dock);
                String[] names = new String[existing.size()];
                for (int n = 0; n < names.length; n++) names[n] = apps.get(existing.get(n)).label;
                new AlertDialog.Builder(this).setTitle(R.string.dock_full).setItems(names, (d,n) -> {
                    int slot = dock.indexOf(existing.get(n));
                    if (slot >= 0) { dock.set(slot, app.id); saveDock(); }
                }).show();
            } else {
                dock.remove(app.id);
                if (action == R.string.dock_move) dock.add(0, app.id);
                if (action == R.string.dock_add) dock.add(app.id);
                saveDock();
            }
        }).show();
    }

    private void folderRow(LinearLayout page) {
        List<String> ids = folders.ids();
        if (ids.isEmpty()) return;
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        LinearLayout row = new LinearLayout(this);
        scroll.addView(row);
        scroll.setHorizontalScrollBarEnabled(false);
        for (String id : ids) {
            TextView button = button(this, folders.name(id), v -> folder(id));
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_folder, 0, 0, 0);
            button.setCompoundDrawablePadding(px(8));
            button.setBackground(ripple(this, 0xcb101627, 24));
            button.setTextColor(Color.WHITE);
            row.addView(button, WRAP, WRAP);
            row.addView(new Space(this), px(8), 1);
        }
        page.addView(scroll, MATCH, WRAP);
        page.addView(new Space(this), 1, px(12));
    }

    private void folder(String id) {
        List<AppCatalog.App> entries = new ArrayList<>();
        Set<String> members = folders.apps(id);
        for (AppCatalog.App app : apps.values()) if (members.contains(app.id)) entries.add(app);
        String[] labels = new String[entries.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = entries.get(i).label;
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(folders.name(id))
            .setItems(labels, (d,i) -> open(entries.get(i)))
            .setNeutralButton(R.string.rename, (d,i) -> folders.title(id, null))
            .setNegativeButton(R.string.remove, (d,i) -> folders.delete(id)).create();
        dialog.getListView().setOnItemLongClickListener((parent,v,pos,n) -> {
            dialog.dismiss();
            options(entries.get(pos), id);
            return true;
        });
        dialog.show();
    }
}
