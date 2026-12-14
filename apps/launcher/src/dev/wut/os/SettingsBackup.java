package dev.wut.os;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Pattern;

/** Strict, ordered UTF-8 schema. No object deserialization or caller-selected preference keys. */
final class SettingsBackup {
    static final int LIMIT = 256 * 1024;
    private static final int MAX_FOLDERS = 128, MAX_MEMBERS = 512;
    private static final String HEADER = "WutOS dev.wut.os settings 1 sha256=";
    private static final Pattern COMPONENT = Pattern.compile("[A-Za-z0-9_.]+/[\\p{L}\\p{M}\\p{N}._$]+");

    private static final class Field {
        final String key;
        final int choices; // 0 for a boolean, otherwise the number of menu entries.
        Field(String key, int choices) { this.key = key; this.choices = choices; }

        Object parse(String value) throws IOException {
            if ("-".equals(value)) return null; // Remove to use the app default.
            if (choices == 0) {
                require("true".equals(value) || "false".equals(value));
                return Boolean.valueOf(value);
            }
            require(value.length() == 1 && value.charAt(0) >= '0' && value.charAt(0) < '0' + choices);
            return value.charAt(0) - '0';
        }
    }

    private static final Field[] HOME = {
        new Field("theme", 4), new Field("dynamic", 0), new Field("wallpaper", 4),
        new Field("order", 2), new Field("performance", 3), new Field("motion.level", 4),
        new Field("preview.WALLPAPER", 5), new Field("preview.POSITION", 3),
        new Field("preview.FORMAT", 3), new Field("preview.SIZE", 3), new Field("preview.FACE", 3),
        new Field("preview.COLOR", 4), new Field("preview.AFTER", 2), new Field("preview.SCHEDULE", 3),
        new Field("preview.SAMPLE", 0), new Field("preview.SLEEP_AOD", 0), new Field("preview.WAKE", 0),
        new Field("preview.SLEEP", 0), new Field("preview.EXIT", 0), new Field("preview.DOUBLE_WAKE", 0),
        new Field("preview.DOUBLE_SLEEP", 0)
    };
    private static final Field[] KEYBOARD = {
        new Field("theme", 4), new Field("height", 3), new Field("sound", 2), new Field("haptics", 2)
    };

    final Map<String, Object> home = new HashMap<>(), keyboard = new HashMap<>();
    final Set<String> folders = new LinkedHashSet<>();

    private static void require(boolean valid) throws IOException {
        if (!valid) throw new IOException("Invalid WutOS settings backup");
    }

    private static String digest(String body) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private static void writeFields(StringBuilder body, Map<String, ?> prefs, Field[] fields, String prefix)
            throws IOException {
        for (Field field : fields) {
            Object item = prefs.get(field.key);
            String value = item == null ? "-" : item.toString();
            require(java.util.Objects.equals(item, field.parse(value)));
            body.append(prefix).append(field.key).append('=').append(value).append('\n');
        }
    }

    // Existing IDs are read only from local preferences and never leave this installation.
    static Set<String> folderIds(Map<String, ?> home) throws IOException {
        Set<String> ids = new TreeSet<>();
        if (home.containsKey("folders")) {
            for (Object id : (Set<?>) home.get("folders")) {
                require(id instanceof String && id.toString().matches(
                        "folder\\.[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}"));
                ids.add((String) id);
            }
        }
        return ids;
    }

    private static void title(String name) throws IOException {
        require(name != null && !name.isEmpty() && name.equals(name.trim()) && name.length() <= 36);
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            require(c < 0xfffe && !Character.isISOControl(c) && !(c >= 0x2028 && c <= 0x202e)
                    && !(c >= 0x2066 && c <= 0x2069));
        }
    }

    private static Set<String> components(String list, int max) throws IOException {
        Set<String> names = new LinkedHashSet<>();
        for (String name : list.split(",", max + 1)) {
            require(name.length() <= 512 && COMPONENT.matcher(name).matches()
                    && names.add(name) && names.size() <= max);
        }
        return names;
    }

    private static String dock(String value) throws IOException {
        if (!value.isEmpty()) components(value, HomeModel.DOCK_SIZE);
        return value;
    }

    static byte[] encode(Map<String, ?> home, Map<String, ?> keyboard) throws IOException {
        StringBuilder body = new StringBuilder();
        writeFields(body, home, HOME, "");
        writeFields(body, keyboard, KEYBOARD, "ime.");
        String pins = (String) home.get("dock");
        body.append("dock=").append(pins == null ? "-" : dock(pins)).append('\n');
        Set<String> ids = folderIds(home);
        require(ids.size() <= MAX_FOLDERS);
        for (String id : ids) {
            String name = (String) home.get("title." + id);
            title(name);
            Set<?> members = (Set<?>) home.get(id);
            require(members != null && members.size() <= MAX_MEMBERS);
            Set<String> sorted = new TreeSet<>();
            for (Object member : members) sorted.add((String) member);
            String list = String.join(",", sorted);
            require(components(list, MAX_MEMBERS).equals(members));
            body.append("folder=").append(name).append('\t').append(list).append('\n');
            require(body.length() <= LIMIT);
        }
        String file = HEADER + digest(body.toString()) + "\n" + body;
        byte[] bytes = file.getBytes(StandardCharsets.UTF_8);
        require(bytes.length <= LIMIT && new String(bytes, StandardCharsets.UTF_8).equals(file));
        return bytes;
    }

    static byte[] read(InputStream input) throws IOException {
        require(input != null);
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        for (int n; (n = input.read(buffer)) != -1; ) {
            require(n > 0 && n <= LIMIT - data.size());
            data.write(buffer, 0, n);
        }
        return data.toByteArray();
    }

    private static String value(String line, String prefix) throws IOException {
        require(line != null && line.startsWith(prefix));
        return line.substring(prefix.length());
    }

    private static void readFields(BufferedReader input, Map<String, Object> prefs, Field[] fields,
                                   String prefix) throws IOException {
        for (Field field : fields) {
            prefs.put(field.key, field.parse(value(input.readLine(), prefix + field.key + "=")));
        }
    }

    static SettingsBackup decode(byte[] bytes) throws IOException {
        require(bytes.length <= LIMIT);
        String file = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        int split = file.indexOf('\n');
        require(split > 0 && file.endsWith("\n") && file.indexOf('\r') == -1);
        String body = file.substring(split + 1);
        require(file.substring(0, split).equals(HEADER + digest(body)));
        BufferedReader input = new BufferedReader(new StringReader(body));
        SettingsBackup backup = new SettingsBackup();
        readFields(input, backup.home, HOME, "");
        readFields(input, backup.keyboard, KEYBOARD, "ime.");
        String pins = value(input.readLine(), "dock=");
        backup.home.put("dock", "-".equals(pins) ? null : dock(pins));
        for (String line; (line = input.readLine()) != null; ) {
            String record = value(line, "folder=");
            int tab = record.indexOf('\t');
            require(tab > 0 && backup.folders.size() < MAX_FOLDERS);
            String name = record.substring(0, tab);
            title(name);
            String id = "folder." + UUID.randomUUID();
            backup.folders.add(id);
            backup.home.put("title." + id, name);
            backup.home.put(id, components(record.substring(tab + 1), MAX_MEMBERS));
        }
        backup.home.put("folders", backup.folders);
        return backup;
    }
}
