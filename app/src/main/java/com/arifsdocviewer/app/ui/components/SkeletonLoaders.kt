package com.arifsdocviewer.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled

/**
 * Theme-aware shimmer brush that smoothly sweeps horizontally when expressive motion
 * is enabled, and renders a calm static surface tint when motion is disabled.
 */
@Composable
fun rememberSkeletonBrush(): Brush {
    val motionEnabled = LocalMotionEnabled.current
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest

    if (!motionEnabled) {
        return SolidColor(base.copy(alpha = 0.72f))
    }

    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val progress by transition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerOffset",
    )

    return Brush.linearGradient(
        colors = listOf(
            base.copy(alpha = 0.55f),
            highlight.copy(alpha = 0.95f),
            base.copy(alpha = 0.55f),
        ),
        start = Offset(progress, 0f),
        end = Offset(progress + 380f, 260f),
    )
}

@Composable
fun SkeletonBox(
    brush: Brush,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush),
    )
}

@Composable
fun FilesListSkeleton(
    itemCount: Int = 7,
    modifier: Modifier = Modifier,
) {
    val brush = rememberSkeletonBrush()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 4.dp),
    ) {
        repeat(itemCount) { idx ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                SkeletonBox(
                    brush = brush,
                    cornerRadius = 8.dp,
                    modifier = Modifier.size(width = 44.dp, height = 28.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    SkeletonBox(
                        brush = brush,
                        cornerRadius = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth(if (idx % 2 == 0) 0.72f else 0.58f)
                            .height(14.dp),
                    )
                    SkeletonBox(
                        brush = brush,
                        cornerRadius = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.42f)
                            .height(11.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                SkeletonBox(
                    brush = brush,
                    cornerRadius = 10.dp,
                    modifier = Modifier.size(22.dp),
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            )
        }
    }
}

@Composable
fun FilesGridSkeleton(
    itemCount: Int = 6,
    modifier: Modifier = Modifier,
) {
    val brush = rememberSkeletonBrush()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        userScrollEnabled = false,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        items(itemCount) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    SkeletonBox(
                        brush = brush,
                        cornerRadius = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.78f),
                    )
                    Spacer(Modifier.height(10.dp))
                    SkeletonBox(
                        brush = brush,
                        cornerRadius = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.82f)
                            .height(13.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    SkeletonBox(
                        brush = brush,
                        cornerRadius = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.50f)
                            .height(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PdfThumbnailSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(brush),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
        ) {
            SkeletonBox(
                brush = brush,
                cornerRadius = 4.dp,
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(10.dp),
            )
            Spacer(Modifier.height(4.dp))
            repeat(5) { i ->
                SkeletonBox(
                    brush = brush,
                    cornerRadius = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth(if (i == 4) 0.65f else 0.92f)
                        .height(6.dp),
                )
            }
        }
    }
}

@Composable
fun PdfDocumentSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.74f),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
            ) {
                SkeletonBox(brush = brush, cornerRadius = 6.dp, modifier = Modifier.fillMaxWidth(0.62f).height(20.dp))
                SkeletonBox(brush = brush, cornerRadius = 5.dp, modifier = Modifier.fillMaxWidth(0.38f).height(12.dp))
                Spacer(Modifier.height(6.dp))
                repeat(7) { idx ->
                    SkeletonBox(
                        brush = brush,
                        cornerRadius = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth(if (idx == 6) 0.55f else 0.96f)
                            .height(10.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                SkeletonBox(
                    brush = brush,
                    cornerRadius = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                )
                Spacer(Modifier.height(4.dp))
                repeat(3) { idx ->
                    SkeletonBox(
                        brush = brush,
                        cornerRadius = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth(if (idx == 2) 0.70f else 0.94f)
                            .height(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun DocxDocumentSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        SkeletonBox(brush = brush, cornerRadius = 6.dp, modifier = Modifier.fillMaxWidth(0.68f).height(24.dp))
        SkeletonBox(brush = brush, cornerRadius = 5.dp, modifier = Modifier.fillMaxWidth(0.40f).height(13.dp))
        Spacer(Modifier.height(4.dp))
        repeat(4) { i ->
            SkeletonBox(
                brush = brush,
                cornerRadius = 5.dp,
                modifier = Modifier
                    .fillMaxWidth(if (i == 3) 0.62f else 0.98f)
                    .height(12.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        SkeletonBox(brush = brush, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth().height(96.dp))
        Spacer(Modifier.height(6.dp))
        SkeletonBox(brush = brush, cornerRadius = 6.dp, modifier = Modifier.fillMaxWidth(0.52f).height(18.dp))
        repeat(5) { i ->
            SkeletonBox(
                brush = brush,
                cornerRadius = 5.dp,
                modifier = Modifier
                    .fillMaxWidth(if (i == 4) 0.48f else 0.95f)
                    .height(12.dp),
            )
        }
    }
}

@Composable
fun SpreadsheetSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        // Formula bar skeleton
        SkeletonBox(brush = brush, cornerRadius = 10.dp, modifier = Modifier.fillMaxWidth().height(42.dp))
        // Header row
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(4) {
                SkeletonBox(brush = brush, cornerRadius = 6.dp, modifier = Modifier.weight(1f).height(28.dp))
            }
        }
        // Cell rows
        repeat(9) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                repeat(4) {
                    SkeletonBox(brush = brush, cornerRadius = 5.dp, modifier = Modifier.weight(1f).height(32.dp))
                }
            }
        }
        Spacer(Modifier.weight(1f))
        // Sheet tabs skeleton
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) {
                SkeletonBox(brush = brush, cornerRadius = 10.dp, modifier = Modifier.width(76.dp).height(30.dp))
            }
        }
    }
}

@Composable
fun PptxDeckSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberSkeletonBrush()
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        // 16:9 Slide canvas skeleton
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
            ) {
                SkeletonBox(brush = brush, cornerRadius = 6.dp, modifier = Modifier.fillMaxWidth(0.58f).height(20.dp))
                Spacer(Modifier.height(4.dp))
                repeat(4) { idx ->
                    SkeletonBox(
                        brush = brush,
                        cornerRadius = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth(if (idx == 3) 0.52f else 0.88f)
                            .height(11.dp),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        // Bottom filmstrip thumbnails
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(4) {
                SkeletonBox(
                    brush = brush,
                    cornerRadius = 8.dp,
                    modifier = Modifier.size(width = 84.dp, height = 52.dp),
                )
            }
        }
    }
}
