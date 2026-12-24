package com.core.jellymarkdown.document;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.UUID;

import static org.junit.Assert.*;

public class DraftStoreTest {
    @Rule public TemporaryFolder directory = new TemporaryFolder();
    private final String id = UUID.randomUUID().toString();

    @Test public void preservesLargeUnicodeTextAndNewlines() throws Exception {
        DraftStore store = new DraftStore(directory.getRoot());
        String original = "# 문서\r\n😀".repeat(40000);
        String edited = original + "마지막 줄";
        store.write(id, "content://a", original, edited);
        assertArrayEquals(new String[]{original, edited}, store.read(id, "content://a"));
    }

    @Test public void emptyDraftIsDifferentFromMissingDraft() throws Exception {
        DraftStore store = new DraftStore(directory.getRoot());
        store.write(id, "a", "old", "");
        assertEquals("", store.read(id, "a")[1]);
        store.delete(id);
        assertThrows(IOException.class, () -> store.read(id, "a"));
    }

    @Test public void preventsCrossDocumentRestore() throws Exception {
        DraftStore store = new DraftStore(directory.getRoot());
        store.write(id, "a", "old", "new");
        assertThrows(IOException.class, () -> store.read(id, "b"));
    }

    @Test public void rejectsTruncatedDraft() throws Exception {
        DraftStore store = new DraftStore(directory.getRoot());
        store.write(id, "a", "old", "new");
        try (RandomAccessFile file = new RandomAccessFile(directory.getRoot().listFiles()[0], "rw")) {
            file.setLength(file.length() - 1);
        }
        assertThrows(IOException.class, () -> store.read(id, "a"));
    }
}
