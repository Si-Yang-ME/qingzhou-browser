// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRulesTest {

    @Test
    fun onlyHttpAndHttpsAllowed() {
        assertTrue(DownloadRules.isAllowedUrl("https://example.com/a.apk"))
        assertTrue(DownloadRules.isAllowedUrl("http://localhost:8080/file.zip"))
        assertFalse(DownloadRules.isAllowedUrl("file:///etc/passwd"))
        assertFalse(DownloadRules.isAllowedUrl("content://com.android.providers/a"))
        assertFalse(DownloadRules.isAllowedUrl("javascript:alert(1)"))
        assertFalse(DownloadRules.isAllowedUrl("ftp://example.com/x"))
        assertFalse(DownloadRules.isAllowedUrl(""))
    }

    @Test
    fun sanitizesPathTraversalAndIllegalChars() {
        assertEquals("report_2026.pdf", DownloadRules.sanitizeFileName("../../:report_2026.pdf"))
        assertEquals("download", DownloadRules.sanitizeFileName(".."))
        assertEquals("download", DownloadRules.sanitizeFileName("   "))
        assertTrue(DownloadRules.sanitizeFileName("a".repeat(500)).length <= 120)
    }

    @Test
    fun parsesContentDispositionVariants() {
        assertEquals("轻舟 v1.3.6.apk", DownloadRules.parseContentDisposition(
            "attachment; filename*=UTF-8''%E8%BD%BB%E8%88%9F%20v1.3.6.apk"
        ))
        assertEquals("notes.txt", DownloadRules.parseContentDisposition(
            "attachment; filename=\"notes.txt\""
        ))
        assertNull(DownloadRules.parseContentDisposition("inline"))
    }

    @Test
    fun guessesNameFromUrlAndMime() {
        assertEquals("archive.zip", DownloadRules.guessFileName(
            "https://example.com/files/archive.zip?token=1", null, "application/zip"
        ))
        assertTrue(DownloadRules.guessFileName("https://example.com/get", null, "application/pdf").endsWith(".pdf"))
    }

    @Test
    fun avoidsOverwritingExistingNames() {
        val existing = setOf("a.zip", "a (1).zip")
        assertEquals("a (2).zip", DownloadRules.uniqueFileName(existing, "a.zip"))
        assertEquals("a.zip", DownloadRules.uniqueFileName(setOf("b.zip"), "a.zip"))
    }

    @Test
    fun redirectsNeverDowngradeTlsOrEscapeAllowlist() {
        assertTrue(DownloadRules.isSafeRedirect("https://a.test/f.zip", "https://cdn.a.test/f.zip"))
        assertTrue(DownloadRules.isSafeRedirect("http://a.test/f.zip", "http://b.test/f.zip"))
        assertTrue(DownloadRules.isSafeRedirect("http://a.test/f.zip", "https://b.test/f.zip"))
        assertFalse(DownloadRules.isSafeRedirect("https://a.test/f.zip", "http://a.test/f.zip"))
        assertFalse(DownloadRules.isSafeRedirect("https://a.test/f.zip", "file:///etc/passwd"))
        assertFalse(DownloadRules.isSafeRedirect("https://a.test/f.zip", null))
    }

    @Test
    fun resumeRequiresMatchingRange() {
        assertTrue(DownloadRules.canResume(206, "bytes 100-999/1000", 100))
        assertFalse(DownloadRules.canResume(206, "bytes 50-999/1000", 100))
        assertFalse(DownloadRules.canResume(200, "bytes 100-999/1000", 100))
        assertFalse(DownloadRules.canResume(206, null, 100))
        assertFalse(DownloadRules.canResume(206, "bytes 0-999/1000", 0))
    }
}
