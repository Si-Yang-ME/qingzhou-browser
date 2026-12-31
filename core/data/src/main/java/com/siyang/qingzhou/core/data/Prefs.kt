// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.data

import android.content.Context
import com.siyang.qingzhou.core.common.SearchEngine
import com.siyang.qingzhou.core.privacy.ConsentPolicy
import com.siyang.qingzhou.core.privacy.ConsentStore

/**
 * Typed wrapper around the app's private SharedPreferences.
 * 1.3.8: optional processing is gated by explicit GDPR consent at the read boundary,
 * so legacy preference values can never re-enable processing without fresh consent.
 */
class Prefs(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val consentStore = ConsentStore(appContext)

    fun searchEngine(): SearchEngine = SearchEngine.fromId(prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.BING.id()))
    fun setSearchEngine(engine: SearchEngine?) {
        prefs.edit().putString(KEY_SEARCH_ENGINE, (engine ?: SearchEngine.BING).id()).apply()
    }

    fun saveHistory(): Boolean =
        prefs.getBoolean(KEY_SAVE_HISTORY, false) &&
            ConsentPolicy.effectiveSaveHistory(consentStore.get())

    fun setSaveHistory(value: Boolean) {
        val allowed = value && ConsentPolicy.effectiveSaveHistory(consentStore.get())
        prefs.edit().putBoolean(KEY_SAVE_HISTORY, allowed).apply()
    }

    /** ePrivacy Art. 5(3): device storage is off until explicitly allowed. */
    fun websiteStorage(): Boolean = ConsentPolicy.effectiveWebsiteStorage(consentStore.get())

    fun blockThirdPartyCookies(): Boolean =
        !ConsentPolicy.canAllowThirdPartyCookies(consentStore.get()) ||
            prefs.getBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, true)

    fun setBlockThirdPartyCookies(value: Boolean) {
        val allowed = !value || ConsentPolicy.canAllowThirdPartyCookies(consentStore.get())
        prefs.edit().putBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, allowed).apply()
    }

    fun desktopMode(): Boolean = prefs.getBoolean(KEY_DESKTOP_MODE, false)
    fun setDesktopMode(value: Boolean) = prefs.edit().putBoolean(KEY_DESKTOP_MODE, value).apply()

    fun zoomEnabled(): Boolean = prefs.getBoolean(KEY_ZOOM_ENABLED, true)
    fun setZoomEnabled(value: Boolean) = prefs.edit().putBoolean(KEY_ZOOM_ENABLED, value).apply()

    fun blockImages(): Boolean = prefs.getBoolean(KEY_BLOCK_IMAGES, false)
    fun setBlockImages(value: Boolean) = prefs.edit().putBoolean(KEY_BLOCK_IMAGES, value).apply()

    fun safeBrowsing(): Boolean = prefs.getBoolean(KEY_SAFE_BROWSING, true)
    fun setSafeBrowsing(value: Boolean) = prefs.edit().putBoolean(KEY_SAFE_BROWSING, value).apply()

    fun tabsState(): String = prefs.getString(KEY_TABS_STATE, "").orEmpty()
    fun setTabsState(json: String?) = prefs.edit().putString(KEY_TABS_STATE, json.orEmpty()).apply()

    fun dataResetVersion(): Int = prefs.getInt(KEY_DATA_RESET_VERSION, 0)
    fun bumpDataResetVersion() {
        prefs.edit()
            .putInt(KEY_DATA_RESET_VERSION, dataResetVersion() + 1)
            .putBoolean(KEY_DATA_RESET_PENDING, true)
            .apply()
    }

    fun dataResetPending(): Boolean = prefs.getBoolean(KEY_DATA_RESET_PENDING, false)
    fun setDataResetPending(pending: Boolean) =
        prefs.edit().putBoolean(KEY_DATA_RESET_PENDING, pending).apply()

    fun autoCheckUpdates(): Boolean =
        prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, false) &&
            ConsentPolicy.effectiveAutoCheckUpdates(consentStore.get())

    fun setAutoCheckUpdates(value: Boolean) {
        val allowed = value && ConsentPolicy.effectiveAutoCheckUpdates(consentStore.get())
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, allowed).apply()
    }

    fun notificationsAllowed(): Boolean = ConsentPolicy.effectiveNotifications(consentStore.get())

    /** DownloadManager id of a legacy in-progress update, or -1. Kept for clean migration. */
    fun updateDownloadId(): Long = prefs.getLong(KEY_UPDATE_DOWNLOAD_ID, -1L)
    fun setUpdateDownloadId(id: Long) = prefs.edit().putLong(KEY_UPDATE_DOWNLOAD_ID, id).apply()

    /** 1.3.2: persistent self-contained update state machine. */
    fun updateState(): String = prefs.getString(KEY_UPDATE_STATE, "").orEmpty()
    fun setUpdateState(state: String) = prefs.edit().putString(KEY_UPDATE_STATE, state).apply()

    fun updateVersion(): String = prefs.getString(KEY_UPDATE_VERSION, "").orEmpty()
    fun setUpdateVersion(version: String) = prefs.edit().putString(KEY_UPDATE_VERSION, version).apply()

    fun updateExpectedSha256(): String = prefs.getString(KEY_UPDATE_SHA256, "").orEmpty()
    fun setUpdateExpectedSha256(hash: String) =
        prefs.edit().putString(KEY_UPDATE_SHA256, hash).apply()

    fun updatePendingInstall(): Boolean = prefs.getBoolean(KEY_UPDATE_PENDING_INSTALL, false)
    fun setUpdatePendingInstall(pending: Boolean) =
        prefs.edit().putBoolean(KEY_UPDATE_PENDING_INSTALL, pending).apply()

    fun lastUpdateCheckAt(): Long = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
    fun setLastUpdateCheckAt(timestamp: Long) =
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, timestamp).apply()

    /** 0 = follow system, 1 = light, 2 = dark. */
    fun themeMode(): Int = prefs.getInt(KEY_THEME_MODE, 0).coerceIn(0, 2)
    fun setThemeMode(mode: Int) = prefs.edit().putInt(KEY_THEME_MODE, mode.coerceIn(0, 2)).apply()

    /** WebView text zoom percentage, clamped to 50..200 in 25% steps. */
    fun textZoomPercent(): Int = snapTextZoom(prefs.getInt(KEY_TEXT_ZOOM, 100))
    fun setTextZoomPercent(value: Int) =
        prefs.edit().putInt(KEY_TEXT_ZOOM, snapTextZoom(value)).apply()

    fun blockTrackers(): Boolean = prefs.getBoolean(KEY_BLOCK_TRACKERS, true)
    fun setBlockTrackers(value: Boolean) = prefs.edit().putBoolean(KEY_BLOCK_TRACKERS, value).apply()

    fun httpsFirst(): Boolean = prefs.getBoolean(KEY_HTTPS_FIRST, true)
    fun setHttpsFirst(value: Boolean) = prefs.edit().putBoolean(KEY_HTTPS_FIRST, value).apply()

    fun saveFormData(): Boolean = prefs.getBoolean(KEY_SAVE_FORM_DATA, false)
    fun setSaveFormData(value: Boolean) = prefs.edit().putBoolean(KEY_SAVE_FORM_DATA, value).apply()

    fun webDarkening(): Boolean = prefs.getBoolean(KEY_WEB_DARKENING, true)
    fun setWebDarkening(value: Boolean) = prefs.edit().putBoolean(KEY_WEB_DARKENING, value).apply()

    fun blockedRequests(): Long = prefs.getLong(KEY_BLOCKED_REQUESTS, 0L)
    fun incrementBlockedRequests() =
        prefs.edit().putLong(KEY_BLOCKED_REQUESTS, blockedRequests() + 1).apply()

    fun httpsUpgrades(): Long = prefs.getLong(KEY_HTTPS_UPGRADES, 0L)
    fun incrementHttpsUpgrades() =
        prefs.edit().putLong(KEY_HTTPS_UPGRADES, httpsUpgrades() + 1).apply()

    /** 1.3.0: smooth UI motion toggle (respects accessibility by default when off). */
    fun animationsEnabled(): Boolean = prefs.getBoolean(KEY_ANIMATIONS, true)
    fun setAnimationsEnabled(value: Boolean) =
        prefs.edit().putBoolean(KEY_ANIMATIONS, value).apply()

    /** 1.3.0: reader-only font scale (0.75..1.5), independent of global text zoom. */
    fun readerScale(): Float = prefs.getFloat(KEY_READER_SCALE, 1.0f).coerceIn(0.75f, 1.5f)
    fun setReaderScale(value: Float) =
        prefs.edit().putFloat(KEY_READER_SCALE, value.coerceIn(0.75f, 1.5f)).apply()

    /** DownloadManager ids created by this app, oldest first. */
    fun downloadIds(): List<Long> {
        val stored = prefs.getStringSet(KEY_DOWNLOAD_IDS, null) ?: return emptyList()
        return stored.mapNotNull { it.toLongOrNull() }.sorted()
    }

    fun addDownloadId(id: Long) {
        val ids = downloadIds().toMutableList()
        if (id !in ids) ids.add(id)
        while (ids.size > MAX_STORED_DOWNLOAD_IDS) ids.removeAt(0)
        saveDownloadIds(ids)
    }

    fun removeDownloadId(id: Long) {
        val ids = downloadIds().toMutableList()
        if (ids.remove(id)) saveDownloadIds(ids)
    }

    private fun saveDownloadIds(ids: List<Long>) =
        prefs.edit().putStringSet(KEY_DOWNLOAD_IDS, ids.map { it.toString() }.toSet()).apply()

    /** Mirrors current consent categories into user-facing settings after grant or withdrawal. */
    fun syncConsent(): Boolean {
        val consent = consentStore.get()
        val valid = ConsentPolicy.isValid(consent)
        val saveHistory = valid && ConsentPolicy.effectiveSaveHistory(consent)
        val autoUpdates = valid && ConsentPolicy.effectiveAutoCheckUpdates(consent)
        val thirdPartyAllowed = valid && ConsentPolicy.canAllowThirdPartyCookies(consent)
        prefs.edit()
            .putBoolean(KEY_SAVE_HISTORY, saveHistory)
            .putBoolean(KEY_AUTO_CHECK_UPDATES, autoUpdates)
            .putBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, !thirdPartyAllowed ||
                prefs.getBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, true))
            .apply()
        return valid
    }

    /** Clears locally stored personal data flags; database and WebView data are cleared by caller. */
    fun clearPersonalData() {
        prefs.edit()
            .putString(KEY_TABS_STATE, "")
            .putStringSet(KEY_DOWNLOAD_IDS, emptySet())
            .putLong(KEY_BLOCKED_REQUESTS, 0L)
            .putLong(KEY_HTTPS_UPGRADES, 0L)
            .putBoolean(KEY_SAVE_HISTORY, false)
            .putBoolean(KEY_AUTO_CHECK_UPDATES, false)
            .putBoolean(KEY_SAVE_FORM_DATA, false)
            .putBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, true)
            .apply()
        consentStore.clear()
    }

    private fun snapTextZoom(value: Int): Int =
        (((value.coerceIn(50, 200) + 12) / 25) * 25).coerceIn(50, 200)

    companion object {
        private const val FILE = "qingzhou_prefs"
        private const val KEY_SEARCH_ENGINE = "search_engine"
        private const val KEY_SAVE_HISTORY = "save_history"
        private const val KEY_BLOCK_THIRD_PARTY_COOKIES = "block_third_party_cookies"
        private const val KEY_DESKTOP_MODE = "desktop_mode"
        private const val KEY_ZOOM_ENABLED = "zoom_enabled"
        private const val KEY_BLOCK_IMAGES = "block_images"
        private const val KEY_SAFE_BROWSING = "safe_browsing"
        private const val KEY_TABS_STATE = "tabs_state"
        private const val KEY_DOWNLOAD_IDS = "download_ids"
        private const val KEY_DATA_RESET_VERSION = "data_reset_version"
        private const val KEY_DATA_RESET_PENDING = "data_reset_pending"
        private const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
        private const val KEY_UPDATE_DOWNLOAD_ID = "update_download_id"
        private const val KEY_UPDATE_STATE = "update_state"
        private const val KEY_UPDATE_VERSION = "update_version"
        private const val KEY_UPDATE_SHA256 = "update_sha256"
        private const val KEY_UPDATE_PENDING_INSTALL = "update_pending_install"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_TEXT_ZOOM = "text_zoom_percent"
        private const val KEY_BLOCK_TRACKERS = "block_trackers"
        private const val KEY_HTTPS_FIRST = "https_first"
        private const val KEY_SAVE_FORM_DATA = "save_form_data"
        private const val KEY_WEB_DARKENING = "web_darkening"
        private const val KEY_BLOCKED_REQUESTS = "blocked_requests"
        private const val KEY_HTTPS_UPGRADES = "https_upgrades"
        private const val KEY_ANIMATIONS = "animations_enabled"
        private const val KEY_READER_SCALE = "reader_scale"
        private const val MAX_STORED_DOWNLOAD_IDS = 100
    }
}
