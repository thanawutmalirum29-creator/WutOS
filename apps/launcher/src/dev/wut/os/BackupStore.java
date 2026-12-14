package dev.wut.os;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Call only from the settings transfer worker. Never persist a document grant. */
final class BackupStore {
    private final ContentResolver resolver;
    private final SharedPreferences home, keyboard;

    BackupStore(Context context) {
        resolver = context.getContentResolver();
        home = Ui.prefs(context);
        keyboard = context.getSharedPreferences("wut_keyboard", Context.MODE_PRIVATE);
    }

    private static void requireDocument(Uri uri) throws IOException {
        if (uri == null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))
            throw new IOException("Expected a document");
    }

    private byte[] read(Uri uri) throws IOException {
        requireDocument(uri);
        try (InputStream stream = resolver.openInputStream(uri)) {
            return SettingsBackup.read(stream);
        }
    }

    void export(Uri uri) throws IOException {
        requireDocument(uri);
        byte[] data = SettingsBackup.encode(home.getAll(), keyboard.getAll());
        try (OutputStream stream = resolver.openOutputStream(uri, "wt")) {
            if (stream == null) throw new IOException("Cannot open backup");
            stream.write(data);
        }
        if (!Arrays.equals(data, read(uri))) throw new IOException("Cannot verify backup");
    }

    SettingsBackup inspect(Uri uri) throws IOException {
        return SettingsBackup.decode(read(uri));
    }

    // Android commits each preferences file separately. On a failed commit, try to put back
    // only the affected entries. Never clear a whole store or modify the update/consent state.
    void restore(SettingsBackup approved) throws IOException {
        Map<String, ?> oldHome = home.getAll(), oldKeyboard = keyboard.getAll();
        Set<String> homeKeys = new HashSet<>(approved.home.keySet());
        for (String id : SettingsBackup.folderIds(oldHome)) {
            homeKeys.add(id);
            homeKeys.add("title." + id);
        }
        Set<String> keyboardKeys = approved.keyboard.keySet();
        boolean complete = false;
        try {
            if (!write(keyboard, keyboardKeys, approved.keyboard) || !write(home, homeKeys, approved.home))
                throw new IOException("Failed to save settings");
            complete = true;
        } finally {
            if (!complete) {
                write(keyboard, keyboardKeys, oldKeyboard);
                write(home, homeKeys, oldHome);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean write(SharedPreferences prefs, Set<String> keys, Map<String, ?> values) {
        SharedPreferences.Editor edit = prefs.edit();
        for (String key : keys) {
            Object value = values.get(key);
            if (value == null) edit.remove(key);
            else if (value instanceof Integer) edit.putInt(key, (Integer) value);
            else if (value instanceof Boolean) edit.putBoolean(key, (Boolean) value);
            else if (value instanceof String) edit.putString(key, (String) value);
            else edit.putStringSet(key, (Set<String>) value);
        }
        return edit.commit();
    }
}
