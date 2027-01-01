// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.settings

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebViewDatabase
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.siyang.qingzhou.core.common.SearchEngine
import com.siyang.qingzhou.core.data.BrowserDatabase
import com.siyang.qingzhou.core.data.LibraryBackupIO
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.design.IosToast
import com.siyang.qingzhou.core.design.GlassSwitch
import com.siyang.qingzhou.core.design.GlassToolbar
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.feature.consent.ConsentActivity
import com.siyang.qingzhou.feature.consent.LegalActivity
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils
import com.siyang.qingzhou.core.download.DownloadEngine
import com.siyang.qingzhou.core.privacy.ConsentStore
import com.siyang.qingzhou.core.privacy.PersonalDataExport
import com.siyang.qingzhou.core.privacy.PrivacyNotice
import com.siyang.qingzhou.core.update.UpdateChecker
import com.siyang.qingzhou.core.update.UpdateController
import com.siyang.qingzhou.core.update.UpdateDownloader
import com.siyang.qingzhou.core.update.UpdateInfo
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

/** All browser settings live here; changes are persisted immediately and applied on resume. */
class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private var searchEngineValue: TextView? = null
    private var themeValue: TextView? = null
    private var textSizeValue: TextView? = null

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val count = LibraryBackupIO.exportToUri(this, BrowserDatabase.getInstance(this), uri)
            IosToast.show(this, getString(R.string.toast_library_exported, count))
        } catch (_: IOException) {
            IosToast.show(this, R.string.toast_library_invalid)
        } catch (_: SecurityException) {
            IosToast.show(this, R.string.toast_library_invalid)
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val count = LibraryBackupIO.importFromUri(this, BrowserDatabase.getInstance(this), uri)
            if (count == null) {
                IosToast.show(this, R.string.toast_library_invalid)
            } else {
                IosToast.show(this, getString(R.string.toast_library_imported, count))
            }
        } catch (_: IOException) {
            IosToast.show(this, R.string.toast_library_invalid)
        } catch (_: SecurityException) {
            IosToast.show(this, R.string.toast_library_invalid)
        }
    }

    private val personalDataLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val db = BrowserDatabase.getInstance(this)
            val bookmarks = db.getBookmarks().map { item ->
                JSONObject().put("title", item.title).put("url", item.url).put("created_at", item.createdAt)
            }
            val history = db.getHistory().map { item ->
                JSONObject().put("title", item.title).put("url", item.url)
                    .put("visited_at", item.visitedAt).put("visit_count", item.visitCount)
            }
            val reading = db.getReadingItems().map { item ->
                JSONObject().put("title", item.title).put("url", item.url).put("created_at", item.createdAt)
            }
            val downloads = DownloadEngine.get(this).all().map { task ->
                JSONObject().put("file_name", task.fileName).put("url", task.url)
                    .put("state", task.state.name).put("created_at", task.createdAt)
            }
            val payload = PersonalDataExport.build(
                bookmarks, history, reading, downloads, ConsentStore(this).exportJson()
            )
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toString(2).toByteArray(Charsets.UTF_8))
            } ?: throw IOException("cannot open output")
            IosToast.show(this, getString(R.string.toast_data_exported,
                bookmarks.size + history.size + reading.size + downloads.size))
        } catch (_: Exception) {
            IosToast.show(this, R.string.toast_data_export_failed)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val watch = UiUtils.isWatch(this)
        setContentView(if (watch) R.layout.activity_settings_watch else R.layout.activity_settings)
        AdaptiveWindow.apply(this, findViewById(R.id.root))
        AdaptiveWindow.constrainContentWidth(
            findViewById(R.id.settings_container), AdaptiveWindow.profileOf(this)
        )

        prefs = Prefs(this)
        val toolbar = findViewById<GlassToolbar>(R.id.toolbar)
        toolbar?.setNavigationOnClickListener { finish() }
        // iOS Large Title collapses into the navigation bar as the user scrolls down.
        val largeTitle = findViewById<View>(R.id.settings_large_title)
        val scroll = findViewById<ScrollView>(R.id.settings_scroll)
        val collapsePx = UiUtils.dp(this, 72f).coerceAtLeast(1)
        var collapsed = false
        scroll?.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val progress = (scrollY.toFloat() / collapsePx).coerceIn(0f, 1f)
            largeTitle?.alpha = 1f - progress
            val shouldCollapse = progress > 0.5f
            if (shouldCollapse != collapsed) {
                collapsed = shouldCollapse
                toolbar?.setTitle(if (collapsed) getString(R.string.settings_title) else "")
            }
        }
        findViewById<View>(R.id.watch_back)?.setOnClickListener { finish() }

        searchEngineValue = findViewById(R.id.value_search_engine)
        themeValue = findViewById(R.id.value_theme)
        textSizeValue = findViewById(R.id.value_text_size)
        findViewById<TextView>(R.id.value_version)?.text =
            getString(R.string.settings_about_desc, BuildConfig.VERSION_NAME)
        findViewById<TextView>(R.id.value_check_update)?.text =
            getString(R.string.settings_check_update_desc, BuildConfig.VERSION_NAME)

        bindClick(R.id.row_search_engine) { chooseSearchEngine() }
        bindClick(R.id.row_theme) { chooseTheme() }
        bindClick(R.id.row_text_size) { chooseTextSize() }
        bindClick(R.id.row_check_update) { checkForUpdates(true) }
        bindClick(R.id.row_clear_data) { confirmClearBrowsingData() }
        bindClick(R.id.row_privacy_report) { showPrivacyReport() }
        bindClick(R.id.row_manage_consent) { startActivity(ConsentActivity.intent(this)) }
        bindClick(R.id.row_privacy_notice) { startActivity(LegalActivity.intent(this, LegalActivity.DOC_NOTICE)) }
        bindClick(R.id.row_license) { startActivity(LegalActivity.intent(this, LegalActivity.DOC_LICENSE)) }
        bindClick(R.id.row_export_data) { exportPersonalData() }
        bindClick(R.id.row_delete_data) { confirmDeleteAllPersonalData() }
        bindClick(R.id.row_about) { showAbout() }
        bindClick(R.id.row_export_library) { exportLibrary() }
        bindClick(R.id.row_import_library) {
            importLauncher.launch(arrayOf("application/json", "text/plain"))
        }

        bindConsentGatedSwitch(R.id.switch_history, R.id.row_history, prefs::saveHistory, prefs::setSaveHistory)
        bindConsentGatedSwitch(R.id.switch_cookies, R.id.row_cookies, prefs::blockThirdPartyCookies,
            prefs::setBlockThirdPartyCookies)
        bindSwitch(R.id.switch_safe_browsing, R.id.row_safe_browsing, prefs.safeBrowsing(),
            prefs::setSafeBrowsing)
        bindSwitch(R.id.switch_tracker, R.id.row_tracker, prefs.blockTrackers(), prefs::setBlockTrackers)
        bindSwitch(R.id.switch_https, R.id.row_https, prefs.httpsFirst(), prefs::setHttpsFirst)
        bindConsentGatedSwitch(R.id.switch_autofill, R.id.row_autofill,
            { prefs.saveFormData() && prefs.websiteStorage() }, prefs::setSaveFormData)
        bindSwitch(R.id.switch_desktop, R.id.row_desktop, prefs.desktopMode(), prefs::setDesktopMode)
        bindSwitch(R.id.switch_zoom, R.id.row_zoom, prefs.zoomEnabled(), prefs::setZoomEnabled)
        bindSwitch(R.id.switch_images, R.id.row_images, prefs.blockImages(), prefs::setBlockImages)
        bindSwitch(R.id.switch_darkening, R.id.row_darkening, prefs.webDarkening(), prefs::setWebDarkening)
        bindConsentGatedSwitch(R.id.switch_auto_update, R.id.row_auto_update,
            prefs::autoCheckUpdates, prefs::setAutoCheckUpdates)
        bindSwitch(R.id.switch_animations, R.id.row_animations, prefs.animationsEnabled(),
            prefs::setAnimationsEnabled)

        updateSearchEngineValue()
        updateThemeValue()
        updateTextSizeValue()
    }

    override fun onResume() {
        super.onResume()
        UpdateController.resumePending(this, prefs)
    }

    private fun bindClick(id: Int, action: () -> Unit) {
        // Rows already provide selectableItemBackground ripple; scaling a full-width row is jarring.
        findViewById<View>(id)?.setOnClickListener { action() }
    }

    private fun bindSwitch(switchId: Int, rowId: Int, initial: Boolean, setter: (Boolean) -> Unit) {
        val toggle = findViewById<GlassSwitch>(switchId) ?: return
        toggle.isChecked = initial
        toggle.setOnCheckedChangeListener { _, checked ->
            setter(checked)
            MotionUtils.pulse(toggle, 0.94f)
        }
        findViewById<View>(rowId)?.setOnClickListener { toggle.toggle() }
    }

    /** Keeps the switch visual state in sync with the effective consent-gated preference. */
    private fun bindConsentGatedSwitch(
        switchId: Int,
        rowId: Int,
        getter: () -> Boolean,
        setter: (Boolean) -> Unit
    ) {
        val toggle = findViewById<GlassSwitch>(switchId) ?: return
        toggle.isChecked = getter()
        toggle.setOnCheckedChangeListener { _, checked ->
            setter(checked)
            val effective = getter()
            if (checked != effective) {
                toggle.isChecked = effective
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.settings_consent_manage_title)
                    .setMessage(R.string.consent_intro)
                    .setNegativeButton(R.string.action_cancel, null)
                    .setPositiveButton(R.string.action_allow) { _, _ ->
                        startActivity(ConsentActivity.intent(this))
                    }
                    .show()
            }
            MotionUtils.pulse(toggle, 0.94f)
        }
        findViewById<View>(rowId)?.setOnClickListener { toggle.toggle() }
    }

    private fun updateSearchEngineValue() {
        searchEngineValue?.setText(prefs.searchEngine().labelRes())
    }

    private fun updateThemeValue() {
        themeValue?.setText(UiUtils.themeLabelRes(prefs.themeMode()))
    }

    private fun updateTextSizeValue() {
        textSizeValue?.text = getString(R.string.text_size_label, prefs.textZoomPercent())
    }

    private fun chooseSearchEngine() {
        val engines = SearchEngine.entries.toTypedArray()
        val labels = engines.map { getString(it.labelRes()) }.toTypedArray()
        val checked = engines.indexOf(prefs.searchEngine()).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_search_engine_dialog)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                prefs.setSearchEngine(engines[which])
                updateSearchEngineValue()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun chooseTheme() {
        val labels = arrayOf(
            getString(R.string.settings_theme_system),
            getString(R.string.settings_theme_light),
            getString(R.string.settings_theme_dark)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_theme)
            .setSingleChoiceItems(labels, prefs.themeMode()) { dialog, which ->
                prefs.setThemeMode(which)
                UiUtils.applyThemeMode(which)
                UiUtils.syncSystemBars(this)
                updateThemeValue()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun chooseTextSize() {
        val options = intArrayOf(50, 75, 100, 125, 150, 175, 200)
        val labels = options.map { "$it%" }.toTypedArray()
        val checked = options.indexOfFirst { it == prefs.textZoomPercent() }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.text_size_dialog)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                prefs.setTextZoomPercent(options[which])
                updateTextSizeValue()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun checkForUpdates(manual: Boolean) {
        UpdateChecker.checkAsync({ info, networkError ->
            if (isFinishing || isDestroyed) return@checkAsync
            prefs.setLastUpdateCheckAt(System.currentTimeMillis())
            if (info != null) showUpdateDialog(info)
            else if (manual) {
                IosToast.show(this, if (networkError) R.string.update_check_failed else R.string.update_no_update)
            }
        })
    }

    private fun showUpdateDialog(info: UpdateInfo) {
        val notes = info.notes.trim().let { if (it.length > 600) it.substring(0, 600) + "…" else it }
            .ifEmpty { info.title.ifEmpty { info.version } }
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.update_found_title, info.displayVersion()))
            .setMessage(getString(R.string.update_found_message, info.displayVersion(), notes))
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.update_download_title) { _, _ ->
                UpdateController.requestUpdate(this, info, prefs)
            }
            .show()
    }

    private fun showPrivacyReport() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.privacy_report_title)
            .setMessage(getString(R.string.privacy_report_message,
                prefs.blockedRequests(), prefs.httpsUpgrades()))
            .setPositiveButton(R.string.action_close, null)
            .show()
    }

    private fun confirmClearBrowsingData() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_clear_confirm_title)
            .setMessage(R.string.settings_clear_confirm_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_clear) { _, _ -> clearBrowsingData() }
            .show()
    }

    private fun clearBrowsingData() {
        BrowserDatabase.getInstance(this).clearHistory()
        val cookies = CookieManager.getInstance()
        cookies.removeAllCookies(null)
        cookies.flush()
        WebStorage.getInstance().deleteAllData()
        WebViewDatabase.getInstance(this).apply {
            clearFormData()
            clearHttpAuthUsernamePassword()
        }
        prefs.bumpDataResetVersion()
        IosToast.show(this, R.string.settings_clear_done)
    }

    private fun exportPersonalData() {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(java.util.Date())
        personalDataLauncher.launch("qingzhou-personal-data-$stamp.json")
    }

    private fun confirmDeleteAllPersonalData() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_delete_data_confirm_title)
            .setMessage(R.string.settings_delete_data_confirm_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_clear) { _, _ -> deleteAllPersonalData() }
            .show()
    }

    /** GDPR Art. 17: complete local erasure, including downloads and the consent record. */
    private fun deleteAllPersonalData() {
        BrowserDatabase.getInstance(this).apply {
            clearHistory()
            writableDatabase.delete("bookmarks", null, null)
            writableDatabase.delete("reading_list", null, null)
        }
        val downloads = DownloadEngine.get(this)
        downloads.all().forEach { downloads.delete(it.id, removeFile = true) }
        UpdateDownloader.cleanupAll(this)
        val cookies = CookieManager.getInstance()
        cookies.removeAllCookies(null)
        cookies.flush()
        WebStorage.getInstance().deleteAllData()
        WebViewDatabase.getInstance(this).apply {
            clearFormData()
            clearHttpAuthUsernamePassword()
        }
        prefs.clearPersonalData()
        prefs.bumpDataResetVersion()
        IosToast.show(this, R.string.toast_data_deleted)
        startActivity(ConsentActivity.intent(this))
        finish()
    }

    private fun exportLibrary() {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", Locale.ROOT).format(java.util.Date())
        exportLauncher.launch("qingzhou-library-$stamp.json")
    }

    private fun showAbout() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_about_title)
            .setMessage(getString(R.string.settings_about_message, BuildConfig.VERSION_NAME))
            .setPositiveButton(R.string.action_close, null)
            .show()
    }
}
