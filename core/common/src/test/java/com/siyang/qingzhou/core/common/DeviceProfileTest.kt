// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileTest {

    @Test
    fun ordinaryPhoneUsesSingleColumn() {
        val p = DeviceProfileEngine.resolve(DeviceMetrics(393, 852, 393))
        assertEquals(DeviceClass.PHONE, p.deviceClass)
        assertEquals(LayoutMode.SINGLE_COLUMN, p.layoutMode)
        assertTrue(p.showBottomBar)
        assertFalse(p.showNavRail)
        assertTrue(p.webViewportHeightDp(DeviceMetrics(393, 852, 393)) > 400)
    }

    @Test
    fun roundWatchGetsCompactSafeChrome() {
        val m = DeviceMetrics(240, 240, 240, isRound = true, isWatch = true)
        val p = DeviceProfileEngine.resolve(m)
        assertEquals(DeviceClass.WATCH, p.deviceClass)
        assertTrue(p.horizontalPaddingDp >= 12)
        assertEquals(34, p.touchTargetDp)
        assertTrue(p.webViewportHeightDp(m) > 0)
    }

    @Test
    fun squareAndTinyDevicesNeverCollapseViewport() {
        val cases = listOf(
            DeviceMetrics(240, 240, 240),
            DeviceMetrics(320, 320, 320),
            DeviceMetrics(480, 480, 480),
            DeviceMetrics(720, 720, 720),
            DeviceMetrics(200, 360, 200),
            DeviceMetrics(120, 120, 120)
        )
        for (m in cases) {
            val p = DeviceProfileEngine.resolve(m)
            assertTrue("viewport for $m", p.webViewportHeightDp(m) > 0)
            assertTrue("padding for $m", p.horizontalPaddingDp >= 4)
            assertTrue("touch target for $m", p.touchTargetDp >= 34)
            assertTrue("radius for $m", p.cornerRadiusDp >= 10)
        }
    }

    @Test
    fun ultraShortLandscapeHidesBottomBarAndUsesRail() {
        val m = DeviceMetrics(800, 360, 360)
        val p = DeviceProfileEngine.resolve(m)
        assertEquals(DeviceClass.ULTRA_SHORT, p.deviceClass)
        assertFalse(p.showBottomBar)
        assertTrue(p.showNavRail)
        assertTrue(p.webViewportHeightDp(m) > 200)
    }

    @Test
    fun foldableCoverAndUnfoldedTabletDiffer() {
        val cover = DeviceProfileEngine.resolve(DeviceMetrics(720, 680, 600))
        assertEquals(DeviceClass.FOLDABLE_COVER, cover.deviceClass)
        assertFalse(cover.showBottomBar)
        assertTrue(cover.showNavRail)

        val unfolded = DeviceProfileEngine.resolve(DeviceMetrics(1024, 768, 768))
        assertEquals(DeviceClass.TABLET, unfolded.deviceClass)
        assertTrue(unfolded.showSidePanel)
        assertTrue(unfolded.sidePanelWidthDp > 0)
    }

    @Test
    fun ultraWideDesktopCentersContent() {
        val m = DeviceMetrics(2560, 1440, 1440)
        val p = DeviceProfileEngine.resolve(m)
        assertEquals(DeviceClass.DESKTOP_WIDE, p.deviceClass)
        assertEquals(LayoutMode.CENTERED_WIDE, p.layoutMode)
        assertTrue(p.contentMaxWidthDp > 0 && p.contentMaxWidthDp <= m.widthDp)
    }

    @Test
    fun hugeFontScaleIsClampedToKeepChromeUsable() {
        val p = DeviceProfileEngine.resolve(DeviceMetrics(360, 640, 360, fontScale = 3f))
        assertTrue(p.effectiveFontScale <= 1.35f)
        assertTrue(p.topBarHeightDp <= 70)
        assertTrue(p.bottomBarHeightDp <= 72)
    }

    @Test
    fun ultraTallDisplayKeepsProportionalChrome() {
        val m = DeviceMetrics(1080, 3200, 1080)
        val p = DeviceProfileEngine.resolve(m)
        assertEquals(DeviceClass.PHONE, p.deviceClass)
        assertTrue(p.webViewportHeightDp(m) > 2800)
    }
}
