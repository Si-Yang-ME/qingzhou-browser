// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import kotlin.math.min

/** Self-drawn Liquid Glass top bar with a self-drawn glass navigation button. */
class GlassToolbar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = GlassTokens.dp(context, 18f)
        isFakeBoldText = true
    }
    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = GlassTokens.dp(context, 12f)
    }
    private var title: CharSequence = ""
    private var subtitle: CharSequence = ""
    private var navIcon: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_back)?.mutate()
    private var navListener: OnClickListener? = null
    private var navPressed = false
    private val navButton = View(context)
    private var navSize = 0

    init {
        setWillNotDraw(false)
        attrs?.let { a ->
            val ta = context.obtainStyledAttributes(a, R.styleable.GlassToolbar, 0, 0)
            try {
                title = ta.getText(R.styleable.GlassToolbar_android_title)
                    ?: ta.getText(R.styleable.GlassToolbar_title)
                    ?: ta.getText(R.styleable.GlassToolbar_gztTitle) ?: ""
                ta.getText(R.styleable.GlassToolbar_gztSubtitle)?.let { subtitle = it }
                ta.getDrawable(R.styleable.GlassToolbar_gztNavIcon)?.let { navIcon = it.mutate() }
            } finally {
                ta.recycle()
            }
        }
        navButton.isClickable = true
        navButton.isFocusable = true
        navButton.setOnClickListener {
            navListener?.onClick(it)
            performClick()
        }
        navButton.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> navPressed = true
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> navPressed = false
            }
            invalidate()
            false
        }
        addView(navButton, LayoutParams(GlassTokens.dp(context, 40f).toInt(), GlassTokens.dp(context, 40f).toInt()).apply {
            gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
            marginStart = GlassTokens.dp(context, 8f).toInt()
        })
    }

    fun setTitle(value: CharSequence?) {
        title = value ?: ""
        invalidate()
    }

    fun setSubtitle(value: CharSequence?) {
        subtitle = value ?: ""
        invalidate()
    }

    fun setNavigationIcon(@DrawableRes resId: Int) {
        navIcon = try { ContextCompat.getDrawable(context, resId)?.mutate() } catch (_: Exception) { null }
        invalidate()
    }

    fun setNavigationIcon(drawable: Drawable?) {
        navIcon = drawable?.mutate()
        invalidate()
    }

    fun setNavigationOnClickListener(l: OnClickListener?) {
        navListener = l
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        navSize = min(measuredHeight, GlassTokens.dp(context, 40f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val insetX = GlassTokens.dp(context, 4f)
        val insetY = GlassTokens.dp(context, 4f)
        val bw = w - insetX * 2f
        val bh = h - insetY * 2f
        if (bw <= 0f || bh <= 0f) return
        // 1.4.0: floating continuous-curvature capsule matches the browser shell.
        GlassPainter.drawSurface(
            canvas, bw, bh, bh / 2f,
            GlassTokens.resolveAccent(context), GlassTokens.TONE_NORMAL,
            UiUtils.isNightMode(context), false,
            strokePx = GlassTokens.dp(context, 1f)
        )
        canvas.save()
        canvas.translate(insetX, insetY)

        val navCx = navButton.left + navButton.width / 2f - insetX
        val navCy = navButton.top + navButton.height / 2f - insetY
        // Keep the touch target inside the capsule and draw only a subtle press highlight.
        val navR = navigationRadius(bh)
        canvas.save()
        canvas.translate(navCx - navR, navCy - navR)
        GlassPainter.drawSurface(
            canvas, navR * 2f, navR * 2f, navR,
            GlassTokens.resolveAccent(context), GlassTokens.TONE_SUBTLE,
            UiUtils.isNightMode(context), navPressed, circular = true
        )
        canvas.restore()

        navIcon?.let { d ->
            val s = min(navR * 1.05f, GlassTokens.dp(context, 22f))
            d.colorFilter = PorterDuffColorFilter(GlassTokens.resolveOnSurface(context), PorterDuff.Mode.SRC_IN)
            d.setBounds((navCx - s / 2f).toInt(), (navCy - s / 2f).toInt(),
                (navCx + s / 2f).toInt(), (navCy + s / 2f).toInt())
            d.draw(canvas)
        }

        val leftBound = navButton.right + GlassTokens.dp(context, 10f) - insetX
        val rightBound = bw - GlassTokens.dp(context, 12f)
        titlePaint.color = GlassTokens.resolveOnSurface(context)
        subtitlePaint.color = GlassTokens.resolveOnSurfaceVariant(context)
        if (subtitle.isEmpty()) {
            val fm = titlePaint.fontMetrics
            val y = bh / 2f - (fm.ascent + fm.descent) / 2f
            canvas.drawText(title.toString(), leftBound, y, titlePaint,
                maxWidth = (rightBound - leftBound).coerceAtLeast(1f))
        } else {
            val tfm = titlePaint.fontMetrics
            val sfm = subtitlePaint.fontMetrics
            val total = (tfm.descent - tfm.ascent) + (sfm.descent - sfm.ascent)
            canvas.drawText(title.toString(), leftBound, bh / 2f - total / 2f - tfm.ascent,
                titlePaint, maxWidth = (rightBound - leftBound).coerceAtLeast(1f))
            canvas.drawText(subtitle.toString(), leftBound, bh / 2f + total / 2f - sfm.ascent,
                subtitlePaint, maxWidth = (rightBound - leftBound).coerceAtLeast(1f))
        }
        canvas.restore()
    }

    /** Navigation highlight never exceeds the capsule's inner height. */
    private fun navigationRadius(capsuleHeight: Float): Float =
        minOf(minOf(navButton.width, navButton.height).toFloat(), capsuleHeight - GlassTokens.dp(context, 6f)) / 2f

    private fun Canvas.drawText(
        text: String, x: Float, y: Float, paint: Paint, maxWidth: Float
    ) {
        if (text.isEmpty()) return
        var value = text
        if (paint.measureText(value) > maxWidth) {
            while (value.isNotEmpty() && paint.measureText("$value…") > maxWidth) {
                value = value.dropLast(1)
            }
            value = "$value…"
        }
        drawText(value, x, y, paint)
    }
}
