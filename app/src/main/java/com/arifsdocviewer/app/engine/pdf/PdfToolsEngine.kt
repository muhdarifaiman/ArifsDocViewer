package com.arifsdocviewer.app.engine.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

/**
 * Pure offline PDF utilities powered by pdfbox-android and Android PdfRenderer.
 */

data class RepairResult(
    val bytes: ByteArray,
    val pageCount: Int,
    val message: String,
)

data class OcrResult(
    val searchablePdfBytes: ByteArray,
    val extractedText: String,
    val pagesProcessed: Int,
)

object PdfToolsEngine {

    fun getPageCount(pdfBytes: ByteArray): Int {
        return PDDocument.load(ByteArrayInputStream(pdfBytes)).use { it.numberOfPages }
    }

    fun mergePdfs(pdfByteList: List<ByteArray>): ByteArray {
        require(pdfByteList.isNotEmpty()) { "At least one PDF is required to merge." }
        val merger = PDFMergerUtility()
        val output = ByteArrayOutputStream()
        merger.destinationStream = output
        for (bytes in pdfByteList) {
            merger.addSource(ByteArrayInputStream(bytes))
        }
        merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly())
        return output.toByteArray()
    }

    fun splitPdf(pdfBytes: ByteArray, ranges: List<IntRange>): List<Pair<String, ByteArray>> {
        require(ranges.isNotEmpty()) { "Specify at least one page range to split." }
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { source ->
            val total = source.numberOfPages
            return ranges.mapIndexedNotNull { idx, range ->
                val validPages = range.filter { it in 0 until total }
                if (validPages.isEmpty()) return@mapIndexedNotNull null
                PDDocument().use { target ->
                    for (pageIdx in validPages) {
                        target.importPage(source.getPage(pageIdx))
                    }
                    val out = ByteArrayOutputStream()
                    target.save(out)
                    val label = "part_${idx + 1}_pages_${validPages.first() + 1}-${validPages.last() + 1}.pdf"
                    label to out.toByteArray()
                }
            }
        }
    }

    fun removePages(pdfBytes: ByteArray, pagesToRemoveZeroBased: Set<Int>): ByteArray {
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            val total = doc.numberOfPages
            val keep = (0 until total).filterNot { it in pagesToRemoveZeroBased }
            require(keep.isNotEmpty()) { "Cannot remove all pages from a PDF." }
            return organizePages(pdfBytes, keep.map { PageOperation(originalIndex = it) })
        }
    }

    fun extractPages(pdfBytes: ByteArray, pagesToExtractZeroBased: List<Int>): ByteArray {
        require(pagesToExtractZeroBased.isNotEmpty()) { "Select at least one page to extract." }
        return organizePages(pdfBytes, pagesToExtractZeroBased.map { PageOperation(originalIndex = it) })
    }

    fun organizePages(pdfBytes: ByteArray, operations: List<PageOperation>): ByteArray {
        require(operations.isNotEmpty()) { "Resulting PDF must have at least one page." }
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { source ->
            val total = source.numberOfPages
            PDDocument().use { target ->
                for (op in operations) {
                    if (op.originalIndex !in 0 until total) continue
                    val imported = target.importPage(source.getPage(op.originalIndex))
                    val currentRot = imported.rotation
                    imported.rotation = (currentRot + op.extraRotationDegrees).mod(360)
                }
                val out = ByteArrayOutputStream()
                target.save(out)
                return out.toByteArray()
            }
        }
    }

    /**
     * Re-parses a potentially damaged PDF with lenient memory/recovery handling
     * and writes a clean PDF with rebuilt xref table and page tree.
     */
    fun repairPdf(pdfBytes: ByteArray): RepairResult {
        PDDocument.load(ByteArrayInputStream(pdfBytes), "", MemoryUsageSetting.setupMainMemoryOnly()).use { source ->
            val pageCount = source.numberOfPages
            PDDocument().use { clean ->
                for (i in 0 until pageCount) {
                    clean.importPage(source.getPage(i))
                }
                val out = ByteArrayOutputStream()
                clean.save(out)
                return RepairResult(
                    bytes = out.toByteArray(),
                    pageCount = pageCount,
                    message = "Rebuilt PDF structure and cross-reference table ($pageCount pages recovered).",
                )
            }
        }
    }

    /**
     * Estimates compressed PDF output size in bytes for a given quality percentage (20..95).
     */
    fun estimateCompressedSizeBytes(originalSizeBytes: Long, qualityPercent: Int): Long {
        if (originalSizeBytes <= 0L) return 0L
        val q = qualityPercent.coerceIn(20, 95)
        // Smooth nonlinear ratio: ~0.24x at 20% quality up to ~0.92x at 95% quality
        val t = (q - 20f) / 75f
        val ratio = 0.24f + 0.68f * (t * t * 0.55f + t * 0.45f)
        return (originalSizeBytes * ratio).toLong().coerceIn(1L, originalSizeBytes)
    }

    fun compressionDescriptor(qualityPercent: Int): String {
        val q = qualityPercent.coerceIn(20, 95)
        return when {
            q >= 78 -> "Light • High clarity"
            q >= 50 -> "Balanced • Recommended"
            else -> "Strong • Smallest size"
        }
    }

    /**
     * Compresses embedded raster images in a PDF by downsampling and re-encoding as JPEG.
     */
    suspend fun compressPdf(
        pdfBytes: ByteArray,
        level: CompressionLevel,
    ): CompressionResult = compressPdf(
        pdfBytes = pdfBytes,
        qualityPercent = (level.jpegQuality * 100).toInt(),
    )

    suspend fun compressPdf(
        pdfBytes: ByteArray,
        qualityPercent: Int,
    ): CompressionResult = withContext(Dispatchers.Default) {
        val q = qualityPercent.coerceIn(20, 95)
        val jpegQuality = q / 100f
        val maxImageDimension = (800 + ((q - 20) * 1400 / 75)).coerceIn(800, 2200)
        var recompressedCount = 0
        val outBytes = PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            for (page in doc.pages) {
                val resources = page.resources ?: continue
                for (name in resources.xObjectNames) {
                    val xObj = runCatching { resources.getXObject(name) }.getOrNull()
                    if (xObj is PDImageXObject) {
                        val bitmap = runCatching { xObj.image }.getOrNull() ?: continue
                        val scaled = downscaleBitmap(bitmap, maxImageDimension)
                        val compressedImage = JPEGFactory.createFromImage(doc, scaled, jpegQuality)
                        resources.put(name, compressedImage)
                        if (scaled !== bitmap) scaled.recycle()
                        bitmap.recycle()
                        recompressedCount++
                    }
                }
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            out.toByteArray()
        }
        val finalBytes = if (outBytes.size < pdfBytes.size) outBytes else pdfBytes
        CompressionResult(
            bytes = finalBytes,
            originalSizeBytes = pdfBytes.size,
            compressedSizeBytes = finalBytes.size,
            imagesRecompressed = recompressedCount,
        )
    }

    /**
     * Converts a list of image URIs (JPG/PNG/WebP) into a multi-page PDF.
     */
    suspend fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        pageSize: PageSizeOption = PageSizeOption.A4,
        marginOption: ImageMarginOption = ImageMarginOption.NORMAL,
        qualityPercent: Int = 88,
    ): ByteArray = withContext(Dispatchers.IO) {
        require(imageUris.isNotEmpty()) { "Select at least one image." }
        val q = qualityPercent.coerceIn(20, 95)
        val jpegQuality = q / 100f
        val maxImageDimension = (800 + ((q - 20) * 1400 / 75)).coerceIn(800, 2200)
        PDDocument().use { doc ->
            for (uri in imageUris) {
                val rawBytes = runCatching {
                    com.arifsdocviewer.app.data.SafFileHelper.readBytes(context, uri)
                }.getOrNull() ?: continue
                val scaled = com.arifsdocviewer.app.data.SafFileHelper.decodeUprightBitmap(rawBytes, maxImageDimension)
                    ?: continue
                try {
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
                } finally {
                    scaled.recycle()
                }
            }
            require(doc.numberOfPages > 0) { "Could not read any of the selected images." }
            val out = ByteArrayOutputStream()
            doc.save(out)
            out.toByteArray()
        }
    }

    /**
     * Encrypts a PDF with a user password (AES-128 via PDFBox StandardProtectionPolicy).
     */
    fun protectPdf(
        pdfBytes: ByteArray,
        userPassword: String,
        ownerPassword: String = userPassword,
    ): ByteArray {
        require(userPassword.isNotEmpty()) { "Password cannot be empty." }
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            val permissions = com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission()
            val policy = com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy(
                ownerPassword,
                userPassword,
                permissions,
            ).apply {
                encryptionKeyLength = 128
            }
            doc.protect(policy)
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    /**
     * Removes password encryption from a protected PDF.
     */
    fun unlockPdf(pdfBytes: ByteArray, password: String): ByteArray {
        PDDocument.load(ByteArrayInputStream(pdfBytes), password).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    /**
     * Stamps a customizable text watermark and/or bottom-centered page numbers on every page.
     */
    fun addWatermarkAndPageNumbers(
        pdfBytes: ByteArray,
        watermarkText: String,
        addPageNumbers: Boolean,
        opacity: Float = 0.25f,
    ): ByteArray = addWatermarkAndPageNumbers(
        pdfBytes = pdfBytes,
        config = WatermarkConfig(
            text = watermarkText,
            opacity = opacity,
            addPageNumbers = addPageNumbers,
        ),
    )

    fun addWatermarkAndPageNumbers(
        pdfBytes: ByteArray,
        config: WatermarkConfig,
    ): ByteArray {
        require(config.text.isNotBlank() || config.addPageNumbers) {
            "Enter watermark text or enable page numbers."
        }
        val cleanWatermark = sanitizeWinAnsi(config.text)
        if (config.text.isNotBlank() && cleanWatermark.isBlank() && !config.addPageNumbers) {
            throw IllegalArgumentException("Watermark text must contain supported Latin characters.")
        }
        val r = (config.colorArgb shr 16) and 0xFF
        val g = (config.colorArgb shr 8) and 0xFF
        val b = config.colorArgb and 0xFF

        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            val total = doc.numberOfPages
            for (idx in 0 until total) {
                val page = doc.getPage(idx)
                val box = page.cropBox ?: page.mediaBox
                val ox = box.lowerLeftX
                val oy = box.lowerLeftY
                PDPageContentStream(
                    doc,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true,
                ).use { cs ->
                    if (cleanWatermark.isNotBlank()) {
                        cs.saveGraphicsState()
                        val gs = com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState().apply {
                            nonStrokingAlphaConstant = config.opacity.coerceIn(0.08f, 0.90f)
                        }
                        cs.setGraphicsStateParameters(gs)
                        cs.setNonStrokingColor(r / 255f, g / 255f, b / 255f)

                        val baseSize = (box.width / (cleanWatermark.length.coerceAtLeast(6) * 0.68f)).coerceIn(18f, 54f)
                        val scale = config.fontSizeScale.coerceIn(0.5f, 1.8f)

                        when (config.position) {
                            WatermarkPosition.DIAGONAL_CENTER -> {
                                val fontSize = (baseSize * scale).coerceIn(14f, 84f)
                                val rad = Math.toRadians(config.rotationDegrees.toDouble())
                                val textW = runCatching {
                                    PDType1Font.HELVETICA_BOLD.getStringWidth(cleanWatermark) / 1000f * fontSize
                                }.getOrElse { cleanWatermark.length * fontSize * 0.55f }
                                val cx = ox + box.width / 2f
                                val cy = oy + box.height / 2f
                                val cosR = kotlin.math.cos(rad).toFloat()
                                val sinR = kotlin.math.sin(rad).toFloat()
                                val tx = cx - (textW / 2f) * cosR + (fontSize * 0.35f) * sinR
                                val ty = cy - (textW / 2f) * sinR - (fontSize * 0.35f) * cosR
                                cs.beginText()
                                cs.setFont(PDType1Font.HELVETICA_BOLD, fontSize)
                                cs.setTextMatrix(com.tom_roush.pdfbox.util.Matrix.getRotateInstance(rad, tx, ty))
                                runCatching { cs.showText(cleanWatermark) }
                                cs.endText()
                            }
                            WatermarkPosition.TILED -> {
                                val fontSize = (baseSize * 0.48f * scale).coerceIn(11f, 36f)
                                val rad = Math.toRadians(config.rotationDegrees.toDouble())
                                val cols = 3
                                val rows = 4
                                for (row in 0 until rows) {
                                    for (col in 0 until cols) {
                                        val tx = ox + box.width * (0.10f + col * 0.32f)
                                        val ty = oy + box.height * (0.14f + row * 0.24f)
                                        cs.beginText()
                                        cs.setFont(PDType1Font.HELVETICA_BOLD, fontSize)
                                        cs.setTextMatrix(com.tom_roush.pdfbox.util.Matrix.getRotateInstance(rad, tx, ty))
                                        runCatching { cs.showText(cleanWatermark) }
                                        cs.endText()
                                    }
                                }
                            }
                            WatermarkPosition.TOP_HEADER -> {
                                val fontSize = (14f * scale).coerceIn(10f, 32f)
                                val estW = runCatching {
                                    PDType1Font.HELVETICA_BOLD.getStringWidth(cleanWatermark) / 1000f * fontSize
                                }.getOrElse { cleanWatermark.length * fontSize * 0.55f }
                                cs.beginText()
                                cs.setFont(PDType1Font.HELVETICA_BOLD, fontSize)
                                cs.newLineAtOffset(ox + ((box.width - estW) / 2f).coerceAtLeast(24f), oy + box.height - 36f)
                                runCatching { cs.showText(cleanWatermark) }
                                cs.endText()
                            }
                            WatermarkPosition.BOTTOM_FOOTER -> {
                                val fontSize = (14f * scale).coerceIn(10f, 32f)
                                val estW = runCatching {
                                    PDType1Font.HELVETICA_BOLD.getStringWidth(cleanWatermark) / 1000f * fontSize
                                }.getOrElse { cleanWatermark.length * fontSize * 0.55f }
                                val footerY = if (config.addPageNumbers) 38f else 22f
                                cs.beginText()
                                cs.setFont(PDType1Font.HELVETICA_BOLD, fontSize)
                                cs.newLineAtOffset(ox + ((box.width - estW) / 2f).coerceAtLeast(24f), oy + footerY)
                                runCatching { cs.showText(cleanWatermark) }
                                cs.endText()
                            }
                        }
                        cs.restoreGraphicsState()
                    }
                    if (config.addPageNumbers) {
                        cs.saveGraphicsState()
                        val label = "${idx + 1} / $total"
                        val labelW = runCatching {
                            PDType1Font.HELVETICA.getStringWidth(label) / 1000f * 10f
                        }.getOrElse { label.length * 5.2f }
                        cs.setNonStrokingColor(0.35f, 0.35f, 0.35f)
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA, 10f)
                        cs.newLineAtOffset(ox + (box.width - labelW) / 2f, oy + 16f)
                        runCatching { cs.showText(label) }
                        cs.endText()
                        cs.restoreGraphicsState()
                    }
                }
            }
            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    /**
     * Searches for a case-insensitive query across all PDF pages and returns 0-indexed matching page numbers.
     */
    fun searchTextInPdf(pdfBytes: ByteArray, query: String): List<Int> {
        if (query.isBlank()) return emptyList()
        val matches = ArrayList<Int>()
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            val stripper = com.tom_roush.pdfbox.text.PDFTextStripper()
            for (pageNum in 1..doc.numberOfPages) {
                stripper.startPage = pageNum
                stripper.endPage = pageNum
                val text = runCatching { stripper.getText(doc) }.getOrDefault("")
                if (text.contains(query, ignoreCase = true)) {
                    matches.add(pageNum - 1)
                }
            }
        }
        return matches
    }

    /**
     * Runs on-device Google ML Kit OCR on every page of the PDF, embeds an invisible
     * searchable text layer onto each page, and returns both the searchable PDF and extracted text.
     */
    suspend fun ocrPdf(
        context: Context,
        pdfBytes: ByteArray,
        onProgress: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> },
    ): OcrResult = withContext(Dispatchers.Default) {
        val tempFile = File(context.cacheDir, "ocr_src_${System.currentTimeMillis()}.pdf")
        tempFile.writeBytes(pdfBytes)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val fullTextBuilder = StringBuilder()

        try {
            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val totalPages = renderer.pageCount
                    PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
                        for (pageIdx in 0 until totalPages) {
                            onProgress(pageIdx + 1, totalPages)
                            val pageBitmap = renderer.openPage(pageIdx).use { page ->
                                val maxOcrDim = 2200f
                                val longest = maxOf(page.width, page.height).coerceAtLeast(1).toFloat()
                                val scale = min(2.0f, maxOcrDim / longest)
                                val bmp = Bitmap.createBitmap(
                                    (page.width * scale).toInt().coerceAtLeast(1),
                                    (page.height * scale).toInt().coerceAtLeast(1),
                                    Bitmap.Config.ARGB_8888,
                                )
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }

                            try {
                                val visionText = recognizer.process(InputImage.fromBitmap(pageBitmap, 0)).await()
                                if (visionText.text.isNotBlank()) {
                                    fullTextBuilder.append("--- Page ").append(pageIdx + 1).append(" ---\n")
                                    fullTextBuilder.append(visionText.text).append("\n\n")
                                }

                                if (pageIdx < doc.numberOfPages) {
                                    val pdPage = doc.getPage(pageIdx)
                                    val pageBox = pdPage.cropBox ?: pdPage.mediaBox
                                    val rot = ((pdPage.rotation % 360) + 360) % 360
                                    val bw = pageBitmap.width.coerceAtLeast(1).toFloat()
                                    val bh = pageBitmap.height.coerceAtLeast(1).toFloat()

                                    PDPageContentStream(
                                        doc,
                                        pdPage,
                                        PDPageContentStream.AppendMode.APPEND,
                                        true,
                                        true,
                                    ).use { cs ->
                                        cs.setRenderingMode(RenderingMode.NEITHER)
                                        for (block in visionText.textBlocks) {
                                            for (line in block.lines) {
                                                val box = line.boundingBox ?: continue
                                                val safeText = sanitizeWinAnsi(line.text)
                                                if (safeText.isBlank()) continue
                                                val uLeft = (box.left / bw).coerceIn(0f, 1f)
                                                val uBottom = (box.bottom / bh).coerceIn(0f, 1f)
                                                val hFrac = (box.height() / bh).coerceIn(0f, 1f)

                                                val (fontSize, textMatrix) = when (rot) {
                                                    90 -> {
                                                        val fs = (hFrac * pageBox.width * 0.85f).coerceIn(6f, 48f)
                                                        val px = pageBox.lowerLeftX + uBottom * pageBox.width
                                                        val py = pageBox.lowerLeftY + uLeft * pageBox.height
                                                        fs to com.tom_roush.pdfbox.util.Matrix.getRotateInstance(Math.PI / 2.0, px, py)
                                                    }
                                                    180 -> {
                                                        val fs = (hFrac * pageBox.height * 0.85f).coerceIn(6f, 48f)
                                                        val px = pageBox.upperRightX - uLeft * pageBox.width
                                                        val py = pageBox.lowerLeftY + uBottom * pageBox.height
                                                        fs to com.tom_roush.pdfbox.util.Matrix.getRotateInstance(Math.PI, px, py)
                                                    }
                                                    270 -> {
                                                        val fs = (hFrac * pageBox.width * 0.85f).coerceIn(6f, 48f)
                                                        val px = pageBox.upperRightX - uBottom * pageBox.width
                                                        val py = pageBox.upperRightY - uLeft * pageBox.height
                                                        fs to com.tom_roush.pdfbox.util.Matrix.getRotateInstance(-Math.PI / 2.0, px, py)
                                                    }
                                                    else -> {
                                                        val fs = (hFrac * pageBox.height * 0.85f).coerceIn(6f, 48f)
                                                        val px = pageBox.lowerLeftX + uLeft * pageBox.width
                                                        val py = pageBox.upperRightY - uBottom * pageBox.height
                                                        fs to com.tom_roush.pdfbox.util.Matrix.getTranslateInstance(px, py)
                                                    }
                                                }
                                                cs.beginText()
                                                cs.setFont(PDType1Font.HELVETICA, fontSize)
                                                cs.setTextMatrix(textMatrix)
                                                runCatching { cs.showText(safeText) }
                                                cs.endText()
                                            }
                                        }
                                    }
                                }
                            } finally {
                                pageBitmap.recycle()
                            }
                        }

                        val out = ByteArrayOutputStream()
                        doc.save(out)
                        OcrResult(
                            searchablePdfBytes = out.toByteArray(),
                            extractedText = fullTextBuilder.toString().trim(),
                            pagesProcessed = totalPages,
                        )
                    }
                }
            }
        } finally {
            recognizer.close()
            tempFile.delete()
        }
    }

    /**
     * Renders lightweight page thumbnails for the Organize / Remove / Extract PDF screens.
     */
    suspend fun renderThumbnails(
        context: Context,
        pdfBytes: ByteArray,
        targetWidthPx: Int = 240,
        maxPages: Int = 120,
    ): List<Bitmap> = withContext(Dispatchers.Default) {
        val tempFile = File(context.cacheDir, "thumb_${System.currentTimeMillis()}.pdf")
        tempFile.writeBytes(pdfBytes)
        try {
            ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount.coerceAtMost(maxPages)
                    val maxHeightPx = (targetWidthPx * 3).coerceIn(targetWidthPx, 2400)
                    List(count) { index ->
                        renderer.openPage(index).use { page ->
                            val pageW = page.width.coerceAtLeast(1)
                            val pageH = page.height.coerceAtLeast(1)
                            val scale = min(targetWidthPx.toFloat() / pageW, maxHeightPx.toFloat() / pageH)
                            val width = (pageW * scale).toInt().coerceAtLeast(1)
                            val height = (pageH * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun downscaleBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun sanitizeWinAnsi(input: String): String =
        input.map { ch ->
            when {
                ch.code in 32..126 || ch.code in 160..255 -> ch
                ch == '\u2013' || ch == '\u2014' -> '-'
                ch == '\u2018' || ch == '\u2019' -> '\''
                ch == '\u201C' || ch == '\u201D' -> '"'
                ch == '\u2022' -> '*'
                else -> ' '
            }
        }.joinToString("").trim()
}
