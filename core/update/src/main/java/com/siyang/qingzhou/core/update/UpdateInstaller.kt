// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.update

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** 1.3.2: verifies a prepared APK and hands it to the system installer via FileProvider. */
object UpdateInstaller {

    /** True when the app may start the package installer without user settings. */
    @JvmStatic
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** Opens the system "install unknown apps" screen for this app. */
    @JvmStatic
    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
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
    }

    /** Launches installation only after integrity, package name and signing certificate checks. */
    @JvmStatic
    fun launchInstall(context: Context, apk: File): Boolean {
        if (!UpdateDownloader.verifyApkIntegrity(context, apk, "")) {
            Toast.makeText(context, R.string.update_signature_mismatch, Toast.LENGTH_LONG).show()
            return false
        }
        if (!canInstall(context)) {
            requestInstallPermission(context)
            return false
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context, context.packageName + ".fileprovider", apk
            )
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (context !is Activity) install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(install)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show()
            false
        } catch (_: SecurityException) {
            Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show()
            false
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show()
            false
        }
    }
}
