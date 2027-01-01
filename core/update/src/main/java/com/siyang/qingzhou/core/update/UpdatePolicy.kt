// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import java.util.Locale

/**
 * 1.3.2: pure, deterministic update state rules. Kept free of Android dependencies so
 * caching, integrity and retry decisions are unit tested on the JVM.
 */
object UpdatePolicy {

    enum class State {
        IDLE, DOWNLOADING, VERIFYING, READY, INSTALLING, FAILED;

        companion object {
            fun fromName(name: String?): State =
                entries.firstOrNull { it.name == name } ?: IDLE
        }
    }

    private val SHA256_HEX = Regex("^[0-9a-f]{64}$")
    private val APK_NAME = Regex(
        "^qingzhou-browser-v\\d+\\.\\d+(?:\\.\\d+)?(?:-rc\\d+)?\\.apk$",
        RegexOption.IGNORE_CASE
    )

    /** True when a hex string is a complete SHA-256 digest. */
    fun hasValidSha256(value: String?): Boolean =
        value != null && SHA256_HEX.matches(value.trim().lowercase(Locale.ROOT))

    /** Normalizes a digest or returns an empty string when malformed. */
    fun normalizeSha256(value: String?): String =
        if (hasValidSha256(value)) value!!.trim().lowercase(Locale.ROOT) else ""

    /**
     * Reconciles the digest embedded in release metadata with the digest from the .sha256 asset.
     * Returns empty string when both are absent, the shared digest when they agree, or null when
     * they conflict (so the caller discards both rather than trusting a mismatched hash).
     */
    fun mergeExpectedSha256(releaseHash: String?, manifestHash: String?): String? {
        val a = normalizeSha256(releaseHash)
        val b = normalizeSha256(manifestHash)
        if (a.isEmpty()) return b
        if (b.isEmpty()) return a
        return if (a == b) a else null
    }

    /** True when the named asset is a release APK produced by this project. */
    fun isReleaseApkName(name: String?): Boolean =
        name != null && APK_NAME.matches(name.trim())

    /** True when the named asset is the SHA-256 manifest for a release APK. */
    fun isReleaseSha256Name(name: String?): Boolean =
        name != null && name.trim().lowercase(Locale.ROOT).endsWith(".apk.sha256") &&
            isReleaseApkName(name.trim().dropLast(".sha256".length))

    /**
     * Parses a `.sha256` manifest line such as "<64 hex>  qingzhou-browser-v1.3.2.apk".
     * The optional file name, when present, must match the requested APK.
     */
    fun parseSha256Manifest(text: String?, apkFileName: String?): String {
        if (text.isNullOrBlank()) return ""
        val wanted = apkFileName?.trim()?.lowercase(Locale.ROOT).orEmpty()
        var found = ""
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parts = line.split(Regex("\\s+"), limit = 2)
            val hash = normalizeSha256(parts.getOrNull(0))
            if (hash.isEmpty()) continue
            val name = parts.getOrNull(1)?.trim()?.trim('*', '.', '/')?.lowercase(Locale.ROOT).orEmpty()
            if (wanted.isNotEmpty() && name.isNotEmpty() && name != wanted) continue
            if (found.isNotEmpty() && found != hash) return ""
            found = hash
        }
        return found
    }

    /** Parses the first standalone 64-hex digest line from a release note body, if present. */
    fun parseSha256FromNotes(notes: String?): String {
        if (notes.isNullOrBlank()) return ""
        for (line in notes.lineSequence()) {
            val hash = normalizeSha256(line.trim())
            if (hash.isNotEmpty()) return hash
        }
        return ""
    }

    /**
     * True when a locally cached APK can be reused without another download.
     * When a digest is declared it must match; when absent, a valid same-version digest is
     * still required because the caller additionally verifies ZIP CRC, package name and signature.
     */
    fun canReuseCached(
        cachedVersion: String?,
        targetVersion: String?,
        fileExists: Boolean,
        actualSha256: String?,
        expectedSha256: String?
    ): Boolean {
        if (!fileExists) return false
        if (cachedVersion.isNullOrEmpty() || cachedVersion != targetVersion) return false
        val actual = normalizeSha256(actualSha256)
        if (actual.isEmpty()) return false
        val expected = normalizeSha256(expectedSha256)
        return expected.isEmpty() || actual == expected
    }

    /** Inserts zero-width spaces so an unbroken digest wraps cleanly on narrow screens. */
    fun wrapDigest(value: String): String =
        value.chunked(16).joinToString("\u200B")

    /** Exponential backoff with a small jitter-free cap for transient HTTP/network failures. */
    fun retryDelayMs(attempt: Int): Long =
        (300L * (1L shl attempt.coerceIn(0, 10))).coerceAtMost(5000L)
}
