// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import com.siyang.qingzhou.core.common.model.Bookmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertFalse("dark start page must not hardcode a light inline background",
            html.contains("style=\"background:#E5F1FF\""))
        assertTrue(HomePage.build(SearchEngine.BING, null, false).contains("name=\"q\""))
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
