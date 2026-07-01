package com.core.jellymarkdown.document;

import com.core.jellymarkdown.model.TocItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LoadedDocument {
    private final String fileName;
    private final String content;
    private final List<TocItem> tocItems;
    private final String htmlContent;
    private final boolean canWrite;

    public LoadedDocument(String fileName, String content, List<TocItem> tocItems, String htmlContent, boolean canWrite) {
        this.fileName = fileName;
        this.content = content != null ? content : "";
        this.tocItems = Collections.unmodifiableList(new ArrayList<>(tocItems != null ? tocItems : Collections.emptyList()));
        this.htmlContent = htmlContent != null ? htmlContent : "";
        this.canWrite = canWrite;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContent() {
        return content;
    }

    public List<TocItem> getTocItems() {
        return tocItems;
    }

    public String getHtmlContent() {
        return htmlContent;
    }

    public boolean canWrite() {
        return canWrite;
    }
}
