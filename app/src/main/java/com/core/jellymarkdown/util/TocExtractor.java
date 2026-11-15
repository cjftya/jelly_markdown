package com.core.jellymarkdown.util;

import com.core.jellymarkdown.model.TocItem;
import com.core.jellymarkdown.render.HeadingAnchorPolicy;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.Heading;
import org.commonmark.node.Node;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;

import java.util.ArrayList;
import java.util.List;

public class TocExtractor {

    public static List<TocItem> extract(String markdown) {
        List<TocItem> items = new ArrayList<>();
        if (markdown == null || markdown.isEmpty()) {
            return items;
        }

        Parser parser = MarkdownRenderer.createParser();
        Node document = parser.parse(markdown);

        document.accept(new AbstractVisitor() {
            private int counter = 0;
            private int lastSearchIndex = 0;

            @Override
            public void visit(Heading heading) {
                String title = getHeadingText(heading);
                String anchorId = HeadingAnchorPolicy.forIndex(counter);
                
                int sourceStartOffset = findHeadingOffset(markdown, title, lastSearchIndex);
                if (sourceStartOffset != -1) {
                    lastSearchIndex = sourceStartOffset + title.length();
                } else {
                    sourceStartOffset = 0;
                }

                items.add(new TocItem(heading.getLevel(), title, anchorId, sourceStartOffset));
                counter++;

                visitChildren(heading);
            }
        });

        return items;
    }

    private static String getHeadingText(Node headingNode) {
        StringBuilder sb = new StringBuilder();
        collectText(headingNode, sb);
        return sb.toString().trim();
    }

    private static void collectText(Node node, StringBuilder sb) {
        for (Node child = node.getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof Text) {
                sb.append(((Text) child).getLiteral());
            } else if (child instanceof Code) {
                sb.append(((Code) child).getLiteral());
            } else {
                collectText(child, sb);
            }
        }
    }

    private static int findHeadingOffset(String markdown, String title, int startFrom) {
        if (startFrom >= markdown.length()) {
            startFrom = 0;
        }
        
        int idx = startFrom;
        while (idx < markdown.length()) {
            int lineStart = idx;
            int nextNewline = markdown.indexOf('\n', lineStart);
            String line;
            if (nextNewline != -1) {
                line = markdown.substring(lineStart, nextNewline);
                idx = nextNewline + 1;
            } else {
                line = markdown.substring(lineStart);
                idx = markdown.length();
            }

            String trimmed = line.trim();
            if (trimmed.startsWith("#")) {
                int level = 0;
                while (level < trimmed.length() && trimmed.charAt(level) == '#') {
                    level++;
                }
                if (level >= 1 && level <= 6 && level < trimmed.length() && trimmed.charAt(level) == ' ') {
                    if (line.contains(title)) {
                        return lineStart;
                    }
                }
            }
        }

        // Fallback: simple case-insensitive text search
        int simpleIdx = markdown.indexOf(title, startFrom);
        if (simpleIdx == -1) {
            simpleIdx = markdown.indexOf(title);
        }
        return simpleIdx != -1 ? simpleIdx : 0;
    }
}
