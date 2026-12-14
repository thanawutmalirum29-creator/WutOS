package dev.wut.os;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import dev.wut.os.SafStorage.Entry;
import dev.wut.os.SafStorage.Folder;
import dev.wut.os.SafStorage.Transfer;

/** A temporary Android document tree grant, with one explicit operation at a time. */
public final class FilesActivity extends Activity {
    static final int CHOOSE_TREE = 12;
    private static final int PAGE_SIZE = 20;
    private Session session;
    private LinearLayout page, results;

    // Retain a pending operation across rotation without retaining a destroyed Activity.
    private static final class Session {
        final Handler main = new Handler(Looper.getMainLooper());
        final List<Uri> path = new ArrayList<>();
        final ContentResolver resolver;
        FilesActivity screen;
        Thread worker;
        Folder folder;
        Transfer pending;
        int message, offset;
        String query = "";

        // A single search thread bounds work even when a provider is slow to cancel.
        final ScheduledThreadPoolExecutor searches = new ScheduledThreadPoolExecutor(1,
                task -> new Thread(task, "WutFilesSearch"));
        Future<?> searchTask;
        CancellationSignal signal;
        Folder matches;
        int searchStatus;

        Session(ContentResolver resolver) {
            this.resolver = resolver;
            searches.setRemoveOnCancelPolicy(true);
        }

        void cancelSearch() {
            if (searchTask != null) searchTask.cancel(true);
            if (signal != null) signal.cancel();
            searchTask = null;
            signal = null;
            matches = null;
            searchStatus = 0;
        }

        void filter(String text) {
            cancelSearch();
            query = text;
            offset = 0;
            // Complete folders are already in memory and need no provider round trip.
            String term = text.trim();
            if (folder == null || !folder.truncated || term.isEmpty()) return;
            CancellationSignal request = new CancellationSignal();
            signal = request;
            searchStatus = R.string.tools_searching;
            Entry directory = folder.directory;
            boolean foldersOnly = pending != null;
            searchTask = searches.schedule(() -> {
                Folder loaded = null;
                try {
                    loaded = new Folder(resolver, directory, term, foldersOnly, request);
                } catch (IOException | RuntimeException ignored) {
                    // Show a failed scan separately from a successful empty result.
                }
                Folder result = loaded;
                main.post(() -> {
                    if (signal != request) return;
                    searchTask = null;
                    signal = null;
                    matches = result;
                    searchStatus = result == null ? R.string.tools_search_error : 0;
                    if (screen != null) screen.showResults();
                });
            }, 250, TimeUnit.MILLISECONDS);
        }

        void reload(boolean confirmed) {
            if (worker != null || path.isEmpty()) return;
            Uri uri = path.get(path.size() - 1);
            Transfer task = confirmed ? pending : null;
            filter("");
            folder = null;
            message = confirmed ? R.string.tools_transferring : R.string.tools_loading;
            worker = new Thread(() -> {
                int notice = 0;
                if (task != null) {
                    try {
                        task.execute(resolver, uri);
                        notice = task.move ? R.string.tools_moved : R.string.tools_copied;
                    } catch (SafStorage.NameConflict e) {
                        notice = R.string.tools_duplicate;
                    } catch (IOException | RuntimeException e) {
                        notice = R.string.tools_transfer_error;
                    }
                }
                Folder loaded = null;
                if (!Thread.currentThread().isInterrupted()) {
                    try {
                        loaded = new Folder(resolver, uri);
                    } catch (IOException | RuntimeException ignored) {
                        // Permission expiry, unplugged media and provider failures are recoverable.
                    }
                }
                Folder result = loaded;
                int status = notice;
                main.post(() -> {
                    worker = null;
                    folder = result;
                    message = status;
                    if (task != null) pending = null;
                    if (screen != null) screen.render();
                });
            }, "WutFiles");
            worker.start();
            screen.render();
        }
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        session = (Session) getLastNonConfigurationInstance();
        if (session == null) session = new Session(getApplicationContext().getContentResolver());
        session.screen = this;
        page = Ui.page(this, getString(R.string.tools_files));
        page.setFocusableInTouchMode(true);
        page.requestFocus();
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false);
        render();
    }

    @Override public Object onRetainNonConfigurationInstance() {
        return session;
    }

    @Override protected void onDestroy() {
        if (session.screen == this) session.screen = null;
        if (!isChangingConfigurations()) {
            session.cancelSearch();
            session.searches.shutdownNow();
            if (session.worker != null) session.worker.interrupt();
        }
        super.onDestroy();
    }

    private void chooseTree() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    .putExtra(Intent.EXTRA_LOCAL_ONLY, true), CHOOSE_TREE);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.tools_picker_error, Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != CHOOSE_TREE || result != RESULT_OK || data == null ||
                data.getData() == null || session.worker != null) return;
        try {
            Uri root = SafStorage.root(data.getData());
            session.path.clear();
            session.path.add(root);
            session.reload(false);
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, R.string.tools_folder_error, Toast.LENGTH_LONG).show();
        }
    }

    private void add(LinearLayout parent, View view, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, margin);
        parent.addView(view, lp);
    }

    private void label(CharSequence text, boolean emphasize) {
        TextView view = Ui.text(this, text, emphasize ? 18 : 14,
                emphasize ? Ui.ink(this) : Ui.muted(this));
        if (emphasize) view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(page, view, 10);
    }

    private void render() {
        page.removeAllViews();
        if (session.message != 0) label(getString(session.message), true);
        if (session.worker != null) {
            add(page, new ProgressBar(this), 18);
            return;
        }
        if (session.path.isEmpty()) label(getString(R.string.tools_intro), false);
        else if (session.folder == null) label(getString(R.string.tools_folder_error), true);
        Transfer task = session.pending;
        if (task != null) {
            label(getString(task.move ? R.string.tools_select_move : R.string.tools_select_copy,
                    ToolsPolicy.displayName(task.file.name)), true);
            add(page, Ui.button(this, getString(android.R.string.cancel), v -> {
                session.pending = null;
                session.filter(session.query);
                render();
            }), 6);
        }
        add(page, Ui.button(this, getString(R.string.tools_choose), v -> chooseTree()), 12);
        if (session.path.isEmpty()) return;
        if (session.path.size() > 1) {
            add(page, Ui.button(this, getString(R.string.tools_up), v -> {
                session.path.remove(session.path.size() - 1);
                session.reload(false);
            }), 6);
        }
        if (session.folder == null) {
            add(page, Ui.button(this, getString(R.string.tools_refresh), v -> session.reload(false)), 6);
            return;
        }
        Entry dir = session.folder.directory;
        label(ToolsPolicy.displayName(dir.name), true);
        if (task != null) {
            if (task.canTarget(dir)) {
                add(page, Ui.button(this, getString(task.move ? R.string.tools_move_here :
                        R.string.tools_copy_here), v -> confirm(task, dir)), 8);
            } else {
                label(getString(task.move ? R.string.tools_need_move : R.string.tools_need_copy), false);
            }
        } else {
            add(page, Ui.button(this, getString(R.string.tools_refresh), v -> session.reload(false)), 6);
        }
        EditText search = new EditText(this);
        search.setSingleLine();
        search.setTextSize(16);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        int inset = Ui.dp(this, 16);
        search.setPadding(inset, Ui.dp(this, 8), inset, Ui.dp(this, 8));
        search.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0);
        search.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(Ui.muted(this)));
        search.setCompoundDrawablePadding(Ui.dp(this, 12));
        search.setBackground(Ui.round(this, Ui.surface(this), 28));
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        search.setHint(R.string.tools_search);
        search.setTextColor(Ui.ink(this));
        search.setHintTextColor(Ui.muted(this));
        search.setText(session.query);
        search.setSelection(search.length());
        search.setMinHeight(Ui.dp(this, 52));
        add(page, search, 8);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        add(page, results, 4);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                session.filter(s.toString());
                showResults();
            }
        });
        showResults();
    }

    private void notice(String text) {
        TextView status = Ui.text(this, text, 15, Ui.muted(this));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(results, status, 10);
    }

    private void showResults() {
        results.removeAllViews();
        if (session.searchStatus != 0) {
            notice(getString(session.searchStatus));
            return;
        }
        List<Entry> filtered;
        if (session.matches != null) {
            filtered = session.matches.children;
            if (session.matches.truncated) {
                notice(getString(R.string.tools_match_limit, SafStorage.LIMIT));
            } else if (!filtered.isEmpty()) {
                notice(getString(R.string.tools_match_count, filtered.size()));
            }
        } else {
            if (session.folder.truncated) notice(getString(R.string.tools_limit, SafStorage.LIMIT));
            filtered = new ArrayList<>();
            for (Entry entry : session.folder.children) {
                if ((session.pending == null || entry.directory()) &&
                        ToolsPolicy.matches(entry.name, session.query)) filtered.add(entry);
            }
        }
        if (filtered.isEmpty()) {
            if (session.matches != null || !session.folder.truncated) {
                notice(getString(session.pending == null ? R.string.tools_empty : R.string.tools_no_folders));
            }
            return;
        }
        int end = Math.min(session.offset + PAGE_SIZE, filtered.size());
        if (session.offset > 0) add(results, Ui.button(this, getString(R.string.tools_previous),
                v -> changePage(-PAGE_SIZE)), 8);
        for (int i = session.offset; i < end; i++) {
            Entry entry = filtered.get(i);
            TextView row = Ui.text(this, ToolsPolicy.displayName(entry.name), 17, Ui.ink(this));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMaxLines(3);
            row.setEllipsize(android.text.TextUtils.TruncateAt.END);
            int pad = Ui.dp(this, 14);
            row.setPadding(pad, pad, pad, pad);
            row.setMinHeight(Ui.dp(this, 56));
            row.setBackground(Ui.ripple(this, Ui.surface(this), 16));
            row.setCompoundDrawablesRelativeWithIntrinsicBounds(entry.directory()
                    ? R.drawable.ic_folder : R.drawable.tools_document, 0, 0, 0);
            row.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(Ui.accent(this)));
            row.setCompoundDrawablePadding(pad);
            row.setContentDescription(getString(entry.directory() ? R.string.tools_folder :
                    R.string.tools_file, row.getText()));
            row.setFocusable(true);
            row.setOnClickListener(v -> select(entry));
            add(results, row, 6);
        }
        if (end < filtered.size()) add(results, Ui.button(this, getString(R.string.tools_next),
                v -> changePage(PAGE_SIZE)), 8);
    }

    private void changePage(int delta) {
        session.offset += delta;
        showResults();
        View first = results.getChildAt(0);
        first.post(() -> first.requestRectangleOnScreen(
                new android.graphics.Rect(0, 0, first.getWidth(), first.getHeight()), true));
    }

    private void select(Entry entry) {
        if (entry.directory()) {
            session.path.add(entry.uri);
            session.reload(false);
            return;
        }
        List<String> items = new ArrayList<>();
        items.add(getString(R.string.tools_open));
        if (entry.transferable()) {
            items.add(getString(R.string.tools_copy));
            if (entry.movable()) items.add(getString(R.string.tools_move));
        }
        String title = ToolsPolicy.displayName(entry.name);
        if (entry.size >= 0) title += "\n" + Formatter.formatFileSize(this, entry.size);
        new AlertDialog.Builder(this, Ui.dark(this)
                ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert).setTitle(title)
                .setItems(items.toArray(new String[0]), (dialog, index) -> {
                    if (index == 0) {
                        viewFile(entry);
                    } else {
                        session.pending = new Transfer(session.folder.directory, entry, index == 2);
                        session.message = 0;
                        session.filter("");
                        render();
                    }
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void confirm(Transfer task, Entry dir) {
        int action = task.move ? R.string.tools_move : R.string.tools_copy;
        new AlertDialog.Builder(this, Ui.dark(this)
                ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert).setTitle(action)
                .setMessage(getString(R.string.tools_confirm, ToolsPolicy.displayName(task.file.name),
                        ToolsPolicy.displayName(task.parent.name), ToolsPolicy.displayName(dir.name)))
                .setPositiveButton(action, (dialog, which) -> session.reload(true))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void viewFile(Entry entry) {
        Intent open = new Intent(Intent.ACTION_VIEW).setDataAndType(entry.uri, entry.mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(open, getString(R.string.tools_open)));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.tools_open_error, Toast.LENGTH_LONG).show();
        }
    }
}
