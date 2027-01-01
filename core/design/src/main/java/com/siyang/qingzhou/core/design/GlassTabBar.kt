// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.annotation.StringRes
import kotlin.math.max
import kotlin.math.min

/** Self-drawn iOS segmented control with a sliding Liquid Glass selection pill. */
class GlassTabBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    fun interface OnTabSelectedListener {
        fun onTabSelected(position: Int)
        fun onTabReselected(position: Int) = Unit
    }

    private val tabs = ArrayList<CharSequence>()
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = GlassTokens.dp(context, 13f)
    }
    private var selected = 0
    private var indicator = 0f
    private var animator: ValueAnimator? = null
    private var listener: OnTabSelectedListener? = null

    init {
        isClickable = true
        isFocusable = true
        setWillNotDraw(false)
    }

    fun addTab(@StringRes resId: Int) = addTab(context.getString(resId))

    fun addTab(title: CharSequence) {
        tabs.add(title)
        requestLayout()
        invalidate()
    }

    fun getTabCount(): Int = tabs.size

    fun setOnTabSelectedListener(l: OnTabSelectedListener?) {
        listener = l
    }

    fun getSelectedTabPosition(): Int = selected

    fun setSelectedTabPosition(position: Int, notify: Boolean = false) {
        if (tabs.isEmpty()) return
        val target = position.coerceIn(0, tabs.size - 1)
        val changed = target != selected
        selected = target
        animateIndicator(target.toFloat())
        if (changed && notify) listener?.onTabSelected(target)
    }

    private fun animateIndicator(target: Float) {
        animator?.cancel()
        if (!MotionUtils.enabled(context)) {
            indicator = target
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(indicator, target).apply {
            duration = 240L
            interpolator = DecelerateInterpolator(1.3f)
            addUpdateListener { indicator = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = (max(120f, tabs.size * 72f) * context.resources.displayMetrics.density).toInt() +
            paddingLeft + paddingRight
        val desiredH = GlassTokens.dp(context, 40f).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(
            View.resolveSize(desiredW, widthMeasureSpec),
            View.resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP && tabs.isNotEmpty()) {
            val segment = max(0, min(tabs.size - 1, (event.x / (width / tabs.size.toFloat())).toInt()))
            if (segment == selected) listener?.onTabReselected(segment)
            else setSelectedTabPosition(segment, notify = true)
            performClick()
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f || tabs.isEmpty()) return
        val accent = GlassTokens.resolveAccent(context)
        GlassPainter.drawSurface(
            canvas, w, h, min(w, h) / 2f, accent, GlassTokens.TONE_NORMAL,
            UiUtils.isNightMode(context), false
        )

        val segW = w / tabs.size
        val pad = max(2f, h * 0.07f)
        val sx = indicator * segW + pad
        val sw = segW - pad * 2f
        canvas.save()
        canvas.translate(sx, pad)
        GlassPainter.drawSurface(
            canvas, sw, h - pad * 2f, (h - pad * 2f) / 2f,
            accent, GlassTokens.TONE_TINTED,
            UiUtils.isNightMode(context), false, selected = true
        )
        canvas.restore()

        val fm = labelPaint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        val offColor = GlassTokens.resolveOnSurfaceVariant(context)
        for (i in tabs.indices) {
            var text = tabs[i].toString()
            val maxW = segW - pad * 4f
            while (text.length > 1 && labelPaint.measureText(text) > maxW) text = text.dropLast(1)
            val near = 1f - min(1f, kotlin.math.abs(indicator - i))
            val activeColor = if (UiUtils.isNightMode(context))
                Color.parseColor("#64B5FF") else Color.parseColor("#0055CC")
            labelPaint.color = androidx.core.graphics.ColorUtils.blendARGB(
                offColor, activeColor, near
            )
            labelPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(text, i * segW + segW / 2f, baseline, labelPaint)
        }
    }
}
