// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import java.util.Locale

/** Pure URL/search input normalization and display helpers. */
object UrlUtils {

    const val HOME = "about:home"
    const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Safari/537.36"

    /**
     * Converts address bar input into a loadable URL.
     * Explicit http/https URLs are kept; other schemes, whitespace and non-host text become
     * search queries so dangerous schemes are never executed from the address bar.
     */
    @JvmStatic
    fun normalizeInput(raw: String?, engine: SearchEngine?): String? {
        val input = raw?.trim().orEmpty()
        if (input.isEmpty()) return null
        val search = engine ?: SearchEngine.BING
        val lower = input.lowercase(Locale.ROOT)
        if (lower == HOME || lower == "about:blank" || lower == "qingzhou://home") return HOME
        if (lower.startsWith("http://") || lower.startsWith("https://")) return input
        if (hasScheme(input) || containsWhitespace(input)) return search.buildSearchUrl(input)
        if (looksLikeHost(input)) {
            return (if (isLocalHost(input)) "http://" else "https://") + input
        }
        return search.buildSearchUrl(input)
    }

    @JvmStatic
    fun isWebUrl(url: String?): Boolean {
        if (url == null) return false
        val lower = url.lowercase(Locale.ROOT)
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    @JvmStatic
    fun isHttps(url: String?): Boolean =
        url != null && url.lowercase(Locale.ROOT).startsWith("https://")

    @JvmStatic
    fun isHomeUrl(url: String?): Boolean {
        if (url == null) return true
        val lower = url.lowercase(Locale.ROOT)
        return lower == HOME || lower == "about:blank" || lower.startsWith("$HOME/") ||
            lower.startsWith("$HOME?") || lower.startsWith("$HOME#")
    }

    /** URL text shown in the address bar when it is not focused. */
    @JvmStatic
    fun prettyUrl(url: String?): String {
        if (url == null || isHomeUrl(url)) return ""
        var value = url.trim()
        val lower = value.lowercase(Locale.ROOT)
        if (lower.startsWith("https://")) {
            value = value.substring("https://".length)
        } else if (lower.startsWith("http://")) {
            value = value.substring("http://".length)
        }
        if (value.isEmpty()) return url.trim()
        if (value.startsWith("www.")) value = value.substring(4)
        while (value.endsWith("/")) value = value.dropLast(1)
        return value
    }

    /** Lower-cased host without user info or port; empty string when not parseable. */
    @JvmStatic
    fun hostOf(url: String?): String {
        if (!isWebUrl(url)) return ""
        val scheme = url!!.indexOf("://")
        var rest = url.substring(scheme + 3)
        var end = rest.length
        for (c in charArrayOf('/', '?', '#')) {
            val index = rest.indexOf(c)
            if (index >= 0 && index < end) end = index
        }
        var authority = rest.substring(0, end)
        val at = authority.lastIndexOf('@')
        if (at >= 0) authority = authority.substring(at + 1)
        if (authority.startsWith("[")) {
            val bracket = authority.indexOf(']')
            if (bracket >= 0) return authority.substring(0, bracket + 1).lowercase(Locale.ROOT)
        }
        val colon = authority.lastIndexOf(':')
        if (colon >= 0) authority = authority.substring(0, colon)
        return authority.lowercase(Locale.ROOT)
    }

    /** Best-effort title for a page that does not expose one. */
    @JvmStatic
    fun fallbackTitle(url: String?): String {
        if (isHomeUrl(url)) return ""
        val host = hostOf(url)
        return if (host.isEmpty()) url.orEmpty() else host
    }

    @JvmStatic
    fun sanitizeFileName(name: String?): String {
        if (name == null) return "download.bin"
        var cleaned = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim()
        while (cleaned.startsWith(".")) cleaned = cleaned.substring(1)
        if (cleaned.isEmpty()) return "download.bin"
        if (cleaned.length > 120) cleaned = cleaned.substring(0, 120)
        return cleaned
    }

    @JvmStatic
    fun hasScheme(input: String): Boolean {
        val colon = input.indexOf(':')
        if (colon <= 0) return false
        for (i in 0 until colon) {
            val c = input[i]
            val alpha = c in 'a'..'z' || c in 'A'..'Z'
            val digit = c in '0'..'9'
            if (i == 0 && !alpha) return false
            if (!(alpha || digit || c == '+' || c == '-' || c == '.')) return false
        }
        return input.startsWith("//", colon + 1)
    }

    internal fun containsWhitespace(input: String): Boolean = input.any { it.isWhitespace() }

    /** Checks whether the input starts with a host authority (domain, localhost or IP literal). */
    internal fun looksLikeHost(input: String): Boolean {
        val authority = authorityPart(input)
        if (authority.isEmpty()) return false
        if (authority.startsWith("[")) {
            val end = authority.indexOf(']')
            if (end <= 1) return false
            val tail = authority.substring(end + 1)
            return tail.isEmpty() || isValidPort(tail)
        }
        var host = authority
        val colon = authority.lastIndexOf(':')
        if (colon >= 0) {
            if (!isValidPort(authority.substring(colon))) return false
            host = authority.substring(0, colon)
        }
        if (host.isEmpty()) return false
        if (host.equals("localhost", ignoreCase = true)) return true
        if (isIpv4(host)) return true
        return isDomain(host)
    }

    internal fun isLocalHost(input: String): Boolean {
        var host = authorityPart(input)
        if (host.startsWith("[")) return true
        val colon = host.lastIndexOf(':')
        if (colon >= 0) host = host.substring(0, colon)
        return host.equals("localhost", ignoreCase = true) || isIpv4(host)
    }

    private fun authorityPart(input: String): String {
        var end = input.length
        for (c in charArrayOf('/', '?', '#')) {
            val index = input.indexOf(c)
            if (index >= 0 && index < end) end = index
        }
        return input.substring(0, end)
    }

    private fun isValidPort(portWithColon: String): Boolean {
        if (portWithColon.length !in 2..6 || portWithColon[0] != ':') return false
        for (i in 1 until portWithColon.length) {
            if (portWithColon[i] !in '0'..'9') return false
        }
        val port = portWithColon.substring(1).toIntOrNull() ?: return false
        return port in 1..65535
    }

    private fun isIpv4(host: String): Boolean {
        val parts = host.split(Regex("\\."), limit = 0)
        if (parts.size != 4) return false
        for (part in parts) {
            if (part.isEmpty() || part.length > 3) return false
            if (part.any { it !in '0'..'9' }) return false
            if ((part.toIntOrNull() ?: return false) > 255) return false
        }
        return true
    }

    private fun isDomain(host: String): Boolean {
        val labels = host.split(Regex("\\."), limit = 0)
        if (labels.size < 2) return false
        for (label in labels) {
            if (label.isEmpty() || label.length > 63) return false
            if (label.first() == '-' || label.last() == '-') return false
            if (label.any { !(it.isLetterOrDigit() || it == '-' || it == '_') }) return false
        }
        val tld = labels.last()
        if (tld.length < 2) return false
        return tld.any { !it.isDigit() }
    }
}
