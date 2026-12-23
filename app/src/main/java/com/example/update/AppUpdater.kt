package com.example.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transformLatest
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class UpdateUiState(
    val isChecking: Boolean = false,
    /** Null when this is the newest version, or nothing was checked yet. */
    val availableVersion: String? = null,
    /** 0..100 while the update comes in, null otherwise. */
    val downloadPercent: Int? = null,
    val isWaitingForWifi: Boolean = false,
    val isReadyToInstall: Boolean = false,
    val error: String? = null,
    val lastCheckedMillis: Long? = null
)

data class ParsedRelease(
    val version: String,
    val apkUrl: String,
    val isPrerelease: Boolean
)

/** Finds, downloads and installs new versions from the project's GitHub releases. */
object AppUpdater {
    private const val PREFS = "app_update_state"
    private const val KEY_VERSION = "available_version"
    private const val KEY_DOWNLOAD_ID = "download_id"
    private const val KEY_READY_VERSION = "ready_version"
    private const val KEY_ERROR = "check_error"
    private const val KEY_LAST_CHECK = "last_check_millis"

    private const val PERIODIC_WORK = "alarm-update-check-periodic"
    private const val MANUAL_WORK = "alarm-update-check-now"
    private const val APK_TYPE = "application/vnd.android.package-archive"

    private fun state(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Safe to call on every start: a schedule that already runs keeps its rhythm. */
    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK)
    }

    fun checkNow(context: Context) {
        if (!hasActiveNetwork(context)) return fail(context, "لا يوجد اتصال بالإنترنت")
        WorkManager.getInstance(context).enqueueUniqueWork(
            MANUAL_WORK,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<UpdateCheckWorker>()
                .setInputData(workDataOf(UpdateCheckWorker.KEY_IS_MANUAL to true))
                .build()
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun uiState(context: Context): Flow<UpdateUiState> {
        val changes = callbackFlow {
            val prefs = state(context)
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(Unit) }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            trySend(Unit)
            awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        val checking = WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(MANUAL_WORK)
        return combine(changes, checking) { _, works -> works.any { !it.state.isFinished } }
            .transformLatest { isChecking ->
                while (true) {
                    val current = read(context).copy(isChecking = isChecking)
                    emit(current)
                    // DownloadManager tells its progress only when asked.
                    if (current.downloadPercent == null) break
                    delay(1_000)
                }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)
    }

    private fun read(context: Context): UpdateUiState {
        val prefs = state(context)
        val version = prefs.getString(KEY_VERSION, null)
        val download = if (version == null) null else download(context)
        val ready = version != null && file(context, version).length() > 0L &&
            (prefs.getString(KEY_READY_VERSION, null) == version || download?.status == DownloadManager.STATUS_SUCCESSFUL)
        return UpdateUiState(
            availableVersion = version,
            downloadPercent = download?.percent?.takeIf { !ready && download.isActive },
            isWaitingForWifi = !ready && download?.isWaitingForWifi == true,
            isReadyToInstall = ready,
            error = prefs.getString(KEY_ERROR, null),
            lastCheckedMillis = prefs.getLong(KEY_LAST_CHECK, 0L).takeIf { it > 0L }
        )
    }

    private class Download(val status: Int, val reason: Int, val percent: Int) {
        val isWaitingForWifi get() =
            status == DownloadManager.STATUS_PAUSED && reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI
        val isActive get() = !isWaitingForWifi &&
            status in setOf(DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED)
    }

    private fun download(context: Context): Download? {
        val id = state(context).getLong(KEY_DOWNLOAD_ID, -1L)
        if (id < 0L) return null
        return runCatching {
            context.getSystemService(DownloadManager::class.java).query(DownloadManager.Query().setFilterById(id)).use {
                if (!it.moveToFirst()) return null
                fun long(column: String) = it.getLong(it.getColumnIndexOrThrow(column))
                val total = long(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val done = long(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                Download(
                    long(DownloadManager.COLUMN_STATUS).toInt(),
                    long(DownloadManager.COLUMN_REASON).toInt(),
                    if (total > 0L) (done * 100 / total).toInt().coerceIn(0, 100) else 0
                )
            }
        }.getOrNull()
    }

    private fun file(context: Context, version: String) =
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "fajr-alarm-update-$version.apk")

    internal fun fail(context: Context, message: String) = state(context).edit {
        putString(KEY_ERROR, message)
        putLong(KEY_LAST_CHECK, System.currentTimeMillis())
    }

    internal fun onChecked(context: Context) = state(context).edit {
        remove(KEY_ERROR)
        putLong(KEY_LAST_CHECK, System.currentTimeMillis())
    }

    /** Gets [release] onto the phone; [overMetered] is true only when the user asked for it just now. */
    internal fun fetch(context: Context, release: ParsedRelease, overMetered: Boolean, fallback: (File) -> Unit) {
        val known = state(context).getString(KEY_VERSION, null) == release.version
        val before = if (known) read(context) else null
        if (before?.isReadyToInstall == true) return UpdateDownloadReceiver.showReady(context, release.version)
        if (before?.downloadPercent != null || (before?.isWaitingForWifi == true && !overMetered)) return

        forgetUpdate(context)
        val target = file(context, release.version)
        val id = runCatching {
            context.getSystemService(DownloadManager::class.java).enqueue(
                DownloadManager.Request(Uri.parse(release.apkUrl))
                    .setTitle("تحديث ${context.getString(R.string.app_name)} ${release.version}")
                    .setMimeType(APK_TYPE)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setAllowedOverMetered(overMetered)
                    .setAllowedOverRoaming(false)
                    .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, target.name)
            )
        }.getOrDefault(-1L)
        state(context).edit {
            putString(KEY_VERSION, release.version)
            putLong(KEY_DOWNLOAD_ID, id)
        }
        // DownloadManager can be switched off by the user or the maker.
        if (id < 0L && overMetered) {
            fallback(target)
            onReady(context)
        }
    }

    internal fun onDownloadFinished(context: Context, id: Long) {
        if (id != state(context).getLong(KEY_DOWNLOAD_ID, -1L)) return
        if (download(context)?.status == DownloadManager.STATUS_SUCCESSFUL) {
            onReady(context)
        } else {
            fail(context, "لم يكتمل تنزيل التحديث")
        }
    }

    private fun onReady(context: Context) {
        val version = state(context).getString(KEY_VERSION, null) ?: return
        state(context).edit { putString(KEY_READY_VERSION, version) }
        UpdateDownloadReceiver.showReady(context, version)
    }

    /** Clears the pending update and its files: it was installed, replaced or withdrawn. */
    internal fun forgetUpdate(context: Context) {
        val id = state(context).getLong(KEY_DOWNLOAD_ID, -1L)
        if (id >= 0L) runCatching { context.getSystemService(DownloadManager::class.java).remove(id) }
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?.listFiles { file -> file.name.startsWith("fajr-alarm-update-") }
            ?.forEach { it.delete() }
        state(context).edit {
            remove(KEY_VERSION)
            remove(KEY_DOWNLOAD_ID)
            remove(KEY_READY_VERSION)
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Opens the system installer, or first the page where the user allows this app to use it. */
    fun install(context: Context) {
        val intent = if (canInstallPackages(context)) {
            installIntent(context) ?: return
        } else {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        }
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    internal fun installIntent(context: Context): Intent? {
        val version = state(context).getString(KEY_VERSION, null) ?: return null
        val apk = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file(context, version))
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(apk, APK_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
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
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return true
        return manager.getNetworkCapabilities(manager.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
}
