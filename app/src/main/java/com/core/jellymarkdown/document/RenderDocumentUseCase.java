package com.core.jellymarkdown.document;

import com.core.jellymarkdown.util.MarkdownRenderer;

public final class RenderDocumentUseCase {
    private final MarkdownRenderer markdownRenderer;

    public RenderDocumentUseCase(MarkdownRenderer markdownRenderer) {
        this.markdownRenderer = markdownRenderer;
    }

    public String execute(String content, boolean isDark, String bg, String textColor) {
        return markdownRenderer.render(content, isDark, bg, textColor);
    }
}
