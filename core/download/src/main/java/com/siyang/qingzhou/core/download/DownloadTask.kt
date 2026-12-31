// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.download

/** Persistent state of an in-app download task. */
data class DownloadTask(
    val id: Long = 0L,
    val url: String,
    val fileName: String,
    val filePath: String,
    val mimeType: String = "",
    val state: DownloadState = DownloadState.QUEUED,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val error: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressPercent: Int
        get() = if (totalBytes > 0) (downloadedBytes * 100 / totalBytes).toInt().coerceIn(0, 100) else -1

    /** Status code compatible with existing LibraryItem.download(int) rendering. */
    val legacyStatus: Int
        get() = when (state) {
            DownloadState.QUEUED -> 1
            DownloadState.DOWNLOADING -> 2
            DownloadState.PAUSED -> 3
            DownloadState.COMPLETED -> 4
            DownloadState.FAILED -> 5
            DownloadState.CANCELLED -> 6
        }
}

enum class DownloadState {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED;

    companion object {
        fun fromLegacyStatus(status: Int): DownloadState = when (status) {
            1 -> QUEUED
            2 -> DOWNLOADING
            3 -> PAUSED
            4 -> COMPLETED
            5 -> FAILED
            6 -> CANCELLED
            else -> FAILED
        }
    }
}
