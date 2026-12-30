package com.arifsdocviewer.app.ui.viewer

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.engine.docx.DocxBlock
import com.arifsdocviewer.app.engine.docx.DocxDocument
import com.arifsdocviewer.app.engine.docx.DocxEngine
import com.arifsdocviewer.app.engine.pdf.OfficeToPdfConverter
import com.arifsdocviewer.app.ui.components.ActionFeedbackHost
import com.arifsdocviewer.app.ui.components.DocxDocumentSkeleton
import com.arifsdocviewer.app.ui.components.FileAccessExpiredCard
import com.arifsdocviewer.app.ui.components.UnsavedChangesDialog
import com.arifsdocviewer.app.ui.components.rememberActionFeedbackState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocxViewerScreen(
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
    var docMeta by remember { mutableStateOf(DocxDocument(emptyList())) }
    var blocks by remember { mutableStateOf<List<DocxBlock>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPermissionError by remember { mutableStateOf(false) }

    var isEditMode by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableIntStateOf(-1) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var matchCursor by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    val matchingIndices = remember(blocks, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else blocks.mapIndexedNotNull { idx, b ->
            val hit = when (b) {
                is DocxBlock.Paragraph -> b.text.contains(searchQuery, ignoreCase = true)
                is DocxBlock.Table -> b.rows.any { row -> row.any { it.contains(searchQuery, ignoreCase = true) } }
                is DocxBlock.ImageBlock -> false
            }
            if (hit) idx else null
        }
    }

    LaunchedEffect(searchQuery, matchingIndices) {
        if (searchQuery.isNotBlank() && matchingIndices.isNotEmpty()) {
            val targetIdx = matchCursor.coerceIn(0, matchingIndices.lastIndex)
            matchCursor = targetIdx
            listState.animateScrollToItem(matchingIndices[targetIdx])
        } else {
            matchCursor = 0
        }
    }

    LaunchedEffect(uri) {
        isLoading = true
        errorMessage = null
        isPermissionError = false
        originalBytes = null
        docMeta = DocxDocument(emptyList())
        blocks = emptyList()
        isEditMode = false
        selectedIndex = -1
        hasUnsavedChanges = false
        showUnsavedDialog = false
        searchVisible = false
        searchQuery = ""
        matchCursor = 0
        try {
            val bytes = SafFileHelper.readBytes(context, uri)
            val parsed = withContext(Dispatchers.Default) { DocxEngine.parse(bytes) }
            originalBytes = bytes
            docMeta = parsed
            blocks = parsed.blocks
        } catch (e: Exception) {
            isPermissionError = SafFileHelper.isPermissionDeniedError(e)
            errorMessage = e.message ?: "Unable to open Word document."
        } finally {
            isLoading = false
        }
    }

    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentType.DOCX.mimeType),
    ) { destUri ->
        if (destUri != null) {
            SafFileHelper.takePersistablePermissions(context, destUri)
            scope.launch {
                val orig = originalBytes ?: return@launch
                feedback.showLoading("Saving copy…")
                val out = try {
                    withContext(Dispatchers.Default) {
                        DocxEngine.save(orig, DocxDocument(blocks))
                    }
                } catch (e: Exception) {
                    feedback.showError(e.message ?: "Failed to save Word document")
                    return@launch
                }
                val ok = SafFileHelper.writeBytes(context, destUri, out)
                if (ok) {
                    originalBytes = out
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
                        OfficeToPdfConverter.docxToPdf(DocxDocument(blocks))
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
                    DocxEngine.save(orig, DocxDocument(blocks))
                }
            } catch (e: Exception) {
                feedback.showError(e.message ?: "Failed to save Word document")
                return@launch
            }
            val ok = SafFileHelper.writeBytes(context, uri, out)
            if (ok) {
                originalBytes = out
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
                            imageVector = if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = "Search in document",
                        )
                    }
                    IconButton(onClick = { isEditMode = !isEditMode }) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                            contentDescription = if (isEditMode) "Read mode" else "Edit mode",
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
                                                if (hasUnsavedChanges) DocxEngine.save(orig, DocxDocument(blocks)) else orig
                                            }
                                        } catch (e: Exception) {
                                            feedback.showError(e.message ?: "Failed to prepare Word document for sharing")
                                            return@launch
                                        }
                                        SafFileHelper.shareFile(context, bytes, fileName, DocumentType.DOCX.mimeType)
                                    }
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (isEditMode) {
                val selectedBlock = blocks.getOrNull(selectedIndex) as? DocxBlock.Paragraph
                BottomAppBar {
                    IconButton(
                        enabled = selectedBlock != null,
                        onClick = {
                            if (selectedBlock != null) {
                                val nextHeading = (selectedBlock.headingLevel + 1) % 4
                                blocks = blocks.toMutableList().apply {
                                    this[selectedIndex] = selectedBlock.copy(headingLevel = nextHeading)
                                }
                                hasUnsavedChanges = true
                            }
                        },
                    ) {
                        Icon(
                            Icons.Outlined.Title,
                            contentDescription = "Cycle heading",
                            tint = if ((selectedBlock?.headingLevel ?: 0) > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        enabled = selectedBlock != null,
                        onClick = {
                            if (selectedBlock != null) {
                                blocks = blocks.toMutableList().apply {
                                    this[selectedIndex] = selectedBlock.copy(isBold = !selectedBlock.isBold)
                                }
                                hasUnsavedChanges = true
                            }
                        },
                    ) {
                        Icon(
                            Icons.Outlined.FormatBold,
                            contentDescription = "Bold",
                            tint = if (selectedBlock?.isBold == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        enabled = selectedBlock != null,
                        onClick = {
                            if (selectedBlock != null) {
                                blocks = blocks.toMutableList().apply {
                                    this[selectedIndex] = selectedBlock.copy(isItalic = !selectedBlock.isItalic)
                                }
                                hasUnsavedChanges = true
                            }
                        },
                    ) {
                        Icon(
                            Icons.Outlined.FormatItalic,
                            contentDescription = "Italic",
                            tint = if (selectedBlock?.isItalic == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        val insertAt = if (selectedIndex in blocks.indices) selectedIndex + 1 else blocks.size
                        blocks = blocks.toMutableList().apply {
                            add(insertAt, DocxBlock.Paragraph(text = ""))
                        }
                        selectedIndex = insertAt
                        hasUnsavedChanges = true
                        feedback.showInfo("Added paragraph")
                    }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Add paragraph")
                    }
                    IconButton(
                        enabled = selectedIndex in blocks.indices && blocks.size > 1,
                        onClick = {
                            blocks = blocks.toMutableList().apply { removeAt(selectedIndex) }
                            selectedIndex = (selectedIndex - 1).coerceAtLeast(0)
                            hasUnsavedChanges = true
                            feedback.showDeleted("Removed paragraph")
                        },
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete block",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                isLoading -> DocxDocumentSkeleton(modifier = Modifier.fillMaxSize())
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
                blocks.isEmpty() -> Text(
                    text = "No content found in this Word document.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (searchVisible) {
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = {
                                            searchQuery = it
                                            matchCursor = 0
                                        },
                                        placeholder = { Text("Search in Word document…") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (matchingIndices.isNotEmpty()) {
                                        Spacer(Modifier.width(6.dp))
                                        Text("${matchCursor + 1}/${matchingIndices.size}", style = MaterialTheme.typography.labelMedium)
                                        IconButton(onClick = {
                                            matchCursor = (matchCursor - 1).mod(matchingIndices.size)
                                            scope.launch { listState.animateScrollToItem(matchingIndices[matchCursor]) }
                                        }) {
                                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous")
                                        }
                                        IconButton(onClick = {
                                            matchCursor = (matchCursor + 1) % matchingIndices.size
                                            scope.launch { listState.animateScrollToItem(matchingIndices[matchCursor]) }
                                        }) {
                                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next")
                                        }
                                    }
                                }
                            }
                        }

                        if (!isEditMode) {
                            DocxPaperPagesView(
                                blocks = blocks,
                                docMeta = docMeta,
                                matchingIndices = matchingIndices,
                                listState = listState,
                                decodeBitmap = { SafFileHelper.decodeUprightBitmap(it, maxDim = 1800) },
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            ) {
                                itemsIndexed(blocks, key = { _, b -> b.id }) { index, block ->
                                    val isMatch = index in matchingIndices
                                    Box(
                                        modifier = if (isMatch) {
                                            Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                                .padding(6.dp)
                                        } else Modifier.fillMaxWidth(),
                                    ) {
                                        when (block) {
                                            is DocxBlock.Paragraph -> {
                                                val fontSize = when (block.headingLevel) {
                                                    1 -> 24.sp
                                                    2 -> 20.sp
                                                    3 -> 17.sp
                                                    else -> 15.5.sp
                                                }
                                                val fontWeight = if (block.isBold || block.headingLevel > 0) FontWeight.SemiBold else FontWeight.Normal
                                                val fontStyle = if (block.isItalic) FontStyle.Italic else FontStyle.Normal
                                                val textStyle = TextStyle(
                                                    fontSize = fontSize,
                                                    fontWeight = fontWeight,
                                                    fontStyle = fontStyle,
                                                    lineHeight = (fontSize.value * 1.45f).sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                val isSelected = selectedIndex == index
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    tonalElevation = if (isSelected) 2.dp else 0.dp,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { selectedIndex = index },
                                                ) {
                                                    OutlinedTextField(
                                                        value = block.text,
                                                        onValueChange = { updatedText ->
                                                            selectedIndex = index
                                                            blocks = blocks.toMutableList().apply {
                                                                this[index] = block.copy(text = updatedText)
                                                            }
                                                            hasUnsavedChanges = true
                                                        },
                                                        textStyle = textStyle,
                                                        placeholder = { Text("Paragraph text…") },
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            }

                                            is DocxBlock.Table -> {
                                                DocxTableView(
                                                    table = block,
                                                    isEditMode = true,
                                                    onSelect = { selectedIndex = index },
                                                    onCellEdited = { r, c, value ->
                                                        selectedIndex = index
                                                        val updatedRows = block.rows.mapIndexed { rIdx, row ->
                                                            if (rIdx != r) row else row.mapIndexed { cIdx, cell ->
                                                                if (cIdx == c) value else cell
                                                            }
                                                        }
                                                        blocks = blocks.toMutableList().apply {
                                                            this[index] = block.copy(rows = updatedRows)
                                                        }
                                                        hasUnsavedChanges = true
                                                    },
                                                )
                                            }

                                            is DocxBlock.ImageBlock -> {
                                                val bitmap = remember(block.id) {
                                                    SafFileHelper.decodeUprightBitmap(block.bytes, maxDim = 1800)
                                                }
                                                if (bitmap != null) {
                                                    Image(
                                                        bitmap = bitmap.asImageBitmap(),
                                                        contentDescription = null,
                                                        contentScale = ContentScale.FillWidth,
                                                        modifier = Modifier.fillMaxWidth(),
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

@Composable
private fun DocxTableView(
    table: DocxBlock.Table,
    isEditMode: Boolean,
    onSelect: () -> Unit,
    onCellEdited: (row: Int, col: Int, value: String) -> Unit,
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .horizontalScroll(rememberScrollState()),
    ) {
        table.rows.forEachIndexed { rIdx, row ->
            Row {
                row.forEachIndexed { cIdx, cell ->
                    Box(
                        modifier = Modifier
                            .width(140.dp)
                            .border(0.5.dp, borderColor)
                            .clickable { onSelect() }
                            .padding(8.dp),
                    ) {
                        if (isEditMode) {
                            BasicTextField(
                                value = cell,
                                onValueChange = {
                                    onSelect()
                                    onCellEdited(rIdx, cIdx, it)
                                },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Text(
                                text = cell,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (rIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}
