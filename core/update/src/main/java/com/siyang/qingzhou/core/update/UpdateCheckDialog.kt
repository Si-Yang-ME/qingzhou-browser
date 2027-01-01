// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassCard
import com.siyang.qingzhou.core.design.GlassProgress
import com.siyang.qingzhou.core.design.GlassTokens
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils

/** Instant feedback window shown the moment the user taps "Check for updates". */
internal class UpdateCheckDialog(
    activity: Activity,
    onCancel: () -> Unit
) {
    private val dialog: android.app.Dialog

    init {
        val pad = UiUtils.dp(activity, 20f)
        val card = GlassCard(activity).apply {
            setTone(GlassTokens.TONE_NORMAL)
            setRadiusDp(26f)
        }
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, UiUtils.dp(activity, 20f), pad, UiUtils.dp(activity, 18f))
            gravity = Gravity.START
        }
        val title = TextView(activity).apply {
            text = activity.getString(R.string.update_checking_title)
            textSize = 19f
            setTextColor(GlassTokens.resolveOnSurface(activity))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val detail = TextView(activity).apply {
            text = activity.getString(R.string.update_checking_detail)
            textSize = 13f
            setTextColor(GlassTokens.resolveOnSurfaceVariant(activity))
            setPadding(0, UiUtils.dp(activity, 8f), 0, 0)
        }
        val bar = GlassProgress(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, UiUtils.dp(activity, 4f)
            ).apply { topMargin = UiUtils.dp(activity, 14f) }
            setProgress(0)
        }
        val cancel = GlassButton(activity).apply {
            setText(activity.getString(R.string.action_cancel))
            setTone(GlassTokens.TONE_NORMAL)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, UiUtils.dp(activity, 44f)
            ).apply { topMargin = UiUtils.dp(activity, 16f) }
            setOnClickListener {
                dismiss()
                onCancel()
            }
        }
        root.addView(title)
        root.addView(detail)
        root.addView(bar)
        root.addView(cancel)
        card.addView(root)

        dialog = android.app.Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar).apply {
            setContentView(card)
            setCancelable(false)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0.35f)
                val maxW = UiUtils.dp(activity, AdaptiveWindow.metricsOf(activity).widthDp - 32f)
                    .coerceAtLeast(UiUtils.dp(activity, 200f))
                setLayout(
                    UiUtils.dp(activity, 320f).coerceAtMost(maxW),
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                attributes = attributes.apply { gravity = Gravity.CENTER }
            }
        }
    }

    fun show() {
        if (!dialog.isShowing) {
            dialog.show()
            dialog.window?.decorView?.let { MotionUtils.fadeIn(it) }
        }
    }

    fun dismiss() {
        try {
            if (dialog.isShowing) dialog.dismiss()
        } catch (_: Exception) {
            // Activity may already be finishing.
        }
    }

    fun isShowing(): Boolean = dialog.isShowing
}
