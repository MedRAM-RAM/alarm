package com.example

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.isAutostartOff
import com.example.data.local.UserPreferencesRepository
import com.example.update.AppUpdater
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun nameFollowsThePhonesLanguage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Fajr", context.getString(R.string.app_name))
        RuntimeEnvironment.setQualifiers("ar-rSA")
        assertEquals("فجر", context.getString(R.string.app_name))
    }

    @Test
    fun autoUpdatesDefaultToEnabledAndDisableBetaWhenTurnedOff() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = UserPreferencesRepository(context)

        val initial = repository.userPrefs.first()
        assertTrue(initial.autoUpdatesEnabled)

        repository.setBetaUpdatesEnabled(true)
        assertTrue(repository.userPrefs.first().betaUpdatesEnabled)

        repository.setAutoUpdatesEnabled(false)
        val afterDisable = repository.userPrefs.first()
        assertFalse(afterDisable.autoUpdatesEnabled)
        assertFalse(afterDisable.betaUpdatesEnabled)
    }

    @Test
    fun selectBestRelease_skipsDraftsAndRespectsBetaChannel() {
        val json = """
            [
              {
                "tag_name": "v1.0.20",
                "draft": true,
                "prerelease": false,
                "assets": [{"name": "app-debug.apk", "browser_download_url": "https://example.com/draft.apk"}]
              },
              {
                "tag_name": "v1.0.19-beta.1",
                "draft": false,
                "prerelease": true,
                "assets": [{"name": "custom-release.apk", "browser_download_url": "https://example.com/beta.apk"}]
              },
              {
                "tag_name": "v1.0.18",
                "draft": false,
                "prerelease": false,
                "assets": [{"name": "app-debug.apk", "browser_download_url": "https://example.com/stable.apk"}]
              }
            ]
        """.trimIndent()

        val stableOnly = AppUpdater.selectBestRelease(json, currentVersion = "1.0.17", includePrereleases = false)
        assertNotNull(stableOnly)
        assertEquals("1.0.18", stableOnly?.version)
        assertEquals("https://example.com/stable.apk", stableOnly?.apkUrl)

        val withBeta = AppUpdater.selectBestRelease(json, currentVersion = "1.0.17", includePrereleases = true)
        assertNotNull(withBeta)
        assertEquals("1.0.19-beta.1", withBeta?.version)
        assertEquals("https://example.com/beta.apk", withBeta?.apkUrl)

        val alreadyLatest = AppUpdater.selectBestRelease(json, currentVersion = "1.0.19", includePrereleases = true)
        assertNull(alreadyLatest)
    }

    @Test
    fun autostartSwitchIsReadOnXiaomiOnly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ops = shadowOf(context.getSystemService(AppOpsManager::class.java))
        fun autostart(mode: Int) = ops.setMode(10008, Process.myUid(), context.packageName, mode)

        autostart(AppOpsManager.MODE_IGNORED)
        assertFalse(isAutostartOff(context))
        ShadowBuild.setManufacturer("Xiaomi")
        assertTrue(isAutostartOff(context))
        autostart(AppOpsManager.MODE_ALLOWED)
        assertFalse(isAutostartOff(context))
    }
}
