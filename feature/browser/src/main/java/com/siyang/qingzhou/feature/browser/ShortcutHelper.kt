// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.browser

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build

/** Publishes long-press launcher shortcuts for common browser actions. */
object ShortcutHelper {

    @JvmStatic
    fun publish(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        val shortcuts = listOf(
            build(context, "new_tab", R.string.action_new_tab, R.drawable.ic_add, MainActivity.ACTION_NEW_TAB),
            build(context, "bookmarks", R.string.action_bookmarks_shortcut, R.drawable.ic_bookmark, MainActivity.ACTION_OPEN_LIBRARY),
            build(context, "settings", R.string.action_settings, R.drawable.ic_settings, MainActivity.ACTION_OPEN_SETTINGS)
        )
        try {
            manager.setDynamicShortcuts(shortcuts)
        } catch (_: RuntimeException) {
            // Launcher shortcuts are optional; never let them crash startup.
        }
    }

    private fun build(context: Context, id: String, labelRes: Int, iconRes: Int, action: String): ShortcutInfo {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return ShortcutInfo.Builder(context, id)
            .setShortLabel(context.getString(labelRes))
            .setLongLabel(context.getString(labelRes))
            .setIcon(Icon.createWithResource(context, iconRes))
            .setIntent(intent)
            .build()
    }
}
