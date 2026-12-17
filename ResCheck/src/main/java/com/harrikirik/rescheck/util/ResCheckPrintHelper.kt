package com.harrikirik.rescheck.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.harrikirik.rescheck.R
import com.harrikirik.rescheck.model.SpecEntry
import timber.log.Timber
import java.io.FileOutputStream

object ResCheckPrintHelper {

    fun printSpecs(context: Context, entries: List<SpecEntry>) {
        if (entries.isEmpty()) {
            return
        }
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = context.getString(R.string.print_job_name, Build.MODEL)
        val headerTitle = context.getString(R.string.print_document_title, Build.MODEL)
        printManager.print(jobName, SpecPrintAdapter(context, headerTitle, entries), null)
    }

    private class SpecPrintAdapter(private val context: Context, private val headerTitle: String, private val entries: List<SpecEntry>) :
        PrintDocumentAdapter() {

        private var pdfDocument: PrintedPdfDocument? = null
        private var pagesContent: List<List<PrintLine>> = emptyList()

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            pdfDocument = PrintedPdfDocument(context, newAttributes)
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }

            val pageHeightPt = (newAttributes.mediaSize?.heightMils ?: DEFAULT_HEIGHT_MILS) * MILS_TO_POINTS
            val usableHeight = (pageHeightPt - TOP_MARGIN - BOTTOM_MARGIN).coerceAtLeast(MIN_USABLE_HEIGHT)
            pagesContent = paginateLines(buildPrintLines(headerTitle, entries), usableHeight)

            val info = PrintDocumentInfo.Builder(PRINT_FILE_NAME)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pagesContent.size)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            val doc = pdfDocument
            if (doc == null) {
                callback.onWriteFailed(context.getString(R.string.err_unexpected_error))
                return
            }

            try {
                pagesContent.forEachIndexed { pageIndex, lines ->
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    if (isPageInRange(pageIndex, pages)) {
                        val page = doc.startPage(pageIndex)
                        drawPage(page, lines)
                        doc.finishPage(page)
                    }
                }
                FileOutputStream(destination.fileDescriptor).use { out ->
                    doc.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                Timber.e(e, "Failed to write PDF print output")
                callback.onWriteFailed(e.message)
            } finally {
                doc.close()
                pdfDocument = null
            }
        }

        override fun onFinish() {
            pdfDocument?.close()
            pdfDocument = null
        }

        private fun drawPage(page: PdfDocument.Page, lines: List<PrintLine>) {
            val canvas = page.canvas
            val maxWidth = page.info.pageWidth - LEFT_MARGIN * 2
            val paints = PrintPaints()
            var y = TOP_MARGIN

            for (line in lines) {
                when (line) {
                    is PrintLine.Title -> {
                        canvas.drawText(line.text, LEFT_MARGIN, y, paints.titlePaint)
                        y += line.height
                    }
                    is PrintLine.Section -> {
                        y += SECTION_TOP_SPACING
                        canvas.drawText(line.text, LEFT_MARGIN, y, paints.sectionPaint)
                        y += SECTION_LINE_OFFSET
                        canvas.drawLine(LEFT_MARGIN, y, LEFT_MARGIN + maxWidth, y, paints.dividerPaint)
                        y += SECTION_BOTTOM_SPACING
                    }
                    is PrintLine.Row -> {
                        canvas.drawText(line.key, LEFT_MARGIN, y, paints.keyPaint)
                        canvas.drawText(
                            ellipsize(line.value, paints.valuePaint, maxWidth - VALUE_COLUMN_X_OFFSET),
                            LEFT_MARGIN + VALUE_COLUMN_X_OFFSET,
                            y,
                            paints.valuePaint,
                        )
                        y += line.height
                    }
                }
            }
        }
    }

    private sealed class PrintLine(val height: Float) {
        class Title(val text: String) : PrintLine(TITLE_HEIGHT)
        class Section(val text: String) : PrintLine(SECTION_HEIGHT)
        class Row(val key: String, val value: String) : PrintLine(ROW_HEIGHT)
    }

    private class PrintPaints {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = TITLE_TEXT_SIZE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = SECTION_TEXT_SIZE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = BODY_TEXT_SIZE
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = BODY_TEXT_SIZE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val dividerPaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = DIVIDER_STROKE_WIDTH
        }
    }

    private fun buildPrintLines(headerTitle: String, entries: List<SpecEntry>): List<PrintLine> {
        val lines = ArrayList<PrintLine>(entries.size * 2)
        lines.add(PrintLine.Title(headerTitle))
        var currentSection: String? = null
        for (entry in entries) {
            if (entry.sectionTitle != currentSection) {
                currentSection = entry.sectionTitle
                lines.add(PrintLine.Section(currentSection))
            }
            lines.add(PrintLine.Row(entry.key, entry.value))
        }
        return lines
    }

    private fun paginateLines(lines: List<PrintLine>, usableHeight: Float): List<List<PrintLine>> {
        val pages = ArrayList<List<PrintLine>>()
        var currentPage = ArrayList<PrintLine>()
        var usedHeight = 0f

        for (line in lines) {
            if (currentPage.isNotEmpty() && usedHeight + line.height > usableHeight) {
                pages.add(currentPage)
                currentPage = ArrayList()
                usedHeight = 0f
            }
            currentPage.add(line)
            usedHeight += line.height
        }
        if (currentPage.isNotEmpty()) {
            pages.add(currentPage)
        }
        return pages
    }

    private fun isPageInRange(pageIndex: Int, pages: Array<out PageRange>?): Boolean {
        if (pages == null) {
            return true
        }
        return pages.any { pageIndex in it.start..it.end }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) {
            return text
        }
        val ellipsis = "..."
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end) + ellipsis
    }

    private const val PRINT_FILE_NAME = "rescheck-device-specs.pdf"
    private const val DEFAULT_HEIGHT_MILS = 11000
    private const val MILS_TO_POINTS = 72f / 1000f
    private const val TOP_MARGIN = 48f
    private const val BOTTOM_MARGIN = 48f
    private const val LEFT_MARGIN = 40f
    private const val MIN_USABLE_HEIGHT = 200f
    private const val VALUE_COLUMN_X_OFFSET = 190f
    private const val TITLE_TEXT_SIZE = 16f
    private const val SECTION_TEXT_SIZE = 11f
    private const val BODY_TEXT_SIZE = 9.5f
    private const val TITLE_HEIGHT = 28f
    private const val SECTION_TOP_SPACING = 10f
    private const val SECTION_LINE_OFFSET = 4f
    private const val SECTION_BOTTOM_SPACING = 10f
    private const val SECTION_HEIGHT = 28f
    private const val ROW_HEIGHT = 16f
    private const val DIVIDER_STROKE_WIDTH = 0.75f
}
