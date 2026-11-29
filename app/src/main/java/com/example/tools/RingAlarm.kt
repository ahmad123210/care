package com.example.tools

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * "Ring the phone": a caregiver makes the care panel ring loudly for [DURATION_MS], on the
 * alarm stream so it is heard even when the ringer is on silent. Used to find a lost phone
 * or to get the person's attention. The person can stop it at any time.
 */
object RingAlarm {
    private const val TAG = "RingAlarm"
    const val DURATION_MS = 30_000L

    private val _ringing = MutableStateFlow(false)
    val ringing: StateFlow<Boolean> = _ringing.asStateFlow()

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var previousVolume = -1
    private val handler = Handler(Looper.getMainLooper())
    private val stopRunnable = Runnable { stop() }

    @Synchronized
    fun start(context: Context) {
        stop()
        val app = context.applicationContext
        try {
            val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            previousVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            audio.setStreamVolume(AudioManager.STREAM_ALARM, audio.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        } catch (e: Exception) {
            Log.w(TAG, "Could not raise alarm volume: ${e.message}")
        }
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(app, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not play alarm sound: ${e.message}")
        }
        try {
            vibrator = if (Build.VERSION.SDK_INT >= 31) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 400), 0))
        } catch (e: Exception) {
            Log.w(TAG, "Could not vibrate: ${e.message}")
        }
        _ringing.value = true
        handler.postDelayed(stopRunnable, DURATION_MS)
        restoreContext = app
    }

    private var restoreContext: Context? = null

    @Synchronized
    fun stop() {
        handler.removeCallbacks(stopRunnable)
        try { player?.stop() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
        try { vibrator?.cancel() } catch (_: Exception) {}
        vibrator = null
        restoreContext?.let { ctx ->
            if (previousVolume >= 0) {
                try {
                    (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                        .setStreamVolume(AudioManager.STREAM_ALARM, previousVolume, 0)
                } catch (_: Exception) {}
            }
        }
        previousVolume = -1
        restoreContext = null
        _ringing.value = false
    }
}
