// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common.model

/** A row shown in the bookmarks / history / downloads / reading list library. */
data class LibraryItem(
    val type: Int,
    val id: Long,
    val title: String = "",
    val subtitle: String = "",
    val url: String = "",
    val mime: String = "",
    val downloadStatus: Int = -1
) {
    companion object {
        const val TYPE_BOOKMARK = 0
        const val TYPE_HISTORY = 1
        const val TYPE_DOWNLOAD = 2
        const val TYPE_READ_LATER = 3

        fun bookmark(bookmark: Bookmark, subtitle: String): LibraryItem = LibraryItem(
            type = TYPE_BOOKMARK,
            id = bookmark.id,
            title = bookmark.title,
            subtitle = subtitle,
            url = bookmark.url
        )

        fun history(history: HistoryItem, subtitle: String): LibraryItem = LibraryItem(
            type = TYPE_HISTORY,
            id = history.id,
            title = history.title,
            subtitle = subtitle,
            url = history.url
        )

        fun readLater(item: Bookmark, subtitle: String): LibraryItem = LibraryItem(
            type = TYPE_READ_LATER,
            id = item.id,
            title = item.title,
            subtitle = subtitle,
            url = item.url
        )

        fun download(
            id: Long,
            title: String,
            subtitle: String,
            mime: String,
            status: Int
        ): LibraryItem = LibraryItem(
            type = TYPE_DOWNLOAD,
            id = id,
            title = title,
            subtitle = subtitle,
            mime = mime,
            downloadStatus = status
        )
    }
}
