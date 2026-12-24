package com.core.jellymarkdown.document;

import org.junit.After;
import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

public class DocumentTaskRunnerTest {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final BlockingQueue<Runnable> main = new LinkedBlockingQueue<>();
    private final DocumentTaskRunner tasks = new DocumentTaskRunner(worker, main::add);
    private final List<String> results = new ArrayList<>();

    @After public void close() { tasks.shutdown(); }

    private void deliver() throws InterruptedException {
        Runnable action = main.poll(5, TimeUnit.SECONDS);
        assertNotNull(action);
        action.run();
    }

    @Test public void previewCannotSuppressSaveOrReplaceNewDocument() throws Exception {
        tasks.render(() -> "old", results::add, e -> fail());
        tasks.submit(() -> "saved", results::add, e -> fail());
        tasks.render(() -> "new", results::add, e -> fail());
        deliver();
        deliver();
        deliver();
        assertEquals(Arrays.asList("saved", "new"), results);
    }

    @Test public void writeFailureSurvivesNewPreview() throws Exception {
        tasks.submit(() -> { throw new IOException("disk"); }, v -> fail(), e -> results.add(e.getMessage()));
        tasks.render(() -> "preview", results::add, e -> fail());
        deliver();
        deliver();
        assertEquals(Arrays.asList("disk", "preview"), results);
    }

    @Test public void closingFinishesWriteWithoutCallingDetachedScreen() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        AtomicBoolean written = new AtomicBoolean();
        tasks.submit(() -> {
            started.countDown();
            written.set(finish.await(5, TimeUnit.SECONDS));
            return "saved";
        }, results::add, e -> fail());
        assertTrue(started.await(5, TimeUnit.SECONDS));
        tasks.shutdown();
        finish.countDown();
        deliver();
        assertTrue(written.get());
        assertTrue(results.isEmpty());
    }
}
