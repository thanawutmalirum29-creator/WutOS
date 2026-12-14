package dev.wut.os;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/** All provider I/O runs on the Files session worker. Never interpret document IDs as paths. */
final class SafStorage {
    static final int LIMIT = 2000;
    private static final String[] COLUMNS = {
        Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS
    };

    private SafStorage() {}

    static final class Entry {
        final Uri uri;
        final String name, mime;
        final long size, modified;
        final int flags;

        Entry(Uri tree, Cursor row) throws IOException {
            String id = row.getString(row.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID));
            name = row.getString(row.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME));
            mime = row.getString(row.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE));
            if (id == null || name == null || mime == null) throw new IOException();
            uri = DocumentsContract.buildDocumentUriUsingTree(tree, id);
            int bytes = row.getColumnIndex(Document.COLUMN_SIZE);
            int timestamp = row.getColumnIndex(Document.COLUMN_LAST_MODIFIED);
            int capabilities = row.getColumnIndex(Document.COLUMN_FLAGS);
            size = bytes < 0 || row.isNull(bytes) ? -1 : row.getLong(bytes);
            modified = timestamp < 0 || row.isNull(timestamp) ? -1 : row.getLong(timestamp);
            flags = capabilities < 0 ? 0 : row.getInt(capabilities);
        }

        boolean directory() { return Document.MIME_TYPE_DIR.equals(mime); }
        boolean movable() { return (flags & Document.FLAG_SUPPORTS_MOVE) != 0; }
        boolean writableFolder() { return directory() && (flags & Document.FLAG_DIR_SUPPORTS_CREATE) != 0; }
        boolean transferable() {
            return !directory() && (flags & Document.FLAG_VIRTUAL_DOCUMENT) == 0
                    && (android.os.Build.VERSION.SDK_INT < 29 || (flags & Document.FLAG_PARTIAL) == 0)
                    && name.length() > 0 && !name.equals(".") && !name.equals("..")
                    && name.indexOf('/') < 0 && name.indexOf('\\') < 0 && name.indexOf('\0') < 0;
        }

        boolean sameDocument(Uri other) {
            return uri.getAuthority().equals(other.getAuthority()) &&
                    DocumentsContract.getDocumentId(uri).equals(DocumentsContract.getDocumentId(other));
        }
    }

    static final class Folder {
        final Entry directory;
        final List<Entry> children = new ArrayList<>();
        boolean truncated;

        Folder(ContentResolver resolver, Uri document) throws IOException {
            this(resolver, read(resolver, document), "", false, new CancellationSignal());
        }

        // Limit matches, not rows scanned. A provider need not implement SQL filtering.
        Folder(ContentResolver resolver, Entry directory, String query, boolean foldersOnly,
                CancellationSignal signal) throws IOException {
            this.directory = directory;
            if (!directory.directory()) throw new IOException();
            signal.throwIfCanceled();
            try (Cursor rows = resolver.query(childrenUri(directory.uri), COLUMNS, null, null, null, signal)) {
                checkReady(rows);
                int name = rows.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME);
                int type = rows.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE);
                while (rows.moveToNext()) {
                    signal.throwIfCanceled();
                    if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                    if (rows.isNull(name) || rows.isNull(type)) throw new IOException();
                    if (foldersOnly && !Document.MIME_TYPE_DIR.equals(rows.getString(type))) continue;
                    if (!query.isEmpty() && !ToolsPolicy.matches(rows.getString(name), query)) continue;
                    if (children.size() >= LIMIT) {
                        truncated = true;
                        break;
                    }
                    children.add(new Entry(directory.uri, rows));
                }
                checkReady(rows);
            }
            children.sort((x, y) -> x.directory() == y.directory()
                    ? x.name.compareToIgnoreCase(y.name) : x.directory() ? -1 : 1);
        }
    }

    static Uri root(Uri grant) {
        if (!ContentResolver.SCHEME_CONTENT.equals(grant.getScheme()) ||
                grant.getAuthority() == null || !DocumentsContract.isTreeUri(grant)) {
            throw new IllegalArgumentException();
        }
        return DocumentsContract.buildDocumentUriUsingTree(grant, DocumentsContract.getTreeDocumentId(grant));
    }

    private static Uri childrenUri(Uri document) {
        return DocumentsContract.buildChildDocumentsUriUsingTree(document, DocumentsContract.getDocumentId(document));
    }

    private static void checkReady(Cursor rows) throws IOException {
        if (rows == null || rows.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING)
                || rows.getExtras().containsKey(DocumentsContract.EXTRA_ERROR)) throw new IOException();
    }

    private static Entry read(ContentResolver resolver, Uri uri) throws IOException {
        try (Cursor row = resolver.query(uri, COLUMNS, null, null, null)) {
            checkReady(row);
            if (!row.moveToFirst()) throw new IOException();
            Entry entry = new Entry(uri, row);
            if (!entry.sameDocument(uri)) throw new IOException();
            return entry;
        }
    }

    static final class NameConflict extends IOException { private static final long serialVersionUID = 1L; }

    static final class Transfer {
        final Entry parent, file;
        final boolean move;

        Transfer(Entry parent, Entry file, boolean move) {
            this.parent = parent;
            this.file = file;
            this.move = move;
        }

        boolean canTarget(Entry destination) {
            return destination.writableFolder() && !parent.sameDocument(destination.uri) &&
                    (!move || (file.movable() && file.uri.getAuthority().equals(destination.uri.getAuthority())));
        }

        void execute(ContentResolver resolver, Uri destination) throws IOException {
            Entry current = read(resolver, file.uri);
            if (!current.transferable() || !canTarget(read(resolver, destination)) ||
                    !file.name.equals(current.name) || !file.mime.equals(current.mime)
                    || current.size != file.size || current.modified != file.modified) throw new IOException();
            // Check the full destination again, even when the UI list was truncated.
            try (Cursor names = resolver.query(childrenUri(destination),
                    new String[]{Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                checkReady(names);
                int column = names.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME);
                while (names.moveToNext()) {
                    if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                    if (names.isNull(column)) throw new IOException();
                    if (file.name.equalsIgnoreCase(names.getString(column))) throw new NameConflict();
                }
                checkReady(names);
            }
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            if (move) {
                // Never simulate a move by deleting the source after a copy.
                if (!current.movable() ||
                        DocumentsContract.moveDocument(resolver, file.uri, parent.uri, destination) == null) {
                    throw new IOException();
                }
                return;
            }
            try (InputStream source = resolver.openInputStream(file.uri)) {
                if (source == null) throw new IOException();
                Uri created = DocumentsContract.createDocument(resolver, destination, file.mime, file.name);
                if (created == null || !destination.getAuthority().equals(created.getAuthority())
                        || file.sameDocument(created)) throw new IOException();
                byte[] digest;
                try (OutputStream out = resolver.openOutputStream(created, "w")) {
                    if (out == null) throw new IOException();
                    digest = ToolsPolicy.stream(source, out, file.size);
                }
                try (InputStream check = resolver.openInputStream(created)) {
                    if (!MessageDigest.isEqual(digest, ToolsPolicy.stream(check, null, file.size))) {
                        throw new IOException();
                    }
                }
            }
        }
    }
}
