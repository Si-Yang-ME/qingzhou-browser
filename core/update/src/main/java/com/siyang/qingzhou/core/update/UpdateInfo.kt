package com.siyang.qingzhou.core.update

/** Immutable description of a newer stable release offered by GitHub Releases. */
data class UpdateInfo(
    val version: String = "",
    val title: String = "",
    val notes: String = "",
    val apkUrl: String = "",
    val publishedAt: String = ""
) {
    /** Short version label such as "1.1" or "1.1.2". */
    fun displayVersion(): String = UpdateChecker.displayVersion(version)
}
