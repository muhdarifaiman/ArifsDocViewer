package com.arifsdocviewer.app.ui.viewer

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.engine.pdf.OfficeToPdfConverter
import com.arifsdocviewer.app.engine.pptx.PptxEngine
import com.arifsdocviewer.app.engine.pptx.PptxPresentation
import com.arifsdocviewer.app.engine.pptx.SlideData
import com.arifsdocviewer.app.ui.components.ActionFeedbackHost
import com.arifsdocviewer.app.ui.components.FileAccessExpiredCard
import com.arifsdocviewer.app.ui.components.PptxDeckSkeleton
import com.arifsdocviewer.app.ui.components.UnsavedChangesDialog
import com.arifsdocviewer.app.ui.components.rememberActionFeedbackState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PptxViewerScreen(
    uri: Uri,
    fileName: String,
    onDocumentSaved: (Uri) -> Unit = {},
    onReselectFile: () -> Unit = {},
    onRemoveFromRecents: () -> Unit = {},
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedback = rememberActionFeedbackState()

    var originalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var slideAspectRatio by remember { mutableStateOf(16f / 9f) }
    var slides by remember { mutableStateOf<List<SlideData>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPermissionError by remember { mutableStateOf(false) }

    var isEditMode by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var matchCursor by remember { mutableStateOf(0) }

    LaunchedEffect(uri) {
        isLoading = true
        errorMessage = null
        isPermissionError = false
        originalBytes = null
        slideAspectRatio = 16f / 9f
        slides = emptyList()
        isEditMode = false
        showNotes = false
        hasUnsavedChanges = false
        showUnsavedDialog = false
        searchVisible = false
        searchQuery = ""
        matchCursor = 0
        try {
            val bytes = SafFileHelper.readBytes(context, uri)
            val parsed = withContext(Dispatchers.Default) { PptxEngine.parse(bytes) }
            originalBytes = bytes
            slideAspectRatio = parsed.aspectRatio
            slides = parsed.slides
        } catch (e: Exception) {
            isPermissionError = SafFileHelper.isPermissionDeniedError(e)
            errorMessage = e.message ?: "Unable to open presentation."
        } finally {
            isLoading = false
        }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentType.PPTX.mimeType),
    ) { destUri ->
        if (destUri != null) {
            SafFileHelper.takePersistablePermissions(context, destUri)
            scope.launch {
                val orig = originalBytes ?: return@launch
                feedback.showLoading("Saving copy…")
                val out = try {
                    withContext(Dispatchers.Default) {
                        PptxEngine.save(orig, PptxPresentation(slides))
                    }
                } catch (e: Exception) {
                    feedback.showError(e.message ?: "Failed to save presentation")
                    return@launch
                }
                val ok = SafFileHelper.writeBytes(context, destUri, out)
                if (ok) {
                    originalBytes = out
                    if (slides.any { it.notesPath == null && it.speakerNotes.isNotBlank() }) {
                        val reparsedNotes = withContext(Dispatchers.Default) {
                            PptxEngine.parse(out).slides.associate { it.slideId to it.notesPath }
                        }
                        slides = slides.map { s ->
                            val newNotesPath = reparsedNotes[s.slideId]
                            if (s.notesPath == null && newNotesPath != null) s.copy(notesPath = newNotesPath) else s
                        }
                    }
                    hasUnsavedChanges = false
                    onDocumentSaved(destUri)
                    feedback.showSaved("Saved copy")
                } else {
                    feedback.showError("Failed to save copy")
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentType.PDF.mimeType),
    ) { destUri ->
        if (destUri != null) {
            SafFileHelper.takePersistablePermissions(context, destUri)
            scope.launch {
                feedback.showLoading("Exporting to PDF…")
                val pdfBytes = try {
                    withContext(Dispatchers.Default) {
                        OfficeToPdfConverter.pptxToPdf(PptxPresentation(slides))
                    }
                } catch (e: Exception) {
                    feedback.showError(e.message ?: "PDF export failed")
                    return@launch
                }
                val ok = SafFileHelper.writeBytes(context, destUri, pdfBytes)
                if (ok) {
                    onDocumentSaved(destUri)
                    feedback.showSaved("Exported to PDF")
                } else {
                    feedback.showError("PDF export failed")
                }
            }
        }
    }

    fun saveInPlace(exitAfter: Boolean = false) {
        scope.launch {
            val orig = originalBytes ?: return@launch
            feedback.showLoading("Saving changes…")
            val out = try {
                withContext(Dispatchers.Default) {
                    PptxEngine.save(orig, PptxPresentation(slides))
                }
            } catch (e: Exception) {
                feedback.showError(e.message ?: "Failed to save presentation")
                return@launch
            }
            val ok = SafFileHelper.writeBytes(context, uri, out)
            if (ok) {
                originalBytes = out
                if (!exitAfter && slides.any { it.notesPath == null && it.speakerNotes.isNotBlank() }) {
                    val reparsedNotes = withContext(Dispatchers.Default) {
                        PptxEngine.parse(out).slides.associate { it.slideId to it.notesPath }
                    }
                    slides = slides.map { s ->
                        val newNotesPath = reparsedNotes[s.slideId]
                        if (s.notesPath == null && newNotesPath != null) s.copy(notesPath = newNotesPath) else s
                    }
                }
                hasUnsavedChanges = false
                feedback.showSaved("Saved changes")
                if (exitAfter) {
                    delay(450L)
                    onNavigateBack()
                }
            } else {
                feedback.showInfo("File is read-only — choose Save As")
                saveAsLauncher.launch("edited_$fileName")
            }
        }
    }

    BackHandler {
        if (hasUnsavedChanges) showUnsavedDialog = true else onNavigateBack()
    }

    if (showUnsavedDialog) {
        UnsavedChangesDialog(
            onSave = {
                showUnsavedDialog = false
                saveInPlace(exitAfter = true)
            },
            onDiscard = {
                showUnsavedDialog = false
                onNavigateBack()
            },
            onDismiss = { showUnsavedDialog = false },
        )
    }

    Scaffold(
        snackbarHost = { ActionFeedbackHost(feedback) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = fileName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (hasUnsavedChanges) showUnsavedDialog = true else onNavigateBack()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    var showOverflowMenu by remember { mutableStateOf(false) }
                    IconButton(onClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    }) {
                        Icon(
                            if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = "Search slides",
                        )
                    }
                    IconButton(onClick = { showNotes = !showNotes }) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Notes,
                            contentDescription = "Speaker notes",
                            tint = if (showNotes) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { isEditMode = !isEditMode }) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                            contentDescription = if (isEditMode) "View mode" else "Edit mode",
                        )
                    }
                    if (isEditMode || hasUnsavedChanges) {
                        IconButton(onClick = { saveInPlace() }) {
                            Icon(
                                imageVector = Icons.Outlined.Save,
                                contentDescription = "Save",
                                tint = if (hasUnsavedChanges) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save") },
                                leadingIcon = { Icon(Icons.Outlined.Save, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    saveInPlace()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Save As") },
                                leadingIcon = { Icon(Icons.Outlined.SaveAs, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    saveAsLauncher.launch("edited_$fileName")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Export to PDF") },
                                leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val base = fileName.substringBeforeLast('.')
                                    exportPdfLauncher.launch("$base.pdf")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Share") },
                                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        val orig = originalBytes ?: return@launch
                                        val bytes = try {
                                            withContext(Dispatchers.Default) {
                                                if (hasUnsavedChanges) PptxEngine.save(orig, PptxPresentation(slides)) else orig
                                            }
                                        } catch (e: Exception) {
                                            feedback.showError(e.message ?: "Failed to prepare presentation for sharing")
                                            return@launch
                                        }
                                        SafFileHelper.shareFile(context, bytes, fileName, DocumentType.PPTX.mimeType)
                                    }
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                isLoading -> PptxDeckSkeleton(modifier = Modifier.fillMaxSize())
                isPermissionError -> FileAccessExpiredCard(
                    fileName = fileName,
                    onReselectFile = onReselectFile,
                    onRemoveFromRecents = onRemoveFromRecents,
                    modifier = Modifier.align(Alignment.Center),
                )
                errorMessage != null -> Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                slides.isEmpty() -> Text(
                    text = "No slides found in this presentation.",
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> {
                    val pagerState = rememberPagerState(pageCount = { slides.size })
                    val currentIdx = pagerState.currentPage.coerceIn(0, slides.lastIndex)
                    val matchingSlides = remember(slides, searchQuery) {
                        if (searchQuery.isBlank()) emptyList()
                        else slides.mapIndexedNotNull { idx, s ->
                            val hit = s.title.contains(searchQuery, ignoreCase = true) ||
                                s.bodyParagraphs.any { it.contains(searchQuery, ignoreCase = true) } ||
                                s.speakerNotes.contains(searchQuery, ignoreCase = true)
                            if (hit) idx else null
                        }
                    }

                    LaunchedEffect(matchingSlides) {
                        matchCursor = if (matchingSlides.isEmpty()) 0 else matchCursor.coerceIn(0, matchingSlides.lastIndex)
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        if (searchVisible) {
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { q ->
                                            searchQuery = q
                                            matchCursor = 0
                                            val firstHit = slides.indexOfFirst { s ->
                                                q.isNotBlank() && (
                                                    s.title.contains(q, ignoreCase = true) ||
                                                        s.bodyParagraphs.any { it.contains(q, ignoreCase = true) } ||
                                                        s.speakerNotes.contains(q, ignoreCase = true)
                                                    )
                                            }
                                            if (firstHit >= 0) {
                                                scope.launch { pagerState.animateScrollToPage(firstHit) }
                                            }
                                        },
                                        placeholder = { Text("Search slides & notes…") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (matchingSlides.isNotEmpty()) {
                                        val safeCursor = matchCursor.coerceIn(0, matchingSlides.lastIndex)
                                        Spacer(Modifier.width(6.dp))
                                        Text("${safeCursor + 1}/${matchingSlides.size}", style = MaterialTheme.typography.labelMedium)
                                        IconButton(onClick = {
                                            val next = (safeCursor - 1).mod(matchingSlides.size)
                                            matchCursor = next
                                            scope.launch { pagerState.animateScrollToPage(matchingSlides[next]) }
                                        }) {
                                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous match")
                                        }
                                        IconButton(onClick = {
                                            val next = (safeCursor + 1) % matchingSlides.size
                                            matchCursor = next
                                            scope.launch { pagerState.animateScrollToPage(matchingSlides[next]) }
                                        }) {
                                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next match")
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalPager(
                            state = pagerState,
                            key = { slides[it].slideId },
                            contentPadding = PaddingValues(16.dp),
                            pageSpacing = 12.dp,
                            modifier = Modifier.weight(1f),
                        ) { pageIdx ->
                            val slide = slides[pageIdx]
                            if (!isEditMode) {
                                PptxSlideCanvasView(
                                    slide = slide,
                                    aspectRatio = slideAspectRatio,
                                    decodeBitmap = { SafFileHelper.decodeUprightBitmap(it, maxDim = 1800) },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = slide.title,
                                            onValueChange = { newTitle ->
                                                slides = slides.toMutableList().apply {
                                                    this[pageIdx] = slide.copy(title = newTitle)
                                                }
                                                hasUnsavedChanges = true
                                            },
                                            label = { Text("Slide Title") },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        OutlinedTextField(
                                            value = slide.bodyParagraphs.joinToString("\n"),
                                            onValueChange = { newBody ->
                                                slides = slides.toMutableList().apply {
                                                    this[pageIdx] = slide.copy(
                                                        bodyParagraphs = newBody.split("\n"),
                                                    )
                                                }
                                                hasUnsavedChanges = true
                                            },
                                            label = { Text("Slide Content (one bullet per line)") },
                                            minLines = 5,
                                            modifier = Modifier.fillMaxWidth(),
                                        )

                                        slide.images.forEachIndexed { imgIdx, imgBytes ->
                                            val bmp = remember(slide.slideId, imgIdx, imgBytes.size) {
                                                SafFileHelper.decodeUprightBitmap(imgBytes, maxDim = 1800)
                                            }
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.FillWidth,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Slide reorder / delete bar in Edit Mode
                        if (isEditMode) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                IconButton(
                                    enabled = currentIdx > 0,
                                    onClick = {
                                        val list = slides.toMutableList()
                                        val moved = list.removeAt(currentIdx)
                                        list.add(currentIdx - 1, moved)
                                        slides = list
                                        hasUnsavedChanges = true
                                        scope.launch { pagerState.animateScrollToPage(currentIdx - 1) }
                                    },
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Move slide left")
                                }
                                Text(
                                    text = "Slide ${currentIdx + 1} of ${slides.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                IconButton(
                                    enabled = currentIdx < slides.lastIndex,
                                    onClick = {
                                        val list = slides.toMutableList()
                                        val moved = list.removeAt(currentIdx)
                                        list.add(currentIdx + 1, moved)
                                        slides = list
                                        hasUnsavedChanges = true
                                        scope.launch { pagerState.animateScrollToPage(currentIdx + 1) }
                                    },
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Move slide right")
                                }
                                IconButton(
                                    enabled = slides.size > 1,
                                    onClick = {
                                        slides = slides.toMutableList().apply { removeAt(currentIdx) }
                                        hasUnsavedChanges = true
                                    },
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete slide",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        // Speaker Notes Drawer
                        if (showNotes) {
                            HorizontalDivider()
                            val currentSlide = slides[currentIdx]
                            Surface(
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                if (isEditMode) {
                                    OutlinedTextField(
                                        value = currentSlide.speakerNotes,
                                        onValueChange = { updatedNotes ->
                                            slides = slides.toMutableList().apply {
                                                this[currentIdx] = currentSlide.copy(speakerNotes = updatedNotes)
                                            }
                                            hasUnsavedChanges = true
                                        },
                                        label = { Text("Speaker Notes") },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Speaker Notes",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = currentSlide.speakerNotes.ifBlank { "No notes for this slide." },
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom Slide Thumbnail Strip
                        HorizontalDivider()
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(slides, key = { _, s -> s.slideId }) { idx, slide ->
                                val selected = idx == currentIdx
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    tonalElevation = if (selected) 4.dp else 1.dp,
                                    modifier = Modifier
                                        .width(84.dp)
                                        .aspectRatio(16f / 9f)
                                        .border(
                                            width = if (selected) 2.dp else 0.5.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(8.dp),
                                        )
                                        .clickable {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        },
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(6.dp),
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${slide.title.ifBlank { "Slide" }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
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
