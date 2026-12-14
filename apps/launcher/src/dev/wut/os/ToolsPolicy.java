package dev.wut.os;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/** Host-testable calculations and bounded-memory copy checks. */
final class ToolsPolicy {
    private ToolsPolicy() {}

    static int periodMs(int mode) {
        return mode == 0 ? 5000 : mode == 2 ? 1000 : 2000;
    }

    // Process time accumulates across cores. 200% means two full logical cores.
    static double cpuPercent(long cpuMillis, long wallMillis) {
        return wallMillis > 0 && cpuMillis >= 0 ? cpuMillis * 100.0 / wallMillis : Double.NaN;
    }

    // Per-frame Android deadlines track the current display budget. A missing
    // FrameMetrics callback gives no information about whether a frame was late.
    static final class Deadlines {
        long measured, late;

        void add(long total, long deadline) {
            if (total <= 0 || deadline <= 0) return;
            measured++;
            if (total > deadline) late++;
        }

        void reset() { measured = late = 0; }
    }

    static boolean matches(String name, String query) {
        return name.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT));
    }

    static String displayName(String name) {
        return name.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]", "�");
    }

    static byte[] stream(InputStream in, OutputStream out, long expectedSize) throws IOException {
        if (in == null) throw new IOException("No input stream");
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e); // Required by Android and Java.
        }
        long size = 0;
        byte[] buffer = new byte[64 * 1024];
        int count;
        while ((count = in.read(buffer)) != -1) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            if (count == 0) throw new IOException("Read stalled");
            size += count;
            if (expectedSize >= 0 && size > expectedSize) throw new IOException("Size changed");
            digest.update(buffer, 0, count);
            if (out != null) out.write(buffer, 0, count);
        }
        if (expectedSize >= 0 && size != expectedSize) throw new IOException("Short read");
        return digest.digest();
    }
}
