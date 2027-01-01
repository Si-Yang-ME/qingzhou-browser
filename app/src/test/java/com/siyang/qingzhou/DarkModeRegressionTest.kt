// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuffColorFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.graphics.ColorUtils
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.GlassIconButton
import com.siyang.qingzhou.core.design.GlassTokens
import com.siyang.qingzhou.core.design.IosToast
import com.siyang.qingzhou.core.design.UiUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Guards full dark-mode coverage: palette, system bars, self-drawn icons and notification pill. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "night")
class DarkModeRegressionTest {

    @Test
    fun darkPaletteUsesAppleSystemColors() {
        val activity = createActivity()
        val c = activity.resources
        assertEquals(Color.parseColor("#000000"), c.getColor(com.siyang.qingzhou.core.design.R.color.qz_surface))
        assertEquals(Color.parseColor("#1C1C1E"), c.getColor(com.siyang.qingzhou.core.design.R.color.qz_card))
        assertEquals(Color.WHITE, c.getColor(com.siyang.qingzhou.core.design.R.color.qz_on_surface))
        assertEquals(Color.parseColor("#0A84FF"), c.getColor(com.siyang.qingzhou.core.design.R.color.qz_primary))
        assertEquals(Color.parseColor("#1C3A5E"), c.getColor(com.siyang.qingzhou.core.design.R.color.qz_primary_container))
        assertEquals(Color.parseColor("#30D158"), c.getColor(com.siyang.qingzhou.core.design.R.color.qz_green))
        assertTrue(UiUtils.isNightMode(activity))
        assertEquals(Color.WHITE, GlassTokens.resolveOnSurface(activity))
    }

    @Test
    fun edgeToEdgeAndInsetsAreIdempotent() {
        val activity = createActivity()
        val root = LayoutInflater.from(activity).inflate(R.layout.activity_settings, null)
        activity.setContentView(root)
        val initial = intArrayOf(root.paddingLeft, root.paddingTop, root.paddingRight, root.paddingBottom)
        AdaptiveWindow.apply(activity, root)
        AdaptiveWindow.apply(activity, root)
        assertEquals(Color.TRANSPARENT, activity.window.statusBarColor)
        assertEquals(Color.TRANSPARENT, activity.window.navigationBarColor)
        val tag = root.getTag(com.siyang.qingzhou.core.design.R.id.qz_insets_base_padding) as? IntArray
        assertNotNull("base padding must be cached to prevent accumulation", tag)
        assertEquals(initial.toList(), tag!!.toList())
    }

    @Test
    fun selfDrawnIconsAreTintedForDarkMode() {
        val activity = createActivity()
        val root = LayoutInflater.from(activity).inflate(R.layout.activity_main, null)
        val density = activity.resources.displayMetrics.density
        root.measure(
            View.MeasureSpec.makeMeasureSpec((360f * density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((780f * density).toInt(), View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        root.draw(Canvas())
        val buttons = mutableListOf<GlassIconButton>()
        fun walk(v: View) {
            if (v is GlassIconButton) buttons.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        assertTrue("main screen must expose self-drawn icon buttons", buttons.isNotEmpty())
        buttons.filter { it.visibility != View.GONE && it.width > 0 }.forEach { btn ->
            val filter = btn.iconDrawable?.colorFilter as? PorterDuffColorFilter
            assertNotNull("icon button ${btn.id} must be tinted in dark mode", filter)
            assertTrue("resolved dark foreground must be light",
                ColorUtils.calculateLuminance(GlassTokens.resolveOnSurface(activity)) > 0.5f)
        }
    }

    @Test
    fun iosToastRendersWithoutErrorsInDarkMode() {
        val activity = createActivity()
        activity.setContentView(FrameLayout(activity))
        IosToast.show(activity, "已保存书签")
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val decor = activity.window.decorView as FrameLayout
        val host = decor.findViewById<FrameLayout>(com.siyang.qingzhou.core.design.R.id.qz_ios_toast_host)
        assertNotNull("Dynamic Island toast host must be attached", host)
        assertEquals("only one pill after first toast", 1, host!!.childCount)
        val lp = host.getChildAt(0).layoutParams as FrameLayout.LayoutParams
        assertTrue("toast must sit below the 12dp status-bar offset",
            lp.topMargin >= UiUtils.dp(activity, 12f))
        val pill = host.getChildAt(0)
        pill.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.UNSPECIFIED)
        )
        pill.layout(0, 0, pill.measuredWidth, pill.measuredHeight)
        assertTrue("toast pill must have non-zero width", pill.measuredWidth > 0)
        pill.draw(Canvas())

        // A second toast must replace the previous pill instead of stacking on top of it.
        IosToast.show(activity, "下载完成")
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals("consecutive toasts must not overlap", 1, host.childCount)
    }

    private fun createActivity(): Activity =
        Robolectric.buildActivity(Activity::class.java).setup().get().apply {
            setTheme(com.siyang.qingzhou.core.design.R.style.Theme_Qingzhou)
        }
}
