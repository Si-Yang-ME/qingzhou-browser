// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import com.siyang.qingzhou.core.common.model.Bookmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePageTest {

    @Test
    fun buildsScriptFreeCspProtectedStartPage() {
        val html = HomePage.build(SearchEngine.BING, emptyList<Bookmark>(), false)
        assertTrue(html.contains("Content-Security-Policy"))
        assertTrue(html.contains("default-src 'none'"))
        assertTrue(html.contains("form-action https:"))
        assertFalse(html.lowercase().contains("<script"))
        assertFalse(html.contains("onclick="))
        assertTrue(html.contains("action=\"https://www.bing.com/search\""))
        assertTrue(html.contains("method=\"get\""))
        assertTrue(html.contains("name=\"q\""))
        assertTrue(html.contains("<body>"))
        assertFalse(html.contains("body class=\"dark\""))
        assertFalse(html.contains("最近书签"))
        assertTrue(html.contains("qz-rise"))
    }

    @Test
    fun usesSelectedEngineAndDarkClass() {
        val html = HomePage.build(SearchEngine.BAIDU, null, true)
        assertTrue(html.contains("action=\"https://www.baidu.com/s\""))
        assertTrue(html.contains("name=\"wd\""))
        assertTrue(html.contains("<body class=\"dark\">"))
        assertTrue(html.contains("--reading-bg:#1C3A5E"))
        assertTrue(html.contains("color-scheme:dark"))
        assertTrue(html.contains(":root{--bg:#F2F2F7"))
        assertTrue(html.contains("color-scheme:light}"))
        assertFalse("dark start page must not hardcode a light inline background",
            html.contains("style=\"background:#E5F1FF\""))
        assertTrue(HomePage.build(SearchEngine.BING, null, false).contains("name=\"q\""))
    }

    @Test
    fun readerModeDeclaresMatchingColorScheme() {
        val body = "这是一段用于验证阅读器深色模式与色彩方案声明的较长正文内容，长度超过最小提取阈值。"
        val html = "<html><head><title>示例</title></head><body><p>$body</p><p>$body</p></body></html>"
        val dark = ReaderMode.toReaderHtml(html, "https://example.com/a", dark = true, readerScale = 1f)
        val light = ReaderMode.toReaderHtml(html, "https://example.com/a", dark = false, readerScale = 1f)
        assertNotNull(dark)
        assertNotNull(light)
        assertTrue(dark!!.contains(":root{color-scheme:dark}"))
        assertTrue(dark.contains("<body class=\"dark\">"))
        assertTrue(light!!.contains(":root{color-scheme:light}"))
    }

    @Test
    fun escapesBookmarkTitleAndUrlInRecentSection() {
        val malicious = Bookmark(1, "<script>alert('x')</script>", "https://example.com/?a=1&b=\"2\"", 0L)
        val html = HomePage.build(SearchEngine.BING, listOf(malicious, null,
            Bookmark(2, "坏链接", "javascript:alert(1)", 0L)), false)
        assertTrue(html.contains("最近书签"))
        assertTrue(html.contains("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;"))
        assertFalse(html.contains("<script>alert"))
        assertTrue(html.contains("href=\"https://example.com/?a=1&amp;b=&quot;2&quot;\""))
        assertFalse(html.contains("javascript:alert(1)"))
    }

    @Test
    fun allowsHttpBookmarkAndFallsBackToHostWhenTitleBlank() {
        val noTitle = Bookmark(1, "  ", "http://www.example.org/docs/", 0L)
        val html = HomePage.build(SearchEngine.GOOGLE, listOf(noTitle), false)
        assertTrue(html.contains("href=\"http://www.example.org/docs/\""))
        assertTrue(html.contains(">www.example.org</span>"))
        assertTrue(html.contains("example.org/docs"))
    }

    @Test
    fun escapeHandlesNullAndAllSpecialCharacters() {
        assertEquals("", HomePage.escape(null))
        assertEquals("&lt;a&gt;&amp;&quot;b&quot;&#39;c&#39;", HomePage.escape("<a>&\"b\"'c'"))
    }
}
