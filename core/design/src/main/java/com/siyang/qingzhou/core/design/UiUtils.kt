// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.util.TypedValue
import android.view.Window
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shared UI helpers: edge-to-edge insets, theme-aware system bars, formatting. */
object UiUtils {

    /** Enables true edge-to-edge rendering and theme-aware translucent system bars. */
    @JvmStatic
    fun applyEdgeToEdge(activity: Activity) {
        val window: Window = activity.window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        syncSystemBars(activity)
    }

    /** Refreshes status/navigation bar icon contrast after a day/night theme switch. */
    @JvmStatic
    fun syncSystemBars(activity: Activity) {
        val window = activity.window
        val light = !isNightMode(activity)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = light
        controller.isAppearanceLightNavigationBars = light
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    /** 0 = follow system, 1 = light, 2 = dark. */
    @JvmStatic
    fun applyThemeMode(mode: Int) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                1 -> AppCompatDelegate.MODE_NIGHT_NO
                2 -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    @JvmStatic
    fun themeLabelRes(mode: Int): Int = when (mode) {
        1 -> R.string.settings_theme_light
        2 -> R.string.settings_theme_dark
        else -> R.string.settings_theme_system
    }

    @JvmStatic
    fun isNightMode(context: Context): Boolean {
        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    @JvmStatic
    fun isWatch(context: Context): Boolean {
        val config = context.resources.configuration
        val watchType = (config.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
            Configuration.UI_MODE_TYPE_WATCH
        val tinyWidth = config.smallestScreenWidthDp > 0 && config.smallestScreenWidthDp < 280
        return watchType || tinyWidth
    }

    @JvmStatic
    fun dp(context: Context, value: Float): Int = Math.round(
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics)
    )

    @JvmStatic
    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "未知大小"
        if (bytes < 1024) return "$bytes B"
        var value = bytes.toDouble()
        val units = arrayOf("KB", "MB", "GB", "TB")
        var unit = -1
        do {
            value /= 1024.0
            unit++
        } while (value >= 1024 && unit < units.size - 1)
        return if (value >= 100) String.format(Locale.getDefault(), "%.0f %s", value, units[unit])
        else String.format(Locale.getDefault(), "%.1f %s", value, units[unit])
    }

    @JvmStatic
    fun formatTime(millis: Long): String =
        if (millis <= 0) "" else SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}

/** Keeps self-drawn dialog content scrollable on watches and short screens. */
class DialogScroll(context: Context) : android.widget.ScrollView(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxHeight = UiUtils.dp(
            context, (AdaptiveWindow.metricsOf(context).heightDp - 40f).coerceAtLeast(180f)
        )
        super.onMeasure(
            widthMeasureSpec,
            android.view.View.MeasureSpec.makeMeasureSpec(maxHeight, android.view.View.MeasureSpec.AT_MOST)
        )
    }
}
