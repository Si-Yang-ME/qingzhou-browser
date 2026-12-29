package com.siyang.qingzhou;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UrlSafetyTest {

    @Test
    public void externalSchemeWhitelistIsStrict() {
        assertTrue(UrlSafety.isAllowedExternalScheme("tel"));
        assertTrue(UrlSafety.isAllowedExternalScheme("MAILTO"));
        assertTrue(UrlSafety.isAllowedExternalScheme("sms"));
        assertTrue(UrlSafety.isAllowedExternalScheme("geo"));
        assertFalse(UrlSafety.isAllowedExternalScheme("intent"));
        assertFalse(UrlSafety.isAllowedExternalScheme("javascript"));
        assertFalse(UrlSafety.isAllowedExternalScheme("file"));
        assertFalse(UrlSafety.isAllowedExternalScheme("content"));
        assertFalse(UrlSafety.isAllowedExternalScheme(null));
    }

    @Test
    public void blocksKnownTrackerDomainsButNotInnocentHosts() {
        assertTrue(UrlSafety.isBlockedTracker("https://www.google-analytics.com/collect"));
        assertTrue(UrlSafety.isBlockedTracker("https://static.doubleclick.net/ad.js"));
        assertTrue(UrlSafety.isBlockedTracker("https://connect.facebook.net/en_US/sdk.js"));
        assertTrue(UrlSafety.isBlockedTracker("https://bat.bing.com/action"));
        assertFalse(UrlSafety.isBlockedTracker("https://www.bing.com/search?q=test"));
        assertFalse(UrlSafety.isBlockedTracker("https://github.com/si-yang-me"));
        assertFalse(UrlSafety.isBlockedTracker(null));
    }

    @Test
    public void upgradesPublicHttpUrlsOnly() {
        assertEquals("https://example.com/path?a=1",
                UrlSafety.upgradeToHttps("http://example.com/path?a=1"));
        assertEquals("http://localhost:8080/test",
                UrlSafety.upgradeToHttps("http://localhost:8080/test"));
        assertEquals("http://127.0.0.1:8000/",
                UrlSafety.upgradeToHttps("http://127.0.0.1:8000/"));
        assertEquals("http://192.168.1.5/admin",
                UrlSafety.upgradeToHttps("http://192.168.1.5/admin"));
        assertEquals("https://example.com",
                UrlSafety.upgradeToHttps("https://example.com"));
        assertEquals(null, UrlSafety.upgradeToHttps(null));
    }

    @Test
    public void hostOfAndLocalHostDetection() {
        assertEquals("example.com", UrlSafety.hostOf("HTTPS://Example.COM:8443/a/b"));
        assertEquals("sub.example.org", UrlSafety.hostOf("https://user@sub.example.org/"));
        assertTrue(UrlSafety.isLocalHost("172.16.0.1"));
        assertTrue(UrlSafety.isLocalHost("10.0.0.1"));
        assertFalse(UrlSafety.isLocalHost("172.32.0.1"));
        assertFalse(UrlSafety.isLocalHost("example.com"));
    }
}
