package dev.wut.os;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Enumeration;
import java.util.function.IntConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;

/** Fixed release channels and fail-closed install rules. No Android or network dependencies. */
final class UpdatePolicy {
    private static final String OWNER = "thanawutmalirum29-creator";
    static final String BROWSER_CERT =
            "ed720ec7c91be313ee8ea4bc401e82aa1229abacd2353de7ebea0f49164aed71";
    private static final String BROWSER_BASE =
            "f6f43b64e6b72125a3cb1258d91ad94797913534bb5a7e34a2e24249b400284d";
    private static final Pattern VERSION = Pattern.compile(
            "(?:0|[1-9][0-9]{0,7})(?:\\.(?:0|[1-9][0-9]{0,7})){2}");
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");

    enum App {
        BROWSER("Wut-Browser", "dev.wut.browser"), OS("WutOS", "dev.wut.os");

        final String repo, id;

        App(String repo, String id) {
            this.repo = repo;
            this.id = id;
        }

        String api() {
            return "https://api.github.com/repos/" + OWNER + "/" + repo + "/releases/latest";
        }

        String filename(String version) {
            return this == OS ? "WutOS.apk" : "wut-browser-" + version + ".apk";
        }

        String url(String version) {
            return "https://github.com/" + OWNER + "/" + repo + "/releases/download/v"
                    + version + "/" + filename(version);
        }
    }

    static final class Release {
        final App app;
        final String version, hash, notes;
        final long size;

        Release(App app, String tag, boolean draft, boolean prerelease, String url,
                String digest, long size, String notes) {
            require(!draft && !prerelease && tag.startsWith("v"));
            this.app = app;
            version = tag.substring(1);
            require(validVersion(version) && app.url(version).equals(url));
            require(size > 0 && size <= 256L * 1024 * 1024 && digest.startsWith("sha256:"));
            hash = digest.substring(7);
            require(HASH.matcher(hash).matches());
            if (app == App.BROWSER) {
                require(compare(version, "0.1.8") >= 0);
                if ("0.1.8".equals(version)) require(BROWSER_BASE.equals(hash));
            }
            this.size = size;
            this.notes = notes.substring(0, Math.min(32768, notes.length()));
        }
    }

    static final class Package {
        final String id, version, signer;
        final long code;

        Package(String id, String version, long code, String signer) {
            this.id = id;
            this.version = version;
            this.code = code;
            this.signer = signer;
        }

        boolean matches(Package actual) {
            return actual != null && id.equals(actual.id) && version.equals(actual.version)
                    && code == actual.code && signer.equals(actual.signer);
        }
    }

    /** The card the user chose. A background check must never silently change its target. */
    static final class Offer {
        final App app;
        final Release release;
        final Package installed;

        Offer(App app, Release release, Package installed) {
            this.app = app;
            this.release = release;
            this.installed = installed;
        }

        boolean canUpdate() {
            return installed != null && stillEligible(installed);
        }

        Offer refreshed(Release latest) {
            if (latest == null || latest.app != app) return null;
            // Only the explicit Get Browser action can start without a known release.
            if (release == null) return app == App.BROWSER && installed == null
                    ? new Offer(app, latest, null) : null;
            return release.app == app && release.version.equals(latest.version)
                    && release.size == latest.size && release.hash.equals(latest.hash) ? this : null;
        }

        boolean stillEligible(Package current) {
            return release != null && release.app == app && available(release, installed)
                    && (installed == null ? current == null : installed.matches(current));
        }
    }

    static boolean trusted(App app, Package current) {
        if (current == null) return app == App.BROWSER;
        return app.id.equals(current.id) && validVersion(current.version) && current.code > 0
                && current.signer != null && HASH.matcher(current.signer).matches()
                && (app != App.BROWSER || BROWSER_CERT.equals(current.signer));
    }

    static boolean available(Release release, Package current) {
        return trusted(release.app, current)
                && (current == null || compare(release.version, current.version) > 0);
    }

    static void verify(Release release, Package current, Package candidate, long highestCode,
                       int minSdk, int deviceSdk, boolean debuggable) {
        require(available(release, current));
        require(candidate != null && release.app.id.equals(candidate.id));
        require(release.version.equals(candidate.version));
        require(minSdk > 0 && minSdk <= deviceSdk && !debuggable);
        require(candidate.code > 0 && candidate.code >= highestCode);
        if (current != null) {
            require(candidate.code > current.code && current.signer.equals(candidate.signer));
        }
        if (release.app == App.BROWSER) {
            require(BROWSER_CERT.equals(candidate.signer));
            require("0.1.8".equals(release.version) ? candidate.code == 9 : candidate.code > 9);
        }
    }

    /** Android performs the final compatibility check. Inspect library paths without extraction. */
    static boolean supportsAbi(File archive, String[] supported) {
        boolean nativeCode = false;
        try (ZipFile zip = new ZipFile(archive)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (!name.startsWith("lib/") || !name.endsWith(".so")) continue;
                int boundary = name.indexOf('/', 4);
                if (boundary < 5 || boundary != name.lastIndexOf('/')) return false;
                nativeCode = true;
                String arch = name.substring(4, boundary);
                for (String abi : supported) if (abi.equals(arch)) return true;
            }
            return !nativeCode;
        } catch (IOException invalid) {
            return false;
        }
    }

    // Both repositories share the anonymous GitHub API quota. An unrelated 403
    // must remain an access error. GitHub sends numeric Retry-After in seconds.
    static final long MAX_BACKOFF_SECONDS = 86400;

    private static long seconds(String field) {
        if (field == null || !field.matches("[0-9]{1,12}")) return 0;
        return Long.parseLong(field);
    }

    static long retryDelaySeconds(int status, String retryAfter, String remaining,
                                  String reset, long nowSeconds) {
        if (status != 403 && status != 429) return 0;
        boolean exhausted = "0".equals(remaining);
        long delay = seconds(retryAfter);
        if (status == 403 && !exhausted && delay == 0) return 0;
        if (exhausted) delay = Math.max(delay, seconds(reset) - nowSeconds);
        return delay > 0 ? Math.min(delay, MAX_BACKOFF_SECONDS) : 60;
    }

    static boolean validVersion(String version) {
        return version != null && VERSION.matcher(version).matches();
    }

    static int compare(String a, String b) {
        require(validVersion(a) && validVersion(b));
        String[] left = a.split("\\.");
        String[] right = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int order = Integer.compare(Integer.parseInt(left[i]), Integer.parseInt(right[i]));
            if (order != 0) return order;
        }
        return 0;
    }

    static boolean allowedRedirect(URL next) {
        return "https".equals(next.getProtocol()) && next.getUserInfo() == null
                && next.getRef() == null && next.getPort() == -1
                && ("release-assets.githubusercontent.com".equals(next.getHost())
                || "objects.githubusercontent.com".equals(next.getHost()));
    }

    static boolean networkAllowed(boolean internet, boolean validated, boolean wifiOnly,
                                  boolean wifi, boolean cellular) {
        return internet && validated && (!wifiOnly || (wifi && !cellular));
    }

    /** A server ignoring Range must replace the partial file. Never append a full response. */
    static long offset(int status, long existing, long expected, String range, long length) {
        require(existing >= 0 && existing < expected);
        long start = status == 200 ? 0 : existing;
        if (status == 200) {
            require(range == null);
        } else {
            require(status == 206 && start > 0);
            require(("bytes " + start + "-" + (expected - 1) + "/" + expected).equals(range));
        }
        require(length == -1 || length == expected - start);
        return start;
    }

    interface DownloadCheck { void check() throws IOException; }

    /** Keep a truncated body for the next validated Range request. */
    static void copyResponse(File target, InputStream stream, long offset, long expected,
                             DownloadCheck active, IntConsumer progress) throws IOException {
        active.check();
        // A server can ignore Range. Keep the old prefix until the replacement starts.
        byte[] block = new byte[65536];
        int n = stream.read(block);
        active.check();
        if (n <= 0) throw new IOException();
        // The cache may have been evicted while waiting for the server.
        if (offset > 0 && target.length() != offset) throw new IOException();
        int previous = -1;
        try (FileOutputStream output = new FileOutputStream(target, offset > 0)) {
            do {
                require(offset + n <= expected);
                output.write(block, 0, n);
                offset += n;
                int percent = (int) (offset * 100 / expected);
                if (percent != previous) {
                    progress.accept(percent);
                    previous = percent;
                }
                n = stream.read(block);
                active.check();
            } while (n >= 0);
        }
        if (offset != expected) throw new IOException();
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    static String hex(byte[] digest) {
        String digits = "0123456789abcdef";
        StringBuilder result = new StringBuilder();
        for (byte b : digest) result.append(digits.charAt((b & 255) >>> 4)).append(digits.charAt(b & 15));
        return result.toString();
    }

    static void require(boolean condition) {
        if (!condition) throw new SecurityException("Update rejected");
    }

    private UpdatePolicy() {}
}
