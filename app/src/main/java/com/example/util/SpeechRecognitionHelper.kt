package com.example.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.data.model.QuickRequestType
import java.util.Locale

/**
 * Speech Recognition Helper for voice command triggers (e.g. saying "مساعدة", "ماء", "دواء").
 */
class SpeechRecognitionHelper(
    private val context: Context,
    private val onCommandRecognized: (QuickRequestType) -> Unit
) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.w("SpeechHelper", "Speech recognition not available on device")
            return
        }

        try {
            stopListening()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { isListening = true }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { isListening = false }
                override fun onError(error: Int) { isListening = false }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return
                    val spoken = matches.joinToString(" ").lowercase()

                    when {
                        spoken.contains("مساعدة") || spoken.contains("نجدة") || spoken.contains("الحقني") || spoken.contains("طوارئ") -> {
                            onCommandRecognized(QuickRequestType.SOS)
                        }
                        spoken.contains("ماء") || spoken.contains("عطشان") || spoken.contains("شرب") || spoken.contains("ميه") -> {
                            onCommandRecognized(QuickRequestType.WATER)
                        }
                        spoken.contains("حمام") || spoken.contains("تواليت") || spoken.contains("دورة") -> {
                            onCommandRecognized(QuickRequestType.BATHROOM)
                        }
                        spoken.contains("دواء") || spoken.contains("علاج") || spoken.contains("ألم") || spoken.contains("وجع") -> {
                            onCommandRecognized(QuickRequestType.MEDICINE)
                        }
                        spoken.contains("تلفزيون") || spoken.contains("تلفاز") -> {
                            onCommandRecognized(QuickRequestType.TV)
                        }
                        spoken.contains("أكل") || spoken.contains("طعام") || spoken.contains("جائع") -> {
                            onCommandRecognized(QuickRequestType.FOOD)
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            recognizer.startListening(intent)
            speechRecognizer = recognizer
        } catch (e: Exception) {
            Log.e("SpeechHelper", "Error starting speech recognition", e)
            isListening = false
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
            speechRecognizer = null
            isListening = false
        } catch (_: Exception) {}
    }
}
