package dev.wut.os;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/** Exercise production code through Android's resolver with no storage permissions. */
public final class ToolsInstrumentation extends Instrumentation {
    private static final String AUTHORITY = "dev.wut.os.tools.test.documents";
    private static Uri grant(String id) {
        return DocumentsContract.buildTreeDocumentUri(AUTHORITY, id);
    }

    private static Uri root(String id) {
        return SafStorage.root(grant(id));
    }

    private static void check(boolean value, String description) {
        if (!value) throw new AssertionError(description);
    }

    @Override public void onCreate(Bundle extras) {
        super.onCreate(extras);
        start();
    }

    @Override public void onStart() {
        Bundle report = new Bundle();
        try {
            exerciseStorage();
            exercisePanels();
            String updates = ReleaseCheck.exercise(getTargetContext());
            report.putString("stream", "Tools device tests passed / " + updates);
            finish(Activity.RESULT_OK, report);
        } catch (Throwable e) {
            report.putString("stream", android.util.Log.getStackTraceString(e));
            finish(Activity.RESULT_CANCELED, report);
        }
    }

    private void exerciseStorage() throws IOException {
        ContentResolver resolver = getTargetContext().getContentResolver();
        SafStorage.Folder folder = new SafStorage.Folder(resolver, root("source"));
        check(folder.children.size() == 1, "source count");
        SafStorage.Entry file = folder.children.get(0);
        check(file.size == 4 && file.movable() && file.transferable(), "source metadata");
        SafStorage.Transfer copy = new SafStorage.Transfer(folder.directory, file, false);
        check(!copy.canTarget(folder.directory), "same folder rejected");
        copy.execute(resolver, root("destination"));
        check(new SafStorage.Folder(resolver, root("destination")).children.get(0).size == 4,
                "copy length");
        try {
            copy.execute(resolver, root("destination"));
            throw new AssertionError("duplicate accepted");
        } catch (SafStorage.NameConflict expected) {
            // Already present and must not be overwritten.
        }
        try {
            copy.execute(resolver, root("fault"));
            throw new AssertionError("verification error ignored");
        } catch (IOException expected) {
            check(new SafStorage.Folder(resolver, root("fault")).children.size() == 1,
                    "failure happened after destination creation");
        }
        check(new SafStorage.Folder(resolver, root("source")).children.get(0).size == 4,
                "source retained after failed copy");
        new SafStorage.Transfer(folder.directory, file, true).execute(resolver, root("moved"));
        check(new SafStorage.Folder(resolver, root("source")).children.isEmpty(), "move source");
        check(new SafStorage.Folder(resolver, root("moved")).children.get(0).size == 4, "move target");
    }

    private static View find(View view, String text) {
        if (text == null && view instanceof EditText) return view;
        if (view instanceof TextView && text != null && text.contentEquals(((TextView) view).getText())) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private Activity open(Class<?> activity) {
        return startActivitySync(new Intent(getTargetContext(), activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void exercisePanels() {
        FilesActivity files = (FilesActivity) open(FilesActivity.class);
        runOnMainSync(() -> files.onActivityResult(FilesActivity.CHOOSE_TREE,
                Activity.RESULT_OK, new Intent().setData(grant("moved"))));
        AtomicBoolean loaded = new AtomicBoolean();
        long timeout = SystemClock.uptimeMillis() + 15000;
        while (!loaded.get() && SystemClock.uptimeMillis() < timeout) {
            runOnMainSync(() -> loaded.set(find(files.getWindow().getDecorView(), "ทดสอบ.txt") != null));
            if (!loaded.get()) SystemClock.sleep(100);
        }
        check(loaded.get(), "folder view did not load");
        AtomicBoolean filtered = new AtomicBoolean();
        runOnMainSync(() -> {
            View root = files.getWindow().getDecorView();
            EditText search = (EditText) find(root, null);
            search.setText("no matches");
            boolean empty = find(root, files.getString(R.string.tools_empty)) != null;
            search.setText("ทดสอบ");
            filtered.set(empty && find(root, "ทดสอบ.txt") != null);
            files.finish();
        });
        check(filtered.get(), "search in English and Thai");
        Activity metrics = open(PerformanceActivity.class);
        AtomicBoolean measured = new AtomicBoolean();
        runOnMainSync(() -> {
            measured.set(find(metrics.getWindow().getDecorView(), metrics.getString(R.string.tools_ram)) != null);
            metrics.finish();
        });
        waitForIdleSync();
        check(measured.get(), "performance lifecycle");
    }
}
