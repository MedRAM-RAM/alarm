package com.example.update

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat

class UpdateDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            notifications.cancel(NOTIFICATION_ID)
            return
        }
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return

        val expectedId = context.getSharedPreferences(AppUpdater.PREFS, Context.MODE_PRIVATE)
            .getLong(AppUpdater.KEY_DOWNLOAD_ID, -1L)
        val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (expectedId < 0L || completedId != expectedId) return

        val manager = context.getSystemService(DownloadManager::class.java)
        val cursor = manager.query(DownloadManager.Query().setFilterById(completedId)) ?: return
        val successful = cursor.use {
            it.moveToFirst() && it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) ==
                DownloadManager.STATUS_SUCCESSFUL
        }
        if (!successful) return
        val apkUri: Uri = manager.getUriForDownloadedFile(completedId) ?: return
        val version = context.getSharedPreferences(AppUpdater.PREFS, Context.MODE_PRIVATE)
            .getString(AppUpdater.KEY_AVAILABLE_VERSION, "") ?: ""

        val channelId = "app_updates"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notifications.createNotificationChannel(
                NotificationChannel(channelId, "تحديثات التطبيق", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val installPendingIntent = PendingIntent.getActivity(
            context, 3104, installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("التحديث $version جاهز")
            .setContentText("اضغط هنا لتثبيت أحدث إصدار من منبه فجر")
            .setContentIntent(installPendingIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .build()
        notifications.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val NOTIFICATION_ID = 3104
    }
}
