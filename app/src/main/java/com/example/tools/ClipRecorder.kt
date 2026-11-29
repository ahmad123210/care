package com.example.tools

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Records a short, small audio clip (AAC, 16 kHz mono, 24 kbps: about 3 KB per second) so it
 * fits inline in Firestore when Firebase Storage is not available. Used for "Listen for
 * 15 seconds", which works on any network, unlike a live WebRTC call that can be blocked
 * by mobile carriers without a TURN server.
 */
object ClipRecorder {
    /** Returns base64 AAC audio, or null if the microphone could not be used. */
    suspend fun record(context: Context, seconds: Int): String? = withContext(Dispatchers.IO) {
        val file = File(context.cacheDir, "listen_clip.m4a")
        val recorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioChannels(1)
            recorder.setAudioSamplingRate(16_000)
            recorder.setAudioEncodingBitRate(24_000)
            recorder.setOutputFile(file.absolutePath)
            recorder.prepare()
            recorder.start()
            delay(seconds * 1000L)
            recorder.stop()
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        } catch (e: Exception) {
            android.util.Log.w("ClipRecorder", "Recording failed: ${e.message}")
            null
        } finally {
            try { recorder.release() } catch (_: Exception) {}
            file.delete()
        }
    }
}
