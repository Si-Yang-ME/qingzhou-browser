// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {

    @Test
    fun idsResolveAndUnknownFallsBackToBing() {
        assertEquals(SearchEngine.BING, SearchEngine.fromId("bing"))
        assertEquals(SearchEngine.BAIDU, SearchEngine.fromId("baidu"))
        assertEquals(SearchEngine.GOOGLE, SearchEngine.fromId("google"))
        assertEquals(SearchEngine.DUCKDUCKGO, SearchEngine.fromId("duckduckgo"))
        assertEquals(SearchEngine.BING, SearchEngine.fromId(null))
        assertEquals(SearchEngine.BING, SearchEngine.fromId("not-an-engine"))
    }

    @Test
    fun searchUrlEncodesUtf8AndSpaces() {
        assertEquals("https://www.bing.com/search?q=%E8%BD%BB%E8%88%9F%20browser",
            SearchEngine.BING.buildSearchUrl("  轻舟 browser  "))
        assertEquals("https://www.baidu.com/s?wd=a%2Bb", SearchEngine.BAIDU.buildSearchUrl("a+b"))
        assertEquals("https://www.google.com/search?q=1%2B1%3D2", SearchEngine.GOOGLE.buildSearchUrl("1+1=2"))
        assertEquals("https://duckduckgo.com/?q=", SearchEngine.DUCKDUCKGO.buildSearchUrl(null))
    }

    @Test
    fun queryParameterMatchesEachEngine() {
        assertEquals("wd", SearchEngine.BAIDU.queryParam())
        assertEquals("q", SearchEngine.BING.queryParam())
        assertEquals("q", SearchEngine.GOOGLE.queryParam())
        assertEquals("q", SearchEngine.DUCKDUCKGO.queryParam())
    }

    @Test
    fun searchActionIsHttpsAndHasNoQuery() {
        for (engine in SearchEngine.entries) {
            assertTrue(engine.searchAction().startsWith("https://"))
            assertTrue(!engine.searchAction().contains("%s"))
            assertTrue(!engine.searchAction().contains("?"))
            assertTrue(engine.id().matches(Regex("[a-z]+")))
            assertTrue(engine.labelRes() != 0)
        }
    }
}
