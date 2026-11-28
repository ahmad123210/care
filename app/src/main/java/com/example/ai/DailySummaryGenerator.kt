package com.example.ai

import com.example.data.model.CareDevice
import com.example.data.model.CareLogEntry
import com.example.data.model.MedicineSchedule
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes a short Arabic daily report for the caregiver with Gemini (Firebase AI Logic).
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
            return Result.success("لا توجد أحداث مسجلة اليوم بعد.")
        }

        val time = SimpleDateFormat("HH:mm", Locale.US)
        val events = today.takeLast(200).joinToString("\n") {
            "${time.format(Date(it.timestamp))} [${it.eventType}] ${it.title} ${it.details}".trim()
        }
        val meds = medicines.joinToString("\n") {
            "${it.formattedTime} ${it.name} ${it.dosage}: ${if (it.isTakenToday) "تم" else "لم يُؤكَّد"}"
        }
        val who = if (device.mode == com.example.data.model.CareMode.CHILD) "طفل" else "مريض أو كبير سن"

        val prompt = """
            أنت مساعد رعاية. اكتب ملخصاً يومياً قصيراً بالعربية لراعٍ يتابع $who اسمه "${device.effectiveDisplayName}".
            اعتمد فقط على السجل أدناه ولا تخترع معلومات ولا تقدم تشخيصاً طبياً.
            الصيغة: 3 إلى 6 نقاط قصيرة، ثم سطر "يحتاج انتباهك:" إن وُجد ما يستدعي المتابعة (سقوط، نداء عاجل، دواء لم يُؤخذ، بكاء متكرر، انقطاع).
            قدّر فترات الهدوء الطويلة (مثل النوم) من غياب الأحداث بحذر واذكر أنها تقديرية.

            سجل اليوم:
            $events

            الأدوية:
            ${meds.ifBlank { "لا يوجد" }}
        """.trimIndent()

        return try {
            val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(MODEL)
            val text = model.generateContent(prompt).text?.trim()
            if (text.isNullOrBlank()) Result.failure(Exception("لم يُرجع النموذج نصاً")) else Result.success(text)
        } catch (e: Exception) {
            Result.failure(Exception("تعذر إنشاء الملخص: ${e.localizedMessage}", e))
        }
    }
}
