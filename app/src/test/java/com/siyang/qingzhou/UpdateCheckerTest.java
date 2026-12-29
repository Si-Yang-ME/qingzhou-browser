package com.siyang.qingzhou;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Pure version comparison and GitHub Releases JSON parsing (no Android runtime needed). */
public class UpdateCheckerTest {

    private static final String APK_URL =
            "https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/v1.1/qingzhou-browser-v1.1.apk";

    @Test
    public void detectsNewerLinuxStyleVersions() {
        assertTrue(UpdateChecker.isNewerVersion("1.0.0", "v1.1"));
        assertTrue(UpdateChecker.isNewerVersion("1.0.0", "1.0.1"));
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "v1.2"));
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "v2.0"));
        assertTrue(UpdateChecker.isNewerVersion("1.0", "v1.0.1"));
        assertTrue(UpdateChecker.isNewerVersion("1.9.9", "v1.10"));
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "v2.0.1"));
    }

    @Test
    public void rejectsEqualOlderAndUnparseableVersions() {
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "v1.1"));
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "v1.1.0"));
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "1.0.9"));
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "latest"));
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", null));
        assertFalse(UpdateChecker.isNewerVersion(null, "v1.2"));
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "v1.0-rc3"));
    }

    @Test
    public void releaseCandidatesAreNeverOfferedAsStableUpdates() {
        assertFalse(UpdateChecker.isNewerVersion("1.0.0", "v1.1-rc1"));
        assertFalse(UpdateChecker.isNewerVersion("1.0.0", "v2.0-rc7"));
        assertTrue(UpdateChecker.isNewerVersion("1.0.0-rc1", "v1.0"));
    }

    @Test
    public void validatesAndFormatsVersionTags() {
        assertTrue(UpdateChecker.isVersionTag("v1.1"));
        assertTrue(UpdateChecker.isVersionTag("v1.1.2"));
        assertTrue(UpdateChecker.isVersionTag("1.1"));
        assertFalse(UpdateChecker.isVersionTag("v1"));
        assertFalse(UpdateChecker.isVersionTag("v1.1.2.3"));
        assertFalse(UpdateChecker.isVersionTag("v1.a"));
        assertEquals("1.1", UpdateChecker.displayVersion("v1.1"));
        assertEquals("1.1.2", UpdateChecker.displayVersion("v1.1.2"));
        assertEquals("1.0", UpdateChecker.displayVersion("v1.0.0"));
        assertEquals("unknown", UpdateChecker.displayVersion("unknown"));
    }

    @Test
    public void parsesStableReleaseWithApkAsset() {
        String json = "{"
                + "\"tag_name\":\"v1.1\","
                + "\"name\":\"v1.1\","
                + "\"body\":\"新增自动更新\","
                + "\"published_at\":\"2026-12-29T12:00:00Z\","
                + "\"draft\":false,\"prerelease\":false,"
                + "\"assets\":["
                + "{\"name\":\"qingzhou-browser-v1.1.apk.sha256\",\"browser_download_url\":\"" + APK_URL + ".sha256\",\"content_type\":\"text/plain\"},"
                + "{\"name\":\"qingzhou-browser-v1.1.apk\",\"browser_download_url\":\"" + APK_URL + "\",\"content_type\":\"application/vnd.android.package-archive\"}"
                + "]}";
        UpdateInfo info = UpdateChecker.parseReleaseJson(json);
        assertNotNull(info);
        assertEquals("v1.1", info.version);
        assertEquals("1.1", info.displayVersion());
        assertEquals("新增自动更新", info.notes);
        assertEquals(APK_URL, info.apkUrl);
    }

    @Test
    public void ignoresDraftPrereleaseAndMalformedResponses() {
        String base = "{\"tag_name\":\"v1.2\",\"assets\":[{\"name\":\"a.apk\",\"browser_download_url\":\""
                + APK_URL + "\"}]";
        assertNull(UpdateChecker.parseReleaseJson(base + ",\"draft\":true}"));
        assertNull(UpdateChecker.parseReleaseJson(base + ",\"prerelease\":true}"));
        assertNull(UpdateChecker.parseReleaseJson("{\"tag_name\":\"nightly\",\"assets\":[]}"));
        assertNull(UpdateChecker.parseReleaseJson("not json"));
        assertNull(UpdateChecker.parseReleaseJson(null));
        assertNull(UpdateChecker.parseReleaseJson("{}"));
    }

    @Test
    public void rejectsInsecureOrForeignApkUrls() {
        String json = "{\"tag_name\":\"v1.1\",\"assets\":[{\"name\":\"evil.apk\","
                + "\"browser_download_url\":\"http://evil.example/evil.apk\"}]}";
        assertNull(UpdateChecker.parseReleaseJson(json));
        assertFalse(UpdateChecker.isTrustedAssetUrl("https://evil.example/qingzhou-browser-v1.1.apk"));
        assertFalse(UpdateChecker.isTrustedAssetUrl("https://github.com/Si-Yang-ME/other/releases/download/v1.1/a.apk"));
        assertTrue(UpdateChecker.isTrustedAssetUrl(APK_URL));
    }
}
