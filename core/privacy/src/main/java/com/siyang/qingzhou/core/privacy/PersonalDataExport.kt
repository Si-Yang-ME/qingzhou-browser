// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.privacy

import org.json.JSONArray
import org.json.JSONObject

/** Builds a portable personal-data export for GDPR Art. 15 / Art. 20. */
object PersonalDataExport {

    private const val EXPORT_FORMAT = "qingzhou-personal-data"
    private const val EXPORT_VERSION = 1

    @JvmStatic
    fun build(
        bookmarks: List<JSONObject>,
        history: List<JSONObject>,
        readingList: List<JSONObject>,
        downloads: List<JSONObject>,
        consent: JSONObject,
        appVersion: String = "unknown"
    ): JSONObject = JSONObject().apply {
        put("format", EXPORT_FORMAT)
        put("export_version", EXPORT_VERSION)
        put("exported_at_millis", System.currentTimeMillis())
        put("app_version", appVersion)
        put("notice", "All data below is stored locally on your device; no account or server copy exists.")
        put("consent", consent)
        put("bookmarks", toArray(bookmarks))
        put("history", toArray(history))
        put("reading_list", toArray(readingList))
        put("downloads", toArray(downloads))
    }

    private fun toArray(items: List<JSONObject>): JSONArray =
        JSONArray().apply { items.forEach { put(it) } }
}
