package com.siyang.qingzhou;

/** Immutable description of a newer stable release offered by GitHub Releases. */
public final class UpdateInfo {

    public final String version;
    public final String title;
    public final String notes;
    public final String apkUrl;
    public final String publishedAt;

    public UpdateInfo(String version, String title, String notes, String apkUrl, String publishedAt) {
        this.version = version == null ? "" : version;
        this.title = title == null ? "" : title;
        this.notes = notes == null ? "" : notes;
        this.apkUrl = apkUrl == null ? "" : apkUrl;
        this.publishedAt = publishedAt == null ? "" : publishedAt;
    }

    /** Short version label such as "1.1" or "1.1.2". */
    public String displayVersion() {
        return UpdateChecker.displayVersion(version);
    }
}
