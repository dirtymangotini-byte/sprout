package com.dirtymangotini.babybook.core.exchange

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

data class PdfField(val label: String, val value: String)

data class PdfMeasurementRow(
    val label: String,
    val value: String,
    val date: String,
)

data class PdfAllergyRow(
    val allergen: String,
    val details: String,
)

data class PdfLabels(
    val measurements: String,
    val allergies: String,
    val notes: String,
)

data class PdfReport(
    val pageSize: String,
    val title: String,
    val childName: String,
    val fields: List<PdfField>,
    val labels: PdfLabels,
    val measurements: List<PdfMeasurementRow>,
    val allergies: List<PdfAllergyRow>,
    val notes: List<String>,
    val empty: String,
    val footer: String,
    val moreRecords: String,
)

/**
 * Draws the parent-held clinician summary on the phone. No network or pdf service is used.
 * The base report is limited to two pages. Each page repeats the child name and footer.
 */
object PdfExporter {
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val LETTER_WIDTH = 612
    private const val LETTER_HEIGHT = 792
    private const val MARGIN = 36f
    private const val FOOTER_RESERVE = 62f
    private const val MAX_PAGES = 2

    fun generate(report: PdfReport): ByteArray {
        val document = PdfDocument()
        val width = if (report.pageSize == "letter") LETTER_WIDTH else A4_WIDTH
        val height = if (report.pageSize == "letter") LETTER_HEIGHT else A4_HEIGHT
        val writer = Writer(document, report, width.toFloat(), height.toFloat())
        val out = ByteArrayOutputStream()
        try {
            writer.draw()
            writer.finishPage()
            document.writeTo(out)
        } finally {
            document.close()
        }
        return out.toByteArray()
    }

    private class Writer(
        private val document: PdfDocument,
        private val report: PdfReport,
        private val pageWidth: Float,
        private val pageHeight: Float,
    ) {
        private val contentWidth = pageWidth - MARGIN * 2
        private val bottom = pageHeight - FOOTER_RESERVE
        private val titlePaint = paint(20f, bold = true)
        private val childPaint = paint(14f, bold = true)
        private val sectionPaint = paint(12.5f, bold = true)
        private val bodyPaint = paint(10.5f)
        private val mutedPaint = paint(9f, color = Color.rgb(95, 88, 84))
        private val footerPaint = paint(8f, color = Color.rgb(95, 88, 84))
        private val linePaint = Paint().apply {
            color = Color.rgb(190, 182, 176)
            strokeWidth = 0.8f
        }
        private var pageNumber = 0
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y = 0f
        private var truncated = false

        fun draw() {
            startPage()
            report.fields.forEach { field ->
                val line = if (field.label.isBlank()) field.value else "${field.label}: ${field.value}"
                writeParagraph(line, bodyPaint, MARGIN, 15f)
            }
            y += 6f
            section(report.labels.measurements)
            if (report.measurements.isEmpty()) {
                writeParagraph(report.empty, mutedPaint, MARGIN, 14f)
            } else {
                report.measurements.forEach { row ->
                    writeParagraph("${row.label}: ${row.value}  (${row.date})", bodyPaint, MARGIN, 15f)
                }
            }
            y += 6f
            section(report.labels.allergies)
            if (report.allergies.isEmpty()) {
                writeParagraph(report.empty, mutedPaint, MARGIN, 14f)
            } else {
                report.allergies.forEach { row ->
                    writeParagraph("${row.allergen}: ${row.details}", bodyPaint, MARGIN, 15f)
                }
            }
            y += 6f
            section(report.labels.notes)
            if (report.notes.isEmpty()) {
                writeParagraph(report.empty, mutedPaint, MARGIN, 14f)
            } else {
                report.notes.forEachIndexed { index, note ->
                    writeParagraph("${index + 1}. $note", bodyPaint, MARGIN, 15f)
                    y += 3f
                }
            }
            if (truncated) {
                if (ensure(16f)) {
                    writeParagraph(report.moreRecords, mutedPaint, MARGIN, 13f)
                }
            }
        }

        private fun startPage() {
            if (pageNumber >= MAX_PAGES) {
                truncated = true
                return
            }
            pageNumber++
            page = document.startPage(
                PdfDocument.PageInfo.Builder(pageWidth.toInt(), pageHeight.toInt(), pageNumber).create(),
            )
            canvas = page?.canvas
            y = MARGIN
            canvas?.drawText(report.title, MARGIN, y + 16f, titlePaint)
            y += 26f
            canvas?.drawText(report.childName, MARGIN, y + 12f, childPaint)
            y += 22f
            canvas?.drawLine(MARGIN, y, pageWidth - MARGIN, y, linePaint)
            y += 14f
        }

        fun finishPage() {
            val currentPage = page ?: return
            val currentCanvas = canvas
            if (currentCanvas != null) {
                val footerLines = wrap(report.footer, footerPaint, contentWidth).take(2)
                footerLines.forEachIndexed { index, line ->
                    currentCanvas.drawText(line, MARGIN, pageHeight - 40f + index * 11f, footerPaint)
                }
            }
            document.finishPage(currentPage)
            page = null
            canvas = null
        }

        private fun section(title: String) {
            if (!ensure(24f)) return
            y += 4f
            canvas?.drawText(title, MARGIN, y + 11f, sectionPaint)
            y += 21f
        }

        private fun ensure(needed: Float): Boolean {
            if (canvas == null) {
                if (pageNumber >= MAX_PAGES) {
                    truncated = true
                    return false
                }
                startPage()
            }
            if (y + needed <= bottom) return true
            if (pageNumber >= MAX_PAGES) {
                truncated = true
                return false
            }
            finishPage()
            startPage()
            return canvas != null && y + needed <= bottom
        }

        private fun writeParagraph(text: String, paint: Paint, x: Float, lineHeight: Float) {
            wrap(text, paint, contentWidth - (x - MARGIN)).forEach { line ->
                if (!ensure(lineHeight)) return
                canvas?.drawText(line, x, y + paint.textSize, paint)
                y += lineHeight
            }
        }

        private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
            val clean = text.replace('\n', ' ').replace('\r', ' ').trim()
            if (clean.isEmpty()) return listOf("")
            val lines = mutableListOf<String>()
            var start = 0
            while (start < clean.length) {
                val count = paint.breakText(clean, start, clean.length, true, maxWidth, null).coerceAtLeast(1)
                lines += clean.substring(start, start + count).trim()
                start += count
                while (start < clean.length && clean[start] == ' ') start++
            }
            return lines
        }

        private fun paint(size: Float, bold: Boolean = false, color: Int = Color.rgb(32, 26, 23)): Paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
    }
}
