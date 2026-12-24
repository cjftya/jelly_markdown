package com.core.jellymarkdown.document;

import org.junit.Test;

import static org.junit.Assert.*;

public class SaveAsRequestTest {
    @Test public void waitsForRestoredDraftAndConsumesOnlyOnce() {
        SaveAsRequest request = new SaveAsRequest();
        assertTrue(request.begin());
        request.select("content://target");
        assertNull(request.consume(null));
        assertTrue(request.pending());
        assertEquals("content://target", request.consume("restored"));
        assertNull(request.consume("again"));
    }

    @Test public void permitsDeliberatelyEmptyDocument() {
        SaveAsRequest request = new SaveAsRequest();
        request.begin();
        request.select("target");
        assertEquals("target", request.consume(""));
    }

    @Test public void ignoresDuplicateLaunchAndUnsolicitedResult() {
        SaveAsRequest request = new SaveAsRequest();
        request.select("stale");
        assertTrue(request.begin());
        assertFalse(request.begin());
        assertNull(request.consume("edit"));
        request.select("first");
        request.select("second");
        assertEquals("first", request.consume("edit"));
    }

    @Test public void cancellationDiscardsDelayedResult() {
        SaveAsRequest request = new SaveAsRequest();
        request.begin();
        request.cancel();
        request.select("target");
        assertFalse(request.pending());
        assertNull(request.consume("edit"));
    }
}
