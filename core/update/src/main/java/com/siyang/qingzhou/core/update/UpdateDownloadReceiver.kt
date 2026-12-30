package com.siyang.qingzhou.core.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.siyang.qingzhou.core.data.Prefs

/** Receives DownloadManager completion for the in-app update APK. */
class UpdateDownloadReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null ||
            DownloadManager.ACTION_DOWNLOAD_COMPLETE != intent.action
        ) return
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        UpdateInstaller.onDownloadComplete(context, id, Prefs(context))
    }
}
