// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

/** Immutable description of a newer stable release offered by GitHub Releases. */
data class UpdateInfo(
    val version: String = "",
    val title: String = "",
    val notes: String = "",
    val apkUrl: String = "",
    val publishedAt: String = "",
    val sha256: String = "",
    val sha256Url: String = ""
) {
    /** Short version label such as "1.1" or "1.3.2". */
    fun displayVersion(): String = UpdateChecker.displayVersion(version)

    /** Stable private cache file name for this release. */
    fun cacheFileName(): String = "qingzhou-browser-$version.apk"

    /** Partial download file name used for resume and crash recovery. */
    fun partialFileName(): String = "${cacheFileName()}.part"
}
