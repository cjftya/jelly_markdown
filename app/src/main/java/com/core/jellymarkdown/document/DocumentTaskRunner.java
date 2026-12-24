package com.core.jellymarkdown.document;

import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/** Called on the UI thread. Only superseded previews may be dropped. */
final class DocumentTaskRunner {
    private final ExecutorService worker;
    private final Executor main;
    private boolean closed;
    private int preview;

    DocumentTaskRunner(ExecutorService worker, Executor main) {
        this.worker = worker;
        this.main = main;
    }

    void shutdown() {
        closed = true;
        worker.shutdown(); // Finish accepted writes, including close and verification.
    }

    <T> void submit(Callable<T> task, Consumer<T> success, Consumer<Exception> failure) {
        preview++;
        enqueue(task, success, failure);
    }

    void render(Callable<String> task, Consumer<String> success, Consumer<Exception> failure) {
        int expected = ++preview;
        enqueue(task, html -> {
            if (preview == expected) success.accept(html);
        }, e -> {
            if (preview == expected) failure.accept(e);
        });
    }

    private <T> void enqueue(Callable<T> task, Consumer<T> success, Consumer<Exception> failure) {
        if (closed) return;
        worker.execute(() -> {
            try {
                T value = task.call();
                main.execute(() -> {
                    if (!closed) success.accept(value);
                });
            } catch (Exception e) {
                main.execute(() -> {
                    if (!closed) failure.accept(e);
                });
            }
        });
    }
}
