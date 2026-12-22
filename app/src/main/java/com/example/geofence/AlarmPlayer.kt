package com.example.geofence

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.AlertSoundType
import com.example.data.VibrationPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Manages looping alarm audio (with optional volume escalation) and custom vibration patterns. */
object AlarmPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var escalationJob: Job? = null
    private var previewJob: Job? = null

    private val _ringingAlarmId = MutableStateFlow<Long?>(null)
    val ringingAlarmId: StateFlow<Long?> = _ringingAlarmId.asStateFlow()

    fun startAlarm(
        context: Context,
        alarmId: Long,
        soundType: AlertSoundType,
        vibrationPattern: VibrationPattern,
        volumePercent: Int,
        escalateVolume: Boolean,
    ) {
        stop()
        _ringingAlarmId.value = alarmId

        val appContext = context.applicationContext
        startVibration(appContext, vibrationPattern, repeat = true)

        if (soundType != AlertSoundType.SILENT_VIBRATE) {
            val uri = resolveToneUri(soundType)
            if (uri != null) {
                try {
                    val targetVolume = (volumePercent.coerceIn(10, 100) / 100f)
                    val startVolume = if (escalateVolume) (targetVolume * 0.25f).coerceAtLeast(0.1f) else targetVolume
                    val player = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build(),
                        )
                        setDataSource(appContext, uri)
                        isLooping = true
                        setVolume(startVolume, startVolume)
                        prepare()
                        start()
                    }
                    mediaPlayer = player

                    if (escalateVolume) {
                        escalationJob = scope.launch {
                            var current = startVolume
                            val step = ((targetVolume - startVolume) / 10f).coerceAtLeast(0.02f)
                            repeat(10) {
                                delay(1500L)
                                current = (current + step).coerceAtMost(targetVolume)
                                runCatching { mediaPlayer?.setVolume(current, current) }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Fallback gracefully to vibration-only if audio playback fails on device.
                }
            }
        }
    }

    fun previewSound(context: Context, soundType: AlertSoundType, volumePercent: Int) {
        stopPreview()
        if (soundType == AlertSoundType.SILENT_VIBRATE) return
        val uri = resolveToneUri(soundType) ?: return
        val appContext = context.applicationContext
        val volume = (volumePercent.coerceIn(20, 100) / 100f)
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(appContext, uri)
                isLooping = false
                setVolume(volume, volume)
                setOnCompletionListener { it.release() }
                prepare()
                start()
            }
            mediaPlayer = player
            previewJob = scope.launch {
                delay(2800L)
                stopPreview()
            }
        } catch (_: Exception) {
            stopPreview()
        }
    }

    fun previewVibration(context: Context, pattern: VibrationPattern) {
        val vib = obtainVibrator(context.applicationContext) ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(pattern.timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern.timings, -1)
            }
        } catch (_: Exception) {
            // Ignore on devices without vibrator hardware.
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        if (_ringingAlarmId.value == null) {
            releasePlayer()
        }
    }

    fun stop() {
        escalationJob?.cancel()
        escalationJob = null
        previewJob?.cancel()
        previewJob = null
        releasePlayer()
        runCatching { vibrator?.cancel() }
        vibrator = null
        _ringingAlarmId.value = null
    }

    private fun releasePlayer() {
        runCatching {
            mediaPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        mediaPlayer = null
    }

    private fun startVibration(context: Context, pattern: VibrationPattern, repeat: Boolean) {
        val vib = obtainVibrator(context) ?: return
        vibrator = vib
        try {
            val repeatIndex = if (repeat) 0 else -1
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createWaveform(pattern.timings, repeatIndex))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(pattern.timings, repeatIndex)
            }
        } catch (_: Exception) {
            // Ignore on emulator without vibration support.
        }
    }

    private fun obtainVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun resolveToneUri(soundType: AlertSoundType): Uri? {
        return when (soundType) {
            AlertSoundType.ALARM_URGENT ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            AlertSoundType.TRANSIT_BELL ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            AlertSoundType.GENTLE_CHIME ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            AlertSoundType.SILENT_VIBRATE -> null
        }
    }
}
