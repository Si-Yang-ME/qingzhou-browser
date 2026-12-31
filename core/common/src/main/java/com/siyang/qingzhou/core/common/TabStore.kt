// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Serializes the open tab list so it survives process death. Pure JSON logic, no Android imports. */
object TabStore {

    const val MAX_TABS = 12
    private const val FORMAT_VERSION = 1

    data class Snapshot(val url: String = "", val title: String = "")

    data class State(val tabs: List<Snapshot> = emptyList(), val activeIndex: Int = 0)

    @JvmStatic
    fun serialize(tabs: List<Snapshot>, activeIndex: Int): String = try {
        val root = JSONObject()
        val array = JSONArray()
        root.put("version", FORMAT_VERSION)
        for (i in 0 until minOf(tabs.size, MAX_TABS)) {
            val snapshot = tabs[i]
            if (snapshot.url.trim().isEmpty()) continue
            array.put(JSONObject().put("url", snapshot.url).put("title", snapshot.title))
        }
        root.put("tabs", array)
        root.put("active", activeIndex.coerceIn(0, (array.length() - 1).coerceAtLeast(0)))
        root.toString()
    } catch (_: JSONException) {
        ""
    }

    @JvmStatic
    fun deserialize(json: String?): State {
        val tabs = mutableListOf<Snapshot>()
        if (json == null || json.trim().isEmpty()) return State(tabs, 0)
        return try {
            val root = JSONObject(json)
            root.optJSONArray("tabs")?.let { array ->
                for (i in 0 until array.length()) {
                    if (tabs.size >= MAX_TABS) break
                    val item = array.optJSONObject(i) ?: continue
                    val url = item.optString("url", "").trim()
                    if (url.isEmpty()) continue
                    tabs.add(Snapshot(url, item.optString("title", "")))
                }
            }
            val active = if (tabs.isEmpty()) 0 else root.optInt("active", 0).coerceIn(0, tabs.size - 1)
            State(tabs, active)
        } catch (_: JSONException) {
            State(emptyList(), 0)
        }
    }
}
