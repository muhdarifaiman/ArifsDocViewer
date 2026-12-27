package com.arifsdocviewer.app.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.data.FilesViewMode
import com.arifsdocviewer.app.data.ImageSortField
import com.arifsdocviewer.app.data.ImageThumbnailCache
import com.arifsdocviewer.app.data.PickedImageItem
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import com.arifsdocviewer.app.ui.theme.expressivePressScale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Selected images gallery for JPG to PDF supporting Thumbnail Grid / List view toggle,
 * sorting (Added order, Name, Modified date, File size), quick Search, reordering, and removal.
 */
@Composable
fun SelectedImagesPane(
    images: List<PickedImageItem>,
    viewMode: FilesViewMode,
    sortField: ImageSortField,
    sortAscending: Boolean,
    onToggleViewMode: (FilesViewMode) -> Unit,
    onSelectSort: (ImageSortField, Boolean) -> Unit,
    onMoveImage: (fromIndex: Int, toIndex: Int) -> Unit,
    onRemoveImage: (PickedImageItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalMotionEnabled.current
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = searchVisible) {
        searchVisible = false
        searchQuery = ""
    }

    val filteredWithIndices = remember(images, searchQuery) {
        val q = searchQuery.trim()
        images.mapIndexedNotNull { idx, item ->
            if (q.isBlank() || item.displayName.contains(q, ignoreCase = true)) {
                idx to item
            } else null
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Selected Images  •  ${images.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            if (images.isNotEmpty()) {
                CompactSearchToggleButton(
                    searchVisible = searchVisible,
                    onToggle = {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    },
                )

                // Compact Image Sort Menu
                Box {
                    val sortInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .expressivePressScale(sortInteraction, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = sortInteraction,
                                indication = null,
                                onClick = { showSortMenu = true },
                            ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = "Sort images",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = sortField.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                            )
                            Icon(
                                imageVector = if (sortAscending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                                contentDescription = if (sortAscending) "Ascending" else "Descending",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                    ) {
                        ImageSortField.entries.forEach { field ->
                            val selected = field == sortField
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = field.label,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                leadingIcon = {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = if (sortAscending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else null,
                                onClick = {
                                    showSortMenu = false
                                    if (selected) {
                                        onSelectSort(field, !sortAscending)
                                    } else {
                                        onSelectSort(field, field.defaultAscending)
                                    }
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (sortAscending) "Order: Ascending (flip)" else "Order: Descending (flip)",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (sortAscending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showSortMenu = false
                                onSelectSort(sortField, !sortAscending)
                            },
                        )
                    }
                }
            }

            FileViewModeToggleButton(
                viewMode = viewMode,
                onToggleViewMode = onToggleViewMode,
            )
        }

        AnimatedVisibility(
            visible = searchVisible && images.isNotEmpty(),
            enter = if (motionEnabled) expandVertically() + fadeIn() else fadeIn(ExpressiveMotion.floatSpring(false)),
            exit = if (motionEnabled) shrinkVertically() + fadeOut() else fadeOut(ExpressiveMotion.floatSpring(false)),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter selected images…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (images.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Tap \"Add Images\" above to choose photos from your device. You can preview, sort, and reorder them here before creating the PDF.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else if (filteredWithIndices.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No selected images match \"$searchQuery\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            val canReorder = searchQuery.isBlank()
            val dateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

            AnimatedContent(
                targetState = viewMode,
                transitionSpec = {
                    if (motionEnabled) {
                        (fadeIn(ExpressiveMotion.floatSpring(true)) +
                            scaleIn(ExpressiveMotion.floatSpring(true), initialScale = 0.97f)) togetherWith
                            fadeOut(ExpressiveMotion.floatSpring(true))
                    } else {
                        fadeIn(ExpressiveMotion.floatSpring(false)) togetherWith
                            fadeOut(ExpressiveMotion.floatSpring(false))
                    }
                },
                modifier = Modifier.weight(1f),
                label = "jpgGalleryViewSwitch",
            ) { activeMode ->
                when (activeMode) {
                    FilesViewMode.LIST -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(
                                filteredWithIndices,
                                key = { _, pair -> "${pair.second.uriString}_${pair.second.addedOrder}" },
                            ) { _, (actualIdx, item) ->
                                val itemMod = if (motionEnabled) Modifier.animateItem() else Modifier
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = itemMod.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    ) {
                                        ImageThumbnailBox(
                                            uriString = item.uriString,
                                            contentDescription = item.displayName,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${actualIdx + 1}. ${item.displayName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val metaText = listOf(
                                                SafFileHelper.formatFileSize(item.sizeBytes),
                                                item.modifiedEpochMs.takeIf { it > 0L }?.let { dateFormatter.format(Date(it)) }.orEmpty(),
                                            ).filter { it.isNotBlank() }.joinToString("  •  ")
                                            if (metaText.isNotBlank()) {
                                                Text(
                                                    text = metaText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        if (canReorder && images.size > 1) {
                                            IconButton(
                                                enabled = actualIdx > 0,
                                                onClick = { onMoveImage(actualIdx, actualIdx - 1) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.KeyboardArrowUp,
                                                    contentDescription = "Move up",
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            IconButton(
                                                enabled = actualIdx < images.lastIndex,
                                                onClick = { onMoveImage(actualIdx, actualIdx + 1) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    Icons.Outlined.KeyboardArrowDown,
                                                    contentDescription = "Move down",
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onRemoveImage(item) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Remove image",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FilesViewMode.THUMBNAIL -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(
                                filteredWithIndices,
                                key = { _, pair -> "${pair.second.uriString}_${pair.second.addedOrder}" },
                            ) { _, (actualIdx, item) ->
                                val itemMod = if (motionEnabled) Modifier.animateItem() else Modifier
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ),
                                    modifier = itemMod.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(0.88f)
                                                .clip(RoundedCornerShape(10.dp)),
                                        ) {
                                            ImageThumbnailBox(
                                                uriString = item.uriString,
                                                contentDescription = item.displayName,
                                                modifier = Modifier.fillMaxSize(),
                                            )

                                            // Top-left page order badge
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(6.dp)
                                                    .size(24.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${actualIdx + 1}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            }

                                            // Top-right quick remove button
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onRemoveImage(item) },
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Close,
                                                        contentDescription = "Remove image",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(6.dp))

                                        Text(
                                            text = item.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 15.sp,
                                        )

                                        if (canReorder && images.size > 1) {
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = SafFileHelper.formatFileSize(item.sizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Row {
                                                    IconButton(
                                                        enabled = actualIdx > 0,
                                                        onClick = { onMoveImage(actualIdx, actualIdx - 1) },
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                                            contentDescription = "Move earlier",
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                    IconButton(
                                                        enabled = actualIdx < images.lastIndex,
                                                        onClick = { onMoveImage(actualIdx, actualIdx + 1) },
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                                            contentDescription = "Move later",
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageThumbnailBox(
    uriString: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var bitmap by remember(uriString) { mutableStateOf<Bitmap?>(ImageThumbnailCache.getCached(uriString)) }
    var loaded by remember(uriString) { mutableStateOf(bitmap != null) }

    LaunchedEffect(uriString) {
        if (bitmap == null) {
            bitmap = ImageThumbnailCache.loadThumbnail(context, uriString)
            loaded = true
        }
    }

    val bmp = bitmap
    when {
        bmp != null -> {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier,
            )
        }
        !loaded -> {
            val brush = rememberSkeletonBrush()
            Box(modifier = modifier.background(brush))
        }
        else -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
