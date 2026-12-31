// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.navigation

import android.content.Context
import android.content.Intent

/**
 * 1.3.0: feature-module navigation contract. Feature modules depend only on this contract,
 * never on each other; :app registers the concrete provider at startup.
 */
object NavContracts {
    const val ACTION_NEW_TAB = "com.siyang.qingzhou.ACTION_NEW_TAB"
    const val ACTION_OPEN_LIBRARY = "com.siyang.qingzhou.ACTION_OPEN_LIBRARY"
    const val ACTION_OPEN_SETTINGS = "com.siyang.qingzhou.ACTION_OPEN_SETTINGS"

    const val EXTRA_TAB = "extra_tab"
    const val EXTRA_OPEN_URL = "extra_open_url"
    const val EXTRA_OPEN_NEW_TAB = "extra_open_new_tab"

    const val TAB_BOOKMARKS = "bookmarks"
    const val TAB_HISTORY = "history"
    const val TAB_DOWNLOADS = "downloads"
    const val TAB_READ_LATER = "read_later"
}

interface FeatureIntentProvider {
    fun libraryIntent(context: Context, tab: String): Intent
    fun settingsIntent(context: Context): Intent
}

object Navigator {
    @Volatile
    private var provider: FeatureIntentProvider? = null

    fun register(provider: FeatureIntentProvider) {
        this.provider = provider
    }

    fun libraryIntent(context: Context, tab: String): Intent =
        provider?.libraryIntent(context, tab)
            ?: throw IllegalStateException("FeatureIntentProvider not registered")

    fun settingsIntent(context: Context): Intent =
        provider?.settingsIntent(context)
            ?: throw IllegalStateException("FeatureIntentProvider not registered")
}
