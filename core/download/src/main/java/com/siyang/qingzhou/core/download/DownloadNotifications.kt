// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import java.io.File

/** Progress, completion and failure notifications for in-app downloads. */
object DownloadNotifications {

    private const val CHANNEL = "qingzhou_downloads"
    private const val REQUEST_OPEN = 9101

    @JvmStatic
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL, "轻舟下载", NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "浏览器文件下载进度与完成提醒"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    @JvmStatic
    fun notifyProgress(context: Context, task: DownloadTask) {
        ensureChannel(context)
        val percent = task.progressPercent
        val content = if (percent >= 0) "$percent% · ${UiFormat.bytes(task.downloadedBytes)} / ${UiFormat.bytes(task.totalBytes)}"
        else UiFormat.bytes(task.downloadedBytes)
        val builder = base(context, task.fileName, "${UiFormat.stateLabel(context, task)} · $content")
            .setProgress(100, percent.coerceAtLeast(0), percent < 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        send(context, task.id.toInt(), builder.build())
    }

    @JvmStatic
    fun notifyCompleted(context: Context, task: DownloadTask) {
        ensureChannel(context)
        val intent = openIntent(context, task)
        val pending = PendingIntent.getActivity(
            context, task.id.toInt() + REQUEST_OPEN, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = base(context, task.fileName,
            "下载完成 · ${UiFormat.bytes(if (task.totalBytes > 0) task.totalBytes else task.downloadedBytes)}")
            .setContentIntent(pending)
            .setAutoCancel(true)
        send(context, task.id.toInt(), builder.build())
    }

    @JvmStatic
    fun notifyFailed(context: Context, task: DownloadTask) {
        ensureChannel(context)
        val builder = base(context, task.fileName, task.error.ifBlank { "下载失败" })
            .setAutoCancel(true)
        send(context, task.id.toInt(), builder.build())
    }

    @JvmStatic
    fun cancelNotification(context: Context, id: Long) {
        (context.getSystemService(NotificationManager::class.java))?.cancel(id.toInt())
    }

    @JvmStatic
    fun openIntent(context: Context, task: DownloadTask): Intent {
        val file = File(task.filePath)
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val mime = task.mimeType.ifBlank { mimeForName(file.name) }
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @JvmStatic
    fun shareIntent(context: Context, task: DownloadTask): Intent {
        val file = File(task.filePath)
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = task.mimeType.ifBlank { mimeForName(file.name) }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun base(context: Context, title: String, text: String): NotificationCompat.Builder {
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        return builder
    }

    private fun send(context: Context, id: Int, notification: Notification) {
        try {
            context.getSystemService(NotificationManager::class.java)?.notify(id, notification)
        } catch (_: SecurityException) {
            // Notifications are optional; download state is still persisted and visible in the library.
        }
    }

    private fun mimeForName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "apk" -> "application/vnd.android.package-archive"
        "pdf" -> "application/pdf"
        "zip" -> "application/zip"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "mp4" -> "video/mp4"
        "mp3" -> "audio/mpeg"
        "txt" -> "text/plain"
        else -> "*/*"
    }
}

object UiFormat {
    fun bytes(bytes: Long): String {
        if (bytes < 0) return "未知大小"
        if (bytes < 1024) return "$bytes B"
        var v = bytes.toDouble()
        val units = arrayOf("KB", "MB", "GB")
        var i = -1
        do { v /= 1024.0; i++ } while (v >= 1024 && i < units.size - 1)
        return String.format(java.util.Locale.getDefault(), "%.1f %s", v, units[i])
    }

    fun stateLabel(context: Context, task: DownloadTask): String = when (task.state) {
        DownloadState.QUEUED -> context.getString(R.string.download_status_pending)
        DownloadState.DOWNLOADING -> context.getString(R.string.download_status_running)
        DownloadState.PAUSED -> context.getString(R.string.download_status_paused)
        DownloadState.COMPLETED -> context.getString(R.string.download_status_successful)
        DownloadState.FAILED -> context.getString(R.string.download_status_failed)
        DownloadState.CANCELLED -> context.getString(R.string.download_status_unknown)
    }
}
