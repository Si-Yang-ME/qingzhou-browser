// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.app.Activity
import android.os.Handler
import android.os.Looper
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.siyang.qingzhou.core.data.Prefs
import com.siyang.qingzhou.core.design.IosToast
import java.io.File
import java.io.IOException

/**
 * 1.4.1: shows the glass progress window immediately on tap, then resolves the digest and
 * verifies any cached APK off the main thread. Re-clicking the same release installs the
 * verified cached APK directly without re-downloading.
 */
object UpdateController {

    private val main = Handler(Looper.getMainLooper())
    private var downloading = false
    @Volatile
    private var preparing = false
    @Volatile
    private var prepareCancelled = false
    private var activeInfo: UpdateInfo? = null
    private var dialog: UpdateProgressDialog? = null
    private var boundActivity: Activity? = null

    @JvmStatic
    fun isDownloading(): Boolean = downloading || preparing

    /** Starts a download or installs a verified cached APK without re-downloading. */
    @JvmStatic
    fun requestUpdate(activity: Activity, info: UpdateInfo?, prefs: Prefs) {
        if (info == null || !UpdateChecker.isTrustedAssetUrl(info.apkUrl)) {
            IosToast.show(activity, R.string.update_download_failed)
            return
        }
        if (!UpdateChecker.isNewerVersion(BuildConfig.VERSION_NAME, info.version)) {
            IosToast.show(activity, R.string.update_no_update)
            UpdateDownloader.cleanupAll(activity)
            resetState(prefs)
            return
        }
        if (downloading || preparing) {
            if (activeInfo?.version == info.version) bindDialog(activity, info.version, preparing)
            return
        }

        // Immediate feedback: never wait on network/manifest/integrity work before showing a window.
        preparing = true
        prepareCancelled = false
        activeInfo = info
        bindDialog(activity, info.version, preparing = true)

        Thread({
            try {
                val expected = UpdateDownloader.resolveExpectedSha256(info)
                val apk = UpdateDownloader.cachedApk(activity, info)
                val reusable = !prepareCancelled && UpdatePolicy.canReuseCached(
                    prefs.updateVersion(), info.version, apk.isFile,
                    UpdateDownloader.sha256Of(apk), expected
                ) && UpdateDownloader.verifyApkIntegrity(activity, apk, expected)
                main.post {
                    preparing = false
                    if (prepareCancelled) {
                        activeInfo = null
                        dismissDialog()
                        return@post
                    }
                    if (activity.isFinishing || activity.isDestroyed) return@post
                    if (reusable) {
                        dismissDialog()
                        installPrepared(activity, apk, info.version, prefs, expected)
                    } else {
                        startDownload(activity, info, prefs, expected)
                    }
                }
            } catch (e: Exception) {
                main.post {
                    preparing = false
                    downloading = false
                    activeInfo = null
                    dismissDialog()
                    prefs.setUpdateState(UpdatePolicy.State.FAILED.name)
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        showFailureDialog(activity, info, prefs, IOException(e.message ?: "prepare failed"))
                    }
                }
            }
        }, "qz-update-prepare").start()
    }

    /** Called from Activity.onResume to restore dialogs and finish pending installs. */
    @JvmStatic
    fun resumePending(activity: Activity, prefs: Prefs) {
        if (downloading || preparing) {
            bindDialog(activity, prefs.updateVersion(), preparing)
            return
        }
        val state = UpdatePolicy.State.fromName(prefs.updateState())
        val version = prefs.updateVersion()
        if (state == UpdatePolicy.State.READY && prefs.updatePendingInstall() && version.isNotEmpty()) {
            val info = UpdateInfo(version = version)
            val apk = UpdateDownloader.cachedApk(activity, info)
            if (apk.isFile && UpdateDownloader.verifyApkIntegrity(activity, apk, "")) {
                installPrepared(activity, apk, version, prefs, prefs.updateExpectedSha256())
                return
            }
        }
        // A DOWNLOADING/INSTALLING state left by a killed process cannot be resumed safely.
        if (state == UpdatePolicy.State.DOWNLOADING || state == UpdatePolicy.State.INSTALLING) {
            prefs.setUpdateState(UpdatePolicy.State.IDLE.name)
            prefs.setUpdatePendingInstall(false)
            UpdateDownloader.cleanupStale(activity, null)
        }
        if (prefs.updateDownloadId() != -1L) prefs.setUpdateDownloadId(-1L)
    }

    /** Cancels the current download while keeping the partial file for a future resume. */
    @JvmStatic
    fun cancel() {
        prepareCancelled = true
        if (downloading) UpdateDownloader.cancel()
    }

    private fun startDownload(activity: Activity, info: UpdateInfo, prefs: Prefs, expected: String) {
        downloading = true
        activeInfo = info
        prefs.setUpdateState(UpdatePolicy.State.DOWNLOADING.name)
        prefs.setUpdateVersion(info.version)
        prefs.setUpdateExpectedSha256(expected)
        prefs.setUpdatePendingInstall(true)
        prefs.setUpdateDownloadId(-1L)
        UpdateDownloader.cleanupStale(activity, info.version)
        bindDialog(activity, info.version, preparing = false)

        val appContext = activity.applicationContext
        UpdateDownloader.resetCancel()
        Thread({
            try {
                val apk = UpdateDownloader.download(
                    appContext, info,
                    object : UpdateDownloader.ProgressListener {
                        override fun onProgress(downloaded: Long, total: Long) {
                            main.post { dialog?.update(downloaded, total) }
                        }
                    },
                    expectedDigest = expected
                )
                main.post {
                    downloading = false
                    activeInfo = null
                    dismissDialog()
                    prefs.setUpdateState(UpdatePolicy.State.READY.name)
                    prefs.setUpdateExpectedSha256(expected)
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        installPrepared(activity, apk, info.version, prefs, expected)
                    }
                }
            } catch (e: UpdateDownloader.CancelledException) {
                main.post {
                    downloading = false
                    activeInfo = null
                    dismissDialog()
                    prefs.setUpdateState(UpdatePolicy.State.IDLE.name)
                    IosToast.show(activity, R.string.update_cancelled)
                }
            } catch (e: IOException) {
                main.post {
                    downloading = false
                    activeInfo = null
                    dismissDialog()
                    prefs.setUpdateState(UpdatePolicy.State.FAILED.name)
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        showFailureDialog(activity, info, prefs, e)
                    }
                }
            } catch (e: Exception) {
                main.post {
                    downloading = false
                    activeInfo = null
                    dismissDialog()
                    prefs.setUpdateState(UpdatePolicy.State.FAILED.name)
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        showFailureDialog(activity, info, prefs, IOException(e.message ?: "download failed"))
                    }
                }
            }
        }, "qz-update-download").start()
    }

    private fun installPrepared(
        activity: Activity,
        apk: File,
        version: String,
        prefs: Prefs,
        expected: String
    ) {
        if (!UpdateInstaller.canInstall(activity)) {
            prefs.setUpdateState(UpdatePolicy.State.READY.name)
            prefs.setUpdateVersion(version)
            prefs.setUpdateExpectedSha256(expected)
            prefs.setUpdatePendingInstall(true)
            UpdateInstaller.requestInstallPermission(activity)
            return
        }
        prefs.setUpdateState(UpdatePolicy.State.INSTALLING.name)
        prefs.setUpdatePendingInstall(true)
        val started = UpdateInstaller.launchInstall(activity, apk)
        if (started) {
            prefs.setUpdatePendingInstall(false)
            IosToast.show(activity, R.string.update_install_started)
        } else {
            prefs.setUpdateState(UpdatePolicy.State.READY.name)
        }
    }

    private fun showFailureDialog(activity: Activity, info: UpdateInfo, prefs: Prefs, error: IOException) {
        val message = when (error) {
            is UpdateDownloader.IntegrityException ->
                activity.getString(R.string.update_integrity_failed)
            else -> activity.getString(R.string.update_download_failed)
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.update_download_title)
            .setMessage(message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_retry) { _, _ ->
                requestUpdate(activity, info, prefs)
            }
            .show()
    }

    private fun bindDialog(activity: Activity, version: String, preparing: Boolean) {
        val label = version.ifEmpty { activeInfo?.version.orEmpty() }
        if (dialog != null && boundActivity === activity) {
            if (preparing) dialog?.setPreparing() else dialog?.update(0L, -1L)
            dialog?.show()
            return
        }
        dismissDialog()
        boundActivity = activity
        dialog = UpdateProgressDialog(activity, label) { cancel() }.also {
            if (preparing) it.setPreparing()
            it.show()
        }
    }

    private fun dismissDialog() {
        dialog?.dismiss()
        dialog = null
        boundActivity = null
    }

    private fun resetState(prefs: Prefs) {
        UpdateDownloader.resetCancel()
        prepareCancelled = false
        prefs.setUpdateState(UpdatePolicy.State.IDLE.name)
        prefs.setUpdateVersion("")
        prefs.setUpdateExpectedSha256("")
        prefs.setUpdatePendingInstall(false)
    }
}
