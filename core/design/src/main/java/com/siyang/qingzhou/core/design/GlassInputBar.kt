// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.widget.LinearLayout
import kotlin.math.min

/** Self-drawn Liquid Glass field container for address and search inputs. */
class GlassInputBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private var tone = GlassTokens.TONE_NORMAL
    private var active = false

    init {
        setWillNotDraw(false)
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.GlassInputBar, 0, 0)
            try {
                tone = ta.getInt(R.styleable.GlassInputBar_gztTone, GlassTokens.TONE_NORMAL)
            } finally {
                ta.recycle()
            }
        }
    }

    fun setActive(value: Boolean) {
        active = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        GlassPainter.drawSurface(
            canvas, w, h, min(w, h) * 0.45f,
            GlassTokens.resolveAccent(context), if (active) GlassTokens.TONE_TINTED else tone,
            UiUtils.isNightMode(context), false, selected = active,
            strokePx = GlassTokens.dp(context, 1f)
        )
    }
}
