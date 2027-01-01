// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.TypedValue
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import kotlin.math.min

/** Visual tokens for the locally drawn Liquid Glass surface system. */
object GlassTokens {
    const val TONE_NORMAL = 0
    const val TONE_TINTED = 1
    const val TONE_PROMINENT = 2
    const val TONE_DARK = 3

    @ColorInt
    fun resolveAccent(context: Context): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true)) {
            tv.data
        } else Color.parseColor("#0A84FF")
    }

    @ColorInt
    fun resolveOnSurface(context: Context): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(com.google.android.material.R.attr.colorOnSurface, tv, true)) {
            tv.data
        } else if (UiUtils.isNightMode(context)) Color.WHITE else Color.parseColor("#1C1C1E")
    }

    @ColorInt
    fun resolveOnSurfaceVariant(context: Context): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(com.google.android.material.R.attr.colorOnSurfaceVariant, tv, true)) {
            tv.data
        } else if (UiUtils.isNightMode(context)) Color.parseColor("#98989F") else Color.parseColor("#6C6C70")
    }

    @ColorInt
    fun resolveSurface(context: Context): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(com.google.android.material.R.attr.colorSurface, tv, true)) {
            tv.data
        } else if (UiUtils.isNightMode(context)) Color.parseColor("#1C1C1E") else Color.WHITE
    }

    fun dp(context: Context, value: Float): Float =
        value * context.resources.displayMetrics.density
}

/**
 * Draws a locally rendered Apple-style Liquid Glass material: continuous-curvature corners,
 * translucent tinted body, top refraction sheen, bottom bounce reflection, dual specular borders
 * and a moving highlight driven by press state. Works identically on every API 26+ device.
 */
object GlassPainter {

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Apple continuous-curvature corner path (two cubic segments per corner). */
    private fun continuousPath(width: Float, height: Float, radius: Float, circular: Boolean): Path {
        val p = Path()
        if (circular) {
            p.addOval(RectF(0f, 0f, width, height), Path.Direction.CW)
            return p
        }
        val r = min(radius, min(width, height) / 2f)
        if (r <= 0.5f) {
            p.addRect(0f, 0f, width, height, Path.Direction.CW)
            return p
        }
        p.moveTo(r, 0f)
        p.lineTo(width - r, 0f)
        p.cubicTo(width - .55f * r, 0f, width - .45f * r, .15f * r, width - .30f * r, .30f * r)
        p.cubicTo(width - .15f * r, .45f * r, width, .55f * r, width, r)
        p.lineTo(width, height - r)
        p.cubicTo(width, height - .55f * r, width - .15f * r, height - .45f * r,
            width - .30f * r, height - .30f * r)
        p.cubicTo(width - .45f * r, height - .15f * r, width - .55f * r, height, width - r, height)
        p.lineTo(r, height)
        p.cubicTo(.55f * r, height, .45f * r, height - .15f * r, .30f * r, height - .30f * r)
        p.cubicTo(.15f * r, height - .45f * r, 0f, height - .55f * r, 0f, height - r)
        p.lineTo(0f, r)
        p.cubicTo(0f, .55f * r, .15f * r, .45f * r, .30f * r, .30f * r)
        p.cubicTo(.45f * r, .15f * r, .55f * r, 0f, r, 0f)
        p.close()
        return p
    }

    @JvmStatic
    fun drawSurface(
        canvas: Canvas,
        width: Float,
        height: Float,
        radius: Float,
        @ColorInt tint: Int,
        tone: Int,
        night: Boolean,
        pressed: Boolean,
        selected: Boolean = false,
        circular: Boolean = false
    ) {
        if (width <= 0f || height <= 0f) return
        val r = if (circular) min(width, height) / 2f else min(radius, min(width, height) / 2f)
        val bodyPath = continuousPath(width, height, r, circular)
        val boost = if (pressed) 1f else 0f
        val sel = if (selected) 1f else 0f

        val bodyBase = if (tone == GlassTokens.TONE_DARK) {
            if (night) Color.parseColor("#CC1C1C1E") else Color.parseColor("#B32C2C2E")
        } else if (tone == GlassTokens.TONE_PROMINENT) {
            ColorUtils.blendARGB(tint, Color.WHITE, 0.10f)
        } else if (tone == GlassTokens.TONE_TINTED || selected) {
            ColorUtils.blendARGB(tint, if (night) Color.BLACK else Color.WHITE, 0.68f)
        } else {
            if (night) Color.parseColor("#D92C2C2E") else Color.parseColor("#E6F5F7FB")
        }
        val bodyAlpha = when (tone) {
            GlassTokens.TONE_PROMINENT -> 0xF2
            GlassTokens.TONE_TINTED -> 0xC8
            else -> if (night) 0xD9 else 0xDD
        }
        @ColorInt val bodyColor = ColorUtils.setAlphaComponent(bodyBase, (bodyAlpha + (boost * 12).toInt()).coerceIn(0, 255))

        bodyPaint.shader = null
        bodyPaint.color = bodyColor
        bodyPaint.style = Paint.Style.FILL
        canvas.drawPath(bodyPath, bodyPaint)

        // Vertical refraction: bright top rim fading into neutral body, subtle bounce at bottom.
        @ColorInt val topColor = ColorUtils.setAlphaComponent(
            Color.WHITE, (if (night) 0x30 else 0x8C) + (boost * 0x22 + sel * 0x14).toInt()
        )
        @ColorInt val midColor = ColorUtils.setAlphaComponent(Color.WHITE, if (night) 0x06 else 0x18)
        @ColorInt val bottomColor = ColorUtils.setAlphaComponent(
            if (night) Color.BLACK else tint,
            (if (night) 0x26 else 0x1A) + (sel * 0x14).toInt()
        )
        sheenPaint.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(topColor, midColor, bottomColor),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(bodyPath, sheenPaint)

        // Directional specular lens near the upper-left, shifting toward the touch point.
        val lensX = width * (if (pressed) 0.42f else 0.24f)
        val lensY = height * (if (pressed) 0.58f else -0.1f)
        val lensRadius = maxOf(width, height) * (0.95f + boost * 0.15f)
        @ColorInt val lensCenter = ColorUtils.setAlphaComponent(Color.WHITE, (if (night) 0x22 else 0x66) + (boost * 0x30).toInt())
        specularPaint.shader = RadialGradient(
            lensX, lensY, lensRadius,
            intArrayOf(lensCenter, Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(bodyPath, specularPaint)

        // Outer bright rim + inner dark rim give the glass its refracted thickness.
        val stroke = maxOf(1f, min(width, height) * 0.016f)
        borderPaint.shader = LinearGradient(
            0f, 0f, width, height,
            intArrayOf(
                ColorUtils.setAlphaComponent(Color.WHITE, if (night) 0x5C else 0xB8),
                ColorUtils.setAlphaComponent(Color.WHITE, if (night) 0x1E else 0x4D),
                ColorUtils.setAlphaComponent(if (night) Color.WHITE else tint, if (night) 0x40 else 0x40)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        borderPaint.style = Paint.Style.STROKE
        borderPaint.strokeWidth = stroke
        val borderPath = continuousPath(
            width - stroke, height - stroke, maxOf(0f, r - stroke / 2f), circular
        )
        canvas.save()
        canvas.translate(stroke / 2f, stroke / 2f)
        canvas.drawPath(borderPath, borderPaint)
        canvas.restore()

        innerPaint.shader = null
        innerPaint.style = Paint.Style.STROKE
        innerPaint.color = ColorUtils.setAlphaComponent(Color.BLACK, if (night) 0x3C else 0x0C)
        innerPaint.strokeWidth = maxOf(0.75f, stroke * 0.6f)
        val inset = stroke * 1.6f
        if (width > inset * 2f && height > inset * 2f) {
            val innerPath = continuousPath(
                width - inset * 2f, height - inset * 2f, maxOf(0f, r - inset), circular
            )
            canvas.save()
            canvas.translate(inset, inset)
            canvas.drawPath(innerPath, innerPaint)
            canvas.restore()
        }
    }
}
