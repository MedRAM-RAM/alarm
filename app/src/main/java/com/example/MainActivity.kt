package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.UserPrefsState
import com.example.ui.AlarmViewModel
import com.example.ui.MainScreen
import com.example.ui.theme.FajrAlarmTheme
import com.example.update.AppUpdater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FajrAlarmApplication

        setContent {
            val prefs by app.container.userPreferencesRepository.userPrefs
                .collectAsStateWithLifecycle(initialValue = UserPrefsState())
            val viewModel: AlarmViewModel = viewModel(factory = AlarmViewModel.Factory)

            LaunchedEffect(prefs.autoUpdatesEnabled) {
                if (prefs.autoUpdatesEnabled) AppUpdater.schedule(this@MainActivity)
                else AppUpdater.cancel(this@MainActivity)
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                FajrAlarmTheme(darkTheme = prefs.isDarkTheme) {
                    MainScreen(viewModel = viewModel)
                }
            }
        }
    }
}
