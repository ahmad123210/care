package com.example.report

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.CareDevice
import com.example.data.model.CareLogEntry
import com.example.data.model.MedicineSchedule
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.i18n.str
import com.example.R

/** Builds a PDF of the last 7 days of events and the medicine schedule, to share with a doctor. */
object CareReportPdf {

    private const val PAGE_W = 595 // A4 at 72 dpi
    private const val PAGE_H = 842
    private const val MARGIN = 40

    fun build(context: Context, device: CareDevice, logs: List<CareLogEntry>, medicines: List<MedicineSchedule>): File {
        val since = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        val dateFmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
        val lines = mutableListOf<Pair<String, Boolean>>() // text, isHeading
        lines += str(R.string.pdf_title, device.effectiveDisplayName) to true
        lines += str(R.string.pdf_created, dateFmt.format(Date())) to false
        lines += "" to false
        lines += str(R.string.pdf_medicines) to true
        if (medicines.isEmpty()) lines += str(R.string.none) to false
        medicines.forEach { m ->
            val last = if (m.lastTakenAt > 0) dateFmt.format(Date(m.lastTakenAt)) else "—"
            lines += str(R.string.pdf_medicine_row, m.formattedTime, m.name, m.dosage, last) to false
        }
        lines += "" to false
        val recent = logs.filter { it.timestamp >= since }.sortedByDescending { it.timestamp }
        val counts = recent.groupingBy { it.eventType }.eachCount()
        lines += str(R.string.pdf_event_summary) to true
        lines += str(R.string.pdf_counts, counts["FALL"] ?: 0, counts["REQUEST"] ?: 0, counts["CRY"] ?: 0, counts["MEDICINE_MISSED"] ?: 0) to false
        lines += "" to false
        lines += str(R.string.pdf_event_log) to true
        recent.forEach { lines += "${dateFmt.format(Date(it.timestamp))}  ${it.title}  ${it.details}" to false }

        val doc = PdfDocument()
        val body = TextPaint().apply { color = Color.BLACK; textSize = 11f; isAntiAlias = true }
        val heading = TextPaint(body).apply { textSize = 15f; typeface = Typeface.DEFAULT_BOLD }
        val width = PAGE_W - 2 * MARGIN
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
        var y = MARGIN.toFloat()

        for ((text, isHeading) in lines) {
            val layout = StaticLayout.Builder.obtain(text.ifEmpty { " " }, 0, text.ifEmpty { " " }.length, if (isHeading) heading else body, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(if (com.example.i18n.AppLocale.isArabic) TextDirectionHeuristics.FIRSTSTRONG_RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR)
                .build()
            if (y + layout.height > PAGE_H - MARGIN) {
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
                y = MARGIN.toFloat()
            }
            page.canvas.save()
            page.canvas.translate(MARGIN.toFloat(), y)
            layout.draw(page.canvas)
            page.canvas.restore()
            y += layout.height + if (isHeading) 6 else 2
        }
        doc.finishPage(page)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "care_report.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, str(R.string.pdf_share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
