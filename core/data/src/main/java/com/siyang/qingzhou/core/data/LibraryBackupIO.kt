// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.data

import android.content.Context
import android.net.Uri
import com.siyang.qingzhou.core.common.LibraryBackup
import java.io.ByteArrayOutputStream
import java.io.IOException

/** 1.3.0: storage I/O for exporting/importing the local library as JSON. */
object LibraryBackupIO {

    private const val MAX_BACKUP_BYTES = 4 * 1024 * 1024

    /** Writes bookmarks, history and reading list to a user-selected document URI. */
    fun exportToUri(context: Context, db: BrowserDatabase, uri: Uri): Int {
        val bookmarks = db.getBookmarks()
        val history = db.getHistory()
        val reading = db.getReadingItems()
        val json = LibraryBackup.exportJson(bookmarks, history, reading)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
        } ?: throw IOException("Unable to open output stream")
        return bookmarks.size + history.size + reading.size
    }

    /** Validates and replaces local library rows from a user-selected document URI. */
    fun importFromUri(context: Context, db: BrowserDatabase, uri: Uri): Int? {
        val json = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count == -1) break
                total += count
                if (total > MAX_BACKUP_BYTES) throw IOException("Backup file too large")
                out.write(buffer, 0, count)
            }
            out.toString("UTF-8")
        } ?: throw IOException("Unable to open input stream")
        val payload = LibraryBackup.parseJson(json) ?: return null
        db.importBackup(payload.bookmarks, payload.history, payload.readingList)
        return payload.bookmarks.size + payload.history.size + payload.readingList.size
    }
}
