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

public final class DocumentRepository {
    private static final String TAG = "DocumentRepository";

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
            String line;
            while ((line = reader.readLine()) != null) {
                stringBuilder.append(line).append("\n");
            }
            return stringBuilder.toString();
        }
    }

    public void writeFileContent(Uri uri, String content) throws IOException {
        try (OutputStream os = getContentResolver().openOutputStream(uri, "wt")) {
            if (os == null) {
                throw new IOException(context.getString(R.string.error_cannot_create_output_stream));
            }
            os.write(content.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        String readBack = readFileContent(uri);
        String contentNorm = content;
        if (!contentNorm.endsWith("\n") && !contentNorm.isEmpty()) {
            contentNorm += "\n";
        }
        if (!contentNorm.equals(readBack)) {
            throw new IOException(context.getString(R.string.error_save_verification_failed));
        }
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
            String lower = fileName.toLowerCase();
            if (lower.endsWith(".md") || lower.endsWith(".markdown")) {
                return true;
            }
        }
        String mimeType = getContentResolver().getType(uri);
        return context.getString(R.string.mime_text_markdown).equals(mimeType)
                || context.getString(R.string.mime_text_x_markdown).equals(mimeType);
    }
}
