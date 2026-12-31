package com.example.alarm

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.FajrAlarmApplication
import com.example.data.local.ClockFace
import com.example.data.local.Look
import com.example.data.local.UserPrefsState
import com.example.ui.screens.RingingScreen
import com.example.ui.theme.FajrAlarmTheme
import com.example.ui.theme.Ground
import com.example.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf

/** Shows whatever [AlarmRingingService] is ringing, over the lock screen, until it is solved or snoozed. */
class AlarmRingingActivity : ComponentActivity() {
    // The stop button in the notification goes straight to this ring's challenge, even if
    // the full-screen intent already opened the activity. A new ring starts with both choices.
    private var challengeFor by mutableLongStateOf(-1L)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        challengeFor = intent.getLongExtra(EXTRA_CHALLENGE_FOR, challengeFor)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong(EXTRA_CHALLENGE_FOR, challengeFor)
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        challengeFor = savedInstanceState?.getLong(EXTRA_CHALLENGE_FOR, -1L)
            ?: intent.getLongExtra(EXTRA_CHALLENGE_FOR, -1L)
        showOverLockScreen()
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        volumeControlStream = AudioManager.STREAM_ALARM
        // Back is no way out of an alarm, only out of a rehearsal.
        onBackPressedDispatcher.addCallback(this) {
            if (AlarmRingingService.ringing.value?.isTest != false) leave()
        }

        // Settings are encrypted until the first unlock after a reboot; the alarm must ring regardless.
        val unlocked = getSystemService(UserManager::class.java).isUserUnlocked
        val prefsFlow = if (unlocked) {
            (application as FajrAlarmApplication).container.userPreferencesRepository.userPrefs
        } else {
            flowOf(UserPrefsState())
        }

        setContent(Motion.recomposer(this)) {
            val prefs by prefsFlow.collectAsStateWithLifecycle(null)
            val current by AlarmRingingService.ringing.collectAsStateWithLifecycle()
            // Outlives the ringing itself, for the greeting after the last answer.
            var shown by remember { mutableStateOf<Ringing?>(null) }
            var solved by remember { mutableStateOf(false) }
            LaunchedEffect(current) {
                val now = current ?: return@LaunchedEffect
                if (now.startedAt != shown?.startedAt) solved = false
                shown = now
            }
            LaunchedEffect(current == null, solved) {
                if (current != null || solved) return@LaunchedEffect
                // The system may open this screen a moment before the service has read the alarm.
                if (shown == null) delay(3_000)
                finish()
            }
            prefs?.let { Motion.enabled = it.animationsEnabled }
            FajrAlarmTheme(darkTheme = true, prefs?.look ?: Look.MONO, prefs?.clockFace ?: ClockFace.TICKS) {
                Ground(Modifier.fillMaxSize()) {
                    val ringing = shown
                    val language = prefs?.wordLanguage
                    if (ringing != null && language != null) {
                        key(ringing.startedAt) {
                            RingingScreen(
                                ringing, language,
                                showChallenge = challengeFor == ringing.startedAt || ringing.isTest,
                                onStopRequest = { challengeFor = ringing.startedAt },
                                onSolved = {
                                    solved = true
                                    AlarmRingingService.dismiss(this@AlarmRingingActivity)
                                },
                                onSnooze = { AlarmRingingService.snooze(this@AlarmRingingActivity) },
                                onDone = ::leave
                            )
                        }
                    }
                }
            }
        }
    }

    /** After the greeting, or out of a rehearsal. */
    private fun leave() {
        if (AlarmRingingService.ringing.value?.isTest == true) AlarmRingingService.dismiss(this)
        finish()
    }

    override fun onStart() {
        super.onStart()
        AlarmRingingService.setScreenShown(true)
    }

    override fun onStop() {
        AlarmRingingService.setScreenShown(false)
        super.onStop()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        AlarmRingingService.onSolving()
    }

    /** Half asleep, the volume keys are the first thing a hand finds. */
    @SuppressLint("RestrictedApi") // Public in Activity; only the androidx class in between hides it.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val isVolume = event.keyCode in setOf(
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE
        )
        if (isVolume && AlarmRingingService.ringing.value?.isTest == false) return true
        return super.dispatchKeyEvent(event)
    }

    private fun showOverLockScreen() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // From 8.1 on the manifest says it.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    companion object {
        const val EXTRA_CHALLENGE_FOR = "com.example.alarm.CHALLENGE_FOR"
    }
}
