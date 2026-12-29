package com.siyang.qingzhou;

import android.app.DownloadManager;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebViewDatabase;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

/** All browser settings live here; changes are persisted immediately and applied on resume. */
public class SettingsActivity extends AppCompatActivity {

    private Prefs prefs;
    private TextView searchEngineValue;
    private TextView themeValue;
    private boolean receiverRegistered;

    private final UpdateDownloadReceiver updateReceiver = new UpdateDownloadReceiver();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean watch = UiUtils.isWatch(this);
        setContentView(watch ? R.layout.activity_settings_watch : R.layout.activity_settings);
        UiUtils.applyEdgeToEdge(this, findViewById(R.id.root));

        prefs = new Prefs(this);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            toolbar.setNavigationOnClickListener(v -> finish());
        }
        View watchBack = findViewById(R.id.watch_back);
        if (watchBack != null) {
            watchBack.setOnClickListener(v -> finish());
        }

        int widthDp = getResources().getConfiguration().screenWidthDp;
        View container = findViewById(R.id.settings_container);
        if (widthDp >= 720 && container != null) {
            ViewGroup.LayoutParams params = container.getLayoutParams();
            params.width = getResources().getDimensionPixelSize(R.dimen.content_max_width);
            container.setLayoutParams(params);
        }

        searchEngineValue = findViewById(R.id.value_search_engine);
        themeValue = findViewById(R.id.value_theme);
        TextView versionValue = findViewById(R.id.value_version);
        versionValue.setText(getString(R.string.settings_about_desc, BuildConfig.VERSION_NAME));
        TextView checkUpdateValue = findViewById(R.id.value_check_update);
        checkUpdateValue.setText(getString(R.string.settings_check_update_desc, BuildConfig.VERSION_NAME));

        findViewById(R.id.row_search_engine).setOnClickListener(v -> chooseSearchEngine());
        findViewById(R.id.row_theme).setOnClickListener(v -> chooseTheme());
        findViewById(R.id.row_check_update).setOnClickListener(v -> checkForUpdates(true));
        findViewById(R.id.row_clear_data).setOnClickListener(v -> confirmClearBrowsingData());
        findViewById(R.id.row_about).setOnClickListener(v -> showAbout());

        bindSwitch(R.id.switch_history, R.id.row_history, prefs.saveHistory(), prefs::setSaveHistory);
        bindSwitch(R.id.switch_cookies, R.id.row_cookies, prefs.blockThirdPartyCookies(),
                prefs::setBlockThirdPartyCookies);
        bindSwitch(R.id.switch_safe_browsing, R.id.row_safe_browsing, prefs.safeBrowsing(),
                prefs::setSafeBrowsing);
        bindSwitch(R.id.switch_desktop, R.id.row_desktop, prefs.desktopMode(), prefs::setDesktopMode);
        bindSwitch(R.id.switch_zoom, R.id.row_zoom, prefs.zoomEnabled(), prefs::setZoomEnabled);
        bindSwitch(R.id.switch_images, R.id.row_images, prefs.blockImages(), prefs::setBlockImages);
        bindSwitch(R.id.switch_auto_update, R.id.row_auto_update, prefs.autoCheckUpdates(),
                prefs::setAutoCheckUpdates);

        updateSearchEngineValue();
        updateThemeValue();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(this, updateReceiver,
                    new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                    ContextCompat.RECEIVER_NOT_EXPORTED);
            receiverRegistered = true;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (receiverRegistered) {
            unregisterReceiver(updateReceiver);
            receiverRegistered = false;
        }
    }

    private void bindSwitch(int switchId, int rowId, boolean initial, SwitchSetter setter) {
        MaterialSwitch toggle = findViewById(switchId);
        toggle.setChecked(initial);
        toggle.setOnCheckedChangeListener((buttonView, isChecked) -> setter.set(isChecked));
        View row = findViewById(rowId);
        row.setOnClickListener(v -> toggle.toggle());
    }

    private void updateSearchEngineValue() {
        searchEngineValue.setText(prefs.searchEngine().labelRes());
    }

    private void updateThemeValue() {
        themeValue.setText(UiUtils.themeLabelRes(prefs.themeMode()));
    }

    private void chooseSearchEngine() {
        SearchEngine[] engines = SearchEngine.values();
        String[] labels = new String[engines.length];
        int checked = 0;
        SearchEngine current = prefs.searchEngine();
        for (int i = 0; i < engines.length; i++) {
            labels[i] = getString(engines[i].labelRes());
            if (engines[i] == current) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_search_engine_dialog)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    prefs.setSearchEngine(engines[which]);
                    updateSearchEngineValue();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void chooseTheme() {
        String[] labels = {
                getString(R.string.settings_theme_system),
                getString(R.string.settings_theme_light),
                getString(R.string.settings_theme_dark)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_theme)
                .setSingleChoiceItems(labels, prefs.themeMode(), (dialog, which) -> {
                    prefs.setThemeMode(which);
                    UiUtils.applyThemeMode(which);
                    updateThemeValue();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void checkForUpdates(boolean manual) {
        UpdateChecker.checkAsync((info, networkError) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            prefs.setLastUpdateCheckAt(System.currentTimeMillis());
            if (info != null) {
                showUpdateDialog(info);
            } else if (manual) {
                Toast.makeText(this,
                        networkError ? R.string.update_check_failed : R.string.update_no_update,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showUpdateDialog(UpdateInfo info) {
        String notes = info.notes.trim();
        if (notes.length() > 600) {
            notes = notes.substring(0, 600) + "…";
        }
        if (notes.isEmpty()) {
            notes = info.title.isEmpty() ? info.version : info.title;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.update_found_title, info.displayVersion()))
                .setMessage(getString(R.string.update_found_message, info.displayVersion(), notes))
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.update_download_title,
                        (dialog, which) -> UpdateInstaller.downloadAndInstall(this, info, prefs))
                .show();
    }

    private void confirmClearBrowsingData() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_clear_confirm_title)
                .setMessage(R.string.settings_clear_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_clear, (dialog, which) -> clearBrowsingData())
                .show();
    }

    private void clearBrowsingData() {
        BrowserDatabase.getInstance(this).clearHistory();

        CookieManager cookies = CookieManager.getInstance();
        cookies.removeAllCookies(null);
        cookies.flush();

        WebStorage.getInstance().deleteAllData();
        WebViewDatabase webDb = WebViewDatabase.getInstance(this);
        webDb.clearFormData();
        webDb.clearHttpAuthUsernamePassword();

        // MainActivity watches this counter and clears the WebView disk/memory cache on resume.
        prefs.bumpDataResetVersion();
        Toast.makeText(this, R.string.settings_clear_done, Toast.LENGTH_SHORT).show();
    }

    private void showAbout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_about_title)
                .setMessage(getString(R.string.settings_about_message, BuildConfig.VERSION_NAME))
                .setPositiveButton(R.string.action_close, null)
                .show();
    }

    private interface SwitchSetter {
        void set(boolean value);
    }
}
