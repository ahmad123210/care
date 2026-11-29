package com.example.reminders

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Speaks a short reminder aloud in Arabic, then releases the TTS engine. */
object SpokenReminder {
    fun speak(context: Context, text: String) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context) { status ->
            val engine = tts ?: return@TextToSpeech
            if (status != TextToSpeech.SUCCESS) {
                engine.shutdown()
                return@TextToSpeech
            }
            val res = engine.setLanguage(com.example.i18n.AppLocale.locale())
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.getDefault())
            }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { engine.shutdown() }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { engine.shutdown() }
            })
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "medicine_reminder")
        }
    }
}
