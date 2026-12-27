package com.siyang.qingzhou;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class HomePageTest {

    @Test
    public void buildsScriptFreeCspProtectedStartPage() {
        String html = HomePage.build(SearchEngine.BING, Collections.emptyList(), false);
        assertTrue(html.contains("Content-Security-Policy"));
        assertTrue(html.contains("default-src 'none'"));
        assertTrue(html.contains("form-action https:"));
        assertFalse(html.toLowerCase().contains("<script"));
        assertFalse(html.contains("onclick="));
        assertTrue(html.contains("action=\"https://www.bing.com/search\""));
        assertTrue(html.contains("method=\"get\""));
        assertTrue(html.contains("name=\"q\""));
        assertTrue(html.contains("<body>"));
        assertFalse(html.contains("body class=\"dark\""));
        assertTrue(html.contains("最近书签") == false);
    }

    @Test
    public void usesSelectedEngineAndDarkClass() {
        String html = HomePage.build(SearchEngine.BAIDU, null, true);
        assertTrue(html.contains("action=\"https://www.baidu.com/s\""));
        assertTrue(html.contains("name=\"wd\""));
        assertTrue(html.contains("<body class=\"dark\">"));
        assertTrue(HomePage.build(SearchEngine.BING, null, false).contains("name=\"q\""));
    }

    @Test
    public void escapesBookmarkTitleAndUrlInRecentSection() {
        Bookmark malicious = new Bookmark(1, "<script>alert('x')</script>",
                "https://example.com/?a=1&b=\"2\"", 0L);
        String html = HomePage.build(SearchEngine.BING, Arrays.asList(malicious, null,
                new Bookmark(2, "坏链接", "javascript:alert(1)", 0L)), false);
        assertTrue(html.contains("最近书签"));
        assertTrue(html.contains("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;"));
        assertFalse(html.contains("<script>alert"));
        assertTrue(html.contains("href=\"https://example.com/?a=1&amp;b=&quot;2&quot;\""));
        assertFalse(html.contains("javascript:alert(1)"));
    }

    @Test
    public void allowsHttpBookmarkAndFallsBackToHostWhenTitleBlank() {
        Bookmark noTitle = new Bookmark(1, "  ", "http://www.example.org/docs/", 0L);
        String html = HomePage.build(SearchEngine.GOOGLE, Collections.singletonList(noTitle), false);
        assertTrue(html.contains("href=\"http://www.example.org/docs/\""));
        assertTrue(html.contains(">www.example.org</span>"));
        assertTrue(html.contains("example.org/docs"));
    }

    @Test
    public void escapeHandlesNullAndAllSpecialCharacters() {
        org.junit.Assert.assertEquals("", HomePage.escape(null));
        org.junit.Assert.assertEquals("&lt;a&gt;&amp;&quot;b&quot;&#39;c&#39;", HomePage.escape("<a>&\"b\"'c'"));
    }
}
