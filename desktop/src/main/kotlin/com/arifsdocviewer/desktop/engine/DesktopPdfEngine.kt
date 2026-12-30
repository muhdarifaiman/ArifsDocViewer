package com.arifsdocviewer.desktop.engine

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.arifsdocviewer.app.engine.docx.DocxBlock
import com.arifsdocviewer.app.engine.docx.DocxDocument
import com.arifsdocviewer.app.engine.pdf.AnnotationHitTest
import com.arifsdocviewer.app.engine.pdf.CompressionLevel
import com.arifsdocviewer.app.engine.pdf.CompressionResult
import com.arifsdocviewer.app.engine.pdf.ImageMarginOption
import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.engine.pdf.PageRangeParser
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import com.arifsdocviewer.app.engine.pdf.PdfAnnotation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotationUtils
import com.arifsdocviewer.app.engine.pdf.PdfFontFamily
import com.arifsdocviewer.app.engine.pdf.PdfShapeType
import com.arifsdocviewer.app.engine.pdf.WatermarkConfig
import com.arifsdocviewer.app.engine.pdf.WatermarkPosition
import com.arifsdocviewer.app.engine.pptx.PptxPresentation
import com.arifsdocviewer.app.engine.spreadsheet.FormulaEvaluator
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetWorkbook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.pdfbox.io.MemoryUsageSetting
import org.apache.pdfbox.multipdf.PDFMergerUtility
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.util.Matrix
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object DesktopPdfEngine {

    suspend fun renderPdfPages(pdfBytes: ByteArray, dpi: Float = 135f): List<ImageBitmap> =
        withContext(Dispatchers.Default) {
            PDDocument.load(ByteArrayInputStream(pdfBytes), MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                val renderer = PDFRenderer(doc)
                val total = doc.numberOfPages
                val maxDimensionPx = if (total > 150) 1400f else 2200f
                val targetDpi = if (total > 150) min(dpi, 96f) else dpi
                List(total) { idx ->
                    val page = doc.getPage(idx)
                    val box = page.cropBox ?: page.mediaBox
                    val maxPt = maxOf(box.width, box.height).coerceAtLeast(1f)
                    val maxDpiForPage = (maxDimensionPx * 72f) / maxPt
                    val effectiveDpi = min(targetDpi, maxDpiForPage).coerceIn(36f, 300f)
                    val rendered = renderer.renderImageWithDPI(idx, effectiveDpi, ImageType.RGB)
                    downscaleBufferedImage(rendered, maxDimensionPx.toInt()).toComposeImageBitmap()
                }
            }
        }

    suspend fun renderThumbnails(
        pdfBytes: ByteArray,
        dpi: Float = 52f,
        maxPages: Int = 120,
    ): List<ImageBitmap> = withContext(Dispatchers.Default) {
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            val renderer = PDFRenderer(doc)
            val count = min(doc.numberOfPages, maxPages)
            List(count) { idx ->
                renderer.renderImageWithDPI(idx, dpi, ImageType.RGB).toComposeImageBitmap()
            }
        }
    }

    suspend fun mergePdfs(pdfFiles: List<File>): ByteArray = withContext(Dispatchers.IO) {
        require(pdfFiles.size >= 2) { "Select at least 2 PDF files to merge." }
        val merger = PDFMergerUtility()
        val out = ByteArrayOutputStream()
        merger.destinationStream = out
        pdfFiles.forEach { file ->
            merger.addSource(ByteArrayInputStream(file.readBytes()))
        }
        merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
        out.toByteArray()
    }

    fun splitPdf(pdfBytes: ByteArray, rangeExpression: String): List<Pair<String, ByteArray>> {
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { source ->
            val total = source.numberOfPages
            val ranges = PageRangeParser.parseToZeroBasedRanges(rangeExpression, total)
            require(ranges.isNotEmpty()) { "Enter valid page ranges (e.g. 1-3, 4-6)." }
            return ranges.mapIndexed { idx, range ->
                PDDocument().use { part ->
                    for (pageIdx in range) {
                        part.importPage(source.getPage(pageIdx))
                    }
                    val out = ByteArrayOutputStream()
                    part.save(out)
                    "part_${idx + 1}.pdf" to out.toByteArray()
                }
            }
        }
    }

    fun removePages(pdfBytes: ByteArray, pagesToRemoveZeroBased: Set<Int>): ByteArray {
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { source ->
            val total = source.numberOfPages
            require(pagesToRemoveZeroBased.size < total) { "Cannot remove all pages from a PDF." }
            PDDocument().use { dest ->
                for (i in 0 until total) {
                    if (i !in pagesToRemoveZeroBased) {
                        dest.importPage(source.getPage(i))
                    }
                }
                val out = ByteArrayOutputStream()
                dest.save(out)
                return out.toByteArray()
            }
        }
    }

    fun extractPages(pdfBytes: ByteArray, pagesToKeepZeroBased: Set<Int>): ByteArray {
        require(pagesToKeepZeroBased.isNotEmpty()) { "Select at least 1 page to extract." }
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { source ->
            PDDocument().use { dest ->
                for (i in 0 until source.numberOfPages) {
                    if (i in pagesToKeepZeroBased) {
                        dest.importPage(source.getPage(i))
                    }
                }
                val out = ByteArrayOutputStream()
                dest.save(out)
                return out.toByteArray()
            }
        }
    }

    fun organizePages(pdfBytes: ByteArray, operations: List<PageOperation>): ByteArray {
        require(operations.isNotEmpty()) { "At least 1 page must remain." }
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { source ->
            PDDocument().use { dest ->
                for (op in operations) {
                    if (op.originalIndex in 0 until source.numberOfPages) {
                        val imported = dest.importPage(source.getPage(op.originalIndex))
                        if (op.extraRotationDegrees != 0) {
                            val currentRot = imported.rotation
                            imported.rotation = (currentRot + op.extraRotationDegrees).mod(360)
                        }
                    }
                }
                val out = ByteArrayOutputStream()
                dest.save(out)
                return out.toByteArray()
            }
        }
    }

    fun compressPdf(pdfBytes: ByteArray, level: CompressionLevel): CompressionResult {
        val qualityPercent = (level.jpegQuality * 100f).roundToInt().coerceIn(20, 95)
        return compressPdfWithQuality(pdfBytes, qualityPercent)
    }

    fun compressPdfWithQuality(pdfBytes: ByteArray, qualityPercent: Int): CompressionResult {
        val q = qualityPercent.coerceIn(20, 95)
        val jpegQuality = q / 100f
        val maxDim = (800 + ((q - 20) * 1400 / 75)).coerceIn(800, 2200)
        var recompressedCount = 0
        val outBytes = PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            for (page in doc.pages) {
                val resources = page.resources ?: continue
                for (name in resources.xObjectNames) {
                    val xobj = runCatching { resources.getXObject(name) }.getOrNull()
                    if (xobj is PDImageXObject) {
                        val img = runCatching { xobj.image }.getOrNull() ?: continue
                        val scaled = downscaleBufferedImage(img, maxDim)
                        val compressed = JPEGFactory.createFromImage(doc, scaled, jpegQuality)
                        resources.put(name, compressed)
                        recompressedCount++
                    }
                }
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            out.toByteArray()
        }
        val finalBytes = if (outBytes.size < pdfBytes.size) outBytes else pdfBytes
        return CompressionResult(
            bytes = finalBytes,
            originalSizeBytes = pdfBytes.size,
            compressedSizeBytes = finalBytes.size,
            imagesRecompressed = recompressedCount,
        )
    }

    suspend fun imagesToPdf(
        imageFiles: List<File>,
        pageSize: PageSizeOption,
        marginOption: ImageMarginOption,
        qualityPercent: Int = 88,
    ): ByteArray = withContext(Dispatchers.IO) {
        require(imageFiles.isNotEmpty()) { "Select at least one image." }
        val clampedQuality = qualityPercent.coerceIn(20, 100)
        val jpegQuality = (clampedQuality / 100f).coerceIn(0.25f, 0.96f)
        val maxDim = when {
            clampedQuality >= 85 -> 2200
            clampedQuality >= 60 -> 1600
            else -> 1100
        }
        PDDocument().use { doc ->
            for (file in imageFiles) {
                val raw = runCatching { ImageIO.read(file) }.getOrNull() ?: continue
                val scaled = downscaleBufferedImage(raw, maxDim)
                val pdImage = JPEGFactory.createFromImage(doc, scaled, jpegQuality)
                val imgW = scaled.width.coerceAtLeast(1).toFloat()
                val imgH = scaled.height.coerceAtLeast(1).toFloat()
                val rect = when (pageSize) {
                    PageSizeOption.A4 -> PDRectangle.A4
                    PageSizeOption.LETTER -> PDRectangle.LETTER
                    PageSizeOption.FIT_IMAGE -> PDRectangle(imgW, imgH)
                }
                val page = PDPage(rect)
                doc.addPage(page)

                PDPageContentStream(doc, page).use { cs ->
                    if (pageSize == PageSizeOption.FIT_IMAGE) {
                        cs.drawImage(pdImage, 0f, 0f, rect.width, rect.height)
                    } else {
                        val margin = marginOption.marginPoints
                        val availW = (rect.width - margin * 2).coerceAtLeast(1f)
                        val availH = (rect.height - margin * 2).coerceAtLeast(1f)
                        val scale = min(availW / imgW, availH / imgH)
                        val drawW = imgW * scale
                        val drawH = imgH * scale
                        val x = (rect.width - drawW) / 2f
                        val y = (rect.height - drawH) / 2f
                        cs.drawImage(pdImage, x, y, drawW, drawH)
                    }
                }
            }
            require(doc.numberOfPages > 0) { "Could not read any of the selected images." }
            val out = ByteArrayOutputStream()
            doc.save(out)
            out.toByteArray()
        }
    }

    fun protectPdf(pdfBytes: ByteArray, userPassword: String): ByteArray {
        require(userPassword.isNotEmpty()) { "Password cannot be empty." }
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            val policy = StandardProtectionPolicy(userPassword, userPassword, AccessPermission()).apply {
                encryptionKeyLength = 128
            }
            doc.protect(policy)
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    fun unlockPdf(pdfBytes: ByteArray, password: String): ByteArray {
        PDDocument.load(ByteArrayInputStream(pdfBytes), password).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    fun addWatermark(pdfBytes: ByteArray, config: WatermarkConfig): ByteArray {
        val safeText = sanitizeSingleLineText(config.text).trim().ifBlank { "CONFIDENTIAL" }
        val r = ((config.colorArgb shr 16) and 0xFF) / 255f
        val g = ((config.colorArgb shr 8) and 0xFF) / 255f
        val b = (config.colorArgb and 0xFF) / 255f
        val clampedOpacity = config.opacity.coerceIn(0.05f, 0.90f)
        val fontSize = (42f * config.fontSizeScale).coerceIn(14f, 96f)
        val wmFont = PDType1Font.HELVETICA_BOLD
        val pageNumFont = PDType1Font.HELVETICA

        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            val total = doc.numberOfPages
            doc.pages.forEachIndexed { idx, page ->
                val box = page.cropBox ?: page.mediaBox
                val transform = PdfAnnotationUtils.computeVisualTransform(
                    lowerLeftX = box.lowerLeftX,
                    lowerLeftY = box.lowerLeftY,
                    rawWidth = box.width,
                    rawHeight = box.height,
                    rotationDegrees = page.rotation,
                )
                val pageW = transform.visualWidth
                val pageH = transform.visualHeight
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.saveGraphicsState()
                    cs.transform(Matrix(transform.a, transform.b, transform.c, transform.d, transform.e, transform.f))
                    if (safeText.isNotBlank()) {
                        cs.saveGraphicsState()
                        cs.setGraphicsStateParameters(
                            PDExtendedGraphicsState().apply {
                                nonStrokingAlphaConstant = clampedOpacity
                            },
                        )
                        cs.setNonStrokingColor(r, g, b)
                        cs.setFont(wmFont, fontSize)
                        when (config.position) {
                            WatermarkPosition.DIAGONAL_CENTER -> {
                                val rad = Math.toRadians(config.rotationDegrees.toDouble())
                                val textW = runCatching { wmFont.getStringWidth(safeText) / 1000f * fontSize }
                                    .getOrDefault(safeText.length * fontSize * 0.55f)
                                val tx = pageW / 2f - (cos(rad) * textW / 2.0).toFloat()
                                val ty = pageH / 2f - (sin(rad) * textW / 2.0).toFloat()
                                cs.beginText()
                                cs.setTextMatrix(Matrix.getRotateInstance(rad, tx, ty))
                                runCatching { cs.showText(safeText) }
                                cs.endText()
                            }
                            WatermarkPosition.TILED -> {
                                val rad = Math.toRadians(config.rotationDegrees.toDouble())
                                val tileSize = (fontSize * 0.55f).coerceIn(12f, 34f)
                                cs.setFont(wmFont, tileSize)
                                val cols = 2
                                val rows = 3
                                for (row in 0 until rows) {
                                    for (col in 0 until cols) {
                                        val tx = pageW * (0.14f + col * 0.42f)
                                        val ty = pageH * (0.18f + row * 0.28f)
                                        cs.beginText()
                                        cs.setTextMatrix(Matrix.getRotateInstance(rad, tx, ty))
                                        runCatching { cs.showText(safeText) }
                                        cs.endText()
                                    }
                                }
                            }
                            WatermarkPosition.TOP_HEADER -> {
                                val headerSize = (fontSize * 0.48f).coerceIn(11f, 26f)
                                val fitted = fitSingleLineText(safeText, wmFont, headerSize, (pageW - 64f).coerceAtLeast(40f))
                                cs.setFont(wmFont, headerSize)
                                cs.beginText()
                                cs.newLineAtOffset(32f, (pageH - 36f).coerceAtLeast(16f))
                                runCatching { cs.showText(fitted) }
                                cs.endText()
                            }
                            WatermarkPosition.BOTTOM_FOOTER -> {
                                val footerSize = (fontSize * 0.48f).coerceIn(11f, 26f)
                                val fitted = fitSingleLineText(safeText, wmFont, footerSize, (pageW - 64f).coerceAtLeast(40f))
                                cs.setFont(wmFont, footerSize)
                                cs.beginText()
                                cs.newLineAtOffset(32f, 26f)
                                runCatching { cs.showText(fitted) }
                                cs.endText()
                            }
                        }
                        cs.restoreGraphicsState()
                    }
                    if (config.addPageNumbers) {
                        val label = "${idx + 1} / $total"
                        val labelW = runCatching { pageNumFont.getStringWidth(label) / 1000f * 10f }.getOrDefault(28f)
                        cs.beginText()
                        cs.setFont(pageNumFont, 10f)
                        cs.setNonStrokingColor(0.35f, 0.35f, 0.35f)
                        cs.newLineAtOffset(((pageW - labelW) / 2f).coerceAtLeast(12f), 24f)
                        runCatching { cs.showText(label) }
                        cs.endText()
                    }
                    cs.restoreGraphicsState()
                }
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    fun searchTextInPdf(pdfBytes: ByteArray, query: String): List<Int> {
        if (query.isBlank()) return emptyList()
        val matches = ArrayList<Int>()
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            val stripper = PDFTextStripper()
            for (p in 1..doc.numberOfPages) {
                stripper.startPage = p
                stripper.endPage = p
                val text = runCatching { stripper.getText(doc) }.getOrDefault("")
                if (text.contains(query, ignoreCase = true)) {
                    matches.add(p - 1)
                }
            }
        }
        return matches
    }

    fun burnAnnotationsIntoPdf(pdfBytes: ByteArray, annotations: List<PdfAnnotation>): ByteArray {
        if (annotations.isEmpty()) return pdfBytes
        val byPage = annotations.groupBy { it.pageIndex }
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            for ((pageIdx, pageAnns) in byPage) {
                if (pageIdx !in 0 until doc.numberOfPages) continue
                val page = doc.getPage(pageIdx)
                val box = page.cropBox ?: page.mediaBox
                val transform = PdfAnnotationUtils.computeVisualTransform(
                    lowerLeftX = box.lowerLeftX,
                    lowerLeftY = box.lowerLeftY,
                    rawWidth = box.width,
                    rawHeight = box.height,
                    rotationDegrees = page.rotation,
                )
                val pageW = transform.visualWidth
                val pageH = transform.visualHeight

                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.saveGraphicsState()
                    cs.transform(Matrix(transform.a, transform.b, transform.c, transform.d, transform.e, transform.f))
                    for (ann in pageAnns) {
                        when (ann) {
                            is PdfAnnotation.InkStroke -> drawInkStroke(cs, ann, pageW, pageH)
                            is PdfAnnotation.TextNote -> drawTextNote(cs, ann, pageW, pageH)
                            is PdfAnnotation.ShapeItem -> drawShape(cs, ann, pageW, pageH)
                            is PdfAnnotation.SignatureStamp -> drawSignature(cs, ann, pageW, pageH)
                            is PdfAnnotation.ImageStamp -> drawImageStamp(doc, cs, ann, pageW, pageH)
                        }
                    }
                    cs.restoreGraphicsState()
                }
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    fun docxToPdf(docx: DocxDocument): ByteArray {
        PDDocument().use { doc ->
            val margin = 48f
            var page = PDPage(PDRectangle.A4)
            doc.addPage(page)
            var cs = PDPageContentStream(doc, page)
            val pageW = PDRectangle.A4.width
            val pageH = PDRectangle.A4.height
            val contentW = pageW - margin * 2
            var y = pageH - margin

            fun newPage() {
                cs.close()
                page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                cs = PDPageContentStream(doc, page)
                y = pageH - margin
            }

            try {
                for (block in docx.blocks) {
                    when (block) {
                        is DocxBlock.Paragraph -> {
                            val fontSize = when (block.headingLevel) {
                                1 -> 20f
                                2 -> 16f
                                3 -> 13.5f
                                else -> 11.5f
                            }
                            val font = if (block.isBold || block.headingLevel > 0) {
                                PDType1Font.HELVETICA_BOLD
                            } else {
                                PDType1Font.HELVETICA
                            }
                            val prefix = if (block.isListItem) "-  " else ""
                            val text = sanitizePdfText(prefix + block.text)
                            val maxChars = (contentW / (fontSize * 0.52f)).toInt().coerceAtLeast(16)
                            val lines = PdfAnnotationUtils.wrapLinesForWidth(text, maxChars)
                            val lineH = fontSize * 1.38f
                            for (line in lines) {
                                if (y - lineH < margin) newPage()
                                val safeLine = fitSingleLineText(line, font, fontSize, contentW)
                                cs.beginText()
                                cs.setFont(font, fontSize)
                                cs.setNonStrokingColor(0.08f, 0.09f, 0.12f)
                                cs.newLineAtOffset(margin, y - fontSize)
                                runCatching { cs.showText(safeLine) }
                                cs.endText()
                                y -= lineH
                            }
                            y -= 6f
                        }

                        is DocxBlock.Table -> {
                            val cols = (block.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
                            val colW = contentW / cols
                            val cellFont = PDType1Font.HELVETICA
                            val cellFontSize = 9.5f
                            val innerCellW = (colW - 8f).coerceAtLeast(12f)
                            val maxCellChars = (innerCellW / (cellFontSize * 0.54f)).toInt().coerceAtLeast(4)
                            val cellLineH = 12f
                            for (row in block.rows) {
                                val wrappedCells = List(cols) { c ->
                                    val raw = sanitizePdfText(row.getOrNull(c).orEmpty())
                                    if (raw.isEmpty()) listOf("") else PdfAnnotationUtils.wrapLinesForWidth(raw, maxCellChars)
                                }
                                val maxLines = (wrappedCells.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
                                val rowH = (maxLines * cellLineH + 10f).coerceAtLeast(22f)
                                if (y - rowH < margin) newPage()
                                for (c in 0 until cols) {
                                    val left = margin + c * colW
                                    cs.setStrokingColor(0.75f, 0.78f, 0.82f)
                                    cs.setLineWidth(0.5f)
                                    cs.addRect(left, y - rowH, colW, rowH)
                                    cs.stroke()
                                    val cellLines = wrappedCells[c]
                                    cellLines.forEachIndexed { lineIdx, cellLine ->
                                        val safeLine = fitSingleLineText(cellLine, cellFont, cellFontSize, innerCellW)
                                        if (safeLine.isNotEmpty()) {
                                            cs.beginText()
                                            cs.setFont(cellFont, cellFontSize)
                                            cs.setNonStrokingColor(0.1f, 0.1f, 0.1f)
                                            cs.newLineAtOffset(left + 4f, y - 14f - lineIdx * cellLineH)
                                            runCatching { cs.showText(safeLine) }
                                            cs.endText()
                                        }
                                    }
                                }
                                y -= rowH
                            }
                            y -= 10f
                        }

                        is DocxBlock.ImageBlock -> {
                            val img = runCatching { ImageIO.read(ByteArrayInputStream(block.bytes)) }.getOrNull()
                                ?: continue
                            val imgW = img.width.coerceAtLeast(1).toFloat()
                            val imgH = img.height.coerceAtLeast(1).toFloat()
                            val scale = min(contentW / imgW, 240f / imgH).coerceAtMost(1f)
                            val drawW = imgW * scale
                            val drawH = imgH * scale
                            if (y - drawH < margin) newPage()
                            val pdImg = LosslessFactory.createFromImage(doc, img)
                            cs.drawImage(pdImg, margin, y - drawH, drawW, drawH)
                            y -= drawH + 10f
                        }
                    }
                }
            } finally {
                cs.close()
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    fun spreadsheetToPdf(workbook: SpreadsheetWorkbook): ByteArray {
        PDDocument().use { doc ->
            val landscape = PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
            val margin = 36f
            val availW = landscape.width - margin * 2
            val maxColsPerPage = 10
            val cellFont = PDType1Font.HELVETICA
            val cellFontSize = 9f
            for (sheet in workbook.sheets) {
                val totalCols = sheet.colCount.coerceAtLeast(1)
                var colStart = 0
                while (colStart < totalCols) {
                    val colEnd = min(colStart + maxColsPerPage, totalCols)
                    val colsInSlice = (colEnd - colStart).coerceAtLeast(1)
                    val colW = availW / colsInSlice
                    val innerCellW = (colW - 8f).coerceAtLeast(10f)
                    val rowH = 20f

                    var page = PDPage(landscape)
                    doc.addPage(page)
                    var cs = PDPageContentStream(doc, page)
                    var y = landscape.height - margin

                    fun newPage() {
                        cs.close()
                        page = PDPage(landscape)
                        doc.addPage(page)
                        cs = PDPageContentStream(doc, page)
                        y = landscape.height - margin
                    }

                    try {
                        val headerSuffix = if (totalCols > maxColsPerPage) " (Cols ${colStart + 1}-$colEnd)" else ""
                        val headerTitle = fitSingleLineText(sheet.name + headerSuffix, PDType1Font.HELVETICA_BOLD, 13f, availW)
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA_BOLD, 13f)
                        cs.setNonStrokingColor(0f, 0f, 0f)
                        cs.newLineAtOffset(margin, y - 14f)
                        runCatching { cs.showText(headerTitle) }
                        cs.endText()
                        y -= 26f

                        sheet.rows.forEachIndexed { rIdx, row ->
                            if (y - rowH < margin) newPage()
                            for (offset in 0 until colsInSlice) {
                                val cIdx = colStart + offset
                                val left = margin + offset * colW
                                if (rIdx == 0) {
                                    cs.setNonStrokingColor(0.94f, 0.96f, 0.98f)
                                    cs.addRect(left, y - rowH, colW, rowH)
                                    cs.fill()
                                }
                                cs.setStrokingColor(0.8f, 0.82f, 0.85f)
                                cs.setLineWidth(0.5f)
                                cs.addRect(left, y - rowH, colW, rowH)
                                cs.stroke()
                                val cell = row.getOrNull(cIdx)
                                if (cell != null) {
                                    val text = fitSingleLineText(
                                        FormulaEvaluator.displayValue(cell, sheet),
                                        cellFont,
                                        cellFontSize,
                                        innerCellW,
                                    )
                                    if (text.isNotEmpty()) {
                                        cs.beginText()
                                        cs.setFont(cellFont, cellFontSize)
                                        cs.setNonStrokingColor(0f, 0f, 0f)
                                        cs.newLineAtOffset(left + 4f, y - 13f)
                                        runCatching { cs.showText(text) }
                                        cs.endText()
                                    }
                                }
                            }
                            y -= rowH
                        }
                    } finally {
                        cs.close()
                    }
                    colStart = colEnd
                }
            }
            if (doc.numberOfPages == 0) doc.addPage(PDPage(landscape))
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    fun pptxToPdf(presentation: PptxPresentation): ByteArray {
        PDDocument().use { doc ->
            val slideRect = PDRectangle(960f, 540f)
            val margin = 44f
            val contentW = slideRect.width - margin * 2
            val titleFont = PDType1Font.HELVETICA_BOLD
            val bodyFont = PDType1Font.HELVETICA
            presentation.slides.forEachIndexed { idx, slide ->
                var page = PDPage(slideRect)
                doc.addPage(page)
                var cs = PDPageContentStream(doc, page)
                var y = slideRect.height - margin

                fun finishSlidePage() {
                    cs.beginText()
                    cs.setFont(bodyFont, 10f)
                    cs.setNonStrokingColor(0.45f, 0.45f, 0.45f)
                    cs.newLineAtOffset(slideRect.width - margin - 40f, 20f)
                    runCatching { cs.showText("${idx + 1} / ${presentation.slides.size}") }
                    cs.endText()
                    cs.close()
                }

                fun newContinuationPage() {
                    finishSlidePage()
                    page = PDPage(slideRect)
                    doc.addPage(page)
                    cs = PDPageContentStream(doc, page)
                    y = slideRect.height - margin
                }

                try {
                    if (slide.title.isNotBlank()) {
                        val titleMaxChars = (contentW / (24f * 0.56f)).toInt().coerceAtLeast(16)
                        val titleLines = PdfAnnotationUtils.wrapLinesForWidth(sanitizePdfText(slide.title), titleMaxChars)
                        for (tLine in titleLines) {
                            if (y - 30f < margin) newContinuationPage()
                            val safeTitle = fitSingleLineText(tLine, titleFont, 24f, contentW)
                            cs.beginText()
                            cs.setFont(titleFont, 24f)
                            cs.setNonStrokingColor(0.06f, 0.09f, 0.16f)
                            cs.newLineAtOffset(margin, y - 24f)
                            runCatching { cs.showText(safeTitle) }
                            cs.endText()
                            y -= 30f
                        }
                        y -= 14f
                    }
                    val firstPageImages = slide.images.take(2)
                    val remainingImages = slide.images.drop(2)
                    val textW = if (firstPageImages.isNotEmpty()) contentW * 0.56f else contentW
                    val maxChars = (textW / 9.5f).toInt().coerceAtLeast(18)

                    firstPageImages.forEachIndexed { imgIdx, imgBytes ->
                        val img = runCatching { ImageIO.read(ByteArrayInputStream(imgBytes)) }.getOrNull()
                        if (img != null) {
                            val imgW = img.width.coerceAtLeast(1).toFloat()
                            val imgH = img.height.coerceAtLeast(1).toFloat()
                            val boxLeft = margin + contentW * 0.60f
                            val boxW = contentW * 0.40f
                            val totalBoxH = slideRect.height - margin * 2 - 40f
                            val slotGap = 10f
                            val slotH = if (firstPageImages.size == 1) totalBoxH else (totalBoxH - slotGap) / 2f
                            val scale = min(boxW / imgW, slotH / imgH)
                            val drawW = imgW * scale
                            val drawH = imgH * scale
                            val slotTop = slideRect.height - margin - 36f - imgIdx * (slotH + slotGap)
                            val pdImg = LosslessFactory.createFromImage(doc, img)
                            cs.drawImage(pdImg, boxLeft, slotTop - drawH, drawW, drawH)
                        }
                    }

                    for (bullet in slide.bodyParagraphs) {
                        val lines = PdfAnnotationUtils.wrapLinesForWidth(sanitizePdfText("-  $bullet"), maxChars)
                        for (line in lines) {
                            if (y - 22f < margin) {
                                newContinuationPage()
                            }
                            val safeLine = fitSingleLineText(line, bodyFont, 14f, textW)
                            cs.beginText()
                            cs.setFont(bodyFont, 14f)
                            cs.setNonStrokingColor(0.20f, 0.25f, 0.33f)
                            cs.newLineAtOffset(margin, y - 14f)
                            runCatching { cs.showText(safeLine) }
                            cs.endText()
                            y -= 20f
                        }
                        y -= 6f
                    }

                    if (remainingImages.isNotEmpty()) {
                        remainingImages.chunked(2).forEach { pair ->
                            newContinuationPage()
                            val colGap = 16f
                            val slotW = (contentW - colGap) / 2f
                            val slotH = slideRect.height - margin * 2 - 20f
                            pair.forEachIndexed { colIdx, imgBytes ->
                                val img = runCatching { ImageIO.read(ByteArrayInputStream(imgBytes)) }.getOrNull() ?: return@forEachIndexed
                                val imgW = img.width.coerceAtLeast(1).toFloat()
                                val imgH = img.height.coerceAtLeast(1).toFloat()
                                val scale = min(slotW / imgW, slotH / imgH)
                                val drawW = imgW * scale
                                val drawH = imgH * scale
                                val x = margin + colIdx * (slotW + colGap)
                                val pdImg = LosslessFactory.createFromImage(doc, img)
                                cs.drawImage(pdImg, x, slideRect.height - margin - drawH, drawW, drawH)
                            }
                        }
                    }

                    finishSlidePage()
                } catch (t: Throwable) {
                    runCatching { cs.close() }
                    throw t
                }
            }
            if (doc.numberOfPages == 0) doc.addPage(PDPage(slideRect))
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    private fun downscaleBufferedImage(src: BufferedImage, maxDimension: Int): BufferedImage {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDimension) return src
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (src.height * ratio).roundToInt().coerceAtLeast(1)
        val dst = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g2: Graphics2D = dst.createGraphics()
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g2.drawImage(src, 0, 0, w, h, null)
        g2.dispose()
        return dst
    }

    private fun sanitizePdfText(text: String): String =
        text.replace("\r\n", "\n")
            .replace('\r', '\n')
            .map { ch ->
                when {
                    ch == '\n' -> '\n'
                    ch == '•' -> '-'
                    ch.code in 32..126 -> ch
                    else -> ' '
                }
            }
            .joinToString("")

    private fun sanitizeSingleLineText(text: String): String =
        sanitizePdfText(text).replace('\n', ' ')

    private fun fitSingleLineText(text: String, font: PDType1Font, fontSize: Float, maxWidth: Float): String {
        val clean = sanitizeSingleLineText(text)
        if (clean.isEmpty()) return ""
        val measured = runCatching { font.getStringWidth(clean) / 1000f * fontSize }.getOrDefault(clean.length * fontSize * 0.55f)
        if (measured <= maxWidth) return clean
        var end = clean.length
        while (end > 0) {
            val sub = clean.substring(0, end)
            val w = runCatching { font.getStringWidth(sub) / 1000f * fontSize }.getOrDefault(sub.length * fontSize * 0.55f)
            if (w <= maxWidth) return sub
            end--
        }
        return ""
    }

    private fun resolveFont(note: PdfAnnotation.TextNote): PDType1Font = when (note.fontFamily) {
        PdfFontFamily.SANS -> when {
            note.isBold && note.isItalic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
            note.isBold -> PDType1Font.HELVETICA_BOLD
            note.isItalic -> PDType1Font.HELVETICA_OBLIQUE
            else -> PDType1Font.HELVETICA
        }
        PdfFontFamily.SERIF -> when {
            note.isBold && note.isItalic -> PDType1Font.TIMES_BOLD_ITALIC
            note.isBold -> PDType1Font.TIMES_BOLD
            note.isItalic -> PDType1Font.TIMES_ITALIC
            else -> PDType1Font.TIMES_ROMAN
        }
        PdfFontFamily.MONO -> when {
            note.isBold && note.isItalic -> PDType1Font.COURIER_BOLD_OBLIQUE
            note.isBold -> PDType1Font.COURIER_BOLD
            note.isItalic -> PDType1Font.COURIER_OBLIQUE
            else -> PDType1Font.COURIER
        }
    }

    private fun drawInkStroke(cs: PDPageContentStream, stroke: PdfAnnotation.InkStroke, pageW: Float, pageH: Float) {
        if (stroke.points.size < 2) return
        cs.saveGraphicsState()
        val effectiveAlpha = stroke.alpha.coerceIn(0.08f, 1f)
        if (effectiveAlpha < 0.99f) {
            cs.setGraphicsStateParameters(
                PDExtendedGraphicsState().apply {
                    strokingAlphaConstant = effectiveAlpha
                    nonStrokingAlphaConstant = effectiveAlpha
                },
            )
        }
        val (r, g, b) = rgbFloats(stroke.colorArgb)
        cs.setStrokingColor(r, g, b)
        cs.setLineWidth((stroke.strokeWidthNorm * pageW).coerceAtLeast(1f))
        cs.setLineCapStyle(1)
        cs.setLineJoinStyle(1)
        val first = stroke.points.first()
        cs.moveTo(first.first * pageW, (1f - first.second) * pageH)
        for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i]
            cs.lineTo(pt.first * pageW, (1f - pt.second) * pageH)
        }
        cs.stroke()
        cs.restoreGraphicsState()
    }

    private fun drawTextNote(cs: PDPageContentStream, note: PdfAnnotation.TextNote, pageW: Float, pageH: Float) {
        val safeText = sanitizePdfText(note.text).trim()
        if (safeText.isEmpty()) return
        val fontSize = note.fontSizePt.coerceIn(9f, 40f)
        val lineHeight = fontSize * 1.32f
        val padding = 6f
        val boxW = note.widthNorm.coerceIn(0.18f, 0.94f) * pageW
        val innerW = (boxW - padding * 2).coerceAtLeast(16f)
        val avgCharW = fontSize * if (note.fontFamily == PdfFontFamily.MONO) 0.60f else 0.54f
        val maxChars = (innerW / avgCharW).toInt().coerceAtLeast(6)
        val lines = PdfAnnotationUtils.wrapLinesForWidth(safeText, maxChars)
        val boxH = lines.size * lineHeight + padding * 2

        val leftX = (note.xNorm * pageW).coerceIn(4f, (pageW - boxW - 4f).coerceAtLeast(4f))
        val minTopY = (boxH + 4f).coerceAtMost(pageH - 4f)
        val topY = ((1f - note.yNorm) * pageH).coerceIn(minTopY, pageH - 4f)
        val bottomY = (topY - boxH).coerceAtLeast(4f)

        cs.saveGraphicsState()
        if (note.hasBackground) {
            cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 0.90f; strokingAlphaConstant = 0.45f })
            cs.setNonStrokingColor(1f, 1f, 1f)
            cs.addRect(leftX, bottomY, boxW, boxH)
            cs.fill()
            val (br, bg, bb) = rgbFloats(note.colorArgb)
            cs.setStrokingColor(br, bg, bb)
            cs.setLineWidth(0.9f)
            cs.addRect(leftX, bottomY, boxW, boxH)
            cs.stroke()
            cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = 1f })
        }

        val (r, g, b) = rgbFloats(note.colorArgb)
        val font = resolveFont(note)
        cs.setNonStrokingColor(r, g, b)
        lines.forEachIndexed { idx, line ->
            if (line.isEmpty()) return@forEachIndexed
            val measuredW = runCatching { font.getStringWidth(line) / 1000f * fontSize }.getOrDefault(line.length * avgCharW)
            val alignOffset = AnnotationHitTest.computeAlignedLineOffsetX(innerW, measuredW, note.textAlignment)
            val baselineY = (topY - padding - fontSize - idx * lineHeight).coerceAtLeast(6f)
            cs.beginText()
            cs.setFont(font, fontSize)
            cs.newLineAtOffset(leftX + padding + alignOffset, baselineY)
            runCatching { cs.showText(line) }
            cs.endText()
        }
        cs.restoreGraphicsState()
    }

    private fun drawShape(cs: PDPageContentStream, shape: PdfAnnotation.ShapeItem, pageW: Float, pageH: Float) {
        val x1 = shape.startXNorm * pageW
        val y1 = (1f - shape.startYNorm) * pageH
        val x2 = shape.endXNorm * pageW
        val y2 = (1f - shape.endYNorm) * pageH
        val left = minOf(x1, x2)
        val bottom = minOf(y1, y2)
        val w = kotlin.math.abs(x2 - x1)
        val h = kotlin.math.abs(y2 - y1)
        val lineW = (shape.strokeWidthNorm * pageW).coerceIn(1.2f, 16f)

        cs.saveGraphicsState()
        val effectiveAlpha = shape.alpha.coerceIn(0.10f, 1f)
        if (shape.shapeType != PdfShapeType.REDACT_BOX && effectiveAlpha < 0.99f) {
            cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { strokingAlphaConstant = effectiveAlpha; nonStrokingAlphaConstant = effectiveAlpha })
        }
        when (shape.shapeType) {
            PdfShapeType.REDACT_BOX -> {
                cs.setNonStrokingColor(0f, 0f, 0f)
                cs.addRect(left, bottom, w, h)
                cs.fill()
            }
            PdfShapeType.RECTANGLE -> {
                val (r, g, b) = rgbFloats(shape.colorArgb)
                cs.setStrokingColor(r, g, b)
                cs.setLineWidth(lineW)
                cs.addRect(left, bottom, w, h)
                cs.stroke()
            }
            PdfShapeType.ARROW -> {
                val (r, g, b) = rgbFloats(shape.colorArgb)
                cs.setStrokingColor(r, g, b)
                cs.setLineWidth(lineW)
                cs.setLineCapStyle(1)
                cs.moveTo(x1, y1)
                cs.lineTo(x2, y2)
                val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                val headLen = 10.0 + lineW * 2.2
                val headAngle = Math.toRadians(28.0)
                cs.moveTo(x2, y2)
                cs.lineTo((x2 - headLen * cos(angle - headAngle)).toFloat(), (y2 - headLen * sin(angle - headAngle)).toFloat())
                cs.moveTo(x2, y2)
                cs.lineTo((x2 - headLen * cos(angle + headAngle)).toFloat(), (y2 - headLen * sin(angle + headAngle)).toFloat())
                cs.stroke()
            }
        }
        cs.restoreGraphicsState()
    }

    private fun drawSignature(cs: PDPageContentStream, sig: PdfAnnotation.SignatureStamp, pageW: Float, pageH: Float) {
        if (sig.strokes.isEmpty()) return
        val boxLeft = sig.xNorm * pageW
        val boxTopY = (1f - sig.yNorm) * pageH
        val boxW = sig.widthNorm * pageW
        val boxH = sig.heightNorm * pageH
        cs.saveGraphicsState()
        val (r, g, b) = rgbFloats(sig.colorArgb)
        cs.setStrokingColor(r, g, b)
        cs.setLineWidth((sig.strokeWidthNorm * pageW).coerceIn(1.2f, 6f))
        cs.setLineCapStyle(1)
        cs.setLineJoinStyle(1)
        for (stroke in sig.strokes) {
            if (stroke.size < 2) continue
            val first = stroke.first()
            cs.moveTo(boxLeft + first.first * boxW, boxTopY - first.second * boxH)
            for (i in 1 until stroke.size) {
                val pt = stroke[i]
                cs.lineTo(boxLeft + pt.first * boxW, boxTopY - pt.second * boxH)
            }
            cs.stroke()
        }
        cs.restoreGraphicsState()
    }

    private fun drawImageStamp(doc: PDDocument, cs: PDPageContentStream, stamp: PdfAnnotation.ImageStamp, pageW: Float, pageH: Float) {
        if (stamp.imageBytes.isEmpty()) return
        val img = runCatching { ImageIO.read(ByteArrayInputStream(stamp.imageBytes)) }.getOrNull() ?: return
        val pdImage = runCatching { LosslessFactory.createFromImage(doc, img) }.getOrElse {
            JPEGFactory.createFromImage(doc, img, 0.90f)
        }
        val boxW = (stamp.widthNorm * pageW).coerceAtLeast(8f)
        val boxH = (stamp.heightNorm * pageH).coerceAtLeast(8f)
        val imgW = img.width.coerceAtLeast(1).toFloat()
        val imgH = img.height.coerceAtLeast(1).toFloat()
        val scale = min(boxW / imgW, boxH / imgH)
        val drawW = (imgW * scale).coerceAtLeast(8f)
        val drawH = (imgH * scale).coerceAtLeast(8f)
        val boxLeftX = (stamp.xNorm * pageW).coerceIn(0f, (pageW - boxW).coerceAtLeast(0f))
        val boxBottomY = ((1f - stamp.yNorm - stamp.heightNorm) * pageH).coerceIn(0f, (pageH - boxH).coerceAtLeast(0f))
        val leftX = (boxLeftX + (boxW - drawW) / 2f).coerceIn(0f, (pageW - drawW).coerceAtLeast(0f))
        val bottomY = (boxBottomY + (boxH - drawH) / 2f).coerceIn(0f, (pageH - drawH).coerceAtLeast(0f))
        cs.saveGraphicsState()
        cs.drawImage(pdImage, leftX, bottomY, drawW, drawH)
        cs.restoreGraphicsState()
    }

    private fun rgbFloats(argb: Int): Triple<Float, Float, Float> {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return Triple(r, g, b)
    }
}
