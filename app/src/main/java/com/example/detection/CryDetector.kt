package com.example.detection

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.audio.audioclassifier.AudioClassifier
import com.google.mediapipe.tasks.audio.core.RunningMode
import com.google.mediapipe.tasks.components.containers.AudioData
import com.google.mediapipe.tasks.core.BaseOptions
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * On-device baby-cry detection with Google's YAMNet sound classifier (MediaPipe).
 * Audio never leaves the phone; only the "crying" result is shared.
 *
 * The model (~4 MB) is downloaded once on first use and kept in app storage.
 */
class CryDetector(private val context: Context) {

    private var classifier: AudioClassifier? = null
    private val buffer = FloatArray(SAMPLE_RATE) // ~1 s
    private var filled = 0

    /** Downloads the model if needed and loads it. Safe to call off the main thread. */
    fun prepare(): Boolean {
        if (classifier != null) return true
        return try {
            val model = ensureModel() ?: return false
            val options = AudioClassifier.AudioClassifierOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(model.absolutePath).build())
                .setRunningMode(RunningMode.AUDIO_CLIPS)
                .setMaxResults(5)
                .setScoreThreshold(0.1f)
                .build()
            classifier = AudioClassifier.createFromOptions(context, options)
            true
        } catch (e: Throwable) {
            Log.w(TAG, "Cry detection unavailable: ${e.message}")
            false
        }
    }

    /**
     * Feeds PCM16 mono samples recorded at [SAMPLE_RATE]. Returns the crying score (0..1)
     * each time a full one-second window has been classified, otherwise null.
     */
    fun feed(samples: ShortArray, count: Int): Float? {
        val c = classifier ?: return null
        var result: Float? = null
        var i = 0
        while (i < count) {
            val n = minOf(count - i, buffer.size - filled)
            for (k in 0 until n) buffer[filled + k] = samples[i + k] / 32768f
            filled += n
            i += n
            if (filled == buffer.size) {
                result = classify(c)
                filled = 0
            }
        }
        return result
    }

    private fun classify(c: AudioClassifier): Float {
        return try {
            val data = AudioData.create(
                AudioData.AudioDataFormat.builder().setNumOfChannels(1).setSampleRate(SAMPLE_RATE.toFloat()).build(),
                buffer.size
            )
            data.load(buffer)
            val res = c.classify(data)
            res.classificationResults().flatMap { r ->
                r.classifications().flatMap { it.categories() }
            }.filter { it.categoryName() in CRY_LABELS }
                .maxOfOrNull { it.score() } ?: 0f
        } catch (e: Throwable) {
            Log.w(TAG, "Classification failed: ${e.message}")
            0f
        }
    }

    private fun ensureModel(): File? {
        val file = File(context.filesDir, MODEL_FILE)
        if (file.exists() && file.length() > 1_000_000L) return file
        return try {
            val tmp = File(context.cacheDir, "$MODEL_FILE.part")
            val conn = URL(MODEL_URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            conn.disconnect()
            if (tmp.length() < 1_000_000L || !tmp.renameTo(file)) null else file
        } catch (e: Exception) {
            Log.w(TAG, "Model download failed: ${e.message}")
            null
        }
    }

    fun close() {
        try { classifier?.close() } catch (_: Throwable) {}
        classifier = null
    }

    companion object {
        private const val TAG = "CryDetector"
        const val SAMPLE_RATE = 44100
        const val CRY_THRESHOLD = 0.35f
        private const val MODEL_FILE = "yamnet.tflite"
        private const val MODEL_URL =
            "https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/1/yamnet.tflite"
        private val CRY_LABELS = setOf("Baby cry, infant cry", "Crying, sobbing", "Whimper")
    }
}
