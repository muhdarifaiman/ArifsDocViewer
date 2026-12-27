package com.arifsdocviewer.app.engine.pdf

import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class PdfShapeType(val label: String) {
    RECTANGLE("Box"),
    ARROW("Arrow"),
    REDACT_BOX("Redact"),
}

enum class PdfFontFamily(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono"),
}

enum class PdfTextAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
}

sealed class PdfAnnotation {
    abstract val id: String
    abstract val pageIndex: Int

    data class InkStroke(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val points: List<Pair<Float, Float>>, // normalized 0..1 (x, y from top-left)
        val colorArgb: Int,
        val strokeWidthNorm: Float = 0.005f,
        val isHighlighter: Boolean = false,
        val alpha: Float = if (isHighlighter) 0.35f else 1f,
    ) : PdfAnnotation()

    data class TextNote(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val xNorm: Float, // top-left X of text box (0..1)
        val yNorm: Float, // top-left Y of text box (0..1)
        val widthNorm: Float = 0.46f,
        val text: String,
        val colorArgb: Int,
        val fontSizePt: Float = 14f,
        val fontFamily: PdfFontFamily = PdfFontFamily.SANS,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val hasBackground: Boolean = true,
        val textAlignment: PdfTextAlignment = PdfTextAlignment.LEFT,
    ) : PdfAnnotation()

    data class ShapeItem(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val startXNorm: Float,
        val startYNorm: Float,
        val endXNorm: Float,
        val endYNorm: Float,
        val shapeType: PdfShapeType,
        val colorArgb: Int,
        val strokeWidthNorm: Float = 0.004f,
        val alpha: Float = 1f,
    ) : PdfAnnotation()

    data class SignatureStamp(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val xNorm: Float,
        val yNorm: Float,
        val widthNorm: Float = 0.34f,
        val heightNorm: Float = 0.12f,
        val strokes: List<List<Pair<Float, Float>>>, // each stroke in 0..1 box coords
        val colorArgb: Int = 0xFF0F172A.toInt(),
        val strokeWidthNorm: Float = 0.0032f,
    ) : PdfAnnotation()

    data class ImageStamp(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val xNorm: Float,
        val yNorm: Float,
        val widthNorm: Float = 0.36f,
        val heightNorm: Float = 0.24f,
        val imageBytes: ByteArray,
    ) : PdfAnnotation() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ImageStamp) return false
            return id == other.id &&
                pageIndex == other.pageIndex &&
                xNorm == other.xNorm &&
                yNorm == other.yNorm &&
                widthNorm == other.widthNorm &&
                heightNorm == other.heightNorm &&
                imageBytes.contentEquals(other.imageBytes)
        }

        override fun hashCode(): Int {
            var result = id.hashCode()
            result = 31 * result + pageIndex
            result = 31 * result + xNorm.hashCode()
            result = 31 * result + yNorm.hashCode()
            result = 31 * result + widthNorm.hashCode()
            result = 31 * result + heightNorm.hashCode()
            result = 31 * result + imageBytes.contentHashCode()
            return result
        }
    }
}

object PdfAnnotationEngine {

    fun encodeSignatureStrokes(strokes: List<List<Pair<Float, Float>>>): String =
        strokes.filter { it.size >= 2 }.joinToString(";") { stroke ->
            stroke.joinToString(",") { (x, y) -> "$x:$y" }
        }

    fun decodeSignatureStrokes(encoded: String?): List<List<Pair<Float, Float>>> {
        if (encoded.isNullOrBlank()) return emptyList()
        return encoded.split(";").mapNotNull { strokeStr ->
            val pts = strokeStr.split(",").mapNotNull { ptStr ->
                val parts = ptStr.split(":")
                if (parts.size == 2) {
                    val x = parts[0].toFloatOrNull()
                    val y = parts[1].toFloatOrNull()
                    if (x != null && y != null) x to y else null
                } else null
            }
            if (pts.size >= 2) pts else null
        }
    }

    /**
     * Wraps plain text into lines that fit within [maxCharsPerLine], respecting explicit newlines
     * and breaking overly long words cleanly.
     */
    fun wrapLinesForWidth(text: String, maxCharsPerLine: Int): List<String> {
        val limit = maxCharsPerLine.coerceAtLeast(4)
        val result = ArrayList<String>()
        for (rawLine in text.split('\n')) {
            val words = rawLine.trimEnd().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                result.add("")
                continue
            }
            val current = StringBuilder()
            for (word in words) {
                if (current.isEmpty()) {
                    if (word.length <= limit) {
                        current.append(word)
                    } else {
                        var idx = 0
                        while (idx < word.length) {
                            val end = (idx + limit).coerceAtMost(word.length)
                            val chunk = word.substring(idx, end)
                            if (end < word.length) result.add(chunk) else current.append(chunk)
                            idx = end
                        }
                    }
                } else if (current.length + 1 + word.length <= limit) {
                    current.append(' ').append(word)
                } else {
                    result.add(current.toString())
                    current.setLength(0)
                    if (word.length <= limit) {
                        current.append(word)
                    } else {
                        var idx = 0
                        while (idx < word.length) {
                            val end = (idx + limit).coerceAtMost(word.length)
                            val chunk = word.substring(idx, end)
                            if (end < word.length) result.add(chunk) else current.append(chunk)
                            idx = end
                        }
                    }
                }
            }
            if (current.isNotEmpty()) {
                result.add(current.toString())
            }
        }
        return result
    }

    /**
     * Affine transform mapping upright visual page coordinates `(0..visualWidth, 0..visualHeight)`
     * (origin at visual bottom-left, y increasing upward) into raw PDF page user-space coordinates,
     * accounting for `/CropBox` origin and clockwise `/Rotate` (`0`, `90`, `180`, `270`).
     */
    data class PageVisualTransform(
        val visualWidth: Float,
        val visualHeight: Float,
        val a: Float,
        val b: Float,
        val c: Float,
        val d: Float,
        val e: Float,
        val f: Float,
    ) {
        fun transformPoint(vx: Float, vy: Float): Pair<Float, Float> {
            val px = a * vx + c * vy + e
            val py = b * vx + d * vy + f
            return px to py
        }
    }

    /**
     * Computes the exact PDF CTM mapping upright visual coordinates to raw PDF page space.
     */
    fun computeVisualTransform(
        lowerLeftX: Float,
        lowerLeftY: Float,
        rawWidth: Float,
        rawHeight: Float,
        rotationDegrees: Int,
    ): PageVisualTransform {
        val rot = ((rotationDegrees % 360) + 360) % 360
        return when (rot) {
            90 -> PageVisualTransform(
                visualWidth = rawHeight,
                visualHeight = rawWidth,
                a = 0f,
                b = 1f,
                c = -1f,
                d = 0f,
                e = lowerLeftX + rawWidth,
                f = lowerLeftY,
            )
            180 -> PageVisualTransform(
                visualWidth = rawWidth,
                visualHeight = rawHeight,
                a = -1f,
                b = 0f,
                c = 0f,
                d = -1f,
                e = lowerLeftX + rawWidth,
                f = lowerLeftY + rawHeight,
            )
            270 -> PageVisualTransform(
                visualWidth = rawHeight,
                visualHeight = rawWidth,
                a = 0f,
                b = -1f,
                c = 1f,
                d = 0f,
                e = lowerLeftX,
                f = lowerLeftY + rawHeight,
            )
            else -> PageVisualTransform(
                visualWidth = rawWidth,
                visualHeight = rawHeight,
                a = 1f,
                b = 0f,
                c = 0f,
                d = 1f,
                e = lowerLeftX,
                f = lowerLeftY,
            )
        }
    }

    /**
     * Remaps annotation `pageIndex` values when pages are reordered or deleted in Organize mode.
     * Any annotation attached to a page that was removed from `newOps` is dropped.
     */
    fun remapAnnotationsForPageOps(
        oldOps: List<PageOperation>,
        newOps: List<PageOperation>,
        annotations: List<PdfAnnotation>,
    ): List<PdfAnnotation> {
        if (annotations.isEmpty()) return annotations
        val newIndexByOriginal = HashMap<Int, Int>(newOps.size)
        newOps.forEachIndexed { idx, op ->
            if (!newIndexByOriginal.containsKey(op.originalIndex)) {
                newIndexByOriginal[op.originalIndex] = idx
            }
        }
        return annotations.mapNotNull { ann ->
            val oldOp = oldOps.getOrNull(ann.pageIndex) ?: return@mapNotNull null
            val newDisplayIdx = newIndexByOriginal[oldOp.originalIndex] ?: return@mapNotNull null
            if (newDisplayIdx == ann.pageIndex) {
                ann
            } else {
                when (ann) {
                    is PdfAnnotation.InkStroke -> ann.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.TextNote -> ann.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.ShapeItem -> ann.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.SignatureStamp -> ann.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.ImageStamp -> ann.copy(pageIndex = newDisplayIdx)
                }
            }
        }
    }

    /**
     * Burns all annotations (pen strokes, translucent highlights, styled/aligned text boxes, shapes,
     * blackout redaction boxes, vector signatures, and image stamps) permanently into the PDF bytes.
     */
    fun burnAnnotationsIntoPdf(
        pdfBytes: ByteArray,
        annotations: List<PdfAnnotation>,
    ): ByteArray {
        if (annotations.isEmpty()) return pdfBytes
        val byPage = annotations.groupBy { it.pageIndex }

        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { doc ->
            for ((pageIdx, pageAnns) in byPage) {
                if (pageIdx !in 0 until doc.numberOfPages) continue
                val page = doc.getPage(pageIdx)
                val box = page.cropBox ?: page.mediaBox
                val transform = computeVisualTransform(
                    lowerLeftX = box.lowerLeftX,
                    lowerLeftY = box.lowerLeftY,
                    rawWidth = box.width,
                    rawHeight = box.height,
                    rotationDegrees = page.rotation,
                )
                val pageW = transform.visualWidth
                val pageH = transform.visualHeight

                PDPageContentStream(
                    doc,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true,
                ).use { cs ->
                    cs.saveGraphicsState()
                    cs.transform(
                        Matrix(
                            transform.a,
                            transform.b,
                            transform.c,
                            transform.d,
                            transform.e,
                            transform.f,
                        ),
                    )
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

    private fun drawInkStroke(
        cs: PDPageContentStream,
        stroke: PdfAnnotation.InkStroke,
        pageW: Float,
        pageH: Float,
    ) {
        if (stroke.points.size < 2) return
        cs.saveGraphicsState()
        val effectiveAlpha = stroke.alpha.coerceIn(0.08f, 1f)
        if (effectiveAlpha < 0.99f) {
            val gs = PDExtendedGraphicsState().apply {
                strokingAlphaConstant = effectiveAlpha
                nonStrokingAlphaConstant = effectiveAlpha
            }
            cs.setGraphicsStateParameters(gs)
        }
        val (r, g, b) = rgbFloats(stroke.colorArgb)
        cs.setStrokingColor(r, g, b)
        cs.setLineWidth((stroke.strokeWidthNorm * pageW).coerceAtLeast(1f))
        cs.setLineCapStyle(1) // Round cap
        cs.setLineJoinStyle(1) // Round join

        val first = stroke.points.first()
        cs.moveTo(first.first * pageW, (1f - first.second) * pageH)
        for (i in 1 until stroke.points.size) {
            val pt = stroke.points[i]
            cs.lineTo(pt.first * pageW, (1f - pt.second) * pageH)
        }
        cs.stroke()
        cs.restoreGraphicsState()
    }

    private fun drawTextNote(
        cs: PDPageContentStream,
        note: PdfAnnotation.TextNote,
        pageW: Float,
        pageH: Float,
    ) {
        val safeText = note.text.map { ch ->
            if (ch == '\n' || ch.code in 32..126) ch else ' '
        }.joinToString("").trim()
        if (safeText.isEmpty()) return

        val fontSize = note.fontSizePt.coerceIn(9f, 40f)
        val lineHeight = fontSize * 1.32f
        val padding = 6f
        val boxW = (note.widthNorm.coerceIn(0.18f, 0.94f) * pageW)
        val innerW = (boxW - padding * 2).coerceAtLeast(16f)
        val avgCharW = fontSize * if (note.fontFamily == PdfFontFamily.MONO) 0.60f else 0.54f
        val maxChars = (innerW / avgCharW).toInt().coerceAtLeast(6)
        val lines = wrapLinesForWidth(safeText, maxChars)
        val boxH = lines.size * lineHeight + padding * 2

        val leftX = (note.xNorm * pageW).coerceIn(4f, (pageW - boxW - 4f).coerceAtLeast(4f))
        val topY = ((1f - note.yNorm) * pageH).coerceIn(boxH + 4f, pageH - 4f)
        val bottomY = (topY - boxH).coerceAtLeast(4f)

        cs.saveGraphicsState()
        if (note.hasBackground) {
            val bgGs = PDExtendedGraphicsState().apply {
                nonStrokingAlphaConstant = 0.90f
                strokingAlphaConstant = 0.45f
            }
            cs.setGraphicsStateParameters(bgGs)
            cs.setNonStrokingColor(1f, 1f, 1f)
            cs.addRect(leftX, bottomY, boxW, boxH)
            cs.fill()

            val (br, bg, bb) = rgbFloats(note.colorArgb)
            cs.setStrokingColor(br, bg, bb)
            cs.setLineWidth(0.9f)
            cs.addRect(leftX, bottomY, boxW, boxH)
            cs.stroke()

            val fullGs = PDExtendedGraphicsState().apply {
                nonStrokingAlphaConstant = 1f
            }
            cs.setGraphicsStateParameters(fullGs)
        }

        val (r, g, b) = rgbFloats(note.colorArgb)
        val font = resolveFont(note)
        cs.setNonStrokingColor(r, g, b)
        lines.forEachIndexed { idx, line ->
            if (line.isEmpty()) return@forEachIndexed
            val measuredW = runCatching {
                font.getStringWidth(line) / 1000f * fontSize
            }.getOrDefault(line.length * avgCharW)
            val alignOffset = AnnotationHitTest.computeAlignedLineOffsetX(
                boxInnerWidth = innerW,
                lineWidth = measuredW,
                alignment = note.textAlignment,
            )
            val baselineY = (topY - padding - fontSize - idx * lineHeight).coerceAtLeast(6f)
            cs.beginText()
            cs.setFont(font, fontSize)
            cs.newLineAtOffset(leftX + padding + alignOffset, baselineY)
            runCatching { cs.showText(line) }
            cs.endText()
        }
        cs.restoreGraphicsState()
    }

    private fun drawShape(
        cs: PDPageContentStream,
        shape: PdfAnnotation.ShapeItem,
        pageW: Float,
        pageH: Float,
    ) {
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
            val gs = PDExtendedGraphicsState().apply {
                strokingAlphaConstant = effectiveAlpha
                nonStrokingAlphaConstant = effectiveAlpha
            }
            cs.setGraphicsStateParameters(gs)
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
                val headLen = (10.0 + lineW * 2.2)
                val headAngle = Math.toRadians(28.0)
                cs.moveTo(x2, y2)
                cs.lineTo(
                    (x2 - headLen * cos(angle - headAngle)).toFloat(),
                    (y2 - headLen * sin(angle - headAngle)).toFloat(),
                )
                cs.moveTo(x2, y2)
                cs.lineTo(
                    (x2 - headLen * cos(angle + headAngle)).toFloat(),
                    (y2 - headLen * sin(angle + headAngle)).toFloat(),
                )
                cs.stroke()
            }
        }
        cs.restoreGraphicsState()
    }

    private fun drawSignature(
        cs: PDPageContentStream,
        sig: PdfAnnotation.SignatureStamp,
        pageW: Float,
        pageH: Float,
    ) {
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

    private fun drawImageStamp(
        doc: PDDocument,
        cs: PDPageContentStream,
        stamp: PdfAnnotation.ImageStamp,
        pageW: Float,
        pageH: Float,
    ) {
        if (stamp.imageBytes.isEmpty()) return
        val bmp = BitmapFactory.decodeByteArray(stamp.imageBytes, 0, stamp.imageBytes.size) ?: return
        try {
            val pdImage = runCatching {
                LosslessFactory.createFromImage(doc, bmp)
            }.getOrElse {
                JPEGFactory.createFromImage(doc, bmp, 0.90f)
            }
            val leftX = (stamp.xNorm * pageW).coerceIn(0f, pageW)
            val drawW = (stamp.widthNorm * pageW).coerceAtLeast(8f)
            val drawH = (stamp.heightNorm * pageH).coerceAtLeast(8f)
            val bottomY = ((1f - stamp.yNorm - stamp.heightNorm) * pageH).coerceIn(0f, (pageH - drawH).coerceAtLeast(0f))
            cs.saveGraphicsState()
            cs.drawImage(pdImage, leftX, bottomY, drawW, drawH)
            cs.restoreGraphicsState()
        } finally {
            bmp.recycle()
        }
    }

    private fun rgbFloats(argb: Int): Triple<Float, Float, Float> {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return Triple(r, g, b)
    }
}
