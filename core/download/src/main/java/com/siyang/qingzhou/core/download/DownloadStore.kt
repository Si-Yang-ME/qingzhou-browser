// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.download

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** SQLite-backed persistence for in-app downloads; survives process restarts and configuration changes. */
class DownloadStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext, DB_NAME, null, DB_VERSION
) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS $TABLE (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_URL TEXT NOT NULL,
                $COL_NAME TEXT NOT NULL,
                $COL_PATH TEXT NOT NULL,
                $COL_MIME TEXT NOT NULL DEFAULT '',
                $COL_STATE INTEGER NOT NULL,
                $COL_DONE INTEGER NOT NULL DEFAULT 0,
                $COL_TOTAL INTEGER NOT NULL DEFAULT -1,
                $COL_ERROR TEXT NOT NULL DEFAULT '',
                $COL_CREATED INTEGER NOT NULL,
                $COL_UPDATED INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_dl_url ON $TABLE($COL_URL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    @Synchronized
    fun insert(task: DownloadTask): Long = writableDatabase.insert(TABLE, null, task.toValues())

    @Synchronized
    fun update(task: DownloadTask) {
        writableDatabase.update(TABLE, task.toValues(), "$COL_ID = ?", arrayOf(task.id.toString()))
    }

    @Synchronized
    fun findById(id: Long): DownloadTask? {
        readableDatabase.rawQuery("SELECT * FROM $TABLE WHERE $COL_ID = ?", arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) c.toTask() else null
        }
    }

    @Synchronized
    fun findByUrl(url: String): DownloadTask? {
        readableDatabase.rawQuery("SELECT * FROM $TABLE WHERE $COL_URL = ?", arrayOf(url)).use { c ->
            return if (c.moveToFirst()) c.toTask() else null
        }
    }

    @Synchronized
    fun all(): List<DownloadTask> {
        val out = ArrayList<DownloadTask>()
        readableDatabase.rawQuery("SELECT * FROM $TABLE ORDER BY $COL_CREATED DESC", null).use { c ->
            while (c.moveToNext()) out.add(c.toTask())
        }
        return out
    }

    @Synchronized
    fun active(): List<DownloadTask> = all().filter {
        it.state == DownloadState.QUEUED || it.state == DownloadState.DOWNLOADING
    }

    @Synchronized
    fun delete(id: Long) {
        writableDatabase.delete(TABLE, "$COL_ID = ?", arrayOf(id.toString()))
    }

    @Synchronized
    fun delete(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val placeholders = ids.joinToString(",") { "?" }
        writableDatabase.delete(TABLE, "$COL_ID IN ($placeholders)", ids.map { it.toString() }.toTypedArray())
    }

    private fun DownloadTask.toValues(): ContentValues = ContentValues().apply {
        put(COL_URL, url)
        put(COL_NAME, fileName)
        put(COL_PATH, filePath)
        put(COL_MIME, mimeType)
        put(COL_STATE, state.ordinal)
        put(COL_DONE, downloadedBytes)
        put(COL_TOTAL, totalBytes)
        put(COL_ERROR, error)
        put(COL_CREATED, createdAt)
        put(COL_UPDATED, updatedAt)
    }

    private fun Cursor.toTask(): DownloadTask = DownloadTask(
        id = getLong(getColumnIndexOrThrow(COL_ID)),
        url = getString(getColumnIndexOrThrow(COL_URL)),
        fileName = getString(getColumnIndexOrThrow(COL_NAME)),
        filePath = getString(getColumnIndexOrThrow(COL_PATH)),
        mimeType = getString(getColumnIndexOrThrow(COL_MIME)).orEmpty(),
        state = DownloadState.values().getOrElse(getInt(getColumnIndexOrThrow(COL_STATE))) { DownloadState.FAILED },
        downloadedBytes = getLong(getColumnIndexOrThrow(COL_DONE)),
        totalBytes = getLong(getColumnIndexOrThrow(COL_TOTAL)),
        error = getString(getColumnIndexOrThrow(COL_ERROR)).orEmpty(),
        createdAt = getLong(getColumnIndexOrThrow(COL_CREATED)),
        updatedAt = getLong(getColumnIndexOrThrow(COL_UPDATED))
    )

    companion object {
        private const val DB_NAME = "qingzhou_downloads.db"
        private const val DB_VERSION = 1
        private const val TABLE = "downloads"
        private const val COL_ID = "id"
        private const val COL_URL = "url"
        private const val COL_NAME = "file_name"
        private const val COL_PATH = "file_path"
        private const val COL_MIME = "mime_type"
        private const val COL_STATE = "state"
        private const val COL_DONE = "downloaded_bytes"
        private const val COL_TOTAL = "total_bytes"
        private const val COL_ERROR = "error"
        private const val COL_CREATED = "created_at"
        private const val COL_UPDATED = "updated_at"
    }
}
