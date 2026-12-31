package com.siyang.qingzhou.core.update

import android.app.Activity
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.siyang.qingzhou.core.design.UiUtils

/**
 * 1.3.2: in-app download window with live progress and cancel action.
 * Deliberately independent of the system DownloadManager notification shade.
 */
internal class UpdateProgressDialog(
    activity: Activity,
    private val version: String,
    onCancel: () -> Unit
) {

    private val percentView: TextView
    private val detailView: TextView
    private val bar: ProgressBar
    private val dialog: android.app.Dialog

    init {
        val pad = UiUtils.dp(activity, 22f)
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, UiUtils.dp(activity, 12f), pad, 0)
            gravity = Gravity.START
        }
        percentView = TextView(activity).apply {
            text = activity.getString(R.string.update_progress_percent, 0)
            textSize = 15f
        }
        detailView = TextView(activity).apply {
            text = activity.getString(R.string.update_progress_detail, version)
            textSize = 13f
            setTextColor(MaterialColors.getColor(
                this, com.google.android.material.R.attr.colorOnSurfaceVariant
            ))
        }
        bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = UiUtils.dp(activity, 14f) }
        }
        root.addView(percentView)
        root.addView(detailView)
        root.addView(bar)
        dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.update_download_title)
            .setView(root)
            .setCancelable(false)
            .setNegativeButton(R.string.action_cancel) { _, _ -> onCancel() }
            .create()
    }

    fun show() {
        if (!dialog.isShowing) dialog.show()
    }

    fun dismiss() {
        try {
            if (dialog.isShowing) dialog.dismiss()
        } catch (_: Exception) {
            // Activity may already be finishing.
        }
    }

    fun isShowing(): Boolean = dialog.isShowing

    fun update(downloaded: Long, total: Long) {
        val ratio = if (total > 0L) ((downloaded.toDouble() / total) * 100).toInt().coerceIn(0, 100) else -1
        bar.isIndeterminate = ratio < 0
        if (ratio >= 0) bar.progress = ratio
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
