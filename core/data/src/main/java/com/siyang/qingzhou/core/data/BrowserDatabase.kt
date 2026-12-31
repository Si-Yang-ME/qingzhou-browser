// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.siyang.qingzhou.core.common.UrlUtils
import com.siyang.qingzhou.core.common.model.Bookmark
import com.siyang.qingzhou.core.common.model.HistoryItem

/** SQLite storage for bookmarks, browsing history and the reading list. */
class BrowserDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE bookmarks (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "title TEXT NOT NULL, " +
            "url TEXT NOT NULL UNIQUE, " +
            "created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_bookmarks_created ON bookmarks(created_at DESC)")
        db.execSQL("CREATE TABLE history (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "title TEXT NOT NULL, " +
            "url TEXT NOT NULL UNIQUE, " +
            "visited_at INTEGER NOT NULL, " +
            "visit_count INTEGER NOT NULL DEFAULT 1)")
        db.execSQL("CREATE INDEX idx_history_visited ON history(visited_at DESC)")
        db.execSQL("CREATE TABLE reading_list (" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
            "title TEXT NOT NULL, " +
            "url TEXT NOT NULL UNIQUE, " +
            "created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_reading_created ON reading_list(created_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS reading_list (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "title TEXT NOT NULL, " +
                "url TEXT NOT NULL UNIQUE, " +
                "created_at INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_reading_created ON reading_list(created_at DESC)")
        }
    }

    // ---------------------------------------------------------------- bookmarks

    fun isBookmarked(url: String?): Boolean {
        if (url.isNullOrEmpty()) return false
        readableDatabase.query("bookmarks", arrayOf("id"), "url = ?", arrayOf(url),
            null, null, null, "1").use { return it.moveToFirst() }
    }

    fun addBookmark(title: String?, url: String?) {
        if (!UrlUtils.isWebUrl(url)) return
        val safeTitle = cleanTitle(title, url)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        val values = ContentValues().apply {
            put("title", safeTitle)
            put("url", url)
        }
        val updated = db.update("bookmarks", values, "url = ?", arrayOf(url))
        if (updated == 0) {
            values.put("created_at", now)
            db.insertWithOnConflict("bookmarks", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    fun removeBookmark(url: String?) {
        if (url == null) return
        writableDatabase.delete("bookmarks", "url = ?", arrayOf(url))
    }

    fun removeBookmarkById(id: Long) {
        writableDatabase.delete("bookmarks", "id = ?", arrayOf(id.toString()))
    }

    fun updateBookmarkTitle(url: String?, title: String?) {
        if (!UrlUtils.isWebUrl(url) || title == null || title.trim().isEmpty()) return
        writableDatabase.update("bookmarks", ContentValues().apply { put("title", title.trim()) },
            "url = ?", arrayOf(url))
    }

    fun getBookmarks(): List<Bookmark> = queryBookmarks(null)

    fun recentBookmarks(limit: Int): List<Bookmark> = queryBookmarks(limit.coerceAtLeast(1).toString())

    private fun queryBookmarks(limit: String?): List<Bookmark> {
        val result = mutableListOf<Bookmark>()
        readableDatabase.query("bookmarks", arrayOf("id", "title", "url", "created_at"),
            null, null, null, null, "created_at DESC", limit).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(Bookmark(cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3)))
            }
        }
        return result
    }

    // ---------------------------------------------------------------- history

    fun addHistory(title: String?, url: String?) {
        if (!UrlUtils.isWebUrl(url)) return
        val safeTitle = cleanTitle(title, url)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        val values = ContentValues().apply {
            put("title", safeTitle)
            put("visited_at", now)
        }
        val updated = db.update("history", values, "url = ?", arrayOf(url))
        if (updated == 0) {
            values.put("url", url)
            values.put("visit_count", 1)
            db.insertWithOnConflict("history", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        } else {
            db.execSQL("UPDATE history SET visit_count = visit_count + 1 WHERE url = ?", arrayOf<Any>(url!!))
        }
        db.execSQL("DELETE FROM history WHERE id IN (SELECT id FROM history ORDER BY visited_at DESC " +
            "LIMIT -1 OFFSET $MAX_HISTORY_ROWS)")
    }

    fun getHistory(): List<HistoryItem> = queryHistory(null)

    fun recentHistory(limit: Int): List<HistoryItem> = queryHistory(limit.coerceAtLeast(1).toString())

    private fun queryHistory(limit: String?): List<HistoryItem> {
        val result = mutableListOf<HistoryItem>()
        readableDatabase.query("history", arrayOf("id", "title", "url", "visited_at", "visit_count"),
            null, null, null, null, "visited_at DESC", limit).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(HistoryItem(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                    cursor.getLong(3), cursor.getInt(4)))
            }
        }
        return result
    }

    fun removeHistoryById(id: Long) {
        writableDatabase.delete("history", "id = ?", arrayOf(id.toString()))
    }

    fun clearHistory() {
        writableDatabase.delete("history", null, null)
    }

    // ---------------------------------------------------------------- reading list

    fun isReadingItem(url: String?): Boolean {
        if (url.isNullOrEmpty()) return false
        readableDatabase.query("reading_list", arrayOf("id"), "url = ?", arrayOf(url),
            null, null, null, "1").use { return it.moveToFirst() }
    }

    fun addReadingItem(title: String?, url: String?) {
        if (!UrlUtils.isWebUrl(url)) return
        val safeTitle = cleanTitle(title, url)
        val now = System.currentTimeMillis()
        val db = writableDatabase
        val values = ContentValues().apply {
            put("title", safeTitle)
            put("url", url)
        }
        val updated = db.update("reading_list", values, "url = ?", arrayOf(url))
        if (updated == 0) {
            values.put("created_at", now)
            db.insertWithOnConflict("reading_list", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    fun removeReadingItemById(id: Long) {
        writableDatabase.delete("reading_list", "id = ?", arrayOf(id.toString()))
    }

    fun getReadingItems(): List<Bookmark> {
        val result = mutableListOf<Bookmark>()
        readableDatabase.query("reading_list", arrayOf("id", "title", "url", "created_at"),
            null, null, null, null, "created_at DESC").use { cursor ->
            while (cursor.moveToNext()) {
                result.add(Bookmark(cursor.getLong(0), cursor.getString(1), cursor.getString(2), cursor.getLong(3)))
            }
        }
        return result
    }

    /** 1.3.0: replaces all local library rows from a validated backup payload. */
    @Synchronized
    fun importBackup(
        bookmarks: List<Bookmark>,
        history: List<HistoryItem>,
        readingList: List<Bookmark>
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("bookmarks", null, null)
            db.delete("history", null, null)
            db.delete("reading_list", null, null)
            for (item in bookmarks) {
                if (!UrlUtils.isWebUrl(item.url)) continue
                db.insertWithOnConflict("bookmarks", null, ContentValues().apply {
                    put("title", cleanTitle(item.title, item.url))
                    put("url", item.url)
                    put("created_at", if (item.createdAt > 0) item.createdAt else System.currentTimeMillis())
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
            for (item in history) {
                if (!UrlUtils.isWebUrl(item.url)) continue
                db.insertWithOnConflict("history", null, ContentValues().apply {
                    put("title", cleanTitle(item.title, item.url))
                    put("url", item.url)
                    put("visited_at", if (item.visitedAt > 0) item.visitedAt else System.currentTimeMillis())
                    put("visit_count", item.visitCount.coerceAtLeast(1))
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
            for (item in readingList) {
                if (!UrlUtils.isWebUrl(item.url)) continue
                db.insertWithOnConflict("reading_list", null, ContentValues().apply {
                    put("title", cleanTitle(item.title, item.url))
                    put("url", item.url)
                    put("created_at", if (item.createdAt > 0) item.createdAt else System.currentTimeMillis())
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun cleanTitle(title: String?, url: String?): String {
        val value = title?.trim().orEmpty()
        return if (value.isEmpty()) UrlUtils.fallbackTitle(url) else value
    }

    companion object {
        private const val NAME = "qingzhou.db"
        private const val VERSION = 2
        private const val MAX_HISTORY_ROWS = 1000

        @Volatile
        private var instance: BrowserDatabase? = null

        @JvmStatic
        fun getInstance(context: Context): BrowserDatabase =
            instance ?: synchronized(this) {
                instance ?: BrowserDatabase(context).also { instance = it }
            }
    }
}
