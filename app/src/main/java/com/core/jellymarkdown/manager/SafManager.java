package com.core.jellymarkdown.manager;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.core.jellymarkdown.R;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class SafManager {
    private static final String TAG = "SafManager";
    private static final String PENDING_SAVE_AS_FILE = "pending_save_as.md";

    public interface SafCallback {
        void onFileSelected(Uri uri, Intent resultIntent);
        void onFileSelectionCancelled();
        void onSaveAsSelected(Uri uri, String pendingContent);
        void onSaveAsCancelled();
        void onLaunchError(Exception e, boolean isSaveAs);
    }

    private final ComponentActivity activity;
    private final SafCallback callback;
    private final ActivityResultLauncher<Intent> openDocumentLauncher;
    private final ActivityResultLauncher<Intent> saveAsLauncher;
    private String pendingSaveAsContent = "";

    public SafManager(ComponentActivity activity, SafCallback callback) {
        this.activity = activity;
        this.callback = callback;

        // Register launchers (must be done during activity initialization/onCreate phase)
        this.openDocumentLauncher = activity.registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        callback.onFileSelected(uri, result.getData());
                    } else {
                        callback.onFileSelectionCancelled();
                    }
                } else {
                    callback.onFileSelectionCancelled();
                }
            }
        );

        this.saveAsLauncher = activity.registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri newUri = result.getData().getData();
                    if (newUri != null) {
                        String content = consumePendingSaveAsContent();
                        callback.onSaveAsSelected(newUri, content);
                    } else {
                        clearPendingSaveAsContent();
                        callback.onSaveAsCancelled();
                    }
                } else {
                    clearPendingSaveAsContent();
                    callback.onSaveAsCancelled();
                }
            }
        );
    }

    public void openFilePicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("text/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "text/markdown",
                "text/x-markdown",
                "text/plain"
            });
            intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION |
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION |
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            );
            openDocumentLauncher.launch(intent);
        } catch (Exception e) {
            callback.onLaunchError(e, false);
        }
    }

    public void launchSaveAsDialog(String defaultName, String content) {
        savePendingSaveAsContent(content != null ? content : "");
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(activity.getString(R.string.mime_text_markdown));
        
        String name = defaultName;
        if (name == null || name.isEmpty() || activity.getString(R.string.no_file_open).equals(name)) {
            name = activity.getString(R.string.default_markdown_file_name);
        } else {
            String lower = name.toLowerCase(Locale.ROOT);
            if (!lower.endsWith(".md") && !lower.endsWith(".markdown")) {
                name += ".md";
            }
        }
        intent.putExtra(Intent.EXTRA_TITLE, name);

        try {
            saveAsLauncher.launch(intent);
        } catch (Exception e) {
            try {
                intent.setType(activity.getString(R.string.mime_text_plain));
                saveAsLauncher.launch(intent);
            } catch (Exception ex) {
                clearPendingSaveAsContent();
                callback.onLaunchError(ex, true);
            }
        }
    }

    private File getPendingSaveAsFile() {
        return new File(activity.getCacheDir(), PENDING_SAVE_AS_FILE);
    }

    private void savePendingSaveAsContent(String content) {
        pendingSaveAsContent = content;
        try (FileOutputStream fos = new FileOutputStream(getPendingSaveAsFile())) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w(TAG, "Failed to persist pending Save As content", e);
        }
    }

    private String consumePendingSaveAsContent() {
        String content = pendingSaveAsContent;
        File file = getPendingSaveAsFile();
        if (content.isEmpty() && file.exists()) {
            try (FileInputStream fis = new FileInputStream(file);
                 ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = fis.read(buffer)) != -1) {
                    baos.write(buffer, 0, read);
                }
                content = baos.toString(StandardCharsets.UTF_8.name());
            } catch (IOException e) {
                Log.w(TAG, "Failed to restore pending Save As content", e);
            }
        }
        clearPendingSaveAsContent();
        return content;
    }

    private void clearPendingSaveAsContent() {
        pendingSaveAsContent = "";
        File file = getPendingSaveAsFile();
        if (file.exists() && !file.delete()) {
            Log.w(TAG, "Failed to delete pending Save As cache file");
        }
    }
}
