package com.arifsdocviewer.app.engine.pdf

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Pure-Kotlin geometry & hit-testing utilities for PDF annotations:
 * - Swipe-to-erase hit testing across ink strokes, shapes, signatures, image stamps, and text boxes
 * - Straight-line highlighter snapping
 * - Left / Center / Right text alignment offset calculation
 */
object AnnotationHitTest {

    /**
     * Shortest Euclidean distance from point (px, py) to line segment (x1, y1)-(x2, y2).
     */
    fun pointToSegmentDistance(
        px: Float,
        py: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 1e-8f) {
            return hypot((px - x1).toDouble(), (py - y1).toDouble()).toFloat()
        }
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot((px - projX).toDouble(), (py - projY).toDouble()).toFloat()
    }

    /**
     * Finds the topmost annotation (reverse Z-order) on the page touched by normalized point (xNorm, yNorm).
     */
    fun findHitAnnotationId(
        pageAnnotations: List<PdfAnnotation>,
        xNorm: Float,
        yNorm: Float,
        hitRadiusNorm: Float = 0.032f,
    ): String? {
        for (i in pageAnnotations.lastIndex downTo 0) {
            if (isPointHitting(pageAnnotations[i], xNorm, yNorm, hitRadiusNorm)) {
                return pageAnnotations[i].id
            }
        }
        return null
    }

    private fun isPointHitting(
        ann: PdfAnnotation,
        px: Float,
        py: Float,
        radius: Float,
    ): Boolean = when (ann) {
        is PdfAnnotation.InkStroke -> {
            val pts = ann.points
            if (pts.isEmpty()) {
                false
            } else {
                val threshold = radius + ann.strokeWidthNorm * 0.6f
                if (pts.size == 1) {
                    hypot((px - pts[0].first).toDouble(), (py - pts[0].second).toDouble()).toFloat() <= threshold
                } else {
                    var hit = false
                    for (idx in 0 until pts.lastIndex) {
                        val a = pts[idx]
                        val b = pts[idx + 1]
                        if (pointToSegmentDistance(px, py, a.first, a.second, b.first, b.second) <= threshold) {
                            hit = true
                            break
                        }
                    }
                    hit
                }
            }
        }

        is PdfAnnotation.ShapeItem -> {
            val left = minOf(ann.startXNorm, ann.endXNorm)
            val right = maxOf(ann.startXNorm, ann.endXNorm)
            val top = minOf(ann.startYNorm, ann.endYNorm)
            val bottom = maxOf(ann.startYNorm, ann.endYNorm)
            val tol = radius + ann.strokeWidthNorm * 0.5f
            when (ann.shapeType) {
                PdfShapeType.REDACT_BOX -> {
                    px in (left - tol)..(right + tol) && py in (top - tol)..(bottom + tol)
                }
                PdfShapeType.RECTANGLE -> {
                    val nearLeft = pointToSegmentDistance(px, py, left, top, left, bottom) <= tol
                    val nearRight = pointToSegmentDistance(px, py, right, top, right, bottom) <= tol
                    val nearTop = pointToSegmentDistance(px, py, left, top, right, top) <= tol
                    val nearBottom = pointToSegmentDistance(px, py, left, bottom, right, bottom) <= tol
                    val insideSmall = (right - left) < 0.08f && (bottom - top) < 0.08f &&
                        px in left..right && py in top..bottom
                    nearLeft || nearRight || nearTop || nearBottom || insideSmall
                }
                PdfShapeType.ARROW -> {
                    pointToSegmentDistance(px, py, ann.startXNorm, ann.startYNorm, ann.endXNorm, ann.endYNorm) <= tol
                }
            }
        }

        is PdfAnnotation.SignatureStamp -> {
            val pad = radius * 0.4f
            px in (ann.xNorm - pad)..(ann.xNorm + ann.widthNorm + pad) &&
                py in (ann.yNorm - pad)..(ann.yNorm + ann.heightNorm + pad)
        }

        is PdfAnnotation.ImageStamp -> {
            val pad = radius * 0.35f
            px in (ann.xNorm - pad)..(ann.xNorm + ann.widthNorm + pad) &&
                py in (ann.yNorm - pad)..(ann.yNorm + ann.heightNorm + pad)
        }

        is PdfAnnotation.TextNote -> {
            val pad = radius * 0.35f
            val approxLines = ann.text.count { it == '\n' } + 1
            val approxHeight = (approxLines * 0.038f + 0.04f).coerceIn(0.06f, 0.35f)
            px in (ann.xNorm - pad)..(ann.xNorm + ann.widthNorm + pad) &&
                py in (ann.yNorm - pad)..(ann.yNorm + approxHeight + pad)
        }
    }

    /**
     * When straightLineLock is enabled on the Highlighter, locks Y to the stroke's starting Y
     * so printed lines highlight ruler-straight horizontally.
     */
    fun snapHighlighterPoint(
        start: Pair<Float, Float>,
        current: Pair<Float, Float>,
        straightLineLock: Boolean,
    ): Pair<Float, Float> {
        if (!straightLineLock) return current
        val dx = abs(current.first - start.first)
        val dy = abs(current.second - start.second)
        // Lock cleanly to horizontal (or vertical if deliberately dragging steeply vertical)
        return if (dy > dx * 2.5f && dy > 0.05f) {
            start.first to current.second
        } else {
            current.first to start.second
        }
    }

    /**
     * Computes horizontal start X offset inside a text box's inner width for Left/Center/Right alignment.
     */
    fun computeAlignedLineOffsetX(
        boxInnerWidth: Float,
        lineWidth: Float,
        alignment: PdfTextAlignment,
    ): Float {
        val slack = (boxInnerWidth - lineWidth).coerceAtLeast(0f)
        return when (alignment) {
            PdfTextAlignment.LEFT -> 0f
            PdfTextAlignment.CENTER -> slack / 2f
            PdfTextAlignment.RIGHT -> slack
        }
    }
}
