package com.core.jellymarkdown.document;

import com.core.jellymarkdown.model.TocItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SavedDocument {
    private final List<TocItem> tocItems;
    private final String htmlContent;

    public SavedDocument(List<TocItem> tocItems, String htmlContent) {
        this.tocItems = Collections.unmodifiableList(new ArrayList<>(tocItems != null ? tocItems : Collections.emptyList()));
        this.htmlContent = htmlContent != null ? htmlContent : "";
    }

    public List<TocItem> getTocItems() {
        return tocItems;
    }

    public String getHtmlContent() {
        return htmlContent;
    }
}
