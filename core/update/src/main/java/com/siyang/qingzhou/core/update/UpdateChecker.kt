// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.os.Handler
import android.os.Looper
import com.siyang.qingzhou.core.common.UrlSafety
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Checks GitHub Releases for a newer stable APK.
 * Version tags follow Linux kernel style: v<major>.<minor>[.<patch>], optionally -rcN.
 * Pre-releases and drafts are never offered as updates.
 *
 * 1.3.2: multiple independent read paths (latest API, release list API, public Atom feed)
 * with bounded retries so API rate limits or transient failures do not block updates.
 */
object UpdateChecker {

    const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/Si-Yang-ME/qingzhou-browser/releases/latest"
    const val RELEASE_LIST_URL =
        "https://api.github.com/repos/Si-Yang-ME/qingzhou-browser/releases?per_page=10"
    const val ATOM_FEED_URL =
        "https://github.com/Si-Yang-ME/qingzhou-browser/releases.atom"
    const val EXPECTED_ASSET_PREFIX =
        "https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/"
    private const val TAG_RELEASE_URL =
        "https://api.github.com/repos/Si-Yang-ME/qingzhou-browser/releases/tags/"

    /** GitHub API, release pages and their official asset CDN hosts (after redirects). */
    private val TRUSTED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 12000
    private const val MAX_RESPONSE_BYTES = 1024 * 1024
    private const val MAX_ATTEMPTS = 2

    private val TRUSTED_ASSET = Regex(
        "^https://github\\.com/Si-Yang-ME/qingzhou-browser/releases/download/" +
            "[^/?#]+/qingzhou-browser-v\\d+\\.\\d+(?:\\.\\d+)?(?:-rc\\d+)?\\.apk$",
        RegexOption.IGNORE_CASE
    )
    private val TRUSTED_SHA256_ASSET = Regex(
        "^https://github\\.com/Si-Yang-ME/qingzhou-browser/releases/download/" +
            "[^/?#]+/qingzhou-browser-v\\d+\\.\\d+(?:\\.\\d+)?(?:-rc\\d+)?\\.apk\\.sha256$",
        RegexOption.IGNORE_CASE
    )

    fun interface Callback {
        /** Called on the main thread; info is null if no update or on network error. */
        fun onResult(info: UpdateInfo?, networkError: Boolean)
    }

    /** Blocking network call; returns null when offline, rate-limited or no stable APK exists. */
    @JvmStatic
    fun fetchLatestRelease(endpoint: String?): UpdateInfo? =
        fetch(endpoint ?: LATEST_RELEASE_URL).info

    /** Blocking check across all endpoints, returning the first usable stable update offer. */
    @JvmStatic
    fun fetchLatestReleaseWithFallback(): UpdateInfo? = checkWithFallback().info

    internal data class FetchOutcome(val info: UpdateInfo?, val networkError: Boolean)

    /** Checks every endpoint and reports whether the failure was transport/HTTP related. */
    internal fun checkWithFallback(): FetchOutcome {
        var transportFailures = 0
        var endpoints = 0

        val direct = fetch(LATEST_RELEASE_URL)
        endpoints++
        if (direct.info != null) return FetchOutcome(direct.info, false)
        if (direct.networkError) transportFailures++

        val listed = fetch(RELEASE_LIST_URL) { json ->
            val trimmed = json.trim()
            if (trimmed.startsWith("[")) {
                parseReleaseArray(json)
            } else {
                val root = JSONObject(json)
                val releases = root.optJSONArray("releases")
                if (releases != null) parseReleaseArray(releases)
                else if (root.has("tag_name")) parseReleaseJson(json) else null
            }
        }
        endpoints++
        if (listed.info != null) return FetchOutcome(listed.info, false)
        if (listed.networkError) transportFailures++

        // The public Atom feed is served from github.com and is not subject to the API rate limit.
        val feed = readUrl(ATOM_FEED_URL)
        endpoints++
        if (feed == null) transportFailures++ else {
            for (tag in parseAtomFeed(feed)) {
                val byTag = fetch(TAG_RELEASE_URL + tag)
                if (byTag.info?.version == tag) return byTag
                if (byTag.networkError) transportFailures++
                // When the API is rate-limited, construct the public release asset URL directly
                // from the Atom tag and verify that the asset exists via HEAD.
                val shaUrl = buildAtomSha256Url(tag)
                val manifest = if (shaUrl != null && isTrustedSha256Url(shaUrl)) readUrl(shaUrl) else null
                val atomOffer = buildAtomOffer(tag, manifest)
                if (atomOffer != null && assetExists(atomOffer.apkUrl)) {
                    return FetchOutcome(atomOffer, false)
                }
            }
        }
        return FetchOutcome(null, transportFailures >= endpoints)
    }

    /** Builds a trusted public release APK offer from an Atom tag, with an optional manifest. */
    internal fun buildAtomOffer(tag: String, sha256Manifest: String? = null): UpdateInfo? {
        if (!isStableVersionTag(tag)) return null
        val apkName = "qingzhou-browser-$tag.apk"
        if (!UpdatePolicy.isReleaseApkName(apkName)) return null
        val apkUrl = "$EXPECTED_ASSET_PREFIX$tag/$apkName"
        if (!isTrustedAssetUrl(apkUrl)) return null
        val shaUrl = "$apkUrl.sha256"
        val expected = if (isTrustedSha256Url(shaUrl)) {
            UpdatePolicy.parseSha256Manifest(sha256Manifest, apkName)
        } else ""
        return UpdateInfo(
            version = tag,
            apkUrl = apkUrl,
            sha256 = expected,
            sha256Url = if (expected.isNotEmpty()) shaUrl else ""
        )
    }

    internal fun buildAtomSha256Url(tag: String): String? =
        buildAtomOffer(tag)?.apkUrl?.let { "$it.sha256" }

    private fun fetch(
        endpoint: String,
        parser: (String) -> UpdateInfo? = { parseReleaseJson(it) }
    ): FetchOutcome {
        for (attempt in 0 until MAX_ATTEMPTS) {
            val body = readUrl(endpoint)
            if (body == null) {
                if (attempt + 1 < MAX_ATTEMPTS) Thread.sleep(UpdatePolicy.retryDelayMs(attempt))
                continue
            }
            return try {
                FetchOutcome(parser(body), false)
            } catch (_: Exception) {
                FetchOutcome(null, false)
            }
        }
        return FetchOutcome(null, true)
    }

    internal fun readUrl(endpoint: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(endpoint)
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/vnd.github+json, application/atom+xml")
            connection.setRequestProperty("User-Agent", "QingzhouBrowser/" + BuildConfig.VERSION_NAME)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            if (!isTrustedRedirectHost(connection.url?.toString())) return null
            readBody(connection.inputStream)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** Confirms a trusted public release asset exists without downloading it. */
    internal fun assetExists(url: String): Boolean {
        if (!isTrustedAssetUrl(url)) return false
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "HEAD"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "QingzhouBrowser/" + BuildConfig.VERSION_NAME)
            connection.responseCode == HttpURLConnection.HTTP_OK &&
                isTrustedRedirectHost(connection.url?.toString())
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBody(stream: java.io.InputStream): String {
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val count = input.read(buffer)
                if (count == -1) break
                if (out.size() + count > MAX_RESPONSE_BYTES) break
                out.write(buffer, 0, count)
            }
            return String(out.toByteArray(), StandardCharsets.UTF_8)
        }
    }

    /** Parses a GitHub Releases JSON object into an APK offer, or null when unsuitable. */
    @JvmStatic
    fun parseReleaseJson(json: String?): UpdateInfo? {
        if (json == null || json.trim().isEmpty()) return null
        return try {
            val release = JSONObject(json)
            if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) return null
            val tag = release.optString("tag_name", "")
            if (!isStableVersionTag(tag)) return null
            val assets = release.optJSONArray("assets") ?: return null
            val apkUrl = findTrustedAsset(assets, sha256 = false) ?: return null
            val assetTag = apkUrl.substringAfter("/releases/download/").substringBefore('/')
            if (assetTag != tag) return null
            val sha256Url = findTrustedAsset(assets, sha256 = true).orEmpty()
            val releaseHash = UpdatePolicy.parseSha256FromNotes(release.optString("body", ""))
            UpdateInfo(
                version = tag,
                title = release.optString("name", ""),
                notes = release.optString("body", ""),
                apkUrl = apkUrl,
                publishedAt = release.optString("published_at", ""),
                sha256 = releaseHash,
                sha256Url = sha256Url
            )
        } catch (_: Exception) {
            null
        }
    }

    /** Picks the first suitable stable release from a releases array. */
    @JvmStatic
    fun parseReleaseArray(json: String?): UpdateInfo? {
        if (json.isNullOrBlank()) return null
        return try {
            parseReleaseArray(JSONArray(json))
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseReleaseArray(assets: JSONArray?): UpdateInfo? {
        if (assets == null) return null
        for (i in 0 until assets.length()) {
            val item = assets.optJSONObject(i) ?: continue
            val offer = parseReleaseJson(item.toString()) ?: continue
            if (isStableVersionTag(offer.version)) return offer
        }
        return null
    }

    private fun findTrustedAsset(assets: JSONArray?, sha256: Boolean): String? {
        if (assets == null) return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            val url = asset.optString("browser_download_url", "")
            val matches = if (sha256) UpdatePolicy.isReleaseSha256Name(name)
            else UpdatePolicy.isReleaseApkName(name)
            if (!matches) continue
            if (sha256 && isTrustedSha256Url(url)) return url
            if (!sha256 && isTrustedAssetUrl(url)) return url
        }
        return null
    }

    /** True only for HTTPS APK asset URLs of this project's GitHub Releases. */
    @JvmStatic
    fun isTrustedAssetUrl(url: String?): Boolean =
        url != null && TRUSTED_ASSET.matches(url)

    /** True only for HTTPS SHA-256 manifest asset URLs of this project's GitHub Releases. */
    @JvmStatic
    fun isTrustedSha256Url(url: String?): Boolean =
        url != null && TRUSTED_SHA256_ASSET.matches(url)

    /** Guards against redirects leaving GitHub's official hosts. */
    @JvmStatic
    fun isTrustedRedirectHost(url: String?): Boolean {
        val host = UrlSafety.hostOf(url) ?: return false
        return url!!.lowercase(Locale.ROOT).startsWith("https://") && host in TRUSTED_HOSTS
    }

    /** Extracts stable version tags from a GitHub Releases Atom feed. */
    @JvmStatic
    fun parseAtomFeed(xml: String?): List<String> {
        if (xml.isNullOrBlank()) return emptyList()
        val tags = mutableListOf<String>()
        var cursor = 0
        while (true) {
            val entryStart = xml.indexOf("<entry>", cursor, ignoreCase = true)
            if (entryStart < 0) break
            val entryEnd = xml.indexOf("</entry>", entryStart, ignoreCase = true)
            if (entryEnd < 0) break
            val entry = xml.substring(entryStart, entryEnd)
            val titleStart = entry.indexOf("<title>", ignoreCase = true)
            if (titleStart >= 0) {
                val titleEnd = entry.indexOf("</title>", titleStart + 7, ignoreCase = true)
                if (titleEnd > titleStart) {
                    val tag = entry.substring(titleStart + 7, titleEnd).trim()
                    if (isStableVersionTag(tag) && tag !in tags) tags.add(tag)
                }
            }
            cursor = entryEnd + 8
        }
        return tags
    }

    /** True only for a clean Linux-style stable version tag (ignoring any -rc suffix). */
    @JvmStatic
    fun isVersionTag(tag: String?): Boolean = parseVersion(tag) != null

    private fun isStableVersionTag(tag: String?): Boolean =
        tag != null && !tag.contains("-") && isVersionTag(tag)

    /** True only when candidate is a strictly newer stable version than current. */
    @JvmStatic
    fun isNewerVersion(current: String?, candidate: String?): Boolean {
        if (candidate != null && candidate.contains("-")) return false
        val a = parseVersion(current) ?: return false
        val b = parseVersion(candidate) ?: return false
        for (i in 0..2) {
            if (b[i] != a[i]) return b[i] > a[i]
        }
        return current != null && current.contains("-")
    }

    /** Extracts major.minor[.patch] from a tag such as v1.1 or v1.3.2. */
    @JvmStatic
    fun displayVersion(tag: String?): String {
        val parts = parseVersion(tag) ?: return tag.orEmpty()
        return if (parts[2] == 0) "${parts[0]}.${parts[1]}" else "${parts[0]}.${parts[1]}.${parts[2]}"
    }

    /** Returns {major, minor, patch} or null for malformed tags. */
    private fun parseVersion(tag: String?): IntArray? {
        if (tag == null) return null
        var value = tag.trim().lowercase(Locale.ROOT)
        if (value.startsWith("v")) value = value.substring(1)
        val dash = value.indexOf('-')
        if (dash >= 0) value = value.substring(0, dash)
        val parts = value.split(Regex("\\."), limit = 0)
        if (parts.size !in 2..3) return null
        val numbers = IntArray(3)
        for (i in parts.indices) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 6) return null
            if (part.any { it !in '0'..'9' }) return null
            numbers[i] = part.toIntOrNull() ?: return null
        }
        return numbers
    }

    /** Runs the network check on a background thread and delivers the result on the main thread. */
    @JvmStatic
    @JvmOverloads
    fun checkAsync(
        callback: Callback?,
        currentVersion: String = BuildConfig.VERSION_NAME
    ) {
        val main = Handler(Looper.getMainLooper())
        Thread({
            val outcome = checkWithFallback()
            val result = if (outcome.info != null && isNewerVersion(currentVersion, outcome.info.version))
                outcome.info else null
            main.post { callback?.onResult(result, outcome.networkError) }
        }, "qingzhou-update-check").start()
    }
}
