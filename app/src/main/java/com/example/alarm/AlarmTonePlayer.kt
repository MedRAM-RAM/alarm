package com.example.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.PowerManager
import android.provider.Settings
import com.example.data.local.SoundPreset

/** Loops a tone on the alarm stream, for the ringing service and for previews in the editor. */
class AlarmTonePlayer(private val context: Context) {

    private var player: MediaPlayer? = null

    fun play(preset: SoundPreset, volume: Float = 1f) {
        stop()
        // The phone's own tone can be missing or unreadable, a packaged one cannot.
        player = (open(preset) ?: open(SoundPreset.ALERT))?.apply {
            isLooping = true
            setVolume(volume, volume)
            setOnErrorListener { _, _, _ ->
                if (preset != SoundPreset.ALERT) play(SoundPreset.ALERT, volume)
                true
            }
            start()
        }
    }

    fun setVolume(volume: Float) {
        runCatching { player?.setVolume(volume, volume) }
    }

    fun stop() {
        runCatching { player?.release() }
        player = null
    }

    private fun open(preset: SoundPreset): MediaPlayer? {
        val candidate = MediaPlayer()
        return runCatching {
            candidate.setAudioAttributes(ALARM_AUDIO)
            candidate.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            if (preset.res == 0) {
                candidate.setDataSource(context, Settings.System.DEFAULT_ALARM_ALERT_URI)
            } else {
                context.resources.openRawResourceFd(preset.res).use(candidate::setDataSource)
            }
            candidate.prepare()
            candidate
        }.onFailure { candidate.release() }.getOrNull()
    }

    companion object {
        val ALARM_AUDIO: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
