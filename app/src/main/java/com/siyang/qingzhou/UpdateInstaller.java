package com.siyang.qingzhou;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;

/** Downloads the release APK through DownloadManager and launches the system installer. */
public final class UpdateInstaller {

    public static final String UPDATE_FILE_NAME = "qingzhou-browser-update.apk";

    private UpdateInstaller() {
    }

    public static void downloadAndInstall(Activity activity, UpdateInfo info, Prefs prefs) {
        if (activity == null || info == null || prefs == null) {
            return;
        }
        if (!UpdateChecker.isTrustedAssetUrl(info.apkUrl)) {
            Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        DownloadManager manager = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        File target = updateFile(activity);
        if (target != null && target.exists() && !target.delete()) {
            Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(info.apkUrl));
            request.setTitle(activity.getString(R.string.update_download_title));
            request.setDescription(info.displayVersion());
            request.setMimeType("application/vnd.android.package-archive");
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setDestinationInExternalFilesDir(
                    activity, Environment.DIRECTORY_DOWNLOADS, UPDATE_FILE_NAME);
            long id = manager.enqueue(request);
            prefs.setUpdateDownloadId(id);
            Toast.makeText(activity, R.string.update_download_started, Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_SHORT).show();
        }
    }

    /** Handles ACTION_DOWNLOAD_COMPLETE for the update download id. */
    public static void onDownloadComplete(Context context, long downloadId, Prefs prefs) {
        if (context == null || prefs == null || prefs.updateDownloadId() != downloadId) {
            return;
        }
        DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            prefs.setUpdateDownloadId(-1);
            return;
        }
        int status = DownloadManager.STATUS_FAILED;
        try (Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(downloadId))) {
            if (cursor != null && cursor.moveToFirst()) {
                int statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                if (statusCol >= 0) {
                    status = cursor.getInt(statusCol);
                }
            }
        } catch (RuntimeException ignored) {
            // Fall through with failure status.
        }
        if (status != DownloadManager.STATUS_SUCCESSFUL) {
            prefs.setUpdateDownloadId(-1);
            Toast.makeText(context, R.string.update_download_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        File file = updateFile(context);
        if (file == null || !file.isFile()) {
            prefs.setUpdateDownloadId(-1);
            Toast.makeText(context, R.string.update_download_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        prefs.setUpdateDownloadId(-1);
        if (!ApkSignature.matchesInstalledApp(context, file)) {
            // Only install APKs signed with the same certificate as the running app. This blocks
            // tampered downloads and makes the debug -> release signing migration explicit.
            if (!file.delete()) {
                file.setWritable(false);
            }
            Toast.makeText(context, R.string.update_signature_mismatch, Toast.LENGTH_LONG).show();
            return;
        }
        launchInstaller(context, file);
    }

    private static void launchInstaller(Context context, File apk) {
        if (!context.getPackageManager().canRequestPackageInstalls()) {
            try {
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + context.getPackageName()));
                settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(settings);
                Toast.makeText(context, R.string.update_allow_install, Toast.LENGTH_LONG).show();
            } catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show();
            }
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(context,
                    context.getPackageName() + ".fileprovider", apk);
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(install);
        } catch (ActivityNotFoundException | SecurityException | IllegalArgumentException e) {
            Toast.makeText(context, R.string.update_install_manual, Toast.LENGTH_LONG).show();
        }
    }

    private static File updateFile(Context context) {
        File dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        return dir == null ? null : new File(dir, UPDATE_FILE_NAME);
    }
}
