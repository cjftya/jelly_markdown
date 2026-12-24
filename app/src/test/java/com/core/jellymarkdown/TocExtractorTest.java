package com.core.jellymarkdown;

import com.core.jellymarkdown.model.TocItem;
import com.core.jellymarkdown.util.TocExtractor;
import org.junit.Test;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static org.junit.Assert.*;

public class TocExtractorTest {

    @Test
    public void testHeadingExtraction() {
        String markdown = "# Heading 1\n" +
                "## Heading 2\n" +
                "### 한글 제목\n" +
                "#### **Bold** and *Italic* Link [Google](https://google.com) and `code`\n" +
                "##### 중복 제목\n" +
                "###### 중복 제목\n" +
                "# \n"; // Empty heading

        List<TocItem> items = TocExtractor.extract(markdown);

        // 7 headings total
        assertEquals(7, items.size());

        // Check levels
        assertEquals(1, items.get(0).getLevel());
        assertEquals(2, items.get(1).getLevel());
        assertEquals(3, items.get(2).getLevel());
        assertEquals(4, items.get(3).getLevel());
        assertEquals(5, items.get(4).getLevel());
        assertEquals(6, items.get(5).getLevel());
        assertEquals(1, items.get(6).getLevel());

        // Check titles (plain text, markdown syntax stripped)
        assertEquals("Heading 1", items.get(0).getTitle());
        assertEquals("Heading 2", items.get(1).getTitle());
        assertEquals("한글 제목", items.get(2).getTitle());
        assertEquals("Bold and Italic Link Google and code", items.get(3).getTitle());
        assertEquals("중복 제목", items.get(4).getTitle());
        assertEquals("중복 제목", items.get(5).getTitle());
        assertEquals("", items.get(6).getTitle());

        // Check unique anchors (heading-0, heading-1, ...)
        assertEquals("heading-0", items.get(0).getAnchorId());
        assertEquals("heading-1", items.get(1).getAnchorId());
        assertEquals("heading-2", items.get(2).getAnchorId());
        assertEquals("heading-3", items.get(3).getAnchorId());
        assertEquals("heading-4", items.get(4).getAnchorId());
        assertEquals("heading-5", items.get(5).getAnchorId());
        assertEquals("heading-6", items.get(6).getAnchorId());

        // Check no duplicate anchor IDs
        Set<String> anchors = new HashSet<>();
        for (TocItem item : items) {
            anchors.add(item.getAnchorId());
        }
        assertEquals(7, anchors.size());
    }

    @Test
    public void testEmptyDocument() {
        List<TocItem> items = TocExtractor.extract("");
        assertTrue(items.isEmpty());

        List<TocItem> nullItems = TocExtractor.extract(null);
        assertTrue(nullItems.isEmpty());

        List<TocItem> noHeadings = TocExtractor.extract("Just plain text paragraph.");
        assertTrue(noHeadings.isEmpty());
    }

    @Test
    public void testYamlFrontMatterIgnoredInToc() {
        String markdown = "---\n" +
                "title: Metadata\n" +
                "date: 2026-11-15\n" +
                "---\n\n" +
                "# First Section\n";

        List<TocItem> items = TocExtractor.extract(markdown);
        assertEquals(1, items.size());
        assertEquals("First Section", items.get(0).getTitle());
        assertEquals("heading-0", items.get(0).getAnchorId());
    }

    @Test
    public void testAccurateSourceOffsetsWithCodeBlocksSetextAndFormatting() {
        String markdown = "```python\r\n" +
                "# not a heading\r\n" +
                "```\r\n\r\n" +
                "Setext Title\r\n" +
                "============\r\n\r\n" +
                "## **Bold** Title\r\n";

        List<TocItem> items = TocExtractor.extract(markdown);
        assertEquals(2, items.size());

        assertEquals("Setext Title", items.get(0).getTitle());
        assertEquals(markdown.indexOf("Setext Title"), items.get(0).getSourceStartOffset());

        assertEquals("Bold Title", items.get(1).getTitle());
        assertEquals(markdown.indexOf("## **Bold** Title"), items.get(1).getSourceStartOffset());
    }
}
