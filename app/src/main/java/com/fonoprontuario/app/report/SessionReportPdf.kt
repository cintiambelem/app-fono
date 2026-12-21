package com.fonoprontuario.app.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.fonoprontuario.app.R
import com.fonoprontuario.app.data.AppSettings
import com.fonoprontuario.app.domain.SessionReport
import com.fonoprontuario.app.domain.SessionStatus
import com.fonoprontuario.app.domain.formatCents
import com.fonoprontuario.app.domain.formatted
import com.fonoprontuario.app.domain.formattedTime
import com.fonoprontuario.app.ui.labelRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class SessionReportPdf(private val context: Context, private val settings: AppSettings) {

    /** Writes the PDF to a cache folder that is cleared first, so shared reports do not pile up. */
    suspend fun create(report: SessionReport): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "reports").apply {
            deleteRecursively()
            mkdirs()
        }
        val file = File(directory, context.getString(R.string.pdf_file_name, report.issuedOn.toString()))
        val document = PdfDocument()
        try {
            PageWriter(document).write(report)
            file.outputStream().use(document::writeTo)
        } finally {
            document.close()
        }
        file
    }

    private inner class PageWriter(private val document: PdfDocument) {
        private val title = textPaint(18f, bold = true)
        private val body = textPaint(11f)
        private val strong = textPaint(11f, bold = true)
        private val small = textPaint(9f, color = Color.DKGRAY)
        private val rule = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.7f }

        private var pageNumber = 0
        private lateinit var page: PdfDocument.Page
        private var y = 0f
        private val canvas: Canvas get() = page.canvas

        fun write(report: SessionReport) {
            startPage()
            writeHeader(report)
            writeSummary(report)
            writeTableHeader()
            // Only attended sessions are numbered, so the last number matches the total above.
            var attendedNumber = 0
            report.lines.forEach { line ->
                if (y > PAGE_HEIGHT - MARGIN - FOOTER_HEIGHT) {
                    finishPage()
                    startPage()
                    writeTableHeader()
                }
                val number = if (line.status == SessionStatus.ATTENDED) (++attendedNumber).toString() else "-"
                writeLine(number, line)
            }
            finishPage()
        }

        private fun writeHeader(report: SessionReport) {
            text(context.getString(R.string.pdf_title), MARGIN, title, advance = 22f)
            settings.professionalName.takeIf(String::isNotBlank)?.let { text(it, MARGIN, body) }
            y += 6f
            labelled(R.string.pdf_patient, report.patientName)
            labelled(R.string.pdf_period, report.period?.formatted() ?: context.getString(R.string.pdf_all_period))
            labelled(R.string.pdf_issued_on, report.issuedOn.formatted())
            y += 6f
        }

        private fun writeSummary(report: SessionReport) {
            labelled(R.string.pdf_attended_total, report.attendedCount.toString())
            labelled(R.string.pdf_attended_days, report.attendedDayCount.toString())
            labelled(R.string.pdf_charged_misses, report.chargedMissCount.toString())
            labelled(R.string.pdf_charged_total, formatCents(report.chargedCents))
            labelled(R.string.pdf_paid_total, formatCents(report.paidCents))
            labelled(R.string.pdf_open_total, formatCents(report.openCents), strong)
            y += 14f
        }

        private fun writeTableHeader() {
            row(
                strong,
                context.getString(R.string.pdf_column_number),
                context.getString(R.string.pdf_column_date),
                context.getString(R.string.pdf_column_time),
                context.getString(R.string.pdf_column_status),
                context.getString(R.string.pdf_column_price),
                context.getString(R.string.pdf_column_paid_on),
            )
        }

        private fun writeLine(number: String, line: SessionReport.Line) {
            row(
                body,
                number,
                line.startsAt.toLocalDate().formatted(),
                line.startsAt.formattedTime(),
                context.getString(line.status.labelRes),
                formatCents(line.chargedCents),
                line.paidOn?.formatted() ?: "-",
            )
        }

        private fun row(paint: TextPaint, vararg cells: String) {
            cells.forEachIndexed { index, cell -> canvas.drawText(cell, COLUMNS[index], y, paint) }
            canvas.drawLine(MARGIN, y + 6f, PAGE_WIDTH - MARGIN, y + 6f, rule)
            y += ROW_HEIGHT
        }

        private fun labelled(labelRes: Int, value: String, valuePaint: TextPaint = body) {
            canvas.drawText(context.getString(labelRes), MARGIN, y, strong)
            text(value, VALUE_X, valuePaint)
        }

        private fun text(value: String, x: Float, paint: TextPaint, advance: Float = LINE_HEIGHT) {
            val fitted = TextUtils.ellipsize(value, paint, PAGE_WIDTH - MARGIN - x, TextUtils.TruncateAt.END)
            canvas.drawText(fitted.toString(), x, y, paint)
            y += advance
        }

        private fun startPage() {
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            y = MARGIN + 16f
        }

        private fun finishPage() {
            val footer = context.getString(R.string.pdf_page, pageNumber)
            canvas.drawText(footer, PAGE_WIDTH - MARGIN - small.measureText(footer), PAGE_HEIGHT - MARGIN + 10f, small)
            document.finishPage(page)
        }
    }

    private companion object {
        // A4 in PostScript points.
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN = 40f
        const val VALUE_X = 200f
        const val LINE_HEIGHT = 17f
        const val ROW_HEIGHT = 20f
        const val FOOTER_HEIGHT = 20f
        val COLUMNS = floatArrayOf(MARGIN, 70f, 145f, 195f, 350f, 445f)

        fun textPaint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
    }
}
