package com.siyang.qingzhou;

/** A row shown in the bookmarks / history / downloads library. */
public final class LibraryItem {

    public static final int TYPE_BOOKMARK = 0;
    public static final int TYPE_HISTORY = 1;
    public static final int TYPE_DOWNLOAD = 2;
    public static final int TYPE_READ_LATER = 3;

    public final int type;
    public final long id;
    public final String title;
    public final String subtitle;
    public final String url;
    public final String mime;
    public final int downloadStatus;

    private LibraryItem(int type, long id, String title, String subtitle, String url, String mime,
                        int downloadStatus) {
        this.type = type;
        this.id = id;
        this.title = title == null ? "" : title;
        this.subtitle = subtitle == null ? "" : subtitle;
        this.url = url == null ? "" : url;
        this.mime = mime == null ? "" : mime;
        this.downloadStatus = downloadStatus;
    }

    public static LibraryItem bookmark(Bookmark bookmark, String subtitle) {
        return new LibraryItem(TYPE_BOOKMARK, bookmark.id, bookmark.title, subtitle, bookmark.url, "", -1);
    }

    public static LibraryItem history(HistoryItem history, String subtitle) {
        return new LibraryItem(TYPE_HISTORY, history.id, history.title, subtitle, history.url, "", -1);
    }

    public static LibraryItem readLater(Bookmark item, String subtitle) {
        return new LibraryItem(TYPE_READ_LATER, item.id, item.title, subtitle, item.url, "", -1);
    }

    public static LibraryItem download(long id, String title, String subtitle, String mime, int status) {
        return new LibraryItem(TYPE_DOWNLOAD, id, title, subtitle, "", mime, status);
    }
}
