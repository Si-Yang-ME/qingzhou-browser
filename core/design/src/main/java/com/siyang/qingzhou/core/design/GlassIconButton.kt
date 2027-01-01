// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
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

/**
 * Self-drawn Liquid Glass icon button. Replaces platform ImageButton / Material icon buttons
 * without any standard widget background or ripple.
 */
class GlassIconButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var icon: Drawable? = null
    @ColorInt private var tintColor: Int? = null
    private var tone = GlassTokens.TONE_SUBTLE
    private var circular = false
    private var badgeCount = 0
    private var pressed = false
    private var pressAmount = 0f
    private var animator: ValueAnimator? = null
    private var disabledAlpha = 0.38f

    init {
        isClickable = true
        isFocusable = true
        setWillNotDraw(false)
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.GlassIconButton, 0, 0)
            try {
                tone = ta.getInt(R.styleable.GlassIconButton_gztTone, GlassTokens.TONE_SUBTLE)
                circular = ta.getBoolean(R.styleable.GlassIconButton_gztCircular, true)
                val src = ta.getDrawable(R.styleable.GlassIconButton_android_src)
                    ?: ta.getDrawable(R.styleable.GlassIconButton_gztSrc)
                src?.let { setImageDrawable(it) }
                val tinted = when {
                    ta.hasValue(R.styleable.GlassIconButton_tint) ->
                        ta.getColor(R.styleable.GlassIconButton_tint, Color.TRANSPARENT)
                    ta.hasValue(R.styleable.GlassIconButton_android_tint) ->
                        ta.getColor(R.styleable.GlassIconButton_android_tint, Color.TRANSPARENT)
                    ta.hasValue(R.styleable.GlassIconButton_gztTint) ->
                        ta.getColor(R.styleable.GlassIconButton_gztTint, Color.TRANSPARENT)
                    else -> null
                }
                if (tinted != null && tinted != Color.TRANSPARENT) setImageTint(tinted)
            } finally {
                ta.recycle()
            }
        }
    }

    fun setImageResource(resId: Int) {
        icon = try {
            ContextCompat.getDrawable(context, resId)?.mutate()
        } catch (_: Exception) {
            null
        }
        applyTint()
        invalidate()
    }

    fun setImageDrawable(drawable: Drawable?) {
        icon = drawable?.mutate()
        applyTint()
        invalidate()
    }

    fun setImageTintList(colors: android.content.res.ColorStateList?) {
        tintColor = colors?.defaultColor
        applyTint()
        invalidate()
    }

    fun setImageTint(@ColorInt color: Int) {
        tintColor = color
        applyTint()
        invalidate()
    }

    fun setTone(value: Int) {
        tone = value
        invalidate()
    }

    /** Read-only access to the current icon drawable (for tint verification and tooling). */
    val iconDrawable: Drawable? get() = icon

    fun setCircular(value: Boolean) {
        circular = value
        invalidate()
    }

    fun setBadge(count: Int) {
        badgeCount = count.coerceAtLeast(0)
        invalidate()
    }

    private fun applyTint() {
        val d = icon ?: return
        // Default to the theme foreground so monochrome icons stay visible in dark mode.
        val c = tintColor?.takeIf { it != Color.TRANSPARENT }
            ?: GlassTokens.resolveOnSurface(context)
        d.colorFilter = PorterDuffColorFilter(c, PorterDuff.Mode.SRC_IN)
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        if (!enabled) {
            pressed = false
            animatePress(0f)
        }
        invalidate()
    }

    private var downInBounds = false
    private var longPressSent = false
    private val longPressRunnable = Runnable {
        if (downInBounds && isEnabled && performLongClick()) {
            longPressSent = true
            pressed = false
            animatePress(0f)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desired = GlassTokens.dp(context, 44f).toInt()
        setMeasuredDimension(
            View.resolveSize(desired + paddingLeft + paddingRight, widthMeasureSpec),
            View.resolveSize(desired + paddingTop + paddingBottom, heightMeasureSpec)
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downInBounds = true
                longPressSent = false
                pressed = true
                animatePress(1f)
                postDelayed(longPressRunnable, 480L)
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.x < 0 || event.y < 0 || event.x > width || event.y > height) {
                    downInBounds = false
                    pressed = false
                    animatePress(0f)
                }
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                val click = downInBounds && !longPressSent
                downInBounds = false
                pressed = false
                animatePress(0f)
                if (click) performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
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

        val scale = 1f - 0.055f * pressAmount
        val inset = min(w, h) * 0.04f
        canvas.save()
        if (scale != 1f) {
            canvas.translate(w / 2f, h / 2f)
            canvas.scale(scale, scale)
            canvas.translate(-w / 2f, -h / 2f)
        }
        canvas.translate(inset, inset)
        val toneColor = GlassTokens.resolveAccent(context)
        GlassPainter.drawSurface(
            canvas, w - inset * 2f, h - inset * 2f,
            min(w, h) * 0.32f, toneColor, tone,
            UiUtils.isNightMode(context), pressed,
            selected = false, circular = circular
        )
        canvas.restore()

        val d = icon
        if (d != null) {
            applyTint()
            val size = min(w - paddingLeft - paddingRight, h - paddingTop - paddingBottom)
                .coerceAtLeast(8f)
            val left = (w - size) / 2f
            val top = (h - size) / 2f
            d.setBounds(left.toInt(), top.toInt(), (left + size).toInt(), (top + size).toInt())
            d.alpha = (255 * (if (isEnabled) 1f else disabledAlpha)).toInt()
            d.draw(canvas)
            d.alpha = 255
        }

        if (badgeCount > 0) {
            val br = min(w, h) * 0.16f
            val cx = w - br - inset - 2f
            val cy = br + inset + 2f
            val bg = GlassTokens.resolveAccent(context)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = bg
                style = android.graphics.Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, br, p)
            val label = if (badgeCount > 9) "9+" else badgeCount.toString()
            val tp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = br * 1.15f
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val fm = tp.fontMetrics
            canvas.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, tp)
        }
    }

    /** Kept for source compatibility with code that calls setColorFilter on ImageButton. */
    @Suppress("UNUSED_PARAMETER")
    fun setColorFilter(cf: ColorFilter?) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun setColorFilter(@ColorInt color: Int, mode: PorterDuff.Mode) {
        setImageTint(color)
    }

    @Suppress("UNUSED_PARAMETER")
    fun clearColorFilter() {
        tintColor = null
        applyTint()
        invalidate()
    }

    companion object {
        @JvmStatic
        fun tintOf(context: Context, color: Int): android.content.res.ColorStateList =
            android.content.res.ColorStateList.valueOf(color)
    }
}
