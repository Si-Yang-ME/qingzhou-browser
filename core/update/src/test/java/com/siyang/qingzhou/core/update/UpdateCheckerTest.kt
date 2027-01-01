// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure version comparison and GitHub Releases JSON parsing (no Android runtime needed). */
class UpdateCheckerTest {

    @Test
    fun detectsNewerLinuxStyleVersions() {
        assertTrue(UpdateChecker.isNewerVersion("1.0.0", "v1.1"))
        assertTrue(UpdateChecker.isNewerVersion("1.0.0", "1.0.1"))
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "v1.2"))
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "v2.0"))
        assertTrue(UpdateChecker.isNewerVersion("1.0", "v1.0.1"))
        assertTrue(UpdateChecker.isNewerVersion("1.9.9", "v1.10"))
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "v2.0.1"))
        assertTrue(UpdateChecker.isNewerVersion("1.2.1", "v1.3.0"))
    }

    @Test
    fun rejectsEqualOlderAndUnparseableVersions() {
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "v1.1"))
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "v1.1.0"))
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "1.0.9"))
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "latest"))
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", null))
        assertFalse(UpdateChecker.isNewerVersion(null, "v1.2"))
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "v1.0-rc3"))
        assertFalse(UpdateChecker.isNewerVersion("1.3.0", "v1.2.1"))
    }

    @Test
    fun releaseCandidatesAreNeverOfferedAsStableUpdates() {
        assertFalse(UpdateChecker.isNewerVersion("1.0.0", "v1.1-rc1"))
        assertFalse(UpdateChecker.isNewerVersion("1.0.0", "v2.0-rc7"))
        assertTrue(UpdateChecker.isNewerVersion("1.0.0-rc1", "v1.0"))
    }

    @Test
    fun validatesAndFormatsVersionTags() {
        assertTrue(UpdateChecker.isVersionTag("v1.1"))
        assertTrue(UpdateChecker.isVersionTag("v1.1.2"))
        assertTrue(UpdateChecker.isVersionTag("1.1"))
        assertFalse(UpdateChecker.isVersionTag("v1"))
        assertFalse(UpdateChecker.isVersionTag("v1.1.2.3"))
        assertFalse(UpdateChecker.isVersionTag("v1.a"))
        assertEquals("1.1", UpdateChecker.displayVersion("v1.1"))
        assertEquals("1.1.2", UpdateChecker.displayVersion("v1.1.2"))
        assertEquals("1.0", UpdateChecker.displayVersion("v1.0.0"))
        assertEquals("unknown", UpdateChecker.displayVersion("unknown"))
    }

    @Test
    fun parsesStableReleaseWithApkAsset() {
        val json = "{" +
            "\"tag_name\":\"v1.1\"," +
            "\"name\":\"v1.1\"," +
            "\"body\":\"新增自动更新\"," +
            "\"published_at\":\"2026-12-29T12:00:00Z\"," +
            "\"draft\":false,\"prerelease\":false," +
            "\"assets\":[" +
            "{\"name\":\"qingzhou-browser-v1.1.apk.sha256\",\"browser_download_url\":\"$APK_URL.sha256\",\"content_type\":\"text/plain\"}," +
            "{\"name\":\"qingzhou-browser-v1.1.apk\",\"browser_download_url\":\"$APK_URL\",\"content_type\":\"application/vnd.android.package-archive\"}" +
            "]}"
        val info = UpdateChecker.parseReleaseJson(json)
        assertNotNull(info)
        assertEquals("v1.1", info!!.version)
        assertEquals("1.1", info.displayVersion())
        assertEquals("新增自动更新", info.notes)
        assertEquals(APK_URL, info.apkUrl)
    }

    @Test
    fun ignoresDraftPrereleaseAndMalformedResponses() {
        val base = "{\"tag_name\":\"v1.2\",\"assets\":[{\"name\":\"a.apk\",\"browser_download_url\":\"$APK_URL\"}]"
        assertNull(UpdateChecker.parseReleaseJson("$base,\"draft\":true}"))
        assertNull(UpdateChecker.parseReleaseJson("$base,\"prerelease\":true}"))
        assertNull(UpdateChecker.parseReleaseJson("{\"tag_name\":\"nightly\",\"assets\":[]}"))
        assertNull(UpdateChecker.parseReleaseJson("not json"))
        assertNull(UpdateChecker.parseReleaseJson(null))
        assertNull(UpdateChecker.parseReleaseJson("{}"))
    }

    @Test
    fun rejectsInsecureOrForeignApkUrls() {
        val json = "{\"tag_name\":\"v1.1\",\"assets\":[{\"name\":\"evil.apk\"," +
            "\"browser_download_url\":\"http://evil.example/evil.apk\"}]}"
        assertNull(UpdateChecker.parseReleaseJson(json))
        assertFalse(UpdateChecker.isTrustedAssetUrl("https://evil.example/qingzhou-browser-v1.1.apk"))
        assertFalse(UpdateChecker.isTrustedAssetUrl("https://github.com/Si-Yang-ME/other/releases/download/v1.1/a.apk"))
        assertTrue(UpdateChecker.isTrustedAssetUrl(APK_URL))
    }

    @Test
    fun rejectsPathTraversalQueryAndForeignAssetNames() {
        assertFalse(UpdateChecker.isTrustedAssetUrl("$APK_URL?token=abc"))
        assertFalse(UpdateChecker.isTrustedAssetUrl(
            "https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/v1.1/../../evil.apk"))
        assertFalse(UpdateChecker.isTrustedAssetUrl(
            "https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/v1.1/evil.apk"))
        assertTrue(UpdateChecker.isTrustedSha256Url("$APK_URL.sha256"))
        assertFalse(UpdateChecker.isTrustedSha256Url(APK_URL))
    }

    @Test
    fun redirectHostGuardRejectsPlaintextAndSpoofedHosts() {
        assertTrue(UpdateChecker.isTrustedRedirectHost("https://objects.githubusercontent.com/asset"))
        assertTrue(UpdateChecker.isTrustedRedirectHost("https://me.pkxrwe.cn/releases/latest.json"))
        assertFalse(UpdateChecker.isTrustedRedirectHost("http://github.com/Si-Yang-ME/qingzhou-browser"))
        assertFalse(UpdateChecker.isTrustedRedirectHost("https://github.com.evil.example/asset"))
        assertFalse(UpdateChecker.isTrustedRedirectHost("https://github.com@evil.example/asset"))
        assertFalse(UpdateChecker.isTrustedRedirectHost(null))
    }

    @Test
    fun extractsStableTagsFromAtomFeed() {
        val feed = "<feed><entry><title>v1.3.2</title></entry>" +
            "<entry><title>v1.4-rc1</title></entry>" +
            "<entry><title>v1.3.0</title></entry></feed>"
        assertEquals(listOf("v1.3.2", "v1.3.0"), UpdateChecker.parseAtomFeed(feed))
        assertEquals(emptyList<String>(), UpdateChecker.parseAtomFeed(null))
    }

    @Test
    fun picksNewestStableFromReleaseArray() {
        val json = "[" +
            "{\"tag_name\":\"v1.4-rc1\",\"assets\":[]}," +
            "{\"tag_name\":\"v1.3.2\",\"draft\":false,\"prerelease\":false,\"assets\":[" +
            "{\"name\":\"qingzhou-browser-v1.3.2.apk\",\"browser_download_url\":\"$APK_132_URL\"}" +
            "]}]"
        val info = UpdateChecker.parseReleaseArray(json)
        assertNotNull(info)
        assertEquals("v1.3.2", info!!.version)
    }

    @Test
    fun buildsTrustedAtomOfferWhenApiIsRateLimited() {
        val hash = "a".repeat(64)
        val manifest = "$hash  qingzhou-browser-v1.3.2.apk"
        val offer = UpdateChecker.buildAtomOffer("v1.3.2", manifest)
        assertNotNull(offer)
        assertEquals("v1.3.2", offer!!.version)
        assertEquals(APK_132_URL, offer.apkUrl)
        assertEquals(hash, offer.sha256)
        assertEquals("$APK_132_URL.sha256", offer.sha256Url)

        val withoutManifest = UpdateChecker.buildAtomOffer("v1.3.2", null)
        assertNotNull(withoutManifest)
        assertEquals("", withoutManifest!!.sha256)
        assertEquals("", withoutManifest.sha256Url)

        assertNull(UpdateChecker.buildAtomOffer("v1.4-rc1", manifest))
        assertNull(UpdateChecker.buildAtomOffer("nightly", manifest))
        assertFalse(UpdateChecker.assetExists("https://evil.example/qingzhou-browser-v1.3.2.apk"))
    }

    @Test
    fun parsesSameOriginMirrorWithTrustedGitHubAsset() {
        val hash = "b".repeat(64)
        val json = "{" +
            "\"version\":\"v1.4.0\"," +
            "\"title\":\"v1.4.0\"," +
            "\"notes\":\"统一胶囊界面\"," +
            "\"published_at\":\"2027-01-01T00:00:00Z\"," +
            "\"apk_url\":\"https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/v1.4.0/qingzhou-browser-v1.4.0.apk\"," +
            "\"sha256\":\"$hash\"," +
            "\"sha256_url\":\"https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/v1.4.0/qingzhou-browser-v1.4.0.apk.sha256\"" +
            "}"
        val info = UpdateChecker.parseMirrorJson(json)
        assertNotNull(info)
        assertEquals("v1.4.0", info!!.version)
        assertEquals(hash, info.sha256)
        assertEquals("统一胶囊界面", info.notes)
    }

    @Test
    fun rejectsMirrorOffersWithForeignOrMismatchedAssets() {
        assertNull(UpdateChecker.parseMirrorJson(
            "{\"version\":\"v1.4.0\",\"apk_url\":\"http://evil.example/a.apk\"}"))
        assertNull(UpdateChecker.parseMirrorJson(
            "{\"version\":\"v1.4.0\",\"apk_url\":\"$APK_URL\"}"))
        assertNull(UpdateChecker.parseMirrorJson(
            "{\"version\":\"v1.4-rc1\",\"apk_url\":\"$APK_132_URL\"}"))
        assertNull(UpdateChecker.parseMirrorJson("not json"))
    }

    @Test
    fun wrapDigestKeepsEveryCharacterAndAddsLineBreakPoints() {
        val wrapped = UpdatePolicy.wrapDigest("a".repeat(64))
        assertEquals(3, wrapped.count { it == '\u200B' })
        assertEquals(64, wrapped.filter { it != '\u200B' }.length)
        assertEquals("", UpdatePolicy.wrapDigest(""))
    }

    companion object {
        private const val APK_URL =
            "https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/v1.1/qingzhou-browser-v1.1.apk"
        private const val APK_132_URL =
            "https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/v1.3.2/qingzhou-browser-v1.3.2.apk"
    }
}
