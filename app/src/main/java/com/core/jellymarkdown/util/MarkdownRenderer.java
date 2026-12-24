package com.core.jellymarkdown.util;

import android.content.Context;
import android.graphics.Color;

import com.core.jellymarkdown.R;
import com.core.jellymarkdown.render.HeadingAnchorPolicy;
import com.core.jellymarkdown.theme.ThemeColorUtils;

import org.commonmark.Extension;
import org.commonmark.ext.autolink.AutolinkExtension;
import org.commonmark.ext.front.matter.YamlFrontMatterExtension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemMarker;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.AttributeProvider;
import org.commonmark.renderer.html.AttributeProviderContext;
import org.commonmark.renderer.html.AttributeProviderFactory;
import org.commonmark.renderer.html.HtmlRenderer;

import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MarkdownRenderer {

    private static final List<Extension> EXTENSIONS = Arrays.asList(
            TablesExtension.create(),
            StrikethroughExtension.create(),
            TaskListItemsExtension.create(),
            AutolinkExtension.create(),
            YamlFrontMatterExtension.create()
    );

    private static final Pattern CALLOUT_PATTERN =
            Pattern.compile("^\\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\\](?:\\s+(.*))?$", Pattern.CASE_INSENSITIVE);

    private final Context context;
    private final Parser parser;

    public MarkdownRenderer(Context context) {
        this.context = context.getApplicationContext();
        this.parser = createParser();
    }

    public static Parser createParser() {
        return Parser.builder()
                .extensions(EXTENSIONS)
                .build();
    }

    public static Parser createParserWithSourceSpans() {
        return Parser.builder()
                .extensions(EXTENSIONS)
                .includeSourceSpans(IncludeSourceSpans.BLOCKS)
                .build();
    }

    public static String renderMarkdownToBodyHtml(Parser parser, String markdown) {
        return renderMarkdownToBodyHtml(parser, markdown, null);
    }

    public static String renderMarkdownToBodyHtml(Parser parser, String markdown, Map<String, String> localizedCalloutTitles) {
        if (markdown == null) {
            markdown = "";
        }
        Node document = parser.parse(markdown);
        final Map<BlockQuote, String> calloutTypes = extractCallouts(document);

        HtmlRenderer renderer = HtmlRenderer.builder()
                .extensions(EXTENSIONS)
                .escapeHtml(true)
                .sanitizeUrls(true)
                .attributeProviderFactory(new AttributeProviderFactory() {
                    @Override
                    public AttributeProvider create(AttributeProviderContext context) {
                        return new AttributeProvider() {
                            private int headingCounter = 0;

                            @Override
                            public void setAttributes(Node node, String tagName, Map<String, String> attributes) {
                                if (node instanceof Heading) {
                                    attributes.put("id", HeadingAnchorPolicy.forIndex(headingCounter));
                                    headingCounter++;
                                } else if (node instanceof BlockQuote) {
                                    String calloutType = calloutTypes.get(node);
                                    if (calloutType != null) {
                                        attributes.put("class", "callout callout-" + calloutType);
                                        attributes.put("data-callout-title", formatCalloutTitle(calloutType, localizedCalloutTitles));
                                    }
                                } else if (node instanceof ListItem && hasTaskListMarker((ListItem) node)) {
                                    attributes.put("class", "task-list-item");
                                } else if ("a".equals(tagName) && attributes.containsKey("href")) {
                                    if (!isSafeUrl(attributes.get("href"))) {
                                        attributes.remove("href");
                                    }
                                } else if ("img".equals(tagName) && attributes.containsKey("src")) {
                                    if (!isSafeImageUrl(attributes.get("src"))) {
                                        attributes.remove("src");
                                    }
                                }
                            }
                        };
                    }
                })
                .build();

        String htmlContent = renderer.render(document);
        return wrapTablesInScrollContainers(htmlContent);
    }

    private static boolean isSafeUrl(String rawUrl) {
        if (rawUrl == null) return false;
        String url = rawUrl.trim();
        if (url.isEmpty()) return false;
        if (url.startsWith("#") || url.startsWith("/") || url.startsWith("./") || url.startsWith("../")) {
            return true;
        }
        int colon = url.indexOf(':');
        if (colon == -1) {
            return true; // relative path without scheme
        }
        int slash = url.indexOf('/');
        int question = url.indexOf('?');
        int hash = url.indexOf('#');
        if ((slash != -1 && slash < colon) || (question != -1 && question < colon) || (hash != -1 && hash < colon)) {
            return true; // colon appears after path/query/fragment start
        }
        String scheme = url.substring(0, colon).toLowerCase(Locale.ROOT);
        return "http".equals(scheme) || "https".equals(scheme) || "mailto".equals(scheme) || "tel".equals(scheme);
    }

    private static boolean isSafeImageUrl(String rawUrl) {
        if (rawUrl == null) return false;
        String url = rawUrl.trim();
        if (url.isEmpty()) return false;
        int colon = url.indexOf(':');
        if (colon == -1) {
            return true;
        }
        String scheme = url.substring(0, colon).toLowerCase(Locale.ROOT);
        return "http".equals(scheme) || "https".equals(scheme);
    }

    private static Map<BlockQuote, String> extractCallouts(Node document) {
        Map<BlockQuote, String> calloutTypes = new IdentityHashMap<>();
        document.accept(new AbstractVisitor() {
            @Override
            public void visit(BlockQuote blockQuote) {
                Node firstChild = blockQuote.getFirstChild();
                if (firstChild instanceof Paragraph) {
                    Paragraph firstParagraph = (Paragraph) firstChild;
                    Node inline = firstParagraph.getFirstChild();
                    if (inline instanceof Text) {
                        Text textNode = (Text) inline;
                        String literal = textNode.getLiteral();
                        Matcher matcher = CALLOUT_PATTERN.matcher(literal != null ? literal : "");
                        if (matcher.matches()) {
                            String type = matcher.group(1).toLowerCase(Locale.US);
                            String trailing = matcher.group(2);
                            if (trailing != null && !trailing.isEmpty()) {
                                textNode.setLiteral(trailing);
                            } else {
                                Node next = textNode.getNext();
                                textNode.unlink();
                                if (next instanceof SoftLineBreak || next instanceof HardLineBreak) {
                                    next.unlink();
                                }
                                if (firstParagraph.getFirstChild() == null) {
                                    firstParagraph.unlink();
                                }
                            }
                            calloutTypes.put(blockQuote, type);
                        }
                    }
                }
                visitChildren(blockQuote);
            }
        });
        return calloutTypes;
    }

    private static boolean hasTaskListMarker(ListItem listItem) {
        for (Node child = listItem.getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof TaskListItemMarker) {
                return true;
            }
            if (child instanceof Paragraph) {
                for (Node grandChild = child.getFirstChild(); grandChild != null; grandChild = grandChild.getNext()) {
                    if (grandChild instanceof TaskListItemMarker) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static String formatCalloutTitle(String type, Map<String, String> localizedTitles) {
        if (localizedTitles != null) {
            String localized = localizedTitles.get(type);
            if (localized != null && !localized.isEmpty()) {
                return localized;
            }
        }
        switch (type) {
            case "note":
                return "\u2139\uFE0F Note";
            case "tip":
                return "\uD83D\uDCA1 Tip";
            case "important":
                return "\u2757 Important";
            case "warning":
                return "\u26A0\uFE0F Warning";
            case "caution":
                return "\uD83D\uDED1 Caution";
            default:
                return type.toUpperCase(Locale.US);
        }
    }

    private Map<String, String> getLocalizedCalloutTitles() {
        Map<String, String> titles = new HashMap<>();
        titles.put("note", context.getString(R.string.callout_note));
        titles.put("tip", context.getString(R.string.callout_tip));
        titles.put("important", context.getString(R.string.callout_important));
        titles.put("warning", context.getString(R.string.callout_warning));
        titles.put("caution", context.getString(R.string.callout_caution));
        return titles;
    }

    static String wrapTablesInScrollContainers(String htmlContent) {
        if (htmlContent == null || !htmlContent.contains("<table")) {
            return htmlContent != null ? htmlContent : "";
        }
        return htmlContent
                .replace("<table>", "<div class=\"table-scroll\"><table>")
                .replace("</table>", "</table></div>");
    }

    public String render(String markdown, boolean isDarkMode, String bgColor, String textColor) {
        String htmlContent = renderMarkdownToBodyHtml(parser, markdown, getLocalizedCalloutTitles());

        int fallbackBg = context.getColor(isDarkMode ? R.color.dark_app_bg : R.color.light_app_bg);
        int fallbackText = context.getColor(isDarkMode ? R.color.dark_text_primary : R.color.light_text_primary);
        int resolvedBg = ThemeColorUtils.isValidHex(bgColor) ? Color.parseColor(bgColor) : ThemeColorUtils.safeParseColor(bgColor, fallbackBg);
        int resolvedText = ThemeColorUtils.isValidHex(textColor) ? Color.parseColor(textColor) : ThemeColorUtils.safeParseColor(textColor, fallbackText);

        String safeBgHex = ThemeColorUtils.toHex(resolvedBg);
        String safeTextHex = ThemeColorUtils.toHex(resolvedText);

        // Determine whether background is dark to perform contrast correction for sub-elements
        boolean isBgDark = ThemeColorUtils.getLuminance(resolvedBg) < 0.5;

        // Apply contrast-corrected secondary/sub-element colors based on custom background lightness
        String textSecondary = colorHex(isBgDark ? R.color.dark_text_secondary : R.color.light_text_secondary);
        String dividerColor = colorHex(isBgDark ? R.color.dark_divider : R.color.light_divider);
        String linkColor = colorHex(isBgDark ? R.color.dark_link : R.color.light_link);
        String quoteBackground = colorHex(isBgDark ? R.color.dark_quote_bg : R.color.light_quote_bg);
        String quoteBorder = colorHex(isBgDark ? R.color.dark_quote_border : R.color.light_quote_border);
        String inlineCodeBackground = colorHex(isBgDark ? R.color.dark_inline_code_bg : R.color.light_inline_code_bg);
        String codeBlockBackground = colorHex(isBgDark ? R.color.dark_code_block_bg : R.color.light_code_block_bg);
        String codeText = colorHex(isBgDark ? R.color.dark_code_text : R.color.light_code_text);
        String selectionBackground = colorHex(isBgDark ? R.color.dark_selection_bg : R.color.light_selection_bg);

        String noteAccent = isBgDark ? "#60A5FA" : "#2563EB";
        String tipAccent = isBgDark ? "#4ADE80" : "#16A34A";
        String importantAccent = isBgDark ? "#C084FC" : "#9333EA";
        String warningAccent = isBgDark ? "#FBBF24" : "#D97706";
        String cautionAccent = isBgDark ? "#F87171" : "#DC2626";

        return "<!DOCTYPE html>\n" +
                "<html>\n" +
                "<head>\n" +
                "    <meta charset=\"utf-8\">\n" +
                "    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, user-scalable=yes\">\n" +
                "    <style>\n" +
                "        :root {\n" +
                "            --page-background: " + safeBgHex + ";\n" +
                "            --text-primary: " + safeTextHex + ";\n" +
                "            --text-secondary: " + textSecondary + ";\n" +
                "            --divider-color: " + dividerColor + ";\n" +
                "            --link-color: " + linkColor + ";\n" +
                "            --quote-background: " + quoteBackground + ";\n" +
                "            --quote-border: " + quoteBorder + ";\n" +
                "            --inline-code-background: " + inlineCodeBackground + ";\n" +
                "            --code-block-background: " + codeBlockBackground + ";\n" +
                "            --code-text: " + codeText + ";\n" +
                "            --selection-background: " + selectionBackground + ";\n" +
                "            --callout-note: " + noteAccent + ";\n" +
                "            --callout-tip: " + tipAccent + ";\n" +
                "            --callout-important: " + importantAccent + ";\n" +
                "            --callout-warning: " + warningAccent + ";\n" +
                "            --callout-caution: " + cautionAccent + ";\n" +
                "        }\n" +
                "        html {\n" +
                "            scroll-behavior: auto;\n" +
                "        }\n" +
                "        body {\n" +
                "            font-family: -apple-system, BlinkMacSystemFont, \"Segoe UI\", Roboto, Helvetica, Arial, sans-serif;\n" +
                "            font-size: 18px;\n" +
                "            line-height: 1.65;\n" +
                "            color: var(--text-primary);\n" +
                "            background-color: var(--page-background);\n" +
                "            padding: 20px 16px 80px 16px;\n" +
                "            margin: 0;\n" +
                "            word-wrap: break-word;\n" +
                "            word-break: break-word;\n" +
                "        }\n" +
                "        ::selection {\n" +
                "            background-color: var(--selection-background);\n" +
                "        }\n" +
                "        h1, h2, h3, h4, h5, h6 {\n" +
                "            margin-top: 1.6em;\n" +
                "            margin-bottom: 0.6em;\n" +
                "            font-weight: bold;\n" +
                "            line-height: 1.25;\n" +
                "            scroll-margin-top: 24px;\n" +
                "        }\n" +
                "        h1 { font-size: 1.5em; border-bottom: 1px solid var(--divider-color); padding-bottom: 0.3em; }\n" +
                "        h2 { font-size: 1.3em; border-bottom: 1px solid var(--divider-color); padding-bottom: 0.3em; }\n" +
                "        h3 { font-size: 1.15em; }\n" +
                "        h4 { font-size: 1.05em; }\n" +
                "        h5 { font-size: 0.95em; color: var(--text-secondary); }\n" +
                "        h6 { font-size: 0.9em; color: var(--text-secondary); }\n" +
                "        p {\n" +
                "            margin-top: 0;\n" +
                "            margin-bottom: 1.2em;\n" +
                "        }\n" +
                "        a {\n" +
                "            color: var(--link-color);\n" +
                "            text-decoration: none;\n" +
                "        }\n" +
                "        a:hover {\n" +
                "            text-decoration: underline;\n" +
                "        }\n" +
                "        del {\n" +
                "            color: var(--text-secondary);\n" +
                "            text-decoration: line-through;\n" +
                "            text-decoration-thickness: 1.5px;\n" +
                "        }\n" +
                "        ul, ol {\n" +
                "            margin-top: 0;\n" +
                "            margin-bottom: 1.2em;\n" +
                "            padding-left: 2em;\n" +
                "        }\n" +
                "        li {\n" +
                "            margin-bottom: 0.4em;\n" +
                "        }\n" +
                "        li > ul, li > ol {\n" +
                "            margin-top: 0.4em;\n" +
                "            margin-bottom: 0;\n" +
                "        }\n" +
                "        li.task-list-item {\n" +
                "            list-style-type: none;\n" +
                "            margin-left: -1.3em;\n" +
                "        }\n" +
                "        li.task-list-item input[type=\"checkbox\"] {\n" +
                "            accent-color: var(--link-color);\n" +
                "            width: 1.05em;\n" +
                "            height: 1.05em;\n" +
                "            margin: 0 0.45em 0 0;\n" +
                "            vertical-align: -0.12em;\n" +
                "        }\n" +
                "        blockquote {\n" +
                "            margin: 0 0 1.2em 0;\n" +
                "            padding: 0.6em 1em;\n" +
                "            color: var(--text-secondary);\n" +
                "            background-color: var(--quote-background);\n" +
                "            border-left: 0.25em solid var(--quote-border);\n" +
                "            border-radius: 0 8px 8px 0;\n" +
                "        }\n" +
                "        blockquote > :last-child {\n" +
                "            margin-bottom: 0;\n" +
                "        }\n" +
                "        blockquote.callout {\n" +
                "            color: var(--text-primary);\n" +
                "            padding: 0.8em 1em;\n" +
                "            border-left-width: 0.28em;\n" +
                "            border-radius: 0 10px 10px 0;\n" +
                "        }\n" +
                "        blockquote.callout::before {\n" +
                "            content: attr(data-callout-title);\n" +
                "            display: block;\n" +
                "            font-weight: 700;\n" +
                "            font-size: 0.92em;\n" +
                "            margin-bottom: 0.45em;\n" +
                "        }\n" +
                "        blockquote.callout-note { border-left-color: var(--callout-note); background-color: rgba(37, 99, 235, 0.09); background-color: color-mix(in srgb, var(--callout-note) 10%, var(--page-background)); }\n" +
                "        blockquote.callout-note::before { color: var(--callout-note); }\n" +
                "        blockquote.callout-tip { border-left-color: var(--callout-tip); background-color: rgba(22, 163, 74, 0.09); background-color: color-mix(in srgb, var(--callout-tip) 10%, var(--page-background)); }\n" +
                "        blockquote.callout-tip::before { color: var(--callout-tip); }\n" +
                "        blockquote.callout-important { border-left-color: var(--callout-important); background-color: rgba(147, 51, 234, 0.09); background-color: color-mix(in srgb, var(--callout-important) 10%, var(--page-background)); }\n" +
                "        blockquote.callout-important::before { color: var(--callout-important); }\n" +
                "        blockquote.callout-warning { border-left-color: var(--callout-warning); background-color: rgba(217, 119, 6, 0.09); background-color: color-mix(in srgb, var(--callout-warning) 10%, var(--page-background)); }\n" +
                "        blockquote.callout-warning::before { color: var(--callout-warning); }\n" +
                "        blockquote.callout-caution { border-left-color: var(--callout-caution); background-color: rgba(220, 38, 38, 0.09); background-color: color-mix(in srgb, var(--callout-caution) 10%, var(--page-background)); }\n" +
                "        blockquote.callout-caution::before { color: var(--callout-caution); }\n" +
                "        code {\n" +
                "            font-family: SFMono-Regular, Consolas, \"Liberation Mono\", Menlo, monospace;\n" +
                "            font-size: 0.85em;\n" +
                "            background-color: var(--inline-code-background);\n" +
                "            color: var(--code-text);\n" +
                "            padding: 0.25em 0.45em;\n" +
                "            border-radius: 4px;\n" +
                "        }\n" +
                "        pre {\n" +
                "            margin-top: 0;\n" +
                "            margin-bottom: 1.2em;\n" +
                "            padding: 16px;\n" +
                "            overflow-x: auto;\n" +
                "            background-color: var(--code-block-background);\n" +
                "            border-radius: 8px;\n" +
                "        }\n" +
                "        pre code {\n" +
                "            padding: 0;\n" +
                "            font-size: 0.9em;\n" +
                "            background-color: transparent;\n" +
                "            color: var(--code-text);\n" +
                "            border-radius: 0;\n" +
                "            word-break: normal;\n" +
                "            white-space: pre;\n" +
                "        }\n" +
                "        .table-scroll {\n" +
                "            width: 100%;\n" +
                "            overflow-x: auto;\n" +
                "            -webkit-overflow-scrolling: touch;\n" +
                "            margin: 0 0 1.3em 0;\n" +
                "            border: 1px solid var(--divider-color);\n" +
                "            border-radius: 10px;\n" +
                "            box-sizing: border-box;\n" +
                "        }\n" +
                "        table {\n" +
                "            width: 100%;\n" +
                "            border-collapse: collapse;\n" +
                "            font-size: 0.88em;\n" +
                "            line-height: 1.45;\n" +
                "            text-align: left;\n" +
                "        }\n" +
                "        thead th {\n" +
                "            background-color: var(--code-block-background);\n" +
                "            font-weight: 600;\n" +
                "            color: var(--text-primary);\n" +
                "            border-bottom: 1.5px solid var(--divider-color);\n" +
                "        }\n" +
                "        th, td {\n" +
                "            padding: 10px 14px;\n" +
                "            vertical-align: top;\n" +
                "            border-bottom: 1px solid var(--divider-color);\n" +
                "            border-right: 1px solid var(--divider-color);\n" +
                "            min-width: 84px;\n" +
                "            max-width: 280px;\n" +
                "            word-break: keep-all;\n" +
                "            overflow-wrap: break-word;\n" +
                "        }\n" +
                "        th:last-child, td:last-child {\n" +
                "            border-right: 0;\n" +
                "        }\n" +
                "        tbody tr:nth-child(even) {\n" +
                "            background-color: var(--quote-background);\n" +
                "        }\n" +
                "        tbody tr:last-child td {\n" +
                "            border-bottom: 0;\n" +
                "        }\n" +
                "        td code, th code {\n" +
                "            font-size: 0.85em;\n" +
                "            padding: 0.15em 0.35em;\n" +
                "        }\n" +
                "        hr {\n" +
                "            height: 0.25em;\n" +
                "            padding: 0;\n" +
                "            margin: 24px 0;\n" +
                "            background-color: var(--divider-color);\n" +
                "            border: 0;\n" +
                "        }\n" +
                "        img {\n" +
                "            max-width: 100%;\n" +
                "            height: auto;\n" +
                "            display: block;\n" +
                "            margin: 1.5em auto;\n" +
                "        }\n" +
                "    </style>\n" +
                "</head>\n" +
                "<body>\n" +
                "    " + htmlContent + "\n" +
                "</body>\n" +
                "</html>";
    }

    private String colorHex(int colorResId) {
        return String.format(Locale.US, "#%06X", 0xFFFFFF & context.getColor(colorResId));
    }
}
