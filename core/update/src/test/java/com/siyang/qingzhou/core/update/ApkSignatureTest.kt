// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/** Verifies the pure-JVM parts of APK signature checking used by the in-app updater. */
class ApkSignatureTest {

    @Test
    fun sha256HexMatchesKnownDigest() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ApkSignature.sha256Hex("abc".toByteArray(StandardCharsets.UTF_8)))
        assertEquals("", ApkSignature.sha256Hex(null))
    }

    @Test
    fun rejectsMissingOrUnsignedFiles() {
        val missing = File(System.getProperty("java.io.tmpdir"), "qingzhou-nonexistent.apk")
        assertFalse(ApkSignature.verifyJarSignature(missing))
        assertTrue(ApkSignature.certificateFingerprints(missing).isEmpty())

        val dir = Files.createTempDirectory("qz-unsigned-test")
        val unsigned = dir.resolve("plain.apk").toFile()
        Files.write(unsigned.toPath(), "not a signed apk".toByteArray(StandardCharsets.UTF_8))
        assertFalse(ApkSignature.verifyJarSignature(unsigned))
        assertTrue(ApkSignature.certificateFingerprints(unsigned).isEmpty())
    }

    @Test
    fun extractsCertificateAndDetectsTampering() {
        val bin = System.getProperty("java.home") + File.separator + "bin" + File.separator
        val keytool = File(bin + "keytool")
        val jarsigner = File(bin + "jarsigner")
        val jarTool = File(bin + "jar")
        assumeTrue("JDK signing tools are required", keytool.isFile && jarsigner.isFile && jarTool.isFile)

        val dir: Path = Files.createTempDirectory("qz-signed-test")
        val keystore = dir.resolve("test.jks")
        val payload = dir.resolve("payload.txt")
        Files.write(payload, "hello-qingzhou-signature".toByteArray(StandardCharsets.UTF_8))
        val unsigned = dir.resolve("unsigned.apk")
        val signed = dir.resolve("signed.apk")

        run(keytool.path, "-genkeypair", "-alias", "si-yang-me", "-keyalg", "RSA",
            "-keysize", "2048", "-validity", "1", "-storepass", "changeit",
            "-keypass", "changeit", "-dname", "CN=test", "-keystore", keystore.toString())
        run(jarTool.path, "cf0", unsigned.toString(), "-C", dir.toString(), "payload.txt")
        run(jarsigner.path, "-keystore", keystore.toString(), "-storepass", "changeit",
            "-signedjar", signed.toString(), unsigned.toString(), "si-yang-me")

        val apk = signed.toFile()
        assertTrue(ApkSignature.verifyJarSignature(apk))
        val fingerprints = ApkSignature.certificateFingerprints(apk)
        assertEquals(1, fingerprints.size)
        assertTrue(fingerprints.first().matches(Regex("[0-9a-f]{64}")))

        val bytes = Files.readAllBytes(signed)
        val content = String(bytes, StandardCharsets.ISO_8859_1)
        val at = content.indexOf("hello-qingzhou")
        assertTrue(at > 0)
        bytes[at] = 'X'.code.toByte()
        Files.write(signed, bytes)
        assertFalse(ApkSignature.verifyJarSignature(apk))
    }

    private fun run(vararg command: String) {
        val proc = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = String(proc.inputStream.readAllBytes(), StandardCharsets.UTF_8)
        val code = proc.waitFor()
        assertEquals("Command failed: ${command[0]}\n$output", 0, code)
    }
}
