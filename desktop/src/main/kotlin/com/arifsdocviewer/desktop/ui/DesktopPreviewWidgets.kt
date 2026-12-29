package com.arifsdocviewer.desktop.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.engine.pdf.ImageMarginOption
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import com.arifsdocviewer.app.engine.pdf.PdfAnnotationUtils
import com.arifsdocviewer.desktop.data.DesktopFileHelper
import kotlin.math.roundToInt

/**
 * Interactive visual preview matching the mobile Conversion & PDF Defaults card,
 * showing how Page Size, Image Margin, and Quality affect converted PDF pages in real time.
 */
@Composable
fun DesktopConversionPagePreviewCard(
    pageSize: PageSizeOption,
    marginOption: ImageMarginOption,
    qualityPercent: Int,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalDesktopMotionEnabled.current
    val targetAspect = when (pageSize) {
        PageSizeOption.A4 -> 210f / 297f
        PageSizeOption.LETTER -> 8.5f / 11f
        PageSizeOption.FIT_IMAGE -> 4f / 3f
    }
    val animatedAspect by animateFloatAsState(
        targetValue = targetAspect,
        animationSpec = if (motionEnabled) spring(dampingRatio = 0.72f, stiffness = 380f) else tween(0),
        label = "desktopPageAspect",
    )
    val safeAspect = animatedAspect.coerceIn(0.45f, 1.8f)
    val effectiveMarginDp = if (pageSize == PageSizeOption.FIT_IMAGE || marginOption == ImageMarginOption.NONE) {
        0.dp
    } else {
        11.dp
    }
    val animatedMargin by animateDpAsState(
        targetValue = effectiveMarginDp,
        animationSpec = if (motionEnabled) spring(dampingRatio = 1f, stiffness = 420f) else tween(0),
        label = "desktopPageMargin",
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
                    val accentPrimary = MaterialTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxSize()) {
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
                        drawCircle(
                            color = Color(0xFFFFE082),
                            radius = size.minDimension * 0.14f,
                            center = Offset(size.width * 0.74f, size.height * 0.28f),
                        )
                        val backMountain = Path().apply {
                            moveTo(0f, size.height)
                            lineTo(size.width * 0.38f, size.height * 0.44f)
                            lineTo(size.width * 0.78f, size.height)
                            close()
                        }
                        drawPath(backMountain, color = Color(0xFF283593).copy(alpha = 0.75f))
                        val frontMountain = Path().apply {
                            moveTo(size.width * 0.30f, size.height)
                            lineTo(size.width * 0.72f, size.height * 0.50f)
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(frontMountain, color = Color(0xFF1A237E).copy(alpha = 0.90f))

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
 * and savings percentage bar, matching the mobile visualisation.
 */
@Composable
fun DesktopCompressionSliderCard(
    qualityPercent: Int,
    onQualityChange: (Int) -> Unit,
    sampleOriginalSizeBytes: Long = 10L * 1024L * 1024L,
    sampleLabel: String = "Estimated (10 MB sample)",
    modifier: Modifier = Modifier,
) {
    val estimatedBytes = PdfAnnotationUtils.estimateCompressedSizeBytes(sampleOriginalSizeBytes, qualityPercent)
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
                    text = PdfAnnotationUtils.compressionDescriptor(qualityPercent),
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
                        text = "${DesktopFileHelper.formatFileSize(sampleOriginalSizeBytes)}  →  ~${DesktopFileHelper.formatFileSize(estimatedBytes)}",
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
