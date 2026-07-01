package com.core.jellymarkdown.manager;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.core.jellymarkdown.R;

public class SafManager {
    public interface SafCallback {
        void onFileSelected(Uri uri, Intent resultIntent);
        void onFileSelectionCancelled();
        void onSaveAsSelected(Uri uri, String pendingContent);
        void onSaveAsCancelled();
        void onLaunchError(Exception e);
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
                        callback.onSaveAsSelected(newUri, pendingSaveAsContent);
                    }
                } else {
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
            callback.onLaunchError(e);
        }
    }

    public void launchSaveAsDialog(String defaultName, String content) {
        this.pendingSaveAsContent = content;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(activity.getString(R.string.mime_text_markdown));
        
        String name = defaultName;
        if (name == null || name.isEmpty() || activity.getString(R.string.no_file_open).equals(name)) {
            name = activity.getString(R.string.default_markdown_file_name);
        } else if (!name.toLowerCase().endsWith(".md") && !name.toLowerCase().endsWith(".markdown")) {
            name += ".md";
        }
        intent.putExtra(Intent.EXTRA_TITLE, name);

        try {
            saveAsLauncher.launch(intent);
        } catch (Exception e) {
            try {
                intent.setType(activity.getString(R.string.mime_text_plain));
                saveAsLauncher.launch(intent);
            } catch (Exception ex) {
                callback.onLaunchError(ex);
            }
        }
    }
}
