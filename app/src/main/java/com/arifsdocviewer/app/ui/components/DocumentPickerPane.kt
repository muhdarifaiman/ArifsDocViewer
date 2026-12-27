package com.arifsdocviewer.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.data.DocumentSorter
import com.arifsdocviewer.app.data.FileSortField
import com.arifsdocviewer.app.data.FilesViewMode
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import com.arifsdocviewer.app.ui.theme.expressivePressScale
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Shared in-app document picker with 2-column Thumbnail Grid / List view toggle,
 * 6-field Sorter, quick Search bar, and optional numbered multi-select badges (Merge PDF).
 */
@Composable
fun DocumentPickerPane(
    title: String,
    documents: List<RecentDocument>,
    emptyMessage: String,
    viewMode: FilesViewMode,
    sortField: FileSortField,
    sortAscending: Boolean,
    isScanning: Boolean,
    multiSelect: Boolean,
    selectedOrderMap: Map<String, Int>,
    onToggleViewMode: (FilesViewMode) -> Unit,
    onSelectSort: (FileSortField, Boolean) -> Unit,
    onSelectDocument: (RecentDocument) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalMotionEnabled.current
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    BackHandler(enabled = searchVisible) {
        searchVisible = false
        searchQuery = ""
    }

    val displayedDocs = remember(documents, searchQuery, sortField, sortAscending) {
        val matching = if (searchQuery.isBlank()) {
            documents
        } else {
            val q = searchQuery.trim()
            documents.filter { it.displayName.contains(q, ignoreCase = true) }
        }
        DocumentSorter.sort(matching, sortField, sortAscending)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        // Slim control row: title + count | Search | Sort | List/Thumbnail toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "$title  •  ${displayedDocs.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            CompactSearchToggleButton(
                searchVisible = searchVisible,
                onToggle = {
                    searchVisible = !searchVisible
                    if (!searchVisible) searchQuery = ""
                },
            )
            FileSortMenuButton(
                sortField = sortField,
                sortAscending = sortAscending,
                onSelectSort = onSelectSort,
            )
            FileViewModeToggleButton(
                viewMode = viewMode,
                onToggleViewMode = onToggleViewMode,
            )
        }

        AnimatedVisibility(
            visible = searchVisible,
            enter = if (motionEnabled) expandVertically() + fadeIn() else fadeIn(ExpressiveMotion.floatSpring(false)),
            exit = if (motionEnabled) shrinkVertically() + fadeOut() else fadeOut(ExpressiveMotion.floatSpring(false)),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search files…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when {
            isScanning && documents.isEmpty() -> {
                if (viewMode == FilesViewMode.THUMBNAIL) {
                    FilesGridSkeleton(modifier = Modifier.weight(1f))
                } else {
                    FilesListSkeleton(modifier = Modifier.weight(1f))
                }
            }

            displayedDocs.isEmpty() -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (documents.isNotEmpty()) {
                            "No files match \"$searchQuery\"."
                        } else {
                            emptyMessage
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            else -> {
                val listDateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                val gridDateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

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
                    label = "pickerViewModeSwitch",
                ) { activeMode ->
                    when (activeMode) {
                        FilesViewMode.LIST -> {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(displayedDocs, key = { it.uriString }) { doc ->
                                    val orderNumber = selectedOrderMap[doc.uriString]
                                    val isSelected = orderNumber != null
                                    val itemMod = if (motionEnabled) Modifier.animateItem() else Modifier
                                    PickerListRow(
                                        doc = doc,
                                        subtitle = formatDocumentSubtitle(doc, sortField, listDateFormatter, compact = false),
                                        multiSelect = multiSelect,
                                        orderNumber = orderNumber,
                                        isSelected = isSelected,
                                        onClick = { onSelectDocument(doc) },
                                        modifier = itemMod,
                                    )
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
                                items(displayedDocs, key = { it.uriString }) { doc ->
                                    val orderNumber = selectedOrderMap[doc.uriString]
                                    val isSelected = orderNumber != null
                                    val itemMod = if (motionEnabled) Modifier.animateItem() else Modifier
                                    PickerThumbnailCard(
                                        doc = doc,
                                        subtitle = formatDocumentSubtitle(doc, sortField, gridDateFormatter, compact = true),
                                        orderNumber = orderNumber,
                                        isSelected = isSelected,
                                        onClick = { onSelectDocument(doc) },
                                        modifier = itemMod,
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

@Composable
private fun PickerListRow(
    doc: RecentDocument,
    subtitle: String,
    multiSelect: Boolean,
    orderNumber: Int?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 1.5.dp else 0.dp,
        animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
        label = "pickerRowBorderW",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "pickerRowBorderC",
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "pickerRowBg",
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(borderWidth, borderColor, RoundedCornerShape(12.dp))
                } else Modifier,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            if (multiSelect) {
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(26.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (orderNumber != null) {
                            Text(
                                text = "$orderNumber",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
            }
            DocumentTypeBadge(type = doc.type)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (doc.isPinned) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = "Pinned",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun PickerThumbnailCard(
    doc: RecentDocument,
    subtitle: String,
    orderNumber: Int?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 0.dp,
        animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
        label = "pickerCardBorderW",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "pickerCardBorderC",
    )
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "pickerCardBg",
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 0.5.dp),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(borderWidth, borderColor, RoundedCornerShape(16.dp))
                } else Modifier,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            DocumentPreviewFrame(
                doc = doc,
                topEndOverlay = {
                    when {
                        orderNumber != null -> {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(26.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$orderNumber",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        doc.isPinned -> {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(24.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Pinned",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }
                    }
                },
            )

            Spacer(Modifier.height(7.dp))

            Text(
                text = doc.displayName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}
