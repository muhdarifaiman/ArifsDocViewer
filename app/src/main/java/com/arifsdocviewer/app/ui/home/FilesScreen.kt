package com.arifsdocviewer.app.ui.home

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.data.DocumentSorter
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.FileSortField
import com.arifsdocviewer.app.data.FilesViewMode
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.ui.components.BatchDeleteConfirmationDialog
import com.arifsdocviewer.app.ui.components.DeleteFileConfirmationDialog
import com.arifsdocviewer.app.ui.components.DocumentPreviewFrame
import com.arifsdocviewer.app.ui.components.DocumentTypeBadge
import com.arifsdocviewer.app.ui.components.FileInfoDialog
import com.arifsdocviewer.app.ui.components.FileSortMenuButton
import com.arifsdocviewer.app.ui.components.FileViewModeToggleButton
import com.arifsdocviewer.app.ui.components.FilesGridSkeleton
import com.arifsdocviewer.app.ui.components.FilesListSkeleton
import com.arifsdocviewer.app.ui.components.RenameFileDialog
import com.arifsdocviewer.app.ui.components.formatDocumentSubtitle
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import com.arifsdocviewer.app.ui.theme.accentColor
import com.arifsdocviewer.app.ui.theme.expressivePressScale
import java.text.SimpleDateFormat
import java.util.Locale

private enum class FileFilter(
    val label: String,
    val icon: ImageVector,
    val accentDocType: DocumentType?,
) {
    ALL("All files", Icons.Outlined.GridView, null),
    PINNED("Pinned", Icons.Outlined.PushPin, null),
    PDF("PDF", Icons.Outlined.PictureAsPdf, DocumentType.PDF),
    WORD("Word", Icons.Outlined.Description, DocumentType.DOCX),
    EXCEL("Excel & CSV", Icons.Outlined.TableChart, DocumentType.XLSX),
    PPT("PowerPoint", Icons.Outlined.Slideshow, DocumentType.PPTX),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    recentDocuments: List<RecentDocument>,
    watchedFolderLabel: String?,
    isScanning: Boolean,
    viewMode: FilesViewMode,
    sortField: FileSortField,
    sortAscending: Boolean,
    onToggleViewMode: (FilesViewMode) -> Unit,
    onSelectSort: (FileSortField, Boolean) -> Unit,
    onSelectFolders: () -> Unit,
    onAllowDownloadsFolder: () -> Unit,
    onRefreshFolder: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenRecent: (RecentDocument) -> Unit,
    onTogglePin: (RecentDocument) -> Unit,
    onRenameFile: (RecentDocument, String) -> Unit,
    onDuplicateFile: (RecentDocument) -> Unit,
    onRemoveFromApp: (RecentDocument) -> Unit,
    onDeleteFromDevice: (RecentDocument) -> Unit,
    onBatchMergePdfs: (List<RecentDocument>) -> Unit,
    onBatchShareFiles: (List<RecentDocument>) -> Unit,
    onBatchRemoveFromApp: (List<RecentDocument>) -> Unit,
    onBatchDeleteFromDevice: (List<RecentDocument>) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val motionEnabled = LocalMotionEnabled.current

    var selectedFilter by remember { mutableStateOf(FileFilter.ALL) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // Single-file action dialogs
    var pendingDeleteDoc by remember { mutableStateOf<RecentDocument?>(null) }
    var pendingRenameDoc by remember { mutableStateOf<RecentDocument?>(null) }
    var infoDoc by remember { mutableStateOf<RecentDocument?>(null) }
    var infoPageCount by remember { mutableStateOf<Int?>(null) }
    var infoLoadingPages by remember { mutableStateOf(false) }

    val filtered = remember(recentDocuments, selectedFilter, searchQuery, sortField, sortAscending) {
        val matching = recentDocuments.filter { doc ->
            val matchesFilter = when (selectedFilter) {
                FileFilter.ALL -> true
                FileFilter.PINNED -> doc.isPinned
                FileFilter.PDF -> doc.type == DocumentType.PDF
                FileFilter.WORD -> doc.type == DocumentType.DOCX
                FileFilter.EXCEL -> doc.type == DocumentType.XLSX || doc.type == DocumentType.CSV
                FileFilter.PPT -> doc.type == DocumentType.PPTX
            }
            val matchesQuery = searchQuery.isBlank() ||
                doc.displayName.contains(searchQuery.trim(), ignoreCase = true)
            matchesFilter && matchesQuery
        }
        DocumentSorter.sort(matching, sortField, sortAscending)
    }

    // Multi-select batch mode state (scoped strictly to visible filtered documents)
    var selectedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteDialog by remember { mutableStateOf(false) }

    val visibleUriSet = remember(filtered) { filtered.mapTo(HashSet()) { it.uriString } }
    val activeSelectedUris = remember(selectedUris, visibleUriSet) {
        selectedUris.filterTo(LinkedHashSet()) { it in visibleUriSet }
    }
    LaunchedEffect(activeSelectedUris) {
        if (selectedUris != activeSelectedUris) {
            selectedUris = activeSelectedUris
        }
    }
    val inSelectionMode = activeSelectedUris.isNotEmpty()
    val selectedDocs = remember(filtered, activeSelectedUris) {
        filtered.filter { it.uriString in activeSelectedUris }
    }
    val selectedPdfDocs = remember(selectedDocs) {
        selectedDocs.filter { it.type == DocumentType.PDF }
    }

    fun toggleSelection(uriString: String) {
        selectedUris = if (uriString in activeSelectedUris) {
            activeSelectedUris - uriString
        } else {
            activeSelectedUris + uriString
        }
    }

    LaunchedEffect(infoDoc) {
        val doc = infoDoc
        if (doc != null && doc.type == DocumentType.PDF) {
            infoLoadingPages = true
            infoPageCount = SafFileHelper.getPdfPageCount(context, Uri.parse(doc.uriString))
            infoLoadingPages = false
        } else {
            infoLoadingPages = false
            infoPageCount = null
        }
    }

    // Pressing system Back closes search first, or exits multi-select mode before exiting the app
    BackHandler(enabled = searchVisible) {
        searchVisible = false
        searchQuery = ""
    }
    BackHandler(enabled = inSelectionMode) {
        selectedUris = emptySet()
    }

    pendingDeleteDoc?.let { target ->
        DeleteFileConfirmationDialog(
            fileName = target.displayName,
            onRemoveFromApp = {
                pendingDeleteDoc = null
                onRemoveFromApp(target)
            },
            onDeleteFromDevice = {
                pendingDeleteDoc = null
                onDeleteFromDevice(target)
            },
            onDismiss = { pendingDeleteDoc = null },
        )
    }

    pendingRenameDoc?.let { target ->
        RenameFileDialog(
            currentName = target.displayName,
            onConfirm = { newName ->
                pendingRenameDoc = null
                onRenameFile(target, newName)
            },
            onDismiss = { pendingRenameDoc = null },
        )
    }

    infoDoc?.let { target ->
        FileInfoDialog(
            doc = target,
            pageCount = infoPageCount,
            isLoadingPages = infoLoadingPages,
            onDismiss = { infoDoc = null },
        )
    }

    if (showBatchDeleteDialog && selectedDocs.isNotEmpty()) {
        BatchDeleteConfirmationDialog(
            count = selectedDocs.size,
            onRemoveFromApp = {
                val batch = selectedDocs
                showBatchDeleteDialog = false
                selectedUris = emptySet()
                onBatchRemoveFromApp(batch)
            },
            onDeleteFromDevice = {
                val batch = selectedDocs
                showBatchDeleteDialog = false
                selectedUris = emptySet()
                onBatchDeleteFromDevice(batch)
            },
            onDismiss = { showBatchDeleteDialog = false },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            if (inSelectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        actionIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    navigationIcon = {
                        IconButton(onClick = { selectedUris = emptySet() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Exit selection")
                        }
                    },
                    title = {
                        Text(
                            text = "${selectedDocs.size} selected",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val filteredUris = filtered.mapTo(LinkedHashSet()) { it.uriString }
                                selectedUris = if (filteredUris.isNotEmpty() && filteredUris.all { it in activeSelectedUris }) {
                                    emptySet()
                                } else {
                                    filteredUris
                                }
                            },
                        ) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "Select all")
                        }
                        if (selectedPdfDocs.size >= 2) {
                            IconButton(
                                onClick = {
                                    val pdfs = selectedPdfDocs
                                    selectedUris = emptySet()
                                    onBatchMergePdfs(pdfs)
                                },
                            ) {
                                Icon(Icons.Outlined.LibraryAdd, contentDescription = "Merge selected PDFs")
                            }
                        }
                        IconButton(
                            onClick = {
                                val batch = selectedDocs
                                selectedUris = emptySet()
                                onBatchShareFiles(batch)
                            },
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share selected files")
                        }
                        IconButton(onClick = { showBatchDeleteDialog = true }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete selected files")
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = "Arif's DocuTools",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    },
                    actions = {
                        if (watchedFolderLabel != null) {
                            IconButton(onClick = onRefreshFolder) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Refresh synced folders",
                                )
                            }
                        }
                        IconButton(onClick = {
                            searchVisible = !searchVisible
                            if (!searchVisible) searchQuery = ""
                        }) {
                            Icon(
                                imageVector = if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                                contentDescription = "Search files",
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                            )
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = !inSelectionMode,
                enter = if (motionEnabled) scaleIn() + fadeIn() else fadeIn(ExpressiveMotion.floatSpring(false)),
                exit = if (motionEnabled) scaleOut() + fadeOut() else fadeOut(ExpressiveMotion.floatSpring(false)),
            ) {
                ExtendedFloatingActionButton(
                    onClick = onOpenFilePicker,
                    icon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
                    text = { Text("Open file") },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            AnimatedVisibility(
                visible = searchVisible && !inSelectionMode,
                enter = if (motionEnabled) expandVertically() + fadeIn() else fadeIn(ExpressiveMotion.floatSpring(false)),
                exit = if (motionEnabled) shrinkVertically() + fadeOut() else fadeOut(ExpressiveMotion.floatSpring(false)),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search documents…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            // Compact, zero-scroll icon filter bar (fits all 6 categories cleanly on one row)
            Surface(
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                ) {
                    FileFilter.entries.forEach { filter ->
                        IconFilterPill(
                            filter = filter,
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Slim status & view/sort control row directly below the 6-icon filter bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${selectedFilter.label}  •  ${filtered.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (watchedFolderLabel != null) {
                        Text(
                            text = "Synced: $watchedFolderLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onOpenSettings),
                        )
                    }
                }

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

            AnimatedVisibility(visible = isScanning && recentDocuments.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
            }

            // Granular folder access prompt when no folders or Downloads are linked yet
            if (watchedFolderLabel == null && !inSelectionMode) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.FolderShared,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Auto-populate documents from selected folders",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            TextButton(onClick = onAllowDownloadsFolder) {
                                Text("Root Downloads")
                            }
                            TextButton(onClick = onSelectFolders) {
                                Text("Select Folders", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            when {
                isScanning && recentDocuments.isEmpty() -> {
                    if (viewMode == FilesViewMode.THUMBNAIL) {
                        FilesGridSkeleton(modifier = Modifier.weight(1f))
                    } else {
                        FilesListSkeleton(modifier = Modifier.weight(1f))
                    }
                }

                filtered.isEmpty() -> {
                    EmptyFilesState(
                        hasAnyRecents = recentDocuments.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                }

                else -> {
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
                        label = "filesViewModeSwitch",
                    ) { activeMode ->
                        when (activeMode) {
                            FilesViewMode.LIST -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 96.dp),
                                ) {
                                    items(filtered, key = { it.uriString }) { doc ->
                                        val isSelected = doc.uriString in activeSelectedUris
                                        val itemMod = if (motionEnabled) Modifier.animateItem() else Modifier
                                        Column(modifier = itemMod) {
                                            RecentFileRow(
                                                doc = doc,
                                                sortField = sortField,
                                                inSelectionMode = inSelectionMode,
                                                isSelected = isSelected,
                                                onClick = {
                                                    if (inSelectionMode) {
                                                        toggleSelection(doc.uriString)
                                                    } else {
                                                        onOpenRecent(doc)
                                                    }
                                                },
                                                onLongClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    toggleSelection(doc.uriString)
                                                },
                                                onTogglePin = { onTogglePin(doc) },
                                                onRename = { pendingRenameDoc = doc },
                                                onDuplicate = { onDuplicateFile(doc) },
                                                onFileInfo = { infoDoc = doc },
                                                onRequestDelete = { pendingDeleteDoc = doc },
                                            )
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            )
                                        }
                                    }
                                }
                            }

                            FilesViewMode.THUMBNAIL -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = 96.dp,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(filtered, key = { it.uriString }) { doc ->
                                        val isSelected = doc.uriString in activeSelectedUris
                                        val itemMod = if (motionEnabled) Modifier.animateItem() else Modifier
                                        ThumbnailFileCard(
                                            doc = doc,
                                            sortField = sortField,
                                            inSelectionMode = inSelectionMode,
                                            isSelected = isSelected,
                                            onClick = {
                                                if (inSelectionMode) {
                                                    toggleSelection(doc.uriString)
                                                } else {
                                                    onOpenRecent(doc)
                                                }
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                toggleSelection(doc.uriString)
                                            },
                                            onTogglePin = { onTogglePin(doc) },
                                            onRename = { pendingRenameDoc = doc },
                                            onDuplicate = { onDuplicateFile(doc) },
                                            onFileInfo = { infoDoc = doc },
                                            onRequestDelete = { pendingDeleteDoc = doc },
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
}

@Composable
private fun FileQuickActionsMenu(
    expanded: Boolean,
    doc: RecentDocument,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onFileInfo: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            text = { Text(if (doc.isPinned) "Unpin" else "Pin to top") },
            leadingIcon = {
                Icon(
                    imageVector = if (doc.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = null,
                )
            },
            onClick = {
                onDismiss()
                onTogglePin()
            },
        )
        DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
            onClick = {
                onDismiss()
                onRename()
            },
        )
        DropdownMenuItem(
            text = { Text("Duplicate") },
            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
            onClick = {
                onDismiss()
                onDuplicate()
            },
        )
        DropdownMenuItem(
            text = { Text("File Info") },
            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
            onClick = {
                onDismiss()
                onFileInfo()
            },
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Remove / Delete…", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            onClick = {
                onDismiss()
                onRequestDelete()
            },
        )
    }
}

@Composable
private fun IconFilterPill(
    filter: FileFilter,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val activeAccent = filter.accentDocType?.accentColor() ?: MaterialTheme.colorScheme.primary
    val bgColor by animateColorAsState(
        targetValue = if (selected) activeAccent.copy(alpha = 0.18f) else Color.Transparent,
        label = "filterBg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "filterTint",
    )
    val cornerDp by animateDpAsState(
        targetValue = if (selected) 16.dp else 10.dp,
        animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
        label = "filterCorner",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1.0f,
        animationSpec = ExpressiveMotion.floatSpring(motionEnabled, bouncy = true),
        label = "filterIconScale",
    )

    Surface(
        shape = RoundedCornerShape(cornerDp),
        color = bgColor,
        modifier = modifier
            .height(42.dp)
            .expressivePressScale(interactionSource, pressedScale = 0.92f)
            .clip(RoundedCornerShape(cornerDp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (filter == FileFilter.PINNED && selected) Icons.Filled.PushPin else filter.icon,
                contentDescription = filter.label,
                tint = iconTint,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentFileRow(
    doc: RecentDocument,
    sortField: FileSortField,
    inSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onFileInfo: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val subtitle = remember(doc, sortField) {
        formatDocumentSubtitle(doc, sortField, dateFormatter, compact = false)
    }
    var showMenu by remember { mutableStateOf(false) }
    val rowBg by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
        label = "rowSelectBg",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (inSelectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (isSelected) "Selected" else "Not selected",
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        DocumentTypeBadge(type = doc.type)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = doc.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (doc.isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!inSelectionMode) {
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "File options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FileQuickActionsMenu(
                    expanded = showMenu,
                    doc = doc,
                    onDismiss = { showMenu = false },
                    onTogglePin = onTogglePin,
                    onRename = onRename,
                    onDuplicate = onDuplicate,
                    onFileInfo = onFileInfo,
                    onRequestDelete = onRequestDelete,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThumbnailFileCard(
    doc: RecentDocument,
    sortField: FileSortField,
    inSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onFileInfo: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val dateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val subtitle = remember(doc, sortField) {
        formatDocumentSubtitle(doc, sortField, dateFormatter, compact = true)
    }
    var showMenu by remember { mutableStateOf(false) }
    val cardBg by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f) else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "thumbSelectBg",
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 0.5.dp),
        modifier = modifier
            .fillMaxWidth()
            .expressivePressScale(interactionSource, pressedScale = 0.96f)
            .then(
                if (isSelected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                } else Modifier,
            )
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            DocumentPreviewFrame(
                doc = doc,
                topEndOverlay = {
                    if (inSelectionMode) {
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(24.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = if (isSelected) "Selected" else "Not selected",
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else if (doc.isPinned) {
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
                },
            )

            Spacer(Modifier.height(8.dp))

            // Footer: Filename + subtitle + compact ⋮ menu
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 2.dp),
                ) {
                    Text(
                        text = doc.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp,
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!inSelectionMode) {
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "File options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        FileQuickActionsMenu(
                            expanded = showMenu,
                            doc = doc,
                            onDismiss = { showMenu = false },
                            onTogglePin = onTogglePin,
                            onRename = onRename,
                            onDuplicate = onDuplicate,
                            onFileInfo = onFileInfo,
                            onRequestDelete = onRequestDelete,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFilesState(
    hasAnyRecents: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (hasAnyRecents) Icons.Outlined.Search else Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = if (hasAnyRecents) "Nothing matches that filter" else "Your desk is clear",
                style = MaterialTheme.typography.titleLarge,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                text = if (hasAnyRecents) {
                    "Try clearing your search or tapping All above to see every file again."
                } else {
                    "Tap Open file below or link a folder above to view PDF, Word, Excel, CSV, or PowerPoint."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

