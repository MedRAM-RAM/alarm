package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.alarm.AlarmRingingActivity
import com.example.alarm.AlarmRingingService
import com.example.ui.AlarmViewModel
import com.example.ui.AppRequest
import com.example.ui.MainScreen
import com.example.ui.theme.FajrAlarmTheme
import com.example.ui.theme.Motion
import com.example.ui.theme.isDark
import com.example.update.AppUpdater

class MainActivity : ComponentActivity() {
    private var request by mutableStateOf<AppRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The page's own ground runs on under the navigation buttons. Before Android 8 they are always white, so the bar stays dark there.
        val bar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Color.TRANSPARENT else getColor(R.color.ink)
        enableEdgeToEdge(navigationBarStyle = SystemBarStyle.auto(bar, bar))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        if (savedInstanceState == null) {
            request = requestIn(intent)
            // A force-stop drops every scheduled ring; opening the app brings them back.
            (application as FajrAlarmApplication).container.rescheduleAlarms()
        }

        setContent(Motion.recomposer(this)) {
            val viewModel: AlarmViewModel = viewModel(factory = AlarmViewModel.Factory)
            // Nothing is drawn until the chosen theme is known, so it never flashes the other one.
            val prefs = viewModel.userPrefs.collectAsStateWithLifecycle().value ?: return@setContent
            LaunchedEffect(prefs.autoUpdatesEnabled) {
                if (prefs.autoUpdatesEnabled) AppUpdater.schedule(applicationContext) else AppUpdater.cancel(applicationContext)
            }
            Motion.enabled = prefs.animationsEnabled
            FajrAlarmTheme(prefs.themeMode.isDark(), prefs.look, prefs.clockFace) {
                MainScreen(viewModel, prefs, request) { request = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        request = requestIn(intent)
    }

    override fun onResume() {
        super.onResume()
        // Someone who opens the app to silence the alarm is looking for the challenge.
        if (AlarmRingingService.ringing.value != null) startActivity(Intent(this, AlarmRingingActivity::class.java))
    }

    private fun requestIn(intent: Intent?): AppRequest? =
        AppRequest.entries.firstOrNull { "com.example.${it.name}" == intent?.action }
}
