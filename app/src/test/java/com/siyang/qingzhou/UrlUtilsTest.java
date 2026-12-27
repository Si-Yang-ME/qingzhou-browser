package com.siyang.qingzhou;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UrlUtilsTest {

    @Test
    public void keepsExplicitHttpAndHttpsUrls() {
        assertEquals("https://example.com/a?b=1#c",
                UrlUtils.normalizeInput("  https://example.com/a?b=1#c  ", SearchEngine.BING));
        assertEquals("http://example.com", UrlUtils.normalizeInput("http://example.com", SearchEngine.BING));
    }

    @Test
    public void addsHttpsToBareDomains() {
        assertEquals("https://example.com", UrlUtils.normalizeInput("example.com", SearchEngine.BING));
        assertEquals("https://www.example.com/docs?q=1",
                UrlUtils.normalizeInput("www.example.com/docs?q=1", SearchEngine.BING));
        assertEquals("https://例子.测试/路径", UrlUtils.normalizeInput("例子.测试/路径", SearchEngine.BING));
        assertEquals("https://example.com:8443/path",
                UrlUtils.normalizeInput("example.com:8443/path", SearchEngine.BING));
    }

    @Test
    public void usesHttpForLocalHostsAndIpLiterals() {
        assertEquals("http://localhost:8080", UrlUtils.normalizeInput("localhost:8080", SearchEngine.BING));
        assertEquals("http://127.0.0.1:8000/a", UrlUtils.normalizeInput("127.0.0.1:8000/a", SearchEngine.BING));
        assertEquals("http://192.168.1.10", UrlUtils.normalizeInput("192.168.1.10", SearchEngine.BING));
        assertEquals("http://[::1]:8080/", UrlUtils.normalizeInput("[::1]:8080/", SearchEngine.BING));
    }

    @Test
    public void turnsPlainTextIntoSearches() {
        assertEquals("https://www.bing.com/search?q=android%20%E6%B5%8F%E8%A7%88%E5%99%A8",
                UrlUtils.normalizeInput("android 浏览器", SearchEngine.BING));
        assertEquals("https://www.baidu.com/s?wd=3.14", UrlUtils.normalizeInput("3.14", SearchEngine.BAIDU));
        assertEquals("https://duckduckgo.com/?q=hello%20world",
                UrlUtils.normalizeInput("hello world", SearchEngine.DUCKDUCKGO));
        assertEquals("https://www.google.com/search?q=cats",
                UrlUtils.normalizeInput("cats", SearchEngine.GOOGLE));
    }

    @Test
    public void neverReturnsDangerousOrUnsupportedSchemes() {
        String js = UrlUtils.normalizeInput("javascript:alert(1)", SearchEngine.BING);
        assertTrue(js.startsWith("https://www.bing.com/search?q="));
        assertFalse(js.contains("javascript:alert"));

        String file = UrlUtils.normalizeInput("file:///etc/passwd", SearchEngine.BING);
        assertTrue(file.startsWith("https://www.bing.com/search?q="));

        String ftp = UrlUtils.normalizeInput("ftp://example.com/file.zip", SearchEngine.BING);
        assertTrue(ftp.startsWith("https://www.bing.com/search?q="));

        String data = UrlUtils.normalizeInput("data:text/html,<h1>x</h1>", SearchEngine.BING);
        assertTrue(data.startsWith("https://www.bing.com/search?q="));
    }

    @Test
    public void blankInputReturnsNullAndHomeAliasesNormalize() {
        assertNull(UrlUtils.normalizeInput(null, SearchEngine.BING));
        assertNull(UrlUtils.normalizeInput("   ", SearchEngine.BING));
        assertEquals(UrlUtils.HOME, UrlUtils.normalizeInput("about:home", SearchEngine.BING));
        assertEquals(UrlUtils.HOME, UrlUtils.normalizeInput("qingzhou://home", SearchEngine.BING));
        assertEquals(UrlUtils.HOME, UrlUtils.normalizeInput("ABOUT:HOME", SearchEngine.BING));
    }

    @Test
    public void prettyUrlStripsSchemeWwwAndTrailingSlash() {
        assertEquals("example.com", UrlUtils.prettyUrl("https://www.example.com/"));
        assertEquals("example.com/a/b?x=1", UrlUtils.prettyUrl("https://example.com/a/b?x=1"));
        assertEquals("", UrlUtils.prettyUrl(UrlUtils.HOME));
        assertEquals("", UrlUtils.prettyUrl("about:blank"));
        assertEquals("", UrlUtils.prettyUrl(null));
    }

    @Test
    public void hostOfHandlesPortsUserInfoAndIpv6() {
        assertEquals("example.com", UrlUtils.hostOf("https://user:pass@example.com:8443/path"));
        assertEquals("example.com", UrlUtils.hostOf("https://example.com?x=1"));
        assertEquals("[::1]", UrlUtils.hostOf("http://[::1]:8080/"));
        assertEquals("", UrlUtils.hostOf(UrlUtils.HOME));
        assertEquals("", UrlUtils.hostOf("ftp://example.com"));
    }

    @Test
    public void webAndHomeUrlChecks() {
        assertTrue(UrlUtils.isWebUrl("http://example.com"));
        assertTrue(UrlUtils.isWebUrl("HTTPS://example.com"));
        assertFalse(UrlUtils.isWebUrl("javascript:alert(1)"));
        assertFalse(UrlUtils.isWebUrl(null));
        assertTrue(UrlUtils.isHomeUrl(null));
        assertTrue(UrlUtils.isHomeUrl("about:home"));
        assertTrue(UrlUtils.isHomeUrl("about:blank"));
        assertFalse(UrlUtils.isHomeUrl("https://example.com"));
        assertTrue(UrlUtils.isHttps("HTTPS://example.com"));
    }

    @Test
    public void sanitizeFileNameRemovesPathAndUnsafeCharacters() {
        assertEquals("download.bin", UrlUtils.sanitizeFileName(null));
        assertEquals("download.bin", UrlUtils.sanitizeFileName("   "));
        assertEquals("a_b_c.txt", UrlUtils.sanitizeFileName("a/b\\c.txt"));
        String cleaned = UrlUtils.sanitizeFileName("../../etc/passwd");
        assertFalse(cleaned.contains("/"));
        assertFalse(cleaned.startsWith("."));
        assertEquals(120, UrlUtils.sanitizeFileName(repeat("a", 200)).length());
        assertFalse(UrlUtils.sanitizeFileName("bad:name?.apk").contains("?"));
    }

    @Test
    public void desktopUserAgentLooksLikeDesktopChrome() {
        assertTrue(UrlUtils.DESKTOP_USER_AGENT.contains("X11; Linux x86_64"));
        assertFalse(UrlUtils.DESKTOP_USER_AGENT.contains("Android"));
        assertFalse(UrlUtils.DESKTOP_USER_AGENT.contains("Mobile"));
    }

    private static String repeat(String value, int count) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }
}
