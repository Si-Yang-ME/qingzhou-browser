// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.browser

import android.view.MotionEvent
import android.view.View
import android.webkit.WebView
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils

/**
 * 1.3.0: pull-to-refresh with a smoothly fading indicator instead of an abrupt toast.
 * Returns false on touch events so WebView scrolling is never hijacked.
 */
class PullToRefresh(
    private val web: WebView,
    private val indicator: View?,
    private val enabled: () -> Boolean,
    private val onRefresh: () -> Unit
) {

    private var startY = -1f
    private var armed = false
    private val threshold: Int get() = UiUtils.dp(web.context, 96f)

    init {
        web.setOnTouchListener { _, event -> handleTouch(event) }
    }

    private fun handleTouch(event: MotionEvent): Boolean {
        if (!enabled()) {
            reset()
            return false
        }
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startY = event.y
                armed = web.scrollY <= 2
            }
            MotionEvent.ACTION_MOVE -> {
                if (armed && startY >= 0f) {
                    val dy = event.y - startY
                    if (dy > threshold) {
                        reset()
                        onRefresh()
                        return true
                    }
                    if (dy > 0f) {
                        MotionUtils.updatePullIndicator(indicator, dy.toInt(), threshold)
                    } else {
                        armed = false
                        MotionUtils.updatePullIndicator(indicator, 0, threshold)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> reset()
        }
        return false
    }

    private fun reset() {
        startY = -1f
        armed = false
        MotionUtils.updatePullIndicator(indicator, 0, threshold)
    }
}
