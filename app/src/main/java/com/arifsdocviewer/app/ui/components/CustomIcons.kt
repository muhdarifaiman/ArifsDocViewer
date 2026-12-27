package com.arifsdocviewer.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom handwritten cursive signature above a clean baseline — clearly distinct from Pen/Highlighter icons.
 */
val SignatureVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SignatureVectorIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // Cursive signature flourish
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.85f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(3.2f, 15.2f)
            curveTo(4.6f, 11.4f, 6.8f, 5.5f, 8.6f, 5.5f)
            curveTo(10.0f, 5.5f, 8.2f, 14.8f, 10.2f, 14.8f)
            curveTo(11.8f, 14.8f, 12.8f, 10.2f, 14.2f, 10.2f)
            curveTo(15.2f, 10.2f, 14.8f, 14.0f, 16.4f, 14.0f)
            curveTo(17.8f, 14.0f, 18.8f, 12.2f, 20.8f, 12.4f)
        }
        // Signature baseline
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(3.0f, 19.5f)
            lineTo(21.0f, 19.5f)
        }
    }.build()
}

/**
 * Clean angled eraser icon for the PDF annotation toolbar.
 */
val EraserVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "EraserVectorIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // Outer angled eraser body
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.85f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(15.2f, 4.3f)
            lineTo(20.2f, 9.3f)
            lineTo(10.5f, 19.0f)
            lineTo(6.2f, 19.0f)
            lineTo(3.8f, 16.6f)
            close()
        }
        // Divider seam across eraser
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(10.5f, 9.0f)
            lineTo(15.5f, 14.0f)
        }
        // Bottom surface wipe line
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
        ) {
            moveTo(10.5f, 19.0f)
            lineTo(20.5f, 19.0f)
        }
    }.build()
}

