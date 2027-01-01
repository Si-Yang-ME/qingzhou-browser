// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.download

import java.net.URI
import java.util.Locale

/** Pure, unit-testable safety and naming rules for user downloads. */
object DownloadRules {

    private val INVALID_NAME = Regex("[\\\\/:*?\"<>|\\x00-\\x1F\\x7F]")
    private const val MAX_NAME_LENGTH = 120

    fun isAllowedUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    /** True when a redirect stays within the allowlist and never downgrades HTTPS to HTTP. */
    fun isSafeRedirect(originalUrl: String?, finalUrl: String?): Boolean {
        if (!isAllowedUrl(finalUrl)) return false
        if (originalUrl?.startsWith("https://", ignoreCase = true) == true &&
            finalUrl?.startsWith("https://", ignoreCase = true) != true
        ) return false
        return true
    }

    fun sanitizeFileName(raw: String?, fallback: String = "download"): String {
        val candidate = raw?.trim().orEmpty()
            .replace(INVALID_NAME, "_")
            .trim('.', ' ', '_')
        val safe = if (candidate.isEmpty() || candidate.equals("..", ignoreCase = true)) fallback else candidate
        return safe.take(MAX_NAME_LENGTH)
    }

    fun parseContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        val star = Regex("filename\\*\\s*=\\s*(?:UTF-8|utf-8)?''?([^;]+)", RegexOption.IGNORE_CASE)
        star.find(header)?.groupValues?.getOrNull(1)?.let { return decodePercent(it) }
        val plain = Regex("filename\\s*=\\s*(\"[^\"]*\"|[^;]+)", RegexOption.IGNORE_CASE)
        plain.find(header)?.groupValues?.getOrNull(1)
            ?.trim('"', ' ', '\'')?.let { return it }
        return null
    }

    private fun decodePercent(value: String): String {
        val bytes = ByteArrayOutputStreamCompat()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '%' && i + 2 < value.length) {
                val hex = value.substring(i + 1, i + 3)
                val byte = hex.toIntOrNull(16)
                if (byte != null) {
                    bytes.add(byte.toByte())
                    i += 3
                    continue
                }
            }
            for (b in c.toString().toByteArray(Charsets.UTF_8)) bytes.add(b)
            i++
        }
        return String(bytes.toByteArray(), Charsets.UTF_8)
    }

    private class ByteArrayOutputStreamCompat {
        private val data = ArrayList<Byte>()
        fun add(b: Byte) { data.add(b) }
        fun toByteArray(): ByteArray = ByteArray(data.size) { data[it] }
    }

    fun guessFileName(url: String, disposition: String?, mime: String?): String {
        val fromHeader = parseContentDisposition(disposition)
        if (!fromHeader.isNullOrBlank()) return sanitizeFileName(fromHeader)
        val path = try { URI(url).path.orEmpty() } catch (_: Exception) { "" }
        val last = path.substringAfterLast('/', "")
        if (last.isNotBlank() && last.contains('.')) return sanitizeFileName(last)
        val ext = extensionFromMime(mime)
        val host = try { URI(url).host?.replace('.', '_') } catch (_: Exception) { null }
        return sanitizeFileName("${host ?: "download"}${ext}")
    }

    fun extensionFromMime(mime: String?): String = when (mime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)) {
        "application/pdf" -> ".pdf"
        "application/zip", "application/x-zip-compressed" -> ".zip"
        "application/vnd.android.package-archive" -> ".apk"
        "image/jpeg" -> ".jpg"
        "image/png" -> ".png"
        "image/webp" -> ".webp"
        "image/gif" -> ".gif"
        "text/plain" -> ".txt"
        "text/html" -> ".html"
        "audio/mpeg" -> ".mp3"
        "video/mp4" -> ".mp4"
        else -> ""
    }

    fun uniqueFileName(existing: Set<String>, wanted: String): String {
        val clean = sanitizeFileName(wanted)
        if (clean !in existing) return clean
        val dot = clean.lastIndexOf('.')
        val stem = if (dot > 0) clean.substring(0, dot) else clean
        val ext = if (dot > 0) clean.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = "$stem ($index)$ext"
            if (candidate !in existing) return candidate.take(MAX_NAME_LENGTH)
            index++
        }
    }

    /** Returns true when the server honoured the Range request and local bytes are still valid. */
    fun canResume(status: Int, contentRange: String?, localBytes: Long): Boolean {
        if (status != 206 || localBytes <= 0L) return false
        val range = contentRange ?: return false
        val match = Regex("bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)").find(range) ?: return false
        val start = match.groupValues[1].toLongOrNull() ?: return false
        val end = match.groupValues[2].toLongOrNull() ?: return false
        val total = match.groupValues[3].toLongOrNull() ?: -1L
        if (end < localBytes || (total > 0L && localBytes > total)) return false
        return start == localBytes
    }
}
