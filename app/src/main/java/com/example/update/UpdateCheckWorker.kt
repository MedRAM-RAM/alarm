package com.example.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val isManual = inputData.getBoolean(KEY_IS_MANUAL, false)
        val forceRedownload = inputData.getBoolean(KEY_FORCE_REDOWNLOAD, false)
        val state = applicationContext.getSharedPreferences(AppUpdater.PREFS, Context.MODE_PRIVATE)

        try {
            val prefs = UserPreferencesRepository(applicationContext).userPrefs.first()
            if (!isManual && !prefs.autoUpdatesEnabled) {
                return@withContext Result.success()
            }

            state.edit()
                .putString(AppUpdater.KEY_CHECK_STATUS, UpdateCheckStatus.CHECKING.raw)
                .remove(AppUpdater.KEY_CHECK_ERROR)
                .apply()

            val request = Request.Builder()
                .url("https://api.github.com/repos/MedRAM-RAM/alarm/releases?per_page=30")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "FajrAlarm-Updater/${BuildConfig.VERSION_NAME}")
                .build()

            val releasesText = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errorMsg = when (response.code) {
                        403, 429 -> "تم تجاوز حد الطلبات مؤقتاً، حاول بعد قليل"
                        404 -> "مستودع التحديثات غير متاح حالياً"
                        else -> "تعذر التحقق من التحديثات (رمز ${response.code})"
                    }
                    state.edit()
                        .putString(AppUpdater.KEY_CHECK_STATUS, UpdateCheckStatus.ERROR.raw)
                        .putString(AppUpdater.KEY_CHECK_ERROR, errorMsg)
                        .putLong(AppUpdater.KEY_LAST_CHECK_MILLIS, System.currentTimeMillis())
                        .apply()
                    return@withContext if (isManual) Result.failure() else Result.retry()
                }
                response.body?.string().orEmpty()
            }

            val selected = AppUpdater.selectBestRelease(
                releasesJson = releasesText,
                currentVersion = BuildConfig.VERSION_NAME,
                includePrereleases = prefs.betaUpdatesEnabled
            )

            val now = System.currentTimeMillis()
            if (selected == null) {
                AppUpdater.cleanupOldApks(applicationContext, keepFileName = null)
                state.edit()
                    .putString(AppUpdater.KEY_CHECK_STATUS, UpdateCheckStatus.UP_TO_DATE.raw)
                    .putLong(AppUpdater.KEY_LAST_CHECK_MILLIS, now)
                    .remove(AppUpdater.KEY_CHECK_ERROR)
                    .remove(AppUpdater.KEY_AVAILABLE_VERSION)
                    .remove(AppUpdater.KEY_AVAILABLE_URL)
                    .remove(AppUpdater.KEY_DOWNLOAD_ID)
                    .remove(AppUpdater.KEY_DOWNLOAD_FILE_PATH)
                    .remove(AppUpdater.KEY_DIRECT_PERCENT)
                    .remove(AppUpdater.KEY_DIRECT_STATUS)
                    .apply()
                return@withContext Result.success()
            }

            val tag = selected.version
            val url = selected.apkUrl
            val targetFileName = "fajr-alarm-update-$tag.apk"
            val downloadsDir = applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            val targetFile = downloadsDir?.let { File(it, targetFileName) }

            state.edit()
                .putString(AppUpdater.KEY_CHECK_STATUS, UpdateCheckStatus.UPDATE_AVAILABLE.raw)
                .putLong(AppUpdater.KEY_LAST_CHECK_MILLIS, now)
                .putString(AppUpdater.KEY_AVAILABLE_VERSION, tag)
                .putString(AppUpdater.KEY_AVAILABLE_URL, url)
                .remove(AppUpdater.KEY_CHECK_ERROR)
                .apply()

            val manager = applicationContext.getSystemService(DownloadManager::class.java)
            val oldId = state.getLong(AppUpdater.KEY_DOWNLOAD_ID, -1L)
            val oldVersion = state.getString(AppUpdater.KEY_AVAILABLE_VERSION, null)
            val oldFileReady = targetFile != null && targetFile.exists() && targetFile.length() > 0L

            if (!forceRedownload && oldId >= 0L && manager != null) {
                val cursor = runCatching {
                    manager.query(DownloadManager.Query().setFilterById(oldId))
                }.getOrNull()
                var existingStatus = -1
                cursor?.use {
                    if (it.moveToFirst()) {
                        existingStatus = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    }
                }
                if (existingStatus in setOf(
                        DownloadManager.STATUS_PENDING,
                        DownloadManager.STATUS_RUNNING,
                        DownloadManager.STATUS_PAUSED
                    )
                ) {
                    return@withContext Result.success()
                }
                if (existingStatus == DownloadManager.STATUS_SUCCESSFUL &&
                    oldVersion == tag &&
                    (oldFileReady || AppUpdater.getInstallUri(applicationContext, oldId) != null)
                ) {
                    UpdateDownloadReceiver.showUpdateReadyNotification(applicationContext, tag, oldId)
                    return@withContext Result.success()
                }
            }

            if (!forceRedownload && oldFileReady && oldVersion == tag) {
                UpdateDownloadReceiver.showUpdateReadyNotification(applicationContext, tag, -1L)
                return@withContext Result.success()
            }

            if (oldId >= 0L && manager != null) {
                runCatching { manager.remove(oldId) }
            }
            AppUpdater.cleanupOldApks(applicationContext, keepFileName = null)

            val dmSuccess = if (manager != null && targetFile != null) {
                runCatching {
                    targetFile.parentFile?.mkdirs()
                    val dmRequest = DownloadManager.Request(Uri.parse(url))
                        .setTitle("تحديث منبه فجر $tag")
                        .setDescription("يتم تنزيل التحديث تلقائياً")
                        .setMimeType("application/vnd.android.package-archive")
                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setAllowedOverMetered(true)
                        .setAllowedOverRoaming(false)
                        .setDestinationInExternalFilesDir(
                            applicationContext,
                            Environment.DIRECTORY_DOWNLOADS,
                            targetFileName
                        )
                    val id = manager.enqueue(dmRequest)
                    state.edit()
                        .putLong(AppUpdater.KEY_DOWNLOAD_ID, id)
                        .putString(AppUpdater.KEY_DOWNLOAD_FILE_PATH, targetFile.absolutePath)
                        .remove(AppUpdater.KEY_DIRECT_PERCENT)
                        .remove(AppUpdater.KEY_DIRECT_STATUS)
                        .apply()
                    true
                }.getOrDefault(false)
            } else {
                false
            }

            if (!dmSuccess && targetFile != null) {
                val downloadedDirectly = downloadDirectly(url, targetFile, state)
                if (downloadedDirectly) {
                    UpdateDownloadReceiver.showUpdateReadyNotification(applicationContext, tag, -1L)
                } else {
                    state.edit()
                        .putString(AppUpdater.KEY_DIRECT_STATUS, "failed")
                        .putString(AppUpdater.KEY_CHECK_ERROR, "تعذر تنزيل ملف التحديث")
                        .apply()
                    return@withContext if (isManual) Result.failure() else Result.retry()
                }
            }

            Result.success()
        } catch (e: Exception) {
            state.edit()
                .putString(AppUpdater.KEY_CHECK_STATUS, UpdateCheckStatus.ERROR.raw)
                .putString(AppUpdater.KEY_CHECK_ERROR, "تعذر الاتصال بخادم التحديثات")
                .putLong(AppUpdater.KEY_LAST_CHECK_MILLIS, System.currentTimeMillis())
                .apply()
            if (isManual) Result.failure() else Result.retry()
        }
    }

    private fun downloadDirectly(
        url: String,
        targetFile: File,
        state: android.content.SharedPreferences
    ): Boolean {
        return runCatching {
            targetFile.parentFile?.mkdirs()
            val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
            if (tempFile.exists()) tempFile.delete()

            state.edit()
                .remove(AppUpdater.KEY_DOWNLOAD_ID)
                .putString(AppUpdater.KEY_DOWNLOAD_FILE_PATH, targetFile.absolutePath)
                .putString(AppUpdater.KEY_DIRECT_STATUS, "downloading")
                .putInt(AppUpdater.KEY_DIRECT_PERCENT, 0)
                .apply()

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FajrAlarm-Updater/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body ?: return false
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastReportedPercent = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                if (pct != lastReportedPercent) {
                                    lastReportedPercent = pct
                                    state.edit().putInt(AppUpdater.KEY_DIRECT_PERCENT, pct).apply()
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) return false

            state.edit()
                .putString(AppUpdater.KEY_DIRECT_STATUS, "complete")
                .putInt(AppUpdater.KEY_DIRECT_PERCENT, 100)
                .apply()
            true
        }.getOrDefault(false)
    }

    companion object {
        const val KEY_IS_MANUAL = "is_manual"
        const val KEY_FORCE_REDOWNLOAD = "force_redownload"
    }
}
