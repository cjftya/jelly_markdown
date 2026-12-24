package com.core.jellymarkdown.manager;

import android.graphics.Color;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.util.Locale;

public class WebViewManager {
    private final WebView webView;

    public WebViewManager(WebView webView) {
        this.webView = webView;
    }

    public void setupWebView(WebViewClientCallback callback) {
        webView.setBackgroundColor(Color.TRANSPARENT);

        WebSettings webSettings = webView.getSettings();
        webSettings.setJavaScriptEnabled(true);

        // Security configurations
        webSettings.setAllowFileAccess(false);
        webSettings.setAllowContentAccess(false);
        webSettings.setAllowFileAccessFromFileURLs(false);
        webSettings.setAllowUniversalAccessFromFileURLs(false);
        webSettings.setDomStorageEnabled(false);
        webSettings.setDatabaseEnabled(false);

        // Pinch-to-zoom configurations
        webSettings.setSupportZoom(true);
        webSettings.setBuiltInZoomControls(true);
        webSettings.setDisplayZoomControls(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (url != null) {
                    String scheme = url.getScheme() != null ? url.getScheme().toLowerCase(Locale.ROOT) : "";
                    if ("http".equals(scheme) || "https".equals(scheme) || "mailto".equals(scheme) || "tel".equals(scheme)) {
                        callback.onExternalUrlClick(url);
                        return true;
                    }
                    // Allow in-page anchor navigation on the local rendered document only.
                    if ("about".equals(scheme) && "blank".equals(url.getSchemeSpecificPart()) && url.getFragment() != null) {
                        return false;
                    }
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                callback.onPageFinished();
            }
        });
    }

    public void scrollToAnchor(String anchorId) {
        if (anchorId == null || anchorId.isEmpty()) return;
        String quotedId = JSONObject.quote(anchorId);
        String js = "(function() {\n" +
                "    var el = document.getElementById(" + quotedId + ");\n" +
                "    if (el) { el.scrollIntoView(); }\n" +
                "})()";
        webView.evaluateJavascript(js, null);
    }

    public void evaluateReadingPosition(android.webkit.ValueCallback<String> callback) {
        String jsCode = "(function() {\n" +
            "    var headings = document.querySelectorAll('h1, h2, h3, h4, h5, h6');\n" +
            "    var bestId = null;\n" +
            "    var bestDiff = -Infinity;\n" +
            "    var fallbackId = null;\n" +
            "    var fallbackDiff = Infinity;\n" +
            "    for (var i = 0; i < headings.length; i++) {\n" +
            "        var h = headings[i];\n" +
            "        if (h.id) {\n" +
            "            var rect = h.getBoundingClientRect();\n" +
            "            if (rect.top <= 30) {\n" +
            "                if (rect.top > bestDiff) {\n" +
            "                    bestDiff = rect.top;\n" +
            "                    bestId = h.id;\n" +
            "                }\n" +
            "            } else {\n" +
            "                if (rect.top < fallbackDiff) {\n" +
            "                    fallbackDiff = rect.top;\n" +
            "                    fallbackId = h.id;\n" +
            "                }\n" +
            "            }\n" +
            "        }\n" +
            "    }\n" +
            "    var scrollY = window.pageYOffset || document.documentElement.scrollTop;\n" +
            "    var maxScrollY = (document.documentElement.scrollHeight || document.body.scrollHeight) - window.innerHeight;\n" +
            "    var ratio = maxScrollY > 0 ? (scrollY / maxScrollY) : 0;\n" +
            "    return JSON.stringify({\n" +
            "        anchorId: bestId || fallbackId || '',\n" +
            "        ratio: ratio\n" +
            "    });\n" +
            "})()";

        webView.evaluateJavascript(jsCode, callback);
    }

    public void restoreScrollPosition(String lastAnchorId, double lastScrollRatio) {
        double safeRatio = Double.isFinite(lastScrollRatio) ? Math.max(0.0, Math.min(1.0, lastScrollRatio)) : 0.0;
        if (lastAnchorId != null && !lastAnchorId.isEmpty()) {
            String quotedId = JSONObject.quote(lastAnchorId);
            String js = "(function() {\n" +
                "    var el = document.getElementById(" + quotedId + ");\n" +
                "    if (el) {\n" +
                "        el.scrollIntoView();\n" +
                "        return 'anchor';\n" +
                "    } else {\n" +
                "        var maxScroll = (document.documentElement.scrollHeight || document.body.scrollHeight) - window.innerHeight;\n" +
                "        if (maxScroll > 0) {\n" +
                "            window.scrollTo(0, maxScroll * " + safeRatio + ");\n" +
                "            return 'ratio';\n" +
                "        }\n" +
                "    }\n" +
                "    return 'none';\n" +
                "})()";
            webView.evaluateJavascript(js, null);
        } else if (safeRatio > 0.0) {
            String js = "(function() {\n" +
                "    var maxScroll = (document.documentElement.scrollHeight || document.body.scrollHeight) - window.innerHeight;\n" +
                "    if (maxScroll > 0) {\n" +
                "        window.scrollTo(0, maxScroll * " + safeRatio + ");\n" +
                "    }\n" +
                "})()";
            webView.evaluateJavascript(js, null);
        }
    }

    public interface WebViewClientCallback {
        void onExternalUrlClick(Uri url);
        void onPageFinished();
    }
}
