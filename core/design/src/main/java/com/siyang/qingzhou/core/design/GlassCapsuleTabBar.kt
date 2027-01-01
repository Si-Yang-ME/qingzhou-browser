// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Unified iOS-style bottom capsule navigation: one continuous glass pill with
 * icon + label tabs and a sliding Liquid Glass selection pill.
 */
class GlassCapsuleTabBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    data class CapsuleTab(@DrawableRes val icon: Int, val title: String)

    var onTabSelected: ((Int) -> Unit)? = null
    var onTabReselected: ((Int) -> Unit)? = null
    var onTabLongPressed: ((Int) -> Unit)? = null

    private val tabs = ArrayList<CapsuleTab>()
    private val icons = ArrayList<Drawable?>()
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = GlassTokens.dp(context, 11f)
    }
    private var selected = 0
    private var indicator = 0f
    private var pressedIndex = -1
    private var longPressFired = false
    private var downX = 0f
    private var downY = 0f
    private val longPressRunnable = Runnable {
        val index = pressedIndex
        if (index >= 0 && onTabLongPressed != null) {
            longPressFired = true
            pressedIndex = -1
            invalidate()
            onTabLongPressed?.invoke(index)
            performLongClick()
        }
    }
    private var animator: ValueAnimator? = null
    private var badgeCount = 0
    private var badgeTabIndex = 2
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = GlassTokens.dp(context, 10f)
    }
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    init {
        isClickable = true
        isFocusable = true
        setWillNotDraw(false)
    }

    fun setTabs(items: List<CapsuleTab>) {
        tabs.clear()
        icons.clear()
        items.forEach { tab ->
            tabs.add(tab)
            icons.add(ContextCompat.getDrawable(context, tab.icon)?.mutate())
        }
        selected = selected.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
        indicator = selected.toFloat()
        requestLayout()
        invalidate()
    }

    fun getSelectedTabPosition(): Int = selected

    fun setBadge(count: Int, tabIndex: Int = 2) {
        badgeCount = count.coerceAtLeast(0)
        badgeTabIndex = tabIndex
        invalidate()
    }

    fun setSelectedTabPosition(position: Int, animate: Boolean = true) {
        if (tabs.isEmpty()) return
        val target = position.coerceIn(0, tabs.size - 1)
        selected = target
        animator?.cancel()
        if (!animate || !MotionUtils.enabled(context)) {
            indicator = target.toFloat()
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(indicator, target.toFloat()).apply {
            duration = 240L
            interpolator = DecelerateInterpolator(1.3f)
            addUpdateListener { indicator = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = (max(240f, tabs.size * 76f) * context.resources.displayMetrics.density).toInt() +
            paddingLeft + paddingRight
        val desiredH = GlassTokens.dp(context, 62f).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(
            View.resolveSize(desiredW, widthMeasureSpec),
            View.resolveSize(desiredH, heightMeasureSpec)
        )
    }

    private fun indexAt(x: Float): Int {
        val usable = width - paddingLeft - paddingRight
        if (tabs.isEmpty() || usable <= 0) return -1
        val segW = usable / tabs.size.toFloat()
        return max(0, min(tabs.size - 1, ((x - paddingLeft) / segW).toInt()))
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedIndex = indexAt(event.x)
                longPressFired = false
                downX = event.x
                downY = event.y
                removeCallbacks(longPressRunnable)
                if (pressedIndex >= 0) {
                    postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val slop = ViewConfiguration.get(context).scaledTouchSlop
                if (abs(event.x - downX) > slop || abs(event.y - downY) > slop) {
                    removeCallbacks(longPressRunnable)
                }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                val index = indexAt(event.x)
                if (!longPressFired && index >= 0 && index == pressedIndex) {
                    if (index == selected) onTabReselected?.invoke(index)
                    else {
                        setSelectedTabPosition(index)
                        onTabSelected?.invoke(index)
                    }
                    performClick()
                }
                pressedIndex = -1
                longPressFired = false
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
                pressedIndex = -1
                longPressFired = false
                invalidate()
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || tabs.isEmpty()) return
        val night = UiUtils.isNightMode(context)
        val accent = GlassTokens.resolveAccent(context)
        GlassPainter.drawSurface(
            canvas, w, h, h / 2f, accent, GlassTokens.TONE_NORMAL, night, false,
            strokePx = GlassTokens.dp(context, 1f)
        )

        val segW = (w - paddingLeft - paddingRight) / tabs.size
        val left = paddingLeft.toFloat()
        val pad = max(3f, h * 0.075f)
        val iconSize = GlassTokens.dp(context, 20f)

        // Soft circular highlight around the active icon: one glass layer, no nested pill borders.
        val iconTop = (h - (iconSize + GlassTokens.dp(context, 4f) + labelPaint.fontMetrics.let {
            it.descent - it.ascent
        })) / 2f
        val haloCenterX = left + indicator * segW + segW / 2f
        val haloCenterY = iconTop + iconSize / 2f
        val haloR = iconSize * 1.02f
        haloPaint.color = if (night) Color.parseColor("#30FFFFFF")
        else ColorUtils.setAlphaComponent(accent, 0x18)
        canvas.drawCircle(haloCenterX, haloCenterY, haloR, haloPaint)
        val fm = labelPaint.fontMetrics
        val textH = fm.descent - fm.ascent
        val gap = GlassTokens.dp(context, 4f)
        val totalH = iconSize + gap + textH
        val top = (h - totalH) / 2f
        val baseline = top + iconSize + gap - fm.ascent
        val offColor = GlassTokens.resolveOnSurfaceVariant(context)
        val activeColor = activeColor(night)
        for (i in tabs.indices) {
            val near = 1f - min(1f, abs(indicator - i))
            val color = androidx.core.graphics.ColorUtils.blendARGB(offColor, activeColor, near)
            val cx = left + i * segW + segW / 2f
            icons.getOrNull(i)?.let { d ->
                d.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
                val s = iconSize.toInt()
                d.setBounds((cx - s / 2f).toInt(), top.toInt(),
                    (cx + s / 2f).toInt(), (top + iconSize).toInt())
                d.draw(canvas)
            }
            var text = tabs[i].title
            val maxW = segW - pad * 4f
            while (text.length > 1 && labelPaint.measureText(text) > maxW) text = text.dropLast(1)
            labelPaint.color = color
            labelPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(text, cx, baseline, labelPaint)
        }
        if (badgeCount > 0 && badgeTabIndex in tabs.indices) {
            val cx = badgeTabIndex * segW + segW / 2f
            val r = max(GlassTokens.dp(context, 7.5f), badgePaint.measureText("99+") / 2f + 3f)
            val bx = min(cx + iconSize * 0.46f, w - r - GlassTokens.dp(context, 6f))
            val by = max(top + r * 0.45f, r + GlassTokens.dp(context, 4f))
            badgePaint.color = Color.parseColor("#FF3B30")
            canvas.drawCircle(bx, by, r, badgePaint)
            badgePaint.color = Color.WHITE
            val label = if (badgeCount > 99) "99+" else badgeCount.toString()
            val bfm = badgePaint.fontMetrics
            canvas.drawText(label, bx, by - (bfm.ascent + bfm.descent) / 2f, badgePaint)
        }
    }

    companion object {
        /** Neutral high-contrast foreground for the selected tab in both themes. */
        @JvmStatic
        fun activeColor(night: Boolean): Int =
            if (night) Color.parseColor("#F5F7FA") else Color.parseColor("#1C1C1E")
    }
}
