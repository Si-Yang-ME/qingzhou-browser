// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import java.util.Locale

/**
 * Pure URL safety helpers: external scheme whitelist, tracker blocking and HTTPS upgrade.
 * Kept free of Android dependencies so the rules can be unit tested on the JVM.
 */
object UrlSafety {

    /** Only these non-web schemes may be handed to external apps. */
    private val ALLOWED_EXTERNAL_SCHEMES = setOf("tel", "mailto", "sms", "geo")

    /** Suffix match list for common ad / analytics / tracking hosts. */
    private val TRACKER_DOMAINS = arrayOf(
        "doubleclick.net",
        "googlesyndication.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "connect.facebook.net",
        "facebook.net",
        "scorecardresearch.com",
        "quantserve.com",
        "hotjar.com",
        "mixpanel.com",
        "amplitude.com",
        "segment.io",
        "sentry.io",
        "crashlytics.com",
        "taboola.com",
        "outbrain.com",
        "ads.twitter.com",
        "static.ads-twitter.com",
        "analytics.tiktok.com",
        "bat.bing.com",
        "clarity.ms",
        "adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "casalemedia.com"
    )

    /** True when a non-http(s) scheme may be dispatched to an external application. */
    @JvmStatic
    fun isAllowedExternalScheme(scheme: String?): Boolean =
        scheme != null && ALLOWED_EXTERNAL_SCHEMES.contains(scheme.lowercase(Locale.ROOT))

    /** True when the host belongs to a known advertising / tracking domain. */
    @JvmStatic
    fun isBlockedTracker(url: String?): Boolean {
        val host = hostOf(url) ?: return false
        return TRACKER_DOMAINS.any { host == it || host.endsWith(".$it") }
    }

    /** Lowercased host without port, or null when the URL cannot be parsed. */
    @JvmStatic
    fun hostOf(url: String?): String? {
        if (url == null) return null
        return try {
            var value: String = url
            val schemeEnd = value.indexOf("://")
            if (schemeEnd > 0) value = value.substring(schemeEnd + 3)
            for (c in charArrayOf('/', '?', '#')) {
                val index = value.indexOf(c)
                if (index >= 0) value = value.substring(0, index)
            }
            val at = value.lastIndexOf('@')
            if (at >= 0) value = value.substring(at + 1)
            if (value.startsWith("[")) {
                val bracket = value.indexOf(']')
                if (bracket >= 0) return value.substring(0, bracket + 1).lowercase(Locale.ROOT)
            }
            val colon = value.indexOf(':')
            if (colon >= 0) value = value.substring(0, colon)
            if (value.isEmpty()) null else value.lowercase(Locale.ROOT)
        } catch (_: RuntimeException) {
            null
        }
    }

    /** True for loopback, RFC1918 private ranges and link-local addresses. */
    @JvmStatic
    fun isLocalHost(host: String?): Boolean {
        if (host == null) return false
        val value = host.lowercase(Locale.ROOT)
        if (value == "localhost" || value == "::1" || value.endsWith(".local")) return true
        val parts = value.split(Regex("\\."), limit = 0)
        if (parts.size != 4 || parts.any { it.isEmpty() || it.length > 3 ||
                it.any { c -> c !in '0'..'9' } }
        ) return false
        val a = parts[0].toIntOrNull() ?: return false
        val b = parts[1].toIntOrNull() ?: return false
        val c = parts[2].toIntOrNull() ?: return false
        val d = parts[3].toIntOrNull() ?: return false
        if (a > 255 || b > 255 || c > 255 || d > 255) return false
        return when (a) {
            127, 10 -> true
            172 -> b in 16..31
            192 -> b == 168
            169 -> b == 254
            else -> false
        }
    }

    /**
     * Upgrades a plain http:// URL to https:// for public hosts. Local hosts and any
     * non-http URL are returned unchanged.
     */
    @JvmStatic
    fun upgradeToHttps(url: String?): String? {
        if (url == null || !url.lowercase(Locale.ROOT).startsWith("http://")) return url
        val host = hostOf(url)
        if (isLocalHost(host)) return url
        return "https://" + url.substring("http://".length)
    }
}
