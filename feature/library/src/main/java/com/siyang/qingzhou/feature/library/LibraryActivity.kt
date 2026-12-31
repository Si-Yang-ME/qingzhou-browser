// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.library

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.siyang.qingzhou.core.common.UrlUtils
import com.siyang.qingzhou.core.common.model.Bookmark
import com.siyang.qingzhou.core.common.model.HistoryItem
import com.siyang.qingzhou.core.common.model.LibraryItem
import com.siyang.qingzhou.core.data.BrowserDatabase
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassTabBar
import com.siyang.qingzhou.core.design.GlassToolbar
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.download.DownloadEngine
import com.siyang.qingzhou.core.download.DownloadState
import com.siyang.qingzhou.core.download.DownloadTask
import com.siyang.qingzhou.core.design.UiUtils
import java.util.Locale

/** Library screen with bookmarks, history, downloads and the reading list. */
class LibraryActivity : AppCompatActivity(), LibraryAdapter.Listener {

    private lateinit var prefs: Prefs
    private lateinit var database: BrowserDatabase
    private lateinit var downloadEngine: DownloadEngine
    private lateinit var adapter: LibraryAdapter
    private var recycler: RecyclerView? = null
    private var emptyState: View? = null
    private var emptyIcon: ImageView? = null
    private var emptyTitle: TextView? = null
    private var emptyDesc: TextView? = null
    private var clearHistoryButton: GlassButton? = null
    private var currentTab = TAB_BOOKMARKS
    private var query = ""
    

    private val downloadListener = DownloadEngine.Listener { task ->
        runOnUiThread {
            if (TAB_DOWNLOADS == currentTab) loadData()
            if (task.state == DownloadState.COMPLETED) {
                Toast.makeText(this, getString(R.string.toast_download_complete, task.fileName), Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val watch = UiUtils.isWatch(this)
        setContentView(if (watch) R.layout.activity_library_watch else R.layout.activity_library)
        AdaptiveWindow.apply(this, findViewById(R.id.root))
        val p = AdaptiveWindow.profileOf(this)
        AdaptiveWindow.constrainContentWidth(findViewById(R.id.recycler), p)
        AdaptiveWindow.constrainContentWidth(findViewById(R.id.tab_layout), p)

        prefs = Prefs(this)
        database = BrowserDatabase.getInstance(this)
        downloadEngine = DownloadEngine.get(this)
        downloadEngine.addListener(downloadListener)

        findViewById<GlassToolbar>(R.id.toolbar)?.setNavigationOnClickListener { finish() }
        findViewById<View>(R.id.watch_back)?.setOnClickListener { finish() }

        recycler = findViewById(R.id.recycler)
        emptyState = findViewById(R.id.empty_state)
        emptyIcon = findViewById(R.id.empty_icon)
        emptyTitle = findViewById(R.id.empty_title)
        emptyDesc = findViewById(R.id.empty_desc)
        clearHistoryButton = findViewById(R.id.btn_clear_history)

        val widthDp = resources.configuration.screenWidthDp
        val spanCount = when {
            widthDp >= 900 -> 3
            widthDp >= 600 -> 2
            else -> 1
        }
        recycler?.layoutManager = GridLayoutManager(this, spanCount)
        adapter = LibraryAdapter(
            this, if (watch) R.layout.item_library_watch else R.layout.item_library, this
        )
        recycler?.adapter = adapter

        findViewById<EditText>(R.id.library_search)?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
                loadData()
            }
        })
        clearHistoryButton?.setOnClickListener { confirmClearHistory() }

        val tabBar = findViewById<GlassTabBar>(R.id.tab_layout)
        tabBar?.apply {
            addTab(R.string.tab_bookmarks)
            addTab(R.string.tab_history)
            addTab(R.string.tab_downloads)
            addTab(R.string.tab_read_later)
            setOnTabSelectedListener(object : GlassTabBar.OnTabSelectedListener {
                override fun onTabSelected(position: Int) {
                    currentTab = tabKey(position)
                    clearHistoryButton?.visibility =
                        if (TAB_HISTORY == currentTab) View.VISIBLE else View.GONE
                    loadData()
                    MotionUtils.animateList(recycler)
                }
                override fun onTabReselected(position: Int) {
                    recycler?.scrollToPosition(0)
                }
            })
        }

        val initial = when (intent.getStringExtra(EXTRA_TAB)) {
            TAB_HISTORY -> 1
            TAB_DOWNLOADS -> 2
            TAB_READ_LATER -> 3
            else -> 0
        }
        currentTab = tabKey(initial)
        clearHistoryButton?.visibility = if (TAB_HISTORY == currentTab) View.VISIBLE else View.GONE
        tabBar?.setSelectedTabPosition(initial)
        loadData()
    }

    override fun onResume() {
        super.onResume()
        downloadEngine.addListener(downloadListener)
        loadData()
    }

    override fun onPause() {
        super.onPause()
        downloadEngine.removeListener(downloadListener)
    }

    private fun tabKey(position: Int): String = when (position) {
        1 -> TAB_HISTORY
        2 -> TAB_DOWNLOADS
        3 -> TAB_READ_LATER
        else -> TAB_BOOKMARKS
    }

    private fun loadData() {
        var items: List<LibraryItem>
        var emptyIconRes: Int
        var emptyTitleRes: Int
        var emptyDescRes: Int
        when (currentTab) {
            TAB_HISTORY -> {
                items = buildHistoryItems()
                emptyIconRes = R.drawable.ic_history
                emptyTitleRes = R.string.empty_history_title
                emptyDescRes = R.string.empty_history_desc
            }
            TAB_DOWNLOADS -> {
                items = buildDownloadItems()
                emptyIconRes = R.drawable.ic_download
                emptyTitleRes = R.string.empty_downloads_title
                emptyDescRes = R.string.empty_downloads_desc
            }
            TAB_READ_LATER -> {
                items = buildReadingItems()
                emptyIconRes = R.drawable.ic_reader
                emptyTitleRes = R.string.empty_read_later_title
                emptyDescRes = R.string.empty_read_later_desc
            }
            else -> {
                items = buildBookmarkItems()
                emptyIconRes = R.drawable.ic_bookmark
                emptyTitleRes = R.string.empty_bookmarks_title
                emptyDescRes = R.string.empty_bookmarks_desc
            }
        }
        if (query.isNotEmpty() && TAB_DOWNLOADS != currentTab) {
            items = items.filter {
                it.title.lowercase(Locale.ROOT).contains(query) ||
                    it.url.lowercase(Locale.ROOT).contains(query)
            }
        }
        adapter.setItems(items)
        val empty = items.isEmpty()
        recycler?.visibility = if (empty) View.GONE else View.VISIBLE
        emptyState?.visibility = if (empty) View.VISIBLE else View.GONE
        if (empty) {
            emptyIcon?.setImageResource(emptyIconRes)
            emptyTitle?.setText(if (query.isEmpty()) emptyTitleRes else R.string.find_no_result)
            emptyDesc?.setText(if (query.isEmpty()) emptyDescRes else R.string.action_search_library)
        }
    }

    private fun buildBookmarkItems(): List<LibraryItem> =
        database.getBookmarks().map { bookmark ->
            var subtitle = UrlUtils.prettyUrl(bookmark.url)
            if (bookmark.createdAt > 0) subtitle += " · " + UiUtils.formatTime(bookmark.createdAt)
            LibraryItem.bookmark(bookmark, subtitle)
        }

    private fun buildReadingItems(): List<LibraryItem> =
        database.getReadingItems().map { bookmark ->
            var subtitle = UrlUtils.prettyUrl(bookmark.url)
            if (bookmark.createdAt > 0) subtitle += " · " + UiUtils.formatTime(bookmark.createdAt)
            LibraryItem.readLater(bookmark, subtitle)
        }

    private fun buildHistoryItems(): List<LibraryItem> =
        database.getHistory().map { history ->
            val subtitle = StringBuilder(UrlUtils.prettyUrl(history.url))
            if (history.visitedAt > 0) subtitle.append(" · ").append(UiUtils.formatTime(history.visitedAt))
            if (history.visitCount > 1) subtitle.append(" · 访问 ").append(history.visitCount).append(" 次")
            LibraryItem.history(history, subtitle.toString())
        }

    private fun buildDownloadItems(): List<LibraryItem> {
        return downloadEngine.all().map { task ->
            val subtitle = StringBuilder(statusLabel(task.state))
            if (task.state == DownloadState.DOWNLOADING && task.progressPercent >= 0) {
                subtitle.append(" · ").append(task.progressPercent).append("%")
            }
            subtitle.append(" · ").append(
                UiUtils.formatBytes(if (task.totalBytes > 0) task.totalBytes else task.downloadedBytes)
            )
            if (task.createdAt > 0) subtitle.append(" · ").append(UiUtils.formatTime(task.createdAt))
            LibraryItem.download(task.id, task.fileName, subtitle.toString(), task.mimeType, task.legacyStatus)
                .copy(url = task.url)
        }
    }

    private fun statusLabel(state: DownloadState): String = when (state) {
        DownloadState.QUEUED -> getString(R.string.download_status_pending)
        DownloadState.DOWNLOADING -> getString(R.string.download_status_running)
        DownloadState.PAUSED -> getString(R.string.download_status_paused)
        DownloadState.COMPLETED -> getString(R.string.download_status_successful)
        DownloadState.FAILED -> getString(R.string.download_status_failed)
        DownloadState.CANCELLED -> getString(R.string.download_status_unknown)
    }

    override fun onOpen(item: LibraryItem, newTab: Boolean) {
        if (item.type == LibraryItem.TYPE_DOWNLOAD) {
            openDownload(item)
            return
        }
        if (!UrlUtils.isWebUrl(item.url)) {
            Toast.makeText(this, R.string.toast_url_empty, Toast.LENGTH_SHORT).show()
            return
        }
        setResult(Activity.RESULT_OK, Intent().apply {
            putExtra(EXTRA_OPEN_URL, item.url)
            putExtra(EXTRA_OPEN_NEW_TAB, newTab)
        })
        finish()
    }

    override fun onDelete(item: LibraryItem) {
        when (item.type) {
            LibraryItem.TYPE_BOOKMARK -> database.removeBookmarkById(item.id)
            LibraryItem.TYPE_HISTORY -> database.removeHistoryById(item.id)
            LibraryItem.TYPE_READ_LATER -> {
                database.removeReadingItemById(item.id)
                Toast.makeText(this, R.string.toast_read_later_removed, Toast.LENGTH_SHORT).show()
            }
            LibraryItem.TYPE_DOWNLOAD -> downloadEngine.delete(item.id, removeFile = true)
        }
        loadData()
    }

    override fun onEdit(item: LibraryItem) {
        if (item.type != LibraryItem.TYPE_BOOKMARK) return
        val titleInput = EditText(this).apply {
            setHint(R.string.edit_hint_title)
            setText(item.title)
        }
        val urlInput = EditText(this).apply {
            setHint(R.string.edit_hint_url)
            setText(item.url)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = UiUtils.dp(this@LibraryActivity, 20f)
            setPadding(pad, UiUtils.dp(this@LibraryActivity, 6f), pad, 0)
            addView(titleInput)
            addView(urlInput)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.edit_bookmark_title)
            .setView(container)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_done) { _, _ ->
                val url = urlInput.text.toString().trim()
                if (!UrlUtils.isWebUrl(url)) {
                    Toast.makeText(this, R.string.toast_invalid_url, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                var title = titleInput.text.toString().trim()
                if (title.isEmpty()) title = UrlUtils.fallbackTitle(url)
                if (url != item.url) database.removeBookmarkById(item.id)
                database.addBookmark(title, url)
                loadData()
            }
            .show()
    }

    override fun onRemoveDownloadRecord(item: LibraryItem) {
        downloadEngine.delete(item.id, removeFile = false)
        Toast.makeText(this, R.string.toast_download_record_removed, Toast.LENGTH_SHORT).show()
        loadData()
    }

    /** 1.3.0: copy the original download URL. */
    override fun onCopyLink(item: LibraryItem) {
        if (item.url.isEmpty()) return
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(item.title, item.url))
        Toast.makeText(this, R.string.toast_copy, Toast.LENGTH_SHORT).show()
    }

    /** Reuses or restarts an existing in-app download task. */
    override fun onRedownload(item: LibraryItem) {
        val task = downloadEngine.findById(item.id)
        val enqueued = if (task != null) downloadEngine.retry(task.id)
        else downloadEngine.enqueue(item.url, item.title, item.mime)
        if (enqueued == null) {
            Toast.makeText(this, R.string.toast_download_failed, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, R.string.toast_redownload_started, Toast.LENGTH_SHORT).show()
            loadData()
        }
    }

    private fun confirmClearHistory() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.history_clear_confirm_title)
            .setMessage(R.string.history_clear_confirm_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_clear) { _, _ ->
                database.clearHistory()
                Toast.makeText(this, R.string.history_clear_done, Toast.LENGTH_SHORT).show()
                loadData()
            }
            .show()
    }

    private fun openDownload(item: LibraryItem) {
        val task = downloadEngine.findById(item.id)
        if (task == null) {
            Toast.makeText(this, R.string.toast_download_not_found, Toast.LENGTH_SHORT).show()
            return
        }
        when (task.state) {
            DownloadState.QUEUED, DownloadState.DOWNLOADING -> {
                downloadEngine.pause(task.id)
                Toast.makeText(this, R.string.download_status_paused, Toast.LENGTH_SHORT).show()
            }
            DownloadState.PAUSED -> {
                downloadEngine.resume(task.id)
                Toast.makeText(this, R.string.download_status_running, Toast.LENGTH_SHORT).show()
            }
            DownloadState.FAILED, DownloadState.CANCELLED -> {
                downloadEngine.retry(task.id)
                Toast.makeText(this, R.string.download_status_running, Toast.LENGTH_SHORT).show()
            }
            DownloadState.COMPLETED -> {
                if (!downloadEngine.open(this, task)) {
                    Toast.makeText(this, R.string.toast_no_app_for_file, Toast.LENGTH_SHORT).show()
                }
            }
        }
        loadData()
    }

    companion object {
        const val EXTRA_TAB = "extra_tab"
        const val EXTRA_OPEN_URL = "extra_open_url"
        const val EXTRA_OPEN_NEW_TAB = "extra_open_new_tab"

        const val TAB_BOOKMARKS = "bookmarks"
        const val TAB_HISTORY = "history"
        const val TAB_DOWNLOADS = "downloads"
        const val TAB_READ_LATER = "read_later"
    }
}
