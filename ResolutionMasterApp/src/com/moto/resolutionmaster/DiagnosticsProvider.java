package com.moto.resolutionmaster;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

public class DiagnosticsProvider extends ContentProvider {

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return "application/zip";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("Read-only provider");
        File file = resolve(uri);
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            File file = resolve(uri);
            MatrixCursor cursor = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            cursor.addRow(new Object[]{file.getName(), file.length()});
            return cursor;
        } catch (FileNotFoundException error) {
            return null;
        }
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        ContextHolder.requireContext(this);
        String name = uri.getLastPathSegment();
        if (name == null || !name.endsWith(".zip") || name.contains("/") || name.contains("\\")) {
            throw new FileNotFoundException("Invalid report");
        }
        File directory = new File(getContext().getCacheDir(), "diagnostics");
        File file = new File(directory, name);
        try {
            if (!file.getCanonicalPath().startsWith(directory.getCanonicalPath() + File.separator)
                || !file.isFile()) throw new FileNotFoundException("Report not found");
        } catch (java.io.IOException error) {
            throw new FileNotFoundException(error.getMessage());
        }
        return file;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }

    private static final class ContextHolder {
        static void requireContext(ContentProvider provider) throws FileNotFoundException {
            if (provider.getContext() == null) throw new FileNotFoundException("Provider unavailable");
        }
    }
}
