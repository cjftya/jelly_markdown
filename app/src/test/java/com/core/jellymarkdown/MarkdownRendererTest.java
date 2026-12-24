package com.core.jellymarkdown;

import com.core.jellymarkdown.util.MarkdownRenderer;

import org.commonmark.parser.Parser;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MarkdownRendererTest {

    @Test
    public void rendersGfmTablesWrappedInScrollContainer() {
        String markdown = "# Title\n\n" +
                "| Name | Role | Note |\n" +
                "| :--- | :---: | ---: |\n" +
                "| Jelly | Reader | 100 |\n";

        Parser parser = MarkdownRenderer.createParser();
        String html = MarkdownRenderer.renderMarkdownToBodyHtml(parser, markdown);

        assertTrue("Expected heading anchor in:\n" + html, html.contains("<h1 id=\"heading-0\">Title</h1>"));
        assertTrue("Expected scroll container in:\n" + html, html.contains("<div class=\"table-scroll\"><table>"));
        assertTrue("Expected thead in:\n" + html, html.contains("<thead>"));
        assertTrue("Expected header cells in:\n" + html, html.contains(">Name</th>") && html.contains(">Role</th>") && html.contains(">Note</th>"));
        assertTrue("Expected body cells in:\n" + html, html.contains(">Jelly</td>") && html.contains(">Reader</td>") && html.contains(">100</td>"));
        assertTrue("Expected closing wrapper in:\n" + html, html.contains("</table></div>"));
    }

    @Test
    public void escapesRawTableTagsInMarkdownWhileRenderingRealTables() {
        String markdown = "Literal <table> should be escaped.\n\n" +
                "| A | B |\n" +
                "| - | - |\n" +
                "| 1 | 2 |\n";

        Parser parser = MarkdownRenderer.createParser();
        String html = MarkdownRenderer.renderMarkdownToBodyHtml(parser, markdown);

        assertTrue(html.contains("&lt;table&gt;"));
        assertFalse(html.contains("Literal <div class=\"table-scroll\">"));
        assertTrue(html.contains("<div class=\"table-scroll\"><table>"));
        assertTrue(html.contains("</table></div>"));
    }

    @Test
    public void rendersTaskListsStrikethroughAndAutolinks() {
        String markdown = "- [ ] Todo item\n" +
                "- [x] Done item\n\n" +
                "~~deprecated~~ visit https://example.com\n";

        Parser parser = MarkdownRenderer.createParser();
        String html = MarkdownRenderer.renderMarkdownToBodyHtml(parser, markdown);

        assertTrue("Expected task-list-item class in:\n" + html, html.contains("<li class=\"task-list-item\">"));
        assertTrue("Expected checkbox in:\n" + html, html.contains("type=\"checkbox\""));
        assertTrue("Expected del tag in:\n" + html, html.contains("<del>deprecated</del>"));
        assertTrue("Expected autolink in:\n" + html,
                html.contains("href=\"https://example.com\">https://example.com</a>")
                        && html.contains("rel=\"nofollow\""));
    }

    @Test
    public void stripsYamlFrontMatterFromBodyHtml() {
        String markdown = "---\n" +
                "title: Sample Note\n" +
                "author: Jelly\n" +
                "---\n\n" +
                "# Real Heading\n";

        Parser parser = MarkdownRenderer.createParser();
        String html = MarkdownRenderer.renderMarkdownToBodyHtml(parser, markdown);

        assertFalse("YAML front matter should not leak into body:\n" + html, html.contains("title: Sample Note"));
        assertFalse("YAML front matter delimiter should not become hr or h2:\n" + html, html.contains("<h2>author: Jelly</h2>"));
        assertTrue("Real heading should remain:\n" + html, html.contains("<h1 id=\"heading-0\">Real Heading</h1>"));
    }

    @Test
    public void rendersGitHubStyleCalloutsWithoutRawMarker() {
        String markdown = "> [!NOTE]\n" +
                "> Helpful note content.\n\n" +
                "> [!WARNING] Immediate warning.\n";

        Parser parser = MarkdownRenderer.createParser();
        String html = MarkdownRenderer.renderMarkdownToBodyHtml(parser, markdown);

        assertTrue("Expected note callout class in:\n" + html, html.contains("class=\"callout callout-note\""));
        assertTrue("Expected note title attr in:\n" + html, html.contains("data-callout-title=\""));
        assertTrue("Expected note body in:\n" + html, html.contains("Helpful note content."));
        assertFalse("Marker [!NOTE] should be removed:\n" + html, html.contains("[!NOTE]"));

        assertTrue("Expected warning callout class in:\n" + html, html.contains("class=\"callout callout-warning\""));
        assertTrue("Expected inline warning body in:\n" + html, html.contains("Immediate warning."));
        assertFalse("Marker [!WARNING] should be removed:\n" + html, html.contains("[!WARNING]"));
    }

    @Test
    public void sanitizesDangerousLinkSchemes() {
        String markdown = "[bad](javascript:alert(1)) [data](data:text/html,hi) [ok](https://example.com)";

        Parser parser = MarkdownRenderer.createParser();
        String html = MarkdownRenderer.renderMarkdownToBodyHtml(parser, markdown);

        assertFalse("javascript: URL should be sanitized:\n" + html, html.contains("javascript:"));
        assertFalse("data: URL should be sanitized:\n" + html, html.contains("data:text/html"));
        assertTrue("https: URL should remain intact:\n" + html, html.contains("href=\"https://example.com\""));
    }

    @Test
    public void usesLocalizedCalloutTitlesWhenProvided() {
        String markdown = "> [!NOTE]\n> Localized content.\n";
        java.util.Map<String, String> titles = new java.util.HashMap<>();
        titles.put("note", "ℹ️ 참고");

        Parser parser = MarkdownRenderer.createParser();
        String html = MarkdownRenderer.renderMarkdownToBodyHtml(parser, markdown, titles);

        assertTrue("Expected localized callout title in:\n" + html, html.contains("data-callout-title=\"ℹ️ 참고\""));
    }
}
