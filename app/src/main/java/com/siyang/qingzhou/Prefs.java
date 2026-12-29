package com.siyang.qingzhou;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Typed wrapper around the app's private SharedPreferences. */
public final class Prefs {

    private static final String FILE = "qingzhou_prefs";

    private static final String KEY_SEARCH_ENGINE = "search_engine";
    private static final String KEY_SAVE_HISTORY = "save_history";
    private static final String KEY_BLOCK_THIRD_PARTY_COOKIES = "block_third_party_cookies";
    private static final String KEY_DESKTOP_MODE = "desktop_mode";
    private static final String KEY_ZOOM_ENABLED = "zoom_enabled";
    private static final String KEY_BLOCK_IMAGES = "block_images";
    private static final String KEY_SAFE_BROWSING = "safe_browsing";
    private static final String KEY_TABS_STATE = "tabs_state";
    private static final String KEY_DOWNLOAD_IDS = "download_ids";
    private static final String KEY_DATA_RESET_VERSION = "data_reset_version";
    private static final String KEY_DATA_RESET_PENDING = "data_reset_pending";
    private static final String KEY_AUTO_CHECK_UPDATES = "auto_check_updates";
    private static final String KEY_UPDATE_DOWNLOAD_ID = "update_download_id";
    private static final String KEY_LAST_UPDATE_CHECK = "last_update_check";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_TEXT_ZOOM = "text_zoom_percent";
    private static final String KEY_BLOCK_TRACKERS = "block_trackers";
    private static final String KEY_HTTPS_FIRST = "https_first";
    private static final String KEY_SAVE_FORM_DATA = "save_form_data";
    private static final String KEY_WEB_DARKENING = "web_darkening";
    private static final String KEY_BLOCKED_REQUESTS = "blocked_requests";
    private static final String KEY_HTTPS_UPGRADES = "https_upgrades";

    private static final int MAX_STORED_DOWNLOAD_IDS = 100;

    private final SharedPreferences prefs;

    public Prefs(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public SearchEngine searchEngine() {
        return SearchEngine.fromId(prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.BING.id()));
    }

    public void setSearchEngine(SearchEngine engine) {
        prefs.edit().putString(KEY_SEARCH_ENGINE, (engine == null ? SearchEngine.BING : engine).id()).apply();
    }

    public boolean saveHistory() {
        return prefs.getBoolean(KEY_SAVE_HISTORY, true);
    }

    public void setSaveHistory(boolean value) {
        prefs.edit().putBoolean(KEY_SAVE_HISTORY, value).apply();
    }

    public boolean blockThirdPartyCookies() {
        return prefs.getBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, true);
    }

    public void setBlockThirdPartyCookies(boolean value) {
        prefs.edit().putBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, value).apply();
    }

    public boolean desktopMode() {
        return prefs.getBoolean(KEY_DESKTOP_MODE, false);
    }

    public void setDesktopMode(boolean value) {
        prefs.edit().putBoolean(KEY_DESKTOP_MODE, value).apply();
    }

    public boolean zoomEnabled() {
        return prefs.getBoolean(KEY_ZOOM_ENABLED, true);
    }

    public void setZoomEnabled(boolean value) {
        prefs.edit().putBoolean(KEY_ZOOM_ENABLED, value).apply();
    }

    public boolean blockImages() {
        return prefs.getBoolean(KEY_BLOCK_IMAGES, false);
    }

    public void setBlockImages(boolean value) {
        prefs.edit().putBoolean(KEY_BLOCK_IMAGES, value).apply();
    }

    public boolean safeBrowsing() {
        return prefs.getBoolean(KEY_SAFE_BROWSING, true);
    }

    public void setSafeBrowsing(boolean value) {
        prefs.edit().putBoolean(KEY_SAFE_BROWSING, value).apply();
    }

    public String tabsState() {
        return prefs.getString(KEY_TABS_STATE, "");
    }

    public void setTabsState(String json) {
        prefs.edit().putString(KEY_TABS_STATE, json == null ? "" : json).apply();
    }

    public int dataResetVersion() {
        return prefs.getInt(KEY_DATA_RESET_VERSION, 0);
    }

    public void bumpDataResetVersion() {
        prefs.edit()
                .putInt(KEY_DATA_RESET_VERSION, dataResetVersion() + 1)
                .putBoolean(KEY_DATA_RESET_PENDING, true)
                .apply();
    }

    public boolean dataResetPending() {
        return prefs.getBoolean(KEY_DATA_RESET_PENDING, false);
    }

    public void setDataResetPending(boolean pending) {
        prefs.edit().putBoolean(KEY_DATA_RESET_PENDING, pending).apply();
    }

    public boolean autoCheckUpdates() {
        return prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true);
    }

    public void setAutoCheckUpdates(boolean value) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, value).apply();
    }

    /** DownloadManager id of the in-progress update APK, or -1. */
    public long updateDownloadId() {
        return prefs.getLong(KEY_UPDATE_DOWNLOAD_ID, -1L);
    }

    public void setUpdateDownloadId(long id) {
        prefs.edit().putLong(KEY_UPDATE_DOWNLOAD_ID, id).apply();
    }

    public long lastUpdateCheckAt() {
        return prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L);
    }

    public void setLastUpdateCheckAt(long timestamp) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, timestamp).apply();
    }

    /** 0 = follow system, 1 = light, 2 = dark. */
    public int themeMode() {
        int mode = prefs.getInt(KEY_THEME_MODE, 0);
        return (mode >= 0 && mode <= 2) ? mode : 0;
    }

    public void setThemeMode(int mode) {
        prefs.edit().putInt(KEY_THEME_MODE, mode >= 0 && mode <= 2 ? mode : 0).apply();
    }

    /** WebView text zoom percentage, clamped to 50..200 in 25% steps. */
    public int textZoomPercent() {
        int value = prefs.getInt(KEY_TEXT_ZOOM, 100);
        if (value < 50) {
            return 50;
        }
        if (value > 200) {
            return 200;
        }
        return ((value + 12) / 25) * 25;
    }

    public void setTextZoomPercent(int value) {
        int clamped = Math.max(50, Math.min(200, value));
        clamped = ((clamped + 12) / 25) * 25;
        prefs.edit().putInt(KEY_TEXT_ZOOM, clamped).apply();
    }

    public boolean blockTrackers() {
        return prefs.getBoolean(KEY_BLOCK_TRACKERS, true);
    }

    public void setBlockTrackers(boolean value) {
        prefs.edit().putBoolean(KEY_BLOCK_TRACKERS, value).apply();
    }

    public boolean httpsFirst() {
        return prefs.getBoolean(KEY_HTTPS_FIRST, true);
    }

    public void setHttpsFirst(boolean value) {
        prefs.edit().putBoolean(KEY_HTTPS_FIRST, value).apply();
    }

    public boolean saveFormData() {
        return prefs.getBoolean(KEY_SAVE_FORM_DATA, false);
    }

    public void setSaveFormData(boolean value) {
        prefs.edit().putBoolean(KEY_SAVE_FORM_DATA, value).apply();
    }

    public boolean webDarkening() {
        return prefs.getBoolean(KEY_WEB_DARKENING, true);
    }

    public void setWebDarkening(boolean value) {
        prefs.edit().putBoolean(KEY_WEB_DARKENING, value).apply();
    }

    public long blockedRequests() {
        return prefs.getLong(KEY_BLOCKED_REQUESTS, 0L);
    }

    public void incrementBlockedRequests() {
        prefs.edit().putLong(KEY_BLOCKED_REQUESTS, blockedRequests() + 1).apply();
    }

    public long httpsUpgrades() {
        return prefs.getLong(KEY_HTTPS_UPGRADES, 0L);
    }

    public void incrementHttpsUpgrades() {
        prefs.edit().putLong(KEY_HTTPS_UPGRADES, httpsUpgrades() + 1).apply();
    }

    /** DownloadManager ids created by this app, oldest first. */
    public List<Long> downloadIds() {
        List<Long> result = new ArrayList<>();
        Set<String> stored = prefs.getStringSet(KEY_DOWNLOAD_IDS, null);
        if (stored == null) {
            return result;
        }
        for (String value : stored) {
            try {
                result.add(Long.parseLong(value));
            } catch (NumberFormatException ignored) {
                // Ignore malformed entries written by older versions.
            }
        }
        result.sort(Long::compareTo);
        return result;
    }

    public void addDownloadId(long id) {
        List<Long> ids = downloadIds();
        if (!ids.contains(id)) {
            ids.add(id);
        }
        while (ids.size() > MAX_STORED_DOWNLOAD_IDS) {
            ids.remove(0);
        }
        saveDownloadIds(ids);
    }

    public void removeDownloadId(long id) {
        List<Long> ids = downloadIds();
        if (ids.remove(id)) {
            saveDownloadIds(ids);
        }
    }

    private void saveDownloadIds(List<Long> ids) {
        Set<String> values = new HashSet<>();
        for (Long id : ids) {
            values.add(String.valueOf(id));
        }
        prefs.edit().putStringSet(KEY_DOWNLOAD_IDS, values).apply();
    }
}
