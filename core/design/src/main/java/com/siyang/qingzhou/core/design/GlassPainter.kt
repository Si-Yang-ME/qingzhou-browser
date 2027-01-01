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
    /** Borderless, barely tinted surface for nested icon buttons and inactive pills. */
    const val TONE_SUBTLE = 4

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
        circular: Boolean = false,
        strokePx: Float = 0f
    ) {
        if (width <= 0f || height <= 0f) return
        val r = if (circular) min(width, height) / 2f else min(radius, min(width, height) / 2f)
        val bodyPath = continuousPath(width, height, r, circular)
        val boost = if (pressed) 1f else 0f
        val sel = if (selected) 1f else 0f

        val subtle = tone == GlassTokens.TONE_SUBTLE
        // Nested icon buttons are flat by default: only a faint highlight appears while pressed.
        if (subtle && !pressed) return
        val bodyBase = if (tone == GlassTokens.TONE_DARK) {
            if (night) Color.parseColor("#CC10141D") else Color.parseColor("#B32C2C2E")
        } else if (tone == GlassTokens.TONE_PROMINENT) {
            if (night) Color.parseColor("#1C2534") else Color.parseColor("#FFFFFF")
        } else if (tone == GlassTokens.TONE_TINTED || selected) {
            if (night) Color.parseColor("#2C4770") else ColorUtils.blendARGB(tint, Color.WHITE, 0.90f)
        } else if (night) {
            Color.parseColor("#202A3B")
        } else {
            Color.parseColor("#FFFFFF")
        }
        val bodyAlpha = when {
            subtle -> if (boost > 0f) (if (night) 0x2E else 0x30) else (if (night) 0x0C else 0x10)
            tone == GlassTokens.TONE_PROMINENT -> 0xFA
            tone == GlassTokens.TONE_TINTED -> 0xEC
            else -> if (night) 0xE6 else 0xEE
        }
        @ColorInt val bodyColor = ColorUtils.setAlphaComponent(bodyBase, (bodyAlpha + (boost * 20).toInt()).coerceIn(0, 255))

        bodyPaint.shader = null
        bodyPaint.color = bodyColor
        bodyPaint.style = Paint.Style.FILL
        canvas.drawPath(bodyPath, bodyPaint)

        // Soft vertical refraction: a whisper of top light, no heavy rim or dark inner bevel.
        @ColorInt val topColor = ColorUtils.setAlphaComponent(
            Color.WHITE, (if (night) 0x16 else 0x58) + (boost * 0x18 + sel * 0x0C).toInt()
        )
        @ColorInt val midColor = ColorUtils.setAlphaComponent(Color.WHITE, if (night) 0x04 else 0x0E)
        @ColorInt val bottomColor = ColorUtils.setAlphaComponent(
            if (night) Color.BLACK else tint, if (night) 0x10 else 0x0A
        )
        sheenPaint.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(topColor, midColor, bottomColor),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(bodyPath, sheenPaint)

        // Directional specular lens near the upper-left, shifting toward the touch point.
        val lensX = width * (if (pressed) 0.42f else 0.24f)
        val lensY = height * (if (pressed) 0.58f else -0.1f)
        val lensRadius = maxOf(width, height) * (0.95f + boost * 0.15f)
        @ColorInt val lensCenter = ColorUtils.setAlphaComponent(Color.WHITE, (if (night) 0x10 else 0x38) + (boost * 0x24).toInt())
        specularPaint.shader = RadialGradient(
            lensX, lensY, lensRadius,
            intArrayOf(lensCenter, Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(bodyPath, specularPaint)

        if (subtle) return

        // Fine 1px-equivalent white specular rim, matching iOS glass sheets; no dark inner ring.
        val stroke = if (strokePx > 0f) strokePx else maxOf(1.5f, min(width, height) * 0.007f)
        val rimLight = if (night) Color.WHITE else tint
        borderPaint.shader = LinearGradient(
            0f, 0f, width, height,
            intArrayOf(
                ColorUtils.setAlphaComponent(rimLight, if (night) 0x28 else 0x38),
                ColorUtils.setAlphaComponent(rimLight, if (night) 0x14 else 0x22),
                ColorUtils.setAlphaComponent(rimLight, if (night) 0x1A else 0x28)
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
    }
}
