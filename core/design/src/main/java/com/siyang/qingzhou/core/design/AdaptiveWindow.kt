// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.util.DisplayMetrics
import android.view.View
import android.view.ViewGroup
import android.view.WindowMetrics
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.siyang.qingzhou.core.common.DeviceMetrics
import com.siyang.qingzhou.core.common.DeviceProfile
import com.siyang.qingzhou.core.common.DeviceProfileEngine
import kotlin.math.max
import kotlin.math.roundToInt

/** Applies [DeviceProfile] to the live window, insets, round screens and unusual aspect ratios. */
object AdaptiveWindow {

    @JvmStatic
    fun profileOf(context: Context): DeviceProfile = DeviceProfileEngine.resolve(metricsOf(context))

    @JvmStatic
    fun metricsOf(context: Context): DeviceMetrics {
        val dm: DisplayMetrics = context.resources.displayMetrics
        var wPx = dm.widthPixels
        var hPx = dm.heightPixels
        if (context is Activity) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds: WindowMetrics = context.windowManager.currentWindowMetrics
                wPx = bounds.bounds.width()
                hPx = bounds.bounds.height()
            } else @Suppress("DEPRECATION") {
                val rect = android.graphics.Rect()
                context.windowManager.defaultDisplay.getRectSize(rect)
                wPx = rect.width()
                hPx = rect.height()
            }
        }
        val density = max(0.5f, dm.density)
        val wDp = (wPx / density).roundToInt().coerceAtLeast(120)
        val hDp = (hPx / density).roundToInt().coerceAtLeast(120)
        val config: Configuration = context.resources.configuration
        return DeviceMetrics(
            widthDp = wDp,
            heightDp = hDp,
            smallestWidthDp = config.smallestScreenWidthDp.takeIf { it > 0 } ?: minOf(wDp, hDp),
            fontScale = config.fontScale,
            isRound = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                config.screenLayout and Configuration.SCREENLAYOUT_ROUND_YES != 0,
            isWatch = UiUtils.isWatch(context)
        )
    }

    /** Returns the profile after binding dynamic insets; call again on configuration changes. */
    @JvmStatic
    fun apply(activity: Activity, root: View): DeviceProfile {
        UiUtils.applyEdgeToEdge(activity)
        val profile = profileOf(activity)
        // Store the original padding once so configuration changes never accumulate insets.
        val base = root.getTag(R.id.qz_insets_base_padding) as? IntArray
            ?: intArrayOf(root.paddingLeft, root.paddingTop, root.paddingRight, root.paddingBottom)
                .also { root.setTag(R.id.qz_insets_base_padding, it) }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val roundPad = GlassTokens.dp(activity, if (profileOf(activity).horizontalPaddingDp >= 12) 6f else 2f).toInt()
            view.setPadding(
                base[0] + bars.left + roundPad,
                base[1] + bars.top,
                base[2] + bars.right + roundPad,
                base[3] + bars.bottom
            )
            insets
        }
        ViewCompat.requestApplyInsets(root)
        return profile
    }

    @JvmStatic
    fun applyProfile(view: View?, widthDp: Int, heightDp: Int) {
        view ?: return
        val lp = view.layoutParams ?: return
        if (widthDp > 0) lp.width = GlassTokens.dp(view.context, widthDp.toFloat()).toInt()
        if (heightDp > 0) lp.height = GlassTokens.dp(view.context, heightDp.toFloat()).toInt()
        view.layoutParams = lp
    }

    @JvmStatic
    fun constrainContentWidth(view: View?, profile: DeviceProfile) {
        view ?: return
        val max = profile.contentMaxWidthDp
        if (max <= 0) {
            view.setPadding(
                GlassTokens.dp(view.context, profile.horizontalPaddingDp.toFloat()).toInt(),
                view.paddingTop,
                GlassTokens.dp(view.context, profile.horizontalPaddingDp.toFloat()).toInt(),
                view.paddingBottom
            )
        } else {
            val total = (metricsOf(view.context).widthDp - max).coerceAtLeast(0) / 2
            val pad = total + profile.horizontalPaddingDp
            view.setPadding(
                GlassTokens.dp(view.context, pad.toFloat()).toInt(),
                view.paddingTop,
                GlassTokens.dp(view.context, pad.toFloat()).toInt(),
                view.paddingBottom
            )
        }
    }

    @JvmStatic
    fun scaledSp(context: Context, sp: Float, profile: DeviceProfile): Float =
        (sp * profile.effectiveFontScale).coerceIn(10f, 26f)

    @JvmStatic
    fun applyPadding(view: View?, dp: Int) {
        view ?: return
        val p = GlassTokens.dp(view.context, dp.toFloat()).toInt()
        view.setPadding(p, view.paddingTop, p, view.paddingBottom)
    }

    @JvmStatic
    fun parentOf(view: View?): ViewGroup? = view?.parent as? ViewGroup
}
