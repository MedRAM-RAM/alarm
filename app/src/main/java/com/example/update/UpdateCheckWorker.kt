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
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val prefs = UserPreferencesRepository(applicationContext).userPrefs.first()
            if (!prefs.autoUpdatesEnabled) return@withContext Result.success()

            val connection = (URL("https://api.github.com/repos/MedRAM-RAM/alarm/releases?per_page=30")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "FajrAlarm-Updater")
            }
            val releasesText = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()
            val releases = JSONArray(releasesText)
            var selected: org.json.JSONObject? = null
            for (index in 0 until releases.length()) {
                val candidate = releases.optJSONObject(index) ?: continue
                if (candidate.optBoolean("draft")) continue
                if (!prefs.betaUpdatesEnabled && candidate.optBoolean("prerelease")) continue
                val candidateTag = candidate.optString("tag_name").removePrefix("v")
                if (!isNewer(candidateTag, BuildConfig.VERSION_NAME)) continue
                selected = candidate
                break
            }
            val release = selected ?: run {
                applicationContext.getSharedPreferences(AppUpdater.PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .remove(AppUpdater.KEY_AVAILABLE_VERSION)
                    .remove(AppUpdater.KEY_AVAILABLE_URL)
                    .remove(AppUpdater.KEY_DOWNLOAD_ID)
                    .apply()
                return@withContext Result.success()
            }
            val tag = release.optString("tag_name").removePrefix("v")
            val assets = release.optJSONArray("assets") ?: return@withContext Result.success()
            var apkUrl: String? = null
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                if (asset.optString("name") == "app-debug.apk") {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            val url = apkUrl ?: return@withContext Result.success()

            val manager = applicationContext.getSystemService(DownloadManager::class.java)
            val state = applicationContext.getSharedPreferences(AppUpdater.PREFS, Context.MODE_PRIVATE)
            val oldId = state.getLong(AppUpdater.KEY_DOWNLOAD_ID, -1L)
            if (oldId >= 0L) {
                val cursor = manager.query(DownloadManager.Query().setFilterById(oldId))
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
                ) return@withContext Result.success()
                if (existingStatus == DownloadManager.STATUS_SUCCESSFUL &&
                    state.getString(AppUpdater.KEY_AVAILABLE_VERSION, null) == tag
                ) return@withContext Result.success()
            }

            state.edit()
                .putString(AppUpdater.KEY_AVAILABLE_VERSION, tag)
                .putString(AppUpdater.KEY_AVAILABLE_URL, url)
                .apply()
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle("تحديث منبه فجر $tag")
                .setDescription("يتم تنزيل التحديث تلقائياً")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalFilesDir(
                    applicationContext,
                    Environment.DIRECTORY_DOWNLOADS,
                    "fajr-alarm-update-$tag.apk"
                )
            val id = manager.enqueue(request)
            state.edit().putLong(AppUpdater.KEY_DOWNLOAD_ID, id).apply()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun isNewer(candidate: String, current: String): Boolean {
        fun parts(value: String): Pair<List<Int>, String?> {
            val normalized = value.removePrefix("v")
            val sections = normalized.split("-", limit = 2)
            val numbers = sections.first().split(".").map { it.toIntOrNull() ?: 0 }
            return numbers to sections.getOrNull(1)
        }
        val (left, leftPreRelease) = parts(candidate)
        val (right, rightPreRelease) = parts(current)
        for (index in 0 until maxOf(left.size, right.size)) {
            val a = left.getOrElse(index) { 0 }
            val b = right.getOrElse(index) { 0 }
            if (a != b) return a > b
        }
        if (leftPreRelease == null && rightPreRelease != null) return true
        if (leftPreRelease != null && rightPreRelease == null) return false
        if (leftPreRelease != null && rightPreRelease != null) {
            return leftPreRelease.compareTo(rightPreRelease, ignoreCase = true) > 0
        }
        return false
    }
}
