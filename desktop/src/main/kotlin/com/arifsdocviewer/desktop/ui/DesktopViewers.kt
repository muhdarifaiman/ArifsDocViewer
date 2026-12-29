package com.arifsdocviewer.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.engine.docx.DocxBlock
import com.arifsdocviewer.app.engine.docx.DocxDocument
import com.arifsdocviewer.app.engine.docx.DocxEngine
import com.arifsdocviewer.app.engine.pdf.AnnotationHitTest
import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotationUtils
import com.arifsdocviewer.app.engine.pdf.PdfFontFamily
import com.arifsdocviewer.app.engine.pdf.PdfShapeType
import com.arifsdocviewer.app.engine.pptx.PptxEngine
import com.arifsdocviewer.app.engine.pptx.PptxPresentation
import com.arifsdocviewer.app.engine.pptx.SlideData
import com.arifsdocviewer.app.engine.spreadsheet.CellData
import com.arifsdocviewer.app.engine.spreadsheet.FormulaEvaluator
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetEngine
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetWorkbook
import com.arifsdocviewer.desktop.data.DesktopFileHelper
import com.arifsdocviewer.desktop.data.DesktopPdfViewLayout
import com.arifsdocviewer.desktop.data.DesktopSettings
import com.arifsdocviewer.desktop.data.DesktopSettingsRepository
import com.arifsdocviewer.desktop.engine.DesktopPdfEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private enum class DesktopPdfMode { READ, ANNOTATE, ORGANIZE }
private enum class DesktopAnnotTool { PEN, HIGHLIGHTER, TEXT, SHAPE, SIGNATURE, IMAGE, ERASER }

private val DesktopAnnotColors = listOf(
    0xFF0F172A.toInt(),
    0xFFDC2626.toInt(),
    0xFF2563EB.toInt(),
    0xFF16A34A.toInt(),
    0xFFF59E0B.toInt(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopPdfViewerScreen(
    file: File,
    settings: DesktopSettings,
    settingsRepository: DesktopSettingsRepository,
    initialPageIndex: Int,
    onPageChanged: (Int) -> Unit,
    onDocumentSaved: (File) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var currentBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pages by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var pageOps by remember { mutableStateOf<List<PageOperation>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var mode by remember { mutableStateOf(DesktopPdfMode.READ) }
    var layout by remember(settings.pdfViewLayout) { mutableStateOf(settings.pdfViewLayout) }
    var zoom by remember { mutableFloatStateOf(1f) }

    var annotations by remember { mutableStateOf<List<PdfAnnotation>>(emptyList()) }
    var undoStack by remember { mutableStateOf<List<List<PdfAnnotation>>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<List<PdfAnnotation>>>(emptyList()) }
    var hasPageEdits by remember { mutableStateOf(false) }

    var activeTool by remember { mutableStateOf(DesktopAnnotTool.PEN) }
    var activeShape by remember { mutableStateOf(PdfShapeType.RECTANGLE) }
    var activeColor by remember { mutableIntStateOf(DesktopAnnotColors[1]) }

    var pendingTextTarget by remember { mutableStateOf<Triple<Int, Float, Float>?>(null) }
    var textInput by remember { mutableStateOf("") }
    var showSigDialog by remember { mutableStateOf(false) }

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var matchingPages by remember { mutableStateOf<List<Int>>(emptyList()) }
    var matchCursor by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()
    var currentPage by remember { mutableIntStateOf(initialPageIndex.coerceAtLeast(0)) }

    val hasUnsaved = annotations.isNotEmpty() || hasPageEdits

    fun commitAnnotations(next: List<PdfAnnotation>) {
        undoStack = (undoStack + listOf(annotations)).takeLast(25)
        redoStack = emptyList()
        annotations = next
    }

    suspend fun loadPdf(bytes: ByteArray, resumePage: Int) {
        isLoading = true
        errorMsg = null
        try {
            val rendered = DesktopPdfEngine.renderPdfPages(bytes)
            pages = rendered
            currentBytes = bytes
            pageOps = rendered.indices.map { PageOperation(originalIndex = it) }
            annotations = emptyList()
            undoStack = emptyList()
            redoStack = emptyList()
            hasPageEdits = false
            val target = resumePage.coerceIn(0, (rendered.size - 1).coerceAtLeast(0))
            currentPage = target
            if (target > 0) {
                listState.scrollToItem(target)
            }
        } catch (e: Exception) {
            errorMsg = e.message ?: "Unable to open PDF."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(file.absolutePath) {
        try {
            val bytes = withContext(Dispatchers.IO) { file.readBytes() }
            loadPdf(bytes, initialPageIndex)
        } catch (e: Exception) {
            errorMsg = e.message ?: "Unable to read ${file.name}"
            isLoading = false
        }
    }

    LaunchedEffect(listState.firstVisibleItemIndex, layout, isLoading) {
        if (!isLoading && layout == DesktopPdfViewLayout.SCROLL && pageOps.isNotEmpty()) {
            val p = listState.firstVisibleItemIndex.coerceIn(0, pageOps.lastIndex)
            currentPage = p
            onPageChanged(p)
        }
    }

    LaunchedEffect(searchQuery, currentBytes) {
        val bytes = currentBytes
        if (searchQuery.isBlank() || bytes == null) {
            matchingPages = emptyList()
            matchCursor = 0
            return@LaunchedEffect
        }
        delay(250L)
        val found = runCatching {
            withContext(Dispatchers.Default) { DesktopPdfEngine.searchTextInPdf(bytes, searchQuery) }
        }.getOrDefault(emptyList())
        matchingPages = found
        matchCursor = 0
        if (found.isNotEmpty()) {
            val p = found.first()
            currentPage = p
            if (layout == DesktopPdfViewLayout.SCROLL) listState.animateScrollToItem(p)
        }
    }

    fun buildFinalPdf(): ByteArray? {
        var bytes = currentBytes ?: return null
        if (hasPageEdits) bytes = DesktopPdfEngine.organizePages(bytes, pageOps)
        if (annotations.isNotEmpty()) bytes = DesktopPdfEngine.burnAnnotationsIntoPdf(bytes, annotations)
        return bytes
    }

    fun saveToFile(targetFile: File) {
        scope.launch {
            val out = runCatching { withContext(Dispatchers.Default) { buildFinalPdf() } }.getOrNull() ?: return@launch
            val ok = runCatching {
                withContext(Dispatchers.IO) { targetFile.writeBytes(out) }
                true
            }.getOrDefault(false)
            if (ok) {
                onDocumentSaved(targetFile)
                loadPdf(out, currentPage)
                snackbar.showSnackbar("Saved to ${targetFile.name}")
            } else {
                snackbar.showSnackbar("Failed to save ${targetFile.name}")
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (pageOps.isNotEmpty()) {
                            Text(
                                "Page ${currentPage + 1} of ${pageOps.size} • ${(zoom * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { zoom = (zoom - 0.25f).coerceAtLeast(0.5f) }) {
                        Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out")
                    }
                    IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(3.0f) }) {
                        Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in")
                    }
                    IconButton(onClick = {
                        searchVisible = !searchVisible
                        if (!searchVisible) searchQuery = ""
                    }) {
                        Icon(if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search, contentDescription = "Search")
                    }

                    var showLayoutMenu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { showLayoutMenu = true }) {
                            Icon(Icons.Outlined.GridView, contentDescription = "Layout")
                        }
                        DropdownMenu(expanded = showLayoutMenu, onDismissRequest = { showLayoutMenu = false }) {
                            DesktopPdfViewLayout.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    trailingIcon = if (layout == option) {
                                        { Icon(Icons.Outlined.Check, contentDescription = null) }
                                    } else null,
                                    onClick = {
                                        showLayoutMenu = false
                                        layout = option
                                        settingsRepository.update { it.copy(pdfViewLayout = option) }
                                    },
                                )
                            }
                        }
                    }

                    IconButton(onClick = {
                        mode = if (mode == DesktopPdfMode.ANNOTATE) DesktopPdfMode.READ else DesktopPdfMode.ANNOTATE
                    }) {
                        Icon(
                            if (mode == DesktopPdfMode.ANNOTATE) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                            contentDescription = "Annotate",
                            tint = if (mode == DesktopPdfMode.ANNOTATE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    IconButton(onClick = {
                        mode = if (mode == DesktopPdfMode.ORGANIZE) DesktopPdfMode.READ else DesktopPdfMode.ORGANIZE
                    }) {
                        Icon(
                            Icons.Outlined.GridView,
                            contentDescription = "Organize Pages",
                            tint = if (mode == DesktopPdfMode.ORGANIZE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (hasUnsaved) {
                        IconButton(onClick = { saveToFile(file) }) {
                            Icon(Icons.Outlined.Save, contentDescription = "Save", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(onClick = {
                        scope.launch {
                            val dest = DesktopFileHelper.pickSaveFile("edited_${file.name}", "Save PDF As")
                            if (dest != null) saveToFile(dest)
                        }
                    }) {
                        Icon(Icons.Outlined.SaveAs, contentDescription = "Save As")
                    }
                },
            )
        },
        bottomBar = {
            if (mode == DesktopPdfMode.ANNOTATE) {
                BottomAppBar {
                    val tools = listOf(
                        Triple(DesktopAnnotTool.PEN, Icons.Outlined.Brush, "Pen"),
                        Triple(DesktopAnnotTool.HIGHLIGHTER, Icons.Outlined.AutoFixHigh, "Highlight"),
                        Triple(DesktopAnnotTool.TEXT, Icons.Outlined.TextFields, "Text"),
                        Triple(DesktopAnnotTool.SHAPE, Icons.Outlined.CropSquare, "Shape"),
                        Triple(DesktopAnnotTool.SIGNATURE, Icons.Outlined.Draw, "Sign"),
                        Triple(DesktopAnnotTool.IMAGE, Icons.Outlined.Image, "Image"),
                        Triple(DesktopAnnotTool.ERASER, Icons.Outlined.DeleteOutline, "Eraser"),
                    )
                    tools.forEach { (t, icon, label) ->
                        IconButton(onClick = {
                            activeTool = t
                            if (t == DesktopAnnotTool.SIGNATURE) showSigDialog = true
                            if (t == DesktopAnnotTool.IMAGE) {
                                scope.launch {
                                    val imgFile = DesktopFileHelper.pickOpenFile(
                                        "Choose Image Stamp",
                                        setOf("png", "jpg", "jpeg", "webp"),
                                    ) ?: return@launch
                                    val bytes = runCatching { imgFile.readBytes() }.getOrNull() ?: return@launch
                                    commitAnnotations(
                                        annotations + PdfAnnotation.ImageStamp(
                                            pageIndex = currentPage,
                                            xNorm = 0.30f,
                                            yNorm = 0.35f,
                                            widthNorm = 0.34f,
                                            heightNorm = 0.22f,
                                            imageBytes = bytes,
                                        ),
                                    )
                                }
                            }
                        }) {
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = if (activeTool == t) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    DesktopAnnotColors.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (activeColor == argb) 2.5.dp else 1.dp,
                                    color = if (activeColor == argb) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape,
                                )
                                .clickable { activeColor = argb },
                        )
                    }
                    if (activeTool == DesktopAnnotTool.SHAPE) {
                        Spacer(Modifier.width(8.dp))
                        PdfShapeType.entries.forEach { s ->
                            FilterChip(
                                selected = activeShape == s,
                                onClick = { activeShape = s },
                                label = { Text(s.label) },
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        enabled = undoStack.isNotEmpty(),
                        onClick = {
                            val prev = undoStack.last()
                            undoStack = undoStack.dropLast(1)
                            redoStack = redoStack + listOf(annotations)
                            annotations = prev
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                    }
                    IconButton(
                        enabled = redoStack.isNotEmpty(),
                        onClick = {
                            val next = redoStack.last()
                            redoStack = redoStack.dropLast(1)
                            undoStack = undoStack + listOf(annotations)
                            annotations = next
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            if (searchVisible) {
                Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search text in PDF…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        if (matchingPages.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Text("${matchCursor + 1}/${matchingPages.size}")
                            IconButton(onClick = {
                                matchCursor = (matchCursor - 1).mod(matchingPages.size)
                                val target = matchingPages[matchCursor]
                                currentPage = target
                                scope.launch { listState.animateScrollToItem(target) }
                            }) {
                                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous")
                            }
                            IconButton(onClick = {
                                matchCursor = (matchCursor + 1) % matchingPages.size
                                val target = matchingPages[matchCursor]
                                currentPage = target
                                scope.launch { listState.animateScrollToItem(target) }
                            }) {
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next")
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center))
                    mode == DesktopPdfMode.ORGANIZE -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(180.dp),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(pageOps) { idx, op ->
                                val bmp = pages.getOrNull(op.originalIndex)
                                Card {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(8.dp),
                                    ) {
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = "Page ${idx + 1}",
                                                modifier = Modifier.fillMaxWidth().aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1)),
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text("Page ${idx + 1}", style = MaterialTheme.typography.labelMedium)
                                        Row {
                                            IconButton(
                                                enabled = idx > 0,
                                                onClick = {
                                                    val old = pageOps
                                                    val next = old.toMutableList().apply {
                                                        val item = removeAt(idx)
                                                        add(idx - 1, item)
                                                    }
                                                    annotations = PdfAnnotationUtils.remapAnnotationsForPageOps(old, next, annotations)
                                                    pageOps = next
                                                    hasPageEdits = true
                                                },
                                            ) {
                                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Move left")
                                            }
                                            IconButton(onClick = {
                                                pageOps = pageOps.mapIndexed { i, item ->
                                                    if (i == idx) item.copy(extraRotationDegrees = (item.extraRotationDegrees + 90) % 360) else item
                                                }
                                                hasPageEdits = true
                                            }) {
                                                Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = "Rotate")
                                            }
                                            IconButton(
                                                enabled = idx < pageOps.lastIndex,
                                                onClick = {
                                                    val old = pageOps
                                                    val next = old.toMutableList().apply {
                                                        val item = removeAt(idx)
                                                        add(idx + 1, item)
                                                    }
                                                    annotations = PdfAnnotationUtils.remapAnnotationsForPageOps(old, next, annotations)
                                                    pageOps = next
                                                    hasPageEdits = true
                                                },
                                            ) {
                                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Move right")
                                            }
                                            IconButton(
                                                enabled = pageOps.size > 1,
                                                onClick = {
                                                    val old = pageOps
                                                    val next = old.toMutableList().apply { removeAt(idx) }
                                                    annotations = PdfAnnotationUtils.remapAnnotationsForPageOps(old, next, annotations)
                                                    pageOps = next
                                                    hasPageEdits = true
                                                },
                                            ) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    layout == DesktopPdfViewLayout.GRID -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(170.dp),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(pageOps) { idx, op ->
                                val bmp = pages.getOrNull(op.originalIndex)
                                Card(
                                    modifier = Modifier
                                        .border(
                                            if (idx == currentPage) 2.dp else 0.5.dp,
                                            if (idx == currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable {
                                            currentPage = idx
                                            layout = DesktopPdfViewLayout.SCROLL
                                            scope.launch { listState.scrollToItem(idx) }
                                        },
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxWidth().aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1)),
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("Page ${idx + 1}", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                    layout == DesktopPdfViewLayout.SINGLE_PAGE || layout == DesktopPdfViewLayout.THUMBNAILS -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(16.dp),
                            ) {
                                val op = pageOps.getOrNull(currentPage)
                                val bmp = op?.let { pages.getOrNull(it.originalIndex) }
                                if (bmp != null) {
                                    DesktopPdfPageCard(
                                        bitmap = bmp,
                                        pageIndex = currentPage,
                                        zoom = zoom,
                                        isAnnotating = mode == DesktopPdfMode.ANNOTATE,
                                        activeTool = activeTool,
                                        activeShape = activeShape,
                                        activeColor = activeColor,
                                        pageAnnotations = annotations.filter { it.pageIndex == currentPage },
                                        onAddAnnotation = { commitAnnotations(annotations + it) },
                                        onEraseAt = { xNorm, yNorm ->
                                            val hit = AnnotationHitTest.findHitAnnotationId(
                                                annotations.filter { it.pageIndex == currentPage },
                                                xNorm,
                                                yNorm,
                                            )
                                            if (hit != null) commitAnnotations(annotations.filterNot { it.id == hit })
                                        },
                                        onTapTextLocation = { xNorm, yNorm ->
                                            pendingTextTarget = Triple(currentPage, xNorm, yNorm)
                                            textInput = ""
                                        },
                                    )
                                }
                            }
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(8.dp),
                                ) {
                                    IconButton(
                                        enabled = currentPage > 0,
                                        onClick = {
                                            currentPage -= 1
                                            onPageChanged(currentPage)
                                        },
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous page")
                                    }
                                    Text("Page ${currentPage + 1} / ${pageOps.size}")
                                    IconButton(
                                        enabled = currentPage < pageOps.lastIndex,
                                        onClick = {
                                            currentPage += 1
                                            onPageChanged(currentPage)
                                        },
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next page")
                                    }
                                }
                            }
                            if (layout == DesktopPdfViewLayout.THUMBNAILS) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(pageOps) { idx, op ->
                                        val bmp = pages.getOrNull(op.originalIndex)
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .width(64.dp)
                                                .aspectRatio(0.75f)
                                                .border(
                                                    if (idx == currentPage) 2.dp else 0.5.dp,
                                                    if (idx == currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(6.dp),
                                                )
                                                .clickable {
                                                    currentPage = idx
                                                    onPageChanged(idx)
                                                },
                                        ) {
                                            if (bmp != null) {
                                                Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            itemsIndexed(pageOps) { idx, op ->
                                val bmp = pages.getOrNull(op.originalIndex)
                                if (bmp != null) {
                                    DesktopPdfPageCard(
                                        bitmap = bmp,
                                        pageIndex = idx,
                                        zoom = zoom,
                                        isAnnotating = mode == DesktopPdfMode.ANNOTATE,
                                        activeTool = activeTool,
                                        activeShape = activeShape,
                                        activeColor = activeColor,
                                        pageAnnotations = annotations.filter { it.pageIndex == idx },
                                        onAddAnnotation = { commitAnnotations(annotations + it) },
                                        onEraseAt = { xNorm, yNorm ->
                                            val hit = AnnotationHitTest.findHitAnnotationId(
                                                annotations.filter { it.pageIndex == idx },
                                                xNorm,
                                                yNorm,
                                            )
                                            if (hit != null) commitAnnotations(annotations.filterNot { it.id == hit })
                                        },
                                        onTapTextLocation = { xNorm, yNorm ->
                                            pendingTextTarget = Triple(idx, xNorm, yNorm)
                                            textInput = ""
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

    pendingTextTarget?.let { (targetPage, xNorm, yNorm) ->
        AlertDialog(
            onDismissRequest = { pendingTextTarget = null },
            title = { Text("Add Text Annotation") },
            text = {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text("Text") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    enabled = textInput.isNotBlank(),
                    onClick = {
                        commitAnnotations(
                            annotations + PdfAnnotation.TextNote(
                                pageIndex = targetPage,
                                xNorm = xNorm,
                                yNorm = yNorm,
                                text = textInput.trim(),
                                colorArgb = activeColor,
                            ),
                        )
                        pendingTextTarget = null
                    },
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextTarget = null }) { Text("Cancel") }
            },
        )
    }

    if (showSigDialog) {
        DesktopSignatureDialog(
            onDismiss = { showSigDialog = false },
            onConfirm = { strokes ->
                showSigDialog = false
                if (strokes.isNotEmpty()) {
                    commitAnnotations(
                        annotations + PdfAnnotation.SignatureStamp(
                            pageIndex = currentPage,
                            xNorm = 0.30f,
                            yNorm = 0.42f,
                            strokes = strokes,
                            colorArgb = activeColor,
                        ),
                    )
                }
            },
        )
    }
}

@Composable
private fun DesktopPdfPageCard(
    bitmap: ImageBitmap,
    pageIndex: Int,
    zoom: Float,
    isAnnotating: Boolean,
    activeTool: DesktopAnnotTool,
    activeShape: PdfShapeType,
    activeColor: Int,
    pageAnnotations: List<PdfAnnotation>,
    onAddAnnotation: (PdfAnnotation) -> Unit,
    onEraseAt: (Float, Float) -> Unit,
    onTapTextLocation: (Float, Float) -> Unit,
) {
    val baseWidthDp = (680f * zoom).dp
    val aspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
    var liveStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var liveShapeStart by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var liveShapeEnd by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    Surface(
        shadowElevation = 4.dp,
        shape = RoundedCornerShape(4.dp),
        color = Color.White,
        modifier = Modifier
            .width(baseWidthDp)
            .aspectRatio(aspect),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            Image(
                bitmap = bitmap,
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isAnnotating, activeTool, activeShape, activeColor, pageIndex) {
                        if (!isAnnotating) return@pointerInput
                        detectDragGestures(
                            onDragStart = { offset ->
                                val xn = (offset.x / size.width).coerceIn(0f, 1f)
                                val yn = (offset.y / size.height).coerceIn(0f, 1f)
                                when (activeTool) {
                                    DesktopAnnotTool.PEN, DesktopAnnotTool.HIGHLIGHTER -> liveStroke = listOf(xn to yn)
                                    DesktopAnnotTool.SHAPE -> {
                                        liveShapeStart = xn to yn
                                        liveShapeEnd = xn to yn
                                    }
                                    DesktopAnnotTool.ERASER -> onEraseAt(xn, yn)
                                    DesktopAnnotTool.TEXT -> onTapTextLocation(xn, yn)
                                    else -> Unit
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val xn = (change.position.x / size.width).coerceIn(0f, 1f)
                                val yn = (change.position.y / size.height).coerceIn(0f, 1f)
                                when (activeTool) {
                                    DesktopAnnotTool.PEN, DesktopAnnotTool.HIGHLIGHTER -> liveStroke = liveStroke + (xn to yn)
                                    DesktopAnnotTool.SHAPE -> liveShapeEnd = xn to yn
                                    DesktopAnnotTool.ERASER -> onEraseAt(xn, yn)
                                    else -> Unit
                                }
                            },
                            onDragEnd = {
                                when (activeTool) {
                                    DesktopAnnotTool.PEN, DesktopAnnotTool.HIGHLIGHTER -> {
                                        if (liveStroke.size >= 2) {
                                            val isHl = activeTool == DesktopAnnotTool.HIGHLIGHTER
                                            onAddAnnotation(
                                                PdfAnnotation.InkStroke(
                                                    pageIndex = pageIndex,
                                                    points = liveStroke,
                                                    colorArgb = activeColor,
                                                    strokeWidthNorm = if (isHl) 0.028f else 0.005f,
                                                    isHighlighter = isHl,
                                                    alpha = if (isHl) 0.35f else 1f,
                                                ),
                                            )
                                        }
                                        liveStroke = emptyList()
                                    }
                                    DesktopAnnotTool.SHAPE -> {
                                        val s = liveShapeStart
                                        val e = liveShapeEnd
                                        if (s != null && e != null) {
                                            onAddAnnotation(
                                                PdfAnnotation.ShapeItem(
                                                    pageIndex = pageIndex,
                                                    startXNorm = s.first,
                                                    startYNorm = s.second,
                                                    endXNorm = e.first,
                                                    endYNorm = e.second,
                                                    shapeType = activeShape,
                                                    colorArgb = activeColor,
                                                ),
                                            )
                                        }
                                        liveShapeStart = null
                                        liveShapeEnd = null
                                    }
                                    else -> Unit
                                }
                            },
                        )
                    },
            ) {
                for (ann in pageAnnotations) {
                    when (ann) {
                        is PdfAnnotation.InkStroke -> if (ann.points.size >= 2) {
                            val path = Path().apply {
                                moveTo(ann.points.first().first * size.width, ann.points.first().second * size.height)
                                for (i in 1 until ann.points.size) {
                                    lineTo(ann.points[i].first * size.width, ann.points[i].second * size.height)
                                }
                            }
                            drawPath(
                                path = path,
                                color = Color(ann.colorArgb).copy(alpha = ann.alpha),
                                style = Stroke(
                                    width = (ann.strokeWidthNorm * size.width).coerceAtLeast(2f),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                        is PdfAnnotation.ShapeItem -> {
                            val x1 = ann.startXNorm * size.width
                            val y1 = ann.startYNorm * size.height
                            val x2 = ann.endXNorm * size.width
                            val y2 = ann.endYNorm * size.height
                            val left = minOf(x1, x2)
                            val top = minOf(y1, y2)
                            val w = kotlin.math.abs(x2 - x1)
                            val h = kotlin.math.abs(y2 - y1)
                            when (ann.shapeType) {
                                PdfShapeType.REDACT_BOX -> drawRect(Color.Black, Offset(left, top), Size(w, h))
                                PdfShapeType.RECTANGLE -> drawRect(
                                    Color(ann.colorArgb),
                                    Offset(left, top),
                                    Size(w, h),
                                    style = Stroke(width = (ann.strokeWidthNorm * size.width).coerceAtLeast(2f)),
                                )
                                PdfShapeType.ARROW -> {
                                    val c = Color(ann.colorArgb)
                                    val sw = (ann.strokeWidthNorm * size.width).coerceAtLeast(2f)
                                    drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
                                    val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                                    val len = 14.0 + sw * 2.0
                                    val ha = Math.toRadians(28.0)
                                    drawLine(c, Offset(x2, y2), Offset((x2 - len * cos(angle - ha)).toFloat(), (y2 - len * sin(angle - ha)).toFloat()), sw)
                                    drawLine(c, Offset(x2, y2), Offset((x2 - len * cos(angle + ha)).toFloat(), (y2 - len * sin(angle + ha)).toFloat()), sw)
                                }
                            }
                        }
                        is PdfAnnotation.SignatureStamp -> {
                            val bx = ann.xNorm * size.width
                            val by = ann.yNorm * size.height
                            val bw = ann.widthNorm * size.width
                            val bh = ann.heightNorm * size.height
                            for (st in ann.strokes) {
                                if (st.size < 2) continue
                                val path = Path().apply {
                                    moveTo(bx + st.first().first * bw, by + st.first().second * bh)
                                    for (i in 1 until st.size) {
                                        lineTo(bx + st[i].first * bw, by + st[i].second * bh)
                                    }
                                }
                                drawPath(path, Color(ann.colorArgb), style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                        else -> Unit
                    }
                }

                if (liveStroke.size >= 2) {
                    val path = Path().apply {
                        moveTo(liveStroke.first().first * size.width, liveStroke.first().second * size.height)
                        for (i in 1 until liveStroke.size) {
                            lineTo(liveStroke[i].first * size.width, liveStroke[i].second * size.height)
                        }
                    }
                    val isHl = activeTool == DesktopAnnotTool.HIGHLIGHTER
                    drawPath(
                        path = path,
                        color = Color(activeColor).copy(alpha = if (isHl) 0.35f else 1f),
                        style = Stroke(width = if (isHl) 0.028f * size.width else 0.005f * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                val s = liveShapeStart
                val e = liveShapeEnd
                if (s != null && e != null) {
                    val left = minOf(s.first, e.first) * size.width
                    val top = minOf(s.second, e.second) * size.height
                    val w = kotlin.math.abs(e.first - s.first) * size.width
                    val h = kotlin.math.abs(e.second - s.second) * size.height
                    drawRect(Color(activeColor), Offset(left, top), Size(w, h), style = Stroke(3f))
                }
            }

            // Text Notes & Image Stamps overlay
            pageAnnotations.forEach { ann ->
                when (ann) {
                    is PdfAnnotation.TextNote -> {
                        Surface(
                            color = if (ann.hasBackground) Color.White.copy(alpha = 0.92f) else Color.Transparent,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .padding(start = (ann.xNorm * maxWidth.value).dp, top = (ann.yNorm * maxHeight.value).dp)
                                .widthIn(max = (ann.widthNorm * maxWidth.value).dp)
                                .border(0.75.dp, Color(ann.colorArgb).copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(6.dp),
                        ) {
                            Text(
                                text = ann.text,
                                color = Color(ann.colorArgb),
                                fontSize = ann.fontSizePt.sp,
                                fontWeight = if (ann.isBold) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (ann.isItalic) FontStyle.Italic else FontStyle.Normal,
                            )
                        }
                    }
                    is PdfAnnotation.ImageStamp -> {
                        val bmp = remember(ann.id) {
                            runCatching { ImageIO.read(ByteArrayInputStream(ann.imageBytes))?.toComposeImageBitmap() }.getOrNull()
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Stamp",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .padding(start = (ann.xNorm * maxWidth.value).dp, top = (ann.yNorm * maxHeight.value).dp)
                                    .size(
                                        width = (ann.widthNorm * maxWidth.value).dp,
                                        height = (ann.heightNorm * maxHeight.value).dp,
                                    ),
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun DesktopSignatureDialog(
    onDismiss: () -> Unit,
    onConfirm: (List<List<Pair<Float, Float>>>) -> Unit,
) {
    val strokes = remember { mutableStateListOf<List<Pair<Float, Float>>>() }
    var active by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Draw Signature") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { off ->
                                        active = listOf((off.x / size.width).coerceIn(0f, 1f) to (off.y / size.height).coerceIn(0f, 1f))
                                    },
                                    onDrag = { ch, _ ->
                                        ch.consume()
                                        active = active + ((ch.position.x / size.width).coerceIn(0f, 1f) to (ch.position.y / size.height).coerceIn(0f, 1f))
                                    },
                                    onDragEnd = {
                                        if (active.size >= 2) strokes.add(active)
                                        active = emptyList()
                                    },
                                )
                            },
                    ) {
                        for (st in strokes + listOf(active)) {
                            if (st.size < 2) continue
                            val path = Path().apply {
                                moveTo(st.first().first * size.width, st.first().second * size.height)
                                for (i in 1 until st.size) lineTo(st[i].first * size.width, st[i].second * size.height)
                            }
                            drawPath(path, Color(0xFF0F172A), style = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                }
                TextButton(onClick = { strokes.clear() }) { Text("Clear") }
            }
        },
        confirmButton = {
            Button(enabled = strokes.isNotEmpty(), onClick = { onConfirm(strokes.toList()) }) { Text("Insert") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopDocxViewerScreen(
    file: File,
    onDocumentSaved: (File) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var originalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var blocks by remember { mutableStateOf<List<DocxBlock>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isEditMode by remember { mutableStateOf(false) }
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var hasUnsaved by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchVisible by remember { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath) {
        try {
            val bytes = withContext(Dispatchers.IO) { file.readBytes() }
            val parsed = withContext(Dispatchers.Default) { DocxEngine.parse(bytes) }
            originalBytes = bytes
            blocks = parsed.blocks
        } catch (e: Exception) {
            errorMsg = e.message ?: "Unable to open Word document."
        } finally {
            isLoading = false
        }
    }

    fun saveDocx(target: File) {
        scope.launch {
            val orig = originalBytes ?: return@launch
            val out = runCatching { withContext(Dispatchers.Default) { DocxEngine.save(orig, DocxDocument(blocks)) } }.getOrNull() ?: return@launch
            withContext(Dispatchers.IO) { target.writeBytes(out) }
            originalBytes = out
            hasUnsaved = false
            onDocumentSaved(target)
            snackbar.showSnackbar("Saved ${target.name}")
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { searchVisible = !searchVisible; if (!searchVisible) searchQuery = "" }) {
                        Icon(if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search, contentDescription = "Search")
                    }
                    IconButton(onClick = { isEditMode = !isEditMode }) {
                        Icon(if (isEditMode) Icons.Outlined.Visibility else Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    if (hasUnsaved) {
                        IconButton(onClick = { saveDocx(file) }) {
                            Icon(Icons.Outlined.Save, contentDescription = "Save", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Save As") },
                                leadingIcon = { Icon(Icons.Outlined.SaveAs, null) },
                                onClick = {
                                    menu = false
                                    scope.launch { DesktopFileHelper.pickSaveFile("edited_${file.name}")?.let(::saveDocx) }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Export to PDF") },
                                leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, null) },
                                onClick = {
                                    menu = false
                                    scope.launch {
                                        val dest = DesktopFileHelper.pickSaveFile("${file.nameWithoutExtension}.pdf") ?: return@launch
                                        val pdf = withContext(Dispatchers.Default) { DesktopPdfEngine.docxToPdf(DocxDocument(blocks)) }
                                        withContext(Dispatchers.IO) { dest.writeBytes(pdf) }
                                        onDocumentSaved(dest)
                                        snackbar.showSnackbar("Exported to ${dest.name}")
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
                val sel = blocks.getOrNull(selectedIdx) as? DocxBlock.Paragraph
                BottomAppBar {
                    IconButton(enabled = sel != null, onClick = {
                        sel ?: return@IconButton
                        blocks = blocks.toMutableList().apply { this[selectedIdx] = sel.copy(headingLevel = (sel.headingLevel + 1) % 4) }
                        hasUnsaved = true
                    }) { Icon(Icons.Outlined.Title, contentDescription = "Heading") }
                    IconButton(enabled = sel != null, onClick = {
                        sel ?: return@IconButton
                        blocks = blocks.toMutableList().apply { this[selectedIdx] = sel.copy(isBold = !sel.isBold) }
                        hasUnsaved = true
                    }) { Icon(Icons.Outlined.FormatBold, contentDescription = "Bold") }
                    IconButton(enabled = sel != null, onClick = {
                        sel ?: return@IconButton
                        blocks = blocks.toMutableList().apply { this[selectedIdx] = sel.copy(isItalic = !sel.isItalic) }
                        hasUnsaved = true
                    }) { Icon(Icons.Outlined.FormatItalic, contentDescription = "Italic") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        val at = if (selectedIdx in blocks.indices) selectedIdx + 1 else blocks.size
                        blocks = blocks.toMutableList().apply { add(at, DocxBlock.Paragraph(text = "")) }
                        selectedIdx = at
                        hasUnsaved = true
                    }) { Icon(Icons.Outlined.Add, contentDescription = "Add paragraph") }
                }
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Word document…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                )
            }
            when {
                isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                errorMsg != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(errorMsg!!, color = MaterialTheme.colorScheme.error) }
                else -> LazyColumn(
                    contentPadding = PaddingValues(28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize().widthIn(max = 860.dp).align(Alignment.CenterHorizontally),
                ) {
                    itemsIndexed(blocks, key = { _, b -> b.id }) { idx, block ->
                        when (block) {
                            is DocxBlock.Paragraph -> {
                                val size = when (block.headingLevel) { 1 -> 24.sp; 2 -> 20.sp; 3 -> 17.sp; else -> 15.sp }
                                val style = TextStyle(
                                    fontSize = size,
                                    fontWeight = if (block.isBold || block.headingLevel > 0) FontWeight.SemiBold else FontWeight.Normal,
                                    fontStyle = if (block.isItalic) FontStyle.Italic else FontStyle.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val match = searchQuery.isNotBlank() && block.text.contains(searchQuery, ignoreCase = true)
                                Box(
                                    modifier = if (match) Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f), RoundedCornerShape(6.dp)).padding(6.dp) else Modifier.fillMaxWidth(),
                                ) {
                                    if (isEditMode) {
                                        OutlinedTextField(
                                            value = block.text,
                                            onValueChange = { t ->
                                                selectedIdx = idx
                                                blocks = blocks.toMutableList().apply { this[idx] = block.copy(text = t) }
                                                hasUnsaved = true
                                            },
                                            textStyle = style,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        Text(if (block.isListItem) "•  ${block.text}" else block.text, style = style)
                                    }
                                }
                            }
                            is DocxBlock.Table -> {
                                Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                    block.rows.forEachIndexed { r, row ->
                                        Row {
                                            row.forEachIndexed { c, cell ->
                                                Box(Modifier.width(150.dp).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant).padding(8.dp)) {
                                                    if (isEditMode) {
                                                        BasicTextField(
                                                            value = cell,
                                                            onValueChange = { v ->
                                                                val updatedRows = block.rows.mapIndexed { ri, rw ->
                                                                    if (ri != r) rw else rw.mapIndexed { ci, vl -> if (ci == c) v else vl }
                                                                }
                                                                blocks = blocks.toMutableList().apply { this[idx] = block.copy(rows = updatedRows) }
                                                                hasUnsaved = true
                                                            },
                                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                            modifier = Modifier.fillMaxWidth(),
                                                        )
                                                    } else {
                                                        Text(cell, fontWeight = if (r == 0) FontWeight.SemiBold else FontWeight.Normal)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            is DocxBlock.ImageBlock -> {
                                val bmp = remember(block.id) {
                                    runCatching { ImageIO.read(ByteArrayInputStream(block.bytes))?.toComposeImageBitmap() }.getOrNull()
                                }
                                if (bmp != null) {
                                    Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopSpreadsheetViewerScreen(
    file: File,
    isCsv: Boolean,
    onDocumentSaved: (File) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var originalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var workbook by remember { mutableStateOf<SpreadsheetWorkbook?>(null) }
    var activeSheet by remember { mutableIntStateOf(0) }
    var selectedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var formulaText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var hasUnsaved by remember { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath) {
        try {
            val bytes = withContext(Dispatchers.IO) { file.readBytes() }
            val parsed = withContext(Dispatchers.Default) {
                if (isCsv) SpreadsheetEngine.parseCsv(bytes) else SpreadsheetEngine.parseXlsx(bytes)
            }
            originalBytes = bytes
            workbook = parsed
        } catch (e: Exception) {
            errorMsg = e.message ?: "Unable to open spreadsheet."
        } finally {
            isLoading = false
        }
    }

    fun serialize(): ByteArray? {
        val wb = workbook ?: return null
        return if (wb.isCsv) SpreadsheetEngine.saveCsv(wb) else originalBytes?.let { SpreadsheetEngine.saveXlsx(it, wb) }
    }

    fun saveSheet(target: File) {
        scope.launch {
            val out = runCatching { withContext(Dispatchers.Default) { serialize() } }.getOrNull() ?: return@launch
            withContext(Dispatchers.IO) { target.writeBytes(out) }
            originalBytes = out
            hasUnsaved = false
            onDocumentSaved(target)
            snackbar.showSnackbar("Saved ${target.name}")
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (hasUnsaved) {
                        IconButton(onClick = { saveSheet(file) }) {
                            Icon(Icons.Outlined.Save, contentDescription = "Save", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(onClick = {
                        scope.launch { DesktopFileHelper.pickSaveFile("edited_${file.name}")?.let(::saveSheet) }
                    }) { Icon(Icons.Outlined.SaveAs, contentDescription = "Save As") }
                    IconButton(onClick = {
                        val wb = workbook ?: return@IconButton
                        scope.launch {
                            val dest = DesktopFileHelper.pickSaveFile("${file.nameWithoutExtension}.pdf") ?: return@launch
                            val pdf = withContext(Dispatchers.Default) { DesktopPdfEngine.spreadsheetToPdf(wb) }
                            withContext(Dispatchers.IO) { dest.writeBytes(pdf) }
                            onDocumentSaved(dest)
                            snackbar.showSnackbar("Exported to ${dest.name}")
                        }
                    }) { Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export PDF") }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center))
                else -> {
                    val wb = workbook ?: return@Box
                    val sheet = wb.sheets.getOrNull(activeSheet)
                    Column(Modifier.fillMaxSize()) {
                        selectedCell?.let { (r, c) ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                                Text("${SpreadsheetEngine.columnIndexToName(c)}${r + 1}", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(48.dp))
                                OutlinedTextField(
                                    value = formulaText,
                                    onValueChange = { formulaText = it },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = {
                                    val s = sheet ?: return@IconButton
                                    val newCell = SpreadsheetEngine.parseCellInput(formulaText)
                                    val updatedRows = s.rows.mapIndexed { ri, row ->
                                        if (ri != r) row else List(maxOf(row.size, c + 1)) { ci ->
                                            if (ci == c) newCell else row.getOrNull(ci) ?: CellData()
                                        }
                                    }
                                    workbook = wb.copy(sheets = wb.sheets.mapIndexed { idx, sh -> if (idx == activeSheet) sh.copy(rows = updatedRows) else sh })
                                    hasUnsaved = true
                                }) { Icon(Icons.Outlined.Check, contentDescription = "Apply") }
                            }
                            HorizontalDivider()
                        }
                        if (sheet != null) {
                            val cols = sheet.colCount.coerceAtLeast(1)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Row {
                                    Box(Modifier.width(48.dp).height(34.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant))
                                    for (c in 0 until cols) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.width(120.dp).height(34.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                            Text(SpreadsheetEngine.columnIndexToName(c), fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                                sheet.rows.forEachIndexed { rIdx, row ->
                                    Row {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.width(48.dp).height(36.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                            Text("${rIdx + 1}", style = MaterialTheme.typography.labelMedium)
                                        }
                                        for (cIdx in 0 until cols) {
                                            val cell = row.getOrNull(cIdx) ?: CellData()
                                            val display = remember(cell, sheet) { FormulaEvaluator.displayValue(cell, sheet) }
                                            val sel = selectedCell == (rIdx to cIdx)
                                            Box(
                                                contentAlignment = Alignment.CenterStart,
                                                modifier = Modifier
                                                    .width(120.dp)
                                                    .height(36.dp)
                                                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface)
                                                    .border(if (sel) 1.5.dp else 0.5.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                                    .clickable {
                                                        selectedCell = rIdx to cIdx
                                                        formulaText = cell.editableInput
                                                    }
                                                    .padding(horizontal = 8.dp),
                                            ) {
                                                Text(display, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (wb.sheets.size > 1) {
                            HorizontalDivider()
                            ScrollableTabRow(selectedTabIndex = activeSheet) {
                                wb.sheets.forEachIndexed { idx, s ->
                                    Tab(selected = activeSheet == idx, onClick = { activeSheet = idx; selectedCell = null }, text = { Text(s.name) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopPptxViewerScreen(
    file: File,
    onDocumentSaved: (File) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var originalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var slides by remember { mutableStateOf<List<SlideData>>(emptyList()) }
    var currentIdx by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isEditMode by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var hasUnsaved by remember { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath) {
        try {
            val bytes = withContext(Dispatchers.IO) { file.readBytes() }
            val parsed = withContext(Dispatchers.Default) { PptxEngine.parse(bytes) }
            originalBytes = bytes
            slides = parsed.slides
        } catch (e: Exception) {
            errorMsg = e.message ?: "Unable to open presentation."
        } finally {
            isLoading = false
        }
    }

    fun savePptx(target: File) {
        scope.launch {
            val orig = originalBytes ?: return@launch
            val out = runCatching { withContext(Dispatchers.Default) { PptxEngine.save(orig, PptxPresentation(slides)) } }.getOrNull() ?: return@launch
            withContext(Dispatchers.IO) { target.writeBytes(out) }
            originalBytes = out
            hasUnsaved = false
            onDocumentSaved(target)
            snackbar.showSnackbar("Saved ${target.name}")
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showNotes = !showNotes }) {
                        Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = "Notes", tint = if (showNotes) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { isEditMode = !isEditMode }) {
                        Icon(if (isEditMode) Icons.Outlined.Visibility else Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    if (hasUnsaved) {
                        IconButton(onClick = { savePptx(file) }) {
                            Icon(Icons.Outlined.Save, contentDescription = "Save", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(onClick = {
                        scope.launch { DesktopFileHelper.pickSaveFile("edited_${file.name}")?.let(::savePptx) }
                    }) { Icon(Icons.Outlined.SaveAs, contentDescription = "Save As") }
                    IconButton(onClick = {
                        scope.launch {
                            val dest = DesktopFileHelper.pickSaveFile("${file.nameWithoutExtension}.pdf") ?: return@launch
                            val pdf = withContext(Dispatchers.Default) { DesktopPdfEngine.pptxToPdf(PptxPresentation(slides)) }
                            withContext(Dispatchers.IO) { dest.writeBytes(pdf) }
                            onDocumentSaved(dest)
                            snackbar.showSnackbar("Exported to ${dest.name}")
                        }
                    }) { Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export PDF") }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center))
                slides.isEmpty() -> Text("No slides found.", modifier = Modifier.align(Alignment.Center))
                else -> {
                    val safeIdx = currentIdx.coerceIn(0, slides.lastIndex)
                    val slide = slides[safeIdx]
                    Column(Modifier.fillMaxSize()) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(2.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                            ) {
                                if (isEditMode) {
                                    OutlinedTextField(
                                        value = slide.title,
                                        onValueChange = { t ->
                                            slides = slides.toMutableList().apply { this[safeIdx] = slide.copy(title = t) }
                                            hasUnsaved = true
                                        },
                                        label = { Text("Slide Title") },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = slide.bodyParagraphs.joinToString("\n"),
                                        onValueChange = { b ->
                                            slides = slides.toMutableList().apply { this[safeIdx] = slide.copy(bodyParagraphs = b.split("\n")) }
                                            hasUnsaved = true
                                        },
                                        label = { Text("Bullets") },
                                        minLines = 5,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    if (slide.title.isNotBlank()) Text(slide.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                                    slide.bodyParagraphs.forEach { if (it.isNotBlank()) Text("•  $it", style = MaterialTheme.typography.bodyLarge) }
                                }
                                slide.images.forEach { imgBytes ->
                                    val bmp = remember(imgBytes) {
                                        runCatching { ImageIO.read(ByteArrayInputStream(imgBytes))?.toComposeImageBitmap() }.getOrNull()
                                    }
                                    if (bmp != null) {
                                        Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                        if (showNotes) {
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                                Text(slide.speakerNotes.ifBlank { "No speaker notes." }, modifier = Modifier.padding(12.dp))
                            }
                        }
                        HorizontalDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                        ) {
                            IconButton(enabled = safeIdx > 0, onClick = { currentIdx = safeIdx - 1 }) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Prev")
                            }
                            Text("Slide ${safeIdx + 1} / ${slides.size}")
                            IconButton(enabled = safeIdx < slides.lastIndex, onClick = { currentIdx = safeIdx + 1 }) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next")
                            }
                        }
                    }
                }
            }
        }
    }
}
