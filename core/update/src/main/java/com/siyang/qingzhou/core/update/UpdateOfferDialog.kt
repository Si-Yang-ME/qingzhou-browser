// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.DialogScroll
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassCard
import com.siyang.qingzhou.core.design.GlassTokens
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils

/** Self-drawn Liquid Glass update offer, keeping long SHA-256 digests readable on narrow screens. */
internal class UpdateOfferDialog(
    activity: Activity,
    title: String,
    message: String,
    digest: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    private val dialog: android.app.Dialog

    init {
        val pad = UiUtils.dp(activity, 20f)
        val card = GlassCard(activity).apply {
            setTone(GlassTokens.TONE_PROMINENT)
            setRadiusDp(26f)
        }
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, UiUtils.dp(activity, 20f), pad, UiUtils.dp(activity, 16f))
            gravity = Gravity.START
        }
        val titleView = TextView(activity).apply {
            text = title
            textSize = 19f
            setTextColor(GlassTokens.resolveOnSurface(activity))
            setTypeface(null, Typeface.BOLD)
        }
        val messageView = TextView(activity).apply {
            text = message
            textSize = 13f
            setLineSpacing(2f, 1.15f)
            maxLines = 10
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(GlassTokens.resolveOnSurfaceVariant(activity))
            setPadding(0, UiUtils.dp(activity, 10f), 0, 0)
        }
        root.addView(titleView)
        root.addView(messageView)
        if (digest.isNotEmpty()) {
            val digestView = TextView(activity).apply {
                text = activity.getString(R.string.update_sha256_label, UpdatePolicy.wrapDigest(digest))
                textSize = 11f
                typeface = Typeface.MONOSPACE
                setLineSpacing(1f, 1.2f)
                setTextColor(GlassTokens.resolveOnSurfaceVariant(activity))
                setPadding(0, UiUtils.dp(activity, 10f), 0, 0)
                setTextIsSelectable(true)
            }
            root.addView(digestView)
        }

        val actions = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }
        val cancel = GlassButton(activity).apply {
            setText(activity.getString(R.string.action_cancel))
            setTone(GlassTokens.TONE_NORMAL)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, UiUtils.dp(activity, 44f), 1f)
                .apply { marginEnd = UiUtils.dp(activity, 8f) }
            setOnClickListener { dismiss() }
        }
        val action = GlassButton(activity).apply {
            setText(actionLabel)
            setTone(GlassTokens.TONE_PROMINENT)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, UiUtils.dp(activity, 44f), 1f)
            setOnClickListener {
                dismiss()
                onAction()
            }
        }
        actions.addView(cancel)
        actions.addView(action)
        root.addView(actions, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = UiUtils.dp(activity, 12f) })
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
            setCancelable(true)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0.42f)
                val maxW = UiUtils.dp(activity, AdaptiveWindow.metricsOf(activity).widthDp - 32f)
                    .coerceAtLeast(UiUtils.dp(activity, 220f))
                setLayout(
                    UiUtils.dp(activity, 360f).coerceAtMost(maxW),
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
