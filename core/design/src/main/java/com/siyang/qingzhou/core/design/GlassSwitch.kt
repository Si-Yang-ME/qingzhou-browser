// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.annotation.ColorInt
import kotlin.math.abs
import kotlin.math.min

/** Self-drawn iOS-style Liquid Glass switch with spring thumb animation. */
class GlassSwitch @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    fun interface OnCheckedChangeListener {
        fun onCheckedChanged(buttonView: GlassSwitch, isChecked: Boolean)
    }

    private var checkedValue = false
    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var listener: OnCheckedChangeListener? = null
    private var downX = 0f
    private var dragging = false
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val specPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    var isChecked: Boolean
        get() = checkedValue
        set(value) { applyChecked(value, notify = false) }

    init {
        isClickable = true
        isFocusable = true
        setWillNotDraw(false)
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.GlassSwitch, 0, 0)
            try {
                checkedValue = ta.getBoolean(R.styleable.GlassSwitch_android_checked, false) ||
                    ta.getBoolean(R.styleable.GlassSwitch_gztChecked, false)
                progress = if (checkedValue) 1f else 0f
            } finally {
                ta.recycle()
            }
        }
    }

    fun setOnCheckedChangeListener(l: OnCheckedChangeListener?) {
        listener = l
    }

    fun setChecked(value: Boolean, notify: Boolean) = applyChecked(value, notify)

    private fun applyChecked(value: Boolean, notify: Boolean) {
        if (checkedValue == value && (animator == null || !animator!!.isRunning)) {
            progress = if (value) 1f else 0f
            invalidate()
            return
        }
        val changed = checkedValue != value
        checkedValue = value
        animateTo(if (value) 1f else 0f)
        if (changed && notify) listener?.onCheckedChanged(this, value)
    }

    fun toggle() = setChecked(!checkedValue, notify = true)

    private fun animateTo(target: Float) {
        animator?.cancel()
        if (!MotionUtils.enabled(context)) {
            progress = target
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(progress, target).apply {
            duration = 260L
            interpolator = OvershootInterpolator(1.1f)
            addUpdateListener {
                progress = (it.animatedValue as Float).coerceIn(0f, 1.1f)
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // A bare View returns 0 intrinsic size for wrap_content; some layouts then let it
        // absorb the full AT_MOST width and collapse the label beside it to zero width.
        val desiredW = GlassTokens.dp(context, 52f).toInt() + paddingLeft + paddingRight
        val desiredH = GlassTokens.dp(context, 32f).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(
            View.resolveSize(desiredW, widthMeasureSpec),
            View.resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(event.x - downX) > 6f) dragging = true
            }
            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                val shouldToggle = if (dragging) {
                    (event.x > width / 2f) != checkedValue
                } else true
                if (shouldToggle) toggle()
                else performClick()
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                dragging = false
                animateTo(if (checkedValue) 1f else 0f)
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val trackH = min(h * 0.62f, 34f)
        val trackW = min(w, trackH * 1.9f)
        val trackLeft = (w - trackW) / 2f
        val trackTop = (h - trackH) / 2f
        val r = trackH / 2f

        @ColorInt val off = if (UiUtils.isNightMode(context)) Color.parseColor("#4A4A50")
        else Color.parseColor("#D8D8DE")
        @ColorInt val on = GlassTokens.resolveAccent(context)
        val trackColor = androidx.core.graphics.ColorUtils.blendARGB(off, on, progress.coerceIn(0f, 1f))
        trackPaint.color = trackColor
        canvas.drawRoundRect(trackLeft, trackTop, trackLeft + trackW, trackTop + trackH, r, r, trackPaint)

        // Glass rim on the track
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            color = ColorUtilsWithAlpha.white(if (UiUtils.isNightMode(context)) 50 else 140)
        }
        canvas.drawRoundRect(
            trackLeft + 0.6f, trackTop + 0.6f,
            trackLeft + trackW - 0.6f, trackTop + trackH - 0.6f, r - 0.6f, r - 0.6f, rim
        )

        val thumbR = trackH * 0.43f
        val travel = trackW - trackH
        val cx = trackLeft + r + travel * progress.coerceIn(0f, 1f)
        val cy = trackTop + r
        thumbPaint.shader = RadialGradient(
            cx - thumbR * 0.3f, cy - thumbR * 0.4f, thumbR * 1.4f,
            intArrayOf(ColorUtilsWithAlpha.white(235), ColorUtilsWithAlpha.white(185)),
            floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, thumbR, thumbPaint)
        specPaint.shader = null
        specPaint.style = Paint.Style.STROKE
        specPaint.strokeWidth = 1f
        specPaint.color = ColorUtilsWithAlpha.white(160)
        canvas.drawCircle(cx, cy, thumbR - 0.5f, specPaint)
    }

    private object ColorUtilsWithAlpha {
        fun white(alpha: Int): Int = androidx.core.graphics.ColorUtils.setAlphaComponent(Color.WHITE, alpha)
    }
}
