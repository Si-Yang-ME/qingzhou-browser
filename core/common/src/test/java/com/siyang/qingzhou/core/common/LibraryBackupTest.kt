// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import com.siyang.qingzhou.core.common.model.Bookmark
import com.siyang.qingzhou.core.common.model.HistoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.3.0: library JSON backup round-trip and safety checks. */
class LibraryBackupTest {

    @Test
    fun roundTripsBookmarksHistoryAndReadingList() {
        val bookmarks = listOf(
            Bookmark(1, "示例", "https://example.com/a", 100L),
            Bookmark(2, "", "http://localhost:8080", 200L)
        )
        val history = listOf(HistoryItem(3, "历史", "https://example.com/b", 300L, 4))
        val reading = listOf(Bookmark(4, "稍后读", "https://example.com/c", 400L))
        val json = LibraryBackup.exportJson(bookmarks, history, reading, 1234L)
        val payload = LibraryBackup.parseJson(json)!!
        assertEquals(2, payload.bookmarks.size)
        assertEquals("localhost", payload.bookmarks[1].title)
        assertEquals(1, payload.history.size)
        assertEquals(4, payload.history[0].visitCount)
        assertEquals(1, payload.readingList.size)
    }

    @Test
    fun rejectsForeignOrMalformedBackups() {
        assertNull(LibraryBackup.parseJson(null))
        assertNull(LibraryBackup.parseJson(""))
        assertNull(LibraryBackup.parseJson("{}"))
        assertNull(LibraryBackup.parseJson("{\"format\":\"other\",\"version\":1}"))
        assertNull(LibraryBackup.parseJson("{\"format\":\"qingzhou-library\",\"version\":99}"))
        assertNull(LibraryBackup.parseJson("{not-json"))
    }

    @Test
    fun dropsUnsafeUrlsAndDeduplicates() {
        val json = """{"format":"qingzhou-library","version":1,
            "bookmarks":[{"title":"x","url":"javascript:alert(1)"},
                         {"title":"a","url":"https://example.com"},
                         {"title":"b","url":"https://example.com"}],
            "history":[],"reading_list":[]}"""
        val payload = LibraryBackup.parseJson(json)!!
        assertEquals(1, payload.bookmarks.size)
        assertEquals("https://example.com", payload.bookmarks[0].url)
        assertTrue(LibraryBackup.exportJson(
            listOf(Bookmark(1, "bad", "file:///etc/passwd", 0L)), emptyList(), emptyList()
        ).contains("\"bookmarks\":[]"))
    }
}
