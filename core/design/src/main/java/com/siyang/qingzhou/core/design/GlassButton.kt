// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import kotlin.math.min

/** Self-drawn Liquid Glass pill button (replaces platform/Material Button). */
class GlassButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var label: CharSequence = ""
    private var icon: Drawable? = null
    private var textColor: ColorStateList? = null
    private var tone = GlassTokens.TONE_NORMAL
    private var pressed = false
    private var pressAmount = 0f
    private var animator: ValueAnimator? = null
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    var textSize: Float
        get() = textPaint.textSize
        set(value) {
            textPaint.textSize = value
            invalidate()
        }

    init {
        isClickable = true
        isFocusable = true
        setWillNotDraw(false)
        textPaint.textSize = GlassTokens.dp(context, 14f)
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.GlassButton, 0, 0)
            try {
                tone = ta.getInt(R.styleable.GlassButton_gztTone, GlassTokens.TONE_NORMAL)
                ta.getText(R.styleable.GlassButton_android_text)?.let { label = it }
                    ?: ta.getText(R.styleable.GlassButton_gztText)?.let { label = it }
                ta.getColorStateList(R.styleable.GlassButton_android_textColor)?.let { textColor = it }
                if (ta.hasValue(R.styleable.GlassButton_android_textSize)) {
                    textPaint.textSize = ta.getDimension(R.styleable.GlassButton_android_textSize, textPaint.textSize)
                }
                ta.getDrawable(R.styleable.GlassButton_gztSrc)?.let { icon = it.mutate() }
            } finally {
                ta.recycle()
            }
        }
    }

    fun setText(value: CharSequence?) {
        label = value ?: ""
        invalidate()
    }

    fun getText(): CharSequence = label

    fun setTextColor(colors: ColorStateList?) {
        textColor = colors
        invalidate()
    }

    fun setTextColor(@ColorInt color: Int) {
        textColor = ColorStateList.valueOf(color)
        invalidate()
    }

    fun setIconResource(resId: Int) {
        icon = try { ContextCompat.getDrawable(context, resId)?.mutate() } catch (_: Exception) { null }
        invalidate()
    }

    fun setTone(value: Int) {
        tone = value
        invalidate()
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        if (!enabled) {
            pressed = false
            pressAmount = 0f
        }
        invalidate()
    }

    private var downInBounds = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val iconW = if (icon != null) GlassTokens.dp(context, 20f) else 0f
        val gap = if (icon != null && label.isNotEmpty()) GlassTokens.dp(context, 6f) else 0f
        val textW = if (label.isEmpty()) 0f else textPaint.measureText(label.toString())
        val desiredW = (textW + iconW + gap + GlassTokens.dp(context, 32f)).toInt() +
            paddingLeft + paddingRight
        val desiredH = GlassTokens.dp(context, 44f).toInt() + paddingTop + paddingBottom
        setMeasuredDimension(
            View.resolveSize(desiredW, widthMeasureSpec),
            View.resolveSize(desiredH, heightMeasureSpec)
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downInBounds = true
                pressed = true
                animatePress(1f)
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.x < 0 || event.y < 0 || event.x > width || event.y > height) {
                    downInBounds = false
                    pressed = false
                    animatePress(0f)
                }
            }
            MotionEvent.ACTION_UP -> {
                val click = downInBounds
                downInBounds = false
                pressed = false
                animatePress(0f)
                if (click) performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                downInBounds = false
                pressed = false
                animatePress(0f)
            }
        }
        return true
    }

    private fun animatePress(target: Float) {
        animator?.cancel()
        if (!MotionUtils.enabled(context)) {
            pressAmount = target
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(pressAmount, target).apply {
            duration = 170L
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener { pressAmount = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val scale = 1f - 0.045f * pressAmount
        canvas.save()
        canvas.translate(w / 2f, h / 2f)
        canvas.scale(scale, scale)
        canvas.translate(-w / 2f, -h / 2f)

        GlassPainter.drawSurface(
            canvas, w, h, min(w, h) / 2f,
            GlassTokens.resolveAccent(context), tone,
            UiUtils.isNightMode(context), pressed,
            strokePx = GlassTokens.dp(context, 1f)
        )
        canvas.restore()

        val baseColor = textColor?.defaultColor ?: if (tone == GlassTokens.TONE_PROMINENT) {
            Color.WHITE
        } else GlassTokens.resolveOnSurface(context)
        textPaint.color = if (isEnabled) baseColor else ColorUtilsAlpha.dim(baseColor)
        val fm = textPaint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        val textW = if (label.isNotEmpty()) textPaint.measureText(label.toString()) else 0f
        val iconW = icon?.let { min(h * 0.5f, 20f) } ?: 0f
        val gap = if (icon != null && label.isNotEmpty()) GlassTokens.dp(context, 6f) else 0f
        val startX = (w - textW - iconW - gap) / 2f

        icon?.let { d ->
            val s = iconW
            val top = (h - s) / 2f
            d.setBounds(startX.toInt(), top.toInt(), (startX + s).toInt(), (top + s).toInt())
            d.colorFilter = PorterDuffColorFilter(baseColor, PorterDuff.Mode.SRC_IN)
            d.draw(canvas)
        }
        if (label.isNotEmpty()) {
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(label.toString(), startX + iconW + gap, baseline, textPaint)
        }
    }

    private object ColorUtilsAlpha {
        fun dim(@ColorInt color: Int): Int =
            androidx.core.graphics.ColorUtils.setAlphaComponent(color, 120)
    }
}
