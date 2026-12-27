package com.arifsdocviewer.app.engine.pdf

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.arifsdocviewer.app.engine.docx.DocxBlock
import com.arifsdocviewer.app.engine.docx.DocxDocument
import com.arifsdocviewer.app.engine.pptx.PptxPresentation
import com.arifsdocviewer.app.engine.spreadsheet.FormulaEvaluator
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetWorkbook
import java.io.ByteArrayOutputStream
import kotlin.math.min

/**
 * 100% offline converter from parsed DOCX, XLSX/CSV, and PPTX documents
 * to crisp vector/text PDF files using Android's native PdfDocument API.
 */
object OfficeToPdfConverter {
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val SLIDE_WIDTH = 960
    private const val SLIDE_HEIGHT = 540

    fun docxToPdf(doc: DocxDocument): ByteArray {
        val pdf = PdfDocument()
        val margin = 48f
        val contentWidth = (A4_WIDTH - margin * 2).toInt()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            pdf.finishPage(page)
            pageNum++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNum).create())
            canvas = page.canvas
            y = margin
        }

        val borderPaint = Paint().apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.75f
        }

        for (block in doc.blocks) {
            when (block) {
                is DocxBlock.Paragraph -> {
                    val textSize = when (block.headingLevel) {
                        1 -> 20f
                        2 -> 16f
                        3 -> 13.5f
                        else -> 11f
                    }
                    val style = when {
                        (block.isBold || block.headingLevel > 0) && block.isItalic -> Typeface.BOLD_ITALIC
                        block.isBold || block.headingLevel > 0 -> Typeface.BOLD
                        block.isItalic -> Typeface.ITALIC
                        else -> Typeface.NORMAL
                    }
                    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        this.textSize = textSize
                        typeface = Typeface.create(Typeface.SANS_SERIF, style)
                    }
                    val displayText = if (block.isListItem) "•  ${block.text}" else block.text
                    val layout = StaticLayout.Builder.obtain(
                        displayText, 0, displayText.length, paint, contentWidth,
                    ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(2f, 1.15f)
                        .build()

                    if (y + layout.height > A4_HEIGHT - margin) {
                        newPage()
                    }
                    canvas.save()
                    canvas.translate(margin, y)
                    layout.draw(canvas)
                    canvas.restore()
                    y += layout.height + if (block.headingLevel > 0) 12f else 8f
                }

                is DocxBlock.Table -> {
                    val colCount = block.rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                    val colWidth = contentWidth.toFloat() / colCount
                    val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        textSize = 9.5f
                    }
                    for (row in block.rows) {
                        val cellLayouts = row.map { cellText ->
                            StaticLayout.Builder.obtain(
                                cellText, 0, cellText.length, cellPaint, (colWidth - 8f).toInt().coerceAtLeast(16),
                            ).build()
                        }
                        val rowHeight = (cellLayouts.maxOfOrNull { it.height } ?: 14) + 10f
                        if (y + rowHeight > A4_HEIGHT - margin) {
                            newPage()
                        }
                        for (c in 0 until colCount) {
                            val left = margin + c * colWidth
                            canvas.drawRect(left, y, left + colWidth, y + rowHeight, borderPaint)
                            cellLayouts.getOrNull(c)?.let { layout ->
                                canvas.save()
                                canvas.translate(left + 4f, y + 5f)
                                layout.draw(canvas)
                                canvas.restore()
                            }
                        }
                        y += rowHeight
                    }
                    y += 10f
                }

                is DocxBlock.ImageBlock -> {
                    val bmp = BitmapFactory.decodeByteArray(block.bytes, 0, block.bytes.size) ?: continue
                    val bmpW = bmp.width.coerceAtLeast(1)
                    val bmpH = bmp.height.coerceAtLeast(1)
                    val scale = min(contentWidth.toFloat() / bmpW, 260f / bmpH).coerceAtMost(1f)
                    val drawW = bmpW * scale
                    val drawH = bmpH * scale
                    if (y + drawH > A4_HEIGHT - margin) {
                        newPage()
                    }
                    canvas.drawBitmap(bmp, null, RectF(margin, y, margin + drawW, y + drawH), null)
                    bmp.recycle()
                    y += drawH + 10f
                }
            }
        }

        pdf.finishPage(page)
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    fun spreadsheetToPdf(workbook: SpreadsheetWorkbook): ByteArray {
        val pdf = PdfDocument()
        // Landscape A4 for wide tables
        val pageW = A4_HEIGHT
        val pageH = A4_WIDTH
        val margin = 36f
        val availW = pageW - margin * 2
        var pageNum = 0

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9f
        }
        val gridPaint = Paint().apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(240, 244, 248)
            style = Paint.Style.FILL
        }

        for (sheet in workbook.sheets) {
            pageNum++
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            var canvas = page.canvas
            var y = margin

            canvas.drawText(sheet.name, margin, y + 14f, headerPaint)
            y += 26f

            val colCount = sheet.colCount.coerceIn(1, 12)
            val colW = availW / colCount
            val rowH = 22f

            sheet.rows.forEachIndexed { rIdx, row ->
                if (y + rowH > pageH - margin) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    canvas = page.canvas
                    y = margin
                }
                for (cIdx in 0 until colCount) {
                    val left = margin + cIdx * colW
                    if (rIdx == 0) {
                        canvas.drawRect(left, y, left + colW, y + rowH, headerBgPaint)
                    }
                    canvas.drawRect(left, y, left + colW, y + rowH, gridPaint)
                    val cell = row.getOrNull(cIdx)
                    if (cell != null) {
                        val text = FormulaEvaluator.displayValue(cell, sheet)
                        val clipped = if (text.length > 24) text.take(23) + "…" else text
                        canvas.drawText(clipped, left + 4f, y + 14f, cellPaint)
                    }
                }
                y += rowH
            }
            pdf.finishPage(page)
        }

        if (pageNum == 0) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            pdf.finishPage(page)
        }
        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    fun pptxToPdf(presentation: PptxPresentation): ByteArray {
        val pdf = PdfDocument()
        val margin = 56f
        val contentW = (SLIDE_WIDTH - margin * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 18f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 12f
        }

        presentation.slides.forEachIndexed { idx, slide ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(SLIDE_WIDTH, SLIDE_HEIGHT, idx + 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = margin
            if (slide.title.isNotBlank()) {
                val titleLayout = StaticLayout.Builder.obtain(
                    slide.title, 0, slide.title.length, titlePaint, contentW,
                ).build()
                canvas.save()
                canvas.translate(margin, y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 24f
            }

            val hasImages = slide.images.isNotEmpty()
            val textWidth = if (hasImages) (contentW * 0.56f).toInt() else contentW
            for (line in slide.bodyParagraphs) {
                val bullet = "•  $line"
                val layout = StaticLayout.Builder.obtain(
                    bullet, 0, bullet.length, bodyPaint, textWidth,
                ).setLineSpacing(4f, 1.2f).build()
                if (y + layout.height > SLIDE_HEIGHT - margin) break
                canvas.save()
                canvas.translate(margin, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 12f
            }

            slide.images.firstOrNull()?.let { imgBytes ->
                val bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
                if (bmp != null) {
                    val bmpW = bmp.width.coerceAtLeast(1)
                    val bmpH = bmp.height.coerceAtLeast(1)
                    val imgBoxLeft = margin + contentW * 0.60f
                    val imgBoxW = contentW * 0.40f
                    val imgBoxH = SLIDE_HEIGHT - margin * 2 - 40f
                    val scale = min(imgBoxW / bmpW, imgBoxH / bmpH)
                    val drawW = bmpW * scale
                    val drawH = bmpH * scale
                    val top = margin + 48f
                    canvas.drawBitmap(bmp, null, RectF(imgBoxLeft, top, imgBoxLeft + drawW, top + drawH), null)
                    bmp.recycle()
                }
            }

            canvas.drawText(
                "${idx + 1} / ${presentation.slides.size}",
                SLIDE_WIDTH - margin - 40f,
                SLIDE_HEIGHT - 24f,
                footerPaint,
            )
            pdf.finishPage(page)
        }

        if (presentation.slides.isEmpty()) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(SLIDE_WIDTH, SLIDE_HEIGHT, 1).create())
            pdf.finishPage(page)
        }

        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }
}
