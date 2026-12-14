package dev.wut.os;

import android.app.*;
import android.content.SharedPreferences;
import android.text.InputFilter;
import android.widget.EditText;
import java.util.*;

final class Folders {
    private final Activity owner;
    private final SharedPreferences prefs;
    private final Runnable changed;

    Folders(Activity owner, Runnable changed) {
        this.owner = owner;
        this.prefs = Ui.prefs(owner);
        this.changed = changed;
    }

    List<String> ids() {
        List<String> list = new ArrayList<>(prefs.getStringSet("folders", Collections.emptySet()));
        list.sort(Comparator.comparing(this::name));
        return list;
    }
    String name(String id) { return prefs.getString("title." + id, owner.getString(R.string.folder)); }
    Set<String> apps(String id) { return new LinkedHashSet<>(prefs.getStringSet(id, Collections.emptySet())); }

    void choose(String component) {
        List<String> list = ids();
        if (list.isEmpty()) { title(null, component); return; }
        String[] labels = new String[list.size() + 1];
        for (int i = 0; i < list.size(); ++i) labels[i] = name(list.get(i));
        labels[list.size()] = owner.getString(R.string.new_folder);
        new AlertDialog.Builder(owner).setTitle(R.string.add_folder).setItems(labels, (d,i) -> {
            if (i == list.size()) title(null, component);
            else {
                String id = list.get(i);
                Set<String> members = apps(id);
                members.add(component);
                prefs.edit().putStringSet(id, members).apply();
                changed.run();
            }
        }).show();
    }

    void title(String existing, String first) {
        EditText value = new EditText(owner);
        value.setSingleLine();
        value.setFilters(new InputFilter[]{new InputFilter.LengthFilter(36)});
        value.setHint(R.string.folder_name);
        if (existing != null) value.setText(name(existing));
        int gap = Ui.dp(owner, 20);
        android.widget.FrameLayout holder = new android.widget.FrameLayout(owner);
        holder.setPadding(gap, gap / 2, gap, 0);
        holder.addView(value);
        new AlertDialog.Builder(owner).setTitle(existing == null ? R.string.new_folder : R.string.rename)
            .setView(holder)
            .setPositiveButton(R.string.save, (d, i) -> {
                String id = existing == null ? "folder." + UUID.randomUUID() : existing;
                String title = value.getText().toString().trim();
                SharedPreferences.Editor edit = prefs.edit();
                if (existing == null) {
                    Set<String> updated = new LinkedHashSet<>(ids());
                    updated.add(id);
                    edit.putStringSet("folders", updated).putStringSet(id, Collections.singleton(first));
                }
                edit.putString("title." + id, title.isEmpty() ? owner.getString(R.string.folder) : title).apply();
                changed.run();
            }).setNegativeButton(R.string.cancel, null).show();
    }

    void remove(String id, String member) {
        Set<String> rest = apps(id);
        rest.remove(member);
        if (rest.isEmpty()) delete(id);
        else { prefs.edit().putStringSet(id, rest).apply(); changed.run(); }
    }

    void delete(String id) {
        Set<String> updated = new LinkedHashSet<>(ids());
        updated.remove(id);
        prefs.edit().putStringSet("folders", updated).remove(id).remove("title." + id).apply();
        changed.run();
    }
}
