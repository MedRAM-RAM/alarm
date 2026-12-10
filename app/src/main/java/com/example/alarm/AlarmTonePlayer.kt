package com.example.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import com.example.data.local.SoundPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Plays short sound previews inside the alarm editor and provides synthesized
 * alarm chime fallback when a device lacks default system ringtone URIs.
 */
class AlarmTonePlayer(private val context: Context) {

    private var previewPlayer: MediaPlayer? = null
    private var previewToneGen: ToneGenerator? = null
    private var previewJob: Job? = null

    fun playPreview(
        preset: SoundPreset,
        scope: CoroutineScope,
        onFinished: () -> Unit = {}
    ) {
        stopPreview()
        previewJob = scope.launch(Dispatchers.Main) {
            val startedMedia = startSystemRingtonePreview(preset)
            if (!startedMedia) {
                playSynthesizedPreset(preset, durationMillis = 3500L)
            } else {
                delay(3500L)
            }
            stopPreview()
            onFinished()
        }
    }

    private fun startSystemRingtonePreview(preset: SoundPreset): Boolean {
        val type = when (preset) {
            SoundPreset.DEFAULT_ALARM -> RingtoneManager.TYPE_ALARM
            SoundPreset.GENTLE_DAWN -> RingtoneManager.TYPE_NOTIFICATION
            SoundPreset.BRIGHT_CHIME -> RingtoneManager.TYPE_RINGTONE
            SoundPreset.DEEP_BELL -> RingtoneManager.TYPE_ALARM
        }
        val uri = RingtoneManager.getDefaultUri(type)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: return false

        return runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                setVolume(0.75f, 0.75f)
                start()
            }
            previewPlayer = player
            true
        }.getOrDefault(false)
    }

    suspend fun playSynthesizedPreset(preset: SoundPreset, durationMillis: Long) {
        val toneType = when (preset) {
            SoundPreset.GENTLE_DAWN -> ToneGenerator.TONE_PROP_BEEP2
            SoundPreset.BRIGHT_CHIME -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
            SoundPreset.DEEP_BELL -> ToneGenerator.TONE_SUP_RINGTONE
            SoundPreset.DEFAULT_ALARM -> ToneGenerator.TONE_CDMA_HIGH_L
        }
        val gen = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 85) }.getOrNull() ?: return
        previewToneGen = gen
        val endAt = System.currentTimeMillis() + durationMillis
        while (kotlinx.coroutines.currentCoroutineContext().isActive && System.currentTimeMillis() < endAt) {
            runCatching { gen.startTone(toneType, 450) }
            delay(750L)
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        runCatching {
            previewPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        previewPlayer = null
        runCatching {
            previewToneGen?.stopTone()
            previewToneGen?.release()
        }
        previewToneGen = null
    }
}
