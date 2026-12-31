// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Physical window metrics used to derive a safe, display-bug-free layout. */
data class DeviceMetrics(
    val widthDp: Int,
    val heightDp: Int,
    val smallestWidthDp: Int = min(widthDp, heightDp),
    val fontScale: Float = 1f,
    val isRound: Boolean = false,
    val isWatch: Boolean = false
) {
    val isLandscape: Boolean get() = widthDp > heightDp
    val aspectRatio: Float get() = if (heightDp <= 0) 1f else widthDp.toFloat() / heightDp
}

enum class DeviceClass {
    WATCH,
    ULTRA_COMPACT,
    SQUARE,
    ULTRA_SHORT,
    COMPACT_PHONE,
    PHONE,
    FOLDABLE_COVER,
    TABLET,
    DESKTOP_WIDE
}

enum class LayoutMode {
    SINGLE_COLUMN,
    RAIL,
    SPLIT_VIEW,
    CENTERED_WIDE
}

/**
 * Deterministic adaptation rules for phones, tablets, watches, foldables, square displays,
 * ultra-short landscape windows, ultra-tall displays, split-screen and desktop-class widths.
 * All values are in dp and are clamped so no configuration yields zero or negative chrome.
 */
data class DeviceProfile(
    val deviceClass: DeviceClass,
    val layoutMode: LayoutMode,
    val topBarHeightDp: Int,
    val addressBarHeightDp: Int,
    val bottomBarHeightDp: Int,
    val navRailWidthDp: Int,
    val sidePanelWidthDp: Int,
    val horizontalPaddingDp: Int,
    val cornerRadiusDp: Int,
    val touchTargetDp: Int,
    val contentMaxWidthDp: Int,
    val effectiveFontScale: Float,
    val showBottomBar: Boolean,
    val showNavRail: Boolean,
    val showAddressBar: Boolean,
    val showSidePanel: Boolean
) {
    val chromeHeightDp: Int
        get() = (if (showAddressBar) topBarHeightDp else 0) + (if (showBottomBar) bottomBarHeightDp else 0)

    fun webViewportHeightDp(metrics: DeviceMetrics): Int =
        max(0, metrics.heightDp - chromeHeightDp - horizontalPaddingDp * 2)
}

object DeviceProfileEngine {

    private const val MIN_TOUCH = 44
    private const val WATCH_TOUCH = 34

    fun resolve(m: DeviceMetrics): DeviceProfile {
        val w = max(120, m.widthDp)
        val h = max(120, m.heightDp)
        val sw = min(max(120, m.smallestWidthDp), min(w, h))
        val scale = m.fontScale.coerceIn(0.75f, 4f)
        val safeScale = scale.coerceIn(0.85f, 1.35f)
        val roundPad = if (m.isRound) 12 else 0
        val basePad = (when {
            sw < 280 -> 6
            sw < 400 -> 10
            sw < 600 -> 12
            else -> 16
        } + roundPad).coerceIn(4, 32)

        val deviceClass = classify(m, w, h, sw)
        val touch = if (deviceClass == DeviceClass.WATCH) WATCH_TOUCH else MIN_TOUCH
        val radius = when {
            sw < 280 -> 14
            sw < 400 -> 20
            sw < 600 -> 24
            else -> 30
        }
        val addressHeight = max(40, (40 * safeScale).roundToInt()).coerceAtMost(56)
        val topBarHeight = addressHeight + 14
        val bottomBarHeight = max(48, (54 * safeScale).roundToInt()).coerceAtMost(72)
        val railWidth = max(64, (72 * safeScale).roundToInt()).coerceAtMost(96)
        val sideWidth = when {
            w < 1100 -> 260
            w < 1500 -> 300
            else -> 340
        }
        val contentMaxWidth = if (w >= 1600) 1440 else if (w >= 1200) 1200 else 0

        return when (deviceClass) {
            DeviceClass.WATCH -> DeviceProfile(
                deviceClass = deviceClass,
                layoutMode = LayoutMode.SINGLE_COLUMN,
                topBarHeightDp = 32,
                addressBarHeightDp = 0,
                bottomBarHeightDp = 42,
                navRailWidthDp = 0,
                sidePanelWidthDp = 0,
                horizontalPaddingDp = basePad,
                cornerRadiusDp = radius,
                touchTargetDp = WATCH_TOUCH,
                contentMaxWidthDp = 0,
                effectiveFontScale = safeScale,
                showBottomBar = h >= 220,
                showNavRail = false,
                showAddressBar = false,
                showSidePanel = false
            )
            DeviceClass.ULTRA_COMPACT -> DeviceProfile(
                deviceClass = deviceClass,
                layoutMode = LayoutMode.SINGLE_COLUMN,
                topBarHeightDp = topBarHeight,
                addressBarHeightDp = addressHeight,
                bottomBarHeightDp = 44,
                navRailWidthDp = 0,
                sidePanelWidthDp = 0,
                horizontalPaddingDp = basePad,
                cornerRadiusDp = radius,
                touchTargetDp = touch,
                contentMaxWidthDp = 0,
                effectiveFontScale = safeScale,
                showBottomBar = h >= 280,
                showNavRail = false,
                showAddressBar = true,
                showSidePanel = false
            )
            DeviceClass.SQUARE -> DeviceProfile(
                deviceClass = deviceClass,
                layoutMode = if (w >= 600) LayoutMode.RAIL else LayoutMode.SINGLE_COLUMN,
                topBarHeightDp = topBarHeight,
                addressBarHeightDp = addressHeight,
                bottomBarHeightDp = bottomBarHeight,
                navRailWidthDp = railWidth,
                sidePanelWidthDp = 0,
                horizontalPaddingDp = basePad,
                cornerRadiusDp = radius,
                touchTargetDp = touch,
                contentMaxWidthDp = 0,
                effectiveFontScale = safeScale,
                showBottomBar = w < 600,
                showNavRail = w >= 600,
                showAddressBar = true,
                showSidePanel = false
            )
            DeviceClass.ULTRA_SHORT -> DeviceProfile(
                deviceClass = deviceClass,
                layoutMode = LayoutMode.RAIL,
                topBarHeightDp = topBarHeight,
                addressBarHeightDp = addressHeight,
                bottomBarHeightDp = 0,
                navRailWidthDp = railWidth,
                sidePanelWidthDp = 0,
                horizontalPaddingDp = basePad.coerceAtMost(8),
                cornerRadiusDp = radius,
                touchTargetDp = touch,
                contentMaxWidthDp = 0,
                effectiveFontScale = safeScale,
                showBottomBar = false,
                showNavRail = true,
                showAddressBar = true,
                showSidePanel = false
            )
            DeviceClass.COMPACT_PHONE, DeviceClass.PHONE -> DeviceProfile(
                deviceClass = deviceClass,
                layoutMode = LayoutMode.SINGLE_COLUMN,
                topBarHeightDp = topBarHeight,
                addressBarHeightDp = addressHeight,
                bottomBarHeightDp = bottomBarHeight,
                navRailWidthDp = 0,
                sidePanelWidthDp = 0,
                horizontalPaddingDp = basePad,
                cornerRadiusDp = radius,
                touchTargetDp = touch,
                contentMaxWidthDp = 0,
                effectiveFontScale = safeScale,
                showBottomBar = true,
                showNavRail = false,
                showAddressBar = true,
                showSidePanel = false
            )
            DeviceClass.FOLDABLE_COVER -> DeviceProfile(
                deviceClass = deviceClass,
                layoutMode = LayoutMode.RAIL,
                topBarHeightDp = topBarHeight,
                addressBarHeightDp = addressHeight,
                bottomBarHeightDp = 0,
                navRailWidthDp = railWidth,
                sidePanelWidthDp = 0,
                horizontalPaddingDp = basePad,
                cornerRadiusDp = radius,
                touchTargetDp = touch,
                contentMaxWidthDp = 0,
                effectiveFontScale = safeScale,
                showBottomBar = false,
                showNavRail = true,
                showAddressBar = true,
                showSidePanel = false
            )
            DeviceClass.TABLET -> DeviceProfile(
                deviceClass = deviceClass,
                layoutMode = if (w >= 960 && h >= 600) LayoutMode.SPLIT_VIEW else LayoutMode.RAIL,
                topBarHeightDp = topBarHeight,
                addressBarHeightDp = addressHeight,
                bottomBarHeightDp = 0,
                navRailWidthDp = railWidth,
                sidePanelWidthDp = min(sideWidth, max(180, w / 3)),
                horizontalPaddingDp = basePad,
                cornerRadiusDp = radius,
                touchTargetDp = touch,
                contentMaxWidthDp = contentMaxWidth,
                effectiveFontScale = safeScale,
                showBottomBar = false,
                showNavRail = true,
                showAddressBar = true,
                showSidePanel = w >= 960 && h >= 600
            )
            DeviceClass.DESKTOP_WIDE -> DeviceProfile(
                deviceClass = deviceClass,
                layoutMode = LayoutMode.CENTERED_WIDE,
                topBarHeightDp = topBarHeight,
                addressBarHeightDp = addressHeight,
                bottomBarHeightDp = 0,
                navRailWidthDp = railWidth,
                sidePanelWidthDp = sideWidth,
                horizontalPaddingDp = basePad,
                cornerRadiusDp = radius,
                touchTargetDp = touch,
                contentMaxWidthDp = contentMaxWidth,
                effectiveFontScale = safeScale,
                showBottomBar = false,
                showNavRail = true,
                showAddressBar = true,
                showSidePanel = true
            )
        }
    }

    private fun classify(m: DeviceMetrics, w: Int, h: Int, sw: Int): DeviceClass {
        if (m.isWatch || sw < 240) return DeviceClass.WATCH
        if (sw < 320 || min(w, h) < 300) return DeviceClass.ULTRA_COMPACT
        val ratio = if (h <= 0) 1f else w.toFloat() / h
        if (h <= 430 && w >= 600) return DeviceClass.ULTRA_SHORT
        if (w in 680..900 && h >= 500 && sw < 700) return DeviceClass.FOLDABLE_COVER
        if (ratio in 0.85f..1.18f && sw >= 340) return DeviceClass.SQUARE
        if (ratio <= 0.55f) return DeviceClass.PHONE
        if (sw >= 900 || w >= 1500) return DeviceClass.DESKTOP_WIDE
        if (sw >= 600 || (w >= 840 && h >= 600)) return DeviceClass.TABLET
        if (sw < 360 || min(w, h) < 360) return DeviceClass.COMPACT_PHONE
        return DeviceClass.PHONE
    }
}
