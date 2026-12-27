package com.siyang.qingzhou;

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

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

/** All browser settings live here; changes are persisted immediately and applied on resume. */
public class SettingsActivity extends AppCompatActivity {

    private Prefs prefs;
    private TextView searchEngineValue;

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
        if (widthDp >= 720) {
            ViewGroup.LayoutParams params = container.getLayoutParams();
            params.width = getResources().getDimensionPixelSize(R.dimen.content_max_width);
            container.setLayoutParams(params);
        }

        searchEngineValue = findViewById(R.id.value_search_engine);
        TextView versionValue = findViewById(R.id.value_version);
        versionValue.setText(getString(R.string.settings_about_desc, BuildConfig.VERSION_NAME));

        findViewById(R.id.row_search_engine).setOnClickListener(v -> chooseSearchEngine());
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

        updateSearchEngineValue();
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
