package com.arifsdocviewer.app.engine

import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotationEngine
import com.arifsdocviewer.app.engine.pdf.PdfShapeType
import org.junit.Assert.assertEquals
import org.junit.Test

class PdfPageAnnotationRemapTest {

    @Test
    fun reorderPages_movesAnnotationsToNewDisplayIndices() {
        val oldOps = listOf(
            PageOperation(originalIndex = 0),
            PageOperation(originalIndex = 1),
            PageOperation(originalIndex = 2),
        )
        // Move page 2 (originalIndex=2) to front -> [orig2, orig0, orig1]
        val newOps = listOf(
            PageOperation(originalIndex = 2),
            PageOperation(originalIndex = 0),
            PageOperation(originalIndex = 1),
        )
        val annotations = listOf(
            PdfAnnotation.InkStroke(id = "ink0", pageIndex = 0, colorArgb = 0xFF000000.toInt(), strokeWidthNorm = 0.01f, points = listOf(0.1f to 0.1f, 0.2f to 0.2f)),
            PdfAnnotation.TextNote(id = "txt1", pageIndex = 1, xNorm = 0.2f, yNorm = 0.2f, text = "Page 2 note", colorArgb = 0xFF000000.toInt()),
            PdfAnnotation.ShapeItem(id = "shp2", pageIndex = 2, shapeType = PdfShapeType.RECTANGLE, colorArgb = 0xFF000000.toInt(), startXNorm = 0.1f, startYNorm = 0.1f, endXNorm = 0.4f, endYNorm = 0.4f),
            PdfAnnotation.SignatureStamp(id = "sig2", pageIndex = 2, xNorm = 0.5f, yNorm = 0.5f, widthNorm = 0.2f, heightNorm = 0.1f, strokes = emptyList()),
            PdfAnnotation.ImageStamp(id = "img1", pageIndex = 1, xNorm = 0.3f, yNorm = 0.3f, widthNorm = 0.2f, heightNorm = 0.2f, imageBytes = byteArrayOf(1, 2, 3)),
        )

        val remapped = PdfAnnotationEngine.remapAnnotationsForPageOps(oldOps, newOps, annotations)
        val pageById = remapped.associate { it.id to it.pageIndex }

        assertEquals(5, remapped.size)
        assertEquals(1, pageById["ink0"]) // orig0 moved 0 -> 1
        assertEquals(2, pageById["txt1"]) // orig1 moved 1 -> 2
        assertEquals(0, pageById["shp2"]) // orig2 moved 2 -> 0
        assertEquals(0, pageById["sig2"]) // orig2 moved 2 -> 0
        assertEquals(2, pageById["img1"]) // orig1 moved 1 -> 2
    }

    @Test
    fun deletePage_dropsAnnotationsOnDeletedPageAndShiftsRemaining() {
        val oldOps = listOf(
            PageOperation(originalIndex = 0),
            PageOperation(originalIndex = 1),
            PageOperation(originalIndex = 2),
        )
        // Delete middle page (originalIndex=1) -> [orig0, orig2]
        val newOps = listOf(
            PageOperation(originalIndex = 0),
            PageOperation(originalIndex = 2),
        )
        val annotations = listOf(
            PdfAnnotation.TextNote(id = "keep0", pageIndex = 0, xNorm = 0.1f, yNorm = 0.1f, text = "First", colorArgb = 0xFF000000.toInt()),
            PdfAnnotation.TextNote(id = "drop1", pageIndex = 1, xNorm = 0.2f, yNorm = 0.2f, text = "Deleted", colorArgb = 0xFF000000.toInt()),
            PdfAnnotation.TextNote(id = "shift2", pageIndex = 2, xNorm = 0.3f, yNorm = 0.3f, text = "Third", colorArgb = 0xFF000000.toInt()),
        )

        val remapped = PdfAnnotationEngine.remapAnnotationsForPageOps(oldOps, newOps, annotations)

        assertEquals(2, remapped.size)
        assertEquals("keep0", remapped[0].id)
        assertEquals(0, remapped[0].pageIndex)
        assertEquals("shift2", remapped[1].id)
        assertEquals(1, remapped[1].pageIndex)
    }
}
