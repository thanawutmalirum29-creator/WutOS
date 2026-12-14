package dev.wut.os;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

public final class ToolsTest {
    private static int checks;
    private static void check(boolean condition) {
        checks++;
        if (!condition) throw new AssertionError("Tools check " + checks);
    }

    private interface Operation { void run() throws IOException; }
    private static void expectFailure(Operation operation) {
        try {
            operation.run();
            throw new AssertionError("Expected transfer refusal");
        } catch (IOException expected) {
            checks++;
        }
    }

    public static void main(String[] args) throws Exception {
        check(ToolsPolicy.periodMs(0) == 5000);
        check(ToolsPolicy.periodMs(1) == 2000);
        check(ToolsPolicy.periodMs(2) == 1000);
        check(ToolsPolicy.periodMs(42) == 2000);
        check(ToolsPolicy.cpuPercent(100, 400) == 25.0);
        check(ToolsPolicy.cpuPercent(200, 100) == 200.0);
        check(Double.isNaN(ToolsPolicy.cpuPercent(-1, 2000)));
        check(Double.isNaN(ToolsPolicy.cpuPercent(0, 0)));

        ToolsPolicy.Deadlines samples = new ToolsPolicy.Deadlines();
        samples.add(0, 16000000);
        samples.add(-1, 16000000);
        samples.add(12000000, -1);
        check(samples.measured == 0 && samples.late == 0);
        samples.add(12000000, 16666667);
        samples.add(12000000, 8333333);
        samples.add(8333333, 8333333);
        check(samples.measured == 3 && samples.late == 1);
        samples.reset();
        check(samples.measured == 0 && samples.late == 0);

        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            check(ToolsPolicy.matches("IMAGE.JPG", " image."));
            check(ToolsPolicy.matches("รูปภาพ ๒.png", "ภาพ ๒"));
            check(!ToolsPolicy.matches("รายการ.pdf", "png"));
            check(ToolsPolicy.displayName("abc\n\u202Etxt").equals("abc��txt"));
        } finally {
            Locale.setDefault(before);
        }

        for (int size : new int[]{0, 1, 65535, 65536, 65537, 2_000_000}) {
            byte[] source = new byte[size];
            new Random(42).nextBytes(source);
            ByteArrayOutputStream destination = new ByteArrayOutputStream();
            byte[] digest = ToolsPolicy.stream(new ByteArrayInputStream(source), destination, size);
            check(Arrays.equals(digest, MessageDigest.getInstance("SHA-256").digest(source)));
            check(Arrays.equals(destination.toByteArray(), source));
            check(Arrays.equals(digest, ToolsPolicy.stream(
                    new ByteArrayInputStream(destination.toByteArray()), null, -1)));
            if (size > 0) {
                source[0] ^= 1;
                check(!Arrays.equals(digest, ToolsPolicy.stream(new ByteArrayInputStream(source), null, size)));
            }
        }
        byte[] input = {1, 2, 3};
        expectFailure(() -> ToolsPolicy.stream(null, null, 0));
        expectFailure(() -> ToolsPolicy.stream(new ByteArrayInputStream(input), null, 2));
        expectFailure(() -> ToolsPolicy.stream(new ByteArrayInputStream(input), null, 4));
        expectFailure(() -> ToolsPolicy.stream(new ByteArrayInputStream(input), new OutputStream() {
            @Override public void write(int b) throws IOException { throw new IOException("full"); }
        }, 3));
        Thread.currentThread().interrupt();
        try {
            expectFailure(() -> ToolsPolicy.stream(new ByteArrayInputStream(input), null, 3));
            check(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        System.out.println("Tools policy passed " + checks + " checks");
    }
}
