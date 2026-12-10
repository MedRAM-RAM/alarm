package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.FajrAlarmApplication
import com.example.R
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.SoundPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlarmRingingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener {
        // Keep an alarm audible even if another app changes its audio-focus state.
    }
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var volumeRampJob: Job? = null
    private var alarmStartJob: Job? = null
    private var currentAlarmId: Long = -1L
    private var currentSnoozeCount: Int = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                alarmStartJob?.cancel()
                alarmStartJob = null
                val alarmId = intent.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, currentAlarmId)
                val isTest = intent.getBooleanExtra(EXTRA_IS_TEST, false)
                if (!isTest && alarmId > 0L) clearPersistedSnoozeCount(alarmId)
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE_ALARM -> {
                alarmStartJob?.cancel()
                alarmStartJob = null
                val alarmId = intent.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, currentAlarmId)
                val snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 10)
                if (alarmId != -1L) {
                    val app = application as FajrAlarmApplication
                    app.container.alarmScheduler.scheduleSnooze(alarmId, snoozeMinutes)
                }
                stopAlarmAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START_ALARM, ACTION_TEST_ALARM -> {
                val alarmId = intent.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, -1L)
                val isTest = intent.action == ACTION_TEST_ALARM
                val isSnooze = intent.getBooleanExtra(AlarmReceiver.EXTRA_IS_SNOOZE, false)
                currentAlarmId = alarmId
                currentSnoozeCount = when {
                    isTest || alarmId <= 0L -> 0
                    isSnooze -> incrementPersistedSnoozeCount(alarmId)
                    else -> {
                        clearPersistedSnoozeCount(alarmId)
                        0
                    }
                }

                val notification = buildRingingNotification(
                    alarmId = alarmId,
                    label = "منبه فجر",
                    isTest = isTest
                )
                startForeground(NOTIFICATION_ID, notification)
                acquireWakeLock()

                alarmStartJob?.cancel()
                val snoozeCount = currentSnoozeCount
                alarmStartJob = serviceScope.launch {
                    val app = application as FajrAlarmApplication
                    val alarm = if (alarmId > 0) app.container.alarmRepository.getAlarmById(alarmId) else null
                    val label = alarm?.label?.ifBlank { "منبه الاستيقاظ" } ?: "تجربة المنبه"

                    val updatedNotification = buildRingingNotification(alarmId, label, isTest)
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(NOTIFICATION_ID, updatedNotification)

                    startAudioAndVibration(alarm)
                    launchRingingActivity(alarmId, isTest, snoozeCount)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun snoozePreferences() =
        getSharedPreferences("alarm_runtime_state", Context.MODE_PRIVATE)

    private fun snoozeCountKey(alarmId: Long) = "snooze_count_$alarmId"

    private fun incrementPersistedSnoozeCount(alarmId: Long): Int {
        val prefs = snoozePreferences()
        val next = (prefs.getInt(snoozeCountKey(alarmId), 0) + 1).coerceAtMost(100)
        prefs.edit().putInt(snoozeCountKey(alarmId), next).apply()
        return next
    }

    private fun clearPersistedSnoozeCount(alarmId: Long) {
        snoozePreferences().edit().remove(snoozeCountKey(alarmId)).apply()
    }

    private fun launchRingingActivity(alarmId: Long, isTest: Boolean, snoozeCount: Int) {
        val activityIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_IS_TEST, isTest)
            putExtra(EXTRA_SNOOZE_COUNT, snoozeCount)
        }
        startActivity(activityIntent)
    }

    private fun requestAlarmAudioFocus() {
        val manager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager = manager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attributes)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
            audioFocusRequest = request
            manager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_ALARM,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
        }
    }

    private fun abandonAlarmAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(audioFocusChangeListener)
        }
        audioManager = null
    }

    private fun startAudioAndVibration(alarm: AlarmEntity?) {
        stopAudioAndVibration()
        requestAlarmAudioFocus()

        val soundPreset = alarm?.getSoundPresetEnum() ?: SoundPreset.DEFAULT_ALARM
        val ringtoneType = when (soundPreset) {
            SoundPreset.DEFAULT_ALARM -> RingtoneManager.TYPE_ALARM
            SoundPreset.GENTLE_DAWN -> RingtoneManager.TYPE_NOTIFICATION
            SoundPreset.BRIGHT_CHIME -> RingtoneManager.TYPE_RINGTONE
            SoundPreset.DEEP_BELL -> RingtoneManager.TYPE_ALARM
        }
        val uri = RingtoneManager.getDefaultUri(ringtoneType)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        var startedMedia = false
        if (uri != null) {
            startedMedia = runCatching {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(this@AlarmRingingService, uri)
                    isLooping = true
                    prepare()
                }
                val gradual = alarm?.gradualVolume ?: true
                if (gradual) {
                    player.setVolume(0.15f, 0.15f)
                    player.start()
                    volumeRampJob = serviceScope.launch {
                        val steps = 15
                        for (i in 1..steps) {
                            delay(1000L)
                            val vol = 0.15f + (0.85f * (i / steps.toFloat()))
                            runCatching { player.setVolume(vol, vol) }
                        }
                    }
                } else {
                    player.setVolume(1.0f, 1.0f)
                    player.start()
                }
                mediaPlayer = player
                true
            }.getOrDefault(false)
        }

        if (!startedMedia) {
            volumeRampJob = serviceScope.launch {
                val fallbackPlayer = AlarmTonePlayer(this@AlarmRingingService)
                fallbackPlayer.playSynthesizedPreset(soundPreset, durationMillis = 120_000L)
                fallbackPlayer.stopPreview()
            }
        }

        if (alarm?.vibrate != false) {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator = vib
            val pattern = longArrayOf(0, 600, 400, 600, 800)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern, 0)
            }
        }
    }

    private fun stopAudioAndVibration() {
        volumeRampJob?.cancel()
        volumeRampJob = null
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        abandonAlarmAudioFocus()
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
            wakeLock = null
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "FajrAlarm::AlarmRingingWakeLock"
            ).apply {
                acquire(5 * 60 * 1000L)
            }
        }
    }

    private fun stopAlarmAndSelf() {
        stopAudioAndVibration()
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        alarmStartJob?.cancel()
        alarmStartJob = null
        stopAudioAndVibration()
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "تنبيهات المنبه",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات رنين منبه الاستيقاظ"
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildRingingNotification(
        alarmId: Long,
        label: String,
        isTest: Boolean
    ): Notification {
        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_IS_TEST, isTest)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            alarmId.toInt() + 200_000,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("منبه فجر — $label")
            .setContentText("اضغط لإكمال تحدي الاستيقاظ وإيقاف المنبه")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "fajr_alarm_ringing_channel"
        const val NOTIFICATION_ID = 9001
        const val ACTION_START_ALARM = "com.example.alarm.ACTION_START_ALARM"
        const val ACTION_TEST_ALARM = "com.example.alarm.ACTION_TEST_ALARM"
        const val ACTION_STOP_ALARM = "com.example.alarm.ACTION_STOP_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.example.alarm.ACTION_SNOOZE_ALARM"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_SNOOZE_COUNT = "extra_snooze_count"
    }
}
