package com.siyang.qingzhou;

/** A history entry. Pure data object. */
public final class HistoryItem {
    public final long id;
    public final String title;
    public final String url;
    public final long visitedAt;
    public final int visitCount;

    public HistoryItem(long id, String title, String url, long visitedAt, int visitCount) {
        this.id = id;
        this.title = title == null ? "" : title;
        this.url = url == null ? "" : url;
        this.visitedAt = visitedAt;
        this.visitCount = visitCount;
    }
}
