// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.3.2: deterministic cache, integrity and retry policy rules. */
class UpdatePolicyTest {

    private val hashA = "a".repeat(64)
    private val hashB = "b".repeat(64)
    private val apkName = "qingzhou-browser-v1.3.2.apk"

    @Test
    fun validatesSha256Digests() {
        assertTrue(UpdatePolicy.hasValidSha256(hashA))
        assertTrue(UpdatePolicy.hasValidSha256(hashA.uppercase()))
        assertFalse(UpdatePolicy.hasValidSha256("abc"))
        assertFalse(UpdatePolicy.hasValidSha256(null))
        assertEquals(hashA, UpdatePolicy.normalizeSha256(hashA.uppercase()))
        assertEquals("", UpdatePolicy.normalizeSha256("not-a-hash"))
    }

    @Test
    fun mergesDigestsAndDetectsConflicts() {
        assertEquals(hashA, UpdatePolicy.mergeExpectedSha256(hashA, hashA))
        assertEquals(hashA, UpdatePolicy.mergeExpectedSha256(hashA, ""))
        assertEquals(hashA, UpdatePolicy.mergeExpectedSha256("", hashA))
        assertEquals("", UpdatePolicy.mergeExpectedSha256("", null))
        assertNull(UpdatePolicy.mergeExpectedSha256(hashA, hashB))
    }

    @Test
    fun parsesSha256ManifestForMatchingApk() {
        val manifest = "$hashA  $apkName\n${"c".repeat(64)}  other.apk\n"
        assertEquals(hashA, UpdatePolicy.parseSha256Manifest(manifest, apkName))
        assertEquals("", UpdatePolicy.parseSha256Manifest(manifest, "qingzhou-browser-v9.9.apk"))
        assertEquals("", UpdatePolicy.parseSha256Manifest("$hashB  $apkName\n$hashA  $apkName", apkName))
        assertEquals("", UpdatePolicy.parseSha256Manifest("garbage", apkName))
    }

    @Test
    fun extractsSha256FromReleaseNotes() {
        val notes = "签名证书与校验值：\n$hashA\n"
        assertEquals(hashA, UpdatePolicy.parseSha256FromNotes(notes))
        assertEquals("", UpdatePolicy.parseSha256FromNotes("无校验值"))
    }

    @Test
    fun reusesOnlyVerifiedSameVersionCache() {
        assertTrue(UpdatePolicy.canReuseCached("v1.3.2", "v1.3.2", true, hashA, hashA))
        assertFalse(UpdatePolicy.canReuseCached("v1.3.0", "v1.3.2", true, hashA, hashA))
        assertFalse(UpdatePolicy.canReuseCached("v1.3.2", "v1.3.2", false, hashA, hashA))
        assertFalse(UpdatePolicy.canReuseCached("v1.3.2", "v1.3.2", true, hashA, hashB))
        assertTrue(UpdatePolicy.canReuseCached("v1.3.2", "v1.3.2", true, hashA, ""))
        assertFalse(UpdatePolicy.canReuseCached("v1.3.2", "v1.3.2", true, "", ""))
    }

    @Test
    fun recognizesOnlyProjectReleaseAssetNames() {
        assertTrue(UpdatePolicy.isReleaseApkName(apkName))
        assertTrue(UpdatePolicy.isReleaseApkName("qingzhou-browser-v1.3.2-rc1.apk"))
        assertFalse(UpdatePolicy.isReleaseApkName("evil.apk"))
        assertFalse(UpdatePolicy.isReleaseApkName("qingzhou-browser-v1.3.2.apk.sha256"))
        assertTrue(UpdatePolicy.isReleaseSha256Name("$apkName.sha256"))
        assertFalse(UpdatePolicy.isReleaseSha256Name("$apkName"))
    }

    @Test
    fun retryBackoffIsBoundedAndMonotonic() {
        assertTrue(UpdatePolicy.retryDelayMs(0) < UpdatePolicy.retryDelayMs(1))
        assertEquals(5000L, UpdatePolicy.retryDelayMs(10))
    }
}
