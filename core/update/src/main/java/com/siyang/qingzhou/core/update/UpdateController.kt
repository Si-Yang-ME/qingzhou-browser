// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.siyang.qingzhou.core.data.Prefs
import java.io.File
import java.io.IOException

/**
 * 1.3.2: coordinates update discovery, idempotent in-app downloading, integrity checks
 * and installation. Re-clicking the same release installs the verified cached APK directly.
 */
object UpdateController {

    private val main = Handler(Looper.getMainLooper())
    private var downloading = false
    private var activeInfo: UpdateInfo? = null
    private var dialog: UpdateProgressDialog? = null
    private var boundActivity: Activity? = null

    @JvmStatic
    fun isDownloading(): Boolean = downloading

    /** Starts a download or installs a verified cached APK without re-downloading. */
    @JvmStatic
    fun requestUpdate(activity: Activity, info: UpdateInfo?, prefs: Prefs) {
        if (info == null || !UpdateChecker.isTrustedAssetUrl(info.apkUrl)) {
            toast(activity, R.string.update_download_failed)
            return
        }
        if (!UpdateChecker.isNewerVersion(BuildConfig.VERSION_NAME, info.version)) {
            toast(activity, R.string.update_no_update)
            UpdateDownloader.cleanupAll(activity)
            resetState(prefs)
            return
        }
        if (downloading) {
            if (activeInfo?.version == info.version) bindDialog(activity, info.version)
            return
        }

        Thread({
            try {
                val expected = UpdateDownloader.resolveExpectedSha256(info)
                val apk = UpdateDownloader.cachedApk(activity, info)
                val reusable = UpdatePolicy.canReuseCached(
                    prefs.updateVersion(), info.version, apk.isFile,
                    UpdateDownloader.sha256Of(apk), expected
                ) && UpdateDownloader.verifyApkIntegrity(activity, apk, expected)
                main.post {
                    if (activity.isFinishing || activity.isDestroyed) return@post
                    if (reusable) {
                        installPrepared(activity, apk, info.version, prefs, expected)
                    } else {
                        startDownload(activity, info, prefs, expected)
                    }
                }
            } catch (e: Exception) {
                main.post {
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
        if (downloading) {
            bindDialog(activity, prefs.updateVersion())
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
        if (!downloading) return
        UpdateDownloader.cancel()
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
        bindDialog(activity, info.version)

        val appContext = activity.applicationContext
        UpdateDownloader.resetCancel()
        Thread({
            try {
                val apk = UpdateDownloader.download(appContext, info, object : UpdateDownloader.ProgressListener {
                    override fun onProgress(downloaded: Long, total: Long) {
                        main.post { dialog?.update(downloaded, total) }
                    }
                })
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
                    toast(activity, R.string.update_cancelled)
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
            toast(activity, R.string.update_install_started)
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
        com.google.android.material.dialog.MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.update_download_title)
            .setMessage(message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_retry) { _, _ ->
                requestUpdate(activity, info, prefs)
            }
            .show()
    }

    private fun bindDialog(activity: Activity, version: String) {
        val label = version.ifEmpty { activeInfo?.version.orEmpty() }
        if (dialog != null && boundActivity === activity) {
            dialog?.show()
            return
        }
        dismissDialog()
        boundActivity = activity
        dialog = UpdateProgressDialog(activity, label) { cancel() }
        dialog?.show()
    }

    private fun dismissDialog() {
        dialog?.dismiss()
        dialog = null
        boundActivity = null
    }

    private fun resetState(prefs: Prefs) {
        UpdateDownloader.resetCancel()
        prefs.setUpdateState(UpdatePolicy.State.IDLE.name)
        prefs.setUpdateVersion("")
        prefs.setUpdateExpectedSha256("")
        prefs.setUpdatePendingInstall(false)
    }

    private fun toast(activity: Activity, resId: Int) {
        if (activity.isFinishing || activity.isDestroyed) return
        Toast.makeText(activity, resId, Toast.LENGTH_SHORT).show()
    }
}
