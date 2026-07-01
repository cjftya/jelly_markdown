package com.core.jellymarkdown.model;

import android.net.Uri;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class DocumentState {
    public static final String DEFAULT_FILE_NAME = "";

    private final Uri uri;
    private final String fileName;
    private final String markdown;
    private final List<TocItem> tocItems;
    private final boolean canWrite;
    private final boolean saving;

    private DocumentState(Uri uri, String fileName, String markdown, List<TocItem> tocItems, boolean canWrite, boolean saving) {
        this.uri = uri;
        this.fileName = fileName != null ? fileName : DEFAULT_FILE_NAME;
        this.markdown = markdown != null ? markdown : "";
        this.tocItems = Collections.unmodifiableList(new ArrayList<>(tocItems != null ? tocItems : Collections.emptyList()));
        this.canWrite = canWrite;
        this.saving = saving;
    }

    public static DocumentState empty() {
        return new DocumentState(null, DEFAULT_FILE_NAME, "", Collections.emptyList(), true, false);
    }

    public static DocumentState opened(Uri uri, String fileName, String markdown, List<TocItem> tocItems, boolean canWrite) {
        return new DocumentState(uri, fileName, markdown, tocItems, canWrite, false);
    }

    public DocumentState withSaving(boolean saving) {
        return new DocumentState(uri, fileName, markdown, tocItems, canWrite, saving);
    }

    public DocumentState withContent(String markdown, List<TocItem> tocItems) {
        return new DocumentState(uri, fileName, markdown, tocItems, canWrite, saving);
    }

    public boolean hasUri() {
        return uri != null;
    }

    public boolean hasMarkdown() {
        return !markdown.isEmpty();
    }

    public Uri getUri() {
        return uri;
    }

    public String getFileName() {
        return fileName;
    }

    public String getMarkdown() {
        return markdown;
    }

    public List<TocItem> getTocItems() {
        return tocItems;
    }

    public boolean canWrite() {
        return canWrite;
    }

    public boolean isSaving() {
        return saving;
    }
}
