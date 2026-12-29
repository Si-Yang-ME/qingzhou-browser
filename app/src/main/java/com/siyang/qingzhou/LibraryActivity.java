package com.siyang.qingzhou;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Library screen with bookmarks, history, downloads and the reading list. */
public class LibraryActivity extends AppCompatActivity implements LibraryAdapter.Listener {

    public static final String EXTRA_TAB = "extra_tab";
    public static final String EXTRA_OPEN_URL = "extra_open_url";
    public static final String EXTRA_OPEN_NEW_TAB = "extra_open_new_tab";

    public static final String TAB_BOOKMARKS = "bookmarks";
    public static final String TAB_HISTORY = "history";
    public static final String TAB_DOWNLOADS = "downloads";
    public static final String TAB_READ_LATER = "read_later";

    private Prefs prefs;
    private BrowserDatabase database;
    private DownloadManager downloadManager;
    private LibraryAdapter adapter;
    private RecyclerView recycler;
    private View emptyState;
    private ImageView emptyIcon;
    private TextView emptyTitle;
    private TextView emptyDesc;
    private EditText searchInput;
    private MaterialButton clearHistoryButton;
    private String currentTab = TAB_BOOKMARKS;
    private String query = "";
    private boolean receiverRegistered;

    private final BroadcastReceiver downloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (TAB_DOWNLOADS.equals(currentTab)) {
                loadData();
            }
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean watch = UiUtils.isWatch(this);
        setContentView(watch ? R.layout.activity_library_watch : R.layout.activity_library);
        UiUtils.applyEdgeToEdge(this, findViewById(R.id.root));

        prefs = new Prefs(this);
        database = BrowserDatabase.getInstance(this);
        downloadManager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        if (toolbar != null) {
            toolbar.setNavigationOnClickListener(v -> finish());
        }
        View watchBack = findViewById(R.id.watch_back);
        if (watchBack != null) {
            watchBack.setOnClickListener(v -> finish());
        }

        recycler = findViewById(R.id.recycler);
        emptyState = findViewById(R.id.empty_state);
        emptyIcon = findViewById(R.id.empty_icon);
        emptyTitle = findViewById(R.id.empty_title);
        emptyDesc = findViewById(R.id.empty_desc);
        searchInput = findViewById(R.id.library_search);
        clearHistoryButton = findViewById(R.id.btn_clear_history);

        int widthDp = getResources().getConfiguration().screenWidthDp;
        int spanCount = widthDp >= 900 ? 3 : widthDp >= 600 ? 2 : 1;
        recycler.setLayoutManager(new GridLayoutManager(this, spanCount));
        adapter = new LibraryAdapter(this, watch ? R.layout.item_library_watch : R.layout.item_library, this);
        recycler.setAdapter(adapter);

        if (searchInput != null) {
            searchInput.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    query = s.toString().trim().toLowerCase(Locale.ROOT);
                    loadData();
                }
            });
        }
        if (clearHistoryButton != null) {
            clearHistoryButton.setOnClickListener(v -> confirmClearHistory());
        }

        TabLayout tabLayout = findViewById(R.id.tab_layout);
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_bookmarks));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_history));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_downloads));
        tabLayout.addTab(tabLayout.newTab().setText(R.string.tab_read_later));
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                currentTab = tabKey(tab.getPosition());
                if (clearHistoryButton != null) {
                    clearHistoryButton.setVisibility(TAB_HISTORY.equals(currentTab) ? View.VISIBLE : View.GONE);
                }
                loadData();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
                recycler.scrollToPosition(0);
            }
        });

        int initial = 0;
        String requested = getIntent().getStringExtra(EXTRA_TAB);
        if (TAB_HISTORY.equals(requested)) {
            initial = 1;
        } else if (TAB_DOWNLOADS.equals(requested)) {
            initial = 2;
        } else if (TAB_READ_LATER.equals(requested)) {
            initial = 3;
        }
        currentTab = tabKey(initial);
        if (clearHistoryButton != null) {
            clearHistoryButton.setVisibility(TAB_HISTORY.equals(currentTab) ? View.VISIBLE : View.GONE);
        }
        TabLayout.Tab initialTab = tabLayout.getTabAt(initial);
        if (initialTab != null) {
            initialTab.select();
        }
        loadData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!receiverRegistered) {
            IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            ContextCompat.registerReceiver(this, downloadReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
            receiverRegistered = true;
        }
        loadData();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (receiverRegistered) {
            unregisterReceiver(downloadReceiver);
            receiverRegistered = false;
        }
    }

    private static String tabKey(int position) {
        switch (position) {
            case 1:
                return TAB_HISTORY;
            case 2:
                return TAB_DOWNLOADS;
            case 3:
                return TAB_READ_LATER;
            default:
                return TAB_BOOKMARKS;
        }
    }

    private void loadData() {
        List<LibraryItem> items;
        int emptyIconRes;
        int emptyTitleRes;
        int emptyDescRes;
        if (TAB_HISTORY.equals(currentTab)) {
            items = buildHistoryItems();
            emptyIconRes = R.drawable.ic_history;
            emptyTitleRes = R.string.empty_history_title;
            emptyDescRes = R.string.empty_history_desc;
        } else if (TAB_DOWNLOADS.equals(currentTab)) {
            items = buildDownloadItems();
            emptyIconRes = R.drawable.ic_download;
            emptyTitleRes = R.string.empty_downloads_title;
            emptyDescRes = R.string.empty_downloads_desc;
        } else if (TAB_READ_LATER.equals(currentTab)) {
            items = buildReadingItems();
            emptyIconRes = R.drawable.ic_reader;
            emptyTitleRes = R.string.empty_read_later_title;
            emptyDescRes = R.string.empty_read_later_desc;
        } else {
            items = buildBookmarkItems();
            emptyIconRes = R.drawable.ic_bookmark;
            emptyTitleRes = R.string.empty_bookmarks_title;
            emptyDescRes = R.string.empty_bookmarks_desc;
        }
        if (!query.isEmpty() && !TAB_DOWNLOADS.equals(currentTab)) {
            List<LibraryItem> filtered = new ArrayList<>();
            for (LibraryItem item : items) {
                if (item.title.toLowerCase(Locale.ROOT).contains(query)
                        || item.url.toLowerCase(Locale.ROOT).contains(query)) {
                    filtered.add(item);
                }
            }
            items = filtered;
        }
        adapter.setItems(items);
        boolean empty = items.isEmpty();
        recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            emptyIcon.setImageResource(emptyIconRes);
            emptyTitle.setText(query.isEmpty() ? emptyTitleRes : R.string.find_no_result);
            emptyDesc.setText(query.isEmpty() ? emptyDescRes : R.string.action_search_library);
        }
    }

    private List<LibraryItem> buildBookmarkItems() {
        List<LibraryItem> items = new ArrayList<>();
        for (Bookmark bookmark : database.getBookmarks()) {
            String subtitle = UrlUtils.prettyUrl(bookmark.url);
            if (bookmark.createdAt > 0) {
                subtitle += " · " + UiUtils.formatTime(bookmark.createdAt);
            }
            items.add(LibraryItem.bookmark(bookmark, subtitle));
        }
        return items;
    }

    private List<LibraryItem> buildReadingItems() {
        List<LibraryItem> items = new ArrayList<>();
        for (Bookmark bookmark : database.getReadingItems()) {
            String subtitle = UrlUtils.prettyUrl(bookmark.url);
            if (bookmark.createdAt > 0) {
                subtitle += " · " + UiUtils.formatTime(bookmark.createdAt);
            }
            items.add(LibraryItem.readLater(bookmark, subtitle));
        }
        return items;
    }

    private List<LibraryItem> buildHistoryItems() {
        List<LibraryItem> items = new ArrayList<>();
        for (HistoryItem history : database.getHistory()) {
            StringBuilder subtitle = new StringBuilder(UrlUtils.prettyUrl(history.url));
            if (history.visitedAt > 0) {
                subtitle.append(" · ").append(UiUtils.formatTime(history.visitedAt));
            }
            if (history.visitCount > 1) {
                subtitle.append(" · 访问 ").append(history.visitCount).append(" 次");
            }
            items.add(LibraryItem.history(history, subtitle.toString()));
        }
        return items;
    }

    private List<LibraryItem> buildDownloadItems() {
        List<LibraryItem> items = new ArrayList<>();
        List<Long> idList = prefs.downloadIds();
        if (idList.isEmpty() || downloadManager == null) {
            return items;
        }
        long[] ids = new long[idList.size()];
        for (int i = 0; i < idList.size(); i++) {
            ids[i] = idList.get(i);
        }
        DownloadManager.Query query = new DownloadManager.Query().setFilterById(ids);
        try (Cursor cursor = downloadManager.query(query)) {
            if (cursor == null) {
                return items;
            }
            int idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID);
            int titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE);
            int statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            int totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
            int soFarCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
            int mimeCol = cursor.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE);
            int timeCol = cursor.getColumnIndex(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP);
            while (cursor.moveToNext()) {
                long id = idCol >= 0 ? cursor.getLong(idCol) : -1;
                String title = titleCol >= 0 ? cursor.getString(titleCol) : null;
                if (title == null || title.trim().isEmpty()) {
                    title = getString(R.string.download_untitled);
                }
                int status = statusCol >= 0 ? cursor.getInt(statusCol) : -1;
                long total = totalCol >= 0 ? cursor.getLong(totalCol) : -1;
                long soFar = soFarCol >= 0 ? cursor.getLong(soFarCol) : 0;
                String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : "";

                StringBuilder subtitle = new StringBuilder(statusLabel(status));
                if (status == DownloadManager.STATUS_RUNNING && total > 0) {
                    subtitle.append(" · ").append(Math.min(100, soFar * 100 / total)).append("%");
                }
                subtitle.append(" · ").append(UiUtils.formatBytes(total > 0 ? total : -1));
                long time = timeCol >= 0 ? cursor.getLong(timeCol) : 0;
                if (time > 0) {
                    subtitle.append(" · ").append(UiUtils.formatTime(time));
                }
                items.add(LibraryItem.download(id, title, subtitle.toString(), mime, status));
            }
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
        items.sort((a, b) -> Long.compare(b.id, a.id));
        return items;
    }

    private String statusLabel(int status) {
        switch (status) {
            case DownloadManager.STATUS_PENDING:
                return getString(R.string.download_status_pending);
            case DownloadManager.STATUS_RUNNING:
                return getString(R.string.download_status_running);
            case DownloadManager.STATUS_PAUSED:
                return getString(R.string.download_status_paused);
            case DownloadManager.STATUS_SUCCESSFUL:
                return getString(R.string.download_status_successful);
            case DownloadManager.STATUS_FAILED:
                return getString(R.string.download_status_failed);
            default:
                return getString(R.string.download_status_unknown);
        }
    }

    @Override
    public void onOpen(@NonNull LibraryItem item, boolean newTab) {
        if (item.type == LibraryItem.TYPE_DOWNLOAD) {
            openDownload(item);
            return;
        }
        if (!UrlUtils.isWebUrl(item.url)) {
            Toast.makeText(this, R.string.toast_url_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent data = new Intent();
        data.putExtra(EXTRA_OPEN_URL, item.url);
        data.putExtra(EXTRA_OPEN_NEW_TAB, newTab);
        setResult(Activity.RESULT_OK, data);
        finish();
    }

    @Override
    public void onDelete(@NonNull LibraryItem item) {
        if (item.type == LibraryItem.TYPE_BOOKMARK) {
            database.removeBookmarkById(item.id);
        } else if (item.type == LibraryItem.TYPE_HISTORY) {
            database.removeHistoryById(item.id);
        } else if (item.type == LibraryItem.TYPE_READ_LATER) {
            database.removeReadingItemById(item.id);
            Toast.makeText(this, R.string.toast_read_later_removed, Toast.LENGTH_SHORT).show();
        }
        loadData();
    }

    @Override
    public void onEdit(@NonNull LibraryItem item) {
        if (item.type != LibraryItem.TYPE_BOOKMARK) {
            return;
        }
        EditText titleInput = new EditText(this);
        titleInput.setHint(R.string.edit_hint_title);
        titleInput.setText(item.title);
        EditText urlInput = new EditText(this);
        urlInput.setHint(R.string.edit_hint_url);
        urlInput.setText(item.url);
        urlInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);

        android.widget.LinearLayout container = new android.widget.LinearLayout(this);
        container.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = UiUtils.dp(this, 20);
        container.setPadding(pad, UiUtils.dp(this, 6), pad, 0);
        container.addView(titleInput);
        container.addView(urlInput);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.edit_bookmark_title)
                .setView(container)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_done, (dialog, which) -> {
                    String url = urlInput.getText().toString().trim();
                    if (!UrlUtils.isWebUrl(url)) {
                        Toast.makeText(this, R.string.toast_invalid_url, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String title = titleInput.getText().toString().trim();
                    if (title.isEmpty()) {
                        title = UrlUtils.fallbackTitle(url);
                    }
                    if (!url.equals(item.url)) {
                        database.removeBookmarkById(item.id);
                    }
                    database.addBookmark(title, url);
                    loadData();
                })
                .show();
    }

    @Override
    public void onRemoveDownloadRecord(@NonNull LibraryItem item) {
        prefs.removeDownloadId(item.id);
        Toast.makeText(this, R.string.toast_download_record_removed, Toast.LENGTH_SHORT).show();
        loadData();
    }

    private void confirmClearHistory() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.history_clear_confirm_title)
                .setMessage(R.string.history_clear_confirm_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_clear, (dialog, which) -> {
                    database.clearHistory();
                    Toast.makeText(this, R.string.history_clear_done, Toast.LENGTH_SHORT).show();
                    loadData();
                })
                .show();
    }

    private void openDownload(LibraryItem item) {
        if (downloadManager == null) {
            Toast.makeText(this, R.string.toast_download_not_found, Toast.LENGTH_SHORT).show();
            return;
        }
        if (item.downloadStatus == DownloadManager.STATUS_RUNNING
                || item.downloadStatus == DownloadManager.STATUS_PENDING
                || item.downloadStatus == DownloadManager.STATUS_PAUSED) {
            Toast.makeText(this, R.string.toast_download_in_progress, Toast.LENGTH_SHORT).show();
            return;
        }
        if (item.downloadStatus != DownloadManager.STATUS_SUCCESSFUL) {
            Toast.makeText(this, R.string.download_status_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = downloadManager.getUriForDownloadedFile(item.id);
        if (uri == null) {
            Toast.makeText(this, R.string.toast_download_not_found, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, item.mime.isEmpty() ? "*/*" : item.mime);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.toast_no_app_for_file, Toast.LENGTH_SHORT).show();
        }
    }
}
