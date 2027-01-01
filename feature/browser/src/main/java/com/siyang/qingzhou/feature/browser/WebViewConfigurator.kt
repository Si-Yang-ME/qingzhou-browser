// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.browser

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.siyang.qingzhou.core.common.UrlUtils
import com.siyang.qingzhou.core.data.Prefs

/**
 * Centralizes all WebView security and preference settings, keeping the Activity focused on
 * navigation and UI. Dangerous schemes and file/content access are never enabled.
 */
object WebViewConfigurator {

    @SuppressLint("SetJavaScriptEnabled")
    @JvmStatic
    fun configure(web: WebView, prefs: Prefs, incognito: Boolean, baseUserAgent: String?): String {
        val settings = web.settings
        val resolvedUa = baseUserAgent ?: settings.userAgentString.orEmpty()
        settings.apply {
            javaScriptEnabled = true
            // ePrivacy Art. 5(3): device storage is only writable after explicit consent.
            domStorageEnabled = prefs.websiteStorage()
            databaseEnabled = prefs.websiteStorage()
            allowFileAccess = false
            allowContentAccess = false
            loadsImagesAutomatically = true
            blockNetworkImage = prefs.blockImages()
            setSupportZoom(prefs.zoomEnabled())
            builtInZoomControls = prefs.zoomEnabled()
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            safeBrowsingEnabled = prefs.safeBrowsing()
            // Open _blank links in the current tab instead of dropping unmanaged popup windows.
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            userAgentString = if (prefs.desktopMode()) UrlUtils.DESKTOP_USER_AGENT else resolvedUa
            defaultTextEncodingName = "utf-8"
            cacheMode = WebSettings.LOAD_DEFAULT
            textZoom = prefs.textZoomPercent()
            saveFormData = prefs.saveFormData() && prefs.websiteStorage()
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, prefs.webDarkening())
        }
        applyCookies(web, prefs, incognito)
        web.isVerticalScrollBarEnabled = true
        web.isHorizontalScrollBarEnabled = false
        return resolvedUa
    }

    @JvmStatic
    fun applyCookies(web: WebView, prefs: Prefs, incognito: Boolean) {
        val cookies = CookieManager.getInstance()
        val allowed = !incognito && prefs.websiteStorage()
        cookies.setAcceptCookie(allowed)
        cookies.setAcceptThirdPartyCookies(web, allowed && !prefs.blockThirdPartyCookies())
    }

    @JvmStatic
    fun applyPreferences(web: WebView, prefs: Prefs, incognito: Boolean, baseUserAgent: String?) {
        val settings = web.settings
        val fallback = baseUserAgent?.takeUnless { it == UrlUtils.DESKTOP_USER_AGENT }
        settings.userAgentString = if (prefs.desktopMode()) UrlUtils.DESKTOP_USER_AGENT
        else fallback ?: settings.userAgentString
        settings.blockNetworkImage = prefs.blockImages()
        settings.setSupportZoom(prefs.zoomEnabled())
        settings.builtInZoomControls = prefs.zoomEnabled()
        settings.safeBrowsingEnabled = prefs.safeBrowsing()
        settings.domStorageEnabled = prefs.websiteStorage()
        settings.databaseEnabled = prefs.websiteStorage()
        settings.saveFormData = prefs.saveFormData() && prefs.websiteStorage()
        settings.textZoom = prefs.textZoomPercent()
        applyCookies(web, prefs, incognito)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, prefs.webDarkening())
        }
    }
}
