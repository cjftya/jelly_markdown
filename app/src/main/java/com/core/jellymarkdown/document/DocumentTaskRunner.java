package com.core.jellymarkdown.document;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public final class DocumentTaskRunner {
    private final LoadDocumentUseCase loadDocumentUseCase;
    private final SaveDocumentUseCase saveDocumentUseCase;
    private final RenderDocumentUseCase renderDocumentUseCase;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicInteger currentGenerationId = new AtomicInteger(0);

    private volatile boolean isShutdown = false;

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
        return currentGenerationId.incrementAndGet();
    }

    private boolean isActiveGeneration(int targetGenerationId) {
        return !isShutdown && targetGenerationId == currentGenerationId.get();
    }

    public void shutdown() {
        isShutdown = true;
        currentGenerationId.incrementAndGet();
        mainHandler.removeCallbacksAndMessages(null);
        executorService.shutdownNow();
    }

    public void loadDocument(Uri uri, boolean isDark, String bg, String textColor, LoadCallback callback) {
        if (isShutdown) return;
        final int targetGenerationId = nextGenerationId();

        executorService.execute(() -> {
            try {
                LoadedDocument result = loadDocumentUseCase.execute(uri, isDark, bg, textColor);
                mainHandler.post(() -> {
                    if (!isActiveGeneration(targetGenerationId)) return;
                    callback.onSuccess(result);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (!isActiveGeneration(targetGenerationId)) return;
                    callback.onFailure(e);
                });
            }
        });
    }

    public void saveDocument(Uri uri, String content, boolean isDark, String bg, String textColor, SaveCallback callback) {
        if (isShutdown) return;
        final int targetGenerationId = nextGenerationId();

        executorService.execute(() -> {
            try {
                SavedDocument result = saveDocumentUseCase.execute(uri, content, isDark, bg, textColor);
                mainHandler.post(() -> {
                    if (!isActiveGeneration(targetGenerationId)) return;
                    callback.onSuccess(result);
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (!isActiveGeneration(targetGenerationId)) return;
                    callback.onFailure(e);
                });
            }
        });
    }

    public void renderMarkdown(String content, boolean isDark, String bg, String textColor, RenderCallback callback) {
        if (isShutdown) return;
        final int targetGenerationId = nextGenerationId();

        executorService.execute(() -> {
            String html = renderDocumentUseCase.execute(content, isDark, bg, textColor);
            mainHandler.post(() -> {
                if (!isActiveGeneration(targetGenerationId)) return;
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
