package dev.wut.os;

import static dev.wut.os.UpdatePolicy.App;
import static dev.wut.os.UpdatePolicy.Offer;
import static dev.wut.os.UpdatePolicy.Package;
import static dev.wut.os.UpdatePolicy.Release;
import static dev.wut.os.UpdatePolicy.require;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;

/** Stage a verified single APK in Android's installer. Android owns approval and installation. */
final class UpdateInstall {
    static final String SESSION = "session";
    static final String STATUS = "status";
    static final int WAITING = Integer.MAX_VALUE;

    @SuppressWarnings("deprecation")
    private static int flags() {
        return Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES
                : PackageManager.GET_SIGNATURES;
    }

    @SuppressWarnings("deprecation")
    private static Package describe(PackageInfo info) {
        Signature[] signers = Build.VERSION.SDK_INT >= 28
                ? (info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners())
                : info.signatures;
        String signer = signers != null && signers.length == 1
                ? UpdatePolicy.hex(UpdatePolicy.sha256().digest(signers[0].toByteArray())) : "";
        long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
        return new Package(info.packageName, info.versionName, code, signer);
    }

    static Package current(Context context, App app) {
        try {
            return describe(context.getPackageManager().getPackageInfo(app.id, flags()));
        } catch (PackageManager.NameNotFoundException missing) {
            return null;
        }
    }

    static Package inspect(Context context, Offer offer, File apk) {
        Release release = offer.release;
        PackageInfo info = context.getPackageManager().getPackageArchiveInfo(apk.getPath(), flags());
        require(info != null && info.applicationInfo != null);
        require(UpdatePolicy.supportsAbi(apk, Build.SUPPORTED_ABIS));
        Package candidate = describe(info);
        ApplicationInfo app = info.applicationInfo;
        long floor = UpdateSource.preferences(context).getLong(release.app + ".floor", 0);
        Package installed = current(context, release.app);
        require(offer.stillEligible(installed));
        UpdatePolicy.verify(release, installed, candidate, floor,
                app.minSdkVersion, Build.VERSION.SDK_INT,
                (app.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0);
        return candidate;
    }

    static void stage(Context context, UpdateSource source, Offer offer, File apk)
            throws IOException {
        Release release = offer.release;
        Package candidate = inspect(context, offer, apk);
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(release.app.id);
        params.setSize(release.size);
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
        }
        int id = installer.createSession(params);
        boolean submitted = false;
        try (PackageInstaller.Session session = installer.openSession(id)) {
            MessageDigest digest = UpdatePolicy.sha256();
            try (InputStream input = new FileInputStream(apk);
                    OutputStream out = session.openWrite("base.apk", 0, release.size)) {
                byte[] buffer = new byte[65536];
                for (int n; (n = input.read(buffer)) >= 0;) {
                    source.checkActive();
                    digest.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
                session.fsync(out);
            }
            // Recheck exactly what was staged and close the window for a concurrent upgrade.
            require(release.hash.equals(UpdatePolicy.hex(digest.digest())));
            require(candidate.matches(inspect(context, offer, apk)));
            source.checkActive();
            Intent callback = new Intent(context, UpdateResult.class).setAction(action(id));
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            // PackageInstaller supplies status and confirmation extras. The target is explicit.
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent result = PendingIntent.getBroadcast(context, id, callback, flags);
            if (!source.prefs.edit().putInt(SESSION, id).putInt(STATUS, WAITING)
                    .putString("product", release.app.name()).putString("expected", candidate.version)
                    .putString("certificate", candidate.signer).putLong("code", candidate.code)
                    .commit()) throw new IOException();
            source.checkActive();
            session.commit(result.getIntentSender());
            submitted = true;
        } finally {
            if (!submitted) {
                if (source.prefs.getInt(SESSION, -1) == id) clear(source.prefs);
                abandon(context, id);
            }
        }
    }

    static String action(int id) { return "dev.wut.os.UPDATE_RESULT." + id; }

    static boolean installed(Context c, App app) {
        SharedPreferences p = UpdateSource.preferences(c);
        Package expected = new Package(app.id, p.getString("expected", ""),
                p.getLong("code", -1), p.getString("certificate", ""));
        if (!expected.matches(current(c, app))) return false;
        p.edit().putLong(app + ".floor", expected.code).apply();
        return true;
    }

    static void abandon(Context c, int id) {
        try {
            c.getPackageManager().getPackageInstaller().abandonSession(id);
        } catch (IllegalStateException | SecurityException closed) {
            // The system may already have completed or discarded the session.
        }
    }

    static void clear(SharedPreferences p) {
        p.edit().remove(SESSION).remove(STATUS).remove("product")
                .remove("expected").remove("certificate").remove("code").apply();
    }

    private UpdateInstall() {}
}
