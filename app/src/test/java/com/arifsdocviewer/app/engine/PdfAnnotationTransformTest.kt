package com.arifsdocviewer.app.engine

import com.arifsdocviewer.app.engine.pdf.PdfAnnotationEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class PdfAnnotationTransformTest {

    private val eps = 0.001f

    @Test
    fun rotation0_preservesDimensionsAndAppliesCropBoxOffset() {
        val t = PdfAnnotationEngine.computeVisualTransform(
            lowerLeftX = 20f,
            lowerLeftY = 30f,
            rawWidth = 600f,
            rawHeight = 800f,
            rotationDegrees = 0,
        )
        assertEquals(600f, t.visualWidth, eps)
        assertEquals(800f, t.visualHeight, eps)

        // Visual BL -> Raw BL
        val (blX, blY) = t.transformPoint(0f, 0f)
        assertEquals(20f, blX, eps)
        assertEquals(30f, blY, eps)

        // Visual TR -> Raw TR
        val (trX, trY) = t.transformPoint(600f, 800f)
        assertEquals(620f, trX, eps)
        assertEquals(830f, trY, eps)
    }

    @Test
    fun rotation90_swapsDimensionsAndMapsAllFourCorners() {
        val t = PdfAnnotationEngine.computeVisualTransform(
            lowerLeftX = 10f,
            lowerLeftY = 20f,
            rawWidth = 600f,
            rawHeight = 800f,
            rotationDegrees = 90,
        )
        assertEquals(800f, t.visualWidth, eps)
        assertEquals(600f, t.visualHeight, eps)

        // Visual BL (0, 0) -> Raw BR (llx + rawW, lly)
        val (blX, blY) = t.transformPoint(0f, 0f)
        assertEquals(610f, blX, eps)
        assertEquals(20f, blY, eps)

        // Visual BR (800, 0) -> Raw TR (llx + rawW, lly + rawH)
        val (brX, brY) = t.transformPoint(800f, 0f)
        assertEquals(610f, brX, eps)
        assertEquals(820f, brY, eps)

        // Visual TL (0, 600) -> Raw BL (llx, lly)
        val (tlX, tlY) = t.transformPoint(0f, 600f)
        assertEquals(10f, tlX, eps)
        assertEquals(20f, tlY, eps)

        // Visual TR (800, 600) -> Raw TL (llx, lly + rawH)
        val (trX, trY) = t.transformPoint(800f, 600f)
        assertEquals(10f, trX, eps)
        assertEquals(820f, trY, eps)
    }

    @Test
    fun rotation180_mapsAllFourCornersInverted() {
        val t = PdfAnnotationEngine.computeVisualTransform(
            lowerLeftX = 5f,
            lowerLeftY = 15f,
            rawWidth = 500f,
            rawHeight = 700f,
            rotationDegrees = 180,
        )
        assertEquals(500f, t.visualWidth, eps)
        assertEquals(700f, t.visualHeight, eps)

        // Visual BL -> Raw TR
        val (blX, blY) = t.transformPoint(0f, 0f)
        assertEquals(505f, blX, eps)
        assertEquals(715f, blY, eps)

        // Visual TR -> Raw BL
        val (trX, trY) = t.transformPoint(500f, 700f)
        assertEquals(5f, trX, eps)
        assertEquals(15f, trY, eps)
    }

    @Test
    fun rotation270_andNegative90_swapsDimensionsAndMapsCorners() {
        val t270 = PdfAnnotationEngine.computeVisualTransform(
            lowerLeftX = 10f,
            lowerLeftY = 20f,
            rawWidth = 600f,
            rawHeight = 800f,
            rotationDegrees = 270,
        )
        val tNeg90 = PdfAnnotationEngine.computeVisualTransform(
            lowerLeftX = 10f,
            lowerLeftY = 20f,
            rawWidth = 600f,
            rawHeight = 800f,
            rotationDegrees = -90,
        )
        assertEquals(t270, tNeg90)
        assertEquals(800f, t270.visualWidth, eps)
        assertEquals(600f, t270.visualHeight, eps)

        // Visual BL (0, 0) -> Raw TL (llx, lly + rawH)
        val (blX, blY) = t270.transformPoint(0f, 0f)
        assertEquals(10f, blX, eps)
        assertEquals(820f, blY, eps)

        // Visual BR (800, 0) -> Raw BL (llx, lly)
        val (brX, brY) = t270.transformPoint(800f, 0f)
        assertEquals(10f, brX, eps)
        assertEquals(20f, brY, eps)

        // Visual TL (0, 600) -> Raw TR (llx + rawW, lly + rawH)
        val (tlX, tlY) = t270.transformPoint(0f, 600f)
        assertEquals(610f, tlX, eps)
        assertEquals(820f, tlY, eps)

        // Visual TR (800, 600) -> Raw BR (llx + rawW, lly)
        val (trX, trY) = t270.transformPoint(800f, 600f)
        assertEquals(610f, trX, eps)
        assertEquals(20f, trY, eps)
    }
}
