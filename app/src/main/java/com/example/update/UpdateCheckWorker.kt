package com.example.update

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.FajrAlarmApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class UpdateCheckWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val isManual = inputData.getBoolean(KEY_IS_MANUAL, false)
        val prefs = (applicationContext as FajrAlarmApplication).container.userPreferencesRepository.userPrefs.first()
        if (!isManual && !prefs.autoUpdatesEnabled) return@withContext Result.success()

        try {
            val releases = open(RELEASES).use { it.reader().readText() }
            val newest = AppUpdater.selectBestRelease(releases, BuildConfig.VERSION_NAME, prefs.betaUpdatesEnabled)
            AppUpdater.onChecked(applicationContext)
            if (newest == null) {
                AppUpdater.forgetUpdate(applicationContext)
            } else {
                AppUpdater.fetch(applicationContext, newest, overMetered = isManual) { downloadHere(newest.apkUrl, it) }
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            AppUpdater.fail(applicationContext, (e as? Refused)?.message ?: "تعذر الاتصال بخادم التحديثات")
            if (isManual) Result.failure() else Result.retry()
        }
    }

    private class Refused(message: String) : IOException(message)

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).run {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("Accept", if (url == RELEASES) "application/vnd.github+json" else "*/*")
        setRequestProperty("User-Agent", "FajrAlarm-Updater/${BuildConfig.VERSION_NAME}")
        when (responseCode) {
            in 200..299 -> inputStream
            403, 429 -> throw Refused("الخادم مشغول، حاول بعد قليل")
            else -> throw Refused("تعذر التحقق من التحديثات (رمز $responseCode)")
        }
    }

    /** Under another name until complete, so half a file is never offered for installation. */
    private fun downloadHere(url: String, target: File) {
        val part = File("${target.path}.part")
        open(url).use { input -> part.outputStream().use(input::copyTo) }
        if (!part.renameTo(target)) throw IOException("rename")
    }

    companion object {
        const val KEY_IS_MANUAL = "is_manual"
        private const val RELEASES = "https://api.github.com/repos/MedRAM-RAM/alarm/releases?per_page=30"
    }
}
