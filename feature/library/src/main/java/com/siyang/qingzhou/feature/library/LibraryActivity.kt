package com.siyang.qingzhou.feature.library

import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Environment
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
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.siyang.qingzhou.core.common.UrlUtils
import com.siyang.qingzhou.core.common.model.Bookmark
import com.siyang.qingzhou.core.common.model.HistoryItem
import com.siyang.qingzhou.core.common.model.LibraryItem
import com.siyang.qingzhou.core.data.BrowserDatabase
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils
import java.util.Locale

/** Library screen with bookmarks, history, downloads and the reading list. */
class LibraryActivity : AppCompatActivity(), LibraryAdapter.Listener {

    private lateinit var prefs: Prefs
    private lateinit var database: BrowserDatabase
    private var downloadManager: DownloadManager? = null
    private lateinit var adapter: LibraryAdapter
    private var recycler: RecyclerView? = null
    private var emptyState: View? = null
    private var emptyIcon: ImageView? = null
    private var emptyTitle: TextView? = null
    private var emptyDesc: TextView? = null
    private var clearHistoryButton: MaterialButton? = null
    private var currentTab = TAB_BOOKMARKS
    private var query = ""
    private var receiverRegistered = false

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (TAB_DOWNLOADS == currentTab) loadData()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val watch = UiUtils.isWatch(this)
        setContentView(if (watch) R.layout.activity_library_watch else R.layout.activity_library)
        UiUtils.applyEdgeToEdge(this, findViewById(R.id.root))

        prefs = Prefs(this)
        database = BrowserDatabase.getInstance(this)
        downloadManager = getSystemService(DOWNLOAD_SERVICE) as? DownloadManager

        findViewById<MaterialToolbar>(R.id.toolbar)?.setNavigationOnClickListener { finish() }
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

        val tabLayout = findViewById<TabLayout>(R.id.tab_layout)
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_bookmarks))
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_history))
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_downloads))
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_read_later))
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                currentTab = tabKey(tab.position)
                clearHistoryButton?.visibility =
                    if (TAB_HISTORY == currentTab) View.VISIBLE else View.GONE
                loadData()
                MotionUtils.animateList(recycler)
            }
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) {
                recycler?.scrollToPosition(0)
            }
        })

        val initial = when (intent.getStringExtra(EXTRA_TAB)) {
            TAB_HISTORY -> 1
            TAB_DOWNLOADS -> 2
            TAB_READ_LATER -> 3
            else -> 0
        }
        currentTab = tabKey(initial)
        clearHistoryButton?.visibility = if (TAB_HISTORY == currentTab) View.VISIBLE else View.GONE
        tabLayout.getTabAt(initial)?.select()
        loadData()
    }

    override fun onResume() {
        super.onResume()
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(
                this, downloadReceiver,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
        loadData()
    }

    override fun onPause() {
        super.onPause()
        if (receiverRegistered) {
            unregisterReceiver(downloadReceiver)
            receiverRegistered = false
        }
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
        val ids = prefs.downloadIds()
        val manager = downloadManager ?: return emptyList()
        if (ids.isEmpty()) return emptyList()
        val items = mutableListOf<LibraryItem>()
        try {
            manager.query(DownloadManager.Query().setFilterById(*ids.toLongArray())).use { cursor: Cursor? ->
                if (cursor == null) return emptyList()
                val idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
                val titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
                val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val soFarCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val mimeCol = cursor.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
                val timeCol = cursor.getColumnIndex(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)
                val uriCol = cursor.getColumnIndex(DownloadManager.COLUMN_URI)
                while (cursor.moveToNext()) {
                    val id = if (idCol >= 0) cursor.getLong(idCol) else -1L
                    var title = if (titleCol >= 0) cursor.getString(titleCol) else null
                    if (title.isNullOrBlank()) title = getString(R.string.download_untitled)
                    val status = if (statusCol >= 0) cursor.getInt(statusCol) else -1
                    val total = if (totalCol >= 0) cursor.getLong(totalCol) else -1L
                    val soFar = if (soFarCol >= 0) cursor.getLong(soFarCol) else 0L
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    val sourceUrl = if (uriCol >= 0) cursor.getString(uriCol).orEmpty() else ""
                    val subtitle = StringBuilder(statusLabel(status))
                    if (status == DownloadManager.STATUS_RUNNING && total > 0) {
                        subtitle.append(" · ").append((soFar * 100 / total).coerceAtMost(100)).append("%")
                    }
                    subtitle.append(" · ").append(UiUtils.formatBytes(if (total > 0) total else -1))
                    val time = if (timeCol >= 0) cursor.getLong(timeCol) else 0L
                    if (time > 0) subtitle.append(" · ").append(UiUtils.formatTime(time))
                    items.add(LibraryItem.download(id, title!!, subtitle.toString(), mime, status)
                        .copy(url = sourceUrl))
                }
            }
        } catch (_: RuntimeException) {
            return emptyList()
        }
        return items.sortedByDescending { it.id }
    }

    private fun statusLabel(status: Int): String = when (status) {
        DownloadManager.STATUS_PENDING -> getString(R.string.download_status_pending)
        DownloadManager.STATUS_RUNNING -> getString(R.string.download_status_running)
        DownloadManager.STATUS_PAUSED -> getString(R.string.download_status_paused)
        DownloadManager.STATUS_SUCCESSFUL -> getString(R.string.download_status_successful)
        DownloadManager.STATUS_FAILED -> getString(R.string.download_status_failed)
        else -> getString(R.string.download_status_unknown)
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
        prefs.removeDownloadId(item.id)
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

    /** 1.3.0: re-enqueue a failed or finished download. */
    override fun onRedownload(item: LibraryItem) {
        val manager = downloadManager
        if (manager == null || !UrlUtils.isWebUrl(item.url)) {
            Toast.makeText(this, R.string.toast_download_failed, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val fileName = UrlUtils.sanitizeFileName(item.title)
            val request = DownloadManager.Request(Uri.parse(item.url)).apply {
                setTitle(fileName)
                setDescription(fileName)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                setAllowedOverMetered(true)
                if (item.mime.isNotEmpty()) setMimeType(item.mime)
            }
            prefs.addDownloadId(manager.enqueue(request))
            Toast.makeText(this, R.string.toast_redownload_started, Toast.LENGTH_SHORT).show()
            loadData()
        } catch (_: RuntimeException) {
            Toast.makeText(this, R.string.toast_download_failed, Toast.LENGTH_SHORT).show()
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
        val manager = downloadManager
        if (manager == null) {
            Toast.makeText(this, R.string.toast_download_not_found, Toast.LENGTH_SHORT).show()
            return
        }
        if (item.downloadStatus in setOf(
                DownloadManager.STATUS_RUNNING,
                DownloadManager.STATUS_PENDING,
                DownloadManager.STATUS_PAUSED
            )
        ) {
            Toast.makeText(this, R.string.toast_download_in_progress, Toast.LENGTH_SHORT).show()
            return
        }
        if (item.downloadStatus != DownloadManager.STATUS_SUCCESSFUL) {
            Toast.makeText(this, R.string.download_status_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val uri = manager.getUriForDownloadedFile(item.id)
        if (uri == null) {
            Toast.makeText(this, R.string.toast_download_not_found, Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, if (item.mime.isEmpty()) "*/*" else item.mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.toast_no_app_for_file, Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, R.string.toast_no_app_for_file, Toast.LENGTH_SHORT).show()
        }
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
