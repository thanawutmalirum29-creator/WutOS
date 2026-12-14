package dev.wut.os;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class SettingsBackupTest {
    private static final String ID = "folder.abcdefff-0000-1111-2222-0123456789ab";
    private static final String PIN = "com.android.settings/com.android.settings.Settings";
    private static int rejected;

    private interface Task { void run() throws Exception; }

    private static void invalid(Task task) throws Exception {
        try {
            task.run();
            throw new AssertionError("Invalid backup accepted");
        } catch (IOException expected) {
            rejected++;
        }
    }

    // A checksum is not authentication. Exercise the parser with correctly checksummed invalid input.
    private static void rejectBody(String body) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(body.getBytes(UTF_8));
        String file = "WutOS dev.wut.os settings 1 sha256=" + Base64.getEncoder().encodeToString(digest)
                + "\n" + body;
        invalid(() -> SettingsBackup.decode(file.getBytes(UTF_8)));
    }

    public static void main(String[] args) throws Exception {
        Map<String, Object> home = new HashMap<>(), ime = new HashMap<>();
        home.put("theme", 3);
        home.put("dynamic", true);
        home.put("order", 1);
        home.put("motion.level", 0);
        home.put("preview.WALLPAPER", 4);
        home.put("preview.SLEEP_AOD", false);
        home.put("widget-id", 19);
        home.put("welcome", true);
        home.put("unknown", "excluded");
        home.put("dock", PIN + ",test.app/test.app.Main$Launcher");
        home.put("folders", Collections.singleton(ID));
        home.put(ID, Collections.singleton(PIN));
        home.put("title." + ID, "ทดสอบ 📱 = 1");
        ime.put("theme", 2);
        ime.put("height", 2);
        ime.put("sound", 1);
        ime.put("haptics", 0);
        ime.put("unknown", "excluded");

        byte[] valid = SettingsBackup.encode(home, ime);
        String file = new String(valid, UTF_8);
        for (String excluded : Arrays.asList("widget-id", "welcome", "excluded", "unknown", ID))
            assert !file.contains(excluded);
        SettingsBackup result = SettingsBackup.decode(SettingsBackup.read(new ByteArrayInputStream(valid)));
        for (String key : Arrays.asList("theme", "dynamic", "order", "motion.level",
                "preview.WALLPAPER", "preview.SLEEP_AOD", "dock")) {
            assert home.get(key).equals(result.home.get(key));
        }
        assert result.home.get("wallpaper") == null;
        ime.remove("unknown");
        assert result.keyboard.equals(ime);
        assert result.folders.size() == 1;
        String id = result.folders.iterator().next();
        assert !id.equals(ID) && result.home.get(id).equals(home.get(ID));
        assert result.home.get("title." + id).equals(home.get("title." + ID));
        assert Arrays.equals(valid, SettingsBackup.encode(result.home, result.keyboard));

        Map<String, Object> other = new HashMap<>();
        assert SettingsBackup.decode(SettingsBackup.encode(other, ime)).home.get("dock") == null;
        other.put("dock", "");
        assert "".equals(SettingsBackup.decode(SettingsBackup.encode(other, ime)).home.get("dock"));
        other.put("theme", 4);
        invalid(() -> SettingsBackup.encode(other, ime));
        other.put("theme", "3");
        invalid(() -> SettingsBackup.encode(other, ime));
        home.put("folders", Collections.singleton("widget-id"));
        invalid(() -> SettingsBackup.encode(home, ime));

        String body = file.substring(file.indexOf('\n') + 1);
        rejectBody(body.replace("theme=3", "theme=4"));
        rejectBody(body.replace("ime.height=2", "ime.height=3"));
        rejectBody(body.replace("preview.SLEEP_AOD=false", "preview.SLEEP_AOD=0"));
        rejectBody(body.replace("motion.level=0", "motion.level=-1"));
        rejectBody(body.replace("theme=3\n", ""));
        rejectBody(body + "theme=3\n");
        rejectBody(body + "widget-id=7\n");
        rejectBody(body + "folder=Bad\t\n");
        rejectBody(body + "folder=one\ttwo\t" + PIN + "\n");
        rejectBody(body + "folder=\u202eRTL\t" + PIN + "\n");
        rejectBody(body + "folder=1234567890123456789012345678901234567\t" + PIN + "\n");
        rejectBody(body.replace(PIN, "file:///example"));
        rejectBody(body.replace(PIN, PIN + "," + PIN));
        rejectBody(body.replace("dock=", "dock=a/a,b/b,c/c,d/d,"));
        rejectBody(body + String.join("", Collections.nCopies(128, "folder=A\ta/b\n")));
        rejectBody(body + "folder=A\t" + String.join(",", Collections.nCopies(513, PIN)) + "\n");
        invalid(() -> SettingsBackup.decode(file.replace("settings 1", "settings 2").getBytes(UTF_8)));
        invalid(() -> SettingsBackup.decode(file.replace("theme=3", "theme=1").getBytes(UTF_8)));
        invalid(() -> SettingsBackup.decode(Arrays.copyOf(valid, valid.length - 1)));
        invalid(() -> SettingsBackup.decode(new byte[]{(byte) 0xff, 0}));
        invalid(() -> SettingsBackup.read(new ByteArrayInputStream(new byte[SettingsBackup.LIMIT + 1])));
        invalid(() -> SettingsBackup.decode(new byte[SettingsBackup.LIMIT + 1]));
        System.out.println("Settings backup round trip, privacy, defaults and " + rejected + " rejections passed");
    }
}
