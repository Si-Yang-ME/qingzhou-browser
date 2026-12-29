package com.siyang.qingzhou;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** SQLite storage for bookmarks and browsing history. */
public final class BrowserDatabase extends SQLiteOpenHelper {

    private static final String NAME = "qingzhou.db";
    private static final int VERSION = 2;
    private static final int MAX_HISTORY_ROWS = 1000;

    private static volatile BrowserDatabase instance;

    private BrowserDatabase(Context context) {
        super(context.getApplicationContext(), NAME, null, VERSION);
    }

    public static BrowserDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (BrowserDatabase.class) {
                if (instance == null) {
                    instance = new BrowserDatabase(context);
                }
            }
        }
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE bookmarks ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "title TEXT NOT NULL, "
                + "url TEXT NOT NULL UNIQUE, "
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_bookmarks_created ON bookmarks(created_at DESC)");
        db.execSQL("CREATE TABLE history ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "title TEXT NOT NULL, "
                + "url TEXT NOT NULL UNIQUE, "
                + "visited_at INTEGER NOT NULL, "
                + "visit_count INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE INDEX idx_history_visited ON history(visited_at DESC)");
        db.execSQL("CREATE TABLE reading_list ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "title TEXT NOT NULL, "
                + "url TEXT NOT NULL UNIQUE, "
                + "created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX idx_reading_created ON reading_list(created_at DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS reading_list ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "title TEXT NOT NULL, "
                    + "url TEXT NOT NULL UNIQUE, "
                    + "created_at INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_reading_created ON reading_list(created_at DESC)");
        }
    }

    // ---------------------------------------------------------------- bookmarks

    public boolean isBookmarked(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        try (Cursor cursor = getReadableDatabase().query("bookmarks", new String[]{"id"},
                "url = ?", new String[]{url}, null, null, null, "1")) {
            return cursor.moveToFirst();
        }
    }

    public void addBookmark(String title, String url) {
        if (!UrlUtils.isWebUrl(url)) {
            return;
        }
        String safeTitle = cleanTitle(title, url);
        long now = System.currentTimeMillis();
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("title", safeTitle);
        values.put("url", url);
        int updated = db.update("bookmarks", values, "url = ?", new String[]{url});
        if (updated == 0) {
            values.put("created_at", now);
            db.insertWithOnConflict("bookmarks", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    public void removeBookmark(String url) {
        if (url == null) {
            return;
        }
        getWritableDatabase().delete("bookmarks", "url = ?", new String[]{url});
    }

    public void removeBookmarkById(long id) {
        getWritableDatabase().delete("bookmarks", "id = ?", new String[]{String.valueOf(id)});
    }

    public void updateBookmarkTitle(String url, String title) {
        if (!UrlUtils.isWebUrl(url) || title == null || title.trim().isEmpty()) {
            return;
        }
        ContentValues values = new ContentValues();
        values.put("title", title.trim());
        getWritableDatabase().update("bookmarks", values, "url = ?", new String[]{url});
    }

    public List<Bookmark> getBookmarks() {
        return queryBookmarks(null, null);
    }

    public List<Bookmark> recentBookmarks(int limit) {
        return queryBookmarks(null, String.valueOf(Math.max(1, limit)));
    }

    private List<Bookmark> queryBookmarks(String selection, String limit) {
        List<Bookmark> result = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("bookmarks",
                new String[]{"id", "title", "url", "created_at"}, selection, null, null, null,
                "created_at DESC", limit)) {
            while (cursor.moveToNext()) {
                result.add(new Bookmark(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getLong(3)));
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- history

    public void addHistory(String title, String url) {
        if (!UrlUtils.isWebUrl(url)) {
            return;
        }
        String safeTitle = cleanTitle(title, url);
        long now = System.currentTimeMillis();
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("title", safeTitle);
        values.put("visited_at", now);
        int updated = db.update("history", values, "url = ?", new String[]{url});
        if (updated == 0) {
            values.put("url", url);
            values.put("visit_count", 1);
            db.insertWithOnConflict("history", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        } else {
            db.execSQL("UPDATE history SET visit_count = visit_count + 1 WHERE url = ?", new Object[]{url});
        }
        db.execSQL("DELETE FROM history WHERE id IN (SELECT id FROM history ORDER BY visited_at DESC "
                + "LIMIT -1 OFFSET " + MAX_HISTORY_ROWS + ")");
    }

    public List<HistoryItem> getHistory() {
        return queryHistory(null);
    }

    public List<HistoryItem> recentHistory(int limit) {
        return queryHistory(String.valueOf(Math.max(1, limit)));
    }

    private List<HistoryItem> queryHistory(String limit) {
        List<HistoryItem> result = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("history",
                new String[]{"id", "title", "url", "visited_at", "visit_count"}, null, null, null, null,
                "visited_at DESC", limit)) {
            while (cursor.moveToNext()) {
                result.add(new HistoryItem(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getLong(3), cursor.getInt(4)));
            }
        }
        return result;
    }

    public void removeHistoryById(long id) {
        getWritableDatabase().delete("history", "id = ?", new String[]{String.valueOf(id)});
    }

    public void clearHistory() {
        getWritableDatabase().delete("history", null, null);
    }

    // ---------------------------------------------------------------- reading list

    public boolean isReadingItem(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        try (Cursor cursor = getReadableDatabase().query("reading_list", new String[]{"id"},
                "url = ?", new String[]{url}, null, null, null, "1")) {
            return cursor.moveToFirst();
        }
    }

    public void addReadingItem(String title, String url) {
        if (!UrlUtils.isWebUrl(url)) {
            return;
        }
        String safeTitle = cleanTitle(title, url);
        long now = System.currentTimeMillis();
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("title", safeTitle);
        values.put("url", url);
        int updated = db.update("reading_list", values, "url = ?", new String[]{url});
        if (updated == 0) {
            values.put("created_at", now);
            db.insertWithOnConflict("reading_list", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    public void removeReadingItemById(long id) {
        getWritableDatabase().delete("reading_list", "id = ?", new String[]{String.valueOf(id)});
    }

    public List<Bookmark> getReadingItems() {
        List<Bookmark> result = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("reading_list",
                new String[]{"id", "title", "url", "created_at"}, null, null, null, null,
                "created_at DESC")) {
            while (cursor.moveToNext()) {
                result.add(new Bookmark(cursor.getLong(0), cursor.getString(1), cursor.getString(2),
                        cursor.getLong(3)));
            }
        }
        return result;
    }

    private static String cleanTitle(String title, String url) {
        String value = title == null ? "" : title.trim();
        return value.isEmpty() ? UrlUtils.fallbackTitle(url) : value;
    }
}
