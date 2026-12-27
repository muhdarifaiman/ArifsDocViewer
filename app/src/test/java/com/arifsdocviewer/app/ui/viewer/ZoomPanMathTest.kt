package com.arifsdocviewer.app.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomPanMathTest {

    @Test
    fun pinchZoom_offCenterFocalPoint_preservesAnchoredPoint() {
        val viewportW = 1000f
        val viewportH = 2000f
        val centroidX = 200f // 300px left of center
        val centroidY = 400f // 600px above center

        val initial = ZoomState(scale = 1f, offsetX = 0f, offsetY = 0f)
        val zoomed = ZoomPanMath.applyPinchZoom(
            current = initial,
            zoomChange = 2f,
            panX = 0f,
            panY = 0f,
            centroidX = centroidX,
            centroidY = centroidY,
            viewportWidth = viewportW,
            viewportHeight = viewportH,
        )

        assertEquals(2f, zoomed.scale, 0.001f)
        // With graphicsLayer centered pivot: screenPos = center + (docPos - center) * scale + offset
        // For focal point (fx = -300, fy = -600) to stay fixed at scale=2: offset = -fx*(2-1) = +300, +600
        assertEquals(300f, zoomed.offsetX, 0.01f)
        assertEquals(600f, zoomed.offsetY, 0.01f)
    }

    @Test
    fun pinchZoom_clampsWithinViewportBoundsAndResetsAt1x() {
        val zoomed = ZoomPanMath.applyPinchZoom(
            current = ZoomState(scale = 2f, offsetX = 0f, offsetY = 0f),
            zoomChange = 1f,
            panX = 9999f,
            panY = -9999f,
            centroidX = 500f,
            centroidY = 1000f,
            viewportWidth = 1000f,
            viewportHeight = 2000f,
        )
        // Max offset at scale 2x is (viewport * (2-1))/2 = (500, 1000)
        assertEquals(500f, zoomed.offsetX, 0.01f)
        assertEquals(-1000f, zoomed.offsetY, 0.01f)

        val reset = ZoomPanMath.applyPinchZoom(
            current = zoomed,
            zoomChange = 0.4f,
            panX = 50f,
            panY = 50f,
            centroidX = 500f,
            centroidY = 1000f,
            viewportWidth = 1000f,
            viewportHeight = 2000f,
        )
        assertEquals(1f, reset.scale, 0.001f)
        assertEquals(0f, reset.offsetX, 0.001f)
        assertEquals(0f, reset.offsetY, 0.001f)
        assertFalse(reset.isZoomed)
    }

    @Test
    fun doubleTap_zoomsIntoTappedSpotAndTogglesBackTo1x() {
        val zoomed = ZoomPanMath.applyDoubleTapZoom(
            current = ZoomState(),
            tapX = 800f, // 300px right of center
            tapY = 1500f, // 500px below center
            viewportWidth = 1000f,
            viewportHeight = 2000f,
            targetScale = 2.4f,
        )
        assertTrue(zoomed.isZoomed)
        assertEquals(2.4f, zoomed.scale, 0.001f)
        assertTrue(zoomed.offsetX < 0f) // Shifted left to bring right-side tap into view
        assertTrue(zoomed.offsetY < 0f) // Shifted up to bring bottom-side tap into view

        val reset = ZoomPanMath.applyDoubleTapZoom(
            current = zoomed,
            tapX = 500f,
            tapY = 1000f,
            viewportWidth = 1000f,
            viewportHeight = 2000f,
        )
        assertEquals(1f, reset.scale, 0.001f)
        assertEquals(0f, reset.offsetX, 0.001f)
        assertEquals(0f, reset.offsetY, 0.001f)
    }
}
