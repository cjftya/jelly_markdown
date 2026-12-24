package com.core.jellymarkdown.document;

/** The picker may return before a process-death restore has finished. */
final class SaveAsRequest {
    private boolean pending;
    private String target;

    boolean begin() {
        if (pending) return false;
        pending = true;
        return true;
    }

    boolean pending() { return pending; }
    String target() { return target; }

    void select(String uri) {
        if (pending && target == null) target = uri;
    }

    String consume(String draft) {
        if (!pending || target == null || draft == null) return null;
        String result = target;
        cancel();
        return result;
    }

    void cancel() {
        pending = false;
        target = null;
    }
}
