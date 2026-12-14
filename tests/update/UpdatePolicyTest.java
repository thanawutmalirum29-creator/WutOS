package dev.wut.os;

import java.io.File;
import java.io.FileOutputStream;
import java.net.URL;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.nio.charset.StandardCharsets;

import static dev.wut.os.UpdatePolicy.*;
import static dev.wut.os.UpdatePolicy.Package;

/** Offline policy checks. Signed APK and Android installation tests are separate gates. */
public final class UpdatePolicyTest {
    private static final String BASE =
            "f6f43b64e6b72125a3cb1258d91ad94797913534bb5a7e34a2e24249b400284d";
    private static final String NEW =
            "7a33c8472b5b3dd71e633bd0d7d8f75e2481479520e5612719a23e8cfeb93591";
    private static final String OS_CERT = hex(sha256().digest("fixture".getBytes(StandardCharsets.UTF_8)));
    private static int count;

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Condition " + count + " failed");
        count++;
    }

    private static void reject(Runnable test) {
        try {
            test.run();
            throw new AssertionError("Rejected input was accepted at test " + count);
        } catch (SecurityException expected) {
            count++;
        }
    }

    private static Release stable(App app, String version, String digest) {
        return new Release(app, "v" + version, false, false, app.url(version),
                "sha256:" + digest, 13238406, "Fixture");
    }

    private static void offers(Release browser, Package before, Package after, Release os) {
        Offer update = new Offer(App.BROWSER, browser, before);
        check(update.canUpdate() && update.stillEligible(before));
        check(update.refreshed(stable(App.BROWSER, "0.1.9", NEW)) == update);
        check(update.refreshed(null) == null && update.refreshed(os) == null);
        check(update.refreshed(stable(App.BROWSER, "0.2.0", NEW)) == null);
        check(update.refreshed(stable(App.BROWSER, "0.1.9", BASE)) == null);
        check(update.refreshed(new Release(App.BROWSER, "v0.1.9", false, false,
                App.BROWSER.url("0.1.9"), "sha256:" + NEW, browser.size - 1, "")) == null);
        // A queued update cannot silently become a fresh installation, or vice versa.
        check(!update.stillEligible(null) && !update.stillEligible(after));
        check(!update.stillEligible(new Package(before.id, before.version, 8, before.signer)));
        check(!update.stillEligible(new Package(before.id, "0.1.7", before.code, before.signer)));
        check(!update.stillEligible(new Package(before.id, before.version, before.code, OS_CERT)));
        Offer get = new Offer(App.BROWSER, null, null);
        check(!get.canUpdate() && !get.stillEligible(null));
        Offer firstDownload = get.refreshed(browser);
        check(!firstDownload.canUpdate() && firstDownload.stillEligible(null));
        check(!firstDownload.stillEligible(before));
        check(firstDownload.refreshed(stable(App.BROWSER, "0.2.0", NEW)) == null);
        check(new Offer(App.OS, null, null).refreshed(os) == null);
        check(new Offer(App.BROWSER, null, before).refreshed(browser) == null);
    }

    private static void networks() {
        check(networkAllowed(true, true, true, true, false));
        check(networkAllowed(true, true, false, false, true));
        check(!networkAllowed(false, true, false, true, false));
        check(!networkAllowed(true, false, false, true, false));
        check(!networkAllowed(true, true, true, false, true));
        check(!networkAllowed(true, true, true, true, true));
        check(!networkAllowed(true, true, true, false, false));
    }

    private static void redirects() throws Exception {
        check(allowedRedirect(new URL("https://release-assets.githubusercontent.com/asset?sig=test")));
        check(allowedRedirect(new URL("https://objects.githubusercontent.com/id")));
        for (String url : new String[]{"http://release-assets.githubusercontent.com/id",
                "https://objects.githubusercontent.com.invalid/id",
                "https://name@objects.githubusercontent.com/id",
                "https://objects.githubusercontent.com:8443/id",
                "https://objects.githubusercontent.com/id#x"}) {
            check(!allowedRedirect(new URL(url)));
        }
    }

    private static void abis() throws Exception {
        String[] device = {"x86_64", "x86"};
        File fixture = File.createTempFile("wut-abi-", ".apk");
        try {
            check(!supportsAbi(fixture, device));
            String[] entries = {"classes.dex", "lib/arm64-v8a/libtest.so", "lib/x86_64/libtest.so"};
            for (int limit = 1; limit <= entries.length; limit++) {
                try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(fixture))) {
                    for (int i = 0; i < limit; i++) {
                        zip.putNextEntry(new ZipEntry(entries[i]));
                        zip.closeEntry();
                    }
                }
                check(supportsAbi(fixture, device) == (limit != 2));
            }
        } finally {
            if (!fixture.delete()) fixture.deleteOnExit();
        }
    }

    public static void main(String[] args) throws Exception {
        // The launcher must recognize its own installed version in Update Center.
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        Element manifest = factory.newDocumentBuilder().parse(
                new File("apps/launcher/AndroidManifest.xml")).getDocumentElement();
        check(trusted(App.OS, new Package(manifest.getAttribute("package"),
                manifest.getAttribute("android:versionName"),
                Long.parseLong(manifest.getAttribute("android:versionCode")), OS_CERT)));
        abis();
        Release first = stable(App.BROWSER, "0.1.8", BASE);
        Release browser = stable(App.BROWSER, "0.1.9", NEW);
        Release os = stable(App.OS, "0.1.1", NEW);
        Package before = new Package("dev.wut.browser", "0.1.8", 9, BROWSER_CERT);
        Package after = new Package("dev.wut.browser", "0.1.9", 10, BROWSER_CERT);
        Package home = new Package("dev.wut.os", "0.1.0", 1, OS_CERT);
        Package homeNext = new Package("dev.wut.os", "0.1.1", 2, OS_CERT);
        offers(browser, before, after, os);
        networks();
        check(retryDelaySeconds(200, "10", "0", "2000", 1000) == 0);
        check(retryDelaySeconds(403, null, "1", "2000", 1000) == 0);
        check(retryDelaySeconds(403, "0", null, null, 1000) == 0);
        check(retryDelaySeconds(403, "12", "1", "2000", 1000) == 12);
        check(retryDelaySeconds(403, "12", "0", "2000", 1000) == 1000);
        check(retryDelaySeconds(429, "120", "0", "1100", 1000) == 120);
        check(retryDelaySeconds(429, "-20", null, "1100", 1000) == 60);
        check(retryDelaySeconds(429, "999999999999999999999", null, null, 0) == 60);
        check(retryDelaySeconds(403, null, "0", "999", 1000) == 60);
        check(retryDelaySeconds(429, "999999", null, null, 0) == 86400);
        check(App.BROWSER.api().equals("https://api.github.com/repos/thanawutmalirum29-creator/Wut-Browser/releases/latest"));
        check(App.OS.url("0.1.1").equals("https://github.com/thanawutmalirum29-creator/WutOS/releases/download/v0.1.1/WutOS.apk"));
        check(App.BROWSER.url("0.1.9").endsWith("/v0.1.9/wut-browser-0.1.9.apk"));
        check(compare("0.1.10", "0.1.9") > 0 && compare("1.0.0", "0.99.1") > 0);
        check(compare("1.2.3", "1.2.3") == 0);
        for (String invalid : new String[]{"1", "0.1", "01.2.3", "1.2.3-preview", "1.2.3+4",
                "1.2.3/other", "1.2.3\n", "9999999999999999.2.3", null}) {
            check(!validVersion(invalid));
        }
        reject(() -> stable(App.BROWSER, "0.1.7", BASE));
        reject(() -> stable(App.BROWSER, "0.1.8", NEW));
        reject(() -> stable(App.BROWSER, "0.1.9", "abc"));
        for (boolean draft : new boolean[]{true, false}) {
            reject(() -> new Release(App.OS, "v0.1.1", draft, !draft, App.OS.url("0.1.1"),
                    "sha256:" + NEW, 1, ""));
        }
        reject(() -> new Release(App.OS, "v0.1.1", false, false, App.BROWSER.url("0.1.1"),
                "sha256:" + NEW, 1, ""));
        reject(() -> new Release(App.OS, "v0.1.1", false, false, App.OS.url("0.1.1"),
                "sha256:" + NEW, 256L * 1024 * 1024 + 1, ""));
        check(available(first, null) && available(browser, before));
        check(!available(first, before) && !available(first, after));
        check(!available(os, null) && available(os, home));
        check(!available(browser, new Package("dev.wut.browser", "0.1.8", 9, OS_CERT)));
        check(!available(browser, home));
        verify(first, null, before, 0, 26, 26, false);
        verify(browser, null, after, 0, 26, 37, false);
        verify(browser, before, after, 9, 26, 36, false);
        verify(os, home, homeNext, 1, 26, 36, false);
        reject(() -> verify(first, after, before, 10, 26, 36, false));
        reject(() -> verify(browser, before, after, 9, 37, 36, false));
        reject(() -> verify(browser, before, after, 9, 26, 36, true));
        reject(() -> verify(browser, before, null, 9, 26, 36, false));
        reject(() -> verify(browser, null, after, 11, 26, 36, false));
        for (Package bad : new Package[]{
                new Package("dev.wut.browser", "0.1.9", 10, OS_CERT),
                new Package("dev.wut.browser", "0.1.9", 9, BROWSER_CERT),
                new Package("dev.wut.browser", "0.1.8", 10, BROWSER_CERT),
                new Package("dev.wut.other", "0.1.9", 10, BROWSER_CERT)}) {
            reject(() -> verify(browser, before, bad, 0, 26, 36, false));
            check(!after.matches(bad));
        }
        reject(() -> verify(os, home, new Package("dev.wut.os", "0.1.1", 2, BROWSER_CERT),
                1, 26, 36, false));
        check(after.matches(new Package("dev.wut.browser", "0.1.9", 10, BROWSER_CERT)));
        check(!after.matches(null));
        check(offset(200, 5, 100, null, 100) == 0);
        check(offset(206, 5, 100, "bytes 5-99/100", 95) == 5);
        check(offset(206, 5, 100, "bytes 5-99/100", -1) == 5);
        reject(() -> offset(206, 5, 100, "bytes 0-99/100", 100));
        reject(() -> offset(206, 5, 100, "bytes 5-99/101", 95));
        reject(() -> offset(206, 5, 100, "bytes 5-99/100", 94));
        reject(() -> offset(200, 5, 100, null, 95));
        reject(() -> offset(200, 5, 100, "bytes 5-99/100", -1));
        reject(() -> offset(416, 5, 100, null, -1));
        reject(() -> offset(206, 100, 100, null, -1));
        check(hex(sha256().digest("abc".getBytes(StandardCharsets.US_ASCII))).equals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
        redirects();
        System.out.println("Update policy passed " + count + " checks and 4 valid upgrade paths");
    }
}
