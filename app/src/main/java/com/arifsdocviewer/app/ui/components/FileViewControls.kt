package com.arifsdocviewer.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.FileSortField
import com.arifsdocviewer.app.data.FilesViewMode
import com.arifsdocviewer.app.data.PdfThumbnailCache
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.ui.theme.accentColor
import com.arifsdocviewer.app.ui.theme.expressivePressScale
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun FileSortMenuButton(
    sortField: FileSortField,
    sortAscending: Boolean,
    onSelectSort: (FileSortField, Boolean) -> Unit,
    availableFields: List<FileSortField> = FileSortField.entries,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .expressivePressScale(interactionSource, pressedScale = 0.94f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = { expanded = true },
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Sort,
                    contentDescription = "Sort files",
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
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            availableFields.forEach { field ->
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
                        expanded = false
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
                    expanded = false
                    onSelectSort(sortField, !sortAscending)
                },
            )
        }
    }
}

@Composable
fun FileViewModeToggleButton(
    viewMode: FilesViewMode,
    onToggleViewMode: (FilesViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .expressivePressScale(interactionSource, pressedScale = 0.92f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    val next = if (viewMode == FilesViewMode.LIST) {
                        FilesViewMode.THUMBNAIL
                    } else {
                        FilesViewMode.LIST
                    }
                    onToggleViewMode(next)
                },
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = if (viewMode == FilesViewMode.LIST) {
                    Icons.Outlined.GridView
                } else {
                    Icons.AutoMirrored.Outlined.ViewList
                },
                contentDescription = if (viewMode == FilesViewMode.LIST) {
                    "Switch to thumbnail view"
                } else {
                    "Switch to list view"
                },
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun CompactSearchToggleButton(
    searchVisible: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (searchVisible) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier
            .expressivePressScale(interactionSource, pressedScale = 0.92f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle,
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                contentDescription = if (searchVisible) "Close search" else "Search files",
                tint = if (searchVisible) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Shared 3:4 document preview frame used in Home Thumbnail Grid and all PDF Tool pickers.
 * Lazily renders Page 1 for PDFs via PdfThumbnailCache and shows stylized preview cards
 * for Word, Excel, CSV, and PowerPoint files.
 */
@Composable
fun DocumentPreviewFrame(
    doc: RecentDocument,
    modifier: Modifier = Modifier,
    topEndOverlay: (@Composable BoxScope.() -> Unit)? = null,
) {
    val context = LocalContext.current
    val cacheKey = "${doc.uriString}|${doc.modifiedEpochMs}"
    var pdfBitmap by remember(cacheKey) { mutableStateOf<Bitmap?>(PdfThumbnailCache.getCached(cacheKey)) }
    var thumbLoaded by remember(cacheKey) { mutableStateOf(doc.type != DocumentType.PDF || pdfBitmap != null) }

    LaunchedEffect(cacheKey, doc.type) {
        if (doc.type == DocumentType.PDF && pdfBitmap == null) {
            pdfBitmap = PdfThumbnailCache.loadFirstPageThumbnail(
                context = context,
                uriString = doc.uriString,
                cacheKey = cacheKey,
            )
            thumbLoaded = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.78f)
            .clip(RoundedCornerShape(11.dp))
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(11.dp),
            ),
    ) {
        if (doc.type == DocumentType.PDF) {
            val bmp = pdfBitmap
            when {
                bmp != null -> {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = doc.displayName,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White),
                    )
                }
                !thumbLoaded -> {
                    PdfThumbnailSkeleton(modifier = Modifier.fillMaxSize())
                }
                else -> {
                    StylizedOfficePreview(type = DocumentType.PDF, modifier = Modifier.fillMaxSize())
                }
            }
        } else {
            StylizedOfficePreview(type = doc.type, modifier = Modifier.fillMaxSize())
        }

        // Top-left format badge pill
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp),
        ) {
            Text(
                text = doc.type.shortBadge,
                color = doc.type.accentColor(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        topEndOverlay?.invoke(this)
    }
}

@Composable
private fun StylizedOfficePreview(
    type: DocumentType,
    modifier: Modifier = Modifier,
) {
    val accent = type.accentColor()
    val tintBg = accent.copy(alpha = 0.08f)
    val lineColor = accent.copy(alpha = 0.24f)
    val strongLine = accent.copy(alpha = 0.42f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(tintBg),
    ) {
        when (type) {
            DocumentType.DOCX -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 14.dp, top = 34.dp, bottom = 14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(strongLine),
                    )
                    Spacer(Modifier.height(2.dp))
                    repeat(5) { idx ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (idx == 4) 0.55f else 0.95f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(lineColor),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.End)
                            .size(26.dp),
                    )
                }
            }

            DocumentType.XLSX, DocumentType.CSV -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 12.dp, top = 34.dp, bottom = 12.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(strongLine),
                            )
                        }
                    }
                    repeat(4) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(11.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(lineColor),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Outlined.TableChart,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.End)
                            .size(26.dp),
                    )
                }
            }

            DocumentType.PPTX -> {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 12.dp, top = 34.dp, bottom = 12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                            .border(1.dp, lineColor, RoundedCornerShape(7.dp))
                            .padding(8.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.70f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(strongLine),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.90f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(lineColor),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(lineColor),
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.Slideshow,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.End)
                            .size(26.dp),
                    )
                }
            }

            else -> {
                Icon(
                    imageVector = Icons.Outlined.PictureAsPdf,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.72f),
                    modifier = Modifier.size(42.dp),
                )
            }
        }
    }
}

fun formatDocumentSubtitle(
    doc: RecentDocument,
    sortField: FileSortField,
    formatter: SimpleDateFormat,
    compact: Boolean = false,
): String {
    val size = SafFileHelper.formatFileSize(doc.sizeBytes)
    val datePart = when (sortField) {
        FileSortField.ADDED_DATE -> {
            val ts = doc.addedEpochMs.takeIf { it > 0L } ?: doc.modifiedEpochMs
            if (ts > 0L) (if (compact) "" else "Added ") + formatter.format(Date(ts)) else ""
        }
        FileSortField.MODIFIED_DATE -> {
            val ts = doc.modifiedEpochMs.takeIf { it > 0L } ?: doc.lastOpenedEpochMs
            if (ts > 0L) (if (compact) "" else "Modified ") + formatter.format(Date(ts)) else ""
        }
        FileSortField.RECENTLY_VIEWED -> {
            when {
                doc.lastOpenedEpochMs > 0L -> (if (compact) "" else "Viewed ") + formatter.format(Date(doc.lastOpenedEpochMs))
                doc.modifiedEpochMs > 0L -> formatter.format(Date(doc.modifiedEpochMs))
                else -> ""
            }
        }
        else -> {
            val ts = doc.modifiedEpochMs.takeIf { it > 0L } ?: doc.lastOpenedEpochMs
            if (ts > 0L) formatter.format(Date(ts)) else ""
        }
    }
    return listOf(size, datePart).filter { it.isNotBlank() }.joinToString("  •  ")
}
