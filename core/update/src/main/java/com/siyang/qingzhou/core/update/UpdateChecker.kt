package com.siyang.qingzhou.core.update

import android.os.Handler
import android.os.Looper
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
 */
object UpdateChecker {

    const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/Si-Yang-ME/qingzhou-browser/releases/latest"
    const val EXPECTED_ASSET_PREFIX =
        "https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/"

    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 10000
    private const val MAX_RESPONSE_BYTES = 512 * 1024

    fun interface Callback {
        /** Called on the main thread; info is null if no update or on network error. */
        fun onResult(info: UpdateInfo?, networkError: Boolean)
    }

    /** Blocking network call; returns null when offline, rate-limited or no stable APK exists. */
    @JvmStatic
    fun fetchLatestRelease(endpoint: String?): UpdateInfo? = fetch(endpoint).info

    private data class FetchResult(val info: UpdateInfo?, val ok: Boolean)

    private fun fetch(endpoint: String?): FetchResult {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(endpoint ?: LATEST_RELEASE_URL)
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "QingzhouBrowser/" + BuildConfig.VERSION_NAME)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return FetchResult(null, false)
            FetchResult(parseReleaseJson(readBody(connection.inputStream)), true)
        } catch (_: Exception) {
            FetchResult(null, false)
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
            if (!isVersionTag(tag)) return null
            val apkUrl = findApkUrl(release.optJSONArray("assets")) ?: return null
            UpdateInfo(
                version = tag,
                title = release.optString("name", ""),
                notes = release.optString("body", ""),
                apkUrl = apkUrl,
                publishedAt = release.optString("published_at", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun findApkUrl(assets: JSONArray?): String? {
        if (assets == null) return null
        var fallback: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            val url = asset.optString("browser_download_url", "")
            if (!name.lowercase(Locale.ROOT).endsWith(".apk") ||
                !url.lowercase(Locale.ROOT).startsWith("https://")
            ) continue
            val mime = asset.optString("content_type", "")
            if (mime.equals("application/vnd.android.package-archive", ignoreCase = true)) return url
            if (fallback == null) fallback = url
        }
        return fallback
    }

    /** True only for HTTPS APK asset URLs belonging to this project's GitHub Releases. */
    @JvmStatic
    fun isTrustedAssetUrl(url: String?): Boolean =
        url != null && url.lowercase(Locale.ROOT).startsWith(EXPECTED_ASSET_PREFIX.lowercase(Locale.ROOT))

    /** Checks whether a tag is a clean Linux-style version tag (ignoring any -rc suffix). */
    @JvmStatic
    fun isVersionTag(tag: String?): Boolean = parseVersion(tag) != null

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

    /** Extracts major.minor[.patch] from a tag such as v1.1 or v1.1.2. */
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
            val fetched = fetch(LATEST_RELEASE_URL)
            var info = fetched.info
            if (info != null && !isNewerVersion(currentVersion, info.version)) info = null
            val result = info
            val failed = !fetched.ok
            main.post { callback?.onResult(result, failed) }
        }, "qingzhou-update-check").start()
    }
}
