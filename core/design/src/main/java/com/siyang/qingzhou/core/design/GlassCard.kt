// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.annotation.ColorInt
import kotlin.math.min

/** Self-drawn Liquid Glass card container (replaces MaterialCardView). */
class GlassCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var tone = GlassTokens.TONE_NORMAL
    private var radiusDp = 20f
    private var pressed = false

    init {
        setWillNotDraw(false)
        val density = resources.displayMetrics.density
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.GlassCard, 0, 0)
            try {
                tone = ta.getInt(R.styleable.GlassCard_gztTone, GlassTokens.TONE_NORMAL)
                radiusDp = ta.getDimension(R.styleable.GlassCard_gztRadius, radiusDp * density) / density
            } finally {
                ta.recycle()
            }
        }
        clipToPadding = false
    }

    fun setTone(value: Int) {
        tone = value
        invalidate()
    }

    fun setRadiusDp(value: Float) {
        radiusDp = value.coerceIn(0f, 48f)
        invalidate()
    }

    fun setPressedGlass(value: Boolean) {
        pressed = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = min(GlassTokens.dp(context, radiusDp), min(w, h) / 2f)
        GlassPainter.drawSurface(
            canvas, w, h, r,
            GlassTokens.resolveAccent(context), tone,
            UiUtils.isNightMode(context), pressed,
            strokePx = GlassTokens.dp(context, 1f)
        )
    }

    @ColorInt
    fun accentColor(): Int = GlassTokens.resolveAccent(context)
}
