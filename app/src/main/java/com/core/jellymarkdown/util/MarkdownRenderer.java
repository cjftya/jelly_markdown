package com.core.jellymarkdown.util;

import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.AttributeProvider;
import org.commonmark.renderer.html.AttributeProviderContext;
import org.commonmark.renderer.html.AttributeProviderFactory;
import org.commonmark.renderer.html.HtmlRenderer;

public class MarkdownRenderer {

    private final Parser parser;

    public MarkdownRenderer() {
        this.parser = Parser.builder().build();
    }

    public String render(String markdown, boolean isDarkMode, String bgColor, String textColor) {
        if (markdown == null) {
            markdown = "";
        }
        Node document = parser.parse(markdown);

        // Build HTML Renderer on-demand with custom heading ID attributes for TOC navigation
        HtmlRenderer renderer = HtmlRenderer.builder()
            .escapeHtml(true)
            .attributeProviderFactory(new AttributeProviderFactory() {
                @Override
                public AttributeProvider create(AttributeProviderContext context) {
                    return new AttributeProvider() {
                        private int headingCounter = 0;

                        @Override
                        public void setAttributes(Node node, String tagName, java.util.Map<String, String> attributes) {
                            if (node instanceof org.commonmark.node.Heading) {
                                attributes.put("id", "heading-" + headingCounter);
                                headingCounter++;
                            }
                        }
                    };
                }
            })
            .build();

        String htmlContent = renderer.render(document);

        // Determine whether background is dark to perform contrast correction for sub-elements
        boolean isBgDark = isDarkMode;
        try {
            int bgInt = android.graphics.Color.parseColor(bgColor);
            double r = android.graphics.Color.red(bgInt) / 255.0;
            double g = android.graphics.Color.green(bgInt) / 255.0;
            double b = android.graphics.Color.blue(bgInt) / 255.0;
            r = (r <= 0.03928) ? r / 12.92 : Math.pow((r + 0.055) / 1.055, 2.4);
            g = (g <= 0.03928) ? g / 12.92 : Math.pow((g + 0.055) / 1.055, 2.4);
            b = (b <= 0.03928) ? b / 12.92 : Math.pow((b + 0.055) / 1.055, 2.4);
            double luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b;
            isBgDark = (luminance < 0.5);
        } catch (Exception e) {
            // fallback
        }

        // Apply contrast-corrected secondary/sub-element colors based on custom background lightness
        String textSecondary = isBgDark ? "#B0B3B8" : "#5F6368";
        String dividerColor = isBgDark ? "#343434" : "#D7D7D2";
        String linkColor = isBgDark ? "#9DB7FF" : "#3159B8";
        String quoteBackground = isBgDark ? "#1D1F21" : "#EEEEEA";
        String quoteBorder = isBgDark ? "#777C82" : "#8A8D91";
        String inlineCodeBackground = isBgDark ? "#242424" : "#E9E9E5";
        String codeBlockBackground = isBgDark ? "#202020" : "#E5E5E1";
        String codeText = isBgDark ? "#E6E6E6" : "#252525";
        String selectionBackground = isBgDark ? "#39436B" : "#C5CAE9";

        return "<!DOCTYPE html>\n" +
                "<html>\n" +
                "<head>\n" +
                "    <meta charset=\"utf-8\">\n" +
                "    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, user-scalable=yes\">\n" +
                "    <style>\n" +
                "        :root {\n" +
                "            --page-background: " + bgColor + ";\n" +
                "            --text-primary: " + textColor + ";\n" +
                "            --text-secondary: " + textSecondary + ";\n" +
                "            --divider-color: " + dividerColor + ";\n" +
                "            --link-color: " + linkColor + ";\n" +
                "            --quote-background: " + quoteBackground + ";\n" +
                "            --quote-border: " + quoteBorder + ";\n" +
                "            --inline-code-background: " + inlineCodeBackground + ";\n" +
                "            --code-block-background: " + codeBlockBackground + ";\n" +
                "            --code-text: " + codeText + ";\n" +
                "            --selection-background: " + selectionBackground + ";\n" +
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
                "        blockquote {\n" +
                "            margin: 0 0 1.2em 0;\n" +
                "            padding: 0.5em 1em;\n" +
                "            color: var(--text-secondary);\n" +
                "            background-color: var(--quote-background);\n" +
                "            border-left: 0.25em solid var(--quote-border);\n" +
                "        }\n" +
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
}
