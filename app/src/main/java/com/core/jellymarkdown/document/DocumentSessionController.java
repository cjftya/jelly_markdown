package com.core.jellymarkdown.document;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;

import com.core.jellymarkdown.data.DocumentRepository;
import com.core.jellymarkdown.data.RecentDocumentStore;
import com.core.jellymarkdown.data.UriPermissionService;
import com.core.jellymarkdown.model.DocumentState;
import com.core.jellymarkdown.theme.ThemeConfig;
import com.core.jellymarkdown.theme.ThemeRepository;
import com.core.jellymarkdown.util.MarkdownRenderer;


public final class DocumentSessionController {
    private static final String TAG = "DocumentSessionController";

    private final Context uiContext;
    private final DocumentRepository documentRepository;
    private final RecentDocumentStore recentDocumentStore;
    private final UriPermissionService uriPermissionService;
    private final ThemeRepository themeRepository;
    private final MarkdownRenderer markdownRenderer;
    private final DocumentTaskRunner documentTaskRunner;

    private DocumentState documentState = DocumentState.empty();

    public DocumentSessionController(Context context, ThemeRepository themeRepository, MarkdownRenderer markdownRenderer) {
        this.uiContext = context;
        this.documentRepository = new DocumentRepository(context);
        this.recentDocumentStore = new RecentDocumentStore(context);
        this.uriPermissionService = new UriPermissionService(context);
        this.themeRepository = themeRepository;
        this.markdownRenderer = markdownRenderer;
        this.documentTaskRunner = new DocumentTaskRunner(
                new LoadDocumentUseCase(documentRepository, uriPermissionService, markdownRenderer),
                new SaveDocumentUseCase(documentRepository, markdownRenderer),
                new RenderDocumentUseCase(markdownRenderer)
        );
    }

    public DocumentState getDocumentState() {
        return documentState;
    }

    public void setDocumentState(DocumentState documentState) {
        this.documentState = documentState != null ? documentState : DocumentState.empty();
    }

    public void clearState(boolean clearRecent) {
        documentState = DocumentState.empty();
        if (clearRecent) {
            recentDocumentStore.clearRecentUri();
        }
    }

    public void shutdown() {
        documentTaskRunner.shutdown();
    }

    public String getFileName(Uri uri) {
        return documentRepository.getFileName(uri);
    }

    public boolean isGoogleDriveUri(Uri uri) {
        return uriPermissionService.isGoogleDriveUri(uri);
    }

    public void handleSelectedUri(Uri uri, Intent resultIntent, Callback callback) {
        int takeFlags = 0;
        if (resultIntent != null) {
            takeFlags = resultIntent.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        }
        if (takeFlags == 0) {
            takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        }

        uriPermissionService.takePersistablePermission(uri, takeFlags);
        recentDocumentStore.saveRecentUri(uri);
        loadUri(uri, callback);
    }

    public void restoreRecentFile(Callback callback) {
        Uri recentUri = recentDocumentStore.getRecentUri();
        if (recentUri != null) {
            loadUri(recentUri, callback);
        } else {
            callback.onEmptyStateRequested();
        }
    }

    public void loadExternalUri(Uri uri, Intent intent, Callback callback) {
        try {
            int flags = intent.getFlags();
            boolean canRead = (flags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0;
            boolean canWrite = (flags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0;
            boolean hasPersistable = (flags & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0;

            Log.d(TAG, "loadExternalUri: Uri=" + uri + ", canRead=" + canRead + ", canWrite=" + canWrite + ", hasPersistable=" + hasPersistable);

            boolean isPersistable = false;
            if ("content".equals(uri.getScheme())) {
                if (hasPersistable) {
                    try {
                        int takeFlags = 0;
                        if (canRead) takeFlags |= Intent.FLAG_GRANT_READ_URI_PERMISSION;
                        if (canWrite) takeFlags |= Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
                        if (takeFlags != 0) {
                            uriPermissionService.takePersistablePermission(uri, takeFlags);
                            isPersistable = true;
                        }
                    } catch (SecurityException e) {
                        Log.e(TAG, "Failed to take persistable permission", e);
                    }
                }
            } else if ("file".equals(uri.getScheme())) {
                isPersistable = true;
            }

            if (isPersistable) {
                recentDocumentStore.saveRecentUri(uri);
            } else {
                recentDocumentStore.clearRecentUri();
            }

            loadUri(uri, callback);
        } catch (Exception e) {
            callback.onExternalLoadFailed(e);
        }
    }

    public void loadUri(Uri uri, Callback callback) {
        if (documentState.isSaving()) {
            documentState = documentState.withSaving(false);
        }
        callback.onLoadStarted();
        ThemeConfig themeConfig = themeRepository.getThemeConfig();
        boolean isDark = themeConfig.resolveIsDark(themeRepository.isSystemDark(uiContext));

        documentTaskRunner.loadDocument(uri, isDark, themeConfig.getActiveBg(isDark), themeConfig.getActiveText(isDark), new DocumentTaskRunner.LoadCallback() {
            @Override
            public void onSuccess(LoadedDocument document) {
                documentState = DocumentState.opened(uri, document.getFileName(), document.getContent(), document.getTocItems(), document.canWrite());
                callback.onDocumentLoaded(documentState, document.getHtmlContent(), isDark);
            }

            @Override
            public void onFailure(Exception e) {
                callback.onLoadFailed(e);
            }
        });
    }

    public boolean saveEdit(String editedText, Callback callback) {
        if (documentState.isSaving() || !documentState.hasUri()) return false;

        Uri saveUri = documentState.getUri();
        documentState = documentState.withSaving(true);
        callback.onSaveStarted(documentState);

        ThemeConfig themeConfig = themeRepository.getThemeConfig();
        boolean isDark = themeConfig.resolveIsDark(themeRepository.isSystemDark(uiContext));
        documentTaskRunner.saveDocument(saveUri, editedText, isDark, themeConfig.getActiveBg(isDark), themeConfig.getActiveText(isDark), new DocumentTaskRunner.SaveCallback() {
            @Override
            public void onSuccess(SavedDocument document) {
                documentState = documentState.withSaving(false).withContent(editedText, document.getTocItems());
                callback.onDocumentSaved(documentState, document.getHtmlContent(), saveUri);
            }

            @Override
            public void onFailure(Exception e) {
                documentState = documentState.withSaving(false);
                callback.onSaveFailed(documentState, saveUri, editedText, e);
            }
        });
        return true;
    }

    public void saveAs(Uri newUri, String content, Callback callback) {
        try {
            int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
            uriPermissionService.takePersistablePermission(newUri, takeFlags);
        } catch (SecurityException e) {
            // Keep behavior consistent with previous best-effort permission handling.
        }

        documentState = documentState.withSaving(true);
        callback.onSaveAsStarted();
        String newFileName = documentRepository.getFileName(newUri);
        ThemeConfig themeConfig = themeRepository.getThemeConfig();
        boolean isDark = themeConfig.resolveIsDark(themeRepository.isSystemDark(uiContext));

        documentTaskRunner.saveDocument(newUri, content, isDark, themeConfig.getActiveBg(isDark), themeConfig.getActiveText(isDark), new DocumentTaskRunner.SaveCallback() {
            @Override
            public void onSuccess(SavedDocument document) {
                documentState = DocumentState.opened(newUri, newFileName, content, document.getTocItems(), true);
                recentDocumentStore.saveRecentUri(newUri);
                callback.onDocumentSavedAs(documentState, document.getHtmlContent(), newUri);
            }

            @Override
            public void onFailure(Exception e) {
                documentState = documentState.withSaving(false);
                callback.onSaveAsFailed(e);
            }
        });
    }

    public void renderCurrentMarkdown(Callback callback) {
        ThemeConfig themeConfig = themeRepository.getThemeConfig();
        boolean isDark = themeConfig.resolveIsDark(themeRepository.isSystemDark(uiContext));
        callback.onThemeApplyStarted(isDark);

        if (documentState.isSaving()) {
            return;
        }
        if (documentState.hasUri() && documentState.hasMarkdown()) {
            documentTaskRunner.renderMarkdown(documentState.getMarkdown(), isDark, themeConfig.getActiveBg(isDark), themeConfig.getActiveText(isDark), html -> {
                callback.onThemeRendered(documentState, html);
            });
        }
    }

    public String renderRestoredMarkdown(boolean isDark) {
        ThemeConfig themeConfig = themeRepository.getThemeConfig();
        return markdownRenderer.render(documentState.getMarkdown(), isDark, themeConfig.getActiveBg(isDark), themeConfig.getActiveText(isDark));
    }

    public interface Callback {
        void onEmptyStateRequested();
        void onLoadStarted();
        void onDocumentLoaded(DocumentState state, String htmlContent, boolean isDark);
        void onLoadFailed(Exception e);
        void onSaveStarted(DocumentState state);
        void onDocumentSaved(DocumentState state, String htmlContent, Uri savedUri);
        void onSaveFailed(DocumentState state, Uri saveUri, String editedText, Exception e);
        void onSaveAsStarted();
        void onDocumentSavedAs(DocumentState state, String htmlContent, Uri savedUri);
        void onSaveAsFailed(Exception e);
        void onThemeApplyStarted(boolean isDark);
        void onThemeRendered(DocumentState state, String htmlContent);
        void onExternalLoadFailed(Exception e);
    }
}
