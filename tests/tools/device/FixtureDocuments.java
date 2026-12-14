package dev.wut.os;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsProvider;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Only the test APK declares this provider. No picker roots or user content. */
public final class FixtureDocuments extends DocumentsProvider {
    private static final String[] COLUMNS = {Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE, Document.COLUMN_FLAGS, Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED};
    private final Map<String, String> parents = new LinkedHashMap<>();

    @Override public boolean onCreate() {
        parents.put("file", "source");
        parents.put("backup", "settings");
        try (FileOutputStream out = new FileOutputStream(file("file"))) {
            out.write(new byte[]{11, 22, 33, 44});
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return true;
    }

    private File file(String id) {
        // Only fixed fixture IDs can ever reach a file path.
        if (!"file".equals(id) && !"copy".equals(id) && !"broken".equals(id) && !"backup".equals(id)) {
            throw new IllegalArgumentException();
        }
        return new File(getContext().getCacheDir(), id);
    }

    @Override public Cursor queryRoots(String[] projection) {
        return new MatrixCursor(new String[]{"root_id"});
    }

    @Override public boolean isChildDocument(String parent, String child) {
        return parent.equals(parents.get(child));
    }

    private void add(MatrixCursor rows, String id) {
        boolean doc = parents.containsKey(id);
        MatrixCursor.RowBuilder row = rows.newRow();
        row.add(Document.COLUMN_DOCUMENT_ID, id);
        row.add(Document.COLUMN_DISPLAY_NAME, doc ? "ทดสอบ.txt" : id);
        row.add(Document.COLUMN_MIME_TYPE, doc ? "text/plain" : Document.MIME_TYPE_DIR);
        row.add(Document.COLUMN_FLAGS, doc ? Document.FLAG_SUPPORTS_MOVE : Document.FLAG_DIR_SUPPORTS_CREATE);
        row.add(Document.COLUMN_SIZE, doc ? file(id).length() : 0L);
        row.add(Document.COLUMN_LAST_MODIFIED, 123L);
    }

    @Override public Cursor queryDocument(String id, String[] projection) {
        MatrixCursor rows = new MatrixCursor(COLUMNS);
        add(rows, id);
        return rows;
    }

    @Override public Cursor queryChildDocuments(String parent, String[] projection, String sort) {
        MatrixCursor rows = new MatrixCursor(COLUMNS);
        if ("large".equals(parent)) {
            for (int i = 0; i <= SafStorage.LIMIT; i++) {
                rows.addRow(new Object[]{"id" + i, "item" + i, "text/plain", 0, 0L, 123L});
            }
            rows.addRow(new Object[]{"last", "ปลายทาง.TXT", "text/plain", 0, 0L, 123L});
            rows.addRow(new Object[]{"dir", "ปลายทาง", Document.MIME_TYPE_DIR,
                    Document.FLAG_DIR_SUPPORTS_CREATE, 0L, 123L});
        }
        for (String id : parents.keySet()) if (isChildDocument(parent, id)) add(rows, id);
        return rows;
    }

    @Override public ParcelFileDescriptor openDocument(String id, String mode, CancellationSignal signal)
            throws FileNotFoundException {
        if (!parents.containsKey(id)) throw new FileNotFoundException();
        if (id.equals("broken") && mode.equals("r")) throw new FileNotFoundException("verification");
        return ParcelFileDescriptor.open(file(id), ParcelFileDescriptor.parseMode(mode));
    }

    @Override public String createDocument(String parent, String type, String name) {
        String id = parent.equals("fault") ? "broken" : "copy";
        if (parents.containsKey(id)) throw new AssertionError("overwrite attempted");
        parents.put(id, parent);
        return id;
    }

    @Override public String moveDocument(String id, String oldParent, String newParent) {
        if (!isChildDocument(oldParent, id)) throw new AssertionError("wrong parent");
        parents.put(id, newParent);
        return id;
    }
}
