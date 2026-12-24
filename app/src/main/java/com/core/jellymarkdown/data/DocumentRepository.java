package com.core.jellymarkdown.data;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.Log;

import com.core.jellymarkdown.R;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class DocumentRepository {
    private static final String TAG = "DocumentRepository";
    private static final int READ_BUFFER_SIZE = 8192;

    private final Context context;

    public DocumentRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    private ContentResolver getContentResolver() {
        return context.getContentResolver();
    }

    public String readFileContent(Uri uri) throws IOException {
        try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new IOException(context.getString(R.string.error_cannot_open_file_stream));
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
            StringBuilder stringBuilder = new StringBuilder();
            char[] buffer = new char[READ_BUFFER_SIZE];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                stringBuilder.append(buffer, 0, read);
            }
            return stringBuilder.toString();
        }
    }

    public void writeFileContent(Uri uri, String content) throws IOException {
        String safeContent = content != null ? content : "";
        try (OutputStream os = getContentResolver().openOutputStream(uri, "wt")) {
            if (os == null) {
                throw new IOException(context.getString(R.string.error_cannot_create_output_stream));
            }
            os.write(safeContent.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        String readBack = readFileContent(uri);
        if (!normalizeLineEndings(safeContent).equals(normalizeLineEndings(readBack))) {
            throw new IOException(context.getString(R.string.error_save_verification_failed));
        }
    }

    private static String normalizeLineEndings(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }

    public String getFileName(Uri uri) {
        String result = null;
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex != -1) {
                        result = cursor.getString(nameIndex);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error querying file name", e);
            }
        }
        if (result == null) {
            result = uri.getPath();
            if (result != null) {
                int cut = result.lastIndexOf('/');
                if (cut != -1) {
                    result = result.substring(cut + 1);
                }
            }
        }
        return result != null ? result : context.getString(R.string.unnamed_file_name);
    }

    public boolean isSupportedFile(Uri uri, String fileName) {
        if (fileName != null) {
            String lower = fileName.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".md") || lower.endsWith(".markdown")) {
                return true;
            }
        }
        String mimeType = getContentResolver().getType(uri);
        return context.getString(R.string.mime_text_markdown).equals(mimeType)
                || context.getString(R.string.mime_text_x_markdown).equals(mimeType);
    }
}
