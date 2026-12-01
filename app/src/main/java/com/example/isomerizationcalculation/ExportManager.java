package com.example.isomerizationcalculation;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import androidx.annotation.RequiresApi;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Collections;

/**
 * Writes the cumulative Excel file "Isomerization Unit Calculation.xlsx". It is one file that is
 * rewritten on every save with all records, so it always holds the full history.
 * Android 10+: Downloads/Isomerization Unit/ (no storage permission needed).
 * Older Android: the app's own Documents folder (also no permission needed).
 */
final class ExportManager {

    private static final String XLSX_MIME =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String FOLDER = "Isomerization Unit";
    static final String FILE_NAME = "Isomerization Unit Calculation.xlsx";

    private ExportManager() {}

    /** Writes the summary sheet and returns a readable location of the file. */
    static String saveCumulative(Context ctx, SheetData summary) throws IOException {
        // Build the whole file in memory first, so a failure never leaves a half-written file.
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        XlsxWriter.write(buf, Collections.singletonList(summary));
        byte[] bytes = buf.toByteArray();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return saveToDownloads(ctx, bytes);
        }
        return saveToAppFolder(ctx, bytes);
    }

    /**
     * Opens the cumulative file written by an earlier save, or returns null when it cannot be
     * found or read (for example a file created by another installation of the app).
     */
    static java.io.InputStream openExisting(Context ctx) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentResolver resolver = ctx.getContentResolver();
                Uri uri = findInDownloads(resolver,
                        Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER + "/");
                return uri == null ? null : resolver.openInputStream(uri);
            }
            File base = ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
            if (base == null) base = ctx.getFilesDir();
            File file = new File(new File(base, FOLDER), FILE_NAME);
            return file.isFile() ? new java.io.FileInputStream(file) : null;
        } catch (Exception e) {
            return null;
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private static String saveToDownloads(Context ctx, byte[] bytes) throws IOException {
        ContentResolver resolver = ctx.getContentResolver();
        String relPath = Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER + "/";

        Uri uri = findInDownloads(resolver, relPath);
        if (uri == null) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, FILE_NAME);
            values.put(MediaStore.Downloads.MIME_TYPE, XLSX_MIME);
            values.put(MediaStore.Downloads.RELATIVE_PATH, relPath);
            uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("could not create the file in Downloads");
        }

        // "wt" replaces the old contents, so the file keeps one name and grows with each save.
        try (OutputStream out = resolver.openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("could not open the file for writing");
            out.write(bytes);
        }
        return "Downloads/" + FOLDER + "/" + FILE_NAME;
    }

    /** The app's own file from an earlier save, or null when there is none yet. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private static Uri findInDownloads(ContentResolver resolver, String relPath) {
        String selection = MediaStore.Downloads.DISPLAY_NAME + "=? AND "
                + MediaStore.Downloads.RELATIVE_PATH + "=?";
        try (Cursor c = resolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                new String[]{MediaStore.Downloads._ID}, selection,
                new String[]{FILE_NAME, relPath}, null)) {
            if (c != null && c.moveToFirst()) {
                return ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0));
            }
        }
        return null;
    }

    private static String saveToAppFolder(Context ctx, byte[] bytes) throws IOException {
        File base = ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (base == null) base = ctx.getFilesDir();
        File dir = new File(base, FOLDER);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("could not create " + dir);
        File file = new File(dir, FILE_NAME);
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(bytes);
        }
        return file.getAbsolutePath();
    }
}
