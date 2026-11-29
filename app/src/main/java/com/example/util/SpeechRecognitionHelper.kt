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
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, com.example.i18n.AppLocale.locale().toLanguageTag())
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

                    COMMANDS.firstOrNull { (_, words) -> words.any { spoken.contains(it) } }
                        ?.let { (type, _) -> onCommandRecognized(type) }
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

    private companion object {
        /** Spoken keywords per request, in Arabic and English. Checked in order. */
        val COMMANDS: List<Pair<QuickRequestType, List<String>>> = listOf(
            QuickRequestType.SOS to listOf("مساعدة", "نجدة", "الحقني", "طوارئ", "help", "emergency", "sos"),
            QuickRequestType.WATER to listOf("ماء", "عطشان", "شرب", "ميه", "water", "thirsty", "drink"),
            QuickRequestType.BATHROOM to listOf("حمام", "تواليت", "دورة", "bathroom", "toilet", "restroom"),
            QuickRequestType.MEDICINE to listOf("دواء", "علاج", "ألم", "وجع", "medicine", "pain", "pill"),
            QuickRequestType.TV to listOf("تلفزيون", "تلفاز", "tv", "television"),
            QuickRequestType.FOOD to listOf("أكل", "طعام", "جائع", "food", "hungry", "eat")
        )
    }
}
