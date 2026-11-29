package com.example.ai

import com.example.R
import com.example.data.model.CareDevice
import com.example.i18n.AppLocale
import com.example.i18n.str
import com.example.data.model.CareLogEntry
import com.example.data.model.MedicineSchedule
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes a short daily report in the app language for the caregiver with Gemini (Firebase AI Logic).
 * Only event titles, times and medicine status are sent; no audio, photos or location.
 */
object DailySummaryGenerator {

    private const val MODEL = "gemini-2.5-flash"

    suspend fun generate(device: CareDevice, logs: List<CareLogEntry>, medicines: List<MedicineSchedule>): Result<String> {
        val dayStart = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val today = logs.filter { it.timestamp >= dayStart }.sortedBy { it.timestamp }
        if (today.isEmpty() && medicines.isEmpty()) {
            return Result.success(str(R.string.summary_no_events))
        }

        val time = SimpleDateFormat("HH:mm", Locale.US)
        val events = today.takeLast(200).joinToString("\n") {
            "${time.format(Date(it.timestamp))} [${it.eventType}] ${it.title} ${it.details}".trim()
        }
        val meds = medicines.joinToString("\n") {
            "${it.formattedTime} ${it.name} ${it.dosage}: ${if (it.isTakenToday) "taken" else "not confirmed"}"
        }
        val who = if (device.mode == com.example.data.model.CareMode.CHILD) "a child" else "a patient or older person"
        val language = if (AppLocale.isArabic) "Arabic" else "English"
        val attentionLine = str(R.string.summary_attention_line)

        // The instructions are in English; the answer is written in the app language.
        val prompt = """
            You are a care assistant. Write a short daily summary in $language for a caregiver who looks after $who named "${device.effectiveDisplayName}".
            Use only the log below. Do not invent information and do not give a medical diagnosis.
            Format: 3 to 6 short bullet points, then a line starting with "$attentionLine" if anything needs follow-up (fall, SOS call, missed medicine, repeated crying, lost connection).
            Estimate long quiet periods (such as sleep) from the absence of events carefully, and say that they are estimates.
            The log may be written in Arabic or English.

            Today's log:
            $events

            Medicines:
            ${meds.ifBlank { "none" }}
        """.trimIndent()

        return try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(MODEL)
            val text = model.generateContent(prompt).text?.trim()
            if (text.isNullOrBlank()) Result.failure(Exception(str(R.string.summary_empty))) else Result.success(text)
        } catch (e: Exception) {
            Result.failure(Exception(str(R.string.summary_failed_reason, e.localizedMessage.orEmpty()), e))
        }
    }
}
