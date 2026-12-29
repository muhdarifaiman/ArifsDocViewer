package com.arifsdocviewer.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay

/**
 * Reusable PDF page organizer grid supporting press-and-hold drag-and-drop reordering,
 * smooth spring item rearrangement, animated 90-degree rotation, and page deletion.
 */
@Composable
fun DraggablePdfPagesGrid(
    pageOps: List<PageOperation>,
    thumbnails: List<Bitmap>,
    onUpdateOps: (List<PageOperation>) -> Unit,
    onActionMessage: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    val haptic = LocalHapticFeedback.current
    val motionEnabled = LocalMotionEnabled.current
    val currentOps by rememberUpdatedState(pageOps)
    val currentOnUpdate by rememberUpdatedState(onUpdateOps)
    val currentOnMessage by rememberUpdatedState(onActionMessage)

    val density = LocalDensity.current
    val edgeThresholdPx = with(density) { 72.dp.toPx() }
    val maxAutoScrollPx = with(density) { 14.dp.toPx() }

    var draggingKey by remember { mutableStateOf<Int?>(null) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var autoScrollVelocity by remember { mutableFloatStateOf(0f) }
    // Track cumulative visual rotation per originalIndex so 270 -> 360 spins forward smoothly
    val visualRotationMap = remember { mutableStateMapOf<Int, Float>() }

    LaunchedEffect(draggingKey, autoScrollVelocity) {
        if (draggingKey == null || autoScrollVelocity == 0f) return@LaunchedEffect
        while (draggingKey != null && autoScrollVelocity != 0f) {
            val consumed = gridState.scrollBy(autoScrollVelocity)
            if (consumed != 0f) {
                dragOffset = dragOffset.copy(y = dragOffset.y + consumed)
            }
            delay(16L)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "Press and hold any page to drag & reorder",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 148.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    var lastSwapTimeMs = 0L
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                startOffset.x.toInt() in item.offset.x..(item.offset.x + item.size.width) &&
                                    startOffset.y.toInt() in item.offset.y..(item.offset.y + item.size.height)
                            }
                            if (hit != null && hit.index in currentOps.indices) {
                                draggingIndex = hit.index
                                draggingKey = currentOps[hit.index].originalIndex
                                dragOffset = Offset.Zero
                                autoScrollVelocity = 0f
                                lastSwapTimeMs = 0L
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val activeKey = draggingKey ?: return@detectDragGesturesAfterLongPress
                            dragOffset += dragAmount

                            val viewportH = size.height.toFloat()
                            val py = change.position.y
                            autoScrollVelocity = when {
                                py < edgeThresholdPx -> {
                                    val factor = ((edgeThresholdPx - py) / edgeThresholdPx).coerceIn(0f, 1f)
                                    -maxAutoScrollPx * factor
                                }
                                py > viewportH - edgeThresholdPx -> {
                                    val factor = ((py - (viewportH - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0f, 1f)
                                    maxAutoScrollPx * factor
                                }
                                else -> 0f
                            }

                            val draggedItem = gridState.layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == activeKey }
                                ?: return@detectDragGesturesAfterLongPress
                            val fromIndex = draggedItem.index
                            if (fromIndex !in currentOps.indices) return@detectDragGesturesAfterLongPress
                            draggingIndex = fromIndex

                            val now = System.currentTimeMillis()
                            if (now - lastSwapTimeMs < 120L) return@detectDragGesturesAfterLongPress

                            val centerX = draggedItem.offset.x + draggedItem.size.width / 2f + dragOffset.x
                            val centerY = draggedItem.offset.y + draggedItem.size.height / 2f + dragOffset.y

                            val targetItem = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                if (item.key == activeKey) return@firstOrNull false
                                val insetX = item.size.width * 0.18f
                                val insetY = item.size.height * 0.18f
                                centerX in (item.offset.x + insetX)..(item.offset.x + item.size.width - insetX) &&
                                    centerY in (item.offset.y + insetY)..(item.offset.y + item.size.height - insetY)
                            }

                            if (targetItem != null && targetItem.index in currentOps.indices) {
                                val toIndex = targetItem.index
                                val mutable = currentOps.toMutableList()
                                val moved = mutable.removeAt(fromIndex)
                                mutable.add(toIndex, moved)
                                currentOnUpdate(mutable)

                                val deltaX = (draggedItem.offset.x - targetItem.offset.x).toFloat()
                                val deltaY = (draggedItem.offset.y - targetItem.offset.y).toFloat()
                                draggingIndex = toIndex
                                dragOffset += Offset(deltaX, deltaY)
                                lastSwapTimeMs = now
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            if (draggingIndex >= 0) {
                                currentOnMessage?.invoke("Moved page to position ${draggingIndex + 1}")
                            }
                            draggingKey = null
                            draggingIndex = -1
                            dragOffset = Offset.Zero
                            autoScrollVelocity = 0f
                        },
                        onDragCancel = {
                            draggingKey = null
                            draggingIndex = -1
                            dragOffset = Offset.Zero
                            autoScrollVelocity = 0f
                        },
                    )
                },
        ) {
            itemsIndexed(pageOps, key = { _, op -> op.originalIndex }) { index, op ->
                val bmp = thumbnails.getOrNull(op.originalIndex)
                val isDragging = index == draggingIndex

                val dragScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.07f else 1f,
                    animationSpec = ExpressiveMotion.floatSpring(motionEnabled, bouncy = true),
                    label = "orgDragScale",
                )
                val dragElevation by animateDpAsState(
                    targetValue = if (isDragging) 14.dp else 1.dp,
                    animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
                    label = "orgDragElev",
                )
                val borderWidth by animateDpAsState(
                    targetValue = if (isDragging) 2.dp else 0.5.dp,
                    animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
                    label = "orgBorderW",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    label = "orgBorderColor",
                )
                val targetAngle = visualRotationMap[op.originalIndex] ?: op.extraRotationDegrees.toFloat()
                val animatedRotation by animateFloatAsState(
                    targetValue = targetAngle,
                    animationSpec = ExpressiveMotion.floatSpring(motionEnabled, bouncy = true),
                    label = "orgPageRotation",
                )

                val itemAnimMod = if (motionEnabled && !isDragging) Modifier.animateItem() else Modifier

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = dragElevation),
                    modifier = itemAnimMod
                        .zIndex(if (isDragging) 10f else 0f)
                        .graphicsLayer {
                            if (isDragging) {
                                translationX = dragOffset.x
                                translationY = dragOffset.y
                            }
                            scaleX = dragScale
                            scaleY = dragScale
                        }
                        .border(
                            width = borderWidth,
                            color = borderColor,
                            shape = RoundedCornerShape(14.dp),
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Page ${index + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.75f)
                                    .graphicsLayer {
                                        rotationZ = animatedRotation
                                    },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Page ${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            IconButton(
                                onClick = {
                                    val nextVisual = (visualRotationMap[op.originalIndex] ?: op.extraRotationDegrees.toFloat()) + 90f
                                    visualRotationMap[op.originalIndex] = nextVisual
                                    val mutable = pageOps.toMutableList()
                                    mutable[index] = op.copy(
                                        extraRotationDegrees = (op.extraRotationDegrees + 90) % 360,
                                    )
                                    onUpdateOps(mutable)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onActionMessage?.invoke("Rotated page ${index + 1}")
                                },
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = "Rotate 90 degrees")
                            }
                            IconButton(
                                enabled = pageOps.size > 1,
                                onClick = {
                                    onUpdateOps(pageOps.toMutableList().apply { removeAt(index) })
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onActionMessage?.invoke("Removed page ${index + 1}")
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete page",
                                    tint = if (pageOps.size > 1) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
