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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object PdfAnnotationEngine {

    fun encodeSignatureStrokes(strokes: List<List<Pair<Float, Float>>>): String =
        PdfAnnotationUtils.encodeSignatureStrokes(strokes)

    fun decodeSignatureStrokes(encoded: String?): List<List<Pair<Float, Float>>> =
        PdfAnnotationUtils.decodeSignatureStrokes(encoded)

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
            val newOp = newOps[newDisplayIdx]
            val deltaDeg = ((newOp.extraRotationDegrees - oldOp.extraRotationDegrees) % 360 + 360) % 360
            val rotated = if (deltaDeg != 0) rotateAnnotationCoordinates(ann, deltaDeg) else ann
            if (newDisplayIdx == rotated.pageIndex) {
                rotated
            } else {
                when (rotated) {
                    is PdfAnnotation.InkStroke -> rotated.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.TextNote -> rotated.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.ShapeItem -> rotated.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.SignatureStamp -> rotated.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.ImageStamp -> rotated.copy(pageIndex = newDisplayIdx)
                }
            }
        }
    }

    /**
     * Rotates all annotations on [pageIndex] clockwise by [deltaDegrees] (multiples of 90).
     */
    fun rotateAnnotationsForPage(
        annotations: List<PdfAnnotation>,
        pageIndex: Int,
        deltaDegrees: Int,
    ): List<PdfAnnotation> {
        val normDeg = ((deltaDegrees % 360) + 360) % 360
        if (normDeg == 0 || annotations.isEmpty()) return annotations
        return annotations.map { ann ->
            if (ann.pageIndex == pageIndex) rotateAnnotationCoordinates(ann, normDeg) else ann
        }
    }

    private fun rotatePointCw(x: Float, y: Float, normDeg: Int): Pair<Float, Float> = when (normDeg) {
        90 -> (1f - y).coerceIn(0f, 1f) to x.coerceIn(0f, 1f)
        180 -> (1f - x).coerceIn(0f, 1f) to (1f - y).coerceIn(0f, 1f)
        270 -> y.coerceIn(0f, 1f) to (1f - x).coerceIn(0f, 1f)
        else -> x to y
    }

    private fun rotateAnnotationCoordinates(ann: PdfAnnotation, normDeg: Int): PdfAnnotation {
        if (normDeg == 0) return ann
        return when (ann) {
            is PdfAnnotation.InkStroke -> ann.copy(
                points = ann.points.map { (x, y) -> rotatePointCw(x, y, normDeg) },
            )
            is PdfAnnotation.ShapeItem -> {
                val (sx, sy) = rotatePointCw(ann.startXNorm, ann.startYNorm, normDeg)
                val (ex, ey) = rotatePointCw(ann.endXNorm, ann.endYNorm, normDeg)
                ann.copy(startXNorm = sx, startYNorm = sy, endXNorm = ex, endYNorm = ey)
            }
            is PdfAnnotation.TextNote -> {
                val approxLines = ann.text.count { it == '\n' } + 1
                val approxH = (approxLines * 0.038f + 0.04f).coerceIn(0.06f, 0.35f)
                val (nx, ny) = when (normDeg) {
                    90 -> (1f - ann.yNorm - approxH).coerceIn(0f, 0.92f) to ann.xNorm.coerceIn(0f, 0.92f)
                    180 -> (1f - ann.xNorm - ann.widthNorm).coerceIn(0f, 0.92f) to (1f - ann.yNorm - approxH).coerceIn(0f, 0.92f)
                    270 -> ann.yNorm.coerceIn(0f, 0.92f) to (1f - ann.xNorm - ann.widthNorm).coerceIn(0f, 0.92f)
                    else -> ann.xNorm to ann.yNorm
                }
                ann.copy(xNorm = nx, yNorm = ny)
            }
            is PdfAnnotation.SignatureStamp -> {
                val rotatedStrokes = ann.strokes.map { stroke ->
                    stroke.map { (sx, sy) -> rotatePointCw(sx, sy, normDeg) }
                }
                when (normDeg) {
                    90 -> ann.copy(
                        xNorm = (1f - ann.yNorm - ann.heightNorm).coerceIn(0f, 1f),
                        yNorm = ann.xNorm.coerceIn(0f, 1f),
                        widthNorm = ann.heightNorm,
                        heightNorm = ann.widthNorm,
                        strokes = rotatedStrokes,
                    )
                    180 -> ann.copy(
                        xNorm = (1f - ann.xNorm - ann.widthNorm).coerceIn(0f, 1f),
                        yNorm = (1f - ann.yNorm - ann.heightNorm).coerceIn(0f, 1f),
                        strokes = rotatedStrokes,
                    )
                    270 -> ann.copy(
                        xNorm = ann.yNorm.coerceIn(0f, 1f),
                        yNorm = (1f - ann.xNorm - ann.widthNorm).coerceIn(0f, 1f),
                        widthNorm = ann.heightNorm,
                        heightNorm = ann.widthNorm,
                        strokes = rotatedStrokes,
                    )
                    else -> ann
                }
            }
            is PdfAnnotation.ImageStamp -> when (normDeg) {
                90 -> ann.copy(
                    xNorm = (1f - ann.yNorm - ann.heightNorm).coerceIn(0f, 1f),
                    yNorm = ann.xNorm.coerceIn(0f, 1f),
                    widthNorm = ann.heightNorm,
                    heightNorm = ann.widthNorm,
                )
                180 -> ann.copy(
                    xNorm = (1f - ann.xNorm - ann.widthNorm).coerceIn(0f, 1f),
                    yNorm = (1f - ann.yNorm - ann.heightNorm).coerceIn(0f, 1f),
                )
                270 -> ann.copy(
                    xNorm = ann.yNorm.coerceIn(0f, 1f),
                    yNorm = (1f - ann.xNorm - ann.widthNorm).coerceIn(0f, 1f),
                    widthNorm = ann.heightNorm,
                    heightNorm = ann.widthNorm,
                )
                else -> ann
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
        val safeText = sanitizeWinAnsiPreservingNewlines(note.text)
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
        val maxTopY = (pageH - 4f).coerceAtLeast(4f)
        val minTopY = (boxH + 4f).coerceAtMost(maxTopY)
        val topY = ((1f - note.yNorm) * pageH).coerceIn(minTopY, maxTopY)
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

    private fun sanitizeWinAnsiPreservingNewlines(input: String): String =
        input.map { ch ->
            when {
                ch == '\n' || ch.code in 32..126 || ch.code in 160..255 -> ch
                ch == '\u2013' || ch == '\u2014' -> '-'
                ch == '\u2018' || ch == '\u2019' -> '\''
                ch == '\u201C' || ch == '\u201D' -> '"'
                ch == '\u2022' -> '*'
                else -> ' '
            }
        }.joinToString("").trim()
}
