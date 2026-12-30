package com.siyang.qingzhou.feature.settings

import android.app.DownloadManager
import android.content.IntentFilter
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebViewDatabase
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.siyang.qingzhou.core.common.SearchEngine
import com.siyang.qingzhou.core.data.BrowserDatabase
import com.siyang.qingzhou.core.data.LibraryBackupIO
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils
import com.siyang.qingzhou.core.update.UpdateChecker
import com.siyang.qingzhou.core.update.UpdateDownloadReceiver
import com.siyang.qingzhou.core.update.UpdateInfo
import com.siyang.qingzhou.core.update.UpdateInstaller
import java.io.IOException
import java.util.Locale

/** All browser settings live here; changes are persisted immediately and applied on resume. */
class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private var searchEngineValue: TextView? = null
    private var themeValue: TextView? = null
    private var textSizeValue: TextView? = null
    private var receiverRegistered = false

    private val updateReceiver = UpdateDownloadReceiver()

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val count = LibraryBackupIO.exportToUri(this, BrowserDatabase.getInstance(this), uri)
            Toast.makeText(this, getString(R.string.toast_library_exported, count), Toast.LENGTH_SHORT).show()
        } catch (_: IOException) {
            Toast.makeText(this, R.string.toast_library_invalid, Toast.LENGTH_SHORT).show()
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val count = LibraryBackupIO.importFromUri(this, BrowserDatabase.getInstance(this), uri)
            if (count == null) {
                Toast.makeText(this, R.string.toast_library_invalid, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, getString(R.string.toast_library_imported, count), Toast.LENGTH_SHORT).show()
            }
        } catch (_: IOException) {
            Toast.makeText(this, R.string.toast_library_invalid, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val watch = UiUtils.isWatch(this)
        setContentView(if (watch) R.layout.activity_settings_watch else R.layout.activity_settings)
        UiUtils.applyEdgeToEdge(this, findViewById(R.id.root))

        prefs = Prefs(this)
        findViewById<MaterialToolbar>(R.id.toolbar)?.setNavigationOnClickListener { finish() }
        findViewById<View>(R.id.watch_back)?.setOnClickListener { finish() }

        val widthDp = resources.configuration.screenWidthDp
        findViewById<View>(R.id.settings_container)?.let { container ->
            if (widthDp >= 720) {
                container.layoutParams = container.layoutParams.apply {
                    width = resources.getDimensionPixelSize(R.dimen.content_max_width)
                }
            }
        }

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
        bindClick(R.id.row_about) { showAbout() }
        bindClick(R.id.row_export_library) { exportLibrary() }
        bindClick(R.id.row_import_library) {
            importLauncher.launch(arrayOf("application/json", "text/plain"))
        }

        bindSwitch(R.id.switch_history, R.id.row_history, prefs.saveHistory(), prefs::setSaveHistory)
        bindSwitch(R.id.switch_cookies, R.id.row_cookies, prefs.blockThirdPartyCookies(),
            prefs::setBlockThirdPartyCookies)
        bindSwitch(R.id.switch_safe_browsing, R.id.row_safe_browsing, prefs.safeBrowsing(),
            prefs::setSafeBrowsing)
        bindSwitch(R.id.switch_tracker, R.id.row_tracker, prefs.blockTrackers(), prefs::setBlockTrackers)
        bindSwitch(R.id.switch_https, R.id.row_https, prefs.httpsFirst(), prefs::setHttpsFirst)
        bindSwitch(R.id.switch_autofill, R.id.row_autofill, prefs.saveFormData(), prefs::setSaveFormData)
        bindSwitch(R.id.switch_desktop, R.id.row_desktop, prefs.desktopMode(), prefs::setDesktopMode)
        bindSwitch(R.id.switch_zoom, R.id.row_zoom, prefs.zoomEnabled(), prefs::setZoomEnabled)
        bindSwitch(R.id.switch_images, R.id.row_images, prefs.blockImages(), prefs::setBlockImages)
        bindSwitch(R.id.switch_darkening, R.id.row_darkening, prefs.webDarkening(), prefs::setWebDarkening)
        bindSwitch(R.id.switch_auto_update, R.id.row_auto_update, prefs.autoCheckUpdates(),
            prefs::setAutoCheckUpdates)
        bindSwitch(R.id.switch_animations, R.id.row_animations, prefs.animationsEnabled(),
            prefs::setAnimationsEnabled)

        updateSearchEngineValue()
        updateThemeValue()
        updateTextSizeValue()
    }

    override fun onResume() {
        super.onResume()
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(
                this, updateReceiver,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    override fun onPause() {
        super.onPause()
        if (receiverRegistered) {
            unregisterReceiver(updateReceiver)
            receiverRegistered = false
        }
    }

    private fun bindClick(id: Int, action: () -> Unit) {
        // Rows already provide selectableItemBackground ripple; scaling a full-width row is jarring.
        findViewById<View>(id)?.setOnClickListener { action() }
    }

    private fun bindSwitch(switchId: Int, rowId: Int, initial: Boolean, setter: (Boolean) -> Unit) {
        val toggle = findViewById<MaterialSwitch>(switchId) ?: return
        toggle.isChecked = initial
        toggle.setOnCheckedChangeListener { _, checked ->
            setter(checked)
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
                Toast.makeText(this,
                    if (networkError) R.string.update_check_failed else R.string.update_no_update,
                    Toast.LENGTH_SHORT).show()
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
                UpdateInstaller.downloadAndInstall(this, info, prefs)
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
        Toast.makeText(this, R.string.settings_clear_done, Toast.LENGTH_SHORT).show()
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
