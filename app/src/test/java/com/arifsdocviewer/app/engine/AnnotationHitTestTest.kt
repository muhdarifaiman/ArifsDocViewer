package com.arifsdocviewer.app.engine

import com.arifsdocviewer.app.engine.pdf.AnnotationHitTest
import com.arifsdocviewer.app.engine.pdf.PdfAnnotation
import com.arifsdocviewer.app.engine.pdf.PdfShapeType
import com.arifsdocviewer.app.engine.pdf.PdfTextAlignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnnotationHitTestTest {

    @Test
    fun findHitAnnotationId_hitsInkStrokeAndRespectsReverseZOrder() {
        val bottomStroke = PdfAnnotation.InkStroke(
            id = "ink-1",
            pageIndex = 0,
            points = listOf(0.10f to 0.20f, 0.50f to 0.20f),
            colorArgb = 0xFF000000.toInt(),
            strokeWidthNorm = 0.006f,
        )
        val topBox = PdfAnnotation.ShapeItem(
            id = "box-1",
            pageIndex = 0,
            startXNorm = 0.20f,
            startYNorm = 0.15f,
            endXNorm = 0.40f,
            endYNorm = 0.30f,
            shapeType = PdfShapeType.REDACT_BOX,
            colorArgb = 0xFF000000.toInt(),
        )

        // Overlapping area returns topmost annotation (box-1)
        assertEquals("box-1", AnnotationHitTest.findHitAnnotationId(listOf(bottomStroke, topBox), 0.30f, 0.20f))
        // Non-overlapping ink portion returns ink-1
        assertEquals("ink-1", AnnotationHitTest.findHitAnnotationId(listOf(bottomStroke, topBox), 0.12f, 0.20f))
        // Far away point misses everything
        assertNull(AnnotationHitTest.findHitAnnotationId(listOf(bottomStroke, topBox), 0.90f, 0.90f))
    }

    @Test
    fun findHitAnnotationId_hitsSignatureImageStampAndTextBox() {
        val sig = PdfAnnotation.SignatureStamp(
            id = "sig-1",
            pageIndex = 0,
            xNorm = 0.10f,
            yNorm = 0.10f,
            widthNorm = 0.30f,
            heightNorm = 0.10f,
            strokes = listOf(listOf(0f to 0f, 1f to 1f)),
            colorArgb = 0xFF000000.toInt(),
        )
        val img = PdfAnnotation.ImageStamp(
            id = "img-1",
            pageIndex = 0,
            xNorm = 0.50f,
            yNorm = 0.40f,
            widthNorm = 0.30f,
            heightNorm = 0.20f,
            imageBytes = byteArrayOf(1, 2, 3),
        )
        val note = PdfAnnotation.TextNote(
            id = "txt-1",
            pageIndex = 0,
            xNorm = 0.10f,
            yNorm = 0.70f,
            widthNorm = 0.40f,
            text = "Hello world",
            colorArgb = 0xFF000000.toInt(),
        )
        val list = listOf(sig, img, note)

        assertEquals("sig-1", AnnotationHitTest.findHitAnnotationId(list, 0.20f, 0.15f))
        assertEquals("img-1", AnnotationHitTest.findHitAnnotationId(list, 0.65f, 0.50f))
        assertEquals("txt-1", AnnotationHitTest.findHitAnnotationId(list, 0.25f, 0.73f))
    }

    @Test
    fun snapHighlighterPoint_locksHorizontalOrVerticalWhenEnabled() {
        val start = 0.20f to 0.40f
        // Horizontal drag locks Y to start.second
        val horiz = AnnotationHitTest.snapHighlighterPoint(start, 0.65f to 0.43f, straightLineLock = true)
        assertEquals(0.65f, horiz.first, 0.0001f)
        assertEquals(0.40f, horiz.second, 0.0001f)

        // Steep vertical drag locks X to start.first
        val vert = AnnotationHitTest.snapHighlighterPoint(start, 0.21f to 0.70f, straightLineLock = true)
        assertEquals(0.20f, vert.first, 0.0001f)
        assertEquals(0.70f, vert.second, 0.0001f)

        // Disabled passes through untouched
        val free = AnnotationHitTest.snapHighlighterPoint(start, 0.65f to 0.43f, straightLineLock = false)
        assertEquals(0.65f, free.first, 0.0001f)
        assertEquals(0.43f, free.second, 0.0001f)
    }

    @Test
    fun computeAlignedLineOffsetX_computesLeftCenterRightOffsets() {
        assertEquals(0f, AnnotationHitTest.computeAlignedLineOffsetX(200f, 80f, PdfTextAlignment.LEFT), 0.001f)
        assertEquals(60f, AnnotationHitTest.computeAlignedLineOffsetX(200f, 80f, PdfTextAlignment.CENTER), 0.001f)
        assertEquals(120f, AnnotationHitTest.computeAlignedLineOffsetX(200f, 80f, PdfTextAlignment.RIGHT), 0.001f)
        // Clamps to 0 when line exceeds box inner width
        assertEquals(0f, AnnotationHitTest.computeAlignedLineOffsetX(50f, 80f, PdfTextAlignment.RIGHT), 0.001f)
    }
}
