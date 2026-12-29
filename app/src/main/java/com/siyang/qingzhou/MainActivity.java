package com.siyang.qingzhou;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.print.PrintManager;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebStorage;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewDatabase;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Single-activity browser shell. The XML layout is selected by Android's resource system
 * (compact phone / sw600dp rail / sw900dp rail + side panel), with an explicit watch layout.
 */
public class MainActivity extends AppCompatActivity {

    public static final String ACTION_NEW_TAB = "com.siyang.qingzhou.ACTION_NEW_TAB";
    public static final String ACTION_OPEN_LIBRARY = "com.siyang.qingzhou.ACTION_OPEN_LIBRARY";
    public static final String ACTION_OPEN_SETTINGS = "com.siyang.qingzhou.ACTION_OPEN_SETTINGS";

    private static final int MAX_TABS = TabStore.MAX_TABS;

    private Prefs prefs;
    private BrowserDatabase database;
    private DownloadManager downloadManager;

    private final List<BrowserTab> tabs = new ArrayList<>();
    private BrowserTab current;
    private long nextTabId = 1;
    private String baseUserAgent;
    private TabsSheet tabsSheet;

    private boolean watchLayout;
    private boolean findBarVisible;
    private boolean appliedNightMode;
    private boolean updateReceiverRegistered;
    private boolean incognito;
    private int lastProgress = 100;
    private final Set<String> httpsFailedHosts = new HashSet<>();
    private final Set<String> httpsAttempts = new HashSet<>();
    private final UpdateDownloadReceiver updateDownloadReceiver = new UpdateDownloadReceiver();

    private View root;
    private AutoCompleteTextView urlBar;
    private ArrayAdapter<String> suggestionAdapter;
    private View incognitoBanner;
    private View btnExitIncognito;
    private ImageButton btnRefresh;
    private ImageView urlIcon;
    private ImageButton btnStar;
    private ImageButton btnMore;
    private ImageButton btnBack;
    private ImageButton btnForward;
    private ImageButton btnHome;
    private ImageButton btnTabs;
    private ImageButton btnLibrary;
    private ImageButton btnSettings;
    private ImageButton btnTogglePanel;
    private ProgressBar progressBar;
    private FrameLayout webContainer;
    private View sidePanel;
    private LinearLayout sidePanelContent;
    private TextView tabCountBadge;
    private TextView watchTitle;
    private View findBar;
    private EditText findInput;
    private TextView findCount;
    private View errorPanel;
    private ImageView errorIcon;
    private TextView errorTitle;
    private TextView errorMessage;
    private MaterialButton errorRetry;

    private SearchEngine appliedSearchEngine;
    private boolean appliedDesktopMode;
    private boolean appliedBlockImages;
    private boolean appliedZoom;
    private boolean appliedSafeBrowsing;
    private boolean appliedBlockCookies;
    private boolean appliedSaveFormData;
    private boolean appliedWebDarkening;
    private int appliedTextZoom;
    private int appliedResetVersion;

    private ValueCallback<Uri[]> filePathCallback;
    private PendingDownload pendingDownload;

    private final ActivityResultLauncher<Intent> fileChooserLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Uri[] results = null;
                if (filePathCallback != null && result.getResultCode() == Activity.RESULT_OK
                        && result.getData() != null) {
                    Intent data = result.getData();
                    ClipData clip = data.getClipData();
                    if (clip != null && clip.getItemCount() > 0) {
                        List<Uri> uris = new ArrayList<>();
                        for (int i = 0; i < clip.getItemCount(); i++) {
                            Uri uri = clip.getItemAt(i).getUri();
                            if (uri != null) {
                                uris.add(uri);
                            }
                        }
                        if (!uris.isEmpty()) {
                            results = uris.toArray(new Uri[0]);
                        }
                    } else if (data.getData() != null) {
                        results = new Uri[]{data.getData()};
                    }
                }
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(results);
                    filePathCallback = null;
                }
            });

    private final ActivityResultLauncher<String> downloadPermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                PendingDownload pending = pendingDownload;
                pendingDownload = null;
                if (pending == null) {
                    return;
                }
                if (granted) {
                    enqueueDownload(pending);
                } else {
                    Toast.makeText(this, R.string.toast_download_permission_denied, Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> libraryLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null) {
                    return;
                }
                String url = result.getData().getStringExtra(LibraryActivity.EXTRA_OPEN_URL);
                if (url == null) {
                    return;
                }
                boolean newTab = result.getData().getBooleanExtra(LibraryActivity.EXTRA_OPEN_NEW_TAB, false);
                if (newTab) {
                    newTab(url, true);
                } else {
                    navigateToUrl(url);
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = new Prefs(this);
        database = BrowserDatabase.getInstance(this);
        downloadManager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);

        watchLayout = UiUtils.isWatch(this);
        setContentView(watchLayout ? R.layout.activity_main_watch : R.layout.activity_main);
        root = findViewById(R.id.root);
        UiUtils.applyEdgeToEdge(this, root);

        bindViews();
        setupListeners();
        setupSuggestions();
        initPreferenceSnapshot();
        updateIncognitoUi();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        });

        // A VIEW intent (link tapped in another app) opens in a new tab; a cold start with no
        // saved tabs uses it as the first tab.
        openSavedTabs(extractWebUrl(getIntent()));
        handleShortcutIntent(getIntent());

        appliedNightMode = UiUtils.isNightMode(this);
        ShortcutHelper.publish(this);
        if (prefs.autoCheckUpdates() && hasNetwork()) {
            checkForUpdates(false);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (handleShortcutIntent(intent)) {
            return;
        }
        String url = extractWebUrl(intent);
        if (url != null) {
            if (tabs.size() >= MAX_TABS) {
                navigateToUrl(url);
            } else {
                newTab(url, true);
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (current != null) {
            current.webView.onResume();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!updateReceiverRegistered) {
            ContextCompat.registerReceiver(this, updateDownloadReceiver,
                    new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                    ContextCompat.RECEIVER_NOT_EXPORTED);
            updateReceiverRegistered = true;
        }
        boolean night = UiUtils.isNightMode(this);
        if (night != appliedNightMode) {
            appliedNightMode = night;
            for (BrowserTab tab : tabs) {
                if (tab.home && !tab.destroyed) {
                    loadInto(tab, UrlUtils.HOME);
                }
            }
        }
        applyPrefsIfChanged();
        updateUiForCurrentTab();
        renderSidePanel();
        refreshTabsSheet();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (updateReceiverRegistered) {
            unregisterReceiver(updateDownloadReceiver);
            updateReceiverRegistered = false;
        }
        saveTabs();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onStop() {
        super.onStop();
        for (BrowserTab tab : tabs) {
            tab.webView.onPause();
        }
        saveTabs();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onDestroy() {
        if (tabsSheet != null) {
            tabsSheet.dismiss();
            tabsSheet = null;
        }
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        for (BrowserTab tab : tabs) {
            if (webContainer != null && tab.webView.getParent() == webContainer) {
                webContainer.removeView(tab.webView);
            }
            tab.destroy();
        }
        tabs.clear();
        current = null;
        super.onDestroy();
    }

    // ---------------------------------------------------------------------------------------
    // View binding and listeners
    // ---------------------------------------------------------------------------------------

    private void bindViews() {
        urlBar = findViewById(R.id.url_bar);
        urlIcon = findViewById(R.id.url_icon);
        btnRefresh = findViewById(R.id.btn_refresh);
        incognitoBanner = findViewById(R.id.incognito_banner);
        btnExitIncognito = findViewById(R.id.btn_exit_incognito);
        btnStar = findViewById(R.id.btn_star);
        btnMore = findViewById(R.id.btn_more);
        btnBack = findViewById(R.id.btn_back);
        btnForward = findViewById(R.id.btn_forward);
        btnHome = findViewById(R.id.btn_home);
        btnTabs = findViewById(R.id.btn_tabs);
        btnLibrary = findViewById(R.id.btn_library);
        btnSettings = findViewById(R.id.btn_settings);
        btnTogglePanel = findViewById(R.id.btn_toggle_panel);
        progressBar = findViewById(R.id.progress_bar);
        webContainer = findViewById(R.id.web_container);
        sidePanel = findViewById(R.id.side_panel);
        sidePanelContent = findViewById(R.id.side_panel_content);
        tabCountBadge = findViewById(R.id.tab_count_badge);
        watchTitle = findViewById(R.id.watch_title);
        findBar = findViewById(R.id.find_bar);
        findInput = findViewById(R.id.find_input);
        findCount = findViewById(R.id.find_count);
        errorPanel = findViewById(R.id.error_panel);
        errorIcon = findViewById(R.id.error_icon);
        errorTitle = findViewById(R.id.error_title);
        errorMessage = findViewById(R.id.error_message);
        errorRetry = findViewById(R.id.error_retry);

        if (watchLayout && errorPanel instanceof LinearLayout) {
            tuneErrorPanelForWatch((LinearLayout) errorPanel);
        }
    }

    private void tuneErrorPanelForWatch(LinearLayout panel) {
        panel.setPadding(UiUtils.dp(this, 8), UiUtils.dp(this, 8),
                UiUtils.dp(this, 8), UiUtils.dp(this, 8));
        errorIcon.setVisibility(View.GONE);
        errorTitle.setTextSize(14);
        errorMessage.setTextSize(11);
        errorMessage.setMaxLines(3);
        errorRetry.setTextSize(12);
        LinearLayout.LayoutParams titleParams = (LinearLayout.LayoutParams) errorTitle.getLayoutParams();
        titleParams.topMargin = 0;
        errorTitle.setLayoutParams(titleParams);
        LinearLayout.LayoutParams messageParams = (LinearLayout.LayoutParams) errorMessage.getLayoutParams();
        messageParams.topMargin = UiUtils.dp(this, 2);
        errorMessage.setLayoutParams(messageParams);
        LinearLayout.LayoutParams retryParams = (LinearLayout.LayoutParams) errorRetry.getLayoutParams();
        retryParams.topMargin = UiUtils.dp(this, 8);
        errorRetry.setLayoutParams(retryParams);
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> goBack());
        btnForward.setOnClickListener(v -> goForward());
        btnTabs.setOnClickListener(v -> showTabsSheet());
        btnMore.setOnClickListener(this::showMoreMenu);
        if (btnRefresh != null) {
            btnRefresh.setOnClickListener(v -> reloadCurrent());
        }
        if (urlIcon != null) {
            urlIcon.setOnClickListener(v -> showSiteInfo());
        }
        if (incognitoBanner != null) {
            incognitoBanner.setOnClickListener(v -> {
            });
        }
        if (btnExitIncognito != null) {
            btnExitIncognito.setOnClickListener(v -> exitIncognito());
        }
        if (btnBack != null) {
            btnBack.setOnLongClickListener(v -> showNavigationHistory(true));
        }
        if (btnForward != null) {
            btnForward.setOnLongClickListener(v -> showNavigationHistory(false));
        }

        if (btnHome != null) {
            btnHome.setOnClickListener(v -> navigateToUrl(UrlUtils.HOME));
        }
        if (btnLibrary != null) {
            btnLibrary.setOnClickListener(v -> openLibrary(LibraryActivity.TAB_BOOKMARKS));
        }
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        }
        if (btnTogglePanel != null) {
            btnTogglePanel.setOnClickListener(v -> toggleSidePanel());
        }
        if (btnStar != null) {
            btnStar.setOnClickListener(v -> toggleBookmark());
        }
        if (watchTitle != null) {
            watchTitle.setOnClickListener(v -> showWatchUrlDialog());
        }

        if (urlBar != null) {
            urlBar.setOnEditorActionListener((v, actionId, event) -> {
                boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN;
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_SEND || enter) {
                    submitAddressBar();
                    return true;
                }
                return false;
            });
            urlBar.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    if (current != null && !current.home) {
                        urlBar.setText(current.url);
                    }
                    refreshSuggestions("");
                    urlBar.post(() -> urlBar.selectAll());
                } else {
                    updateUrlBar();
                }
            });
        }

        if (sidePanelContent != null) {
            View all = findViewById(R.id.side_all);
            if (all != null) {
                all.setOnClickListener(v -> openLibrary(LibraryActivity.TAB_BOOKMARKS));
            }
        }
        if (errorRetry != null) {
            errorRetry.setOnClickListener(v -> retryCurrentError());
        }
        if (findBar != null) {
            setupFindBar();
        }
    }

    private void setupFindBar() {
        View close = findViewById(R.id.find_close);
        View prev = findViewById(R.id.find_prev);
        View next = findViewById(R.id.find_next);
        if (close != null) {
            close.setOnClickListener(v -> hideFindBar());
        }
        if (prev != null) {
            prev.setOnClickListener(v -> findNext(false));
        }
        if (next != null) {
            next.setOnClickListener(v -> findNext(true));
        }
        findInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!findBarVisible || current == null) {
                    return;
                }
                String query = s.toString().trim();
                if (query.isEmpty()) {
                    current.webView.clearMatches();
                    findCount.setText("");
                } else {
                    current.webView.findAllAsync(query);
                }
            }
        });
        findInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                findNext(true);
                return true;
            }
            return false;
        });
    }

    private final java.util.Map<String, String> suggestionTargets = new java.util.LinkedHashMap<>();

    private void setupSuggestions() {
        if (urlBar == null) {
            return;
        }
        suggestionAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, new ArrayList<>());
        urlBar.setAdapter(suggestionAdapter);
        urlBar.setOnItemClickListener((parent, view, position, id) -> {
            String chosen = (String) parent.getItemAtPosition(position);
            String target = suggestionTargets.get(chosen);
            if (target != null) {
                urlBar.clearFocus();
                hideKeyboard(urlBar);
                navigateToUrl(target);
            }
        });
        urlBar.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refreshSuggestions(s.toString());
            }
        });
    }

    private void refreshSuggestions(String input) {
        if (suggestionAdapter == null) {
            return;
        }
        suggestionTargets.clear();
        List<String> suggestions = new ArrayList<>();
        String raw = input == null ? "" : input.trim();
        String query = raw.toLowerCase(Locale.ROOT);
        Set<String> seen = new HashSet<>();

        if (!query.isEmpty()) {
            String normalized = UrlUtils.normalizeInput(raw, prefs.searchEngine());
            if (normalized != null && !UrlUtils.isWebUrl(raw)) {
                String label = getString(R.string.settings_search_engine) + " · " + raw;
                suggestions.add(label);
                suggestionTargets.put(label, normalized);
            }
        }
        List<Bookmark> bookmarks = database.recentBookmarks(30);
        for (Bookmark bookmark : bookmarks) {
            if (suggestions.size() >= 7) {
                break;
            }
            String title = bookmark.title == null ? "" : bookmark.title.trim();
            if (title.isEmpty()) {
                title = UrlUtils.fallbackTitle(bookmark.url);
            }
            if (!query.isEmpty() && !title.toLowerCase(Locale.ROOT).contains(query)
                    && !bookmark.url.toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            if (!seen.add(bookmark.url)) {
                continue;
            }
            String label = title + " · " + UrlUtils.prettyUrl(bookmark.url);
            suggestions.add(label);
            suggestionTargets.put(label, bookmark.url);
        }
        for (HistoryItem history : database.recentHistory(60)) {
            if (suggestions.size() >= 7) {
                break;
            }
            String title = history.title == null ? "" : history.title.trim();
            if (title.isEmpty()) {
                title = UrlUtils.fallbackTitle(history.url);
            }
            if (!query.isEmpty() && !title.toLowerCase(Locale.ROOT).contains(query)
                    && !history.url.toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            if (!seen.add(history.url)) {
                continue;
            }
            String label = title + " · " + UrlUtils.prettyUrl(history.url);
            suggestions.add(label);
            suggestionTargets.put(label, history.url);
        }
        suggestionAdapter.clear();
        suggestionAdapter.addAll(suggestions);
        suggestionAdapter.notifyDataSetChanged();
    }

    private boolean handleShortcutIntent(Intent intent) {
        if (intent == null) {
            return false;
        }
        String action = intent.getAction();
        if (ACTION_NEW_TAB.equals(action)) {
            newTab(UrlUtils.HOME, true);
            return true;
        }
        if (ACTION_OPEN_LIBRARY.equals(action)) {
            openLibrary(LibraryActivity.TAB_BOOKMARKS);
            return true;
        }
        if (ACTION_OPEN_SETTINGS.equals(action)) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        return false;
    }

    private void initPreferenceSnapshot() {
        appliedSearchEngine = prefs.searchEngine();
        appliedDesktopMode = prefs.desktopMode();
        appliedBlockImages = prefs.blockImages();
        appliedZoom = prefs.zoomEnabled();
        appliedSafeBrowsing = prefs.safeBrowsing();
        appliedBlockCookies = prefs.blockThirdPartyCookies();
        appliedSaveFormData = prefs.saveFormData();
        appliedWebDarkening = prefs.webDarkening();
        appliedTextZoom = prefs.textZoomPercent();
        appliedResetVersion = prefs.dataResetVersion() - (prefs.dataResetPending() ? 1 : 0);
    }

    private void applyPrefsIfChanged() {
        if (current == null && tabs.isEmpty()) {
            initPreferenceSnapshot();
            return;
        }
        boolean reloadNeeded = false;
        SearchEngine engine = prefs.searchEngine();
        if (engine != appliedSearchEngine) {
            appliedSearchEngine = engine;
            if (current != null && current.home) {
                loadInto(current, UrlUtils.HOME);
            }
        }

        boolean desktop = prefs.desktopMode();
        if (desktop != appliedDesktopMode) {
            appliedDesktopMode = desktop;
            String ua = desktop ? UrlUtils.DESKTOP_USER_AGENT : baseUserAgent;
            if (ua != null) {
                for (BrowserTab tab : tabs) {
                    tab.webView.getSettings().setUserAgentString(ua);
                }
            }
            reloadNeeded = true;
        }

        boolean blockImages = prefs.blockImages();
        if (blockImages != appliedBlockImages) {
            appliedBlockImages = blockImages;
            for (BrowserTab tab : tabs) {
                tab.webView.getSettings().setBlockNetworkImage(blockImages);
            }
            reloadNeeded = true;
        }

        boolean zoom = prefs.zoomEnabled();
        if (zoom != appliedZoom) {
            appliedZoom = zoom;
            for (BrowserTab tab : tabs) {
                WebSettings settings = tab.webView.getSettings();
                settings.setSupportZoom(zoom);
                settings.setBuiltInZoomControls(zoom);
            }
        }

        boolean safeBrowsing = prefs.safeBrowsing();
        if (safeBrowsing != appliedSafeBrowsing) {
            appliedSafeBrowsing = safeBrowsing;
            for (BrowserTab tab : tabs) {
                tab.webView.getSettings().setSafeBrowsingEnabled(safeBrowsing);
            }
        }

        boolean cookies = prefs.blockThirdPartyCookies();
        if (cookies != appliedBlockCookies) {
            appliedBlockCookies = cookies;
            CookieManager manager = CookieManager.getInstance();
            manager.setAcceptCookie(!incognito);
            for (BrowserTab tab : tabs) {
                manager.setAcceptThirdPartyCookies(tab.webView, !incognito && !cookies);
            }
            reloadNeeded = true;
        }

        boolean saveFormData = prefs.saveFormData();
        if (saveFormData != appliedSaveFormData) {
            appliedSaveFormData = saveFormData;
            for (BrowserTab tab : tabs) {
                tab.webView.getSettings().setSaveFormData(saveFormData);
            }
        }

        boolean webDarkening = prefs.webDarkening();
        if (webDarkening != appliedWebDarkening) {
            appliedWebDarkening = webDarkening;
            for (BrowserTab tab : tabs) {
                if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                    WebSettingsCompat.setAlgorithmicDarkeningAllowed(tab.webView.getSettings(), webDarkening);
                }
            }
            reloadNeeded = true;
        }

        int textZoom = prefs.textZoomPercent();
        if (textZoom != appliedTextZoom) {
            appliedTextZoom = textZoom;
            for (BrowserTab tab : tabs) {
                tab.webView.getSettings().setTextZoom(textZoom);
            }
        }

        int resetVersion = prefs.dataResetVersion();
        if (resetVersion != appliedResetVersion) {
            appliedResetVersion = resetVersion;
            prefs.setDataResetPending(false);
            for (BrowserTab tab : tabs) {
                tab.webView.clearCache(true);
                tab.webView.clearHistory();
                tab.webView.clearFormData();
                tab.webView.clearMatches();
            }
            if (current != null) {
                if (current.home) {
                    loadInto(current, UrlUtils.HOME);
                } else if (current.error != null) {
                    loadInto(current, current.error.failedUrl);
                } else {
                    current.webView.reload();
                }
            }
            reloadNeeded = false;
        } else if (reloadNeeded) {
            reloadCurrent();
        }
    }

    // ---------------------------------------------------------------------------------------
    // Tab lifecycle
    // ---------------------------------------------------------------------------------------

    private static String extractWebUrl(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction())) {
            return null;
        }
        Uri data = intent.getData();
        if (data == null) {
            return null;
        }
        String value = data.toString();
        return UrlUtils.isWebUrl(value) ? value : null;
    }

    private void openSavedTabs(String launchUrl) {
        TabStore.State state = TabStore.deserialize(prefs.tabsState());
        String firstUrl = launchUrl;
        if (state.tabs.isEmpty()) {
            BrowserTab tab = createTab(firstUrl != null ? firstUrl : UrlUtils.HOME, null);
            tabs.add(tab);
            selectTab(tab, true);
            firstUrl = null;
        } else {
            for (TabStore.Snapshot snapshot : state.tabs) {
                tabs.add(createTab(snapshot.url, snapshot.title));
            }
            int index = Math.max(0, Math.min(state.activeIndex, tabs.size() - 1));
            selectTab(tabs.get(index), true);
        }
        updateTabCountBadge();
        if (firstUrl != null) {
            if (tabs.size() >= MAX_TABS) {
                navigateToUrl(firstUrl);
            } else {
                newTab(firstUrl, true);
            }
        }
    }

    private BrowserTab createTab(String url, String title) {
        WebView web = new WebView(this);
        web.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        web.setBackgroundColor(MaterialColors.getColor(webContainer, android.R.attr.colorBackground));

        BrowserTab tab = new BrowserTab(nextTabId++, web, url == null ? UrlUtils.HOME : url, title);
        configureWebView(web, tab);
        return tab;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView(WebView web, BrowserTab tab) {
        WebSettings settings = web.getSettings();
        if (baseUserAgent == null) {
            baseUserAgent = settings.getUserAgentString();
        }
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setBlockNetworkImage(prefs.blockImages());
        settings.setSupportZoom(prefs.zoomEnabled());
        settings.setBuiltInZoomControls(prefs.zoomEnabled());
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSafeBrowsingEnabled(prefs.safeBrowsing());
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setUserAgentString(prefs.desktopMode() ? UrlUtils.DESKTOP_USER_AGENT : baseUserAgent);
        settings.setDefaultTextEncodingName("utf-8");
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setTextZoom(prefs.textZoomPercent());
        settings.setSaveFormData(prefs.saveFormData());
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, prefs.webDarkening());
        }

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(!incognito);
        cookies.setAcceptThirdPartyCookies(web, !incognito && !prefs.blockThirdPartyCookies());

        web.setVerticalScrollBarEnabled(true);
        web.setHorizontalScrollBarEnabled(false);
        web.setWebViewClient(new TabWebViewClient(tab));
        web.setWebChromeClient(new TabChromeClient(tab));
        web.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimetype, long contentLength) {
                handleDownload(url, userAgent, contentDisposition, mimetype);
            }
        });
        web.setFindListener((activeMatchOrdinal, numberOfMatches, isFinalizing) -> {
            if (tab == current && findBarVisible) {
                updateFindCount(activeMatchOrdinal, numberOfMatches);
            }
        });
        installPullToRefresh(web);
        web.setOnLongClickListener(v -> {
            WebView.HitTestResult result = web.getHitTestResult();
            if (tab == current && result != null
                    && result.getType() != WebView.HitTestResult.UNKNOWN_TYPE) {
                handleLongClick(result);
                return true;
            }
            return false;
        });
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true);
        }
    }

    private BrowserTab newTab(String url, boolean select) {
        if (tabs.size() >= MAX_TABS) {
            Toast.makeText(this, getString(R.string.max_tabs_reached, MAX_TABS), Toast.LENGTH_SHORT).show();
            return null;
        }
        BrowserTab tab = createTab(url == null ? UrlUtils.HOME : url, null);
        tabs.add(tab);
        updateTabCountBadge();
        if (select) {
            selectTab(tab, true);
        }
        persistTabs();
        refreshTabsSheet();
        return tab;
    }

    /** Creates a blank, already-loaded tab used as the target of a user-gesture popup window. */
    private BrowserTab createPopupTab() {
        if (tabs.size() >= MAX_TABS) {
            Toast.makeText(this, getString(R.string.max_tabs_reached, MAX_TABS), Toast.LENGTH_SHORT).show();
            return null;
        }
        BrowserTab tab = createTab("about:blank", null);
        tab.loaded = true;
        tab.pendingUrl = null;
        tab.home = false;
        tab.url = "about:blank";
        tab.title = "新标签页";
        tabs.add(tab);
        updateTabCountBadge();
        return tab;
    }

    private void selectTab(BrowserTab tab, boolean loadIfNeeded) {
        if (tab == null) {
            return;
        }
        if (tab != current) {
            dismissFindBar(true);
            if (current != null) {
                current.webView.onPause();
                if (webContainer.indexOfChild(current.webView) >= 0) {
                    webContainer.removeView(current.webView);
                }
            }
            current = tab;
            if (webContainer.indexOfChild(tab.webView) < 0) {
                webContainer.addView(tab.webView, 0, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            tab.webView.onResume();
        }
        if (loadIfNeeded) {
            loadIfNeeded(tab);
        }
        updateUiForCurrentTab();
        refreshTabsSheet();
        persistTabs();
    }

    private void loadIfNeeded(BrowserTab tab) {
        if (tab.loaded || tab.destroyed) {
            return;
        }
        String url = tab.pendingUrl == null ? UrlUtils.HOME : tab.pendingUrl;
        tab.pendingUrl = null;
        tab.loaded = true;
        loadInto(tab, url);
    }

    private void loadInto(BrowserTab tab, String url) {
        if (tab == null || tab.destroyed) {
            return;
        }
        String target = (url == null || url.trim().isEmpty()) ? UrlUtils.HOME : url;
        tab.error = null;
        tab.loaded = true;
        tab.pendingUrl = null;
        tab.reader = false;
        tab.readerOriginUrl = null;
        tab.home = UrlUtils.isHomeUrl(target);
        tab.url = tab.home ? UrlUtils.HOME : target;
        if (tab == current) {
            hideError();
        }
        if (tab.home) {
            tab.webView.loadDataWithBaseURL(UrlUtils.HOME, buildHomeHtml(), "text/html", "utf-8", null);
        } else {
            tab.webView.loadUrl(tab.url);
        }
        if (tab == current) {
            updateUiForCurrentTab();
        }
    }

    private String buildHomeHtml() {
        return HomePage.build(prefs.searchEngine(), database.recentBookmarks(6),
                UiUtils.isNightMode(this), prefs.blockedRequests(), prefs.httpsUpgrades(),
                database.getReadingItems().size());
    }

    private void closeTab(BrowserTab tab) {
        int index = tabs.indexOf(tab);
        if (index < 0) {
            return;
        }
        boolean wasCurrent = tab == current;
        if (wasCurrent) {
            dismissFindBar(true);
        }
        tabs.remove(tab);
        if (webContainer.indexOfChild(tab.webView) >= 0) {
            webContainer.removeView(tab.webView);
        }
        tab.destroy();
        if (wasCurrent) {
            current = null;
            if (tabs.isEmpty()) {
                BrowserTab home = createTab(UrlUtils.HOME, null);
                tabs.add(home);
                selectTab(home, true);
            } else {
                selectTab(tabs.get(Math.min(index, tabs.size() - 1)), true);
            }
        }
        updateTabCountBadge();
        persistTabs();
        refreshTabsSheet();
    }

    private boolean handleRendererGone(BrowserTab tab) {
        int index = tabs.indexOf(tab);
        if (index < 0) {
            return true;
        }
        boolean wasCurrent = tab == current;
        tabs.remove(tab);
        if (webContainer.indexOfChild(tab.webView) >= 0) {
            webContainer.removeView(tab.webView);
        }
        tab.destroy();
        if (wasCurrent) {
            current = null;
            Toast.makeText(this, R.string.toast_renderer_recovered, Toast.LENGTH_SHORT).show();
            if (tabs.isEmpty()) {
                BrowserTab home = createTab(UrlUtils.HOME, null);
                tabs.add(home);
                selectTab(home, true);
            } else {
                selectTab(tabs.get(Math.min(index, tabs.size() - 1)), true);
            }
        }
        updateTabCountBadge();
        persistTabs();
        refreshTabsSheet();
        return true;
    }

    private void persistTabs() {
        saveTabs();
    }

    private void saveTabs() {
        if (incognito) {
            // Incognito tabs never touch persistent state.
            return;
        }
        if (tabs.isEmpty()) {
            prefs.setTabsState("");
            return;
        }
        List<TabStore.Snapshot> snapshots = new ArrayList<>();
        int active = 0;
        for (int i = 0; i < tabs.size(); i++) {
            BrowserTab tab = tabs.get(i);
            if (tab == current) {
                active = i;
            }
            String url = tab.url;
            if (tab.home || url == null || url.trim().isEmpty()
                    || "about:blank".equalsIgnoreCase(url)) {
                url = UrlUtils.HOME;
            } else if (tab.error != null && !UrlUtils.isHomeUrl(tab.error.failedUrl)) {
                url = tab.error.failedUrl;
            }
            snapshots.add(new TabStore.Snapshot(url, tab.displayTitle()));
        }
        prefs.setTabsState(TabStore.serialize(snapshots, active));
    }

    // ---------------------------------------------------------------------------------------
    // UI updates
    // ---------------------------------------------------------------------------------------

    private void updateUiForCurrentTab() {
        if (current == null) {
            return;
        }
        updateUrlBar();
        updateUrlIcon();
        updateNavButtons();
        updateBookmarkUi();
        updateTabCountBadge();
        if (watchTitle != null) {
            watchTitle.setText(current.displayTitle());
        }
        if (current.error != null) {
            showError(current.error);
        } else {
            hideError();
        }
    }

    private void updateUrlBar() {
        if (urlBar == null || current == null || urlBar.hasFocus()) {
            return;
        }
        urlBar.setText(current.home ? "" : UrlUtils.prettyUrl(current.url));
    }

    private void updateUrlIcon() {
        if (urlIcon == null) {
            return;
        }
        int iconRes;
        int colorAttr;
        if (current == null || current.home) {
            iconRes = R.drawable.ic_search;
            colorAttr = com.google.android.material.R.attr.colorOnSurfaceVariant;
        } else if (UrlUtils.isHttps(current.url)) {
            iconRes = R.drawable.ic_lock;
            colorAttr = androidx.appcompat.R.attr.colorPrimary;
        } else {
            iconRes = R.drawable.ic_globe;
            colorAttr = com.google.android.material.R.attr.colorOnSurfaceVariant;
        }
        urlIcon.setImageResource(iconRes);
        urlIcon.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(urlIcon, colorAttr)));
    }

    private void updateNavButtons() {
        boolean canBack = current != null && current.loaded && current.webView.canGoBack();
        boolean canForward = current != null && current.loaded && current.webView.canGoForward();
        if (btnBack != null) {
            btnBack.setEnabled(canBack);
            btnBack.setAlpha(canBack ? 1f : 0.35f);
        }
        if (btnForward != null) {
            btnForward.setEnabled(canForward);
            btnForward.setAlpha(canForward ? 1f : 0.35f);
        }
    }

    private void updateBookmarkUi() {
        if (btnStar == null) {
            return;
        }
        boolean marked = current != null && !current.home && UrlUtils.isWebUrl(current.url)
                && database.isBookmarked(current.url);
        btnStar.setImageResource(marked ? R.drawable.ic_star_filled : R.drawable.ic_star);
        btnStar.setContentDescription(getString(marked ? R.string.bookmark_remove : R.string.bookmark_add));
        int colorAttr = marked ? androidx.appcompat.R.attr.colorPrimary
                : com.google.android.material.R.attr.colorOnSurfaceVariant;
        btnStar.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(btnStar, colorAttr)));
    }

    private void updateTabCountBadge() {
        int count = tabs.size();
        if (tabCountBadge != null) {
            if (count > 1) {
                tabCountBadge.setText(count > 99 ? "99+" : String.valueOf(count));
                tabCountBadge.setVisibility(View.VISIBLE);
            } else {
                tabCountBadge.setVisibility(View.GONE);
            }
        }
        if (btnTabs != null) {
            btnTabs.setContentDescription(getString(R.string.tabs_title, count));
        }
    }

    private void showError(BrowserTab.PageError error) {
        if (errorPanel == null || error == null) {
            return;
        }
        errorTitle.setText(error.title);
        errorMessage.setText(error.message);
        errorPanel.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        if (errorPanel != null) {
            errorPanel.setVisibility(View.GONE);
        }
    }

    private void retryCurrentError() {
        if (current == null) {
            return;
        }
        String failed = current.error != null ? current.error.failedUrl : current.url;
        current.error = null;
        hideError();
        if (failed == null || UrlUtils.isHomeUrl(failed)) {
            loadInto(current, UrlUtils.HOME);
        } else {
            loadInto(current, failed);
        }
    }

    private void toggleSidePanel() {
        if (sidePanel == null || btnTogglePanel == null) {
            return;
        }
        boolean show = sidePanel.getVisibility() != View.VISIBLE;
        sidePanel.setVisibility(show ? View.VISIBLE : View.GONE);
        btnTogglePanel.setAlpha(show ? 1f : 0.5f);
        if (show) {
            renderSidePanel();
        }
    }

    private void renderSidePanel() {
        if (sidePanelContent == null || sidePanel == null || sidePanel.getVisibility() != View.VISIBLE) {
            return;
        }
        sidePanelContent.removeAllViews();
        List<Bookmark> bookmarks = database.recentBookmarks(5);
        List<HistoryItem> history = database.recentHistory(6);
        if (bookmarks.isEmpty() && history.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.side_empty);
            empty.setTextSize(13);
            empty.setTextColor(MaterialColors.getColor(sidePanelContent,
                    com.google.android.material.R.attr.colorOnSurfaceVariant));
            int pad = UiUtils.dp(this, 8);
            empty.setPadding(pad, UiUtils.dp(this, 16), pad, pad);
            sidePanelContent.addView(empty);
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        if (!bookmarks.isEmpty()) {
            addSideHeader(getString(R.string.side_bookmarks));
            for (Bookmark bookmark : bookmarks) {
                String title = bookmark.title.trim().isEmpty()
                        ? UrlUtils.fallbackTitle(bookmark.url) : bookmark.title;
                addSideLink(inflater, R.drawable.ic_bookmark, title, bookmark.url);
            }
        }
        if (!history.isEmpty()) {
            addSideHeader(getString(R.string.side_recent));
            for (HistoryItem item : history) {
                String title = item.title.trim().isEmpty()
                        ? UrlUtils.fallbackTitle(item.url) : item.title;
                addSideLink(inflater, R.drawable.ic_history, title, item.url);
            }
        }
    }

    private void addSideHeader(String text) {
        TextView header = new TextView(this);
        header.setText(text);
        header.setTextSize(13);
        header.setTypeface(null, android.graphics.Typeface.BOLD);
        header.setTextColor(MaterialColors.getColor(sidePanelContent, androidx.appcompat.R.attr.colorPrimary));
        int padH = UiUtils.dp(this, 8);
        header.setPadding(padH, UiUtils.dp(this, 12), padH, UiUtils.dp(this, 4));
        sidePanelContent.addView(header);
    }

    private void addSideLink(LayoutInflater inflater, int iconRes, String title, String url) {
        View row = inflater.inflate(R.layout.item_side_link, sidePanelContent, false);
        ImageView icon = row.findViewById(R.id.side_icon);
        TextView titleView = row.findViewById(R.id.side_title);
        TextView urlView = row.findViewById(R.id.side_url);
        icon.setImageResource(iconRes);
        titleView.setText(title);
        urlView.setText(UrlUtils.prettyUrl(url));
        row.setOnClickListener(v -> navigateToUrl(url));
        sidePanelContent.addView(row);
    }

    // ---------------------------------------------------------------------------------------
    // Navigation and address bar
    // ---------------------------------------------------------------------------------------

    private void submitAddressBar() {
        if (urlBar == null) {
            return;
        }
        String raw = urlBar.getText().toString();
        String normalized = UrlUtils.normalizeInput(raw, prefs.searchEngine());
        if (normalized == null) {
            Toast.makeText(this, R.string.toast_url_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        urlBar.clearFocus();
        hideKeyboard(urlBar);
        navigateToUrl(normalized);
    }

    private void navigateToUrl(String url) {
        if (url == null) {
            return;
        }
        if (current == null) {
            newTab(url, true);
            return;
        }
        loadInto(current, url);
    }

    private void goBack() {
        if (findBarVisible) {
            hideFindBar();
            return;
        }
        if (current != null && current.loaded && current.webView.canGoBack()) {
            hideError();
            current.webView.goBack();
            return;
        }
        finish();
    }

    private void goForward() {
        if (current != null && current.loaded && current.webView.canGoForward()) {
            hideError();
            current.webView.goForward();
        }
    }

    private void reloadCurrent() {
        if (current == null) {
            return;
        }
        if (current.error != null) {
            loadInto(current, current.error.failedUrl);
        } else if (current.home || !UrlUtils.isWebUrl(current.url)) {
            loadInto(current, UrlUtils.HOME);
        } else {
            current.webView.reload();
        }
    }

    private void hideKeyboard(View view) {
        if (view == null) {
            return;
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    private void showWatchUrlDialog() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_GO);
        input.setHint(R.string.home_hint);
        input.setText(current != null && !current.home ? current.url : "");
        input.setSelectAllOnFocus(true);

        FrameLayout container = new FrameLayout(this);
        int padH = UiUtils.dp(this, 20);
        container.setPadding(padH, UiUtils.dp(this, 8), padH, 0);
        container.addView(input, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.watch_dialog_title)
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_go, null)
                .create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String normalized = UrlUtils.normalizeInput(input.getText().toString(), prefs.searchEngine());
                if (normalized == null) {
                    Toast.makeText(this, R.string.toast_url_empty, Toast.LENGTH_SHORT).show();
                    return;
                }
                dialog.dismiss();
                navigateToUrl(normalized);
            });
            input.requestFocus();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            }
        });
        dialog.show();
    }

    // ---------------------------------------------------------------------------------------
    // Overflow menu and page actions
    // ---------------------------------------------------------------------------------------

    private void showMoreMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenuInflater().inflate(R.menu.menu_main, popup.getMenu());
        Menu menu = popup.getMenu();
        MenuItem findItem = menu.findItem(R.id.action_find);
        if (findItem != null) {
            findItem.setVisible(findBar != null);
        }
        MenuItem desktopItem = menu.findItem(R.id.action_desktop);
        if (desktopItem != null) {
            desktopItem.setChecked(prefs.desktopMode());
        }
        MenuItem incognitoItem = menu.findItem(R.id.action_incognito);
        if (incognitoItem != null) {
            incognitoItem.setChecked(incognito);
        }
        MenuItem readerItem = menu.findItem(R.id.action_reader);
        if (readerItem != null && current != null && current.reader) {
            readerItem.setTitle(R.string.action_reader_exit);
        }
        MenuItem readLaterItem = menu.findItem(R.id.action_read_later);
        if (readLaterItem != null) {
            readLaterItem.setVisible(hasShareablePage());
        }
        popup.setOnMenuItemClickListener(this::onMenuAction);
        popup.show();
    }

    private boolean onMenuAction(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_new_tab) {
            newTab(UrlUtils.HOME, true);
            return true;
        }
        if (id == R.id.action_new_incognito_tab) {
            if (!incognito) {
                enterIncognito();
            } else {
                newTab(UrlUtils.HOME, true);
            }
            return true;
        }
        if (id == R.id.action_incognito) {
            if (incognito) {
                exitIncognito();
            } else {
                enterIncognito();
            }
            return true;
        }
        if (id == R.id.action_reader) {
            toggleReaderMode();
            return true;
        }
        if (id == R.id.action_read_later) {
            addToReadingList();
            return true;
        }
        if (id == R.id.action_text_size) {
            showTextSizeDialog();
            return true;
        }
        if (id == R.id.action_print) {
            printCurrent();
            return true;
        }
        if (id == R.id.action_privacy_report) {
            showPrivacyReport();
            return true;
        }
        if (id == R.id.action_copy_link) {
            copyCurrentLink();
            return true;
        }
        if (id == R.id.action_share) {
            shareCurrent();
            return true;
        }
        if (id == R.id.action_open_external) {
            openCurrentExternally();
            return true;
        }
        if (id == R.id.action_find) {
            showFindBar();
            return true;
        }
        if (id == R.id.action_desktop) {
            prefs.setDesktopMode(!prefs.desktopMode());
            applyPrefsIfChanged();
            return true;
        }
        if (id == R.id.action_refresh) {
            reloadCurrent();
            return true;
        }
        if (id == R.id.action_library) {
            openLibrary(LibraryActivity.TAB_BOOKMARKS);
            return true;
        }
        if (id == R.id.action_check_update) {
            checkForUpdates(true);
            return true;
        }
        if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        if (id == R.id.action_about) {
            showAboutDialog();
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------------------------------
    // Incognito, reader mode, privacy & other browser features
    // ---------------------------------------------------------------------------------------

    private void enterIncognito() {
        if (incognito) {
            return;
        }
        saveTabs();
        for (BrowserTab tab : tabs) {
            if (webContainer.indexOfChild(tab.webView) >= 0) {
                webContainer.removeView(tab.webView);
            }
            tab.destroy();
        }
        tabs.clear();
        current = null;
        incognito = true;
        httpsFailedHosts.clear();
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(false);
        BrowserTab tab = createTab(UrlUtils.HOME, null);
        tabs.add(tab);
        selectTab(tab, true);
        updateTabCountBadge();
        updateIncognitoUi();
        Toast.makeText(this, R.string.toast_incognito_entered, Toast.LENGTH_SHORT).show();
    }

    private void exitIncognito() {
        if (!incognito) {
            return;
        }
        for (BrowserTab tab : tabs) {
            if (webContainer.indexOfChild(tab.webView) >= 0) {
                webContainer.removeView(tab.webView);
            }
            tab.destroy();
        }
        tabs.clear();
        current = null;
        incognito = false;
        CookieManager cookies = CookieManager.getInstance();
        cookies.removeAllCookies(null);
        cookies.flush();
        cookies.setAcceptCookie(true);
        WebStorage.getInstance().deleteAllData();
        WebViewDatabase webDb = WebViewDatabase.getInstance(this);
        webDb.clearFormData();
        webDb.clearHttpAuthUsernamePassword();
        applyPrefsIfChanged();
        openSavedTabs(null);
        updateIncognitoUi();
        Toast.makeText(this, R.string.toast_incognito_exited, Toast.LENGTH_SHORT).show();
    }

    private void updateIncognitoUi() {
        if (incognitoBanner != null) {
            incognitoBanner.setVisibility(incognito ? View.VISIBLE : View.GONE);
        }
        if (urlBar != null) {
            urlBar.setHint(incognito ? R.string.incognito_title : R.string.home_hint);
        }
    }

    private void toggleReaderMode() {
        if (current == null || current.home || !UrlUtils.isWebUrl(current.url)) {
            Toast.makeText(this, R.string.reader_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        final BrowserTab tab = current;
        if (tab.reader) {
            String origin = tab.readerOriginUrl;
            if (origin != null) {
                loadInto(tab, origin);
            }
            return;
        }
        final String origin = tab.url;
        final String title = tab.displayTitle();
        tab.webView.evaluateJavascript("document.documentElement.outerHTML", value -> {
            if (isFinishing() || isDestroyed() || tab.destroyed || tab != current) {
                return;
            }
            String html = "";
            if (value != null && value.length() > 2) {
                try {
                    html = new org.json.JSONObject("{\"v\":" + value + "}").getString("v");
                } catch (Exception ignored) {
                    html = "";
                }
            }
            if (html.length() > 600000) {
                html = html.substring(0, 600000);
            }
            String readerHtml = ReaderMode.toReaderHtml(html, origin, UiUtils.isNightMode(this));
            if (readerHtml == null) {
                Toast.makeText(this, R.string.reader_unavailable, Toast.LENGTH_SHORT).show();
                return;
            }
            tab.reader = true;
            tab.readerOriginUrl = origin;
            tab.error = null;
            tab.title = getString(R.string.reader_title_prefix) + title;
            tab.webView.loadDataWithBaseURL(origin, readerHtml, "text/html", "utf-8", null);
            updateUiForCurrentTab();
        });
    }

    private void addToReadingList() {
        if (incognito) {
            Toast.makeText(this, R.string.incognito_save_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!hasShareablePage()) {
            Toast.makeText(this, R.string.toast_no_share_url, Toast.LENGTH_SHORT).show();
            return;
        }
        if (database.isReadingItem(current.url)) {
            Toast.makeText(this, R.string.toast_read_later_exists, Toast.LENGTH_SHORT).show();
            return;
        }
        database.addReadingItem(current.displayTitle(), current.url);
        Toast.makeText(this, R.string.toast_read_later_added, Toast.LENGTH_SHORT).show();
        if (current.home) {
            loadInto(current, UrlUtils.HOME);
        }
    }

    private void showTextSizeDialog() {
        final int[] options = {50, 75, 100, 125, 150, 175, 200};
        String[] labels = new String[options.length];
        int checked = 0;
        for (int i = 0; i < options.length; i++) {
            labels[i] = options[i] + "%";
            if (options[i] == prefs.textZoomPercent()) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.text_size_dialog)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    prefs.setTextZoomPercent(options[which]);
                    applyPrefsIfChanged();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void printCurrent() {
        if (current == null || current.reader || !current.loaded) {
            Toast.makeText(this, R.string.toast_print_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        PrintManager manager = (PrintManager) getSystemService(PRINT_SERVICE);
        if (manager == null) {
            Toast.makeText(this, R.string.toast_print_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            android.print.PrintDocumentAdapter adapter =
                    current.webView.createPrintDocumentAdapter(current.displayTitle());
            manager.print(current.displayTitle(), adapter, null);
        } catch (RuntimeException e) {
            Toast.makeText(this, R.string.toast_print_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void showPrivacyReport() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.privacy_report_title)
                .setMessage(getString(R.string.privacy_report_message,
                        prefs.blockedRequests(), prefs.httpsUpgrades()))
                .setPositiveButton(R.string.action_close, null)
                .show();
    }

    private void showSiteInfo() {
        String title = getString(R.string.site_info_title);
        String security;
        if (current == null || current.home) {
            security = getString(R.string.site_info_home);
        } else if (UrlUtils.isHttps(current.url)) {
            security = getString(R.string.site_info_https);
        } else {
            security = getString(R.string.site_info_http);
        }
        String details = getString(R.string.site_info_details,
                current == null ? UrlUtils.HOME : current.url,
                getString(prefs.blockThirdPartyCookies() ? R.string.site_info_on : R.string.site_info_off),
                getString(prefs.blockTrackers() ? R.string.site_info_on : R.string.site_info_off));
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(security + "\n\n" + details)
                .setPositiveButton(R.string.action_close, null)
                .show();
    }

    private boolean showNavigationHistory(boolean back) {
        if (current == null || !current.loaded) {
            return false;
        }
        android.webkit.WebBackForwardList list = current.webView.copyBackForwardList();
        int currentIndex = list.getCurrentIndex();
        List<String> labels = new ArrayList<>();
        List<Integer> indexes = new ArrayList<>();
        if (back) {
            for (int i = currentIndex - 1; i >= 0 && labels.size() < 12; i--) {
                android.webkit.WebHistoryItem item = list.getItemAtIndex(i);
                labels.add(item.getTitle().isEmpty() ? UrlUtils.prettyUrl(item.getUrl()) : item.getTitle());
                indexes.add(i);
            }
        } else {
            for (int i = currentIndex + 1; i < list.getSize() && labels.size() < 12; i++) {
                android.webkit.WebHistoryItem item = list.getItemAtIndex(i);
                labels.add(item.getTitle().isEmpty() ? UrlUtils.prettyUrl(item.getUrl()) : item.getTitle());
                indexes.add(i);
            }
        }
        if (labels.isEmpty()) {
            return false;
        }
        PopupMenu popup = new PopupMenu(this, back ? btnBack : btnForward);
        for (int i = 0; i < labels.size(); i++) {
            popup.getMenu().add(0, indexes.get(i), i, labels.get(i));
        }
        popup.setOnMenuItemClickListener(item -> {
            current.webView.goBackOrForward(item.getItemId() - currentIndex);
            return true;
        });
        popup.show();
        return true;
    }

    private void installPullToRefresh(WebView web) {
        final float[] startY = {-1f};
        final boolean[] armed = {false};
        web.setOnTouchListener((v, event) -> {
            if (current == null || web != current.webView || current.home || current.reader) {
                return false;
            }
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startY[0] = event.getY();
                    armed[0] = web.getScrollY() <= 2;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (armed[0] && startY[0] >= 0) {
                        float dy = event.getY() - startY[0];
                        if (dy > UiUtils.dp(this, 96)) {
                            armed[0] = false;
                            startY[0] = -1f;
                            Toast.makeText(this, R.string.toast_pull_refresh, Toast.LENGTH_SHORT).show();
                            reloadCurrent();
                            return true;
                        }
                        if (dy < -10) {
                            armed[0] = false;
                        }
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    startY[0] = -1f;
                    armed[0] = false;
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    private void handleLongClick(WebView.HitTestResult result) {
        if (result == null || current == null) {
            return;
        }
        final String url = result.getExtra();
        if (url == null || url.trim().isEmpty()) {
            return;
        }
        int type = result.getType();
        PopupMenu popup = new PopupMenu(this, current.webView);
        if (type == WebView.HitTestResult.IMAGE_TYPE) {
            popup.getMenu().add(0, 5, 0, R.string.action_copy_image_url);
            if (UrlUtils.isWebUrl(url)) {
                popup.getMenu().add(0, 1, 1, R.string.action_open_new_tab);
                popup.getMenu().add(0, 4, 2, R.string.action_download_link);
            }
        } else if (type == WebView.HitTestResult.SRC_ANCHOR_TYPE
                || type == WebView.HitTestResult.ANCHOR_TYPE
                || type == WebView.HitTestResult.EMAIL_TYPE
                || type == WebView.HitTestResult.PHONE_TYPE) {
            popup.getMenu().add(0, 1, 0, R.string.action_open_new_tab);
            popup.getMenu().add(0, 2, 1, R.string.action_copy_link);
            popup.getMenu().add(0, 3, 2, R.string.action_share);
            if (UrlUtils.isWebUrl(url)) {
                popup.getMenu().add(0, 4, 3, R.string.action_download_link);
            }
        } else {
            return;
        }
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    newTab(url, true);
                    return true;
                case 2:
                    copyText(url, R.string.toast_copy);
                    return true;
                case 3:
                    shareUrl(url);
                    return true;
                case 4:
                    handleDownload(url, baseUserAgent, null, "*/*");
                    return true;
                case 5:
                    copyText(url, R.string.toast_copy);
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void copyText(String value, int toastRes) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("", value));
            Toast.makeText(this, toastRes, Toast.LENGTH_SHORT).show();
        }
    }

    private void shareUrl(String url) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, url);
        try {
            startActivity(Intent.createChooser(send, getString(R.string.action_share)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.toast_no_app, Toast.LENGTH_SHORT).show();
        }
    }

    private void closeTabsExcept(BrowserTab keep) {
        List<BrowserTab> toRemove = new ArrayList<>();
        for (BrowserTab tab : tabs) {
            if (tab != keep) {
                toRemove.add(tab);
            }
        }
        for (BrowserTab tab : toRemove) {
            closeTab(tab);
        }
    }

    private void closeAllTabs() {
        closeTabsExcept(null);
    }

    private boolean hasShareablePage() {
        return current != null && !current.home && UrlUtils.isWebUrl(current.url);
    }

    private void copyCurrentLink() {
        if (!hasShareablePage()) {
            Toast.makeText(this, R.string.toast_no_share_url, Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard == null) {
            return;
        }
        clipboard.setPrimaryClip(ClipData.newPlainText(current.displayTitle(), current.url));
        Toast.makeText(this, R.string.toast_copy, Toast.LENGTH_SHORT).show();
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

    private void shareCurrent() {
        if (!hasShareablePage()) {
            Toast.makeText(this, R.string.toast_no_share_url, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, current.displayTitle());
        send.putExtra(Intent.EXTRA_TEXT, current.url);
        try {
            startActivity(Intent.createChooser(send, getString(R.string.action_share)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.toast_no_app, Toast.LENGTH_SHORT).show();
        }
    }

    private void openCurrentExternally() {
        if (!hasShareablePage()) {
            Toast.makeText(this, R.string.toast_no_share_url, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(current.url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.toast_no_external_browser, Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleBookmark() {
        if (incognito) {
            Toast.makeText(this, R.string.incognito_save_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }
        if (current == null || current.home || !UrlUtils.isWebUrl(current.url)) {
            Toast.makeText(this, R.string.bookmark_home_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }
        boolean exists = database.isBookmarked(current.url);
        if (exists) {
            database.removeBookmark(current.url);
            Toast.makeText(this, R.string.bookmark_removed, Toast.LENGTH_SHORT).show();
        } else {
            database.addBookmark(current.displayTitle(), current.url);
            Toast.makeText(this, R.string.bookmark_added, Toast.LENGTH_SHORT).show();
        }
        updateBookmarkUi();
        renderSidePanel();
    }

    private void showAboutDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_about_title)
                .setMessage(getString(R.string.settings_about_message, BuildConfig.VERSION_NAME))
                .setPositiveButton(R.string.action_close, null)
                .show();
    }

    private void openLibrary(String tab) {
        Intent intent = new Intent(this, LibraryActivity.class);
        intent.putExtra(LibraryActivity.EXTRA_TAB, tab);
        libraryLauncher.launch(intent);
    }

    // ---------------------------------------------------------------------------------------
    // Find in page
    // ---------------------------------------------------------------------------------------

    private void showFindBar() {
        if (findBar == null || current == null) {
            return;
        }
        findBarVisible = true;
        findBar.setVisibility(View.VISIBLE);
        findInput.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(findInput, InputMethodManager.SHOW_IMPLICIT);
        }
        String query = findInput.getText().toString().trim();
        if (!query.isEmpty()) {
            current.webView.findAllAsync(query);
        } else {
            findCount.setText("");
        }
    }

    private void hideFindBar() {
        dismissFindBar(true);
    }

    private void dismissFindBar(boolean clearMatches) {
        if (findBar == null) {
            return;
        }
        findBarVisible = false;
        findBar.setVisibility(View.GONE);
        if (findInput != null) {
            findInput.setText("");
            findCount.setText("");
            hideKeyboard(findInput);
        }
        if (clearMatches && current != null) {
            current.webView.clearMatches();
        }
    }

    private void updateFindCount(int activeMatchOrdinal, int numberOfMatches) {
        if (findCount == null) {
            return;
        }
        if (numberOfMatches <= 0) {
            findCount.setText(R.string.find_no_result);
        } else {
            int active = Math.max(1, Math.min(activeMatchOrdinal + 1, numberOfMatches));
            findCount.setText(getString(R.string.find_count, active, numberOfMatches));
        }
    }

    private void findNext(boolean forward) {
        if (current == null || findInput == null) {
            return;
        }
        if (findInput.getText().toString().trim().isEmpty()) {
            return;
        }
        current.webView.findNext(forward);
    }

    // ---------------------------------------------------------------------------------------
    // Tabs sheet
    // ---------------------------------------------------------------------------------------

    private void showTabsSheet() {
        if (tabsSheet != null && tabsSheet.isShowing()) {
            return;
        }
        tabsSheet = new TabsSheet(this, tabs, current, new TabsSheet.Callbacks() {
            @Override
            public void onSelectTab(BrowserTab tab) {
                if (tabsSheet != null) {
                    tabsSheet.dismiss();
                }
                selectTab(tab, true);
            }

            @Override
            public void onCloseTab(BrowserTab tab) {
                closeTab(tab);
            }

            @Override
            public void onCloseOthers() {
                if (tabsSheet != null) {
                    tabsSheet.dismiss();
                }
                closeTabsExcept(current);
            }

            @Override
            public void onCloseAll() {
                if (tabsSheet != null) {
                    tabsSheet.dismiss();
                }
                closeAllTabs();
            }

            @Override
            public void onNewTab() {
                if (tabsSheet != null) {
                    tabsSheet.dismiss();
                }
                newTab(UrlUtils.HOME, true);
            }

            @Override
            public void onDismiss() {
                tabsSheet = null;
            }
        });
        tabsSheet.show();
    }

    private void refreshTabsSheet() {
        if (tabsSheet != null && tabsSheet.isShowing()) {
            tabsSheet.update(tabs, current);
        }
    }

    // ---------------------------------------------------------------------------------------
    // Downloads
    // ---------------------------------------------------------------------------------------

    private void handleDownload(String url, String userAgent, String contentDisposition, String mimeType) {
        if (!UrlUtils.isWebUrl(url)) {
            Toast.makeText(this, R.string.toast_download_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }
        String fileName = UrlUtils.sanitizeFileName(URLUtil.guessFileName(url, contentDisposition, mimeType));
        String cookie = CookieManager.getInstance().getCookie(url);
        PendingDownload pending = new PendingDownload(url, userAgent, cookie, mimeType, fileName);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pendingDownload = pending;
            downloadPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        enqueueDownload(pending);
    }

    private void enqueueDownload(PendingDownload pending) {
        if (downloadManager == null) {
            Toast.makeText(this, R.string.toast_download_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(pending.url));
            request.setTitle(pending.fileName);
            request.setDescription(pending.fileName);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, pending.fileName);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            if (!TextUtils.isEmpty(pending.mimeType)) {
                request.setMimeType(pending.mimeType);
            }
            if (!TextUtils.isEmpty(pending.userAgent)) {
                request.addRequestHeader("User-Agent", pending.userAgent);
            }
            if (!TextUtils.isEmpty(pending.cookie)) {
                request.addRequestHeader("Cookie", pending.cookie);
            }
            long id = downloadManager.enqueue(request);
            prefs.addDownloadId(id);
            Toast.makeText(this, getString(R.string.toast_download_started, pending.fileName),
                    Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            Toast.makeText(this, R.string.toast_download_failed, Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------------------------------
    // WebView callbacks (invoked by TabWebViewClient / TabChromeClient)
    // ---------------------------------------------------------------------------------------

    private static String canonicalUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            return UrlUtils.HOME;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.equals("about:blank") || lower.startsWith("about:home")) {
            return UrlUtils.HOME;
        }
        return url;
    }

    private void onPageStartedInternal(BrowserTab tab, WebView view, String url) {
        if (tab.destroyed) {
            return;
        }
        String canonical = canonicalUrl(url);
        tab.url = canonical;
        tab.home = UrlUtils.isHomeUrl(canonical);
        tab.error = null;
        if (tab == current) {
            dismissFindBar(true);
            hideError();
            lastProgress = 5;
            if (progressBar != null) {
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(lastProgress);
            }
            updateUrlBar();
            updateUrlIcon();
            updateBookmarkUi();
            updateNavButtons();
            if (watchTitle != null) {
                watchTitle.setText(tab.displayTitle());
            }
        }
    }

    private void onPageFinishedInternal(BrowserTab tab, WebView view, String url) {
        if (tab.destroyed) {
            return;
        }
        if (!tab.reader) {
            String canonical = canonicalUrl(url);
            tab.url = canonical;
            tab.home = UrlUtils.isHomeUrl(canonical);
        }
        if (tab.error == null && !tab.reader) {
            if (tab.home) {
                tab.title = "主页";
            } else {
                String webTitle = view.getTitle();
                if (webTitle != null && !webTitle.trim().isEmpty()) {
                    tab.title = webTitle.trim();
                } else {
                    tab.title = UrlUtils.fallbackTitle(tab.url);
                }
            }
            if (UrlUtils.isWebUrl(tab.url) && !incognito) {
                if (prefs.saveHistory()) {
                    database.addHistory(tab.title, tab.url);
                }
                database.updateBookmarkTitle(tab.url, tab.title);
                renderSidePanel();
            }
        }
        if (tab == current) {
            lastProgress = 100;
            if (progressBar != null) {
                progressBar.setProgress(100);
                progressBar.setVisibility(View.INVISIBLE);
            }
            updateUiForCurrentTab();
        }
        refreshTabsSheet();
        persistTabs();
    }

    private void onProgressInternal(BrowserTab tab, int progress) {
        if (tab != current || progressBar == null) {
            return;
        }
        lastProgress = progress;
        if (progress >= 100) {
            progressBar.setProgress(100);
        } else {
            progressBar.setVisibility(View.VISIBLE);
            progressBar.setProgress(Math.max(5, progress));
        }
    }

    private void onReceivedErrorInternal(BrowserTab tab, WebResourceRequest request, WebResourceError error) {
        if (tab.destroyed || request == null || !request.isForMainFrame() || error == null) {
            return;
        }
        String failed = request.getUrl() == null ? tab.url : canonicalUrl(request.getUrl().toString());
        if (UrlUtils.isHomeUrl(failed)) {
            failed = tab.url;
        }
        if (UrlUtils.isHttps(failed) && httpsAttempts.remove(failed)) {
            String host = UrlSafety.hostOf(failed);
            if (host != null) {
                httpsFailedHosts.add(host);
            }
            loadInto(tab, "http://" + failed.substring("https://".length()));
            return;
        }
        BrowserTab.PageError pageError = buildError(error.getErrorCode(), error.getDescription(), failed);
        tab.error = pageError;
        if (tab == current) {
            if (progressBar != null) {
                progressBar.setVisibility(View.INVISIBLE);
            }
            showError(pageError);
            updateNavButtons();
            refreshTabsSheet();
        }
    }

    private void onSslErrorInternal(BrowserTab tab, SslErrorHandler handler, android.net.http.SslError error) {
        handler.cancel();
        if (tab.destroyed || error == null) {
            return;
        }
        String failed = canonicalUrl(error.getUrl());
        if (failed.equals(tab.url) || (failed + "/").equals(tab.url)
                || failed.equals(tab.url + "/")) {
            tab.error = new BrowserTab.PageError(getString(R.string.error_title_ssl),
                    getString(R.string.error_desc_ssl), failed);
            if (tab == current) {
                if (progressBar != null) {
                    progressBar.setVisibility(View.INVISIBLE);
                }
                showError(tab.error);
                updateNavButtons();
                refreshTabsSheet();
                Toast.makeText(this, R.string.error_ssl_toast, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private BrowserTab.PageError buildError(int errorCode, CharSequence description, String failedUrl) {
        if (!hasNetwork()) {
            return new BrowserTab.PageError(getString(R.string.error_title_offline),
                    getString(R.string.error_desc_offline), failedUrl);
        }
        switch (errorCode) {
            case WebViewClient.ERROR_HOST_LOOKUP:
                return new BrowserTab.PageError(getString(R.string.error_title_host),
                        getString(R.string.error_desc_host), failedUrl);
            case WebViewClient.ERROR_CONNECT:
            case WebViewClient.ERROR_TIMEOUT:
                return new BrowserTab.PageError(getString(R.string.error_title_timeout),
                        getString(R.string.error_desc_timeout), failedUrl);
            case WebViewClient.ERROR_FAILED_SSL_HANDSHAKE:
                return new BrowserTab.PageError(getString(R.string.error_title_ssl),
                        getString(R.string.error_desc_ssl), failedUrl);
            default:
                String detail = description == null || description.toString().trim().isEmpty()
                        ? "ERR_" + errorCode : description.toString();
                return new BrowserTab.PageError(getString(R.string.error_title_generic),
                        getString(R.string.error_desc_generic, detail), failedUrl);
        }
    }

    private boolean hasNetwork() {
        ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (manager == null) {
            return true;
        }
        Network network = manager.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private boolean handleNonWebUrl(BrowserTab tab, WebView view, Uri uri, boolean mainFrame) {
        if (uri == null) {
            return false;
        }
        String scheme = uri.getScheme();
        if (scheme == null) {
            return false;
        }
        scheme = scheme.toLowerCase(Locale.ROOT);
        if ("http".equals(scheme) || "https".equals(scheme)) {
            if (mainFrame && "http".equals(scheme) && prefs.httpsFirst() && view != null
                    && tab != null && !tab.reader) {
                String original = uri.toString();
                String host = UrlSafety.hostOf(original);
                if (host != null && !UrlSafety.isLocalHost(host) && !httpsFailedHosts.contains(host)) {
                    String upgraded = UrlSafety.upgradeToHttps(original);
                    if (upgraded != null && !upgraded.equals(original)) {
                        httpsAttempts.add(upgraded);
                        prefs.incrementHttpsUpgrades();
                        view.loadUrl(upgraded);
                        return true;
                    }
                }
            }
            return false;
        }
        if ("qingzhou".equals(scheme)) {
            if (!mainFrame) {
                return true;
            }
            String target = uri.getHost();
            if ("privacy".equals(target)) {
                showPrivacyReport();
            } else if ("read_later".equals(target)) {
                openLibrary(LibraryActivity.TAB_READ_LATER);
            } else if ("bookmarks".equals(target)) {
                openLibrary(LibraryActivity.TAB_BOOKMARKS);
            } else if ("home".equals(target) && tab != null) {
                loadInto(tab, UrlUtils.HOME);
            }
            return true;
        }
        if ("about".equals(scheme)) {
            String ssp = uri.getSchemeSpecificPart();
            return !("home".equals(ssp) || "blank".equals(ssp));
        }
        if ("javascript".equals(scheme)) {
            // Never execute javascript: URLs coming from page content.
            return true;
        }
        if (!mainFrame) {
            return true;
        }
        // Strict scheme whitelist: file:, content:, intent: and other unknown schemes are
        // never handed to WebView or external applications.
        if (UrlSafety.isAllowedExternalScheme(scheme)) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(this, R.string.toast_no_app, Toast.LENGTH_SHORT).show();
            }
            return true;
        }
        Toast.makeText(this, R.string.toast_blocked_scheme, Toast.LENGTH_SHORT).show();
        return true;
    }

    private final class TabWebViewClient extends WebViewClient {
        private final BrowserTab tab;

        TabWebViewClient(BrowserTab tab) {
            this.tab = tab;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return request != null && handleNonWebUrl(tab, view, request.getUrl(), request.isForMainFrame());
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            if (request != null && !request.isForMainFrame() && prefs.blockTrackers()
                    && request.getUrl() != null
                    && UrlSafety.isBlockedTracker(request.getUrl().toString())) {
                prefs.incrementBlockedRequests();
                return new WebResourceResponse("text/plain", "UTF-8",
                        new ByteArrayInputStream(new byte[0]));
            }
            return super.shouldInterceptRequest(view, request);
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            super.onPageStarted(view, url, favicon);
            onPageStartedInternal(tab, view, url);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            onPageFinishedInternal(tab, view, url);
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            super.onReceivedError(view, request, error);
            onReceivedErrorInternal(tab, request, error);
        }

        @Override
        public void onReceivedSslError(WebView view, SslErrorHandler handler, android.net.http.SslError error) {
            onSslErrorInternal(tab, handler, error);
        }

        @Override
        public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
            return handleRendererGone(tab);
        }
    }

    private final class TabChromeClient extends WebChromeClient {
        private final BrowserTab tab;

        TabChromeClient(BrowserTab tab) {
            this.tab = tab;
        }

        @Override
        public void onProgressChanged(WebView view, int newProgress) {
            super.onProgressChanged(view, newProgress);
            onProgressInternal(tab, newProgress);
        }

        @Override
        public void onReceivedTitle(WebView view, String title) {
            super.onReceivedTitle(view, title);
            if (tab.destroyed || tab.reader) {
                return;
            }
            if (tab.home) {
                tab.title = "主页";
            } else if (title != null && !title.trim().isEmpty()) {
                tab.title = title.trim();
            }
            if (tab == current) {
                if (watchTitle != null) {
                    watchTitle.setText(tab.displayTitle());
                }
                refreshTabsSheet();
            }
        }

        @Override
        public void onReceivedIcon(WebView view, Bitmap icon) {
            super.onReceivedIcon(view, icon);
            if (!tab.destroyed) {
                tab.setFavicon(icon);
                refreshTabsSheet();
            }
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            if (!isUserGesture || isDialog || resultMsg == null || !(resultMsg.obj instanceof WebView.WebViewTransport)) {
                return false;
            }
            BrowserTab popup = createPopupTab();
            if (popup == null) {
                return false;
            }
            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(popup.webView);
            resultMsg.sendToTarget();
            selectTab(popup, false);
            return true;
        }

        @Override
        public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback,
                                         FileChooserParams fileChooserParams) {
            if (MainActivity.this.filePathCallback != null) {
                MainActivity.this.filePathCallback.onReceiveValue(null);
            }
            MainActivity.this.filePathCallback = filePathCallback;
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            if (fileChooserParams != null
                    && fileChooserParams.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            }
            try {
                fileChooserLauncher.launch(Intent.createChooser(intent, getString(R.string.choose_file)));
            } catch (ActivityNotFoundException e) {
                MainActivity.this.filePathCallback = null;
                filePathCallback.onReceiveValue(null);
                return false;
            }
            return true;
        }

        @Override
        public void onPermissionRequest(PermissionRequest request) {
            if (request != null) {
                request.deny();
            }
            Toast.makeText(MainActivity.this, R.string.toast_js_permission_denied, Toast.LENGTH_SHORT).show();
        }

        @Override
        public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
            if (callback != null) {
                callback.invoke(origin, false, false);
            }
        }
    }

    private static final class PendingDownload {
        final String url;
        final String userAgent;
        final String cookie;
        final String mimeType;
        final String fileName;

        PendingDownload(String url, String userAgent, String cookie, String mimeType, String fileName) {
            this.url = url;
            this.userAgent = userAgent;
            this.cookie = cookie;
            this.mimeType = mimeType;
            this.fileName = fileName;
        }
    }
}
