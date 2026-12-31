// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.max

/** Self-drawn Liquid Glass progress bar with a luminous leading edge. */
class GlassProgress @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var maxValue = 100
    private var progressValue = 0
    private var shown = 0f
    private var animator: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        setWillNotDraw(false)
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.GlassProgress, 0, 0)
            try {
                maxValue = ta.getInt(R.styleable.GlassProgress_android_max, 100).coerceAtLeast(1)
                progressValue = ta.getInt(R.styleable.GlassProgress_android_progress, 0).coerceIn(0, maxValue)
                shown = progressValue.toFloat() / maxValue
            } finally {
                ta.recycle()
            }
        }
    }

    fun setMax(max: Int) {
        maxValue = max.coerceAtLeast(1)
        invalidate()
    }

    fun setProgress(value: Int) {
        progressValue = value.coerceIn(0, maxValue)
        val target = progressValue.toFloat() / maxValue
        animator?.cancel()
        if (!MotionUtils.enabled(context)) {
            shown = target
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(shown, target).apply {
            duration = 240L
            interpolator = DecelerateInterpolator(1.2f)
            addUpdateListener { shown = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    fun getProgress(): Int = progressValue

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = GlassTokens.dp(context, 120f).toInt() + paddingLeft + paddingRight
        val desiredH = GlassTokens.dp(context, 6f).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(
            View.resolveSize(desiredW, widthMeasureSpec),
            View.resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = h / 2f
        val accent = GlassTokens.resolveAccent(context)
        paint.shader = LinearGradient(
            0f, 0f, w, 0f,
            intArrayOf(
                androidx.core.graphics.ColorUtils.blendARGB(accent, Color.WHITE, 0.35f),
                accent,
                androidx.core.graphics.ColorUtils.blendARGB(accent, Color.CYAN, 0.25f)
            ),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        val filled = max(0f, w * shown.coerceIn(0f, 1f))
        if (filled > 0.5f) {
            canvas.drawRoundRect(0f, 0f, filled, h, r, r, paint)
            paint.shader = null
            paint.color = androidx.core.graphics.ColorUtils.setAlphaComponent(Color.WHITE, 210)
            val glowR = max(1.5f, h * 0.55f)
            canvas.drawCircle(max(glowR, filled - glowR), h / 2f, glowR, paint)
        }
    }
}
