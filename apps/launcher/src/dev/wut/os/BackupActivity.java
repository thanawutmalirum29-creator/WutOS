package dev.wut.os;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** User-initiated, local document transfers. Only a reviewed, in-memory snapshot may be applied. */
public final class BackupActivity extends Activity {
    static final int EXPORT = 1, INSPECT = 2;
    private static final int RESTORE = 3;
    private static final ExecutorService TRANSFERS = Executors.newSingleThreadExecutor();
    private Session session;
    private LinearLayout page;

    private static final class Session {
        final Handler main = new Handler(Looper.getMainLooper());
        final BackupStore store;
        BackupActivity screen;
        SettingsBackup pending;
        boolean busy;
        int message;

        Session(BackupStore store) { this.store = store; }

        void start(int action, Uri uri) {
            if (busy || (action == RESTORE) != (pending != null)) return;
            SettingsBackup approved = pending;
            pending = null;
            busy = true;
            message = R.string.backup_working;
            screen.render();
            TRANSFERS.execute(() -> {
                SettingsBackup loaded = null;
                int notice;
                try {
                    if (action == EXPORT) {
                        store.export(uri);
                        notice = R.string.backup_exported;
                    } else if (action == INSPECT) {
                        loaded = store.inspect(uri);
                        notice = 0;
                    } else {
                        store.restore(approved);
                        notice = R.string.backup_restored;
                    }
                } catch (IOException | RuntimeException error) {
                    notice = action == EXPORT ? R.string.backup_write_error
                            : action == INSPECT ? R.string.backup_read_error : R.string.backup_apply_error;
                }
                SettingsBackup result = loaded;
                int status = notice;
                main.post(() -> {
                    busy = false;
                    pending = result;
                    message = status;
                    if (screen != null) screen.render();
                });
            });
        }
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        session = (Session) getLastNonConfigurationInstance();
        if (session == null) session = new Session(new BackupStore(getApplicationContext()));
        session.screen = this;
        page = Ui.page(this, getString(R.string.backup_title));
        render();
    }

    @Override public Object onRetainNonConfigurationInstance() { return session; }

    @Override protected void onDestroy() {
        if (session.screen == this) session.screen = null;
        super.onDestroy();
    }

    private void choose(int action) {
        boolean create = action == EXPORT;
        Intent intent = new Intent(create ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(create ? "text/plain" : "*/*")
                .putExtra(Intent.EXTRA_LOCAL_ONLY, true);
        if (create) intent.putExtra(Intent.EXTRA_TITLE, "WutOS-settings.txt");
        try {
            startActivityForResult(intent, action);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            session.message = R.string.unavailable;
            render();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result == RESULT_OK && (request == EXPORT || request == INSPECT)) {
            session.start(request, data == null ? null : data.getData());
        }
    }

    private void note(String text, boolean status) {
        TextView line = Ui.text(this, text, status ? 17 : 15, status ? Ui.ink(this) : Ui.muted(this));
        line.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 12));
        if (status) line.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(line);
    }

    private void render() {
        page.removeAllViews();
        if (session.message == R.string.backup_restored) {
            setResult(RESULT_OK);
            page = Ui.page(this, getString(R.string.backup_title));
        }
        if (session.message != 0) note(getString(session.message), true);
        if (session.busy) {
            page.addView(new ProgressBar(this));
        } else if (session.pending != null) {
            note(getString(R.string.backup_review, session.pending.folders.size()), true);
            page.addView(Ui.button(this, getString(R.string.cancel), v -> {
                session.pending = null;
                render();
            }));
            page.addView(Ui.button(this, getString(R.string.backup_confirm), v -> session.start(RESTORE, null)));
        } else {
            note(getString(R.string.backup_scope), false);
            note(getString(R.string.backup_privacy), false);
            page.addView(Ui.button(this, getString(R.string.backup_export), v -> choose(EXPORT)));
            page.addView(Ui.button(this, getString(R.string.backup_import), v -> choose(INSPECT)));
            note(getString(R.string.backup_exclusions), false);
        }
    }
}
