package com.example.bodytemp3.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.bodytemp3.analytics.DaySlot
import com.example.bodytemp3.analytics.WellnessSnapshot
import com.example.bodytemp3.data.TemperatureRecord
import com.example.bodytemp3.nfc.TemperatureUnit
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

object ReportExporter {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun fileStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    fun buildCsvContent(recordsDesc: List<TemperatureRecord>): String {
        val sb = StringBuilder()
        sb.appendLine("TimestampISO,Date,Time,DaySlot,BodyTemp_C,BodyTemp_F,SkinTemp_C,Location,Source,BasalMorning,Tags,Note")

        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)

        for (rec in recordsDesc) {
            val d = Date(rec.timestampMillis)
            val slot = DaySlot.fromTimestamp(rec.timestampMillis).label
            val bodyC = String.format(Locale.US, "%.2f", rec.bodyTempCelsius)
            val bodyF = String.format(Locale.US, "%.2f", TemperatureUnit.FAHRENHEIT.fromCelsius(rec.bodyTempCelsius))
            val skinC = rec.skinTempCelsius?.let { String.format(Locale.US, "%.2f", it) } ?: ""
            val tags = rec.symptomTags.joinToString("; ") { it.label }
            val noteEscaped = csvEscape(rec.note)
            val tagsEscaped = csvEscape(tags)

            sb.appendLine(
                "${isoFmt.format(d)},${dateFmt.format(d)},${timeFmt.format(d)},$slot,$bodyC,$bodyF,$skinC,${rec.bodyTempLocation.displayName},${rec.source},${rec.isBasalMorning},$tagsEscaped,$noteEscaped"
            )
        }
        return sb.toString()
    }

    private fun csvEscape(raw: String): String {
        val clean = raw.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun shareCsv(context: Context, recordsDesc: List<TemperatureRecord>): Boolean {
        return try {
            val file = File(exportsDir(context), "BioTemp_History_${fileStamp()}.csv")
            file.writeText(buildCsvContent(recordsDesc), Charsets.UTF_8)
            launchShareIntent(context, file, "text/csv", "BioTemp Temperature Log (CSV)")
            true
        } catch (_: Exception) {
            false
        }
    }

    fun shareDoctorPdf(
        context: Context,
        recordsDesc: List<TemperatureRecord>,
        snapshot: WellnessSnapshot,
        unit: TemperatureUnit
    ): Boolean {
        return try {
            val file = File(exportsDir(context), "BioTemp_Doctor_Report_${fileStamp()}.pdf")
            generateDoctorPdf(file, recordsDesc, snapshot, unit)
            launchShareIntent(context, file, "application/pdf", "BioTemp Doctor Summary Report (PDF)")
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun launchShareIntent(context: Context, file: File, mimeType: String, subject: String) {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, subject).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun generateDoctorPdf(
        outputFile: File,
        recordsDesc: List<TemperatureRecord>,
        snapshot: WellnessSnapshot,
        unit: TemperatureUnit
    ) {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 10f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(21, 94, 239)
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
        }
        val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        // Top header bar
        val headerBg = Paint().apply { color = Color.rgb(13, 22, 40) }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 74f, headerBg)
        val headerTitle = Paint(titlePaint).apply { color = Color.WHITE }
        val headerSub = Paint(subtitlePaint).apply { color = Color.rgb(186, 230, 253) }
        canvas.drawText("BioTemp — Body Temperature Report", margin, 36f, headerTitle)
        val generatedDate = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("Generated: $generatedDate  |  Total Saved Readings: ${recordsDesc.size}", margin, 56f, headerSub)

        var y = 96f

        // Summary KPI grid
        canvas.drawText("PERSONAL SUMMARY & TRENDS", margin, y, sectionPaint)
        y += 10f
        val boxRect = RectF(margin, y, pageWidth - margin, y + 84f)
        canvas.drawRoundRect(boxRect, 8f, 8f, boxBgPaint)
        canvas.drawRoundRect(boxRect, 8f, 8f, borderPaint)

        val baselineStr = snapshot.baseline.baselineCelsius?.let { unit.format(it, 2) } ?: "Not enough data"
        val latestStr = snapshot.baseline.latestCelsius?.let { unit.format(it, 2) } ?: "—"
        val minStr = recordsDesc.minOfOrNull { it.bodyTempCelsius }?.let { unit.format(it, 2) } ?: "—"
        val maxStr = recordsDesc.maxOfOrNull { it.bodyTempCelsius }?.let { unit.format(it, 2) } ?: "—"

        val col1 = margin + 12f
        val col2 = margin + 185f
        val col3 = margin + 355f

        canvas.drawText("Personal Baseline:", col1, y + 20f, mutedPaint)
        canvas.drawText(baselineStr, col1, y + 34f, boldBodyPaint)
        canvas.drawText("Latest Reading:", col2, y + 20f, mutedPaint)
        canvas.drawText(latestStr, col2, y + 34f, boldBodyPaint)
        canvas.drawText("Min / Max:", col3, y + 20f, mutedPaint)
        canvas.drawText("$minStr / $maxStr", col3, y + 34f, boldBodyPaint)

        val amStr = snapshot.circadian.morningAvgCelsius?.let { unit.format(it, 1) } ?: "—"
        val midStr = snapshot.circadian.afternoonAvgCelsius?.let { unit.format(it, 1) } ?: "—"
        val pmStr = snapshot.circadian.eveningAvgCelsius?.let { unit.format(it, 1) } ?: "—"

        canvas.drawText("Circadian (AM / Mid / PM):", col1, y + 56f, mutedPaint)
        canvas.drawText("$amStr / $midStr / $pmStr", col1, y + 70f, boldBodyPaint)
        canvas.drawText("Fever & Recovery:", col2, y + 56f, mutedPaint)
        canvas.drawText(snapshot.feverRecovery.headline.take(36), col2, y + 70f, boldBodyPaint)

        y += 104f

        // Vector Trend Chart (last 30 readings)
        val chartRecordsAsc = recordsDesc.take(30).asReversed()
        if (chartRecordsAsc.size >= 2) {
            canvas.drawText("TEMPERATURE TREND DIAGRAM (${unit.symbol})", margin, y, sectionPaint)
            y += 10f
            val chartRect = RectF(margin, y, pageWidth - margin, y + 145f)
            canvas.drawRoundRect(chartRect, 8f, 8f, boxBgPaint)
            canvas.drawRoundRect(chartRect, 8f, 8f, borderPaint)
            drawPdfChart(canvas, chartRect, chartRecordsAsc, unit)
            y += 164f
        }

        // Timestamped Log Table
        canvas.drawText("RECENT TIMESTAMPED READINGS", margin, y, sectionPaint)
        y += 14f

        val tDateX = margin
        val tSlotX = margin + 96f
        val tTempX = margin + 150f
        val tAltX = margin + 208f
        val tLocX = margin + 262f
        val tTagsX = margin + 322f

        canvas.drawText("Date / Time", tDateX, y, boldBodyPaint)
        canvas.drawText("Slot", tSlotX, y, boldBodyPaint)
        canvas.drawText("Primary", tTempX, y, boldBodyPaint)
        canvas.drawText("Alt", tAltX, y, boldBodyPaint)
        canvas.drawText("Site", tLocX, y, boldBodyPaint)
        canvas.drawText("Tags & Notes", tTagsX, y, boldBodyPaint)
        y += 6f
        canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
        y += 13f

        val rowFmt = SimpleDateFormat("MM/dd HH:mm", Locale.US)
        val altUnit = if (unit == TemperatureUnit.CELSIUS) TemperatureUnit.FAHRENHEIT else TemperatureUnit.CELSIUS

        for (rec in recordsDesc) {
            if (y > pageHeight - 52f) break
            val slot = DaySlot.fromTimestamp(rec.timestampMillis).shortLabel
            val tagsList = rec.symptomTags.map { it.label }.toMutableList()
            if (rec.isBasalMorning) tagsList.add(0, "Basal")
            val combinedInfo = buildString {
                if (tagsList.isNotEmpty()) append(tagsList.joinToString(", "))
                if (rec.note.isNotBlank()) {
                    if (isNotEmpty()) append(" — ")
                    append(rec.note)
                }
            }.ifBlank { "—" }

            canvas.drawText(rowFmt.format(Date(rec.timestampMillis)), tDateX, y, bodyPaint)
            canvas.drawText(slot, tSlotX, y, bodyPaint)
            canvas.drawText(unit.format(rec.bodyTempCelsius, 2), tTempX, y, boldBodyPaint)
            canvas.drawText(altUnit.format(rec.bodyTempCelsius, 1), tAltX, y, mutedPaint)
            canvas.drawText(rec.bodyTempLocation.displayName, tLocX, y, bodyPaint)
            canvas.drawText(combinedInfo.take(38), tTagsX, y, bodyPaint)
            y += 15f
        }

        // Non-diagnostic footer disclaimer
        canvas.drawLine(margin, pageHeight - 38f, pageWidth - margin, pageHeight - 38f, borderPaint)
        canvas.drawText(
            "Disclaimer: BioTemp logs personal temperature trends for wellness awareness and clinician review. Not a medical diagnostic device.",
            margin,
            pageHeight - 22f,
            mutedPaint
        )

        pdf.finishPage(page)
        FileOutputStream(outputFile).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
    }

    private fun drawPdfChart(
        canvas: android.graphics.Canvas,
        rect: RectF,
        recordsAsc: List<TemperatureRecord>,
        unit: TemperatureUnit
    ) {
        val values = recordsAsc.map { unit.fromCelsius(it.bodyTempCelsius) }
        val normalLow = unit.fromCelsius(36.5f)
        val normalHigh = unit.fromCelsius(37.5f)
        val step = if (unit == TemperatureUnit.CELSIUS) 0.5f else 1.0f
        val yMin = floor((minOf(values.min(), normalLow) - step) / step) * step
        val yMax = ceil((maxOf(values.max(), normalHigh) + step) / step) * step
        val ySpan = (yMax - yMin).coerceAtLeast(step * 2f)

        val left = rect.left + 42f
        val right = rect.right - 16f
        val top = rect.top + 14f
        val bottom = rect.bottom - 22f
        val plotW = (right - left).coerceAtLeast(1f)
        val plotH = (bottom - top).coerceAtLeast(1f)

        fun yFor(v: Float): Float {
            val norm = ((v - yMin) / ySpan).coerceIn(0f, 1f)
            return top + plotH * (1f - norm)
        }

        val bandPaint = Paint().apply { color = Color.argb(30, 21, 94, 239) }
        canvas.drawRect(left, yFor(normalHigh), right, yFor(normalLow), bandPaint)

        val gridPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8f
        }
        for (i in 0..3) {
            val frac = i / 3f
            val yPos = top + plotH * frac
            val tickVal = yMax - (yMax - yMin) * frac
            canvas.drawLine(left, yPos, right, yPos, gridPaint)
            canvas.drawText(String.format(Locale.US, "%.1f°", tickVal), rect.left + 6f, yPos + 3f, labelPaint)
        }

        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 165, 233)
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(5f, 5f), 0f)
        }
        val midY = yFor(unit.fromCelsius(37.0f))
        canvas.drawLine(left, midY, right, midY, dashPaint)

        val minT = recordsAsc.first().timestampMillis
        val maxT = recordsAsc.last().timestampMillis
        val tSpan = maxT - minT

        val pts = recordsAsc.mapIndexed { idx, rec ->
            val xFrac = if (tSpan > 0L) {
                (rec.timestampMillis - minT).toFloat() / tSpan.toFloat()
            } else {
                idx.toFloat() / recordsAsc.lastIndex.toFloat()
            }
            (left + plotW * xFrac) to yFor(values[idx])
        }

        val path = Path().apply {
            moveTo(pts.first().first, pts.first().second)
            for (i in 0 until pts.lastIndex) {
                val (x0, y0) = pts[i]
                val (x1, y1) = pts[i + 1]
                val midX = (x0 + x1) / 2f
                cubicTo(midX, y0, midX, y1, x1, y1)
            }
        }

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(21, 94, 239)
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(path, linePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 165, 233)
            style = Paint.Style.FILL
        }
        pts.forEach { (px, py) ->
            canvas.drawCircle(px, py, 2.8f, dotPaint)
        }

        val axisFmt = SimpleDateFormat("MMM d", Locale.US)
        canvas.drawText(axisFmt.format(Date(minT)), left, rect.bottom - 6f, labelPaint)
        canvas.drawText(axisFmt.format(Date(maxT)), right - 30f, rect.bottom - 6f, labelPaint)
    }
}
