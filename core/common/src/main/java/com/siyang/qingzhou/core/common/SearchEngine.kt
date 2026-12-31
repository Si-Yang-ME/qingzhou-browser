// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import java.net.URLEncoder
import java.util.Locale

/** Supported search engines. Pure URL rules covered by JVM unit tests. */
enum class SearchEngine(
    private val id: String,
    private val labelRes: Int,
    private val template: String
) {
    BING("bing", R.string.search_engine_bing, "https://www.bing.com/search?q=%s"),
    BAIDU("baidu", R.string.search_engine_baidu, "https://www.baidu.com/s?wd=%s"),
    GOOGLE("google", R.string.search_engine_google, "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("duckduckgo", R.string.search_engine_duckduckgo, "https://duckduckgo.com/?q=%s");

    fun id(): String = id

    fun labelRes(): Int = labelRes

    fun template(): String = template

    /** Query parameter name expected by this engine's search form. */
    fun queryParam(): String = if (this == BAIDU) "wd" else "q"

    /** The action URL used by the local home page search form. */
    fun searchAction(): String {
        val query = template.indexOf('?')
        return if (query < 0) template else template.substring(0, query)
    }

    fun buildSearchUrl(query: String?): String = String.format(
        Locale.ROOT,
        template,
        encode(query?.trim().orEmpty())
    )

    companion object {
        @JvmStatic
        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id == id } ?: BING

        internal fun encode(value: String): String =
            URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}
