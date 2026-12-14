package dev.wut.os.upgrade.test;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Collections;

/** Separate, test-only APK. Android requires the same certificate as the target. */
public final class Retention extends Instrumentation {
    private static final String FOLDER = "folder.f5b616a6-49aa-4801-a772-7caccde3c183";
    private static final String NAME = "ทดสอบ";
    private static final String SETTINGS = "com.android.settings/com.android.settings.Settings";
    private static final String FILE = "wut-upgrade-test.bin";
    private boolean seed, previous;

    @Override public void onCreate(Bundle extras) {
        super.onCreate(extras);
        seed = "seed".equals(extras.getString("phase"));
        previous = seed || "unchanged".equals(extras.getString("phase"));
        start();
    }

    @Override @SuppressWarnings("deprecation")
    public void onStart() {
        Bundle report = new Bundle();
        try {
            Context app = getTargetContext();
            PackageInfo info = app.getPackageManager().getPackageInfo("dev.wut.os", 0);
            check("dev.wut.os".equals(app.getPackageName()), "wrong target");
            check(previous ? info.versionCode == 2 && "0.1.1".equals(info.versionName)
                    : info.versionCode > 2 && !"0.1.1".equals(info.versionName), "wrong build");
            if (seed) write(app, info);
            // Exercise the actual launcher in a fresh process on each version.
            Activity home = startActivitySync(new Intent(Intent.ACTION_MAIN)
                    .setClassName(app, "dev.wut.os.HomeActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();
            boolean[] rendered = new boolean[1];
            runOnMainSync(() -> {
                rendered[0] = hasFolder(home.getWindow().getDecorView());
                home.finish();
            });
            check(rendered[0], "Home did not render the saved Thai folder");
            read(app, info);
            report.putString("stream", (seed ? "Seeded" : "Retained") + " Home, folder, dock, "
                    + "keyboard, update preferences, file, UID and firstInstallTime on "
                    + info.versionName + " (" + info.versionCode + ")");
            finish(Activity.RESULT_OK, report);
        } catch (Throwable error) {
            report.putString("stream", android.util.Log.getStackTraceString(error));
            finish(Activity.RESULT_CANCELED, report);
        }
    }

    private static void write(Context app, PackageInfo info) throws IOException {
        check(app.getSharedPreferences("wut", 0).edit()
                .putBoolean("welcome", true).putInt("theme", 3).putInt("wallpaper", 2)
                .putBoolean("preview.SLEEP_AOD", true).putInt("motion.level", 1)
                .putString("dock", SETTINGS).putStringSet("folders", Collections.singleton(FOLDER))
                .putString("title." + FOLDER, NAME).putStringSet(FOLDER, Collections.singleton(SETTINGS))
                .commit(), "save Home");
        check(app.getSharedPreferences("wut_keyboard", 0).edit()
                .putInt("theme", 2).putInt("height", 2).putInt("haptics", 1).commit(), "save keyboard");
        check(app.getSharedPreferences("updates", 0).edit().putBoolean("wifi", true).commit(), "save Wi-Fi");
        try (DataOutputStream out = new DataOutputStream(app.openFileOutput(FILE, Context.MODE_PRIVATE))) {
            out.writeUTF("ข้อมูลตัวอย่าง");
            out.writeLong(info.firstInstallTime);
            out.writeInt(app.getApplicationInfo().uid);
        }
    }

    private static void read(Context app, PackageInfo info) throws IOException {
        SharedPreferences home = app.getSharedPreferences("wut", 0);
        check(home.getBoolean("welcome", false) && home.getInt("theme", -1) == 3
                && home.getInt("wallpaper", -1) == 2 && home.getBoolean("preview.SLEEP_AOD", false)
                && home.getInt("motion.level", -1) == 1, "Home and display preferences");
        check(SETTINGS.equals(home.getString("dock", null))
                && Collections.singleton(FOLDER).equals(home.getStringSet("folders", null))
                && NAME.equals(home.getString("title." + FOLDER, null))
                && Collections.singleton(SETTINGS).equals(home.getStringSet(FOLDER, null)), "folder or dock");
        SharedPreferences keyboard = app.getSharedPreferences("wut_keyboard", 0);
        check(keyboard.getInt("theme", -1) == 2 && keyboard.getInt("height", -1) == 2
                && keyboard.getInt("haptics", -1) == 1, "keyboard preferences");
        check(app.getSharedPreferences("updates", 0).getBoolean("wifi", false), "Wi-Fi preference");
        try (DataInputStream in = new DataInputStream(app.openFileInput(FILE))) {
            check("ข้อมูลตัวอย่าง".equals(in.readUTF()), "private data");
            check(info.firstInstallTime > 0 && in.readLong() == info.firstInstallTime, "firstInstallTime");
            check(in.readInt() == app.getApplicationInfo().uid && in.read() == -1, "app UID or file size");
        }
    }

    private static boolean hasFolder(View view) {
        if (view instanceof TextView && NAME.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasFolder(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
