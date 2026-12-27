package com.arifsdocviewer.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.engine.pdf.ImageMarginOption
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import com.arifsdocviewer.app.engine.pdf.PdfToolsEngine
import com.arifsdocviewer.app.engine.pdf.WatermarkConfig
import com.arifsdocviewer.app.engine.pdf.WatermarkPosition
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import kotlin.math.roundToInt

/**
 * Interactive visual preview showing how Page Size, Image Margin, and Quality
 * affect converted PDF pages in real time.
 */
@Composable
fun ConversionPagePreviewCard(
    pageSize: PageSizeOption,
    marginOption: ImageMarginOption,
    qualityPercent: Int,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalMotionEnabled.current
    val targetAspect = when (pageSize) {
        PageSizeOption.A4 -> 210f / 297f
        PageSizeOption.LETTER -> 8.5f / 11f
        PageSizeOption.FIT_IMAGE -> 4f / 3f
    }
    val animatedAspect by animateFloatAsState(
        targetValue = targetAspect,
        animationSpec = ExpressiveMotion.spatialScale(motionEnabled),
        label = "pageAspect",
    )
    val safeAspect = animatedAspect.coerceIn(0.45f, 1.8f)
    val effectiveMarginDp = if (pageSize == PageSizeOption.FIT_IMAGE || marginOption == ImageMarginOption.NONE) {
        0.dp
    } else {
        11.dp
    }
    val animatedMargin by animateDpAsState(
        targetValue = effectiveMarginDp,
        animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
        label = "pageMargin",
    )
    val safeMargin = animatedMargin.coerceAtLeast(0.dp)

    val dimensionsLabel = when (pageSize) {
        PageSizeOption.A4 -> "210 × 297 mm"
        PageSizeOption.LETTER -> "8.5 × 11 in"
        PageSizeOption.FIT_IMAGE -> "Matches photo ratio"
    }
    val marginLabel = when {
        pageSize == PageSizeOption.FIT_IMAGE -> "Auto edge-to-edge"
        marginOption == ImageMarginOption.NONE -> "Full bleed (0 pt)"
        else -> "Standard border (24 pt)"
    }
    val maxPx = (800 + ((qualityPercent.coerceIn(20, 95) - 20) * 1400 / 75)).coerceIn(800, 2200)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            // Animated Page Mockup
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(96.dp)
                    .height(116.dp),
            ) {
                val pageModifier = if (pageSize == PageSizeOption.FIT_IMAGE) {
                    Modifier.width(92.dp).aspectRatio(safeAspect)
                } else {
                    Modifier.height(112.dp).aspectRatio(safeAspect)
                }
                Box(
                    modifier = pageModifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFFDFEFF))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(safeMargin),
                ) {
                    // Stylized sample photo inside the PDF page
                    val accentPrimary = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Sky gradient
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF3949AB).copy(alpha = 0.85f),
                                    Color(0xFF7986CB).copy(alpha = 0.65f),
                                    Color(0xFFE8EAF6),
                                ),
                            ),
                            cornerRadius = CornerRadius(4f, 4f),
                        )
                        // Sun
                        drawCircle(
                            color = Color(0xFFFFE082),
                            radius = size.minDimension * 0.14f,
                            center = Offset(size.width * 0.74f, size.height * 0.28f),
                        )
                        // Back mountain
                        val backMountain = Path().apply {
                            moveTo(0f, size.height)
                            lineTo(size.width * 0.38f, size.height * 0.44f)
                            lineTo(size.width * 0.78f, size.height)
                            close()
                        }
                        drawPath(backMountain, color = Color(0xFF283593).copy(alpha = 0.75f))
                        // Front mountain
                        val frontMountain = Path().apply {
                            moveTo(size.width * 0.30f, size.height)
                            lineTo(size.width * 0.72f, size.height * 0.50f)
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(frontMountain, color = Color(0xFF1A237E).copy(alpha = 0.90f))

                        // Subtle dashed margin frame overlay when Normal Margin is active
                        if (effectiveMarginDp > 0.dp) {
                            drawRect(
                                color = accentPrimary.copy(alpha = 0.55f),
                                topLeft = Offset.Zero,
                                size = Size(size.width, size.height),
                                style = Stroke(
                                    width = 1.5f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)),
                                ),
                            )
                        }
                    }
                }
            }

            // Live spec readout
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "Live Output Preview",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = pageSize.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = dimensionsLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = marginLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Max image: ${maxPx}px • $qualityPercent%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Interactive Compression Quality Slider with live estimated output file size
 * and savings percentage bar.
 */
@Composable
fun CompressionSliderCard(
    qualityPercent: Int,
    onQualityChange: (Int) -> Unit,
    sampleOriginalSizeBytes: Long = 10L * 1024L * 1024L, // 10 MB reference in Settings
    sampleLabel: String = "Estimated (10 MB sample)",
    modifier: Modifier = Modifier,
) {
    val estimatedBytes = PdfToolsEngine.estimateCompressedSizeBytes(sampleOriginalSizeBytes, qualityPercent)
    val savedPercent = if (sampleOriginalSizeBytes > 0L) {
        (((sampleOriginalSizeBytes - estimatedBytes) * 100L) / sampleOriginalSizeBytes).toInt().coerceIn(0, 99)
    } else 0
    val ratio = if (sampleOriginalSizeBytes > 0L) {
        (estimatedBytes.toFloat() / sampleOriginalSizeBytes.toFloat()).coerceIn(0.05f, 1f)
    } else 1f

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Quality: $qualityPercent%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = PdfToolsEngine.compressionDescriptor(qualityPercent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "~$savedPercent% smaller",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        Slider(
            value = qualityPercent.toFloat(),
            onValueChange = { onQualityChange(it.roundToInt().coerceIn(20, 95)) },
            valueRange = 20f..95f,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Smallest file", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Highest quality", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(4.dp))

        // Live Estimated Size Bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = sampleLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${SafFileHelper.formatFileSize(sampleOriginalSizeBytes)}  →  ~${SafFileHelper.formatFileSize(estimatedBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
            }
        }
    }
}

/**
 * Live visual preview of a custom PDF watermark (text, color, opacity, rotation, scale,
 * tiled/center/header/footer position) and optional bottom page numbers.
 */
@Composable
fun WatermarkPreviewCard(
    config: WatermarkConfig,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(210f / 297f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFFDFEFF))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Simulated document content lines
                    val lineColor = Color(0xFFDCE1EC)
                    val marginX = size.width * 0.12f
                    val maxLineW = size.width * 0.76f
                    // Title bar
                    drawRoundRect(
                        color = Color(0xFFC5CEE0),
                        topLeft = Offset(marginX, size.height * 0.14f),
                        size = Size(maxLineW * 0.58f, size.height * 0.03f),
                        cornerRadius = CornerRadius(3f, 3f),
                    )
                    // Paragraph lines
                    val lineRatios = listOf(1.0f, 0.94f, 0.86f, 0.98f, 0.72f, 0.96f, 0.88f, 0.65f, 0.92f)
                    lineRatios.forEachIndexed { idx, wRatio ->
                        val y = size.height * (0.24f + idx * 0.068f)
                        drawRoundRect(
                            color = lineColor,
                            topLeft = Offset(marginX, y),
                            size = Size(maxLineW * wRatio, size.height * 0.018f),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                    }

                    // Watermark overlay
                    val wmText = config.text.trim()
                    if (wmText.isNotEmpty()) {
                        val alphaInt = (config.opacity.coerceIn(0.08f, 0.90f) * 255).toInt()
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = (config.colorArgb and 0x00FFFFFF) or (alphaInt shl 24)
                            isFakeBoldText = true
                            textAlign = android.graphics.Paint.Align.CENTER
                        }
                        val canvas = drawContext.canvas.nativeCanvas
                        val basePx = (size.width / (wmText.length.coerceAtLeast(6) * 0.62f)).coerceIn(11f, 30f)
                        val scale = config.fontSizeScale.coerceIn(0.5f, 1.8f)

                        when (config.position) {
                            WatermarkPosition.DIAGONAL_CENTER -> {
                                paint.textSize = (basePx * scale).coerceIn(10f, 44f)
                                canvas.save()
                                canvas.rotate(-config.rotationDegrees, size.width / 2f, size.height / 2f)
                                canvas.drawText(wmText, size.width / 2f, size.height / 2f, paint)
                                canvas.restore()
                            }
                            WatermarkPosition.TILED -> {
                                paint.textSize = (basePx * 0.50f * scale).coerceIn(7.5f, 20f)
                                for (row in 0 until 4) {
                                    for (col in 0 until 3) {
                                        val cx = size.width * (0.20f + col * 0.30f)
                                        val cy = size.height * (0.16f + row * 0.23f)
                                        canvas.save()
                                        canvas.rotate(-config.rotationDegrees, cx, cy)
                                        canvas.drawText(wmText, cx, cy, paint)
                                        canvas.restore()
                                    }
                                }
                            }
                            WatermarkPosition.TOP_HEADER -> {
                                paint.textSize = (11f * scale).coerceIn(8f, 20f)
                                canvas.drawText(wmText, size.width / 2f, size.height * 0.085f, paint)
                            }
                            WatermarkPosition.BOTTOM_FOOTER -> {
                                paint.textSize = (11f * scale).coerceIn(8f, 20f)
                                val fy = if (config.addPageNumbers) size.height * 0.89f else size.height * 0.94f
                                canvas.drawText(wmText, size.width / 2f, fy, paint)
                            }
                        }
                    }

                    // Page Number preview
                    if (config.addPageNumbers) {
                        val numPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.rgb(100, 105, 115)
                            textSize = 11f
                            textAlign = android.graphics.Paint.Align.CENTER
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            "1 / 5",
                            size.width / 2f,
                            size.height * 0.96f,
                            numPaint,
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "Live Watermark Preview",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = config.text.ifBlank { "(No watermark text)" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                )
                Text(
                    text = "Layout: ${config.position.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Opacity ${(config.opacity * 100).roundToInt()}% • Angle ${config.rotationDegrees.roundToInt()}°",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (config.addPageNumbers) "Page numbers: On (1 / N)" else "Page numbers: Off",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
