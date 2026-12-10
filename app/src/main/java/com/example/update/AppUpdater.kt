package com.example.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object AppUpdater {
    const val PREFS = "app_update_state"
    const val KEY_DOWNLOAD_ID = "download_id"
    const val KEY_AVAILABLE_VERSION = "available_version"
    const val KEY_AVAILABLE_URL = "available_url"

    fun schedule(context: Context) {
        val manager = WorkManager.getInstance(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val periodic = PeriodicWorkRequestBuilder<UpdateCheckWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        manager.enqueueUniquePeriodicWork(
            "alarm-update-check-periodic",
            ExistingPeriodicWorkPolicy.KEEP,
            periodic
        )
        val immediate = OneTimeWorkRequestBuilder<UpdateCheckWorker>()
            .setConstraints(constraints)
            .build()
        manager.enqueueUniqueWork(
            "alarm-update-check-now",
            ExistingWorkPolicy.KEEP,
            immediate
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork("alarm-update-check-now")
        WorkManager.getInstance(context).cancelUniqueWork("alarm-update-check-periodic")
    }

    fun availableVersion(context: Context): String? = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_AVAILABLE_VERSION, null)

    fun downloadProgress(context: Context): Pair<Int, String>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (id < 0) return null
        val manager = context.getSystemService(DownloadManager::class.java)
        val cursor = manager.query(DownloadManager.Query().setFilterById(id)) ?: return null
        cursor.use {
            if (!it.moveToFirst()) return null
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val percent = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
            val label = when (status) {
                DownloadManager.STATUS_PENDING -> "بانتظار بدء التنزيل"
                DownloadManager.STATUS_RUNNING -> "جارٍ تنزيل التحديث"
                DownloadManager.STATUS_PAUSED -> "التنزيل متوقف مؤقتاً"
                DownloadManager.STATUS_SUCCESSFUL -> "التحديث جاهز للتثبيت"
                DownloadManager.STATUS_FAILED -> "فشل التنزيل؛ ستتم المحاولة عند الفحص التالي"
                else -> "يتم التحقق من حالة التحديث"
            }
            return percent to label
        }
    }
}
