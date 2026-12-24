package com.core.jellymarkdown.document;

import android.net.Uri;

import com.core.jellymarkdown.data.DocumentRepository;
import com.core.jellymarkdown.model.TocItem;
import com.core.jellymarkdown.util.MarkdownRenderer;
import com.core.jellymarkdown.util.TocExtractor;

import java.util.List;

public final class SaveDocumentUseCase {
    private final DocumentRepository documentRepository;
    private final MarkdownRenderer markdownRenderer;

    public SaveDocumentUseCase(DocumentRepository documentRepository, MarkdownRenderer markdownRenderer) {
        this.documentRepository = documentRepository;
        this.markdownRenderer = markdownRenderer;
    }

    public SavedDocument execute(Uri uri, String content, boolean isDark, String bg, String textColor) throws Exception {
        List<TocItem> tocItems = TocExtractor.extract(content);
        String html = markdownRenderer.render(content, isDark, bg, textColor);

        String name = documentRepository.getFileName(uri);
        documentRepository.writeFileContent(uri, content);
        return new SavedDocument(name, tocItems, html);
    }
}