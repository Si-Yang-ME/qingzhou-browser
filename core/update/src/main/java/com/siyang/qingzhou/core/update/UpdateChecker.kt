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
import java.util.concurrent.CompletionService
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Checks GitHub Releases for a newer stable APK.
 * Version tags follow Linux kernel style: v<major>.<minor>[.<patch>], optionally -rcN.
 * Pre-releases and drafts are never offered as updates.
 *
 * 1.4.1: fast concurrent first-success-wins check across the site mirror, GitHub Releases API
 * and public Atom feed, with short bounded timeouts, a short-lived result cache and cancellation.
 */
object UpdateChecker {

    const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/Si-Yang-ME/qingzhou-browser/releases/latest"
    const val RELEASE_LIST_URL =
        "https://api.github.com/repos/Si-Yang-ME/qingzhou-browser/releases?per_page=10"
    const val ATOM_FEED_URL =
        "https://github.com/Si-Yang-ME/qingzhou-browser/releases.atom"
    const val MIRROR_LATEST_URL =
        "https://me.pkxrwe.cn/releases/latest.json"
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
        "release-assets.githubusercontent.com",
        "me.pkxrwe.cn"
    )

    private const val CONNECT_TIMEOUT_MS = 2500
    private const val READ_TIMEOUT_MS = 4500
    private const val MAX_RESPONSE_BYTES = 1024 * 1024
    private const val FAST_ATTEMPTS = 1
    private const val FAST_TOTAL_TIMEOUT_MS = 6000L
    private const val API_GRACE_MS = 250L
    private const val RESULT_CACHE_TTL_MS = 60_000L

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

    @Volatile
    private var cachedOutcome: FetchOutcome? = null
    @Volatile
    private var cachedAt = 0L
    @Volatile
    private var checkGeneration = 0

    fun interface Callback {
        /** Called on the main thread; info is null if no update or on network error. */
        fun onResult(info: UpdateInfo?, networkError: Boolean)
    }

    internal data class FetchOutcome(val info: UpdateInfo?, val networkError: Boolean)

    private enum class Source { MIRROR, API_LATEST, API_LIST, ATOM }

    private class NamedOutcome(val source: Source, val outcome: FetchOutcome)

    /** Cancels any in-flight check so its callback is ignored. */
    @JvmStatic
    fun cancelPendingChecks() {
        checkGeneration++
    }

    /** Clears the short-lived in-memory release cache. */
    @JvmStatic
    fun clearCache() {
        cachedOutcome = null
        cachedAt = 0L
    }

    private fun freshCache(): FetchOutcome? {
        val hit = cachedOutcome ?: return null
        return if (System.currentTimeMillis() - cachedAt < RESULT_CACHE_TTL_MS) hit else null
    }

    /** Blocking network call; returns null when offline, rate-limited or no stable APK exists. */
    @JvmStatic
    fun fetchLatestRelease(endpoint: String?): UpdateInfo? =
        fetch(endpoint ?: LATEST_RELEASE_URL, FAST_ATTEMPTS).info

    /** Blocking check across all endpoints, returning the first usable stable update offer. */
    @JvmStatic
    fun fetchLatestReleaseWithFallback(): UpdateInfo? = checkWithFallback().info

    /** Concurrent fast check; falls back to a bounded serial probe only when all paths fail. */
    internal fun checkWithFallback(): FetchOutcome {
        val generation = checkGeneration
        freshCache()?.let { return it }

        val pool: ExecutorService = Executors.newFixedThreadPool(4) { runnable ->
            Thread(runnable, "qingzhou-update-probe").apply { isDaemon = true }
        }
        val completion: CompletionService<NamedOutcome> = ExecutorCompletionService(pool)
        try {
            completion.submit { NamedOutcome(Source.MIRROR, probeMirror()) }
            completion.submit {
                NamedOutcome(Source.API_LATEST, fetch(LATEST_RELEASE_URL, FAST_ATTEMPTS))
            }
            completion.submit {
                NamedOutcome(Source.API_LIST, fetch(RELEASE_LIST_URL, FAST_ATTEMPTS) { json ->
                    val trimmed = json.trim()
                    if (trimmed.startsWith("[")) {
                        parseReleaseArray(json)
                    } else {
                        val root = JSONObject(json)
                        val releases = root.optJSONArray("releases")
                        if (releases != null) parseReleaseArray(releases)
                        else if (root.has("tag_name")) parseReleaseJson(json) else null
                    }
                })
            }
            completion.submit { NamedOutcome(Source.ATOM, probeAtom()) }

            val deadline = System.currentTimeMillis() + FAST_TOTAL_TIMEOUT_MS
            var atomResult: NamedOutcome? = null
            var failures = 0
            while (System.currentTimeMillis() < deadline) {
                val remaining = deadline - System.currentTimeMillis()
                val taken = try {
                    completion.poll(remaining.coerceAtLeast(1L), TimeUnit.MILLISECONDS)?.get()
                } catch (_: Exception) {
                    failures++
                    continue
                } ?: break
                if (generation != checkGeneration) return FetchOutcome(null, false)
                if (taken.outcome.info != null) {
                    if (taken.source == Source.ATOM) {
                        // Give the richer API/mirror metadata a brief chance to win.
                        atomResult = taken
                        val graceEnd = System.currentTimeMillis() + API_GRACE_MS
                        while (System.currentTimeMillis() < graceEnd) {
                            val extra = try {
                                completion.poll(
                                    (graceEnd - System.currentTimeMillis()).coerceAtLeast(1L),
                                    TimeUnit.MILLISECONDS
                                )?.get()
                            } catch (_: Exception) {
                                null
                            } ?: break
                            if (extra.outcome.info != null && extra.source != Source.ATOM) {
                                return remember(extra.outcome)
                            }
                        }
                        return remember(taken.outcome)
                    }
                    return remember(taken.outcome)
                }
                failures++
                if (failures == 4) break
            }
            atomResult?.let { return remember(it.outcome) }
            return FetchOutcome(null, failures >= 4)
        } finally {
            pool.shutdownNow()
        }
    }

    private fun remember(outcome: FetchOutcome): FetchOutcome {
        if (outcome.info != null) {
            cachedOutcome = outcome
            cachedAt = System.currentTimeMillis()
        }
        return outcome
    }

    private fun probeMirror(): FetchOutcome {
        val body = readUrl(MIRROR_LATEST_URL) ?: return FetchOutcome(null, true)
        return try {
            FetchOutcome(parseMirrorJson(body), false)
        } catch (_: Exception) {
            FetchOutcome(null, false)
        }
    }

    /** Parses the same-origin fast metadata mirror; APK URLs still have to be official GitHub assets. */
    @JvmStatic
    fun parseMirrorJson(json: String?): UpdateInfo? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JSONObject(json)
            val tag = root.optString("version", "")
            if (!isStableVersionTag(tag)) return null
            val apkUrl = root.optString("apk_url", "")
            if (!isTrustedAssetUrl(apkUrl)) return null
            val assetTag = apkUrl.substringAfter("/releases/download/").substringBefore('/')
            if (assetTag != tag) return null
            val shaUrl = root.optString("sha256_url", "")
            val expected = if (isTrustedSha256Url(shaUrl)) {
                UpdatePolicy.normalizeSha256(root.optString("sha256", ""))
            } else ""
            UpdateInfo(
                version = tag,
                title = root.optString("title", ""),
                notes = root.optString("notes", ""),
                apkUrl = apkUrl,
                publishedAt = root.optString("published_at", ""),
                sha256 = expected,
                sha256Url = if (expected.isNotEmpty()) shaUrl else ""
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun probeAtom(): FetchOutcome {
        val feed = readUrl(ATOM_FEED_URL) ?: return FetchOutcome(null, true)
        val tags = parseAtomFeed(feed)
        for (tag in tags) {
            val byTag = fetch(TAG_RELEASE_URL + tag, FAST_ATTEMPTS)
            if (byTag.info?.version == tag) return byTag
            // When the API is rate-limited, construct the public release asset URL directly
            // from the Atom tag and verify that the asset exists via HEAD.
            val shaUrl = buildAtomSha256Url(tag)
            val manifest = if (shaUrl != null && isTrustedSha256Url(shaUrl)) readUrl(shaUrl) else null
            val atomOffer = buildAtomOffer(tag, manifest)
            if (atomOffer != null && assetExists(atomOffer.apkUrl)) {
                return FetchOutcome(atomOffer, false)
            }
        }
        return FetchOutcome(null, true)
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
        attempts: Int,
        parser: (String) -> UpdateInfo? = { parseReleaseJson(it) }
    ): FetchOutcome {
        for (attempt in 0 until attempts) {
            val body = readUrl(endpoint)
            if (body == null) {
                if (attempt + 1 < attempts) Thread.sleep(UpdatePolicy.retryDelayMs(attempt))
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

    /**
     * Runs the network check on a background thread and delivers the result on the main thread.
     * [onChecking] is posted immediately so the UI can show feedback without waiting for the network.
     */
    @JvmStatic
    @JvmOverloads
    fun checkAsync(
        callback: Callback?,
        currentVersion: String = BuildConfig.VERSION_NAME,
        onChecking: (() -> Unit)? = null
    ) {
        val generation = checkGeneration
        val main = Handler(Looper.getMainLooper())
        main.post { onChecking?.invoke() }
        val cached = freshCache()
        if (cached != null) {
            val result = if (cached.info != null && isNewerVersion(currentVersion, cached.info.version))
                cached.info else null
            main.post { if (generation == checkGeneration) callback?.onResult(result, false) }
            return
        }
        Thread({
            val outcome = checkWithFallback()
            val result = if (outcome.info != null && isNewerVersion(currentVersion, outcome.info.version))
                outcome.info else null
            main.post { if (generation == checkGeneration) callback?.onResult(result, outcome.networkError) }
        }, "qingzhou-update-check").start()
    }
}
