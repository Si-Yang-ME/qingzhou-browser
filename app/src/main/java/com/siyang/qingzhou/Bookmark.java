package com.siyang.qingzhou;

/** A saved bookmark. Pure data object. */
public final class Bookmark {
    public final long id;
    public final String title;
    public final String url;
    public final long createdAt;

    public Bookmark(long id, String title, String url, long createdAt) {
        this.id = id;
        this.title = title == null ? "" : title;
        this.url = url == null ? "" : url;
        this.createdAt = createdAt;
    }
}
