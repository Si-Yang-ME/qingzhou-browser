// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.browser

import android.graphics.Bitmap
import android.webkit.WebView
import com.siyang.qingzhou.core.common.UrlUtils

/** In-memory state for one open tab. */
class BrowserTab(
    val id: Long,
    val webView: WebView,
    url: String?,
    title: String?
) {
    var pendingUrl: String? = url
    var url: String = url ?: UrlUtils.HOME
        set(value) {
            field = value
            home = UrlUtils.isHomeUrl(value)
        }
    var title: String? = null
        private set
    var favicon: Bitmap? = null
    var loaded: Boolean = false
    var home: Boolean = UrlUtils.isHomeUrl(url)
        private set
    var reader: Boolean = false
    var readerOriginUrl: String? = null
    var error: PageError? = null
    var destroyed: Boolean = false
        private set

    init {
        setTitle(title)
    }

    fun setTitle(value: String?) {
        if (!value.isNullOrBlank()) {
            title = value.trim()
        } else if (title.isNullOrBlank()) {
            title = if (home) "主页" else UrlUtils.fallbackTitle(url)
        }
    }

    fun forceTitle(value: String) {
        title = value
    }

    fun displayTitle(): String =
        if (!title.isNullOrBlank()) title!! else if (home) "主页" else UrlUtils.fallbackTitle(url)

    fun destroy() {
        if (destroyed) return
        destroyed = true
        webView.stopLoading()
        webView.destroy()
    }

    data class PageError(val title: String, val message: String, val failedUrl: String)
}
