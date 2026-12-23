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
        when (intent.action) {
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
                AppUpdater.forgetUpdate(context)
            }
            DownloadManager.ACTION_DOWNLOAD_COMPLETE ->
                AppUpdater.onDownloadFinished(context, intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L))
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 3104
        private const val CHANNEL_ID = "app_updates"

        fun showReady(context: Context, version: String) {
            val install = AppUpdater.installIntent(context) ?: return
            val notifications = context.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notifications.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "تحديثات التطبيق", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            notifications.notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_fajr)
                    .setContentTitle("التحديث $version جاهز")
                    .setContentText("اضغط لتثبيته، تبقى منبهاتك كما هي")
                    .setContentIntent(
                        PendingIntent.getActivity(
                            context, NOTIFICATION_ID, install,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .build()
            )
        }
    }
}
