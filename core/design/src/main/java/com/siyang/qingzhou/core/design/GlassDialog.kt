// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.design

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.StringRes

/**
 * Self-drawn iOS-style alert sheet: one soft glass card, fine hairline dividers,
 * clear title/message hierarchy and balanced action buttons. No standard dialog chrome.
 */
class GlassDialog private constructor(
    private val activity: Activity,
    private val titleText: CharSequence?,
    private val messageText: CharSequence?,
    private val items: List<CharSequence>?,
    private val checkedIndex: Int,
    private val positiveLabel: CharSequence?,
    private val positiveListener: ((GlassDialog) -> Unit)?,
    private val negativeLabel: CharSequence?,
    private val negativeListener: ((GlassDialog) -> Unit)?,
    private val neutralLabel: CharSequence?,
    private val neutralListener: ((GlassDialog) -> Unit)?,
    private val itemListener: ((GlassDialog, Int) -> Unit)?,
    private val customView: View?,
    private val autoDismiss: Boolean,
    private val cancelable: Boolean
) {
    private val dialog: android.app.Dialog

    init {
        val pad = UiUtils.dp(activity, 20f)
        val card = GlassCard(activity).apply {
            setTone(GlassTokens.TONE_PROMINENT)
            setRadiusDp(24f)
        }
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, UiUtils.dp(activity, 22f), pad, UiUtils.dp(activity, 10f))
        }
        val onSurface = GlassTokens.resolveOnSurface(activity)
        val onVariant = GlassTokens.resolveOnSurfaceVariant(activity)
        val accent = GlassTokens.resolveAccent(activity)
        val divider = ColorUtilsAlpha.separator(activity)

        if (!titleText.isNullOrEmpty()) {
            root.addView(TextView(activity).apply {
                text = titleText
                textSize = 19f
                setTextColor(onSurface)
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER_HORIZONTAL
            })
        }
        if (!messageText.isNullOrEmpty()) {
            root.addView(TextView(activity).apply {
                text = messageText
                textSize = 14f
                setTextColor(onVariant)
                setLineSpacing(UiUtils.dp(activity, 3f).toFloat(), 1f)
                setPadding(0, UiUtils.dp(activity, 12f), 0, 0)
                gravity = if (titleText.isNullOrEmpty()) Gravity.CENTER_HORIZONTAL else Gravity.START
            })
        }
        if (!items.isNullOrEmpty()) {
            val list = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, UiUtils.dp(activity, 12f), 0, 0)
            }
            items.forEachIndexed { index, label ->
                val row = TextView(activity).apply {
                    text = label
                    textSize = 15f
                    setTextColor(if (index == checkedIndex) accent else onSurface)
                    setTypeface(null, if (index == checkedIndex) Typeface.BOLD else Typeface.NORMAL)
                    setPadding(UiUtils.dp(activity, 12f), UiUtils.dp(activity, 11f),
                        UiUtils.dp(activity, 12f), UiUtils.dp(activity, 11f))
                    setOnClickListener {
                        itemListener?.invoke(this@GlassDialog, index)
                        dismiss()
                    }
                }
                list.addView(row, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ))
            }
            root.addView(list)
        }

        val buttons = ArrayList<Pair<CharSequence?, ((GlassDialog) -> Unit)?>>()
        if (!neutralLabel.isNullOrEmpty()) buttons += neutralLabel to neutralListener
        if (!negativeLabel.isNullOrEmpty()) buttons += negativeLabel to negativeListener
        if (!positiveLabel.isNullOrEmpty()) buttons += positiveLabel to positiveListener
        val stacked = buttons.size >= 3
        customView?.let {
            root.addView(it, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = UiUtils.dp(activity, 14f) })
        }

        val actions = LinearLayout(activity).apply {
            orientation = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            setPadding(0, UiUtils.dp(activity, 18f), 0, 0)
        }
        buttons.forEachIndexed { index, (label, listener) ->
            if (index > 0) {
                actions.addView(View(activity).apply {
                    setBackgroundColor(divider)
                    layoutParams = if (stacked) LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, UiUtils.dp(activity, 1f).toInt()
                    ) else LinearLayout.LayoutParams(
                        UiUtils.dp(activity, 1f).toInt(), LinearLayout.LayoutParams.MATCH_PARENT
                    )
                })
            }
            val primary = index == buttons.lastIndex && label == positiveLabel && !positiveLabel.isNullOrEmpty()
            actions.addView(TextView(activity).apply {
                text = label
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(if (primary) accent else onVariant)
                setTypeface(null, if (primary) Typeface.BOLD else Typeface.NORMAL)
                setPadding(UiUtils.dp(activity, 8f), UiUtils.dp(activity, 12f),
                    UiUtils.dp(activity, 8f), UiUtils.dp(activity, 6f))
                setOnClickListener {
                    listener?.invoke(this@GlassDialog)
                    // Cancel/close buttons and standard alerts always dismiss; validation dialogs
                    // with autoDismiss(false) let their listener decide when to close.
                    if (autoDismiss || listener == null) dismiss()
                }
            }, if (stacked) LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ) else LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        if (buttons.isNotEmpty()) root.addView(actions)

        val maxHeight = UiUtils.dp(activity, (AdaptiveWindow.metricsOf(activity).heightDp - 40f)
            .coerceAtLeast(180f))
        val scroll = MaxHeightScrollView(activity, maxHeight).apply {
            addView(root, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        card.addView(scroll, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
        ))
        dialog = android.app.Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar).apply {
            setContentView(card)
            setCancelable(cancelable)
            setOnCancelListener { if (cancelable) dismiss() }
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0.32f)
                val maxW = UiUtils.dp(activity, AdaptiveWindow.metricsOf(activity).widthDp - 32f)
                    .coerceAtLeast(UiUtils.dp(activity, 220f))
                setLayout(UiUtils.dp(activity, 340f).coerceAtMost(maxW),
                    LinearLayout.LayoutParams.WRAP_CONTENT)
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

    val window: android.view.Window? get() = dialog.window

    class Builder(private val activity: Activity) {
        private var titleText: CharSequence? = null
        private var messageText: CharSequence? = null
        private var items: List<CharSequence>? = null
        private var checkedIndex = -1
        private var positiveLabel: CharSequence? = null
        private var positiveListener: ((GlassDialog) -> Unit)? = null
        private var negativeLabel: CharSequence? = null
        private var negativeListener: ((GlassDialog) -> Unit)? = null
        private var neutralLabel: CharSequence? = null
        private var neutralListener: ((GlassDialog) -> Unit)? = null
        private var itemListener: ((GlassDialog, Int) -> Unit)? = null
        private var customView: View? = null
        private var autoDismiss = true
        private var cancelable = true

        fun title(@StringRes resId: Int) = apply { titleText = activity.getString(resId) }
        fun title(value: CharSequence?) = apply { titleText = value }
        fun message(@StringRes resId: Int) = apply { messageText = activity.getString(resId) }
        fun message(value: CharSequence?) = apply { messageText = value }
        fun items(values: Array<out CharSequence>, checked: Int) = apply {
            items = values.toList()
            checkedIndex = checked
        }
        fun positiveButton(@StringRes resId: Int, l: ((GlassDialog) -> Unit)? = null) = apply {
            positiveLabel = activity.getString(resId)
            positiveListener = l
        }
        fun negativeButton(@StringRes resId: Int, l: ((GlassDialog) -> Unit)? = null) = apply {
            negativeLabel = activity.getString(resId)
            negativeListener = l
        }
        fun neutralButton(@StringRes resId: Int, l: ((GlassDialog) -> Unit)? = null) = apply {
            neutralLabel = activity.getString(resId)
            neutralListener = l
        }
        fun onItemSelected(l: (GlassDialog, Int) -> Unit) = apply { itemListener = l }
        fun customView(view: View) = apply { customView = view }
        fun autoDismiss(value: Boolean) = apply { autoDismiss = value }
        fun cancelable(value: Boolean) = apply { cancelable = value }

        fun show(): GlassDialog = GlassDialog(
            activity, titleText, messageText, items, checkedIndex,
            positiveLabel, positiveListener, negativeLabel, negativeListener,
            neutralLabel, neutralListener, itemListener, customView, autoDismiss, cancelable
        ).also { it.show() }
    }

    private class MaxHeightScrollView(context: Context, private val maxHeight: Int) : ScrollView(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val capped = MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST)
            super.onMeasure(widthMeasureSpec, capped)
        }
    }

    private object ColorUtilsAlpha {
        fun separator(activity: Activity): Int = if (UiUtils.isNightMode(activity)) {
            Color.parseColor("#1AFFFFFF")
        } else {
            Color.parseColor("#14000000")
        }
    }
}
