package dev.wut.os;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.StatFs;
import android.os.SystemClock;
import android.text.format.Formatter;
import android.view.FrameMetrics;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Local measurements, collected only while the panel is visible. */
public final class PerformanceActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::sample;
    private boolean running, observing;
    private long cpuStart, wallStart, frameNs, gpuNs, frames, gpuFrames;
    private final ToolsPolicy.Deadlines deadlines = new ToolsPolicy.Deadlines();
    private TextView cpu, frame, deadline, gpu, memory, storage, battery, temperature, network, mode, detail;
    private String[] modes;

    private final Window.OnFrameMetricsAvailableListener listener = (window, metrics, dropped) -> {
        if (!running) return;
        long duration = metrics.getMetric(FrameMetrics.TOTAL_DURATION);
        if (duration > 0) {
            frames++;
            frameNs += duration;
        }
        if (Build.VERSION.SDK_INT >= 31) {
            deadlines.add(duration, metrics.getMetric(FrameMetrics.DEADLINE));
            long durationGpu = metrics.getMetric(FrameMetrics.GPU_DURATION);
            if (durationGpu > 0) {
                gpuFrames++;
                gpuNs += durationGpu;
            }
        }
    };

    private final Runnable observeFrames = () -> {
        if (running && !observing && getWindow().getDecorView().isHardwareAccelerated()) {
            getWindow().addOnFrameMetricsAvailableListener(listener, handler);
            observing = true;
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = Ui.page(this, getString(R.string.tools_performance));
        modes = getResources().getStringArray(R.array.tools_modes);
        mode = Ui.button(this, "", v -> chooseMode());
        page.addView(mode);
        detail = Ui.text(this, "", 14, Ui.muted(this));
        page.addView(detail);
        updateMode();
        LinearLayout app = card(page, R.string.tools_process);
        cpu = field(app, R.string.tools_cpu);
        frame = field(app, R.string.tools_frame);
        deadline = field(app, R.string.tools_deadline);
        gpu = field(app, R.string.tools_gpu);
        app.addView(Ui.text(this, getString(R.string.tools_note), 13, Ui.muted(this)));
        app.addView(Ui.button(this, getString(R.string.tools_restart), v -> restartSamples()));
        LinearLayout system = card(page, R.string.tools_device);
        memory = field(system, R.string.tools_ram);
        storage = field(system, R.string.tools_storage);
        battery = field(system, R.string.tools_battery);
        temperature = field(system, R.string.tools_temperature);
        network = field(system, R.string.tools_network);
    }

    private LinearLayout card(LinearLayout parent, int title) {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 18);
        group.setPadding(pad, pad, pad, pad);
        group.setBackground(Ui.round(this, Ui.surface(this), 22));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = pad;
        parent.addView(group, lp);
        TextView heading = Ui.text(this, getString(title), 17, Ui.accent(this));
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        group.addView(heading);
        return group;
    }

    private TextView field(LinearLayout group, int title) {
        TextView label = Ui.text(this, getString(title), 14, Ui.muted(this));
        label.setPadding(0, Ui.dp(this, 12), 0, 0);
        group.addView(label);
        TextView value = Ui.text(this, "", 21, Ui.ink(this));
        group.addView(value);
        return value;
    }

    private int currentMode() {
        int value = Ui.prefs(this).getInt("performance", 1);
        return value >= 0 && value < modes.length ? value : 1;
    }

    private void updateMode() {
        int index = currentMode();
        mode.setText(getString(R.string.tools_mode, modes[index]));
        detail.setText(getString(R.string.tools_mode_info,
                getResources().getStringArray(R.array.tools_mode_descriptions)[index],
                ToolsPolicy.periodMs(index) / 1000));
    }

    private void chooseMode() {
        new AlertDialog.Builder(this, Ui.dark(this)
                ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert).setTitle(R.string.tools_mode_header)
                .setSingleChoiceItems(modes, currentMode(), (dialog, index) -> {
                    Ui.prefs(this).edit().putInt("performance", index).apply();
                    updateMode();
                    dialog.dismiss();
                    handler.removeCallbacks(tick);
                    if (running) handler.postDelayed(tick, ToolsPolicy.periodMs(index));
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    @Override protected void onResume() {
        super.onResume();
        running = true;
        getWindow().getDecorView().post(observeFrames);
        restartSamples();
    }

    private void restartSamples() {
        handler.removeCallbacks(tick);
        deadlines.reset();
        frameNs = gpuNs = frames = gpuFrames = 0;
        cpuStart = Process.getElapsedCpuTime();
        wallStart = SystemClock.uptimeMillis();
        sample();
    }

    @Override protected void onPause() {
        running = false;
        getWindow().getDecorView().removeCallbacks(observeFrames);
        if (observing) {
            getWindow().removeOnFrameMetricsAvailableListener(listener);
            observing = false;
        }
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private String sizes(long available, long total) {
        return getString(R.string.tools_space, Formatter.formatFileSize(this, available),
                Formatter.formatFileSize(this, total));
    }

    private void sample() {
        if (!running) return;
        String unavailable = getString(R.string.tools_missing);
        long now = SystemClock.uptimeMillis(), time = Process.getElapsedCpuTime();
        double percent = ToolsPolicy.cpuPercent(time - cpuStart, now - wallStart);
        cpu.setText(now - wallStart < 100 || Double.isNaN(percent)
                ? getString(R.string.tools_measuring) : getString(R.string.tools_percent, percent));
        cpuStart = time;
        wallStart = now;
        frame.setText(frames == 0 ? unavailable :
                getString(R.string.tools_ms, frameNs / 1_000_000.0 / frames, frames));
        deadline.setText(deadlines.measured == 0 ? unavailable :
                getString(R.string.tools_late, deadlines.late, deadlines.measured,
                        100.0 * deadlines.late / deadlines.measured));
        gpu.setText(gpuFrames == 0 ? unavailable :
                getString(R.string.tools_ms, gpuNs / 1_000_000.0 / gpuFrames, gpuFrames));

        ActivityManager.MemoryInfo ram = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(ram);
        memory.setText(sizes(ram.availMem, ram.totalMem));
        StatFs data = new StatFs(getFilesDir().getAbsolutePath());
        storage.setText(sizes(data.getAvailableBytes(), data.getTotalBytes()));
        Intent status = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = status == null ? -1 : status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = status == null ? -1 : status.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        boolean present = status != null && status.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true);
        battery.setText(present && level >= 0 && scale > 0 && level <= scale
                ? getString(R.string.tools_percent, 100.0 * level / scale) : unavailable);
        int tenth = status == null ? Integer.MIN_VALUE :
                status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        temperature.setText(!present || tenth == Integer.MIN_VALUE ? unavailable :
                getString(R.string.tools_degrees, tenth / 10.0));
        network.setText(transport());
        handler.postDelayed(tick, ToolsPolicy.periodMs(currentMode()));
    }

    private int transport() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        if (cm == null) return R.string.tools_missing;
        Network active = cm.getActiveNetwork();
        if (active == null) return R.string.tools_no_route;
        NetworkCapabilities nc = cm.getNetworkCapabilities(active);
        if (nc == null) return R.string.tools_missing;
        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return R.string.tools_vpn;
        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return R.string.tools_wifi;
        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return R.string.tools_cell;
        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return R.string.tools_eth;
        return R.string.tools_other;
    }
}
