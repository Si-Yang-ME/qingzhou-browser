// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.util.LinkedHashSet
import java.util.Locale
import java.util.jar.JarEntry
import java.util.jar.JarFile

/**
 * Verifies that a downloaded APK is signed by the same certificate as the currently installed app.
 * Runtime verification uses PackageManager (supporting v1/v2/v3 APK signature schemes); the
 * JarFile helpers are pure-JVM utilities also covered by unit tests.
 */
object ApkSignature {

    /** True when the APK is signed (v1/v2/v3) by the same certificate as the running app. */
    @JvmStatic
    fun matchesInstalledApp(context: Context?, apk: File?): Boolean {
        if (context == null || apk == null || !apk.isFile) return false
        val installed = installedCertificates(context)
        if (installed.isEmpty()) return false
        return archiveCertificates(context, apk).any { it in installed }
    }

    /** Asks PackageManager to verify the APK's signature schemes and returns its certificates. */
    @JvmStatic
    fun archiveCertificates(context: Context?, apk: File?): Set<String> {
        if (context == null || apk == null || !apk.isFile) return emptySet()
        val result = LinkedHashSet<String>()
        try {
            val pm = context.packageManager
            var flags = PackageManager.GET_SIGNATURES
            if (Build.VERSION.SDK_INT >= 28) flags = flags or PackageManager.GET_SIGNING_CERTIFICATES
            val pkg = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: return emptySet()
            if (Build.VERSION.SDK_INT >= 28 && pkg.signingInfo != null) {
                for (signature in pkg.signingInfo!!.apkContentsSigners) {
                    result.add(sha256Hex(signature.toByteArray()))
                }
            } else if (pkg.signatures != null) {
                for (signature in pkg.signatures!!) {
                    result.add(sha256Hex(signature.toByteArray()))
                }
            }
        } catch (_: Exception) {
            return emptySet()
        }
        return result
    }

    /** Returns true when every entry in the APK passes JAR signature verification. */
    @JvmStatic
    fun verifyJarSignature(apk: File?): Boolean {
        if (apk == null || !apk.isFile) return false
        return try {
            JarFile(apk, true).use { jar ->
                var hasSignature = false
                val entries = jar.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val name = entry.name.uppercase(Locale.ROOT)
                    if (name.startsWith("META-INF/") && (name.endsWith(".SF") ||
                            name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC"))
                    ) {
                        hasSignature = true
                    }
                    jar.getInputStream(entry).use { input ->
                        val buffer = ByteArray(8192)
                        while (input.read(buffer) != -1) { /* consume to force digest verification */ }
                    }
                }
                hasSignature
            }
        } catch (_: Exception) {
            false
        }
    }

    /** Returns SHA-256 fingerprints (lower-case hex, no colons) of X.509 certs in META-INF signature blocks. */
    @JvmStatic
    fun certificateFingerprints(apk: File?): Set<String> {
        if (apk == null || !apk.isFile) return emptySet()
        val result = LinkedHashSet<String>()
        try {
            JarFile(apk, false).use { jar ->
                val entries = jar.entries()
                val factory = CertificateFactory.getInstance("X.509")
                while (entries.hasMoreElements()) {
                    val entry: JarEntry = entries.nextElement()
                    if (entry.isDirectory || !isSignatureBlock(entry.name)) continue
                    try {
                        jar.getInputStream(entry).use { input: InputStream ->
                            val certs: Collection<out Certificate> = factory.generateCertificates(input)
                            for (cert in certs) result.add(sha256Hex(cert.encoded))
                        }
                    } catch (_: Exception) {
                        // Skip malformed block; other signers may still be present.
                    }
                }
            }
        } catch (_: Exception) {
            return emptySet()
        }
        return result
    }

    /** SHA-256 of the current app's signing certificate(s). */
    @JvmStatic
    fun installedCertificates(context: Context?): Set<String> {
        if (context == null) return emptySet()
        val result = LinkedHashSet<String>()
        try {
            val pm = context.packageManager
            val signatures: Array<Signature>? = if (Build.VERSION.SDK_INT >= 28) {
                val pkg = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                pkg?.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)?.signatures
            }
            signatures?.forEach { result.add(sha256Hex(it.toByteArray())) }
        } catch (_: Exception) {
            return emptySet()
        }
        return result
    }

    /** Lower-case hex SHA-256 without separators. */
    @JvmStatic
    fun sha256Hex(data: ByteArray?): String {
        if (data == null) return ""
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(data)
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(Character.forDigit((b.toInt() shr 4) and 0xf, 16))
                sb.append(Character.forDigit(b.toInt() and 0xf, 16))
            }
            sb.toString()
        } catch (_: Exception) {
            ""
        }
    }

    private fun isSignatureBlock(name: String): Boolean {
        val upper = name.uppercase(Locale.ROOT)
        if (!upper.startsWith("META-INF/") || upper.indexOf('/', 9) >= 0) return false
        return upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC")
    }
}
