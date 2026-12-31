// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou

import android.app.Activity
import android.graphics.Canvas
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassIconButton
import com.siyang.qingzhou.core.design.GlassProgress
import com.siyang.qingzhou.core.design.GlassSwitch
import com.siyang.qingzhou.core.design.GlassTabBar
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Guards against self-drawn Glass widgets collapsing or swallowing their sibling labels. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UiLayoutRegressionTest {

    @Test
    fun phoneLayoutsHaveVisibleGlassWidgets() {
        val activity = createActivity()
        val w = dp(activity, 360f)
        val h = dp(activity, 780f)
        listOf(
            R.layout.activity_settings,
            R.layout.activity_main,
            R.layout.activity_library,
            R.layout.view_find_bar,
            R.layout.dialog_tabs,
            R.layout.item_library,
            R.layout.item_tab,
            R.layout.view_error_state,
            R.layout.activity_consent,
            R.layout.activity_legal
        ).forEach { checkLayout(activity, it, w, h) }
    }

    @Test
    fun watchLayoutsHaveVisibleGlassWidgets() {
        val activity = createActivity()
        val size = dp(activity, 280f)
        listOf(
            R.layout.activity_settings_watch,
            R.layout.activity_main_watch,
            R.layout.activity_library_watch,
            R.layout.item_library_watch,
            R.layout.activity_consent
        ).forEach { checkLayout(activity, it, size, size) }
    }

    @Test
    fun tabletLayoutsHaveVisibleGlassWidgets() {
        val activity = createActivity()
        val w = dp(activity, 900f)
        val h = dp(activity, 1200f)
        listOf(R.layout.activity_settings, R.layout.activity_main, R.layout.activity_library,
            R.layout.activity_consent, R.layout.activity_legal)
            .forEach { checkLayout(activity, it, w, h) }
    }

    @Test
    fun consentSwitchesAreOptInByDefault() {
        val activity = createActivity()
        val root = LayoutInflater.from(activity).inflate(R.layout.activity_consent, null)
        val switches = mutableListOf<GlassSwitch>()
        fun walk(v: View) {
            if (v is GlassSwitch) switches.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        assertTrue("consent screen must expose granular switches", switches.size >= 4)
        switches.forEach { assertFalse("GDPR: ${it.resources.getResourceEntryName(it.id)} must default off", it.isChecked) }
    }

    @Test
    fun glassWidgetsDrawWithoutErrors() {
        val activity = createActivity()
        val w = dp(activity, 360f)
        val h = dp(activity, 780f)
        val root = LayoutInflater.from(activity).inflate(R.layout.activity_settings, null)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        root.draw(Canvas())
    }

    private fun createActivity(): Activity =
        Robolectric.buildActivity(Activity::class.java).setup().get().apply {
            setTheme(com.siyang.qingzhou.core.design.R.style.Theme_Qingzhou)
        }

    private fun dp(activity: Activity, value: Float): Int =
        (value * activity.resources.displayMetrics.density).toInt()

    private fun checkLayout(activity: Activity, resId: Int, widthPx: Int, heightPx: Int) {
        val name = activity.resources.getResourceEntryName(resId)
        val root = LayoutInflater.from(activity).inflate(resId, null)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val density = activity.resources.displayMetrics.density

        fun walk(v: View) {
            if (v.visibility == View.GONE) return
            when (v) {
                is GlassSwitch -> {
                    assertTrue("$name: GlassSwitch width ${v.measuredWidth} too wide",
                        v.measuredWidth <= 96f * density)
                    assertTrue("$name: GlassSwitch height ${v.measuredHeight} collapsed",
                        v.measuredHeight >= 24f * density)
                }
                is GlassIconButton, is GlassButton, is GlassProgress, is GlassTabBar -> {
                    assertTrue("$name: ${v.javaClass.simpleName} measured ${v.measuredWidth}x${v.measuredHeight}",
                        v.measuredWidth > 0 && v.measuredHeight > 0)
                }
            }
            if (v is LinearLayout && v.orientation == LinearLayout.HORIZONTAL && v.width > 0) {
                val children = (0 until v.childCount).map { v.getChildAt(it) }
                val switches = children.filterIsInstance<GlassSwitch>()
                if (switches.isNotEmpty()) {
                    val toggle = switches.first()
                    assertTrue("$name: GlassSwitch swallows ${toggle.width}/${v.width} of row",
                        toggle.width < v.width * 0.35f)
                    val label = children.firstOrNull {
                        it !== toggle && it.visibility != View.GONE && it.width > 0
                    }
                    assertNotNull("$name: missing label column beside GlassSwitch", label)
                    assertTrue("$name: label column squeezed to ${label!!.width}/${v.width}",
                        label.width > v.width * 0.45f)
                }
            }
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(root)
    }
}
