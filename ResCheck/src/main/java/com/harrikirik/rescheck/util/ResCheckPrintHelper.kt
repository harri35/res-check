package com.harrikirik.rescheck.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withTranslation
import com.harrikirik.rescheck.core.R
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

        private var currentAttributes: PrintAttributes? = null
        private var currentGeometry: PageGeometry? = null
        private var pagesContent: List<List<MeasuredLine>> = emptyList()

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val geometry = computePageGeometry(newAttributes)
            currentAttributes = newAttributes
            currentGeometry = geometry

            val measured = buildMeasuredLines(headerTitle, entries, geometry, PrintPaints())
            pagesContent = paginateLines(measured, geometry.usableHeight)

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
            val attrs = currentAttributes
            val geometry = currentGeometry
            if (attrs == null || geometry == null) {
                callback.onWriteFailed(context.getString(R.string.err_unexpected_error))
                return
            }

            val doc = PrintedPdfDocument(context, attrs)
            try {
                val writtenIndices = ArrayList<Int>()
                val contentRect = doc.pageContentRect
                val dividerPaint = PrintPaints().dividerPaint
                pagesContent.forEachIndexed { pageIndex, lines ->
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    if (isPageInRange(pageIndex, pages)) {
                        val page = doc.startPage(pageIndex)
                        drawPage(page, lines, geometry, contentRect, dividerPaint)
                        doc.finishPage(page)
                        writtenIndices.add(pageIndex)
                    }
                }
                val out = FileOutputStream(destination.fileDescriptor)
                doc.writeTo(out)
                out.flush()
                callback.onWriteFinished(toPageRanges(writtenIndices))
            } catch (e: Exception) {
                Timber.e(e, "Failed to write PDF print output")
                callback.onWriteFailed(e.message)
            } finally {
                doc.close()
            }
        }

        private fun drawPage(
            page: PdfDocument.Page,
            lines: List<MeasuredLine>,
            geometry: PageGeometry,
            contentRect: Rect,
            dividerPaint: Paint,
        ) {
            val canvas = page.canvas
            val left = maxOf(geometry.left, contentRect.left.toFloat())
            var y = maxOf(geometry.top, contentRect.top.toFloat())

            for (line in lines) {
                when (line) {
                    is MeasuredLine.Title -> {
                        drawLayout(canvas, line.layout, left, y)
                        y += line.height
                    }
                    is MeasuredLine.Section -> {
                        y += SECTION_TOP_SPACING
                        drawLayout(canvas, line.layout, left, y)
                        val dividerY = y + line.layout.height + SECTION_LINE_OFFSET
                        canvas.drawLine(left, dividerY, left + geometry.maxWidth, dividerY, dividerPaint)
                        y = dividerY + SECTION_BOTTOM_SPACING
                    }
                    is MeasuredLine.Row -> {
                        drawLayout(canvas, line.keyLayout, left, y)
                        drawLayout(canvas, line.valueLayout, left + geometry.valueOffset, y)
                        y += line.height
                    }
                }
            }
        }
    }

    private data class PageGeometry(
        val left: Float,
        val top: Float,
        val maxWidth: Float,
        val valueOffset: Float,
        val keyWidthPx: Int,
        val valueWidthPx: Int,
        val usableHeight: Float,
    )

    private sealed class MeasuredLine(val height: Float) {
        class Title(val layout: StaticLayout, height: Float) : MeasuredLine(height)
        class Section(val layout: StaticLayout, height: Float) : MeasuredLine(height)
        class Row(val keyLayout: StaticLayout, val valueLayout: StaticLayout, height: Float) : MeasuredLine(height)
    }

    private class PrintPaints {
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = TITLE_TEXT_SIZE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = SECTION_TEXT_SIZE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val keyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = BODY_TEXT_SIZE
        }
        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = BODY_TEXT_SIZE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val dividerPaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = DIVIDER_STROKE_WIDTH
        }
    }

    private fun computePageGeometry(attributes: PrintAttributes): PageGeometry {
        val pageWidthPt = (attributes.mediaSize?.widthMils ?: DEFAULT_WIDTH_MILS) * MILS_TO_POINTS
        val pageHeightPt = (attributes.mediaSize?.heightMils ?: DEFAULT_HEIGHT_MILS) * MILS_TO_POINTS
        val minMargins = attributes.minMargins
        val left = maxOf(LEFT_MARGIN, (minMargins?.leftMils ?: 0) * MILS_TO_POINTS)
        val rightMargin = maxOf(LEFT_MARGIN, (minMargins?.rightMils ?: 0) * MILS_TO_POINTS)
        val top = maxOf(TOP_MARGIN, (minMargins?.topMils ?: 0) * MILS_TO_POINTS)
        val bottom = maxOf(BOTTOM_MARGIN, (minMargins?.bottomMils ?: 0) * MILS_TO_POINTS)
        val maxWidth = (pageWidthPt - left - rightMargin).coerceAtLeast(MIN_USABLE_WIDTH)
        val valueOffset = minOf(VALUE_COLUMN_X_OFFSET, maxWidth * VALUE_COLUMN_MAX_RATIO)
        val keyWidthPx = (valueOffset - COLUMN_GAP).coerceAtLeast(MIN_KEY_WIDTH).toInt()
        val valueWidthPx = (maxWidth - valueOffset).coerceAtLeast(MIN_VALUE_WIDTH).toInt()
        val usableHeight = (pageHeightPt - top - bottom).coerceAtLeast(MIN_USABLE_HEIGHT)
        return PageGeometry(left, top, maxWidth, valueOffset, keyWidthPx, valueWidthPx, usableHeight)
    }

    private fun buildMeasuredLines(
        headerTitle: String,
        entries: List<SpecEntry>,
        geometry: PageGeometry,
        paints: PrintPaints,
    ): List<MeasuredLine> {
        val lines = ArrayList<MeasuredLine>(entries.size * 2)
        val titleLayout = buildStaticLayout(headerTitle, paints.titlePaint, geometry.maxWidth.toInt())
        lines.add(MeasuredLine.Title(titleLayout, titleLayout.height + TITLE_BOTTOM_SPACING))

        var currentSection: String? = null
        for (entry in entries) {
            if (entry.sectionTitle != currentSection) {
                currentSection = entry.sectionTitle
                val sectionLayout = buildStaticLayout(currentSection, paints.sectionPaint, geometry.maxWidth.toInt())
                val sectionHeight = SECTION_TOP_SPACING + sectionLayout.height +
                    SECTION_LINE_OFFSET + SECTION_BOTTOM_SPACING
                lines.add(MeasuredLine.Section(sectionLayout, sectionHeight))
            }
            val keyLayout = buildStaticLayout(entry.key, paints.keyPaint, geometry.keyWidthPx)
            val valueLayout = buildStaticLayout(entry.value, paints.valuePaint, geometry.valueWidthPx)
            val rowHeight = maxOf(keyLayout.height, valueLayout.height) + ROW_BOTTOM_SPACING
            lines.add(MeasuredLine.Row(keyLayout, valueLayout, rowHeight))
        }
        return lines
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, widthPx: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .build()

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.withTranslation(x, y) {
            layout.draw(this)
        }
    }

    private fun paginateLines(lines: List<MeasuredLine>, usableHeight: Float): List<List<MeasuredLine>> {
        val pages = ArrayList<List<MeasuredLine>>()
        var currentPage = ArrayList<MeasuredLine>()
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

    private fun toPageRanges(indices: List<Int>): Array<PageRange> {
        if (indices.isEmpty()) {
            return emptyArray()
        }
        val ranges = ArrayList<PageRange>()
        var start = indices.first()
        var end = start
        for (i in 1 until indices.size) {
            val current = indices[i]
            if (current == end + 1) {
                end = current
            } else {
                ranges.add(PageRange(start, end))
                start = current
                end = current
            }
        }
        ranges.add(PageRange(start, end))
        return ranges.toTypedArray()
    }

    private const val PRINT_FILE_NAME = "rescheck-device-specs.pdf"
    private const val DEFAULT_WIDTH_MILS = 8500
    private const val DEFAULT_HEIGHT_MILS = 11000
    private const val MILS_TO_POINTS = 72f / 1000f
    private const val TOP_MARGIN = 48f
    private const val BOTTOM_MARGIN = 48f
    private const val LEFT_MARGIN = 40f
    private const val MIN_USABLE_HEIGHT = 200f
    private const val MIN_USABLE_WIDTH = 160f
    private const val MIN_KEY_WIDTH = 60f
    private const val MIN_VALUE_WIDTH = 80f
    private const val COLUMN_GAP = 10f
    private const val VALUE_COLUMN_X_OFFSET = 190f
    private const val VALUE_COLUMN_MAX_RATIO = 0.45f
    private const val TITLE_TEXT_SIZE = 16f
    private const val SECTION_TEXT_SIZE = 11f
    private const val BODY_TEXT_SIZE = 9.5f
    private const val TITLE_BOTTOM_SPACING = 10f
    private const val SECTION_TOP_SPACING = 10f
    private const val SECTION_LINE_OFFSET = 4f
    private const val SECTION_BOTTOM_SPACING = 8f
    private const val ROW_BOTTOM_SPACING = 5f
    private const val DIVIDER_STROKE_WIDTH = 0.75f
}
