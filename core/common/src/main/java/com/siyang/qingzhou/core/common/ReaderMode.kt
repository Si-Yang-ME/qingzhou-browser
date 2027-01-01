// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import java.util.Locale

/**
 * Builds a clean, script-free reader view from a page's HTML. All markup from the source
 * page is discarded and only escaped text blocks are re-emitted, so no scripts, forms or
 * remote resources can survive into the reader document.
 */
object ReaderMode {

    private const val MAX_PARAGRAPHS = 160
    private const val MIN_CONTENT_CHARS = 50

    /** Extracts the document title, or falls back to the host name. */
    @JvmStatic
    fun extractTitle(html: String?, sourceUrl: String?): String {
        if (html != null) {
            val start = findIgnoreCase(html, "<title")
            if (start >= 0) {
                val openEnd = html.indexOf('>', start)
                val close = findIgnoreCase(html, "</title>", openEnd + 1)
                if (openEnd > start && close > openEnd) {
                    val title = decodeEntities(html.substring(openEnd + 1, close)).trim()
                    if (title.isNotEmpty()) return HomePage.escape(title)
                }
            }
        }
        return HomePage.escape(UrlUtils.fallbackTitle(sourceUrl))
    }

    /** Returns a reader HTML document, or null when the page has too little readable text. */
    @JvmStatic
    @JvmOverloads
    fun toReaderHtml(
        html: String?,
        sourceUrl: String?,
        dark: Boolean,
        readerScale: Float = 1.0f
    ): String? {
        if (html == null || html.length < MIN_CONTENT_CHARS) return null
        var body = stripIgnoredBlocks(html)
        val bodyStart = findIgnoreCase(body, "<body")
        if (bodyStart >= 0) {
            val openEnd = body.indexOf('>', bodyStart)
            if (openEnd > bodyStart) body = body.substring(openEnd + 1)
        }
        val bodyEnd = findIgnoreCase(body, "</body>")
        if (bodyEnd > 0) body = body.substring(0, bodyEnd)
        val paragraphs = extractParagraphs(body)
        if (paragraphs.sumOf { it.length } < MIN_CONTENT_CHARS || paragraphs.isEmpty()) return null

        val host = UrlUtils.prettyUrl(sourceUrl.orEmpty())
        val out = StringBuilder()
        for (i in 0 until minOf(paragraphs.size, MAX_PARAGRAPHS)) {
            out.append("<p>").append(HomePage.escape(paragraphs[i])).append("</p>")
        }
        val scale = readerScale.coerceIn(0.75f, 1.5f)
        val theme = if (dark)
            ":root{color-scheme:dark}body.dark{--bg:#000000;--text:#F2F2F7;--muted:#98989D;--rule:#38383A;}"
        else
            ":root{color-scheme:light}body{--bg:#FFFFFF;--text:#1C1C1E;--muted:#6C6C70;--rule:#E5E5EA;}"
        val title = extractTitle(html, sourceUrl)
        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\">" +
            "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; " +
            "style-src 'unsafe-inline'; img-src 'none'; form-action 'none'; base-uri 'none'\">" +
            "<title>$title</title><style>" +
            "*{box-sizing:border-box}html,body{margin:0;padding:0}" +
            "body{--reader-scale:$scale;background:var(--bg);color:var(--text);" +
            "font-family:-apple-system,BlinkMacSystemFont,'Segoe UI','Noto Sans SC','Microsoft YaHei'," +
            "sans-serif;-webkit-font-smoothing:antialiased}" +
            theme +
            "main{max-width:680px;margin:0 auto;padding:32px 22px 64px;" +
            "animation:qz-reader-in .28s cubic-bezier(.2,.85,.25,1) both}" +
            "@keyframes qz-reader-in{from{opacity:0;transform:translateY(8px)}to{opacity:1;transform:none}}" +
            "h1{font-size:calc(28px * var(--reader-scale));line-height:1.3;letter-spacing:-.01em;margin:0 0 8px}" +
            ".source{font-size:13px;color:var(--muted);margin:0 0 22px;padding-bottom:18px;" +
            "border-bottom:1px solid var(--rule)}" +
            "p{font-size:calc(17px * var(--reader-scale));line-height:1.75;margin:0 0 18px;word-break:break-word}" +
            "footer{margin-top:32px;padding-top:16px;border-top:1px solid var(--rule);" +
            "font-size:12px;color:var(--muted)}" +
            "@media (max-width:420px){main{padding:24px 16px 48px}}" +
            "@media (prefers-reduced-motion:reduce){*{animation:none!important}}" +
            "</style></head>" + (if (dark) "<body class=\"dark\">" else "<body>") +
            "<main><h1>$title</h1>" +
            "<div class=\"source\">${HomePage.escape(host)}</div>" +
            out +
            "<footer>轻舟阅读器 · 已移除脚本、广告与追踪内容</footer></main></body></html>"
    }

    private fun stripIgnoredBlocks(html: String): String {
        var result = html
        for (tag in arrayOf("script", "style", "noscript", "svg", "iframe", "template", "nav", "header", "footer", "aside", "form")) {
            result = removeTag(result, tag)
        }
        return result
    }

    private fun removeTag(input: String, tag: String): String {
        var result = input
        var lower = result.lowercase(Locale.ROOT)
        var guard = 0
        while (guard++ < 200) {
            val openPattern = "<$tag"
            var start = findIgnoreCase(lower, openPattern)
            if (start < 0) break
            var afterName = start + openPattern.length
            if (afterName < lower.length && isNameChar(lower[afterName])) {
                val next = findIgnoreCase(lower, openPattern, afterName)
                if (next < 0) break
                start = next
                afterName = start + openPattern.length
            }
            val openEnd = lower.indexOf('>', afterName)
            if (openEnd < 0) {
                result = result.substring(0, start)
                lower = result.lowercase(Locale.ROOT)
                break
            }
            if (openEnd > afterName && result[openEnd - 1] == '/') {
                result = result.substring(0, start) + result.substring(openEnd + 1)
                lower = result.lowercase(Locale.ROOT)
                continue
            }
            val closePattern = "</$tag>"
            val close = findIgnoreCase(lower, closePattern, openEnd + 1)
            result = if (close < 0) {
                result.substring(0, start) + result.substring(openEnd + 1)
            } else {
                result.substring(0, start) + result.substring(close + closePattern.length)
            }
            lower = result.lowercase(Locale.ROOT)
        }
        return result
    }

    private fun isNameChar(c: Char): Boolean =
        c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '_'

    private fun extractParagraphs(bodyText: String): List<String> {
        var text = bodyText.replace(Regex("(?i)<br\\s*/?>"), "\n")
        text = text.replace(Regex("(?i)</(p|div|h[1-6]|li|tr|section|article|blockquote)>"), "\n\n")
        text = text.replace(Regex("(?i)<(p|div|h[1-6]|li|tr|section|article|blockquote)[^>]*>"), "\n")
        text = text.replace(Regex("<[^>]*>"), " ")
        text = decodeEntities(text)
        val paragraphs = mutableListOf<String>()
        val chunk = StringBuilder()
        for (line in text.replace('\r', ' ').split("\n")) {
            val clean = collapseSpaces(line)
            if (clean.isEmpty()) {
                flush(chunk, paragraphs)
                continue
            }
            if (chunk.isNotEmpty()) chunk.append(' ')
            chunk.append(clean)
            if (chunk.length >= 1800) flush(chunk, paragraphs)
        }
        flush(chunk, paragraphs)
        return paragraphs
    }

    private fun flush(chunk: StringBuilder, paragraphs: MutableList<String>) {
        val value = chunk.toString().trim()
        chunk.setLength(0)
        if (value.length >= 12) paragraphs.add(value)
    }

    private fun collapseSpaces(line: String): String {
        val out = StringBuilder(line.length)
        for (c in line) {
            if (c == '\t' || c == '\u00a0' || c == ' ' || c == 0x0C.toChar()) {
                if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
            } else if (c.code >= 0x20) {
                out.append(c)
            }
        }
        return out.toString().trim()
    }

    private fun decodeEntities(value: String): String = value
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&#8217;", "’")
        .replace("&#8216;", "‘")
        .replace("&#8220;", "“")
        .replace("&#8221;", "”")
        .replace("&#8212;", "—")
        .replace("&#8230;", "…")

    private fun findIgnoreCase(haystack: String, needle: String): Int =
        findIgnoreCase(haystack, needle, 0)

    private fun findIgnoreCase(haystack: String, needle: String, from: Int): Int {
        if (from < 0 || from > haystack.length - needle.length) return -1
        return haystack.indexOf(needle, from, ignoreCase = true)
    }
}
