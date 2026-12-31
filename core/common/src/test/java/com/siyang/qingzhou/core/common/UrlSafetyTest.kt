// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlSafetyTest {

    @Test
    fun externalSchemeWhitelistIsStrict() {
        assertTrue(UrlSafety.isAllowedExternalScheme("tel"))
        assertTrue(UrlSafety.isAllowedExternalScheme("MAILTO"))
        assertTrue(UrlSafety.isAllowedExternalScheme("sms"))
        assertTrue(UrlSafety.isAllowedExternalScheme("geo"))
        assertFalse(UrlSafety.isAllowedExternalScheme("intent"))
        assertFalse(UrlSafety.isAllowedExternalScheme("javascript"))
        assertFalse(UrlSafety.isAllowedExternalScheme("file"))
        assertFalse(UrlSafety.isAllowedExternalScheme("content"))
        assertFalse(UrlSafety.isAllowedExternalScheme(null))
    }

    @Test
    fun blocksKnownTrackerDomainsButNotInnocentHosts() {
        assertTrue(UrlSafety.isBlockedTracker("https://www.google-analytics.com/collect"))
        assertTrue(UrlSafety.isBlockedTracker("https://static.doubleclick.net/ad.js"))
        assertTrue(UrlSafety.isBlockedTracker("https://connect.facebook.net/en_US/sdk.js"))
        assertTrue(UrlSafety.isBlockedTracker("https://bat.bing.com/action"))
        assertFalse(UrlSafety.isBlockedTracker("https://www.bing.com/search?q=test"))
        assertFalse(UrlSafety.isBlockedTracker("https://github.com/si-yang-me"))
        assertFalse(UrlSafety.isBlockedTracker(null))
    }

    @Test
    fun upgradesPublicHttpUrlsOnly() {
        assertEquals("https://example.com/path?a=1", UrlSafety.upgradeToHttps("http://example.com/path?a=1"))
        assertEquals("http://localhost:8080/test", UrlSafety.upgradeToHttps("http://localhost:8080/test"))
        assertEquals("http://127.0.0.1:8000/", UrlSafety.upgradeToHttps("http://127.0.0.1:8000/"))
        assertEquals("http://192.168.1.5/admin", UrlSafety.upgradeToHttps("http://192.168.1.5/admin"))
        assertEquals("https://example.com", UrlSafety.upgradeToHttps("https://example.com"))
        assertNull(UrlSafety.upgradeToHttps(null))
    }

    @Test
    fun hostOfAndLocalHostDetection() {
        assertEquals("example.com", UrlSafety.hostOf("HTTPS://Example.COM:8443/a/b"))
        assertEquals("sub.example.org", UrlSafety.hostOf("https://user@sub.example.org/"))
        assertTrue(UrlSafety.isLocalHost("172.16.0.1"))
        assertTrue(UrlSafety.isLocalHost("10.0.0.1"))
        assertFalse(UrlSafety.isLocalHost("172.32.0.1"))
        assertFalse(UrlSafety.isLocalHost("example.com"))
    }

    @Test
    fun queryAndFragmentCannotBypassTrackerBlocking() {
        assertTrue(UrlSafety.isBlockedTracker("https://doubleclick.net?x=1"))
        assertTrue(UrlSafety.isBlockedTracker("https://google-analytics.com#collect"))
        assertEquals("doubleclick.net", UrlSafety.hostOf("https://doubleclick.net?x=1"))
    }

    @Test
    fun lookalikeDomainsAreNotTreatedAsLocalHost() {
        assertFalse(UrlSafety.isLocalHost("127.evil.com"))
        assertFalse(UrlSafety.isLocalHost("10.example.org"))
        assertFalse(UrlSafety.isLocalHost("192.168.evil.com"))
        assertEquals(
            "https://127.evil.com/path",
            UrlSafety.upgradeToHttps("http://127.evil.com/path")
        )
    }
}
