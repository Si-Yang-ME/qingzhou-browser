package com.siyang.qingzhou;

import android.graphics.Bitmap;
import android.webkit.WebView;

/** In-memory state for one open tab. */
final class BrowserTab {

    final long id;
    final WebView webView;
    String pendingUrl;
    String url;
    String title;
    Bitmap favicon;
    boolean loaded;
    boolean home;
    boolean reader;
    String readerOriginUrl;
    PageError error;
    boolean destroyed;

    BrowserTab(long id, WebView webView, String url, String title) {
        this.id = id;
        this.webView = webView;
        this.pendingUrl = url;
        this.url = url == null ? UrlUtils.HOME : url;
        this.home = UrlUtils.isHomeUrl(this.url);
        setTitle(title);
    }

    void setTitle(String value) {
        if (value != null && !value.trim().isEmpty()) {
            title = value.trim();
        } else if (title == null || title.trim().isEmpty()) {
            title = home ? "主页" : UrlUtils.fallbackTitle(url);
        }
    }

    String displayTitle() {
        if (title != null && !title.trim().isEmpty()) {
            return title;
        }
        return home ? "主页" : UrlUtils.fallbackTitle(url);
    }

    void setFavicon(Bitmap bitmap) {
        this.favicon = bitmap;
    }

    void destroy() {
        if (destroyed) {
            return;
        }
        destroyed = true;
        webView.stopLoading();
        webView.destroy();
    }

    static final class PageError {
        final String title;
        final String message;
        final String failedUrl;

        PageError(String title, String message, String failedUrl) {
            this.title = title;
            this.message = message;
            this.failedUrl = failedUrl;
        }
    }
}
