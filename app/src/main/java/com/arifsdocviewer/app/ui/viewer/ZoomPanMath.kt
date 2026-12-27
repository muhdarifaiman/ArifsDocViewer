package com.arifsdocviewer.app.ui.viewer

data class ZoomState(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {
    val isZoomed: Boolean get() = scale > 1.02f
}

/**
 * Pure-Kotlin geometry math for natural focal-point pinch-to-zoom,
 * viewport-clamped panning, and tap-anchored double-tap zoom.
 */
object ZoomPanMath {

    fun clampOffset(
        scale: Float,
        offsetX: Float,
        offsetY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
    ): Pair<Float, Float> {
        if (scale <= 1.001f || viewportWidth <= 0f || viewportHeight <= 0f) {
            return 0f to 0f
        }
        val maxX = ((viewportWidth * (scale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((viewportHeight * (scale - 1f)) / 2f).coerceAtLeast(0f)
        return offsetX.coerceIn(-maxX, maxX) to offsetY.coerceIn(-maxY, maxY)
    }

    /**
     * Applies a pinch gesture anchored at (centroidX, centroidY) in viewport coordinates
     * so the document point directly under the user's fingers remains stationary while zooming.
     */
    fun applyPinchZoom(
        current: ZoomState,
        zoomChange: Float,
        panX: Float,
        panY: Float,
        centroidX: Float,
        centroidY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        minScale: Float = 1f,
        maxScale: Float = 4f,
    ): ZoomState {
        val oldScale = current.scale.coerceIn(minScale, maxScale)
        val newScale = (oldScale * zoomChange).coerceIn(minScale, maxScale)
        if (newScale <= 1.001f) {
            return ZoomState(scale = 1f, offsetX = 0f, offsetY = 0f)
        }
        val scaleRatio = newScale / oldScale
        val focalX = centroidX - viewportWidth / 2f
        val focalY = centroidY - viewportHeight / 2f

        val rawX = (current.offsetX - focalX) * scaleRatio + focalX + panX
        val rawY = (current.offsetY - focalY) * scaleRatio + focalY + panY
        val (clampedX, clampedY) = clampOffset(newScale, rawX, rawY, viewportWidth, viewportHeight)
        return ZoomState(scale = newScale, offsetX = clampedX, offsetY = clampedY)
    }

    /**
     * Applies a single-finger pan while zoomed in, returning the new clamped ZoomState.
     */
    fun applyPan(
        current: ZoomState,
        panX: Float,
        panY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
    ): ZoomState {
        if (!current.isZoomed) return ZoomState()
        val (cx, cy) = clampOffset(
            scale = current.scale,
            offsetX = current.offsetX + panX,
            offsetY = current.offsetY + panY,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        )
        return current.copy(offsetX = cx, offsetY = cy)
    }

    /**
     * Double-tap toggles between 1.0x and zooming directly into (tapX, tapY).
     */
    fun applyDoubleTapZoom(
        current: ZoomState,
        tapX: Float,
        tapY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        targetScale: Float = 2.4f,
    ): ZoomState {
        if (current.scale > 1.1f) {
            return ZoomState(scale = 1f, offsetX = 0f, offsetY = 0f)
        }
        val focalX = tapX - viewportWidth / 2f
        val focalY = tapY - viewportHeight / 2f
        // Pull the tapped point toward center by scaling around it
        val rawX = -focalX * (targetScale - 1f)
        val rawY = -focalY * (targetScale - 1f)
        val (clampedX, clampedY) = clampOffset(targetScale, rawX, rawY, viewportWidth, viewportHeight)
        return ZoomState(scale = targetScale, offsetX = clampedX, offsetY = clampedY)
    }
}
