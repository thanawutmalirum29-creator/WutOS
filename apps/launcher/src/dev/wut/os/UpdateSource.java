package dev.wut.os;

import static dev.wut.os.UpdatePolicy.App;
import static dev.wut.os.UpdatePolicy.Release;
import static dev.wut.os.UpdatePolicy.require;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.IntConsumer;
import javax.net.ssl.HttpsURLConnection;

/** Only fixed public GitHub endpoints. No identifier, account token or package list is sent. */
final class UpdateSource {
    static final String AUTO = "daily";
    static final String WIFI = "wifi";
    static final String PREFETCH = "prefetch";
    final SharedPreferences prefs;
    private final ConnectivityManager connectivity;
    private final Context context;
    private final boolean scheduled;
    private volatile boolean stopped;
    private volatile Network attemptedNetwork;

    static SharedPreferences preferences(Context c) {
        return c.getSharedPreferences("updates", Context.MODE_PRIVATE);
    }

    UpdateSource(Context context) { this(context, false); }

    UpdateSource(Context context, boolean scheduled) {
        this.scheduled = scheduled;
        this.context = context.getApplicationContext();
        prefs = preferences(context);
        connectivity = context.getSystemService(ConnectivityManager.class);
    }

    void stop() { stopped = true; }

    void checkActive() throws InterruptedIOException {
        if (stopped || Thread.currentThread().isInterrupted()
                || (scheduled && !prefs.getBoolean(AUTO, false))) throw new InterruptedIOException();
    }

    private void checkDownload() throws InterruptedIOException {
        checkActive();
        if (scheduled && !prefs.getBoolean(PREFETCH, false)) throw new InterruptedIOException();
    }

    Network network() { return network(false); }

    private Network network(boolean wifiOnly) {
        if (connectivity == null) return null;
        Network active = connectivity.getActiveNetwork();
        NetworkCapabilities caps = active == null ? null : connectivity.getNetworkCapabilities(active);
        if (caps == null || !UpdatePolicy.networkAllowed(
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                wifiOnly || prefs.getBoolean(WIFI, false),
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)))
            return null;
        return active;
    }

    /** A new default network can arrive before the old bound request reports failure. */
    boolean needsReconnect() {
        Network current = network();
        return current == null || !current.equals(attemptedNetwork);
    }

    private HttpsURLConnection open(URL url, long offset, boolean metadata) throws IOException {
        checkActive();
        if (!metadata) checkDownload();
        Network active = network(scheduled && !metadata);
        attemptedNetwork = active;
        if (active == null) throw new IOException();
        // Binding to this network prevents a silent switch to mobile data during Wi-Fi loss.
        HttpsURLConnection connection = (HttpsURLConnection) active.openConnection(url);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", "WutOS-Update");
        connection.setRequestProperty("Accept-Encoding", "identity");
        connection.setRequestProperty("Accept", metadata ? "application/vnd.github+json" :
                "application/octet-stream");
        if (offset > 0) connection.setRequestProperty("Range", "bytes=" + offset + "-");
        return connection;
    }

    Release cached(App app) {
        String version = prefs.getString(app + ".version", null);
        if (version == null) return null;
        try {
            return new Release(app, "v" + version, false, false, app.url(version),
                    "sha256:" + prefs.getString(app + ".hash", ""),
                    prefs.getLong(app + ".size", 0), prefs.getString(app + ".notes", ""));
        } catch (SecurityException invalid) {
            return null;
        }
    }

    static final String RETRY_AT = "githubRetryAt";

    static final class RateLimited extends IOException {
        private static final long serialVersionUID = 1L;
        final long until;

        RateLimited(long until) { this.until = until; }
    }

    Release refresh(App app) throws IOException {
        checkActive();
        long until = prefs.getLong(RETRY_AT, 0);
        long now = System.currentTimeMillis();
        if (until > now && until <= now + UpdatePolicy.MAX_BACKOFF_SECONDS * 1000)
            throw new RateLimited(until);
        HttpsURLConnection connection = open(new URL(app.api()), 0, true);
        try {
            int status = connection.getResponseCode();
            if (status == 403 || status == 429) {
                now = System.currentTimeMillis();
                long delay = UpdatePolicy.retryDelaySeconds(status,
                        connection.getHeaderField("Retry-After"),
                        connection.getHeaderField("X-RateLimit-Remaining"),
                        connection.getHeaderField("X-RateLimit-Reset"), now / 1000);
                if (delay > 0) {
                    long retry = now + delay * 1000;
                    prefs.edit().putLong(RETRY_AT, retry).apply();
                    throw new RateLimited(retry);
                }
            }
            if (status == 404) {
                checkActive();
                prefs.edit().remove(app + ".version")
                        .putLong(app + ".checked", System.currentTimeMillis()).apply();
                return null;
            }
            if (status != 200) throw new IOException();
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int n; (n = input.read(buffer)) >= 0;) {
                    checkActive();
                    require(data.size() + n <= 1024 * 1024);
                    data.write(buffer, 0, n);
                }
                Release release = parse(app, new JSONObject(new String(data.toByteArray(),
                        StandardCharsets.UTF_8)));
                checkActive();
                prefs.edit().putString(app + ".version", release.version)
                        .putString(app + ".hash", release.hash).putLong(app + ".size", release.size)
                        .putString(app + ".notes", release.notes)
                        .putLong(app + ".checked", System.currentTimeMillis()).apply();
                return release;
            } catch (JSONException invalid) {
                throw new SecurityException("Invalid release");
            }
        } finally {
            connection.disconnect();
        }
    }

    static Release parse(App app, JSONObject json) throws JSONException {
        require(!json.isNull("published_at") && !json.getString("published_at").isEmpty());
        String tag = json.getString("tag_name");
        require(tag.startsWith("v") && UpdatePolicy.validVersion(tag.substring(1)));
        String filename = app.filename(tag.substring(1));
        JSONArray assets = json.getJSONArray("assets");
        Release match = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            if (!filename.equals(asset.getString("name"))) continue;
            require(match == null && "uploaded".equals(asset.getString("state")));
            match = new Release(app, tag, json.getBoolean("draft"), json.getBoolean("prerelease"),
                    asset.getString("browser_download_url"), asset.getString("digest"),
                    asset.getLong("size"), json.isNull("body") ? "" : json.getString("body"));
        }
        require(match != null);
        return match;
    }

    File file(Release release) {
        File folder = new File(context.getCacheDir(), "update-" + release.app);
        return new File(folder, release.hash + ".apk");
    }

    /** A scheduled check can only prefetch installed apps and cannot create install sessions. */
    void prefetch(Release release) throws IOException {
        if (!scheduled || release == null || !prefs.getBoolean(PREFETCH, false)
                || network(true) == null) return;
        UpdatePolicy.Package current = UpdateInstall.current(context, release.app);
        if (current == null || !UpdatePolicy.available(release, current)) return;
        File apk = download(release, percent -> {});
        checkDownload();
        try {
            UpdateInstall.inspect(context, new UpdatePolicy.Offer(release.app, release, current), apk);
        } catch (SecurityException invalid) {
            apk.delete();
            throw invalid;
        }
    }

    /** Cache identity is the exact release digest. A different release cannot reuse old ranges. */
    File download(Release release, IntConsumer progress) throws IOException {
        synchronized (release.app) {
            checkDownload();
            File target = file(release);
            File folder = target.getParentFile();
            if (folder == null || (!folder.isDirectory() && !folder.mkdirs())) throw new IOException();
            File[] old = folder.listFiles();
            if (old != null) {
                for (File f : old) if (!f.equals(target) && f.isFile()) f.delete();
            }
            try {
                if (target.length() < release.size) transfer(release, target, progress);
                checkDownload();
                require(target.length() == release.size);
                MessageDigest digest = UpdatePolicy.sha256();
                try (InputStream stream = new FileInputStream(target)) {
                    byte[] block = new byte[65536];
                    for (int n; (n = stream.read(block)) >= 0;) {
                        checkDownload();
                        digest.update(block, 0, n);
                    }
                }
                require(release.hash.equals(UpdatePolicy.hex(digest.digest())));
                return target;
            } catch (SecurityException invalid) {
                target.delete();
                throw invalid;
            }
        }
    }

    private void transfer(Release release, File target, IntConsumer progress) throws IOException {
        long existing = target.length();
        URL url = new URL(release.app.url(release.version));
        for (int hops = 0; hops < 4; hops++) {
            HttpsURLConnection connection = open(url, existing, false);
            try {
                int code = connection.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String location = connection.getHeaderField("Location");
                    require(location != null);
                    url = new URL(location);
                    require(UpdatePolicy.allowedRedirect(url));
                    continue;
                }
                if (code != 206 && code != 200) {
                    if (code == 416) target.delete();
                    throw new IOException();
                }
                long offset = UpdatePolicy.offset(code, existing, release.size,
                        connection.getHeaderField("Content-Range"), connection.getContentLengthLong());
                try (InputStream stream = connection.getInputStream()) {
                    UpdatePolicy.copyResponse(target, stream, offset, release.size,
                            this::checkDownload, progress);
                }
                return;
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException();
    }
}
