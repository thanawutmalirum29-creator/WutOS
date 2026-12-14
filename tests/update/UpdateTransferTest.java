package dev.wut.os;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/** Exercise the production response writer with private files and synthetic HTTP bodies. */
public final class UpdateTransferTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) throws IOException {
        byte[] apk = new byte[160_017];
        new Random(23).nextBytes(apk);
        File cache = File.createTempFile("wut-update-", ".apk");
        try {
            AtomicInteger progress = new AtomicInteger();
            try {
                UpdatePolicy.copyResponse(cache, new ByteArrayInputStream(apk), 0, apk.length,
                        () -> { if (progress.get() > 0) throw new InterruptedIOException(); },
                        progress::set);
                throw new AssertionError("Pause ignored");
            } catch (InterruptedIOException paused) {
                check(cache.length() > 0 && cache.length() < apk.length, "Missing partial file");
            }
            int saved = (int) cache.length();
            check(Arrays.equals(Files.readAllBytes(cache.toPath()), Arrays.copyOf(apk, saved)),
                    "Wrong prefix retained");
            try {
                // A late response after cancellation must not truncate the saved prefix.
                UpdatePolicy.copyResponse(cache, new ByteArrayInputStream(apk), 0, apk.length,
                        () -> { throw new InterruptedIOException(); }, progress::set);
                throw new AssertionError("Canceled response accepted");
            } catch (InterruptedIOException stopped) {
                check(cache.length() == saved, "Canceled response replaced partial file");
            }
            try {
                UpdatePolicy.copyResponse(cache, new ByteArrayInputStream(new byte[0]), 0, apk.length,
                        () -> {}, progress::set);
                throw new AssertionError("Missing replacement accepted");
            } catch (IOException empty) {
                check(cache.length() == saved, "Missing replacement erased partial file");
            }
            long append = UpdatePolicy.offset(206, saved, apk.length,
                    "bytes " + saved + "-" + (apk.length - 1) + "/" + apk.length, apk.length - saved);
            UpdatePolicy.copyResponse(cache, new ByteArrayInputStream(apk, saved, apk.length - saved),
                    append, apk.length, () -> {}, progress::set);
            check(progress.get() == 100 && Arrays.equals(apk, Files.readAllBytes(cache.toPath())),
                    "Range resume did not reproduce original bytes");

            try {
                UpdatePolicy.copyResponse(cache, new ByteArrayInputStream(apk, 0, 41),
                        0, apk.length, () -> {}, progress::set);
                throw new AssertionError("Short body accepted");
            } catch (IOException truncated) {
                check(cache.length() == 41, "Short body lost");
            }
            long replace = UpdatePolicy.offset(200, cache.length(), apk.length, null, apk.length);
            UpdatePolicy.copyResponse(cache, new ByteArrayInputStream(apk), replace, apk.length,
                    () -> {}, progress::set);
            check(Arrays.equals(apk, Files.readAllBytes(cache.toPath())), "Full response appended");

            Files.delete(cache.toPath());
            try {
                UpdatePolicy.copyResponse(cache, new ByteArrayInputStream(apk, saved, apk.length - saved),
                        append, apk.length, () -> {}, progress::set);
                throw new AssertionError("Range used without prefix");
            } catch (IOException evicted) {
                check(!cache.exists(), "Suffix stored without prefix");
            }
            try {
                UpdatePolicy.copyResponse(cache, new ByteArrayInputStream(apk), 0, apk.length - 1,
                        () -> {}, progress::set);
                throw new AssertionError("Oversize body accepted");
            } catch (SecurityException rejected) {
                check(cache.length() < apk.length, "Oversize bytes written");
            }
        } finally {
            Files.deleteIfExists(cache.toPath());
        }
        System.out.println("Update transfer passed pause, late cancellation, empty response, range resume, "
                + "short response, full replacement, cache eviction and oversize tests");
    }
}
