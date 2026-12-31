package com.example.alarm

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.FajrAlarmApplication
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The alarm that is ringing now. */
data class Ringing(
    val alarm: AlarmEntity,
    val isTest: Boolean = false,
    /** Labels of alarms that came due while this one was already ringing; one challenge stops them all. */
    val alsoDue: List<String> = emptyList(),
    val startedAt: Long = SystemClock.elapsedRealtime()
) {
    val canSnooze: Boolean
        get() = !isTest && (alarm.maxSnoozes == 0 || alarm.snoozeCount < alarm.maxSnoozes)

    val title: String
        get() = if (isTest) {
            "تجربة" + alarm.label.let { if (it.isBlank()) "" else " · $it" }
        } else {
            (listOf(alarm.label) + alsoDue).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                .ifBlank { "حان وقت الاستيقاظ" }
        }
}

/** Owns the sound, the vibration and the ringing state. Screens only follow [ringing]. */
class AlarmRingingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val container by lazy { (application as FajrAlarmApplication).container }
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private val tonePlayer by lazy { AlarmTonePlayer(this) }
    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }
    private var ringJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null

    // stopSelf(id) leaves the service up when another alarm was started in the meantime.
    private var latestStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            // Keeps the label, the snooze action and the banner in step with what is on screen.
            combine(_ringing, screenShown) { ringing, shown -> ringing to shown }.collect { (ringing, shown) ->
                if (ringing != null) {
                    getSystemService(NotificationManager::class.java).notify(
                        AlarmNotifications.RINGING_ID,
                        AlarmNotifications.ringing(this@AlarmRingingService, ringing, shown || ringing.isTest)
                    )
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        when (intent?.action) {
            ACTION_START_ALARM -> {
                enterForeground(quietly = screenShown.value)
                ring(
                    intent.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, -1L),
                    intent.getBooleanExtra(AlarmReceiver.EXTRA_IS_SNOOZE, false)
                )
                // If the system kills the process mid-ring, start again with the same alarm.
                return START_REDELIVER_INTENT
            }
            ACTION_TEST_ALARM -> {
                enterForeground(quietly = true)
                val draft = testAlarm
                if (_ringing.value == null && draft != null) begin(Ringing(draft, isTest = true))
            }
            ACTION_DISMISS_ALARM -> _ringing.value?.let { ringing ->
                val seconds = ((SystemClock.elapsedRealtime() - ringing.startedAt) / 1000L).toInt()
                end(ringing) { finish(it, challengeSeconds = seconds.coerceAtLeast(1)) }
            } ?: stopSelf(latestStartId)
            ACTION_SNOOZE_ALARM -> _ringing.value?.let { ringing ->
                // An old notification must never dismiss an alarm that has no snoozes left.
                if (ringing.canSnooze) end(ringing) { snooze(it.id) }
            } ?: stopSelf(latestStartId)
            else -> if (_ringing.value == null) stopSelf(latestStartId)
        }
        return START_NOT_STICKY
    }

    /** Must follow startForegroundService within seconds, so it cannot wait for the database. */
    private fun enterForeground(quietly: Boolean) {
        val notification = AlarmNotifications.ringing(this, _ringing.value, quietly)
        // The first is the type for alarm clocks: Android 15 refuses media playback right after a reboot.
        val types = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            listOf(ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            listOf(0)
        }
        types.any { runCatching { ServiceCompat.startForeground(this, AlarmNotifications.RINGING_ID, notification, it) }.isSuccess }
    }

    private fun ring(alarmId: Long, isSnooze: Boolean) {
        scope.launch {
            val alarm = runCatching { container.alarmRepository.onRinging(alarmId, isSnooze) }
                // Unreadable storage must not cost someone their morning.
                .getOrElse { AlarmEntity(id = alarmId, hour = 0, minute = 0) }
            val current = _ringing.value
            when {
                alarm == null -> if (current == null) stopSelf(latestStartId)
                current == null || current.isTest -> begin(Ringing(alarm))
                current.alarm.id != alarm.id -> {
                    _ringing.value = current.copy(alsoDue = current.alsoDue + alarm.label)
                    container.alarmRepository.finish(alarm)
                }
            }
        }
    }

    private fun begin(ringing: Ringing) {
        _ringing.value = ringing
        lastActivity = 0L
        holdWakeLock()
        requestAudioFocus()
        tonePlayer.play(ringing.alarm.getSoundPresetEnum(), volume = 0f)
        ringJob?.cancel()
        ringJob = scope.launch {
            launch { keepBuzzingWatch(ringing) }
            keepRinging(ringing.alarm)
            giveUp(ringing)
        }
        // Blocked by the system unless the app is in front; the full-screen notification covers the rest.
        runCatching {
            startActivity(
                Intent(this, AlarmRingingActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
    }

    /** Raises the sound over time and lowers it while the challenge is being worked on. */
    private suspend fun keepRinging(alarm: AlarmEntity) {
        val start = SystemClock.elapsedRealtime()
        var volume = 0f
        var vibrating = false
        while (true) {
            val now = SystemClock.elapsedRealtime()
            if (now - start > RING_LIMIT_MILLIS) return
            val solving = isSolving()
            val inCall = audioManager.mode == AudioManager.MODE_IN_CALL ||
                audioManager.mode == AudioManager.MODE_IN_COMMUNICATION
            val risen = if (alarm.gradualVolume) 0.08f + 0.92f * (now - start) / RISE_MILLIS else 1f
            val target = minOf(risen, if (inCall) 0.1f else if (solving) 0.3f else 1f)
            volume += (target - volume).coerceIn(-0.12f, 0.12f)
            tonePlayer.setVolume(volume)
            if (alarm.vibrate && vibrating == solving) {
                vibrating = !solving
                if (vibrating) vibrate() else vibrator.cancel()
            }
            delay(200L)
        }
    }

    private fun isSolving() = SystemClock.elapsedRealtime() - lastActivity < SOLVING_WINDOW_MILLIS

    /** One buzz is easily slept through, so the watch gets another for as long as nobody is solving. */
    private suspend fun keepBuzzingWatch(ringing: Ringing) {
        // Until the first unlock neither the settings nor the watch's own app can be reached.
        if (!getSystemService(UserManager::class.java).isUserUnlocked) return
        val wanted = runCatching { container.userPreferencesRepository.userPrefs.first().watchAlertsEnabled }.getOrDefault(false)
        var times = 0
        while (wanted) {
            if (!isSolving()) AlarmNotifications.buzzWatch(this, ringing, ++times)
            delay(WATCH_PAUSE_MILLIS)
        }
    }

    private fun giveUp(ringing: Ringing) {
        val snoozeAgain = ringing.canSnooze && ringing.alarm.snoozeCount < MAX_UNATTENDED_SNOOZES
        if (!snoozeAgain && !ringing.isTest) AlarmNotifications.showMissed(this, ringing.alarm, rang = true)
        end(ringing) { if (snoozeAgain) snooze(it.id) else finish(it) }
    }

    private fun end(ringing: Ringing, record: suspend AlarmRepository.(AlarmEntity) -> Unit) {
        silence()
        _ringing.value = null
        // The snooze is only safe once it reaches AlarmManager, so the CPU stays awake until then.
        val lock = wakeLock
        wakeLock = null
        container.scope.launch {
            if (!ringing.isTest) runCatching { container.alarmRepository.record(ringing.alarm) }
            lock?.takeIf { it.isHeld }?.release()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(latestStartId)
    }

    private fun silence() {
        ringJob?.cancel()
        ringJob = null
        tonePlayer.stop()
        vibrator.cancel()
        AlarmNotifications.calmWatch(this)
        abandonAudioFocus()
    }

    override fun onDestroy() {
        silence()
        wakeLock?.takeIf { it.isHeld }?.release()
        _ringing.value = null
        scope.cancel()
        super.onDestroy()
    }

    private fun holdWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FajrAlarm::Ringing")
            .apply { acquire(RING_LIMIT_MILLIS + 60_000L) }
    }

    @Suppress("DEPRECATION") // The AudioAttributes overloads are the ones available from API 24 up.
    private fun vibrate() {
        val pattern = longArrayOf(0, 600, 400, 600, 800)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), AlarmTonePlayer.ALARM_AUDIO)
        } else {
            vibrator.vibrate(pattern, 0, AlarmTonePlayer.ALARM_AUDIO)
        }
    }

    @Suppress("DEPRECATION")
    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(AlarmTonePlayer.ALARM_AUDIO)
                .build()
                .also(audioManager::requestAudioFocus)
        } else {
            audioManager.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let(audioManager::abandonAudioFocusRequest)
            focusRequest = null
        } else {
            audioManager.abandonAudioFocus(null)
        }
    }

    companion object {
        const val ACTION_START_ALARM = "com.example.alarm.ACTION_START_ALARM"
        const val ACTION_TEST_ALARM = "com.example.alarm.ACTION_TEST_ALARM"
        const val ACTION_DISMISS_ALARM = "com.example.alarm.ACTION_STOP_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.example.alarm.ACTION_SNOOZE_ALARM"

        private const val RING_LIMIT_MILLIS = 10 * 60_000L
        private const val RISE_MILLIS = 45_000f
        private const val SOLVING_WINDOW_MILLIS = 8_000L
        private const val WATCH_PAUSE_MILLIS = 10_000L

        // An "unlimited snoozes" alarm left in an empty house must not ring all day.
        private const val MAX_UNATTENDED_SNOOZES = 3

        private val _ringing = MutableStateFlow<Ringing?>(null)
        val ringing: StateFlow<Ringing?> = _ringing.asStateFlow()

        private val screenShown = MutableStateFlow(false)
        private var testAlarm: AlarmEntity? = null
        private var lastActivity = 0L

        fun setScreenShown(shown: Boolean) = screenShown.update { shown }

        /** Call on every sign that someone is awake and solving; it quiets the alarm for a moment. */
        fun onSolving() {
            lastActivity = SystemClock.elapsedRealtime()
        }

        /** Rings [alarm] as a rehearsal: nothing is scheduled, recorded or stored. */
        fun test(context: Context, alarm: AlarmEntity) {
            testAlarm = alarm
            ContextCompat.startForegroundService(
                context,
                Intent(context, AlarmRingingService::class.java).setAction(ACTION_TEST_ALARM)
            )
        }

        fun dismiss(context: Context) = send(context, ACTION_DISMISS_ALARM)

        fun snooze(context: Context) = send(context, ACTION_SNOOZE_ALARM)

        private fun send(context: Context, action: String) {
            context.startService(Intent(context, AlarmRingingService::class.java).setAction(action))
        }
    }
}
