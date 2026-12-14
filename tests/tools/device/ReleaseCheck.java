package dev.wut.os;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.Arrays;

/** Offline Android package checks. This fixture has no Internet or install permission. */
final class ReleaseCheck {
    private static final UpdatePolicy.App APP = UpdatePolicy.App.BROWSER;

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void rejected(Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Unexpected package accepted");
        } catch (SecurityException expected) {
            // A mismatch must be rejected before Android's installer is invoked.
        }
    }

    static String exercise(Context context) throws Exception {
        // A suspended API quota must cover both repos and survive a new source,
        // without opening any connections or losing cached release metadata.
        long retry = System.currentTimeMillis() + 60000;
        android.content.SharedPreferences prefs = UpdateSource.preferences(context);
        prefs.edit().putLong(UpdateSource.RETRY_AT, retry).apply();
        try {
            for (UpdatePolicy.App app : UpdatePolicy.App.values()) {
                try {
                    new UpdateSource(context).refresh(app);
                    throw new AssertionError("Quota was ignored");
                } catch (UpdateSource.RateLimited expected) {
                    check(expected.until == retry, "Retry deadline changed");
                }
            }
        } finally {
            prefs.edit().remove(UpdateSource.RETRY_AT).apply();
        }
        File fixture = new File(context.getApplicationInfo().sourceDir);
        UpdatePolicy.Release wrong = new UpdatePolicy.Release(APP, "v0.1.9", false, false,
                APP.url("0.1.9"), "sha256:" + UpdatePolicy.hex(new byte[32]), fixture.length(), "");
        UpdatePolicy.Package installed = UpdateInstall.current(context, APP);
        rejected(() -> UpdateInstall.inspect(context, new UpdatePolicy.Offer(APP, wrong, installed), fixture));
        if (!Arrays.asList(context.getAssets().list("")).contains("browser.json"))
            return "unrelated package rejected";

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[65536];
        try (InputStream in = context.getAssets().open("browser.json")) {
            for (int n; (n = in.read(buffer)) >= 0;) bytes.write(buffer, 0, n);
        }
        JSONObject verified = new JSONObject(bytes.toString("UTF-8"));
        String version = verified.getString("version");
        long size;
        try (android.content.res.AssetFileDescriptor fd = context.getAssets().openFd("WutBrowser.apk")) {
            size = fd.getLength();
        }
        JSONObject asset = new JSONObject().put("name", APP.filename(version)).put("state", "uploaded")
                .put("browser_download_url", verified.getString("source")).put("size", size)
                .put("digest", "sha256:" + verified.getString("sha256"));
        JSONObject record = new JSONObject().put("tag_name", "v" + version)
                .put("published_at", "fixture").put("draft", false).put("prerelease", false)
                .put("assets", new JSONArray().put(asset));
        UpdatePolicy.Release release = UpdateSource.parse(APP, record);
        UpdateSource source = new UpdateSource(context);
        File cached = source.file(release);
        check(cached.getParentFile().mkdirs() || cached.getParentFile().isDirectory(), "cache");
        try (FileOutputStream out = new FileOutputStream(cached);
             InputStream in = context.getAssets().open("WutBrowser.apk")) {
            for (int n; (n = in.read(buffer)) >= 0;) out.write(buffer, 0, n);
        }
        check(cached.equals(source.download(release, ignored -> {})), "cached digest mismatch");
        UpdatePolicy.Offer offer = new UpdatePolicy.Offer(APP, release, installed);
        UpdatePolicy.Package expected = new UpdatePolicy.Package(verified.getString("package"),
                version, verified.getLong("code"), verified.getString("signer"));
        boolean same = expected.matches(installed);
        if (same) {
            rejected(() -> UpdateInstall.inspect(context, offer, cached));
        } else {
            check(expected.matches(UpdateInstall.inspect(context, offer, cached)),
                    "Android and the host disagree on package identity");
            UpdatePolicy.Offer changed = new UpdatePolicy.Offer(APP, release,
                    installed == null ? expected : null);
            rejected(() -> UpdateInstall.inspect(context, changed, cached));
        }

        // Keep the file size intact. A digest failure must discard the partial file.
        try (RandomAccessFile changed = new RandomAccessFile(cached, "rw")) {
            int first = changed.read();
            changed.seek(0);
            changed.write(first ^ 1);
        }
        try {
            source.download(release, ignored -> {});
            throw new AssertionError("Corrupt cache accepted");
        } catch (SecurityException expectedError) {
            check(!cached.exists(), "Corrupt cache retained");
        }
        return "Wut Browser " + version + (same ? " reinstall rejected" : " verified by Android")
                + ", corrupt cache rejected";
    }
}
