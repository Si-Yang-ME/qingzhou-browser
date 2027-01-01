// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.app.Activity
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.design.IosToast

/**
 * Shared update check presentation: shows an instant glass feedback window on manual checks,
 * then replaces it with a self-drawn Liquid Glass update offer or a Dynamic Island toast.
 */
object UpdateUi {

    @JvmStatic
    @JvmOverloads
    fun checkForUpdates(
        activity: Activity,
        prefs: Prefs,
        manual: Boolean,
        onResult: ((UpdateInfo?) -> Unit)? = null
    ) {
        if (!manual && !prefs.autoCheckUpdates()) return
        val checkDialog = if (manual) {
            UpdateCheckDialog(activity) { UpdateChecker.cancelPendingChecks() }.also { it.show() }
        } else null
        UpdateChecker.checkAsync({ info, networkError ->
            checkDialog?.dismiss()
            if (activity.isFinishing || activity.isDestroyed) return@checkAsync
            prefs.setLastUpdateCheckAt(System.currentTimeMillis())
            if (onResult != null) {
                onResult(info)
                return@checkAsync
            }
            if (info != null) showUpdateDialog(activity, info, prefs)
            else if (manual) {
                IosToast.show(activity, if (networkError) R.string.update_check_failed else R.string.update_no_update)
            }
        })
    }

    @JvmStatic
    fun showUpdateDialog(activity: Activity, info: UpdateInfo, prefs: Prefs) {
        val notes = info.notes.trim().let { if (it.length > 600) it.substring(0, 600) + "…" else it }
            .ifEmpty { info.title.ifEmpty { info.version } }
        val digest = UpdatePolicy.normalizeSha256(info.sha256)
        val message = activity.getString(R.string.update_found_message, info.displayVersion(), notes)
        UpdateOfferDialog(
            activity,
            activity.getString(R.string.update_found_title, info.displayVersion()),
            message,
            digest,
            activity.getString(R.string.update_download_title)
        ) { UpdateController.requestUpdate(activity, info, prefs) }.show()
    }
}
