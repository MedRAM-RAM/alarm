package com.example.update

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.R

class UpdateDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            notifications?.cancel(NOTIFICATION_ID)
            AppUpdater.clearStateAfterInstall(context)
            return
        }
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return

        val prefs = context.getSharedPreferences(AppUpdater.PREFS, Context.MODE_PRIVATE)
        val expectedId = prefs.getLong(AppUpdater.KEY_DOWNLOAD_ID, -1L)
        val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (expectedId < 0L || completedId != expectedId) return

        val manager = context.getSystemService(DownloadManager::class.java) ?: return
        val cursor = runCatching {
            manager.query(DownloadManager.Query().setFilterById(completedId))
        }.getOrNull() ?: return

        var dmStatus = -1
        cursor.use {
            if (it.moveToFirst()) {
                dmStatus = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            }
        }
        if (dmStatus != DownloadManager.STATUS_SUCCESSFUL) {
            prefs.edit()
                .putString(AppUpdater.KEY_CHECK_ERROR, "فشل تنزيل التحديث، حاول إعادة التنزيل")
                .apply()
            return
        }

        val version = prefs.getString(AppUpdater.KEY_AVAILABLE_VERSION, "") ?: ""
        showUpdateReadyNotification(context, version, completedId)
    }

    companion object {
        private const val NOTIFICATION_ID = 3104
        private const val CHANNEL_ID = "app_updates"

        fun showUpdateReadyNotification(context: Context, version: String, downloadId: Long) {
            val apkUri = AppUpdater.getInstallUri(context, downloadId) ?: return
            val notifications = context.getSystemService(NotificationManager::class.java) ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notifications.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "تحديثات التطبيق",
                        NotificationManager.IMPORTANCE_HIGH
                    )
                )
            }

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val installPendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                installIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("التحديث $version جاهز للتثبيت")
                .setContentText("اضغط هنا لتثبيت أحدث إصدار من منبه فجر")
                .setContentIntent(installPendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .build()

            runCatching {
                notifications.notify(NOTIFICATION_ID, notification)
            }
        }
    }
}
