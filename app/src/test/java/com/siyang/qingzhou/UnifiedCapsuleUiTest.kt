// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.siyang.qingzhou.core.common.HomePage
import com.siyang.qingzhou.core.common.SearchEngine
import com.siyang.qingzhou.core.design.GlassCapsuleTabBar
import com.siyang.qingzhou.core.design.GlassCard
import com.siyang.qingzhou.core.design.GlassDialog
import com.siyang.qingzhou.core.design.GlassPainter
import com.siyang.qingzhou.core.design.GlassIconButton
import com.siyang.qingzhou.core.design.GlassInputBar
import com.siyang.qingzhou.core.design.GlassTokens
import com.siyang.qingzhou.core.design.GlassToolbar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

/** 1.4.0: guards the unified capsule navigation and start-page design. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UnifiedCapsuleUiTest {

    @Test
    fun phoneShellUsesSingleCapsuleToolbarAndFourTabCapsule() {
        val activity = createActivity()
        val w = dp(activity, 360f)
        val h = dp(activity, 780f)
        val root = LayoutInflater.from(activity).inflate(R.layout.activity_main, null)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        root.draw(Canvas())

        val tabs = root.findViewById<GlassCapsuleTabBar>(R.id.capsule_tabs)
        assertNotNull("1.4.0 phone shell must expose a capsule tab bar", tabs)
        assertTrue(tabs!!.measuredWidth > 0 && tabs.measuredHeight > 0)
        assertNotNull(root.findViewById<View>(R.id.top_capsule))
        assertNotNull(root.findViewById<View>(R.id.btn_back))
        assertNotNull(root.findViewById<View>(R.id.btn_forward))
        assertNotNull(root.findViewById<View>(R.id.btn_theme))
        assertNotNull(root.findViewById<View>(R.id.btn_star))
        assertNotNull(root.findViewById<View>(R.id.btn_refresh))
        assertNotNull(root.findViewById<View>(R.id.btn_more))
        // All navigation lives in one capsule; the old five circular bottom buttons are gone.
        assertEquals(null, root.findViewById<View>(R.id.btn_library))
        assertEquals(null, root.findViewById<View>(R.id.btn_home))
        assertEquals(null, root.findViewById<View>(R.id.btn_tabs))
        tabs.setTabs(listOf(
            GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_home, "起始页"),
            GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_shield, "隐私"),
            GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_layers, "标签"),
            GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_grid, "设置")
        ))
        tabs.setBadge(3, 2)
        tabs.setSelectedTabPosition(2)
        tabs.draw(Canvas())
        assertEquals(2, tabs.getSelectedTabPosition())
    }

    @Test
    fun startPageMatchesUnifiedIosPreview() {
        val html = HomePage.build(SearchEngine.BING, null, true,
            blockedCount = 12L, timeText = "09:41", greeting = "上午好")
        assertTrue(html.contains("上午好"))
        assertTrue(html.contains(">09:41</div>"))
        assertTrue(html.contains("常访站点"))
        assertTrue(html.contains("今日一览"))
        assertTrue(html.contains("已为你拦下 12 次追踪请求"))
        assertTrue(html.contains("qingzhou://reader"))
        assertTrue(html.contains("https://www.apple.com"))
        assertTrue(html.contains("https://github.com"))
        assertTrue(html.contains("https://zh.wikipedia.org"))
        assertTrue(html.contains("linear-gradient("))
        assertTrue(html.contains("color-scheme:dark"))
        assertTrue(html.contains("default-src 'none'"))
        assertFalse(html.lowercase().contains("<script"))
    }

    @Test
    fun secondaryToolbarsDrawFloatingCapsules() {
        val activity = createActivity()
        val w = dp(activity, 360f)
        val h = dp(activity, 780f)
        listOf(R.layout.activity_settings, R.layout.activity_library,
            R.layout.activity_consent, R.layout.activity_legal).forEach { res ->
            val root = LayoutInflater.from(activity).inflate(res, null)
            root.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, root.measuredWidth, root.measuredHeight)
            root.draw(Canvas())
            val toolbar = root.findViewById<View>(R.id.toolbar)
            assertNotNull("missing toolbar in ${activity.resources.getResourceEntryName(res)}", toolbar)
            assertTrue(toolbar!!.measuredHeight > 0)
        }
    }

    @Test
    fun capsuleLongPressTriggersQuickActionsWithoutChangingSelection() {
        val activity = createActivity()
        val tabs = GlassCapsuleTabBar(activity).apply {
            setTabs(listOf(
                GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_home, "起始页"),
                GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_shield, "隐私"),
                GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_layers, "标签"),
                GlassCapsuleTabBar.CapsuleTab(R.drawable.ic_grid, "设置")
            ))
            measure(
                View.MeasureSpec.makeMeasureSpec(dp(activity, 340f), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(dp(activity, 62f), View.MeasureSpec.EXACTLY)
            )
            layout(0, 0, measuredWidth, measuredHeight)
        }
        activity.setContentView(tabs)
        var longPressed = -1
        var selected = -1
        tabs.onTabLongPressed = { longPressed = it }
        tabs.onTabSelected = { selected = it }
        val x = tabs.measuredWidth * 5f / 8f
        tabs.dispatchTouchEvent(MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, x, 10f, 0))
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(600L, TimeUnit.MILLISECONDS)
        tabs.dispatchTouchEvent(MotionEvent.obtain(0L, 600L, MotionEvent.ACTION_UP, x, 10f, 0))
        assertEquals(2, longPressed)
        assertEquals(-1, selected)
        assertEquals(0, tabs.getSelectedTabPosition())
    }

    @Test
    fun capsuleSelectionHasReadableContrastInBothThemes() {
        val lightBg = ColorUtils.blendARGB(Color.parseColor("#007AFF"), Color.WHITE, 0.90f)
        val darkBg = Color.parseColor("#202A3B")
        assertTrue("light selected label contrast must be >= 4.5",
            contrast(GlassCapsuleTabBar.activeColor(false), lightBg) >= 4.5)
        assertTrue("dark selected label contrast must be >= 4.5",
            contrast(GlassCapsuleTabBar.activeColor(true), darkBg) >= 4.5)
    }

    @Test
    fun libraryAndTabsSheetUseSelfDrawnGlassCapsules() {
        val activity = createActivity()
        val w = dp(activity, 360f)
        val h = dp(activity, 780f)
        listOf(R.layout.activity_library, R.layout.dialog_tabs).forEach { res ->
            val root = LayoutInflater.from(activity).inflate(res, null)
            root.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, root.measuredWidth, root.measuredHeight)
            root.draw(Canvas())
            val fields = mutableListOf<GlassInputBar>()
            fun walk(v: View) {
                if (v is GlassInputBar) fields.add(v)
                if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
            walk(root)
            assertTrue("missing glass search field in ${activity.resources.getResourceEntryName(res)}",
                fields.isNotEmpty())
        }
    }

    @Test
    fun themeIconResourcesExistForBothModes() {
        val activity = createActivity()
        assertNotNull(ContextCompat.getDrawable(activity, R.drawable.ic_sun))
        assertNotNull(ContextCompat.getDrawable(activity, R.drawable.ic_moon))
    }

    @Test
    fun topBarAvoidsNestedGlassCapsules() {
        val activity = createActivity()
        val root = LayoutInflater.from(activity).inflate(R.layout.activity_main, null)
        val capsule = root.findViewById<GlassInputBar>(R.id.top_capsule)
        val address = root.findViewById<View>(R.id.address_pill)
        assertNotNull(capsule)
        assertNotNull(address)
        assertFalse("address field must not draw a second nested glass capsule",
            address is GlassInputBar)
        var nested = 0
        fun walk(v: View) {
            if (v !== capsule && v is GlassInputBar) nested++
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(capsule!!)
        assertEquals(0, nested)
    }

    @Test
    fun iconButtonsUseBorderlessSubtleGlass() {
        val activity = createActivity()
        val root = LayoutInflater.from(activity).inflate(R.layout.activity_main, null)
        val back = root.findViewById<GlassIconButton>(R.id.btn_back)
        val field = GlassIconButton::class.java.getDeclaredField("tone").apply { isAccessible = true }
        assertEquals(GlassTokens.TONE_SUBTLE, field.get(back))
    }

    @Test
    fun toolbarNavigationHighlightNeverOverflowsCapsule() {
        val activity = createActivity()
        val bar = GlassToolbar(activity).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 46f)
            )
        }
        bar.measure(
            View.MeasureSpec.makeMeasureSpec(dp(activity, 360f), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dp(activity, 46f), View.MeasureSpec.EXACTLY)
        )
        bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)
        val method = GlassToolbar::class.java.getDeclaredMethod("navigationRadius", Float::class.java)
            .apply { isAccessible = true }
        val capsuleHeight = bar.measuredHeight - GlassTokens.dp(activity, 8f)
        val radius = method.invoke(bar, capsuleHeight) as Float
        assertTrue("navigation highlight must stay inside the capsule", radius * 2f < capsuleHeight)
    }

    @Test
    fun glassDialogDispatchesActionsWithoutStandardChrome() {
        val activity = createActivity()
        var confirmed = false
        val dialog = GlassDialog.Builder(activity)
            .title("隐私报告")
            .message("所有统计均保存在本机")
            .negativeButton(android.R.string.cancel)
            .positiveButton(android.R.string.ok) { confirmed = true }
            .show()
        assertTrue(dialog.isShowing())
        val root = dialog.window!!.decorView as ViewGroup
        val cancel = activity.getString(android.R.string.cancel)
        val ok = activity.getString(android.R.string.ok)
        val clicked = ArrayList<View>()
        fun walk(v: View) {
            if (v is android.widget.TextView && (v.text == cancel || v.text == ok)) clicked.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        assertEquals(2, clicked.size)
        clicked.first { (it as android.widget.TextView).text == ok }.performClick()
        assertTrue(confirmed)
        assertFalse(dialog.isShowing())
    }

    @Test
    fun glassDialogCancelAlwaysDismissesEvenWhenValidationEnabled() {
        val activity = createActivity()
        var saved = false
        val dialog = GlassDialog.Builder(activity)
            .title("编辑书签")
            .customView(android.widget.EditText(activity))
            .autoDismiss(false)
            .negativeButton(android.R.string.cancel)
            .positiveButton(android.R.string.ok) { saved = true }
            .show()
        val root = dialog.window!!.decorView as ViewGroup
        val cancel = activity.getString(android.R.string.cancel)
        val ok = activity.getString(android.R.string.ok)
        val buttons = ArrayList<View>()
        fun walk(v: View) {
            if (v is android.widget.TextView && (v.text == cancel || v.text == ok)) buttons.add(v)
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        assertEquals(2, buttons.size)
        buttons.first { (it as android.widget.TextView).text == ok }.performClick()
        assertTrue("validation listener must run", saved)
        assertTrue("validation dialog stays open for retry", dialog.isShowing())
        buttons.first { (it as android.widget.TextView).text == cancel }.performClick()
        assertFalse("cancel must always dismiss", dialog.isShowing())
    }

    @Test
    fun glassDialogContentScrollsWithinScreenHeight() {
        val activity = createActivity()
        val labels = (0..8).map { "选项 $it" }.toTypedArray()
        val dialog = GlassDialog.Builder(activity)
            .title("字号")
            .items(labels, 0)
            .negativeButton(android.R.string.cancel)
            .show()
        val root = dialog.window!!.decorView as ViewGroup
        fun hasScrollView(v: View): Boolean {
            if (v is android.widget.ScrollView) return true
            if (v is ViewGroup) for (i in 0 until v.childCount) if (hasScrollView(v.getChildAt(i))) return true
            return false
        }
        assertTrue("long option lists must be scrollable", hasScrollView(root))
        dialog.dismiss()
    }

    @Test
    fun tabsSheetOffersCompleteSelfDrawnActions() {
        val activity = createActivity()
        val root = LayoutInflater.from(activity).inflate(R.layout.dialog_tabs, null)
        assertTrue("tabs sheet must be a single self-drawn glass card", root is GlassCard)
        listOf(R.id.tabs_sheet_title, R.id.tabs_search, R.id.tabs_recycler,
            R.id.btn_new_tab, R.id.btn_new_incognito_tab, R.id.btn_close_others_tabs_sheet,
            R.id.btn_close_all_tabs_sheet, R.id.btn_tabs_done).forEach { id ->
            assertNotNull("missing tabs sheet control $id", root.findViewById<View>(id))
        }
    }

    @Test
    fun prominentGlassHidesBackgroundTextInDialogs() {
        GlassPainter.drawSurface(
            Canvas(), 300f, 200f, 24f, Color.BLUE, GlassTokens.TONE_PROMINENT, true, false
        )
        val paint = GlassPainter::class.java.getDeclaredField("bodyPaint")
            .apply { isAccessible = true }.get(GlassPainter) as android.graphics.Paint
        assertTrue("dialog/glass sheet body must be nearly opaque",
            Color.alpha(paint.color) >= 0xF0)
    }

    @Test
    fun dialogScrollCapsHeightOnWatchAndPhones() {
        val activity = createActivity()
        val scroll = com.siyang.qingzhou.core.design.DialogScroll(activity)
        scroll.addView(android.widget.TextView(activity).apply {
            text = "更新说明\n".repeat(60)
        })
        scroll.measure(
            View.MeasureSpec.makeMeasureSpec(dp(activity, 240f), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(dp(activity, 1000f), View.MeasureSpec.AT_MOST)
        )
        val maxExpected = dp(activity,
            (com.siyang.qingzhou.core.design.AdaptiveWindow.metricsOf(activity).heightDp - 40f)
                .coerceAtLeast(180f))
        assertTrue("dialog content must remain bounded for small screens (${scroll.measuredHeight} > $maxExpected)",
            scroll.measuredHeight <= maxExpected)
    }

    @Test
    fun manifestPinsUpdateHostsToHttps() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val config = File("src/main/res/xml/network_security_config.xml").readText()
        assertTrue("manifest must declare the network security config",
            manifest.contains("android:networkSecurityConfig=\"@xml/network_security_config\""))
        assertTrue("update hosts must forbid cleartext", config.contains("cleartextTrafficPermitted=\"false\""))
        assertTrue("GitHub release hosts must be pinned", config.contains("github.com"))
    }

    private fun contrast(a: Int, b: Int): Double {
        val l1 = ColorUtils.calculateLuminance(a)
        val l2 = ColorUtils.calculateLuminance(b)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun createActivity(): Activity =
        Robolectric.buildActivity(Activity::class.java).setup().get().apply {
            setTheme(com.siyang.qingzhou.core.design.R.style.Theme_Qingzhou)
        }

    private fun dp(activity: Activity, value: Float): Int =
        (value * activity.resources.displayMetrics.density).toInt()
}
