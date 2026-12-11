package com.example.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

enum class UpdateCheckStatus(val raw: String) {
    IDLE("idle"),
    CHECKING("checking"),
    UP_TO_DATE("up_to_date"),
    UPDATE_AVAILABLE("update_available"),
    ERROR("error");

    companion object {
        fun fromRaw(raw: String?): UpdateCheckStatus =
            entries.firstOrNull { it.raw == raw } ?: IDLE
    }
}

data class UpdateUiState(
    val status: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val availableVersion: String? = null,
    val downloadPercent: Int? = null,
    val downloadStatusLabel: String? = null,
    val isDownloading: Boolean = false,
    val isDownloadComplete: Boolean = false,
    val isDownloadFailed: Boolean = false,
    val canInstallPackages: Boolean = true,
    val lastCheckedMillis: Long? = null,
    val errorMessage: String? = null
)

data class ParsedRelease(
    val version: String,
    val apkUrl: String,
    val isPrerelease: Boolean
)

object AppUpdater {
    const val PREFS = "app_update_state"
    const val KEY_DOWNLOAD_ID = "download_id"
    const val KEY_DOWNLOAD_FILE_PATH = "download_file_path"
    const val KEY_DIRECT_PERCENT = "direct_download_percent"
    const val KEY_DIRECT_STATUS = "direct_download_status"
    const val KEY_AVAILABLE_VERSION = "available_version"
    const val KEY_AVAILABLE_URL = "available_url"
    const val KEY_CHECK_STATUS = "check_status"
    const val KEY_LAST_CHECK_MILLIS = "last_check_millis"
    const val KEY_CHECK_ERROR = "check_error"

    private const val PERIODIC_WORK_NAME = "alarm-update-check-periodic"
    private const val IMMEDIATE_WORK_NAME = "alarm-update-check-now"

    fun schedule(context: Context) {
        val manager = WorkManager.getInstance(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val periodic = PeriodicWorkRequestBuilder<UpdateCheckWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        manager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic
        )
        val immediate = OneTimeWorkRequestBuilder<UpdateCheckWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(UpdateCheckWorker.KEY_IS_MANUAL to false))
            .build()
        manager.enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            immediate
        )
    }

    fun checkNow(context: Context, forceRedownload: Boolean = false) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!hasActiveNetwork(context)) {
            prefs.edit()
                .putString(KEY_CHECK_STATUS, UpdateCheckStatus.ERROR.raw)
                .putString(KEY_CHECK_ERROR, "لا يوجد اتصال بالإنترنت حالياً")
                .putLong(KEY_LAST_CHECK_MILLIS, System.currentTimeMillis())
                .apply()
            return
        }

        prefs.edit()
            .putString(KEY_CHECK_STATUS, UpdateCheckStatus.CHECKING.raw)
            .remove(KEY_CHECK_ERROR)
            .apply()

        val immediate = OneTimeWorkRequestBuilder<UpdateCheckWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(
                workDataOf(
                    UpdateCheckWorker.KEY_IS_MANUAL to true,
                    UpdateCheckWorker.KEY_FORCE_REDOWNLOAD to forceRedownload
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            immediate
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(IMMEDIATE_WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun availableVersion(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_AVAILABLE_VERSION, null)

    fun getInstallUri(context: Context, downloadId: Long = -1L): Uri? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val filePath = prefs.getString(KEY_DOWNLOAD_FILE_PATH, null)
        if (!filePath.isNullOrBlank()) {
            val file = File(filePath)
            if (file.exists() && file.length() > 0L) {
                runCatching {
                    return FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                }
            }
        }
        val effectiveId = if (downloadId >= 0L) downloadId else prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (effectiveId >= 0L) {
            val dm = context.getSystemService(DownloadManager::class.java)
            return runCatching { dm?.getUriForDownloadedFile(effectiveId) }.getOrNull()
        }
        return null
    }

    fun installDownloadedUpdate(context: Context): Boolean {
        if (!canInstallPackages(context)) {
            openInstallPermissionSettings(context)
            return false
        }
        val uri = getInstallUri(context) ?: return false
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }

    fun getUiState(context: Context): UpdateUiState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val status = UpdateCheckStatus.fromRaw(prefs.getString(KEY_CHECK_STATUS, null))
        val availableVer = prefs.getString(KEY_AVAILABLE_VERSION, null)
        val lastChecked = prefs.getLong(KEY_LAST_CHECK_MILLIS, 0L).takeIf { it > 0L }
        val error = prefs.getString(KEY_CHECK_ERROR, null)
        val canInstall = canInstallPackages(context)

        val filePath = prefs.getString(KEY_DOWNLOAD_FILE_PATH, null)
        val localFileReady = !filePath.isNullOrBlank() && File(filePath).let { it.exists() && it.length() > 0L }
        val directStatus = prefs.getString(KEY_DIRECT_STATUS, null)
        val directPercent = prefs.getInt(KEY_DIRECT_PERCENT, -1)

        val id = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (id >= 0L) {
            val dm = context.getSystemService(DownloadManager::class.java)
            val queryCursor = runCatching { dm?.query(DownloadManager.Query().setFilterById(id)) }.getOrNull()
            if (queryCursor != null) {
                queryCursor.use {
                    if (it.moveToFirst()) {
                        val dmStatus = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        val percent = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                        val isComplete = dmStatus == DownloadManager.STATUS_SUCCESSFUL && (localFileReady || getInstallUri(context, id) != null)
                        val isDownloading = dmStatus in setOf(
                            DownloadManager.STATUS_PENDING,
                            DownloadManager.STATUS_RUNNING,
                            DownloadManager.STATUS_PAUSED
                        )
                        val isFailed = dmStatus == DownloadManager.STATUS_FAILED ||
                            (dmStatus == DownloadManager.STATUS_SUCCESSFUL && !isComplete)
                        val label = when {
                            dmStatus == DownloadManager.STATUS_PENDING -> "بانتظار بدء التنزيل…"
                            dmStatus == DownloadManager.STATUS_RUNNING -> "جارٍ تنزيل التحديث ($percent%)…"
                            dmStatus == DownloadManager.STATUS_PAUSED -> "التنزيل متوقف مؤقتاً"
                            isComplete -> "التحديث جاهز للتثبيت"
                            else -> "تعذر إكمال التنزيل — يمكنك إعادة المحاولة"
                        }
                        return UpdateUiState(
                            status = status,
                            availableVersion = availableVer,
                            downloadPercent = if (isComplete) 100 else percent,
                            downloadStatusLabel = label,
                            isDownloading = isDownloading,
                            isDownloadComplete = isComplete,
                            isDownloadFailed = isFailed,
                            canInstallPackages = canInstall,
                            lastCheckedMillis = lastChecked,
                            errorMessage = error
                        )
                    }
                }
            }
        }

        if (directStatus == "downloading" && directPercent >= 0) {
            return UpdateUiState(
                status = status,
                availableVersion = availableVer,
                downloadPercent = directPercent.coerceIn(0, 100),
                downloadStatusLabel = "جارٍ تنزيل التحديث ($directPercent%)…",
                isDownloading = true,
                isDownloadComplete = false,
                isDownloadFailed = false,
                canInstallPackages = canInstall,
                lastCheckedMillis = lastChecked,
                errorMessage = error
            )
        }

        if (availableVer != null && localFileReady) {
            return UpdateUiState(
                status = status,
                availableVersion = availableVer,
                downloadPercent = 100,
                downloadStatusLabel = "التحديث جاهز للتثبيت",
                isDownloading = false,
                isDownloadComplete = true,
                isDownloadFailed = false,
                canInstallPackages = canInstall,
                lastCheckedMillis = lastChecked,
                errorMessage = error
            )
        }

        return UpdateUiState(
            status = status,
            availableVersion = availableVer,
            downloadPercent = null,
            downloadStatusLabel = null,
            isDownloading = false,
            isDownloadComplete = false,
            isDownloadFailed = directStatus == "failed",
            canInstallPackages = canInstall,
            lastCheckedMillis = lastChecked,
            errorMessage = error
        )
    }

    fun cleanupOldApks(context: Context, keepFileName: String? = null) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return
        dir.listFiles()?.forEach { file ->
            if (file.name.startsWith("fajr-alarm-update-") && file.name.endsWith(".apk")) {
                if (keepFileName == null || file.name != keepFileName) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    fun clearStateAfterInstall(context: Context) {
        cleanupOldApks(context, keepFileName = null)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_AVAILABLE_VERSION)
            .remove(KEY_AVAILABLE_URL)
            .remove(KEY_DOWNLOAD_ID)
            .remove(KEY_DOWNLOAD_FILE_PATH)
            .remove(KEY_DIRECT_PERCENT)
            .remove(KEY_DIRECT_STATUS)
            .remove(KEY_CHECK_ERROR)
            .putString(KEY_CHECK_STATUS, UpdateCheckStatus.UP_TO_DATE.raw)
            .apply()
    }

    fun selectBestRelease(
        releasesJson: String,
        currentVersion: String,
        includePrereleases: Boolean
    ): ParsedRelease? {
        val releases = JSONArray(releasesJson)
        var best: ParsedRelease? = null
        for (index in 0 until releases.length()) {
            val candidate = releases.optJSONObject(index) ?: continue
            if (candidate.optBoolean("draft")) continue
            val isPrerelease = candidate.optBoolean("prerelease")
            if (!includePrereleases && isPrerelease) continue
            val tag = candidate.optString("tag_name").trim().removePrefix("v")
            if (tag.isBlank() || !isNewerVersion(tag, currentVersion)) continue
            val apkUrl = findApkDownloadUrl(candidate) ?: continue
            if (best == null || isNewerVersion(tag, best.version)) {
                best = ParsedRelease(
                    version = tag,
                    apkUrl = apkUrl,
                    isPrerelease = isPrerelease
                )
            }
        }
        return best
    }

    private fun findApkDownloadUrl(release: JSONObject): String? {
        val assets = release.optJSONArray("assets") ?: return null
        var fallbackApk: String? = null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            val url = asset.optString("browser_download_url")
            if (url.isBlank()) continue
            if (name == "app-debug.apk") return url
            if (fallbackApk == null && name.endsWith(".apk", ignoreCase = true)) {
                fallbackApk = url
            }
        }
        return fallbackApk
    }

    fun isNewerVersion(candidate: String, current: String): Boolean {
        fun parts(value: String): Pair<List<Int>, String?> {
            val normalized = value.trim().removePrefix("v")
            val sections = normalized.split("-", limit = 2)
            val numbers = sections.first().split(".").map { it.toIntOrNull() ?: 0 }
            return numbers to sections.getOrNull(1)?.takeIf { it.isNotBlank() }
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
            return comparePrerelease(leftPreRelease, rightPreRelease) > 0
        }
        return false
    }

    private fun comparePrerelease(left: String, right: String): Int {
        val leftParts = left.split(".", "-")
        val rightParts = right.split(".", "-")
        for (i in 0 until maxOf(leftParts.size, rightParts.size)) {
            val a = leftParts.getOrNull(i) ?: return -1
            val b = rightParts.getOrNull(i) ?: return 1
            val aNum = a.toIntOrNull()
            val bNum = b.toIntOrNull()
            val cmp = when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1
                bNum != null -> 1
                else -> a.compareTo(b, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    private fun hasActiveNetwork(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
