// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.max
import kotlin.math.min

/**
 * Apple Dynamic Island-inspired in-window notification pill.
 * Rendered locally with the Liquid Glass painter so it is fully covered in both light and dark mode.
 */
object IosToast {

    private val handler = Handler(Looper.getMainLooper())
    private var active: PillView? = null

    @JvmStatic
    fun show(context: Context, @StringRes resId: Int) = show(context, context.getString(resId))

    @JvmStatic
    fun show(context: Context, text: CharSequence) {
        val activity = context as? Activity
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
            return
        }
        handler.post {
            if (activity.isFinishing || activity.isDestroyed) {
                Toast.makeText(activity.applicationContext, text, Toast.LENGTH_SHORT).show()
                return@post
            }
            val decor = activity.window.decorView as? FrameLayout
            if (decor == null) {
                Toast.makeText(activity.applicationContext, text, Toast.LENGTH_SHORT).show()
                return@post
            }
            active?.dismiss()
            var host = decor.findViewById<FrameLayout>(R.id.qz_ios_toast_host)
            if (host == null) {
                host = FrameLayout(activity).apply {
                    id = R.id.qz_ios_toast_host
                    isClickable = false
                    isFocusable = false
                }
                decor.addView(host, FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP
                ))
                // Edge-to-edge: always sit below the status bar / display cutout.
                ViewCompat.setOnApplyWindowInsetsListener(host) { view, insets ->
                    val top = insets.getInsets(
                        WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
                    ).top + UiUtils.dp(activity, 12f)
                    val group = view as? ViewGroup
                    if (group != null) {
                        for (i in 0 until group.childCount) {
                            val child = group.getChildAt(i)
                            val lp = child.layoutParams as? FrameLayout.LayoutParams ?: continue
                            if (lp.topMargin != top) {
                                lp.topMargin = top
                                child.layoutParams = lp
                            }
                        }
                    }
                    insets
                }
            }
            // Remove any pill still fading out so consecutive toasts never overlap.
            while (host.childCount > 0) {
                val stale = host.getChildAt(0)
                stale.animate().cancel()
                host.removeView(stale)
            }
            val pill = PillView(activity, text)
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL or Gravity.TOP
            ).apply { topMargin = statusBarTop(activity) + UiUtils.dp(activity, 12f) }
            host.addView(pill, lp)
            active = pill
            pill.animateIn()
            pill.scheduleDismiss()
        }
    }

    private fun statusBarTop(activity: Activity): Int {
        val decor = activity.window.decorView
        val top = ViewCompat.getRootWindowInsets(decor)
            ?.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout())
            ?.top ?: 0
        if (top > 0) return top
        val id = activity.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) activity.resources.getDimensionPixelSize(id) else 0
    }

    private class PillView(context: Context, private val text: CharSequence) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#30D158")
        }
        private val bounds = Rect()
        private var dismissing = false
        private var dismissTask: Runnable? = null

        fun scheduleDismiss() {
            dismissTask = Runnable { dismiss() }.also { postDelayed(it, 2300L) }
        }

        init {
            isClickable = false
            isFocusable = false
        }

        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            paint.textSize = GlassTokens.dp(context, 14f)
            paint.getTextBounds(text.toString(), 0, text.length, bounds)
            val padX = GlassTokens.dp(context, 20f).toInt()
            val padY = GlassTokens.dp(context, 12f).toInt()
            val dotGap = GlassTokens.dp(context, 16f).toInt()
            val maxW = (resources.displayMetrics.widthPixels * 0.86f).toInt()
            val desiredW = bounds.width() + padX * 2 + dotGap
            val w = min(maxW, max(GlassTokens.dp(context, 120f).toInt(), desiredW))
            val h = max(GlassTokens.dp(context, 42f).toInt(), bounds.height() + padY * 2)
            setMeasuredDimension(
                resolveSize(w, widthSpec),
                resolveSize(h, heightSpec)
            )
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            GlassPainter.drawSurface(
                canvas, w, h, h / 2f, GlassTokens.resolveAccent(context),
                GlassTokens.TONE_DARK, night = true, pressed = false, circular = true
            )
            val dotR = GlassTokens.dp(context, 4f)
            val dotCx = GlassTokens.dp(context, 18f) + dotR
            canvas.drawCircle(dotCx, h / 2f, dotR, dotPaint)

            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.LEFT
            val fm = paint.fontMetrics
            val y = h / 2f - (fm.ascent + fm.descent) / 2f
            val x = dotCx + dotR + GlassTokens.dp(context, 9f)
            val maxW = (w - x - GlassTokens.dp(context, 16f)).coerceAtLeast(1f)
            var value = text.toString()
            if (paint.measureText(value) > maxW) {
                while (value.isNotEmpty() && paint.measureText("$value…") > maxW) {
                    value = value.dropLast(1)
                }
                value = "$value…"
            }
            canvas.drawText(value, x, y, paint)
        }

        fun animateIn() {
            if (!MotionUtils.enabled(context)) {
                alpha = 1f
                translationY = 0f
                return
            }
            alpha = 0f
            translationY = -GlassTokens.dp(context, 12f)
            animate().alpha(1f).translationY(0f)
                .setDuration(260L).setInterpolator(DecelerateInterpolator()).start()
        }

        fun dismiss() {
            if (dismissing) return
            dismissing = true
            dismissTask?.let { removeCallbacks(it) }
            if (active === this) active = null
            if (!MotionUtils.enabled(context)) {
                (parent as? FrameLayout)?.removeView(this)
                return
            }
            animate().alpha(0f).translationY(-GlassTokens.dp(context, 8f))
                .setDuration(180L).setInterpolator(DecelerateInterpolator())
                .withEndAction { (parent as? FrameLayout)?.removeView(this) }.start()
        }
    }
}
