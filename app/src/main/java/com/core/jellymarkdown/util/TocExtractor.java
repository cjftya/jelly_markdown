package com.core.jellymarkdown.util;

import com.core.jellymarkdown.model.TocItem;
import com.core.jellymarkdown.render.HeadingAnchorPolicy;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.Heading;
import org.commonmark.node.Node;
import org.commonmark.node.SourceSpan;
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

        Parser parser = MarkdownRenderer.createParserWithSourceSpans();
        Node document = parser.parse(markdown);
        int[] lineStartOffsets = computeLineStartOffsets(markdown);

        document.accept(new AbstractVisitor() {
            private int counter = 0;

            @Override
            public void visit(Heading heading) {
                String title = getHeadingText(heading);
                String anchorId = HeadingAnchorPolicy.forIndex(counter);
                int sourceStartOffset = resolveHeadingOffset(heading, lineStartOffsets, markdown.length());

                items.add(new TocItem(heading.getLevel(), title, anchorId, sourceStartOffset));
                counter++;

                visitChildren(heading);
            }
        });

        return items;
    }

    private static int[] computeLineStartOffsets(String text) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        int len = text.length();
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c == '\r') {
                if (i + 1 < len && text.charAt(i + 1) == '\n') {
                    i++;
                }
                starts.add(i + 1);
            } else if (c == '\n') {
                starts.add(i + 1);
            }
        }
        int[] result = new int[starts.size()];
        for (int i = 0; i < starts.size(); i++) {
            result[i] = starts.get(i);
        }
        return result;
    }

    private static int resolveHeadingOffset(Heading heading, int[] lineStartOffsets, int textLength) {
        List<SourceSpan> spans = heading.getSourceSpans();
        if (spans != null && !spans.isEmpty()) {
            SourceSpan first = spans.get(0);
            int lineIndex = first.getLineIndex();
            if (lineIndex >= 0 && lineIndex < lineStartOffsets.length) {
                int offset = lineStartOffsets[lineIndex] + first.getColumnIndex();
                return Math.max(0, Math.min(offset, textLength));
            }
        }
        return 0;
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
}
