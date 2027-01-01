// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.download

import android.content.Context
import android.content.Intent
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * In-app download engine with persistent state, resumable chunks, automatic retry,
 * duplicate-URL reuse and completion notifications. Does not depend on DownloadManager.
 */
class DownloadEngine private constructor(context: Context) {

    fun interface Listener {
        fun onChanged(task: DownloadTask)
    }

    private val app = context.applicationContext
    private val store = DownloadStore(app)
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "qingzhou-download") }
    private val queue = ConcurrentLinkedQueue<Long>()
    private val pauseIds = ConcurrentHashMap.newKeySet<Long>()
    private val cancelIds = ConcurrentHashMap.newKeySet<Long>()
    private val listeners = CopyOnWriteArrayList<Listener>()
    private val lock = Any()
    private var running = false

    @Volatile
    private var userAgent: String? = null

    fun setUserAgent(value: String?) {
        userAgent = value
    }

    fun addListener(listener: Listener) {
        if (listener !in listeners) listeners.add(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    fun store(): DownloadStore = store

    fun all(): List<DownloadTask> = store.all()

    fun findById(id: Long): DownloadTask? = store.findById(id)

    /** Reuses an existing task for the same URL; never starts a duplicate download. */
    @JvmOverloads
    fun enqueue(
        url: String,
        fileName: String? = null,
        mimeType: String? = null,
        suggestedName: String? = null
    ): DownloadTask? {
        if (!DownloadRules.isAllowedUrl(url)) return null
        var task: DownloadTask
        val shouldSchedule: Boolean
        synchronized(lock) {
            val existing = store.findByUrl(url)
            if (existing != null) {
                val file = File(existing.filePath)
                if (existing.state == DownloadState.COMPLETED && file.isFile) {
                    notify(existing)
                    return existing
                }
                if (existing.state == DownloadState.QUEUED || existing.state == DownloadState.DOWNLOADING) {
                    notify(existing)
                    return existing
                }
                pauseIds.remove(existing.id)
                cancelIds.remove(existing.id)
                task = existing.copy(
                    state = DownloadState.QUEUED,
                    error = "",
                    updatedAt = System.currentTimeMillis()
                )
                store.update(task)
                shouldSchedule = true
            } else {
                val dir = targetDir()
                val existingNames = dir.listFiles()?.map { it.name }?.toSet().orEmpty()
                val wanted = fileName ?: suggestedName
                    ?: DownloadRules.guessFileName(url, null, mimeType).ifEmpty { "download" }
                val finalName = DownloadRules.uniqueFileName(existingNames, DownloadRules.sanitizeFileName(wanted))
                val now = System.currentTimeMillis()
                task = DownloadTask(
                    url = url,
                    fileName = finalName,
                    filePath = File(dir, finalName).absolutePath,
                    mimeType = mimeType.orEmpty(),
                    state = DownloadState.QUEUED,
                    createdAt = now,
                    updatedAt = now
                )
                val id = store.insert(task)
                task = task.copy(id = id)
                shouldSchedule = true
            }
        }
        notify(task)
        if (shouldSchedule) schedule(task.id)
        return task
    }

    fun pause(id: Long) {
        pauseIds.add(id)
    }

    fun resume(id: Long) {
        val task = store.findById(id) ?: return
        if (task.state != DownloadState.PAUSED) return
        pauseIds.remove(id)
        cancelIds.remove(id)
        val updated = task.copy(state = DownloadState.QUEUED, error = "", updatedAt = System.currentTimeMillis())
        store.update(updated)
        notify(updated)
        schedule(id)
    }

    fun cancel(id: Long) {
        cancelIds.add(id)
        pauseIds.remove(id)
        val task = store.findById(id) ?: return
        if (task.state == DownloadState.QUEUED || task.state == DownloadState.PAUSED) {
            val updated = task.copy(state = DownloadState.CANCELLED, updatedAt = System.currentTimeMillis())
            store.update(updated)
            File(task.filePath + ".part").delete()
            DownloadNotifications.cancelNotification(app, id)
            notify(updated)
        }
    }

    fun retry(id: Long): DownloadTask? {
        val task = store.findById(id) ?: return null
        if (!DownloadRules.isAllowedUrl(task.url)) return null
        pauseIds.remove(id)
        cancelIds.remove(id)
        val updated = task.copy(state = DownloadState.QUEUED, error = "", updatedAt = System.currentTimeMillis())
        store.update(updated)
        notify(updated)
        schedule(id)
        return updated
    }

    fun delete(id: Long, removeFile: Boolean = true) {
        cancel(id)
        val task = store.findById(id) ?: return
        if (removeFile) {
            File(task.filePath).delete()
            File(task.filePath + ".part").delete()
        }
        store.delete(id)
        DownloadNotifications.cancelNotification(app, id)
    }

    fun deleteMany(ids: Collection<Long>) {
        ids.forEach { delete(it) }
    }

    /** Re-schedules unfinished tasks after a process restart. */
    fun restoreOnStartup() {
        for (task in store.active()) {
            val updated = task.copy(state = DownloadState.QUEUED, updatedAt = System.currentTimeMillis())
            store.update(updated)
            queue.add(updated.id)
        }
        drain()
    }

    private fun targetDir(): File {
        val base = try {
            app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        } catch (_: Exception) {
            null
        } ?: File(app.filesDir, "downloads")
        // Must stay inside the paths declared by file_paths.xml so open/share always work.
        if (!base.exists() && !base.mkdirs()) return File(app.filesDir, "downloads").apply { mkdirs() }
        return base
    }

    private fun schedule(id: Long) {
        queue.add(id)
        drain()
    }

    private fun drain() {
        synchronized(lock) {
            if (running) return
            running = true
        }
        executor.execute {
            try {
                while (true) {
                    val id = queue.poll() ?: break
                    process(id)
                }
            } finally {
                synchronized(lock) { running = false }
                if (queue.isNotEmpty()) drain()
            }
        }
    }

    private fun process(id: Long) {
        val initial = store.findById(id) ?: return
        if (initial.state != DownloadState.QUEUED) return
        val part = File(initial.filePath + ".part")
        val finalFile = File(initial.filePath)
        var task = initial.copy(state = DownloadState.DOWNLOADING, updatedAt = System.currentTimeMillis())
        store.update(task)
        notify(task)
        DownloadNotifications.notifyProgress(app, task)

        var lastNotify = 0L
        for (attempt in 0..2) {
            if (cancelIds.contains(id)) {
                finishCancelled(task, part)
                return
            }
            if (pauseIds.contains(id)) {
                finishPaused(task)
                return
            }
            try {
                var resumeFrom = if (part.isFile) part.length() else 0L
                var conn = openConnection(task.url, resumeFrom)
                var code = conn.responseCode
                // Redirects must not silently escape the HTTP(S) allowlist or downgrade TLS.
                ensureSafeRedirect(conn, task.url)
                if (code == 206 && !DownloadRules.canResume(code, conn.getHeaderField("Content-Range"), resumeFrom)) {
                    conn.disconnect()
                    part.delete()
                    resumeFrom = 0L
                    conn = openConnection(task.url, 0L)
                    code = conn.responseCode
                    ensureSafeRedirect(conn, task.url)
                }
                if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                    conn.disconnect()
                    throw IOException("HTTP $code")
                }
                val rangeMatch = code == HttpURLConnection.HTTP_PARTIAL &&
                    DownloadRules.canResume(code, conn.getHeaderField("Content-Range"), resumeFrom)
                if (!rangeMatch) {
                    resumeFrom = 0L
                    part.delete()
                }
                val remoteTotal = conn.contentLengthLong
                val total = if (remoteTotal > 0) resumeFrom + remoteTotal else -1L
                val mime = conn.contentType?.substringBefore(';')?.trim().orEmpty()
                // Keep the database file name and on-disk path in sync; only enrich MIME here.
                if (task.mimeType.isEmpty() && mime.isNotEmpty()) task = task.copy(mimeType = mime)
                task = task.copy(totalBytes = total, downloadedBytes = resumeFrom,
                    updatedAt = System.currentTimeMillis())
                store.update(task)
                notify(task)

                val append = rangeMatch && part.isFile && resumeFrom > 0L
                FileOutputStream(part, append).use { out ->
                    conn.inputStream.use { input: InputStream ->
                        val buf = ByteArray(32 * 1024)
                        var written = resumeFrom
                        while (true) {
                            if (cancelIds.contains(id)) {
                                conn.disconnect()
                                finishCancelled(task, part)
                                return
                            }
                            if (pauseIds.contains(id)) {
                                conn.disconnect()
                                finishPaused(task)
                                return
                            }
                            val read = input.read(buf)
                            if (read < 0) break
                            if (read > 0) {
                                out.write(buf, 0, read)
                                written += read
                                val now = System.currentTimeMillis()
                                if (now - lastNotify >= 250L) {
                                    lastNotify = now
                                    task = task.copy(downloadedBytes = written, updatedAt = now)
                                    store.update(task)
                                    notify(task)
                                    DownloadNotifications.notifyProgress(app, task)
                                }
                            }
                        }
                        out.flush()
                    }
                }
                conn.disconnect()

                val actual = part.length()
                if (total > 0 && actual != total) {
                    throw IOException("下载长度不完整 ($actual/$total)")
                }
                if (actual <= 0L) throw IOException("下载内容为空")
                if (finalFile.exists() && !finalFile.delete()) throw IOException("无法覆盖已有文件")
                if (!part.renameTo(finalFile)) throw IOException("无法保存文件")

                task = task.copy(
                    state = DownloadState.COMPLETED,
                    downloadedBytes = actual,
                    totalBytes = actual,
                    error = "",
                    updatedAt = System.currentTimeMillis()
                )
                store.update(task)
                DownloadNotifications.cancelNotification(app, id)
                DownloadNotifications.notifyCompleted(app, task)
                notify(task)
                return
            } catch (e: IOException) {
                if (cancelIds.contains(id)) {
                    finishCancelled(task, part)
                    return
                }
                if (pauseIds.contains(id)) {
                    finishPaused(task)
                    return
                }
                if (attempt < 2) {
                    try { Thread.sleep(600L * (attempt + 1)) } catch (_: InterruptedException) { Thread.currentThread().interrupt(); return }
                    continue
                }
                val message = e.message ?: "网络错误"
                task = task.copy(
                    state = DownloadState.FAILED,
                    error = message,
                    updatedAt = System.currentTimeMillis()
                )
                store.update(task)
                DownloadNotifications.notifyFailed(app, task)
                notify(task)
                return
            } catch (e: Exception) {
                if (cancelIds.contains(id)) {
                    finishCancelled(task, part)
                    return
                }
                if (pauseIds.contains(id)) {
                    finishPaused(task)
                    return
                }
                task = task.copy(
                    state = DownloadState.FAILED,
                    error = e.message ?: "下载失败",
                    updatedAt = System.currentTimeMillis()
                )
                store.update(task)
                DownloadNotifications.notifyFailed(app, task)
                notify(task)
                return
            }
        }
    }

    private fun openConnection(url: String, resumeFrom: Long): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 12_000
        conn.readTimeout = 20_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("Accept", "*/*")
        userAgent?.let { conn.setRequestProperty("User-Agent", it) }
        if (resumeFrom > 0L) conn.setRequestProperty("Range", "bytes=$resumeFrom-")
        return conn
    }

    /** Blocks redirects to unsupported schemes and HTTPS -> plaintext downgrades. */
    private fun ensureSafeRedirect(conn: HttpURLConnection, originalUrl: String) {
        if (!DownloadRules.isSafeRedirect(originalUrl, conn.url?.toString())) {
            conn.disconnect()
            throw IOException("重定向目标不受支持")
        }
    }

    private fun finishPaused(task: DownloadTask) {
        val updated = task.copy(
            state = DownloadState.PAUSED,
            downloadedBytes = File(task.filePath + ".part").length().coerceAtLeast(0),
            updatedAt = System.currentTimeMillis()
        )
        store.update(updated)
        DownloadNotifications.cancelNotification(app, updated.id)
        notify(updated)
    }

    private fun finishCancelled(task: DownloadTask, part: File) {
        part.delete()
        val updated = task.copy(state = DownloadState.CANCELLED, updatedAt = System.currentTimeMillis())
        store.update(updated)
        DownloadNotifications.cancelNotification(app, updated.id)
        notify(updated)
    }

    private fun notify(task: DownloadTask) {
        for (l in listeners) {
            try { l.onChanged(task) } catch (_: Exception) { }
        }
    }

    fun open(context: Context, task: DownloadTask): Boolean {
        if (task.state != DownloadState.COMPLETED || !File(task.filePath).isFile) return false
        return try {
            context.startActivity(DownloadNotifications.openIntent(context, task))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun share(context: Context, task: DownloadTask): Boolean {
        if (task.state != DownloadState.COMPLETED || !File(task.filePath).isFile) return false
        return try {
            context.startActivity(Intent.createChooser(
                DownloadNotifications.shareIntent(context, task), task.fileName
            ))
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        @Volatile
        private var instance: DownloadEngine? = null

        @JvmStatic
        fun get(context: Context): DownloadEngine =
            instance ?: synchronized(this) {
                instance ?: DownloadEngine(context).also { instance = it }
            }
    }
}
