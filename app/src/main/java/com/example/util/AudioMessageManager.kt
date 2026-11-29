package com.example.util

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import com.example.i18n.str
import com.example.R

/**
 * Handles Audio Recording for voice messages, Media Player playback,
 * and Text-To-Speech for automatic Arabic announcements (medicine reminders, requests).
 */
class AudioMessageManager(private val context: Context) : TextToSpeech.OnInitListener {

    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var isRecording = false

    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    init {
        try {
            tts = TextToSpeech(context, this)
        } catch (e: Exception) {
            Log.e("AudioMessageManager", "Could not init TextToSpeech", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val arLocale = com.example.i18n.AppLocale.locale()
            val result = tts?.setLanguage(arLocale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.getDefault())
            }
            isTtsReady = true
        }
    }

    /**
     * Speaks Arabic notification aloud automatically (e.g. medicine or alert).
     */
    fun speakAloud(text: String) {
        if (!isTtsReady || text.isBlank()) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "CARE_SPEECH_ID")
        } catch (e: Exception) {
            Log.e("AudioMessageManager", "Error in speakAloud", e)
        }
    }

    /**
     * Starts recording a voice message.
     */
    fun startVoiceRecording(): Result<Unit> {
        return try {
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            currentRecordingFile = file

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(64000)
            recorder.setAudioSamplingRate(22050)
            recorder.setOutputFile(file.absolutePath)
            recorder.prepare()
            recorder.start()

            mediaRecorder = recorder
            isRecording = true
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AudioMessageManager", "Failed to start voice recording", e)
            isRecording = false
            Result.failure(e)
        }
    }

    /**
     * Stops recording and returns Base64 audio payload.
     */
    fun stopVoiceRecording(): Result<Pair<String, Int>> {
        if (!isRecording || mediaRecorder == null || currentRecordingFile == null) {
            return Result.failure(Exception(str(R.string.no_active_recording)))
        }

        return try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
            mediaRecorder = null
            isRecording = false

            val file = currentRecordingFile!!
            val bytes = FileInputStream(file).use { it.readBytes() }
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val durationSeconds = (bytes.size / 8000).coerceAtLeast(1)

            Result.success(Pair(base64, durationSeconds))
        } catch (e: Exception) {
            Log.e("AudioMessageManager", "Error stopping voice recording", e)
            isRecording = false
            mediaRecorder = null
            Result.failure(e)
        }
    }

    /**
     * Plays a voice message from a Base64 string.
     */
    fun playVoiceMessage(base64: String, onComplete: () -> Unit = {}) {
        try {
            stopPlaying()
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val tempFile = File.createTempFile("play_", ".m4a", context.cacheDir)
            FileOutputStream(tempFile).use { it.write(bytes) }

            val player = MediaPlayer()
            player.setDataSource(tempFile.absolutePath)
            player.prepare()
            player.setOnCompletionListener {
                stopPlaying()
                tempFile.delete()
                onComplete()
            }
            player.start()
            mediaPlayer = player
        } catch (e: Exception) {
            Log.e("AudioMessageManager", "Error playing voice message", e)
            onComplete()
        }
    }

    /** Streams a voice message stored in Firebase Storage. */
    fun playVoiceUrl(url: String, onComplete: () -> Unit = {}) {
        try {
            stopPlaying()
            val player = MediaPlayer()
            player.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(url)
            player.setOnPreparedListener { it.start() }
            player.setOnCompletionListener {
                stopPlaying()
                onComplete()
            }
            player.setOnErrorListener { _, _, _ ->
                stopPlaying()
                onComplete()
                true
            }
            player.prepareAsync()
            mediaPlayer = player
        } catch (e: Exception) {
            Log.e("AudioMessageManager", "Error streaming voice message", e)
            onComplete()
        }
    }

    /** Plays whichever copy of the audio a message carries. */
    fun playAudio(base64: String?, url: String?, onComplete: () -> Unit = {}) {
        when {
            !url.isNullOrBlank() -> playVoiceUrl(url, onComplete)
            !base64.isNullOrBlank() -> playVoiceMessage(base64, onComplete)
            else -> onComplete()
        }
    }

    fun stopPlaying() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (_: Exception) {}
    }

    fun cleanup() {
        stopPlaying()
        if (isRecording) {
            try { mediaRecorder?.stop() } catch (_: Exception) {}
            try { mediaRecorder?.release() } catch (_: Exception) {}
        }
        try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {}
    }
}
