package com.core.jellymarkdown.document;

import android.net.Uri;

import com.core.jellymarkdown.data.DocumentRepository;
import com.core.jellymarkdown.data.UriPermissionService;
import com.core.jellymarkdown.model.TocItem;
import com.core.jellymarkdown.util.MarkdownRenderer;
import com.core.jellymarkdown.util.TocExtractor;

import java.util.List;

public final class LoadDocumentUseCase {
    private final DocumentRepository documentRepository;
    private final UriPermissionService uriPermissionService;
    private final MarkdownRenderer markdownRenderer;

    public LoadDocumentUseCase(DocumentRepository documentRepository, UriPermissionService uriPermissionService, MarkdownRenderer markdownRenderer) {
        this.documentRepository = documentRepository;
        this.uriPermissionService = uriPermissionService;
        this.markdownRenderer = markdownRenderer;
    }

    public LoadedDocument execute(Uri uri, boolean isDark, String bg, String textColor) throws Exception {
        String fileName = documentRepository.getFileName(uri);
        if (!documentRepository.isSupportedFile(uri, fileName)) {
            throw new UnsupportedDocumentFormatException();
        }

        String content = documentRepository.readFileContent(uri);
        List<TocItem> tocItems = TocExtractor.extract(content);
        String html = markdownRenderer.render(content, isDark, bg, textColor);
        boolean canWrite = uriPermissionService.checkIfUriWritable(uri);

        return new LoadedDocument(fileName, content, tocItems, html, canWrite);
    }
}