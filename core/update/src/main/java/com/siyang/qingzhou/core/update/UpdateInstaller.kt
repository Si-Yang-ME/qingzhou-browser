package com.siyang.qingzhou.core.update

import android.app.Activity
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import com.siyang.qingzhou.core.data.Prefs
import java.io.File

/** Downloads the release APK through DownloadManager and launches the system installer. */
object UpdateInstaller {

    const val UPDATE_FILE_NAME = "qingzhou-browser-update.apk"

    @JvmStatic
    fun downloadAndInstall(activity: Activity?, info: UpdateInfo?, prefs: Prefs?) {
        if (activity == null || info == null || prefs == null) return
        if (!UpdateChecker.isTrustedAssetUrl(info.apkUrl)) {
            Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val manager = activity.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (manager == null) {
            Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val target = updateFile(activity)
        if (target != null && target.exists() && !target.delete()) {
            Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val request = DownloadManager.Request(Uri.parse(info.apkUrl)).apply {
                setTitle(activity.getString(R.string.update_download_title))
                setDescription(info.displayVersion())
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, UPDATE_FILE_NAME)
            }
            prefs.setUpdateDownloadId(manager.enqueue(request))
            Toast.makeText(activity, R.string.update_download_started, Toast.LENGTH_SHORT).show()
        } catch (_: RuntimeException) {
            Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** Handles ACTION_DOWNLOAD_COMPLETE for the update download id. */
    @JvmStatic
    fun onDownloadComplete(context: Context?, downloadId: Long, prefs: Prefs?) {
        if (context == null || prefs == null || prefs.updateDownloadId() != downloadId) return
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (manager == null) {
            prefs.setUpdateDownloadId(-1)
            return
        }
        var status = DownloadManager.STATUS_FAILED
        try {
            manager.query(DownloadManager.Query().setFilterById(downloadId)).use { cursor: Cursor? ->
                if (cursor != null && cursor.moveToFirst()) {
                    val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    if (statusCol >= 0) status = cursor.getInt(statusCol)
                }
            }
        } catch (_: RuntimeException) {
            // Fall through with failure status.
        }
        if (status != DownloadManager.STATUS_SUCCESSFUL) {
            prefs.setUpdateDownloadId(-1)
            Toast.makeText(context, R.string.update_download_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val file = updateFile(context)
        if (file == null || !file.isFile) {
            prefs.setUpdateDownloadId(-1)
            Toast.makeText(context, R.string.update_download_failed, Toast.LENGTH_SHORT).show()
            return
        }
        prefs.setUpdateDownloadId(-1)
        if (!ApkSignature.matchesInstalledApp(context, file)) {
            // Only install APKs signed with the same certificate as the running app.
            if (!file.delete()) file.setWritable(false)
            Toast.makeText(context, R.string.update_signature_mismatch, Toast.LENGTH_LONG).show()
            return
        }
        launchInstaller(context, file)
    }

    private fun launchInstaller(context: Context, apk: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            try {
                val settings = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + context.packageName)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settings)
                Toast.makeText(context, R.string.update_allow_install, Toast.LENGTH_LONG).show()
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show()
            } catch (_: SecurityException) {
                Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show()
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", apk
            )
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(install)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show()
        } catch (_: SecurityException) {
            Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show()
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show()
        }
    }

    private fun updateFile(context: Context): File? {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        return File(dir, UPDATE_FILE_NAME)
    }
}
