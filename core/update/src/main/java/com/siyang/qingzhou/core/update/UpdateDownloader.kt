// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.content.Context
import android.content.pm.PackageManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * 1.3.2: self-contained HTTPS APK downloader with progress, resume, bounded retries,
 * atomic publish and integrity verification. Does not depend on DownloadManager.
 */
object UpdateDownloader {

    private const val BUFFER_SIZE = 8192
    private const val MAX_APK_BYTES = 100L * 1024 * 1024
    private const val MAX_ZIP_ENTRIES = 4096
    private const val MAX_ENTRY_BYTES = 100L * 1024 * 1024
    private const val MAX_INFLATED_BYTES = 200L * 1024 * 1024
    private const val MAX_MANIFEST_BYTES = 8192
    private const val MAX_ATTEMPTS = 3
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 12000
    private const val MANIFEST_CONNECT_TIMEOUT_MS = 3500
    private const val MANIFEST_READ_TIMEOUT_MS = 6000

    @Volatile
    private var cancelled = false

    fun interface ProgressListener {
        fun onProgress(downloaded: Long, total: Long)
    }

    class CancelledException : IOException("Update download cancelled")

    class IntegrityException(message: String) : IOException(message)

    fun cancel() {
        cancelled = true
    }

    fun resetCancel() {
        cancelled = false
    }

    fun updateDir(context: Context): File =
        File(context.filesDir, "updates").apply { if (!exists()) mkdirs() }

    fun cachedApk(context: Context, info: UpdateInfo): File =
        File(updateDir(context), info.cacheFileName())

    fun partialApk(context: Context, info: UpdateInfo): File =
        File(updateDir(context), info.partialFileName())

    /** Removes cache files belonging to versions other than the given one. */
    fun cleanupStale(context: Context, keepVersion: String?) {
        val dir = updateDir(context)
        val files = dir.listFiles() ?: return
        for (file in files) {
            if (!file.name.startsWith("qingzhou-browser-v")) continue
            if (keepVersion != null && file.name.startsWith("qingzhou-browser-$keepVersion")) continue
            runCatching { if (!file.delete()) file.setWritable(false) }
        }
    }

    /** Removes every cached update APK and partial file. */
    fun cleanupAll(context: Context) = cleanupStale(context, null)

    /** Returns the expected digest, or empty string when neither source supplies one. */
    fun resolveExpectedSha256(info: UpdateInfo): String {
        val releaseHash = UpdatePolicy.normalizeSha256(info.sha256)
        val manifestHash = if (UpdateChecker.isTrustedSha256Url(info.sha256Url)) {
            val text = readSmallText(info.sha256Url)
            UpdatePolicy.parseSha256Manifest(text, info.cacheFileName())
        } else ""
        // Conflicting digests must never block an update: fall back to ZIP CRC + same-signature
        // verification rather than leaving the user unable to install a genuine release.
        return UpdatePolicy.mergeExpectedSha256(releaseHash, manifestHash) ?: ""
    }

    /**
     * Downloads and verifies the APK, returning the ready-to-install file.
     * Throws [CancelledException] when cancelled, [IntegrityException] on any integrity failure.
     */
    @Throws(IOException::class)
    @JvmOverloads
    fun download(
        context: Context,
        info: UpdateInfo,
        listener: ProgressListener?,
        expectedDigest: String = ""
    ): File {
        // Do not reset `cancelled` here: a cancel issued before the thread starts must win.
        if (!UpdateChecker.isTrustedAssetUrl(info.apkUrl)) {
            throw IntegrityException("更新地址不受信任")
        }
        val expected = expectedDigest.ifEmpty { resolveExpectedSha256(info) }
        val apk = cachedApk(context, info)
        if (apk.isFile && verifyApkIntegrity(context, apk, expected)) return apk

        val dir = updateDir(context)
        if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建更新目录")
        val part = partialApk(context, info)
        var lastError: IOException = IOException("下载失败")

        for (attempt in 0 until MAX_ATTEMPTS) {
            val resumeFrom = if (part.isFile) part.length() else 0L
            try {
                transfer(info.apkUrl, part, resumeFrom, listener)
                if (expected.isNotEmpty()) {
                    val actual = sha256Of(part)
                    if (actual != expected) {
                        throw IntegrityException("安装包 SHA-256 校验不通过")
                    }
                }
                if (!verifyApkIntegrity(context, part, "")) {
                    throw IntegrityException("安装包完整性或签名校验不通过")
                }
                if (apk.exists() && !apk.delete()) {
                    throw IOException("无法替换旧安装包")
                }
                if (!part.renameTo(apk)) {
                    throw IOException("无法保存安装包")
                }
                listener?.onProgress(apk.length(), apk.length())
                return apk
            } catch (e: CancelledException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                if (e is IntegrityException) {
                    runCatching { if (part.exists() && !part.delete()) part.setWritable(false) }
                    throw e
                }
                if (attempt + 1 < MAX_ATTEMPTS) {
                    Thread.sleep(UpdatePolicy.retryDelayMs(attempt))
                }
            }
        }
        runCatching { if (part.exists() && !part.delete()) part.setWritable(false) }
        throw lastError
    }

    /** Verifies a cached APK against digest, ZIP CRC, package name and signing certificate. */
    fun verifyCached(context: Context, info: UpdateInfo, expectedSha256: String): Boolean {
        val apk = cachedApk(context, info)
        if (!apk.isFile) return false
        return verifyApkIntegrity(context, apk, expectedSha256)
    }

    /** Full integrity check: digest, ZIP entry CRC, package name and same-signing certificate. */
    fun verifyApkIntegrity(context: Context, apk: File, expectedSha256: String): Boolean {
        if (!apk.isFile || apk.length() <= 0L || apk.length() > MAX_APK_BYTES) return false
        if (expectedSha256.isNotEmpty() && sha256Of(apk) != expectedSha256) return false
        return try {
            ZipFile(apk).use { zip ->
                var hasManifest = false
                var entriesChecked = 0
                var inflated = 0L
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (++entriesChecked > MAX_ZIP_ENTRIES) return false
                    if (entry.name == "AndroidManifest.xml") hasManifest = true
                    if (entry.isDirectory) continue
                    if (entry.size > MAX_ENTRY_BYTES) return false
                    zip.getInputStream(entry).use { input ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            inflated += count
                            if (inflated > MAX_INFLATED_BYTES) return false
                        }
                    }
                }
                if (!hasManifest) return false
            }
            var flags = PackageManager.GET_SIGNATURES
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                flags = flags or PackageManager.GET_SIGNING_CERTIFICATES
            }
            val pkg = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
                ?: return false
            pkg.packageName == context.packageName &&
                ApkSignature.matchesInstalledApp(context, apk)
        } catch (_: Exception) {
            false
        }
    }

    /** Lower-case hex SHA-256 of a file, or empty string on error. */
    fun sha256Of(file: File): String {
        if (!file.isFile) return ""
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    digest.update(buffer, 0, count)
                }
            }
            val sb = StringBuilder(64)
            for (b in digest.digest()) {
                sb.append(Character.forDigit((b.toInt() shr 4) and 0xf, 16))
                sb.append(Character.forDigit(b.toInt() and 0xf, 16))
            }
            sb.toString()
        } catch (_: Exception) {
            ""
        }
    }

    private fun readSmallText(url: String): String {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = MANIFEST_CONNECT_TIMEOUT_MS
            connection.readTimeout = MANIFEST_READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "QingzhouBrowser/" + BuildConfig.VERSION_NAME)
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return ""
            if (!UpdateChecker.isTrustedRedirectHost(connection.url?.toString())) return ""
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStreamLimited(MAX_MANIFEST_BYTES)
                val buffer = ByteArray(1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    out.write(buffer, 0, count)
                }
                String(out.toByteArray(), Charsets.UTF_8)
            }
        } catch (_: Exception) {
            ""
        } finally {
            connection?.disconnect()
        }
    }

    private class ByteArrayOutputStreamLimited(private val limit: Int) {
        private val bytes = ByteArrayOutputStream()
        fun write(buffer: ByteArray, offset: Int, length: Int) {
            val allowed = (limit - bytes.size()).coerceAtLeast(0)
            if (allowed > 0) bytes.write(buffer, offset, minOf(length, allowed))
        }
        fun toByteArray(): ByteArray = bytes.toByteArray()
    }

    private fun transfer(
        url: String,
        target: File,
        resumeFrom: Long,
        listener: ProgressListener?
    ) {
        var connection: HttpURLConnection? = null
        try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "QingzhouBrowser/" + BuildConfig.VERSION_NAME)
            if (resumeFrom > 0L) connection.setRequestProperty("Range", "bytes=$resumeFrom-")
            val code = connection.responseCode
            if (!UpdateChecker.isTrustedRedirectHost(connection.url?.toString())) {
                throw IntegrityException("更新重定向目标不受信任")
            }
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                throw IOException("HTTP $code")
            }
            val append = code == HttpURLConnection.HTTP_PARTIAL && resumeFrom > 0L
            if (!append && target.exists() && !target.delete()) throw IOException("无法重置临时文件")
            val contentLength = connection.contentLengthLong
            val total = if (contentLength > 0L) {
                if (append) resumeFrom + contentLength else contentLength
            } else -1L
            var downloaded = if (append) resumeFrom else 0L
            listener?.onProgress(downloaded, total)

            FileOutputStream(target, append).use { out ->
                connection.inputStream.use { input: InputStream ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (true) {
                        if (cancelled) throw CancelledException()
                        val count = input.read(buffer)
                        if (count == -1) break
                        downloaded += count
                        if (downloaded > MAX_APK_BYTES) throw IOException("安装包大小超出限制")
                        out.write(buffer, 0, count)
                        listener?.onProgress(downloaded, total)
                    }
                    out.flush()
                }
            }
            if (downloaded <= 0L) throw IOException("下载内容为空")
        } finally {
            connection?.disconnect()
        }
    }
}
