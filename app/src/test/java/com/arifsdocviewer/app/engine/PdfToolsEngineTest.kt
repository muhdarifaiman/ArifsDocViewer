package com.arifsdocviewer.app.engine

import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.engine.pdf.PageRangeParser
import com.arifsdocviewer.app.engine.pdf.PdfAnnotation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotationEngine
import com.arifsdocviewer.app.engine.pdf.PdfShapeType
import com.arifsdocviewer.app.engine.pdf.PdfToolsEngine
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class PdfToolsEngineTest {

    private fun createBlankPdf(pageCount: Int): ByteArray {
        val out = ByteArrayOutputStream()
        PDDocument().use { doc ->
            repeat(pageCount) { doc.addPage(PDPage()) }
            doc.save(out)
        }
        return out.toByteArray()
    }

    @Test
    fun pageRangeParser_parsesRangesAndSingles() {
        assertEquals(listOf(0, 1, 2, 4, 6, 7), PageRangeParser.parseToZeroBasedPages("1-3, 5, 7-8", 10))
        assertEquals(listOf(0..1, 2..4), PageRangeParser.parseToZeroBasedRanges("1-2, 3-5", 5))
    }

    @Test
    fun mergeSplitRemoveExtractOrganizeAndRepair_workCorrectly() {
        val pdfA = createBlankPdf(2)
        val pdfB = createBlankPdf(3)

        val merged = PdfToolsEngine.mergePdfs(listOf(pdfA, pdfB))
        assertEquals(5, PdfToolsEngine.getPageCount(merged))

        val splitParts = PdfToolsEngine.splitPdf(merged, listOf(0..1, 2..4))
        assertEquals(2, splitParts.size)
        assertEquals(2, PdfToolsEngine.getPageCount(splitParts[0].second))
        assertEquals(3, PdfToolsEngine.getPageCount(splitParts[1].second))

        val removed = PdfToolsEngine.removePages(merged, setOf(1, 3))
        assertEquals(3, PdfToolsEngine.getPageCount(removed))

        val extracted = PdfToolsEngine.extractPages(merged, listOf(0, 4))
        assertEquals(2, PdfToolsEngine.getPageCount(extracted))

        val organized = PdfToolsEngine.organizePages(
            merged,
            listOf(
                PageOperation(originalIndex = 2, extraRotationDegrees = 90),
                PageOperation(originalIndex = 0, extraRotationDegrees = 180),
            ),
        )
        PDDocument.load(ByteArrayInputStream(organized)).use { doc ->
            assertEquals(2, doc.numberOfPages)
            assertEquals(90, doc.getPage(0).rotation)
            assertEquals(180, doc.getPage(1).rotation)
        }

        val repaired = PdfToolsEngine.repairPdf(merged)
        assertEquals(5, repaired.pageCount)
        assertEquals(5, PdfToolsEngine.getPageCount(repaired.bytes))
    }

    @Test
    fun annotationsSignatureAndSearch_burnIntoPdfCleanly() {
        val pdf = createBlankPdf(2)
        val sigStrokes = listOf(listOf(0.1f to 0.5f, 0.5f to 0.2f, 0.9f to 0.8f))
        val encoded = PdfAnnotationEngine.encodeSignatureStrokes(sigStrokes)
        val decoded = PdfAnnotationEngine.decodeSignatureStrokes(encoded)
        assertEquals(1, decoded.size)
        assertEquals(3, decoded[0].size)

        val annotated = PdfAnnotationEngine.burnAnnotationsIntoPdf(
            pdf,
            listOf(
                PdfAnnotation.InkStroke(
                    pageIndex = 0,
                    points = listOf(0.1f to 0.1f, 0.4f to 0.4f),
                    colorArgb = 0xFFD32F2F.toInt(),
                    isHighlighter = false,
                ),
                PdfAnnotation.InkStroke(
                    pageIndex = 0,
                    points = listOf(0.2f to 0.2f, 0.6f to 0.2f),
                    colorArgb = 0xFFFBC02D.toInt(),
                    isHighlighter = true,
                ),
                PdfAnnotation.ShapeItem(
                    pageIndex = 0,
                    startXNorm = 0.1f,
                    startYNorm = 0.6f,
                    endXNorm = 0.5f,
                    endYNorm = 0.7f,
                    shapeType = PdfShapeType.REDACT_BOX,
                    colorArgb = 0xFF000000.toInt(),
                ),
                PdfAnnotation.ShapeItem(
                    pageIndex = 1,
                    startXNorm = 0.1f,
                    startYNorm = 0.2f,
                    endXNorm = 0.5f,
                    endYNorm = 0.4f,
                    shapeType = PdfShapeType.ARROW,
                    colorArgb = 0xFF1976D2.toInt(),
                ),
                PdfAnnotation.SignatureStamp(
                    pageIndex = 1,
                    xNorm = 0.5f,
                    yNorm = 0.7f,
                    strokes = decoded,
                ),
            ),
        )
        assertEquals(2, PdfToolsEngine.getPageCount(annotated))
        assertTrue(annotated.size > pdf.size)
    }

    @Test
    fun protectAndUnlockPdf_roundTripEncryption() {
        val pdf = createBlankPdf(2)
        val locked = PdfToolsEngine.protectPdf(pdf, "secret123")

        PDDocument.load(ByteArrayInputStream(locked), "secret123").use { doc ->
            assertTrue(doc.isEncrypted)
            assertEquals(2, doc.numberOfPages)
        }

        val unlocked = PdfToolsEngine.unlockPdf(locked, "secret123")
        PDDocument.load(ByteArrayInputStream(unlocked)).use { doc ->
            assertFalse(doc.isEncrypted)
            assertEquals(2, doc.numberOfPages)
        }
    }

    @Test
    fun estimateCompressedSizeBytes_isMonotonicAndBounded() {
        val original = 10L * 1024L * 1024L // 10 MB
        val estLow = PdfToolsEngine.estimateCompressedSizeBytes(original, 20)
        val estMid = PdfToolsEngine.estimateCompressedSizeBytes(original, 60)
        val estHigh = PdfToolsEngine.estimateCompressedSizeBytes(original, 95)

        assertTrue(estLow in 1L until estMid)
        assertTrue(estMid in (estLow + 1) until estHigh)
        assertTrue(estHigh < original)
    }

    @Test
    fun wrapLinesForWidth_wrapsSentencesNewlinesAndLongWords() {
        val wrapped = PdfAnnotationEngine.wrapLinesForWidth(
            text = "Hello world from ArifsDocViewer\nSupercalifragilistic",
            maxCharsPerLine = 12,
        )
        assertEquals(
            listOf("Hello world", "from", "ArifsDocView", "er", "Supercalifra", "gilistic"),
            wrapped,
        )
    }
}
