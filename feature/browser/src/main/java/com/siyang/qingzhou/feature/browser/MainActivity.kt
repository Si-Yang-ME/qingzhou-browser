// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.browser

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.print.PrintManager
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebBackForwardList
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.android.material.color.MaterialColors
import com.siyang.qingzhou.core.common.HomePage
import com.siyang.qingzhou.core.common.KeyboardShortcuts
import com.siyang.qingzhou.core.common.PrivacyStats
import com.siyang.qingzhou.core.common.ReaderMode
import com.siyang.qingzhou.core.common.SearchEngine
import com.siyang.qingzhou.core.common.TabStore
import com.siyang.qingzhou.core.common.UrlSafety
import com.siyang.qingzhou.core.common.UrlUtils
import com.siyang.qingzhou.core.common.model.Bookmark
import com.siyang.qingzhou.core.common.model.HistoryItem
import com.siyang.qingzhou.core.data.BrowserDatabase
import com.siyang.qingzhou.core.data.LibraryBackupIO
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.privacy.ConsentStore
import com.siyang.qingzhou.core.design.IosToast
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassCapsuleTabBar
import com.siyang.qingzhou.core.design.GlassDialog
import com.siyang.qingzhou.core.design.GlassIconButton
import com.siyang.qingzhou.core.design.GlassProgress
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.download.DownloadEngine
import com.siyang.qingzhou.core.download.DownloadRules
import com.siyang.qingzhou.core.design.UiUtils
import com.siyang.qingzhou.core.update.UpdateUi
import com.siyang.qingzhou.core.update.UpdateController
import com.siyang.qingzhou.core.navigation.NavContracts
import com.siyang.qingzhou.core.navigation.Navigator
import com.siyang.qingzhou.feature.consent.ConsentActivity
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Calendar
import java.util.LinkedHashMap
import java.util.Locale

/**
 * Single-activity browser shell. Resource qualifiers select compact phone / sw600dp rail /
 * sw900dp rail + side panel, with an explicit watch layout.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var database: BrowserDatabase

    private val tabs = mutableListOf<BrowserTab>()
    private var current: BrowserTab? = null
    private var nextTabId = 1L
    private var baseUserAgent: String? = null
    private var tabsSheet: TabsSheet? = null

    private var watchLayout = false
    private var initialized = false
    private var notificationPromptShown = false
    private var findBarVisible = false
    private var appliedNightMode = false
    private var incognito = false
    private var lastProgress = 100
    private var autoReaderAfterLoad: BrowserTab? = null
    private val httpsAttempts = HashSet<String>()
    private val privacyStats = PrivacyStats()
    private val suggestionTargets = LinkedHashMap<String, String>()

    private var root: View? = null
    private var urlBar: AutoCompleteTextView? = null
    private var suggestionAdapter: ArrayAdapter<String>? = null
    private var incognitoBanner: View? = null
    private var btnExitIncognito: View? = null
    private var btnRefresh: GlassIconButton? = null
    private var urlIcon: ImageView? = null
    private var btnStar: GlassIconButton? = null
    private var btnMore: GlassIconButton? = null
    private var btnBack: GlassIconButton? = null
    private var btnForward: GlassIconButton? = null
    private var btnHome: GlassIconButton? = null
    private var btnTabs: GlassIconButton? = null
    private var btnLibrary: GlassIconButton? = null
    private var btnSettings: GlassIconButton? = null
    private var btnTogglePanel: GlassIconButton? = null
    private var btnTheme: GlassIconButton? = null
    private var capsuleTabs: GlassCapsuleTabBar? = null
    private var progressBar: GlassProgress? = null
    private var webContainer: FrameLayout? = null
    private var sidePanel: View? = null
    private var sidePanelContent: LinearLayout? = null
    private var watchTitle: TextView? = null
    private var findBar: View? = null
    private var findInput: EditText? = null
    private var findCount: TextView? = null
    private var errorPanel: View? = null
    private var errorIcon: ImageView? = null
    private var errorTitle: TextView? = null
    private var errorMessage: TextView? = null
    private var errorRetry: GlassButton? = null

    private var appliedSearchEngine: SearchEngine? = null
    private var appliedDesktopMode = false
    private var appliedBlockImages = false
    private var appliedZoom = false
    private var appliedSafeBrowsing = false
    private var appliedBlockCookies = false
    private var appliedWebsiteStorage = false
    private var appliedSaveFormData = false
    private var appliedWebDarkening = false
    private var appliedTextZoom = 0
    private var appliedResetVersion = 0

    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        var results: Array<Uri>? = null
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val data = result.data!!
            val clip = data.clipData
            if (clip != null && clip.itemCount > 0) {
                val uris = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                if (uris.isNotEmpty()) results = uris.toTypedArray()
            } else {
                data.data?.let { results = arrayOf(it) }
            }
        }
        filePathCallback?.onReceiveValue(results)
        filePathCallback = null
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Download progress still works without notifications when denied. */ }

    private fun applyAdaptiveProfile() {
        val profile = AdaptiveWindow.profileOf(this)
        AdaptiveWindow.applyProfile(findViewById(R.id.address_pill), 0, profile.addressBarHeightDp)
        AdaptiveWindow.applyProfile(findViewById(R.id.capsule_tabs), 0, profile.bottomBarHeightDp)
        AdaptiveWindow.applyProfile(findViewById(R.id.nav_rail), profile.navRailWidthDp, 0)
        AdaptiveWindow.applyProfile(findViewById(R.id.side_panel), profile.sidePanelWidthDp, 0)
        AdaptiveWindow.applyPadding(findViewById(R.id.top_bar), profile.horizontalPaddingDp)
    }

    private val libraryLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK || result.data == null) return@registerForActivityResult
        val url = result.data!!.getStringExtra(NavContracts.EXTRA_OPEN_URL) ?: return@registerForActivityResult
        val newTab = result.data!!.getBooleanExtra(NavContracts.EXTRA_OPEN_NEW_TAB, false)
        if (newTab) newTab(url, true) else navigateToUrl(url)
    }

    private val exportLibraryLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val count = LibraryBackupIO.exportToUri(this, database, uri)
            IosToast.show(this, getString(R.string.toast_library_exported, count))
        } catch (_: IOException) {
            IosToast.show(this, R.string.toast_library_invalid)
        } catch (_: SecurityException) {
            IosToast.show(this, R.string.toast_library_invalid)
        }
    }

    private val importLibraryLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val count = LibraryBackupIO.importFromUri(this, database, uri)
            if (count == null) {
                IosToast.show(this, R.string.toast_library_invalid)
                return@registerForActivityResult
            }
            IosToast.show(this, getString(R.string.toast_library_imported, count))
            current?.let { tab -> if (tab.home) loadInto(tab, UrlUtils.HOME) }
            renderSidePanel()
        } catch (_: IOException) {
            IosToast.show(this, R.string.toast_library_invalid)
        } catch (_: SecurityException) {
            IosToast.show(this, R.string.toast_library_invalid)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        database = BrowserDatabase.getInstance(this)

        watchLayout = UiUtils.isWatch(this)
        setContentView(if (watchLayout) R.layout.activity_main_watch else R.layout.activity_main)
        root = findViewById(R.id.root)
        root?.let { AdaptiveWindow.apply(this, it) }

        bindViews()
        applyAdaptiveProfile()
        setupListeners()
        syncThemeIcon()
        setupSuggestions()
        initPreferenceSnapshot()
        updateIncognitoUi()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goBack()
        })

        // GDPR / ePrivacy: no WebView storage, network update check or system permission
        // request may happen before explicit, informed consent has been recorded.
        if (ConsentStore(this).hasValidConsent()) {
            prefs.syncConsent()
            initPreferenceSnapshot()
            initializeAfterConsent()
        } else {
            prefs.syncConsent()
            startActivity(Intent(this, ConsentActivity::class.java))
        }
    }

    private fun initializeAfterConsent() {
        if (initialized) return
        initialized = true
        requestNotificationPermissionIfAllowed()
        openSavedTabs(extractWebUrl(intent))
        handleShortcutIntent(intent)
        appliedNightMode = UiUtils.isNightMode(this)
        ShortcutHelper.publish(this)
        if (prefs.autoCheckUpdates() && hasNetwork()) checkForUpdates(false)
    }

    private fun requestNotificationPermissionIfAllowed() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (!prefs.notificationsAllowed() || notificationPromptShown) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED
        ) return
        notificationPromptShown = true
        GlassDialog.Builder(this)
            .title(R.string.consent_notification_permission_title)
            .message(R.string.consent_notification_permission_message)
            .negativeButton(R.string.action_cancel)
            .positiveButton(R.string.action_allow) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            .show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!initialized) return
        if (handleShortcutIntent(intent)) return
        val url = extractWebUrl(intent)
        if (url != null) {
            if (tabs.size >= MAX_TABS) navigateToUrl(url) else newTab(url, true)
        }
    }

    override fun onStart() {
        super.onStart()
        current?.webView?.onResume()
    }

    override fun onResume() {
        super.onResume()
        if (!initialized) {
            if (ConsentStore(this).hasValidConsent()) {
                prefs.syncConsent()
                initPreferenceSnapshot()
                initializeAfterConsent()
            } else return
        }
        prefs.syncConsent()
        UpdateController.resumePending(this, prefs)
        val night = UiUtils.isNightMode(this)
        UiUtils.syncSystemBars(this)
        syncThemeIcon()
        if (night != appliedNightMode) {
            appliedNightMode = night
            for (tab in tabs) {
                if (tab.home && !tab.destroyed) loadInto(tab, UrlUtils.HOME)
            }
        }
        applyPrefsIfChanged()
        updateUiForCurrentTab()
        renderSidePanel()
        refreshTabsSheet()
        requestNotificationPermissionIfAllowed()
    }

    override fun onPause() {
        super.onPause()
        saveTabs()
        CookieManager.getInstance().flush()
    }

    override fun onStop() {
        super.onStop()
        for (tab in tabs) tab.webView.onPause()
        saveTabs()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        tabsSheet?.dismiss()
        tabsSheet = null
        filePathCallback?.onReceiveValue(null)
        filePathCallback = null
        for (tab in tabs) {
            if (tab.webView.parent === webContainer) webContainer?.removeView(tab.webView)
            tab.destroy()
        }
        tabs.clear()
        current = null
        super.onDestroy()
    }

    // ---------------------------------------------------------------------------------------
    // Keyboard shortcuts (1.3.0)
    // ---------------------------------------------------------------------------------------

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && !event.isLongPress) {
            val action = KeyboardShortcuts.resolve(
                event.keyCode, event.isCtrlPressed, event.isAltPressed,
                event.isShiftPressed, event.isMetaPressed
            )
            if (action != KeyboardShortcuts.Action.NONE) {
                when (action) {
                    KeyboardShortcuts.Action.NEW_TAB -> newTab(UrlUtils.HOME, true)
                    KeyboardShortcuts.Action.CLOSE_TAB -> current?.let { closeTab(it) }
                    KeyboardShortcuts.Action.FOCUS_ADDRESS -> focusAddressBar()
                    KeyboardShortcuts.Action.FIND -> showFindBar()
                    KeyboardShortcuts.Action.RELOAD -> reloadCurrent()
                    KeyboardShortcuts.Action.BACK -> goBack()
                    KeyboardShortcuts.Action.FORWARD -> goForward()
                    KeyboardShortcuts.Action.ESCAPE -> if (findBarVisible) hideFindBar()
                    else -> return super.dispatchKeyEvent(event)
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    // ---------------------------------------------------------------------------------------
    // View binding and listeners
    // ---------------------------------------------------------------------------------------

    private fun bindViews() {
        urlBar = findViewById(R.id.url_bar)
        urlIcon = findViewById(R.id.url_icon)
        btnRefresh = findViewById(R.id.btn_refresh)
        incognitoBanner = findViewById(R.id.incognito_banner)
        btnExitIncognito = findViewById(R.id.btn_exit_incognito)
        btnStar = findViewById(R.id.btn_star)
        btnMore = findViewById(R.id.btn_more)
        btnBack = findViewById(R.id.btn_back)
        btnForward = findViewById(R.id.btn_forward)
        btnHome = findViewById(R.id.btn_home)
        btnTabs = findViewById(R.id.btn_tabs)
        btnLibrary = findViewById(R.id.btn_library)
        btnSettings = findViewById(R.id.btn_settings)
        btnTogglePanel = findViewById(R.id.btn_toggle_panel)
        btnTheme = findViewById(R.id.btn_theme)
        capsuleTabs = findViewById(R.id.capsule_tabs)
        progressBar = findViewById(R.id.progress_bar)
        webContainer = findViewById(R.id.web_container)
        sidePanel = findViewById(R.id.side_panel)
        sidePanelContent = findViewById(R.id.side_panel_content)
        watchTitle = findViewById(R.id.watch_title)
        findBar = findViewById(R.id.find_bar)
        findInput = findViewById(R.id.find_input)
        findCount = findViewById(R.id.find_count)
        errorPanel = findViewById(R.id.error_panel)
        errorIcon = findViewById(R.id.error_icon)
        errorTitle = findViewById(R.id.error_title)
        errorMessage = findViewById(R.id.error_message)
        errorRetry = findViewById(R.id.error_retry)
        if (watchLayout && errorPanel is LinearLayout) {
            tuneErrorPanelForWatch(errorPanel as LinearLayout)
        }
    }

    private fun tuneErrorPanelForWatch(panel: LinearLayout) {
        panel.setPadding(UiUtils.dp(this, 8f), UiUtils.dp(this, 8f), UiUtils.dp(this, 8f), UiUtils.dp(this, 8f))
        errorIcon?.visibility = View.GONE
        errorTitle?.textSize = 14f
        errorMessage?.textSize = 11f
        errorMessage?.maxLines = 3
        errorRetry?.textSize = 12f
        (errorTitle?.layoutParams as? LinearLayout.LayoutParams)?.let {
            it.topMargin = 0
            errorTitle?.layoutParams = it
        }
        (errorMessage?.layoutParams as? LinearLayout.LayoutParams)?.let {
            it.topMargin = UiUtils.dp(this, 2f)
            errorMessage?.layoutParams = it
        }
        (errorRetry?.layoutParams as? LinearLayout.LayoutParams)?.let {
            it.topMargin = UiUtils.dp(this, 8f)
            errorRetry?.layoutParams = it
        }
    }

    private fun setupListeners() {
        btnBack?.setOnClickListener { goBack() }
        btnForward?.setOnClickListener { goForward() }
        btnTabs?.setOnClickListener { showTabsSheet() }
        btnMore?.setOnClickListener { showMoreMenu(it) }
        btnRefresh?.setOnClickListener { reloadCurrent() }
        urlIcon?.setOnClickListener { showSiteInfo() }
        btnExitIncognito?.setOnClickListener { exitIncognito() }
        btnBack?.setOnLongClickListener { showNavigationHistory(true) }
        btnForward?.setOnLongClickListener { showNavigationHistory(false) }
        btnHome?.setOnClickListener { navigateToUrl(UrlUtils.HOME) }
        btnLibrary?.setOnClickListener { openLibrary(NavContracts.TAB_BOOKMARKS) }
        btnSettings?.setOnClickListener { startActivity(Navigator.settingsIntent(this)) }
        btnTogglePanel?.setOnClickListener { toggleSidePanel() }
        btnStar?.setOnClickListener { toggleBookmark() }
        btnTheme?.setOnClickListener { toggleThemeMode() }
        capsuleTabs?.setTabs(listOf(
            GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_home, getString(R.string.tab_home)),
            GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_shield, getString(R.string.tab_privacy)),
            GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_layers, getString(R.string.tab_tabs)),
            GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_grid, getString(R.string.tab_settings))
        ))
        capsuleTabs?.onTabSelected = { index ->
            when (index) {
                0 -> navigateToUrl(UrlUtils.HOME)
                1 -> showPrivacyReport()
                2 -> showTabsSheet()
                3 -> startActivity(Navigator.settingsIntent(this))
            }
        }
        capsuleTabs?.onTabReselected = { index -> if (index == 0) reloadCurrent() }
        capsuleTabs?.let { tabs -> tabs.onTabLongPressed = { index -> showQuickActions(tabs, index) } }
        watchTitle?.setOnClickListener { showWatchUrlDialog() }
        errorRetry?.setOnClickListener { retryCurrentError() }
        findViewById<View>(R.id.side_all)?.setOnClickListener { openLibrary(NavContracts.TAB_BOOKMARKS) }
        findBar?.let { setupFindBar() }

        urlBar?.setOnEditorActionListener { _, actionId, event ->
            val enter = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER &&
                event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_SEND || enter
            ) {
                submitAddressBar()
                true
            } else false
        }
        urlBar?.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                current?.let { tab -> if (!tab.home) urlBar?.setText(tab.url) }
                refreshSuggestions("")
                urlBar?.post { urlBar?.selectAll() }
            } else {
                updateUrlBar()
            }
        }
        urlBar?.setOnLongClickListener { showAddressBarMenu(it); true }
    }

    private fun showAddressBarMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, R.string.action_copy_url)
        popup.menu.add(0, 2, 1, R.string.action_paste_go)
        popup.menu.add(0, 3, 2, R.string.action_find)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> copyCurrentLink()
                2 -> pasteAndGo()
                3 -> showFindBar()
            }
            true
        }
        popup.show()
    }

    private fun showQuickActions(anchor: View, index: Int) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add(0, 1, 0, R.string.action_new_tab)
        popup.menu.add(0, 2, 1, R.string.action_new_incognito_tab)
        popup.menu.add(0, 3, 2, R.string.quick_close_all_tabs)
        popup.menu.add(0, 4, 3, R.string.quick_downloads)
        popup.menu.add(0, 5, 4, R.string.action_check_update)
        if (hasShareablePage()) popup.menu.add(0, 6, 5, R.string.action_read_later)
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> newTab(UrlUtils.HOME, true)
                2 -> if (!incognito) enterIncognito() else newTab(UrlUtils.HOME, true)
                3 -> tabs.toList().forEach { closeTab(it) }
                4 -> openDownloads()
                5 -> checkForUpdates(true)
                6 -> addToReadingList()
            }
            capsuleTabs?.setSelectedTabPosition(index, false)
            true
        }
        popup.show()
    }

    private fun openDownloads() {
        try {
            startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        } catch (_: ActivityNotFoundException) {
            IosToast.show(this, R.string.toast_no_app)
        }
    }

    private fun shareScreenshot() {
        val web = current?.webView
        if (web == null || web.width <= 0 || web.height <= 0) {
            IosToast.show(this, R.string.toast_screenshot_failed)
            return
        }
        val bitmap = try {
            Bitmap.createBitmap(web.width, web.height, Bitmap.Config.ARGB_8888).also { web.draw(Canvas(it)) }
        } catch (_: Exception) {
            IosToast.show(this, R.string.toast_screenshot_failed)
            return
        }
        val dir = File(filesDir, "downloads").apply { if (!exists()) mkdirs() }
        val file = File(dir, "qingzhou-screenshot-${System.currentTimeMillis()}.png")
        Thread {
            try {
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 92, it) }
                val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    try {
                        startActivity(Intent.createChooser(intent, getString(R.string.action_screenshot)))
                    } catch (_: Exception) {
                        IosToast.show(this, R.string.toast_screenshot_failed)
                    }
                }
            } catch (_: Exception) {
                runOnUiThread { IosToast.show(this, R.string.toast_screenshot_failed) }
            }
        }.start()
    }

    private fun setupFindBar() {
        findViewById<View>(R.id.find_close)?.setOnClickListener { hideFindBar() }
        findViewById<View>(R.id.find_prev)?.setOnClickListener { findNext(false) }
        findViewById<View>(R.id.find_next)?.setOnClickListener { findNext(true) }
        findInput?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (!findBarVisible || current == null) return
                val query = s?.toString()?.trim().orEmpty()
                if (query.isEmpty()) {
                    current?.webView?.clearMatches()
                    findCount?.text = ""
                } else {
                    current?.webView?.findAllAsync(query)
                }
            }
        })
        findInput?.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                findNext(true)
                true
            } else false
        }
    }

    private fun setupSuggestions() {
        val bar = urlBar ?: return
        suggestionAdapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, ArrayList<String>())
        bar.setAdapter(suggestionAdapter)
        bar.setOnItemClickListener { parent, _, position, _ ->
            val chosen = parent.getItemAtPosition(position) as? String ?: return@setOnItemClickListener
            val target = suggestionTargets[chosen] ?: return@setOnItemClickListener
            bar.clearFocus()
            hideKeyboard(bar)
            navigateToUrl(target)
        }
        bar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refreshSuggestions(s?.toString().orEmpty())
        })
    }

    private fun refreshSuggestions(input: String?) {
        val adapter = suggestionAdapter ?: return
        suggestionTargets.clear()
        val suggestions = ArrayList<String>()
        val raw = input?.trim().orEmpty()
        val query = raw.lowercase(Locale.ROOT)
        val seen = HashSet<String>()

        if (query.isNotEmpty()) {
            val normalized = UrlUtils.normalizeInput(raw, prefs.searchEngine())
            if (normalized != null && !UrlUtils.isWebUrl(raw)) {
                val label = getString(R.string.settings_search_engine) + " · " + raw
                suggestions.add(label)
                suggestionTargets[label] = normalized
            }
        }
        for (bookmark in database.recentBookmarks(30)) {
            if (suggestions.size >= 7) break
            val title = bookmark.title.trim().ifEmpty { UrlUtils.fallbackTitle(bookmark.url) }
            if (query.isNotEmpty() && !title.lowercase(Locale.ROOT).contains(query) &&
                !bookmark.url.lowercase(Locale.ROOT).contains(query)
            ) continue
            if (!seen.add(bookmark.url)) continue
            val label = "$title · ${UrlUtils.prettyUrl(bookmark.url)}"
            suggestions.add(label)
            suggestionTargets[label] = bookmark.url
        }
        for (history in database.recentHistory(60)) {
            if (suggestions.size >= 7) break
            val title = history.title.trim().ifEmpty { UrlUtils.fallbackTitle(history.url) }
            if (query.isNotEmpty() && !title.lowercase(Locale.ROOT).contains(query) &&
                !history.url.lowercase(Locale.ROOT).contains(query)
            ) continue
            if (!seen.add(history.url)) continue
            val label = "$title · ${UrlUtils.prettyUrl(history.url)}"
            suggestions.add(label)
            suggestionTargets[label] = history.url
        }
        adapter.clear()
        adapter.addAll(suggestions)
        adapter.notifyDataSetChanged()
    }

    private fun handleShortcutIntent(intent: Intent?): Boolean {
        when (intent?.action) {
            ACTION_NEW_TAB -> newTab(UrlUtils.HOME, true)
            ACTION_OPEN_LIBRARY -> openLibrary(NavContracts.TAB_BOOKMARKS)
            ACTION_OPEN_SETTINGS -> startActivity(Navigator.settingsIntent(this))
            else -> return false
        }
        return true
    }

    private fun initPreferenceSnapshot() {
        appliedSearchEngine = prefs.searchEngine()
        appliedDesktopMode = prefs.desktopMode()
        appliedBlockImages = prefs.blockImages()
        appliedZoom = prefs.zoomEnabled()
        appliedSafeBrowsing = prefs.safeBrowsing()
        appliedBlockCookies = prefs.blockThirdPartyCookies()
        appliedWebsiteStorage = prefs.websiteStorage()
        appliedSaveFormData = prefs.saveFormData()
        appliedWebDarkening = prefs.webDarkening()
        appliedTextZoom = prefs.textZoomPercent()
        appliedResetVersion = prefs.dataResetVersion() - if (prefs.dataResetPending()) 1 else 0
    }

    private fun applyPrefsIfChanged() {
        if (current == null && tabs.isEmpty()) {
            initPreferenceSnapshot()
            return
        }
        var reloadNeeded = false
        val engine = prefs.searchEngine()
        if (engine != appliedSearchEngine) {
            appliedSearchEngine = engine
            current?.let { if (it.home) loadInto(it, UrlUtils.HOME) }
        }
        val desktop = prefs.desktopMode()
        if (desktop != appliedDesktopMode) {
            appliedDesktopMode = desktop
            for (tab in tabs) {
                tab.webView.settings.userAgentString =
                    if (desktop) UrlUtils.DESKTOP_USER_AGENT else baseUserAgent
            }
            reloadNeeded = true
        }
        val blockImages = prefs.blockImages()
        if (blockImages != appliedBlockImages) {
            appliedBlockImages = blockImages
            for (tab in tabs) tab.webView.settings.blockNetworkImage = blockImages
            reloadNeeded = true
        }
        val zoom = prefs.zoomEnabled()
        if (zoom != appliedZoom) {
            appliedZoom = zoom
            for (tab in tabs) {
                tab.webView.settings.setSupportZoom(zoom)
                tab.webView.settings.builtInZoomControls = zoom
            }
        }
        val safeBrowsing = prefs.safeBrowsing()
        if (safeBrowsing != appliedSafeBrowsing) {
            appliedSafeBrowsing = safeBrowsing
            for (tab in tabs) tab.webView.settings.safeBrowsingEnabled = safeBrowsing
        }
        val cookies = prefs.blockThirdPartyCookies()
        if (cookies != appliedBlockCookies) {
            appliedBlockCookies = cookies
            for (tab in tabs) WebViewConfigurator.applyCookies(tab.webView, prefs, incognito)
            reloadNeeded = true
        }
        val websiteStorage = prefs.websiteStorage()
        if (websiteStorage != appliedWebsiteStorage) {
            appliedWebsiteStorage = websiteStorage
            for (tab in tabs) {
                tab.webView.settings.domStorageEnabled = websiteStorage
                tab.webView.settings.databaseEnabled = websiteStorage
                tab.webView.settings.saveFormData = prefs.saveFormData() && websiteStorage
                WebViewConfigurator.applyCookies(tab.webView, prefs, incognito)
            }
            if (!websiteStorage) {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
            }
            reloadNeeded = true
        }
        val saveFormData = prefs.saveFormData() && websiteStorage
        if (saveFormData != appliedSaveFormData) {
            appliedSaveFormData = saveFormData
            for (tab in tabs) tab.webView.settings.saveFormData = saveFormData
        }
        val webDarkening = prefs.webDarkening()
        if (webDarkening != appliedWebDarkening) {
            appliedWebDarkening = webDarkening
            for (tab in tabs) WebViewConfigurator.applyPreferences(tab.webView, prefs, incognito, baseUserAgent)
            reloadNeeded = true
        }
        val textZoom = prefs.textZoomPercent()
        if (textZoom != appliedTextZoom) {
            appliedTextZoom = textZoom
            for (tab in tabs) tab.webView.settings.textZoom = textZoom
        }
        val resetVersion = prefs.dataResetVersion()
        if (resetVersion != appliedResetVersion) {
            appliedResetVersion = resetVersion
            prefs.setDataResetPending(false)
            for (tab in tabs) {
                tab.webView.clearCache(true)
                tab.webView.clearHistory()
                tab.webView.clearFormData()
                tab.webView.clearMatches()
            }
            current?.let { tab ->
                when {
                    tab.home -> loadInto(tab, UrlUtils.HOME)
                    tab.error != null -> loadInto(tab, tab.error!!.failedUrl)
                    else -> tab.webView.reload()
                }
            }
        } else if (reloadNeeded) {
            reloadCurrent()
        }
    }

    // ---------------------------------------------------------------------------------------
    // Tab lifecycle
    // ---------------------------------------------------------------------------------------

    private fun extractWebUrl(intent: Intent?): String? {
        if (intent == null || Intent.ACTION_VIEW != intent.action) return null
        val value = intent.data?.toString() ?: return null
        return if (UrlUtils.isWebUrl(value)) value else null
    }

    private fun openSavedTabs(launchUrl: String?) {
        var firstUrl = launchUrl
        val state = TabStore.deserialize(prefs.tabsState())
        if (state.tabs.isEmpty()) {
            val tab = createTab(firstUrl ?: UrlUtils.HOME, null)
            tabs.add(tab)
            selectTab(tab, true)
            firstUrl = null
        } else {
            for (snapshot in state.tabs) tabs.add(createTab(snapshot.url, snapshot.title))
            val index = state.activeIndex.coerceIn(0, tabs.size - 1)
            selectTab(tabs[index], true)
        }
        updateTabCountBadge()
        if (firstUrl != null) {
            if (tabs.size >= MAX_TABS) navigateToUrl(firstUrl) else newTab(firstUrl, true)
        }
    }

    private fun createTab(url: String?, title: String?): BrowserTab {
        val web = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundResource(com.siyang.qingzhou.core.design.R.drawable.bg_glass_canvas)
        }
        val tab = BrowserTab(nextTabId++, web, url ?: UrlUtils.HOME, title)
        configureWebView(web, tab)
        return tab
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(web: WebView, tab: BrowserTab) {
        baseUserAgent = WebViewConfigurator.configure(web, prefs, incognito, baseUserAgent)
        web.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            handleDownload(url, userAgent, contentDisposition, mimetype)
        }
        web.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            if (tab === current && findBarVisible) updateFindCount(activeMatchOrdinal, numberOfMatches)
        }
        PullToRefresh(web, progressBar, enabled = {
            tab === current && !tab.home && !tab.reader
        }) {
            IosToast.show(this, R.string.toast_pull_refresh)
            reloadCurrent()
        }
        web.setOnLongClickListener {
            val result = web.hitTestResult
            if (tab === current && result != null && result.type != WebView.HitTestResult.UNKNOWN_TYPE) {
                handleLongClick(result)
                true
            } else false
        }
        web.webViewClient = TabWebViewClient(tab)
        web.webChromeClient = TabChromeClient(tab)
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)
    }

    private fun newTab(url: String?, select: Boolean): BrowserTab? {
        if (tabs.size >= MAX_TABS) {
            IosToast.show(this, getString(R.string.max_tabs_reached, MAX_TABS))
            return null
        }
        val tab = createTab(url ?: UrlUtils.HOME, null)
        tabs.add(tab)
        updateTabCountBadge()
        if (select) selectTab(tab, true)
        persistTabs()
        refreshTabsSheet()
        return tab
    }

    /** Creates a blank, already-loaded tab used as the target of a user-gesture popup window. */
    private fun createPopupTab(): BrowserTab? {
        if (tabs.size >= MAX_TABS) {
            IosToast.show(this, getString(R.string.max_tabs_reached, MAX_TABS))
            return null
        }
        val tab = createTab("about:blank", null)
        tab.loaded = true
        tab.pendingUrl = null
        tab.url = "about:blank"
        tab.forceTitle("新标签页")
        tabs.add(tab)
        updateTabCountBadge()
        return tab
    }

    private fun selectTab(tab: BrowserTab?, loadIfNeeded: Boolean) {
        if (tab == null) return
        if (tab !== current) {
            dismissFindBar(true)
            val previous = current
            current?.webView?.onPause()
            current = tab
            MotionUtils.crossfade(webContainer, previous?.webView, tab.webView)
            tab.webView.onResume()
        }
        if (loadIfNeeded) loadIfNeeded(tab)
        updateUiForCurrentTab()
        refreshTabsSheet()
        persistTabs()
    }

    private fun loadIfNeeded(tab: BrowserTab) {
        if (tab.loaded || tab.destroyed) return
        val url = tab.pendingUrl ?: UrlUtils.HOME
        tab.pendingUrl = null
        tab.loaded = true
        loadInto(tab, url)
    }

    private fun loadInto(tab: BrowserTab?, url: String?) {
        if (tab == null || tab.destroyed) return
        val target = if (url.isNullOrBlank()) UrlUtils.HOME else url
        tab.error = null
        tab.loaded = true
        tab.pendingUrl = null
        tab.reader = false
        tab.readerOriginUrl = null
        tab.url = if (UrlUtils.isHomeUrl(target)) UrlUtils.HOME else target
        if (tab === current) hideError()
        if (tab.home) {
            tab.webView.loadDataWithBaseURL(UrlUtils.HOME, buildHomeHtml(), "text/html", "utf-8", null)
        } else {
            tab.webView.loadUrl(tab.url)
        }
        if (tab === current) updateUiForCurrentTab()
    }

    private fun buildHomeHtml(): String {
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val greeting = getString(when {
            hour < 12 -> R.string.greeting_morning
            hour < 18 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        })
        val timeText = String.format(Locale.ROOT, "%02d:%02d", hour, now.get(Calendar.MINUTE))
        return HomePage.build(
            prefs.searchEngine(), database.recentBookmarks(6), UiUtils.isNightMode(this),
            prefs.blockedRequests(), prefs.httpsUpgrades(), database.getReadingItems().size,
            timeText, greeting
        )
    }

    private fun closeTab(tab: BrowserTab?) {
        if (tab == null) return
        val index = tabs.indexOf(tab)
        if (index < 0) return
        val wasCurrent = tab === current
        if (wasCurrent) dismissFindBar(true)
        tabs.remove(tab)
        if (tab.webView.parent === webContainer) webContainer?.removeView(tab.webView)
        tab.destroy()
        if (wasCurrent) {
            current = null
            if (tabs.isEmpty()) {
                val home = createTab(UrlUtils.HOME, null)
                tabs.add(home)
                selectTab(home, true)
            } else {
                selectTab(tabs[index.coerceAtMost(tabs.size - 1)], true)
            }
        }
        updateTabCountBadge()
        persistTabs()
        refreshTabsSheet()
    }

    private fun handleRendererGone(tab: BrowserTab): Boolean {
        val index = tabs.indexOf(tab)
        if (index < 0) return true
        val wasCurrent = tab === current
        tabs.remove(tab)
        if (tab.webView.parent === webContainer) webContainer?.removeView(tab.webView)
        tab.destroy()
        if (wasCurrent) {
            current = null
            IosToast.show(this, R.string.toast_renderer_recovered)
            if (tabs.isEmpty()) {
                val home = createTab(UrlUtils.HOME, null)
                tabs.add(home)
                selectTab(home, true)
            } else {
                selectTab(tabs[index.coerceAtMost(tabs.size - 1)], true)
            }
        }
        updateTabCountBadge()
        persistTabs()
        refreshTabsSheet()
        return true
    }

    private fun persistTabs() = saveTabs()

    private fun saveTabs() {
        if (incognito) return
        if (tabs.isEmpty()) {
            prefs.setTabsState("")
            return
        }
        val snapshots = ArrayList<TabStore.Snapshot>()
        var active = 0
        for (i in tabs.indices) {
            val tab = tabs[i]
            if (tab === current) active = i
            var url = tab.url
            when {
                tab.home || url.isBlank() || url.equals("about:blank", ignoreCase = true) ->
                    url = UrlUtils.HOME
                tab.error != null && !UrlUtils.isHomeUrl(tab.error!!.failedUrl) ->
                    url = tab.error!!.failedUrl
            }
            snapshots.add(TabStore.Snapshot(url, tab.displayTitle()))
        }
        prefs.setTabsState(TabStore.serialize(snapshots, active))
    }

    // ---------------------------------------------------------------------------------------
    // UI updates
    // ---------------------------------------------------------------------------------------

    private fun updateUiForCurrentTab() {
        val tab = current ?: return
        updateUrlBar()
        updateUrlIcon()
        updateNavButtons()
        updateBookmarkUi()
        updateTabCountBadge()
        // Only the start page owns the home highlight; never reset the user's selected
        // capsule entry on every resume (e.g. after returning from the tabs sheet).
        if (tab.home) capsuleTabs?.setSelectedTabPosition(0, animate = false)
        watchTitle?.text = tab.displayTitle()
        if (tab.error != null) showError(tab.error!!) else hideError()
    }

    private fun updateUrlBar() {
        val bar = urlBar ?: return
        val tab = current ?: return
        if (bar.hasFocus()) return
        bar.setText(if (tab.home) "" else UrlUtils.prettyUrl(tab.url))
    }

    private fun updateUrlIcon() {
        val icon = urlIcon ?: return
        val tab = current
        val (iconRes, colorAttr) = when {
            tab == null || tab.home -> R.drawable.ic_search to com.google.android.material.R.attr.colorOnSurfaceVariant
            UrlUtils.isHttps(tab.url) -> R.drawable.ic_lock to androidx.appcompat.R.attr.colorPrimary
            else -> R.drawable.ic_globe to com.google.android.material.R.attr.colorOnSurfaceVariant
        }
        icon.setImageResource(iconRes)
        icon.imageTintList = ColorStateList.valueOf(MaterialColors.getColor(icon, colorAttr))
    }

    private fun updateNavButtons() {
        val canBack = current?.loaded == true && current?.webView?.canGoBack() == true
        val canForward = current?.loaded == true && current?.webView?.canGoForward() == true
        btnBack?.isEnabled = canBack
        btnBack?.alpha = if (canBack) 1f else 0.35f
        btnForward?.isEnabled = canForward
        btnForward?.alpha = if (canForward) 1f else 0.35f
    }

    private fun updateBookmarkUi(animate: Boolean = false) {
        val star = btnStar ?: return
        val tab = current
        val marked = tab != null && !tab.home && UrlUtils.isWebUrl(tab.url) && database.isBookmarked(tab.url)
        star.setImageResource(if (marked) R.drawable.ic_star_filled else R.drawable.ic_star)
        star.contentDescription = getString(if (marked) R.string.bookmark_remove else R.string.bookmark_add)
        val colorAttr = if (marked) androidx.appcompat.R.attr.colorPrimary
        else com.google.android.material.R.attr.colorOnSurfaceVariant
        star.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(star, colorAttr)))
        if (animate) MotionUtils.pulse(star)
    }

    private fun updateTabCountBadge(animate: Boolean = false) {
        val count = tabs.size
        capsuleTabs?.setBadge(count, 2)
        btnTabs?.contentDescription = getString(R.string.tabs_title, count)
    }

    private fun showError(error: BrowserTab.PageError) {
        val panel = errorPanel ?: return
        errorTitle?.text = error.title
        errorMessage?.text = error.message
        errorIcon?.visibility = View.VISIBLE
        if (panel.visibility != View.VISIBLE) MotionUtils.showPanel(panel, fromBottom = true, offsetDp = 12f)
    }

    private fun hideError() {
        errorPanel?.let { panel ->
            if (panel.visibility == View.VISIBLE) MotionUtils.hidePanel(panel)
        }
    }

    private fun retryCurrentError() {
        val tab = current ?: return
        val failed = tab.error?.failedUrl ?: tab.url
        tab.error = null
        hideError()
        loadInto(tab, if (failed.isNullOrBlank() || UrlUtils.isHomeUrl(failed)) UrlUtils.HOME else failed)
    }

    private fun toggleSidePanel() {
        val panel = sidePanel ?: return
        val show = panel.visibility != View.VISIBLE
        if (show) {
            // Make the panel visible before rendering: renderSidePanel() skips GONE containers.
            panel.visibility = View.VISIBLE
            renderSidePanel()
            MotionUtils.showPanelHorizontal(panel, fromEnd = true, offsetDp = 24f)
            btnTogglePanel?.alpha = 1f
        } else {
            MotionUtils.hidePanelHorizontal(panel, toEnd = true) {}
            btnTogglePanel?.alpha = 0.5f
        }
    }

    private fun renderSidePanel() {
        val content = sidePanelContent ?: return
        val panel = sidePanel ?: return
        if (panel.visibility != View.VISIBLE) return
        content.removeAllViews()
        val bookmarks = database.recentBookmarks(5)
        val history = database.recentHistory(6)
        if (bookmarks.isEmpty() && history.isEmpty()) {
            val empty = TextView(this).apply {
                setText(R.string.side_empty)
                textSize = 13f
                setTextColor(MaterialColors.getColor(content, com.google.android.material.R.attr.colorOnSurfaceVariant))
                val pad = UiUtils.dp(this@MainActivity, 8f)
                setPadding(pad, UiUtils.dp(this@MainActivity, 16f), pad, pad)
            }
            content.addView(empty)
            return
        }
        val inflater = LayoutInflater.from(this)
        if (bookmarks.isNotEmpty()) {
            addSideHeader(getString(R.string.side_bookmarks))
            for (bookmark in bookmarks) {
                val title = bookmark.title.trim().ifEmpty { UrlUtils.fallbackTitle(bookmark.url) }
                addSideLink(inflater, R.drawable.ic_bookmark, title, bookmark.url)
            }
        }
        if (history.isNotEmpty()) {
            addSideHeader(getString(R.string.side_recent))
            for (item in history) {
                val title = item.title.trim().ifEmpty { UrlUtils.fallbackTitle(item.url) }
                addSideLink(inflater, R.drawable.ic_history, title, item.url)
            }
        }
    }

    private fun addSideHeader(text: String) {
        val content = sidePanelContent ?: return
        val header = TextView(this).apply {
            this.text = text
            textSize = 13f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(MaterialColors.getColor(content, androidx.appcompat.R.attr.colorPrimary))
            val padH = UiUtils.dp(this@MainActivity, 8f)
            setPadding(padH, UiUtils.dp(this@MainActivity, 12f), padH, UiUtils.dp(this@MainActivity, 4f))
        }
        content.addView(header)
    }

    private fun addSideLink(inflater: LayoutInflater, iconRes: Int, title: String, url: String) {
        val content = sidePanelContent ?: return
        val row = inflater.inflate(R.layout.item_side_link, content, false)
        row.findViewById<ImageView>(R.id.side_icon).setImageResource(iconRes)
        row.findViewById<TextView>(R.id.side_title).text = title
        row.findViewById<TextView>(R.id.side_url).text = UrlUtils.prettyUrl(url)
        row.setOnClickListener { navigateToUrl(url) }
        content.addView(row)
    }

    // ---------------------------------------------------------------------------------------
    // Navigation and address bar
    // ---------------------------------------------------------------------------------------

    private fun submitAddressBar() {
        val bar = urlBar ?: return
        val normalized = UrlUtils.normalizeInput(bar.text.toString(), prefs.searchEngine())
        if (normalized == null) {
            IosToast.show(this, R.string.toast_url_empty)
            return
        }
        bar.clearFocus()
        hideKeyboard(bar)
        navigateToUrl(normalized)
    }

    private fun navigateToUrl(url: String?) {
        if (url == null) return
        val tab = current
        if (tab == null) newTab(url, true) else loadInto(tab, url)
    }

    private fun focusAddressBar() {
        val bar = urlBar ?: return
        bar.requestFocus()
        bar.setSelection(bar.text?.length ?: 0)
    }

    /** 1.3.0: paste a URL or search query from the clipboard and navigate safely. */
    private fun pasteAndGo() {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
        if (raw.isEmpty()) {
            IosToast.show(this, R.string.toast_clipboard_empty)
            return
        }
        val normalized = UrlUtils.normalizeInput(raw, prefs.searchEngine())
        if (normalized == null) {
            IosToast.show(this, R.string.toast_url_empty)
            return
        }
        if (UrlUtils.hasScheme(raw) && !UrlUtils.isWebUrl(normalized)) {
            IosToast.show(this, R.string.toast_paste_blocked)
            return
        }
        navigateToUrl(normalized)
    }

    private fun goBack() {
        if (findBarVisible) {
            hideFindBar()
            return
        }
        if (current?.loaded == true && current?.webView?.canGoBack() == true) {
            hideError()
            current?.webView?.goBack()
            return
        }
        finish()
    }

    private fun goForward() {
        if (current?.loaded == true && current?.webView?.canGoForward() == true) {
            hideError()
            current?.webView?.goForward()
        }
    }

    private fun reloadCurrent() {
        val tab = current ?: return
        when {
            tab.error != null -> loadInto(tab, tab.error!!.failedUrl)
            tab.home || !UrlUtils.isWebUrl(tab.url) -> loadInto(tab, UrlUtils.HOME)
            else -> tab.webView.reload()
        }
    }

    private fun hideKeyboard(view: View?) {
        if (view == null) return
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun showWatchUrlDialog() {
        val input = EditText(this).apply {
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_GO
            setHint(R.string.home_hint)
            setText(if (current != null && current!!.home.not()) current!!.url else "")
            setSelectAllOnFocus(true)
        }
        val padH = UiUtils.dp(this, 20f)
        val container = FrameLayout(this).apply {
            setPadding(padH, UiUtils.dp(this@MainActivity, 8f), padH, 0)
            addView(input, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        val dialog = GlassDialog.Builder(this)
            .title(R.string.watch_dialog_title)
            .customView(container)
            .autoDismiss(false)
            .negativeButton(R.string.action_cancel)
            .positiveButton(R.string.action_go) { d ->
                val normalized = UrlUtils.normalizeInput(input.text.toString(), prefs.searchEngine())
                if (normalized == null) {
                    IosToast.show(this, R.string.toast_url_empty)
                    return@positiveButton
                }
                d.dismiss()
                navigateToUrl(normalized)
            }
            .show()
        input.requestFocus()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    }

    // ---------------------------------------------------------------------------------------
    // Overflow menu and page actions
    // ---------------------------------------------------------------------------------------

    private fun showMoreMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        popup.menuInflater.inflate(R.menu.menu_main, popup.menu)
        val menu = popup.menu
        menu.findItem(R.id.action_find)?.isVisible = findBar != null
        menu.findItem(R.id.action_desktop)?.isChecked = prefs.desktopMode()
        menu.findItem(R.id.action_incognito)?.isChecked = incognito
        menu.findItem(R.id.action_reader)?.setTitle(
            if (current?.reader == true) R.string.action_reader_exit else R.string.action_reader
        )
        menu.findItem(R.id.action_read_later)?.isVisible = hasShareablePage()
        menu.findItem(R.id.action_reader_font)?.isVisible = current?.reader == true
        menu.findItem(R.id.action_clear_site_data)?.isVisible = hasShareablePage()
        menu.findItem(R.id.action_copy_url)?.isVisible = hasShareablePage()
        menu.findItem(R.id.action_screenshot)?.isVisible = hasShareablePage()
        popup.setOnMenuItemClickListener { onMenuAction(it) }
        popup.show()
    }

    private fun onMenuAction(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_back_nav -> goBack()
            R.id.action_forward_nav -> goForward()
            R.id.action_theme -> toggleThemeMode()
            R.id.action_new_tab -> newTab(UrlUtils.HOME, true)
            R.id.action_new_incognito_tab -> if (!incognito) enterIncognito() else newTab(UrlUtils.HOME, true)
            R.id.action_incognito -> if (incognito) exitIncognito() else enterIncognito()
            R.id.action_reader -> toggleReaderMode()
            R.id.action_reader_font -> showReaderFontDialog()
            R.id.action_read_later -> addToReadingList()
            R.id.action_text_size -> showTextSizeDialog()
            R.id.action_print -> printCurrent()
            R.id.action_privacy_report -> showPrivacyReport()
            R.id.action_copy_link -> copyCurrentLink()
            R.id.action_copy_url -> copyCurrentLink()
            R.id.action_paste_go -> pasteAndGo()
            R.id.action_share -> shareCurrent()
            R.id.action_screenshot -> shareScreenshot()
            R.id.action_downloads -> openDownloads()
            R.id.action_open_external -> openCurrentExternally()
            R.id.action_find -> showFindBar()
            R.id.action_desktop -> { prefs.setDesktopMode(!prefs.desktopMode()); applyPrefsIfChanged() }
            R.id.action_refresh -> reloadCurrent()
            R.id.action_library -> openLibrary(NavContracts.TAB_BOOKMARKS)
            R.id.action_clear_site_data -> confirmClearSiteData()
            R.id.action_export_library -> exportLibrary()
            R.id.action_import_library -> importLibraryLauncher.launch(arrayOf("application/json", "text/plain"))
            R.id.action_check_update -> checkForUpdates(true)
            R.id.action_settings -> startActivity(Navigator.settingsIntent(this))
            R.id.action_about -> showAboutDialog()
            else -> return false
        }
        return true
    }

    private fun enterIncognito() {
        if (incognito) return
        saveTabs()
        destroyAllTabs()
        incognito = true
        httpsAttempts.clear()
        CookieManager.getInstance().setAcceptCookie(false)
        val tab = createTab(UrlUtils.HOME, null)
        tabs.add(tab)
        selectTab(tab, true)
        updateTabCountBadge()
        updateIncognitoUi()
        IosToast.show(this, R.string.toast_incognito_entered)
    }

    private fun exitIncognito() {
        if (!incognito) return
        destroyAllTabs()
        incognito = false
        val cookies = CookieManager.getInstance()
        cookies.removeAllCookies(null)
        cookies.flush()
        cookies.setAcceptCookie(true)
        WebStorage.getInstance().deleteAllData()
        WebViewDatabase.getInstance(this).apply {
            clearFormData()
            clearHttpAuthUsernamePassword()
        }
        applyPrefsIfChanged()
        openSavedTabs(null)
        updateIncognitoUi()
        IosToast.show(this, R.string.toast_incognito_exited)
    }

    private fun destroyAllTabs() {
        for (tab in tabs) {
            if (tab.webView.parent === webContainer) webContainer?.removeView(tab.webView)
            tab.destroy()
        }
        tabs.clear()
        current = null
    }

    private fun syncThemeIcon() {
        btnTheme?.setImageResource(
            if (UiUtils.isNightMode(this)) R.drawable.ic_moon else R.drawable.ic_sun
        )
        btnTheme?.contentDescription = getString(R.string.action_theme)
    }

    private fun toggleThemeMode() {
        val next = if (UiUtils.isNightMode(this)) 1 else 2
        prefs.setThemeMode(next)
        UiUtils.applyThemeMode(next)
        UiUtils.syncSystemBars(this)
        syncThemeIcon()
        IosToast.show(this, getString(if (next == 2) R.string.action_theme_dark else R.string.action_theme_light))
    }

    private fun updateIncognitoUi() {
        incognitoBanner?.let {
            if (incognito) {
                MotionUtils.showPanel(it, fromBottom = false, offsetDp = 10f)
            } else if (it.visibility == View.VISIBLE) {
                MotionUtils.hidePanel(it, toBottom = false) {}
            }
        }
        urlBar?.setHint(if (incognito) R.string.incognito_title else R.string.home_hint)
    }

    private fun toggleReaderMode() {
        val tab = current
        if (tab == null || tab.home || !UrlUtils.isWebUrl(tab.url)) {
            IosToast.show(this, R.string.reader_unavailable)
            return
        }
        if (tab.reader) {
            tab.readerOriginUrl?.let { loadInto(tab, it) }
            return
        }
        applyReaderMode(tab, tab.url, tab.displayTitle())
    }

    private fun applyReaderMode(tab: BrowserTab, origin: String, fallbackTitle: String) {
        tab.webView.evaluateJavascript("document.documentElement.outerHTML") { value ->
            if (isFinishing || isDestroyed || tab.destroyed || tab !== current) return@evaluateJavascript
            var html = ""
            if (!value.isNullOrEmpty() && value.length > 2) {
                try {
                    html = org.json.JSONObject("{\"v\":$value}").getString("v")
                } catch (_: Exception) {
                    html = ""
                }
            }
            if (html.length > 600000) html = html.substring(0, 600000)
            val readerHtml = ReaderMode.toReaderHtml(
                html, origin, UiUtils.isNightMode(this), prefs.readerScale()
            )
            if (readerHtml == null) {
                IosToast.show(this, R.string.reader_unavailable)
                return@evaluateJavascript
            }
            tab.reader = true
            tab.readerOriginUrl = origin
            tab.error = null
            tab.forceTitle(getString(R.string.reader_title_prefix) + fallbackTitle)
            tab.webView.loadDataWithBaseURL(origin, readerHtml, "text/html", "utf-8", null)
            updateUiForCurrentTab()
        }
    }

    /** 1.3.0: reader-only font size, independent of the global WebView text zoom. */
    private fun showReaderFontDialog() {
        val options = floatArrayOf(0.75f, 1.0f, 1.25f, 1.5f)
        val labels = arrayOf("75%", "100%", "125%", "150%")
        val checked = options.indexOfFirst { it == prefs.readerScale() }.coerceAtLeast(0)
        GlassDialog.Builder(this)
            .title(R.string.reader_font_dialog)
            .items(labels, checked)
            .onItemSelected { _, which ->
                prefs.setReaderScale(options[which])
                current?.let { tab ->
                    if (tab.reader) {
                        val origin = tab.readerOriginUrl
                        if (origin != null) {
                            autoReaderAfterLoad = tab
                            loadInto(tab, origin)
                        } else {
                            // The current document is already the reader view; reload the source URL.
                            autoReaderAfterLoad = tab
                            loadInto(tab, tab.url)
                        }
                    }
                }
            }
            .negativeButton(R.string.action_cancel)
            .show()
    }

    private fun addToReadingList() {
        if (incognito) {
            IosToast.show(this, R.string.incognito_save_unsupported)
            return
        }
        val tab = current
        if (tab == null || !hasShareablePage()) {
            IosToast.show(this, R.string.toast_no_share_url)
            return
        }
        if (database.isReadingItem(tab.url)) {
            IosToast.show(this, R.string.toast_read_later_exists)
            return
        }
        database.addReadingItem(tab.displayTitle(), tab.url)
        IosToast.show(this, R.string.toast_read_later_added)
        if (tab.home) loadInto(tab, UrlUtils.HOME)
    }

    private fun showTextSizeDialog() {
        val options = intArrayOf(50, 75, 100, 125, 150, 175, 200)
        val labels = options.map { "$it%" }.toTypedArray()
        val checked = options.indexOfFirst { it == prefs.textZoomPercent() }.coerceAtLeast(0)
        GlassDialog.Builder(this)
            .title(R.string.text_size_dialog)
            .items(labels, checked)
            .onItemSelected { _, which ->
                prefs.setTextZoomPercent(options[which])
                applyPrefsIfChanged()
            }
            .negativeButton(R.string.action_cancel)
            .show()
    }

    private fun printCurrent() {
        val tab = current
        if (tab == null || tab.reader || !tab.loaded) {
            IosToast.show(this, R.string.toast_print_failed)
            return
        }
        val manager = getSystemService(PRINT_SERVICE) as? PrintManager
        if (manager == null) {
            IosToast.show(this, R.string.toast_print_failed)
            return
        }
        try {
            manager.print(tab.displayTitle(), tab.webView.createPrintDocumentAdapter(tab.displayTitle()), null)
        } catch (_: RuntimeException) {
            IosToast.show(this, R.string.toast_print_failed)
        }
    }

    private fun showPrivacyReport() {
        val hosts = privacyStats.topHosts()
        val top = if (hosts.isEmpty()) getString(R.string.privacy_report_none)
        else hosts.joinToString("、") { "${it.first} (${it.second})" }
        GlassDialog.Builder(this)
            .title(R.string.privacy_report_title)
            .message(getString(R.string.privacy_report_message,
                prefs.blockedRequests(), prefs.httpsUpgrades()) +
                "\n\n" + getString(R.string.privacy_report_top, top))
            .neutralButton(R.string.action_clear) {
                privacyStats.clear()
                IosToast.show(this, R.string.toast_privacy_stats_cleared)
            }
            .positiveButton(R.string.action_close)
            .show()
    }

    private fun showSiteInfo() {
        val tab = current
        val security = when {
            tab == null || tab.home -> getString(R.string.site_info_home)
            UrlUtils.isHttps(tab.url) -> getString(R.string.site_info_https)
            else -> getString(R.string.site_info_http)
        }
        val details = getString(R.string.site_info_details,
            tab?.url ?: UrlUtils.HOME,
            getString(if (prefs.blockThirdPartyCookies()) R.string.site_info_on else R.string.site_info_off),
            getString(if (prefs.blockTrackers()) R.string.site_info_on else R.string.site_info_off)
        )
        GlassDialog.Builder(this)
            .title(R.string.site_info_title)
            .message("$security\n\n$details")
            .positiveButton(R.string.action_close)
            .apply {
                if (hasShareablePage()) {
                    neutralButton(R.string.action_clear_site_data) { confirmClearSiteData() }
                }
            }
            .show()
    }

    /** 1.3.0: clear cookies and site data, then reload the current page. */
    private fun confirmClearSiteData() {
        GlassDialog.Builder(this)
            .title(R.string.action_clear_site_data)
            .message(R.string.settings_clear_confirm_message)
            .negativeButton(R.string.action_cancel)
            .positiveButton(R.string.action_clear) {
                val cookies = CookieManager.getInstance()
                cookies.removeAllCookies(null)
                cookies.flush()
                WebStorage.getInstance().deleteAllData()
                WebViewDatabase.getInstance(this).clearFormData()
                for (tab in tabs) {
                    tab.webView.clearCache(true)
                    tab.webView.clearHistory()
                    tab.webView.clearFormData()
                }
                IosToast.show(this, R.string.toast_site_data_cleared)
                reloadCurrent()
            }
            .show()
    }

    private fun exportLibrary() {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(java.util.Date())
        exportLibraryLauncher.launch("qingzhou-library-$stamp.json")
    }

    private fun showNavigationHistory(back: Boolean): Boolean {
        val tab = current
        if (tab == null || !tab.loaded) return false
        val list: WebBackForwardList = tab.webView.copyBackForwardList()
        val currentIndex = list.currentIndex
        val labels = ArrayList<String>()
        val indexes = ArrayList<Int>()
        if (back) {
            for (i in currentIndex - 1 downTo 0) {
                if (labels.size >= 12) break
                val item = list.getItemAtIndex(i)
                labels.add(item.title.ifEmpty { UrlUtils.prettyUrl(item.url) })
                indexes.add(i)
            }
        } else {
            for (i in currentIndex + 1 until list.size) {
                if (labels.size >= 12) break
                val item = list.getItemAtIndex(i)
                labels.add(item.title.ifEmpty { UrlUtils.prettyUrl(item.url) })
                indexes.add(i)
            }
        }
        if (labels.isEmpty()) return false
        val popup = PopupMenu(this, if (back) btnBack else btnForward)
        for (i in labels.indices) popup.menu.add(0, indexes[i], i, labels[i])
        popup.setOnMenuItemClickListener { item ->
            tab.webView.goBackOrForward(item.itemId - currentIndex)
            true
        }
        popup.show()
        return true
    }

    private fun handleLongClick(result: WebView.HitTestResult) {
        val url = result.extra ?: return
        if (url.trim().isEmpty()) return
        val popup = PopupMenu(this, current?.webView)
        when (result.type) {
            WebView.HitTestResult.IMAGE_TYPE -> {
                popup.menu.add(0, 5, 0, R.string.action_copy_image_url)
                if (UrlUtils.isWebUrl(url)) {
                    popup.menu.add(0, 1, 1, R.string.action_open_new_tab)
                    popup.menu.add(0, 4, 2, R.string.action_download_link)
                }
            }
            WebView.HitTestResult.SRC_ANCHOR_TYPE, WebView.HitTestResult.ANCHOR_TYPE,
            WebView.HitTestResult.EMAIL_TYPE, WebView.HitTestResult.PHONE_TYPE -> {
                popup.menu.add(0, 1, 0, R.string.action_open_new_tab)
                popup.menu.add(0, 2, 1, R.string.action_copy_link)
                popup.menu.add(0, 3, 2, R.string.action_share)
                if (UrlUtils.isWebUrl(url)) popup.menu.add(0, 4, 3, R.string.action_download_link)
            }
            else -> return
        }
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> newTab(url, true)
                2, 5 -> copyText(url, R.string.toast_copy)
                3 -> shareUrl(url)
                4 -> handleDownload(url, baseUserAgent, null, "*/*")
                else -> Unit
            }
            true
        }
        popup.show()
    }

    private fun copyText(value: String, toastRes: Int) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("", value))
        IosToast.show(this, toastRes)
    }

    private fun shareUrl(url: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.action_share)))
        } catch (_: ActivityNotFoundException) {
            IosToast.show(this, R.string.toast_no_app)
        }
    }

    private fun closeTabsExcept(keep: BrowserTab?) {
        for (tab in tabs.toList()) if (tab !== keep) closeTab(tab)
    }

    private fun hasShareablePage(): Boolean {
        val tab = current ?: return false
        return !tab.home && UrlUtils.isWebUrl(tab.url)
    }

    private fun copyCurrentLink() {
        val tab = current
        if (tab == null || !hasShareablePage()) {
            IosToast.show(this, R.string.toast_no_share_url)
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(tab.displayTitle(), tab.url))
        IosToast.show(this, R.string.toast_copy)
    }

    private fun checkForUpdates(manual: Boolean) {
        UpdateUi.checkForUpdates(this, prefs, manual)
    }

    private fun shareCurrent() {
        val tab = current
        if (tab == null || !hasShareablePage()) {
            IosToast.show(this, R.string.toast_no_share_url)
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, tab.displayTitle())
            putExtra(Intent.EXTRA_TEXT, tab.url)
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.action_share)))
        } catch (_: ActivityNotFoundException) {
            IosToast.show(this, R.string.toast_no_app)
        }
    }

    private fun openCurrentExternally() {
        val tab = current
        if (tab == null || !hasShareablePage()) {
            IosToast.show(this, R.string.toast_no_share_url)
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tab.url)))
        } catch (_: ActivityNotFoundException) {
            IosToast.show(this, R.string.toast_no_external_browser)
        }
    }

    private fun toggleBookmark() {
        if (incognito) {
            IosToast.show(this, R.string.incognito_save_unsupported)
            return
        }
        val tab = current
        if (tab == null || tab.home || !UrlUtils.isWebUrl(tab.url)) {
            IosToast.show(this, R.string.bookmark_home_unsupported)
            return
        }
        val exists = database.isBookmarked(tab.url)
        if (exists) {
            database.removeBookmark(tab.url)
            IosToast.show(this, R.string.bookmark_removed)
        } else {
            database.addBookmark(tab.displayTitle(), tab.url)
            IosToast.show(this, R.string.bookmark_added)
        }
        updateBookmarkUi(animate = true)
        renderSidePanel()
    }

    private fun showAboutDialog() {
        GlassDialog.Builder(this)
            .title(R.string.settings_about_title)
            .message(getString(R.string.settings_about_message, BuildConfig.VERSION_NAME))
            .positiveButton(R.string.action_close)
            .show()
    }

    private fun openLibrary(tab: String) {
        libraryLauncher.launch(Navigator.libraryIntent(this, tab))
    }

    // ---------------------------------------------------------------------------------------
    // Find in page
    // ---------------------------------------------------------------------------------------

    private fun showFindBar() {
        val bar = findBar ?: return
        val tab = current ?: return
        findBarVisible = true
        // Find bar sits at the top of web_container, so it enters from the top.
        MotionUtils.showPanel(bar, fromBottom = false, offsetDp = 12f)
        bar.post {
            if (!findBarVisible) return@post
            findInput?.requestFocus()
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(findInput, InputMethodManager.SHOW_IMPLICIT)
        }
        val query = findInput?.text?.toString()?.trim().orEmpty()
        if (query.isNotEmpty()) tab.webView.findAllAsync(query)
        else findCount?.text = ""
    }

    private fun hideFindBar() = dismissFindBar(true)

    private fun dismissFindBar(clearMatches: Boolean) {
        val bar = findBar ?: return
        findBarVisible = false
        MotionUtils.hidePanel(bar) {
            findInput?.setText("")
            findCount?.text = ""
            hideKeyboard(findInput)
        }
        if (clearMatches) current?.webView?.clearMatches()
    }

    private fun updateFindCount(activeMatchOrdinal: Int, numberOfMatches: Int) {
        val count = findCount ?: return
        if (numberOfMatches <= 0) count.setText(R.string.find_no_result)
        else {
            val active = activeMatchOrdinal + 1
            count.text = getString(R.string.find_count, active.coerceIn(1, numberOfMatches), numberOfMatches)
        }
    }

    private fun findNext(forward: Boolean) {
        val tab = current ?: return
        if (findInput?.text?.toString()?.trim().isNullOrEmpty()) return
        tab.webView.findNext(forward)
    }

    // ---------------------------------------------------------------------------------------
    // Tabs sheet
    // ---------------------------------------------------------------------------------------

    private fun showTabsSheet() {
        if (tabsSheet?.isShowing() == true) return
        tabsSheet = TabsSheet(this, tabs, current, object : TabsSheet.Callbacks {
            override fun onSelectTab(tab: BrowserTab) {
                tabsSheet?.dismiss()
                selectTab(tab, true)
            }
            override fun onCloseTab(tab: BrowserTab) = closeTab(tab)
            override fun onCloseOthers() {
                tabsSheet?.dismiss()
                closeTabsExcept(current)
            }
            override fun onCloseAll() {
                tabsSheet?.dismiss()
                closeTabsExcept(null)
            }
            override fun onNewTab() {
                tabsSheet?.dismiss()
                newTab(UrlUtils.HOME, true)
            }
            override fun onNewIncognitoTab() {
                tabsSheet?.dismiss()
                if (!incognito) enterIncognito() else newTab(UrlUtils.HOME, true)
            }
            override fun onDismiss() {
                tabsSheet = null
            }
        })
        tabsSheet?.show()
    }

    private fun refreshTabsSheet() {
        if (tabsSheet?.isShowing() == true) tabsSheet?.update(tabs, current)
    }

    // ---------------------------------------------------------------------------------------
    // Downloads
    // ---------------------------------------------------------------------------------------

    private fun handleDownload(url: String?, userAgent: String?, contentDisposition: String?, mimeType: String?) {
        if (!DownloadRules.isAllowedUrl(url)) {
            IosToast.show(this, R.string.toast_download_unsupported)
            return
        }
        val engine = DownloadEngine.get(this)
        if (!userAgent.isNullOrBlank()) engine.setUserAgent(userAgent)
        val name = DownloadRules.guessFileName(url!!, contentDisposition, mimeType)
        val task = engine.enqueue(url, fileName = name, mimeType = mimeType)
        if (task == null) {
            IosToast.show(this, R.string.toast_download_failed)
        } else {
            IosToast.show(this, getString(R.string.toast_download_started, task.fileName))
        }
    }

    // ---------------------------------------------------------------------------------------
    // WebView callbacks
    // ---------------------------------------------------------------------------------------

    private fun canonicalUrl(url: String?): String {
        if (url.isNullOrBlank()) return UrlUtils.HOME
        val lower = url.lowercase(Locale.ROOT)
        return if (lower == "about:blank" || lower.startsWith("about:home")) UrlUtils.HOME else url
    }

    private fun onPageStartedInternal(tab: BrowserTab, url: String?) {
        if (tab.destroyed) return
        val canonical = canonicalUrl(url)
        tab.url = canonical
        tab.error = null
        if (tab === current) {
            dismissFindBar(true)
            hideError()
            lastProgress = 5
            progressBar?.apply {
                alpha = 1f
                translationY = 0f
                visibility = View.VISIBLE
                MotionUtils.animateProgress(this, 5)
            }
            updateUrlBar()
            updateUrlIcon()
            updateBookmarkUi()
            updateNavButtons()
            watchTitle?.text = tab.displayTitle()
        }
    }

    private fun onPageFinishedInternal(tab: BrowserTab, view: WebView, url: String?) {
        if (tab.destroyed) return
        if (!tab.reader) {
            val canonical = canonicalUrl(url)
            tab.url = canonical
        }
        if (tab.error == null && !tab.reader) {
            tab.setTitle(when {
                !view.title.isNullOrBlank() -> view.title!!.trim()
                else -> UrlUtils.fallbackTitle(tab.url)
            })
            if (UrlUtils.isWebUrl(tab.url) && !incognito) {
                if (prefs.saveHistory()) database.addHistory(tab.title, tab.url)
                database.updateBookmarkTitle(tab.url, tab.title)
                renderSidePanel()
            }
        }
        if (tab === current) {
            lastProgress = 100
            progressBar?.let {
                MotionUtils.animateProgress(it, 100)
                it.visibility = View.INVISIBLE
            }
            updateUiForCurrentTab()
        }
        if (tab === autoReaderAfterLoad) {
            autoReaderAfterLoad = null
            toggleReaderMode()
        }
        refreshTabsSheet()
        persistTabs()
    }

    private fun onProgressInternal(tab: BrowserTab, progress: Int) {
        if (tab !== current || progressBar == null) return
        lastProgress = progress
        progressBar?.let { bar ->
            if (progress >= 100) {
                MotionUtils.animateProgress(bar, 100)
                bar.visibility = View.INVISIBLE
            } else {
                bar.visibility = View.VISIBLE
                MotionUtils.animateProgress(bar, progress.coerceAtLeast(5))
            }
        }
    }

    private fun onReceivedErrorInternal(tab: BrowserTab, request: WebResourceRequest?, error: WebResourceError?) {
        if (tab.destroyed || request == null || !request.isForMainFrame || error == null) return
        if (error.errorCode == ERROR_ABORTED) {
            if (tab === current) progressBar?.visibility = View.INVISIBLE
            return
        }
        var failed = request.url?.toString()?.let { canonicalUrl(it) } ?: tab.url
        if (UrlUtils.isHomeUrl(failed)) failed = tab.url
        // Never silently downgrade HTTPS to plain HTTP. A network attacker could break TLS
        // and force the browser onto an unauthenticated connection; any HTTP visit must be
        // an explicit, informed user action (HTTPS-first upgrade, then a clear error page).
        if (UrlUtils.isHttps(failed)) httpsAttempts.remove(failed)
        val pageError = buildError(error.errorCode, error.description, failed)
        tab.error = pageError
        if (tab === current) {
            progressBar?.visibility = View.INVISIBLE
            showError(pageError)
            updateNavButtons()
            refreshTabsSheet()
        }
    }

    private fun onSslErrorInternal(tab: BrowserTab, handler: SslErrorHandler, error: android.net.http.SslError?) {
        handler.cancel()
        if (tab.destroyed || error == null) return
        val failed = canonicalUrl(error.url)
        val tabUrl = tab.url
        if (failed == tabUrl || "$failed/" == tabUrl || failed == "$tabUrl/") {
            tab.error = BrowserTab.PageError(
                getString(R.string.error_title_ssl), getString(R.string.error_desc_ssl), failed
            )
            if (tab === current) {
                progressBar?.visibility = View.INVISIBLE
                showError(tab.error!!)
                updateNavButtons()
                refreshTabsSheet()
                IosToast.show(this, R.string.error_ssl_toast)
            }
        }
    }

    private fun buildError(errorCode: Int, description: CharSequence?, failedUrl: String): BrowserTab.PageError {
        if (!hasNetwork()) return BrowserTab.PageError(
            getString(R.string.error_title_offline), getString(R.string.error_desc_offline), failedUrl
        )
        return when (errorCode) {
            WebViewClient.ERROR_HOST_LOOKUP -> BrowserTab.PageError(
                getString(R.string.error_title_host), getString(R.string.error_desc_host), failedUrl
            )
            WebViewClient.ERROR_CONNECT, WebViewClient.ERROR_TIMEOUT -> BrowserTab.PageError(
                getString(R.string.error_title_timeout), getString(R.string.error_desc_timeout), failedUrl
            )
            WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> BrowserTab.PageError(
                getString(R.string.error_title_ssl), getString(R.string.error_desc_ssl), failedUrl
            )
            else -> {
                val detail = if (description.isNullOrBlank()) "ERR_$errorCode" else description.toString()
                BrowserTab.PageError(
                    getString(R.string.error_title_generic),
                    getString(R.string.error_desc_generic, detail), failedUrl
                )
            }
        }
    }

    private fun hasNetwork(): Boolean {
        val manager = getSystemService(CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun handleNonWebUrl(tab: BrowserTab, view: WebView?, uri: Uri?, mainFrame: Boolean): Boolean {
        if (uri == null) return false
        var scheme = uri.scheme ?: return false
        scheme = scheme.lowercase(Locale.ROOT)
        if (scheme == "http" || scheme == "https") {
            if (mainFrame && scheme == "http" && prefs.httpsFirst() && view != null && !tab.reader) {
                val original = uri.toString()
                val host = UrlSafety.hostOf(original)
                if (host != null && !UrlSafety.isLocalHost(host)) {
                    val upgraded = UrlSafety.upgradeToHttps(original)
                    if (upgraded != null && upgraded != original) {
                        httpsAttempts.add(upgraded)
                        prefs.incrementHttpsUpgrades()
                        view.loadUrl(upgraded)
                        return true
                    }
                }
            }
            return false
        }
        if (scheme == "qingzhou") {
            // Internal actions are only reachable from our own local start page, never from
            // arbitrary web content that could otherwise lure users into internal screens.
            if (!mainFrame) return true
            if (!tab.home) {
                IosToast.show(this, R.string.toast_internal_scheme_blocked)
                return true
            }
            when (uri.host) {
                "privacy" -> showPrivacyReport()
                "read_later", "reader" -> openLibrary(NavContracts.TAB_READ_LATER)
                "bookmarks" -> openLibrary(NavContracts.TAB_BOOKMARKS)
                "home" -> loadInto(tab, UrlUtils.HOME)
            }
            return true
        }
        if (scheme == "about") {
            val ssp = uri.schemeSpecificPart
            return ssp != "home" && ssp != "blank"
        }
        if (scheme == "javascript") return true
        if (!mainFrame) return true
        if (UrlSafety.isAllowedExternalScheme(scheme)) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: ActivityNotFoundException) {
                IosToast.show(this, R.string.toast_no_app)
            } catch (_: SecurityException) {
                IosToast.show(this, R.string.toast_no_app)
            }
            return true
        }
        IosToast.show(this, R.string.toast_blocked_scheme)
        return true
    }

    private inner class TabWebViewClient(private val tab: BrowserTab) : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            if (request == null) return false
            val uri = request.url
            // Links on the local start page are navigated explicitly so baseURL "about:home"
            // can never leave the tab stuck on the start page with a misleading address bar.
            if (tab.home && request.isForMainFrame && uri != null) {
                val scheme = uri.scheme?.lowercase(Locale.ROOT)
                if (scheme == "http" || scheme == "https") {
                    loadInto(tab, uri.toString())
                    return true
                }
            }
            return handleNonWebUrl(tab, view, uri, request.isForMainFrame)
        }

        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
            if (request != null && !request.isForMainFrame && prefs.blockTrackers() &&
                request.url != null && UrlSafety.isBlockedTracker(request.url.toString())
            ) {
                prefs.incrementBlockedRequests()
                privacyStats.record(request.url.toString())
                return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
            }
            return super.shouldInterceptRequest(view, request)
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            onPageStartedInternal(tab, url)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            if (view != null) onPageFinishedInternal(tab, view, url)
        }

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            super.onReceivedError(view, request, error)
            onReceivedErrorInternal(tab, request, error)
        }

        override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler, error: android.net.http.SslError?) {
            onSslErrorInternal(tab, handler, error)
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean =
            handleRendererGone(tab)
    }

    private inner class TabChromeClient(private val tab: BrowserTab) : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            super.onProgressChanged(view, newProgress)
            onProgressInternal(tab, newProgress)
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            super.onReceivedTitle(view, title)
            if (tab.destroyed || tab.reader) return
            if (tab.home) tab.setTitle("主页")
            else if (!title.isNullOrBlank()) tab.setTitle(title)
            if (tab === current) {
                watchTitle?.text = tab.displayTitle()
                refreshTabsSheet()
            }
        }

        override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
            super.onReceivedIcon(view, icon)
            if (!tab.destroyed) {
                tab.favicon = icon
                refreshTabsSheet()
            }
        }

        override fun onCreateWindow(
            view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?
        ): Boolean {
            if (!isUserGesture || isDialog || resultMsg?.obj !is WebView.WebViewTransport) return false
            val popup = createPopupTab() ?: return false
            (resultMsg.obj as WebView.WebViewTransport).webView = popup.webView
            resultMsg.sendToTarget()
            selectTab(popup, false)
            return true
        }

        override fun onShowFileChooser(
            webView: WebView?,
            callback: ValueCallback<Array<Uri>>?,
            params: FileChooserParams?
        ): Boolean {
            filePathCallback?.onReceiveValue(null)
            filePathCallback = callback
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                if (params?.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }
            return try {
                fileChooserLauncher.launch(Intent.createChooser(intent, getString(R.string.choose_file)))
                true
            } catch (_: ActivityNotFoundException) {
                filePathCallback = null
                callback?.onReceiveValue(null)
                false
            } catch (_: SecurityException) {
                filePathCallback = null
                callback?.onReceiveValue(null)
                false
            }
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            request?.deny()
            IosToast.show(this@MainActivity, R.string.toast_js_permission_denied)
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
            callback?.invoke(origin, false, false)
        }
    }

    companion object {
        const val ACTION_NEW_TAB = "com.siyang.qingzhou.ACTION_NEW_TAB"
        const val ACTION_OPEN_LIBRARY = "com.siyang.qingzhou.ACTION_OPEN_LIBRARY"
        const val ACTION_OPEN_SETTINGS = "com.siyang.qingzhou.ACTION_OPEN_SETTINGS"
        private const val MAX_TABS = TabStore.MAX_TABS
        private const val ERROR_ABORTED = -1
    }
}
