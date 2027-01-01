// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.DialogScroll
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassCard
import com.siyang.qingzhou.core.design.GlassProgress
import com.siyang.qingzhou.core.design.GlassTokens
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils

/**
 * 1.3.6: Liquid Glass in-app download window with live progress and cancel action.
 * Self-drawn so it matches the browser UI on every device and API level.
 */
internal class UpdateProgressDialog(
    activity: Activity,
    private val version: String,
    onCancel: () -> Unit
) {

    private val percentView: TextView
    private val detailView: TextView
    private val bar: GlassProgress
    private val dialog: android.app.Dialog

    init {
        val pad = UiUtils.dp(activity, 20f)
        val card = GlassCard(activity).apply {
            setTone(GlassTokens.TONE_PROMINENT)
            setRadiusDp(26f)
        }
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, UiUtils.dp(activity, 20f), pad, UiUtils.dp(activity, 18f))
            gravity = Gravity.START
        }
        val title = TextView(activity).apply {
            text = activity.getString(R.string.update_download_title)
            textSize = 19f
            setTextColor(GlassTokens.resolveOnSurface(activity))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        percentView = TextView(activity).apply {
            text = activity.getString(R.string.update_progress_percent, 0)
            textSize = 15f
            setTextColor(GlassTokens.resolveOnSurface(activity))
            setPadding(0, UiUtils.dp(activity, 10f), 0, 0)
        }
        detailView = TextView(activity).apply {
            text = activity.getString(R.string.update_progress_detail, version)
            textSize = 13f
            setTextColor(GlassTokens.resolveOnSurfaceVariant(activity))
            setPadding(0, UiUtils.dp(activity, 4f), 0, 0)
        }
        bar = GlassProgress(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, UiUtils.dp(activity, 4f)
            ).apply { topMargin = UiUtils.dp(activity, 14f) }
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
        root.addView(percentView)
        root.addView(detailView)
        root.addView(bar)
        root.addView(cancel)
        card.addView(
            DialogScroll(activity).apply {
                addView(root, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ))
            },
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        dialog = android.app.Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar).apply {
            setContentView(card)
            setCancelable(false)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0.45f)
                val maxW = UiUtils.dp(activity, AdaptiveWindow.metricsOf(activity).widthDp - 32f)
                    .coerceAtLeast(UiUtils.dp(activity, 200f))
                setLayout(
                    UiUtils.dp(activity, 340f).coerceAtMost(maxW),
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                attributes = attributes.apply {
                    gravity = Gravity.CENTER
                }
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

    /** Shown immediately on click, before any network or local integrity work starts. */
    fun setPreparing() {
        val ctx = dialog.context
        percentView.text = ctx.getString(R.string.update_preparing)
        detailView.text = ctx.getString(R.string.update_progress_detail, version)
        bar.setProgress(0)
    }

    fun update(downloaded: Long, total: Long) {
        val ratio = if (total > 0L) ((downloaded.toDouble() / total) * 100).toInt().coerceIn(0, 100) else -1
        if (ratio >= 0) bar.setProgress(ratio)
        val ctx = dialog.context
        percentView.text = if (ratio >= 0) {
            ctx.getString(R.string.update_progress_percent, ratio)
        } else {
            ctx.getString(R.string.update_progress_known, UiUtils.formatBytes(downloaded))
        }
        detailView.text = if (total > 0L) {
            ctx.getString(
                R.string.update_progress_size, version,
                UiUtils.formatBytes(downloaded), UiUtils.formatBytes(total)
            )
        } else {
            ctx.getString(R.string.update_progress_detail, version)
        }
    }
}
