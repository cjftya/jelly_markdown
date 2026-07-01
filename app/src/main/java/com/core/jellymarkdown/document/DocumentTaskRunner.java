package com.core.jellymarkdown.document;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class DocumentTaskRunner {
    private final LoadDocumentUseCase loadDocumentUseCase;
    private final SaveDocumentUseCase saveDocumentUseCase;
    private final RenderDocumentUseCase renderDocumentUseCase;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private int currentGenerationId = 0;

    public DocumentTaskRunner(
            LoadDocumentUseCase loadDocumentUseCase,
            SaveDocumentUseCase saveDocumentUseCase,
            RenderDocumentUseCase renderDocumentUseCase
    ) {
        this.loadDocumentUseCase = loadDocumentUseCase;
        this.saveDocumentUseCase = saveDocumentUseCase;
        this.renderDocumentUseCase = renderDocumentUseCase;
    }

    private int nextGenerationId() {
        return ++currentGenerationId;
    }

    public void shutdown() {
        executorService.shutdown();
    }

    public void loadDocument(Uri uri, boolean isDark, String bg, String textColor, LoadCallback callback) {
        final int targetGenerationId = nextGenerationId();

        executorService.execute(() -> {
            try {
                LoadedDocument result = loadDocumentUseCase.execute(uri, isDark, bg, textColor);
                mainHandler.post(() -> {
                    if (targetGenerationId != currentGenerationId) return;
                    callback.onSuccess(result);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (targetGenerationId != currentGenerationId) return;
                    callback.onFailure(e);
                });
            }
        });
    }

    public void saveDocument(Uri uri, String content, boolean isDark, String bg, String textColor, SaveCallback callback) {
        final int targetGenerationId = nextGenerationId();

        executorService.execute(() -> {
            try {
                SavedDocument result = saveDocumentUseCase.execute(uri, content, isDark, bg, textColor);
                mainHandler.post(() -> {
                    if (targetGenerationId != currentGenerationId) return;
                    callback.onSuccess(result);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (targetGenerationId != currentGenerationId) return;
                    callback.onFailure(e);
                });
            }
        });
    }

    public void renderMarkdown(String content, boolean isDark, String bg, String textColor, RenderCallback callback) {
        final int targetGenerationId = nextGenerationId();

        executorService.execute(() -> {
            String html = renderDocumentUseCase.execute(content, isDark, bg, textColor);
            mainHandler.post(() -> {
                if (targetGenerationId != currentGenerationId) return;
                callback.onSuccess(html);
            });
        });
    }

    public interface LoadCallback {
        void onSuccess(LoadedDocument document);
        void onFailure(Exception e);
    }

    public interface SaveCallback {
        void onSuccess(SavedDocument document);
        void onFailure(Exception e);
    }

    public interface RenderCallback {
        void onSuccess(String html);
    }
}
