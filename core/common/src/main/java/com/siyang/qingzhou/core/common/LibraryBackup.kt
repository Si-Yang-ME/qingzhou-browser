// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import com.siyang.qingzhou.core.common.model.Bookmark
import com.siyang.qingzhou.core.common.model.HistoryItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * 1.3.0: portable JSON export/import for bookmarks, history and the reading list.
 * Pure JVM logic so the format and safety checks are unit tested without Android.
 */
object LibraryBackup {

    const val FORMAT = "qingzhou-library"
    const val VERSION = 1
    private const val MAX_ITEMS_PER_SECTION = 5000
    private const val MAX_TEXT_LENGTH = 500
    private const val MAX_URL_LENGTH = 2048

    data class Payload(
        val bookmarks: List<Bookmark> = emptyList(),
        val history: List<HistoryItem> = emptyList(),
        val readingList: List<Bookmark> = emptyList()
    )

    @JvmStatic
    fun exportJson(
        bookmarks: List<Bookmark>,
        history: List<HistoryItem>,
        readingList: List<Bookmark>,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exported_at", exportedAt)
            .put("bookmarks", JSONArray().apply {
                for (item in bookmarks) {
                    if (!UrlUtils.isWebUrl(item.url)) continue
                    put(JSONObject()
                        .put("title", item.title.take(MAX_TEXT_LENGTH))
                        .put("url", item.url.take(MAX_URL_LENGTH)))
                }
            })
            .put("history", JSONArray().apply {
                for (item in history) {
                    if (!UrlUtils.isWebUrl(item.url)) continue
                    put(JSONObject()
                        .put("title", item.title.take(MAX_TEXT_LENGTH))
                        .put("url", item.url.take(MAX_URL_LENGTH))
                        .put("visited_at", item.visitedAt)
                        .put("visit_count", item.visitCount))
                }
            })
            .put("reading_list", JSONArray().apply {
                for (item in readingList) {
                    if (!UrlUtils.isWebUrl(item.url)) continue
                    put(JSONObject()
                        .put("title", item.title.take(MAX_TEXT_LENGTH))
                        .put("url", item.url.take(MAX_URL_LENGTH)))
                }
            })
        return root.toString()
    }

    /** Parses a backup file. Returns null for malformed or foreign JSON. */
    @JvmStatic
    fun parseJson(json: String?): Payload? {
        if (json == null || json.trim().isEmpty()) return null
        return try {
            val root = JSONObject(json)
            if (root.optString("format", "") != FORMAT) return null
            if (root.optInt("version", -1) != VERSION) return null

            val bookmarks = mutableListOf<Bookmark>()
            val seenBookmarks = HashSet<String>()
            readSimpleEntries(root.optJSONArray("bookmarks")) { title, url ->
                if (seenBookmarks.add(url)) bookmarks.add(Bookmark(title = title, url = url))
            }

            val reading = mutableListOf<Bookmark>()
            val seenReading = HashSet<String>()
            readSimpleEntries(root.optJSONArray("reading_list")) { title, url ->
                if (seenReading.add(url)) reading.add(Bookmark(title = title, url = url))
            }

            val history = mutableListOf<HistoryItem>()
            val seenHistory = HashSet<String>()
            root.optJSONArray("history")?.let { array ->
                for (i in 0 until minOf(array.length(), MAX_ITEMS_PER_SECTION)) {
                    val item = array.optJSONObject(i) ?: continue
                    val url = item.optString("url", "").trim().take(MAX_URL_LENGTH)
                    if (!UrlUtils.isWebUrl(url) || !seenHistory.add(url)) continue
                    val title = item.optString("title", "").trim().take(MAX_TEXT_LENGTH)
                    history.add(
                        HistoryItem(
                            title = title.ifEmpty { UrlUtils.fallbackTitle(url) },
                            url = url,
                            visitedAt = item.optLong("visited_at", 0L).coerceAtLeast(0L),
                            visitCount = item.optInt("visit_count", 1).coerceIn(1, 100000)
                        )
                    )
                }
            }
            Payload(bookmarks, history, reading)
        } catch (_: Exception) {
            null
        }
    }

    private inline fun readSimpleEntries(array: JSONArray?, consume: (String, String) -> Unit) {
        if (array == null) return
        for (i in 0 until minOf(array.length(), MAX_ITEMS_PER_SECTION)) {
            val item = array.optJSONObject(i) ?: continue
            val url = item.optString("url", "").trim().take(MAX_URL_LENGTH)
            if (!UrlUtils.isWebUrl(url)) continue
            val title = item.optString("title", "").trim().take(MAX_TEXT_LENGTH)
            consume(title.ifEmpty { UrlUtils.fallbackTitle(url) }, url)
        }
    }
}
