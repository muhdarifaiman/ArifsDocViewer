package com.arifsdocviewer.app.ui.viewer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.data.AppSettings
import com.arifsdocviewer.app.data.AppSettingsRepository
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.PdfThumbnailCache
import com.arifsdocviewer.app.data.PdfViewLayout
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.engine.pdf.AnnotationHitTest
import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotationEngine
import com.arifsdocviewer.app.engine.pdf.PdfFontFamily
import com.arifsdocviewer.app.engine.pdf.PdfShapeType
import com.arifsdocviewer.app.engine.pdf.PdfTextAlignment
import com.arifsdocviewer.app.engine.pdf.PdfToolsEngine
import com.arifsdocviewer.app.ui.components.ActionFeedbackHost
import com.arifsdocviewer.app.ui.components.DraggablePdfPagesGrid
import com.arifsdocviewer.app.ui.components.EraserVectorIcon
import com.arifsdocviewer.app.ui.components.FileAccessExpiredCard
import com.arifsdocviewer.app.ui.components.PdfDocumentSkeleton
import com.arifsdocviewer.app.ui.components.SignaturePadDialog
import com.arifsdocviewer.app.ui.components.SignatureVectorIcon
import com.arifsdocviewer.app.ui.components.UnsavedChangesDialog
import com.arifsdocviewer.app.ui.components.rememberActionFeedbackState
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import com.arifsdocviewer.app.ui.theme.expressivePressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class PdfViewerMode { READ, ANNOTATE, ORGANIZE }

private enum class AnnotationTool(val label: String, val icon: ImageVector) {
    PEN("Pen", Icons.Outlined.Edit),
    HIGHLIGHTER("Highlighter", Icons.Outlined.BorderColor),
    ERASER("Eraser", EraserVectorIcon),
    TEXT("Text box", Icons.Outlined.TextFields),
    SHAPES("Shapes", Icons.Outlined.CropSquare),
    IMAGE("Image stamp", Icons.Outlined.Image),
    SIGNATURE("Signature", SignatureVectorIcon),
}

private val AnnotationColors = listOf(
    0xFF0F172A.toInt(), // Slate Black
    0xFFD32F2F.toInt(), // Red
    0xFF1976D2.toInt(), // Blue
    0xFF2E7D32.toInt(), // Green
    0xFFFBC02D.toInt(), // Yellow
    0xFF7C3AED.toInt(), // Purple
)

private fun PdfViewLayout.icon(): ImageVector = when (this) {
    PdfViewLayout.SCROLL -> Icons.Outlined.ViewAgenda
    PdfViewLayout.SINGLE_PAGE -> Icons.Outlined.CropPortrait
    PdfViewLayout.THUMBNAILS -> Icons.Outlined.ViewCarousel
    PdfViewLayout.GRID -> Icons.Outlined.Apps
}

private fun PdfShapeType.icon(): ImageVector = when (this) {
    PdfShapeType.RECTANGLE -> Icons.Outlined.CropSquare
    PdfShapeType.ARROW -> Icons.Outlined.NorthEast
    PdfShapeType.REDACT_BOX -> Icons.Outlined.VisibilityOff
}

private fun PdfTextAlignment.toComposeTextAlign(): TextAlign = when (this) {
    PdfTextAlignment.LEFT -> TextAlign.Start
    PdfTextAlignment.CENTER -> TextAlign.Center
    PdfTextAlignment.RIGHT -> TextAlign.End
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    uri: Uri,
    fileName: String,
    settings: AppSettings,
    settingsRepository: AppSettingsRepository,
    initialPageIndex: Int = 0,
    onPageChanged: (Int) -> Unit = {},
    onDocumentSaved: (Uri) -> Unit = {},
    onReselectFile: () -> Unit = {},
    onRemoveFromRecents: () -> Unit = {},
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedback = rememberActionFeedbackState()
    val motionEnabled = LocalMotionEnabled.current

    var currentBytes by remember { mutableStateOf<ByteArray?>(null) }
    var tempFile by remember { mutableStateOf<File?>(null) }
    var renderedPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPermissionError by remember { mutableStateOf(false) }

    var mode by remember { mutableStateOf(PdfViewerMode.READ) }
    var viewLayout by remember(settings.pdfViewLayout) { mutableStateOf(settings.pdfViewLayout) }
    var lastReadingLayout by remember {
        mutableStateOf(
            if (settings.pdfViewLayout == PdfViewLayout.GRID) PdfViewLayout.SCROLL else settings.pdfViewLayout,
        )
    }
    var showLayoutMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    var pageOps by remember { mutableStateOf<List<PageOperation>>(emptyList()) }
    var annotations by remember { mutableStateOf<List<PdfAnnotation>>(emptyList()) }
    var undoHistory by remember { mutableStateOf<List<List<PdfAnnotation>>>(emptyList()) }
    var redoHistory by remember { mutableStateOf<List<List<PdfAnnotation>>>(emptyList()) }

    var activeTool by remember { mutableStateOf(AnnotationTool.PEN) }
    var activeShapeType by remember { mutableStateOf(PdfShapeType.RECTANGLE) }
    var activeColorArgb by remember { mutableIntStateOf(AnnotationColors[1]) }

    // Pro Annotation Studio stroke & opacity controls
    var penWidthNorm by remember { mutableFloatStateOf(0.0055f) }
    var penAlpha by remember { mutableFloatStateOf(1f) }
    var highlighterWidthNorm by remember { mutableFloatStateOf(0.028f) }
    var highlighterAlpha by remember { mutableFloatStateOf(0.35f) }
    var highlighterStraightLine by remember { mutableStateOf(true) }
    var shapeWidthNorm by remember { mutableFloatStateOf(0.0045f) }
    var shapeAlpha by remember { mutableFloatStateOf(1f) }

    // Interactive selection state for Text Box, Signature, and Image Stamp
    var selectedTextNoteId by remember { mutableStateOf<String?>(null) }
    var selectedSignatureId by remember { mutableStateOf<String?>(null) }
    var selectedImageStampId by remember { mutableStateOf<String?>(null) }

    // Default Text Box formatting state
    var defaultFontFamily by remember { mutableStateOf(PdfFontFamily.SANS) }
    var defaultFontSizePt by remember { mutableFloatStateOf(14f) }
    var defaultTextBold by remember { mutableStateOf(false) }
    var defaultTextItalic by remember { mutableStateOf(false) }
    var defaultTextHasBg by remember { mutableStateOf(true) }
    var defaultTextAlignment by remember { mutableStateOf(PdfTextAlignment.LEFT) }

    // Text box dialog state (creating new or editing existing)
    var pendingNewTextLocation by remember { mutableStateOf<Triple<Int, Float, Float>?>(null) }
    var editingTextNote by remember { mutableStateOf<PdfAnnotation.TextNote?>(null) }
    var textDialogInput by remember { mutableStateOf("") }

    // Signature dialog state
    var showSignatureDialog by remember { mutableStateOf(false) }
    val savedSignatureStrokes = remember(settings.savedSignatureJson) {
        PdfAnnotationEngine.decodeSignatureStrokes(settings.savedSignatureJson)
    }

    // In-document search state
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var matchingPages by remember { mutableStateOf<List<Int>>(emptyList()) }
    var matchCursor by remember { mutableIntStateOf(0) }

    var hasPageEdits by remember { mutableStateOf(false) }
    val hasUnsavedChanges by remember {
        derivedStateOf { hasPageEdits || annotations.isNotEmpty() }
    }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }

    // Natural focal-point zoom & pan state
    var zoomState by remember { mutableStateOf(ZoomState()) }

    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { pageOps.size.coerceAtLeast(1) })
    val thumbRowState = rememberLazyListState()

    val currentPageZeroBased by remember(viewLayout) {
        derivedStateOf {
            when (viewLayout) {
                PdfViewLayout.SINGLE_PAGE, PdfViewLayout.THUMBNAILS ->
                    pagerState.currentPage.coerceIn(0, (pageOps.size - 1).coerceAtLeast(0))
                else ->
                    listState.firstVisibleItemIndex.coerceIn(0, (pageOps.size - 1).coerceAtLeast(0))
            }
        }
    }

    // Pending page resume applied only AFTER isLoading == false (once Pager/LazyColumn is attached)
    var pendingResumePage by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }

    val latestOnPageChanged by rememberUpdatedState(onPageChanged)
    LaunchedEffect(currentPageZeroBased, isLoading, pageOps.size, pendingResumePage) {
        if (!isLoading && pageOps.isNotEmpty() && pendingResumePage == null) {
            latestOnPageChanged(currentPageZeroBased)
        }
    }

    LaunchedEffect(pendingResumePage, isLoading, pageOps.size, viewLayout) {
        val (target, showToast) = pendingResumePage ?: return@LaunchedEffect
        if (isLoading || pageOps.isEmpty() || viewLayout == PdfViewLayout.GRID) return@LaunchedEffect
        val clamped = target.coerceIn(0, pageOps.lastIndex)
        pendingResumePage = null
        when (viewLayout) {
            PdfViewLayout.SINGLE_PAGE, PdfViewLayout.THUMBNAILS -> pagerState.scrollToPage(clamped)
            PdfViewLayout.SCROLL -> listState.scrollToItem(clamped)
            PdfViewLayout.GRID -> Unit
        }
        if (showToast && clamped > 0) {
            feedback.showInfo("Resumed at page ${clamped + 1}")
        }
    }

    // Reset zoom when turning pages in single-page / thumbnails mode
    LaunchedEffect(pagerState.currentPage) {
        if (viewLayout == PdfViewLayout.SINGLE_PAGE || viewLayout == PdfViewLayout.THUMBNAILS) {
            zoomState = ZoomState()
            if (viewLayout == PdfViewLayout.THUMBNAILS && pageOps.isNotEmpty()) {
                thumbRowState.animateScrollToItem(pagerState.currentPage.coerceIn(0, pageOps.lastIndex))
            }
        }
    }

    fun clearAllSelections() {
        selectedTextNoteId = null
        selectedSignatureId = null
        selectedImageStampId = null
    }

    fun pruneSelections(list: List<PdfAnnotation>) {
        val ids = list.mapTo(HashSet()) { it.id }
        if (selectedTextNoteId != null && selectedTextNoteId !in ids) selectedTextNoteId = null
        if (selectedSignatureId != null && selectedSignatureId !in ids) selectedSignatureId = null
        if (selectedImageStampId != null && selectedImageStampId !in ids) selectedImageStampId = null
    }

    fun pushUndoSnapshot() {
        undoHistory = (undoHistory + listOf(annotations)).takeLast(40)
        redoHistory = emptyList()
    }

    fun commitAnnotations(newList: List<PdfAnnotation>) {
        if (newList == annotations) return
        pushUndoSnapshot()
        annotations = newList
        pruneSelections(newList)
    }

    fun performUndo() {
        val prev = undoHistory.lastOrNull() ?: return
        redoHistory = (redoHistory + listOf(annotations)).takeLast(40)
        undoHistory = undoHistory.dropLast(1)
        annotations = prev
        pruneSelections(prev)
    }

    fun performRedo() {
        val next = redoHistory.lastOrNull() ?: return
        undoHistory = (undoHistory + listOf(annotations)).takeLast(40)
        redoHistory = redoHistory.dropLast(1)
        annotations = next
        pruneSelections(next)
    }

    fun jumpToPage(pageIdx: Int) {
        val target = pageIdx.coerceIn(0, (pageOps.size - 1).coerceAtLeast(0))
        scope.launch {
            if (viewLayout == PdfViewLayout.SINGLE_PAGE || viewLayout == PdfViewLayout.THUMBNAILS) {
                pagerState.animateScrollToPage(target)
            } else {
                listState.animateScrollToItem(target)
            }
        }
    }

    fun switchViewLayout(newLayout: PdfViewLayout) {
        val pageBeforeSwitch = currentPageZeroBased
        viewLayout = newLayout
        if (newLayout != PdfViewLayout.GRID) {
            lastReadingLayout = newLayout
        }
        zoomState = ZoomState()
        scope.launch {
            settingsRepository.setPdfViewLayout(newLayout)
            if (pageOps.isNotEmpty()) {
                when (newLayout) {
                    PdfViewLayout.SINGLE_PAGE, PdfViewLayout.THUMBNAILS ->
                        pagerState.scrollToPage(pageBeforeSwitch.coerceIn(0, pageOps.lastIndex))
                    PdfViewLayout.SCROLL ->
                        listState.scrollToItem(pageBeforeSwitch.coerceIn(0, pageOps.lastIndex))
                    PdfViewLayout.GRID -> Unit
                }
            }
        }
    }

    val selectedTextNote = remember(annotations, selectedTextNoteId) {
        annotations.filterIsInstance<PdfAnnotation.TextNote>().firstOrNull { it.id == selectedTextNoteId }
    }
    val selectedSignature = remember(annotations, selectedSignatureId) {
        annotations.filterIsInstance<PdfAnnotation.SignatureStamp>().firstOrNull { it.id == selectedSignatureId }
    }

    // Effective font controls (reflect selected text box if any, else defaults)
    val activeFontFamily = selectedTextNote?.fontFamily ?: defaultFontFamily
    val activeFontSizePt = selectedTextNote?.fontSizePt ?: defaultFontSizePt
    val activeTextBold = selectedTextNote?.isBold ?: defaultTextBold
    val activeTextItalic = selectedTextNote?.isItalic ?: defaultTextItalic
    val activeTextHasBg = selectedTextNote?.hasBackground ?: defaultTextHasBg
    val activeTextAlignment = selectedTextNote?.textAlignment ?: defaultTextAlignment

    fun updateTextAnnotationCommitted(id: String, transform: (PdfAnnotation.TextNote) -> PdfAnnotation.TextNote) {
        commitAnnotations(
            annotations.map { ann ->
                if (ann is PdfAnnotation.TextNote && ann.id == id) transform(ann) else ann
            },
        )
    }

    fun updateTextAnnotationLive(id: String, transform: (PdfAnnotation.TextNote) -> PdfAnnotation.TextNote) {
        annotations = annotations.map { ann ->
            if (ann is PdfAnnotation.TextNote && ann.id == id) transform(ann) else ann
        }
    }

    fun updateSignatureLive(id: String, transform: (PdfAnnotation.SignatureStamp) -> PdfAnnotation.SignatureStamp) {
        annotations = annotations.map { ann ->
            if (ann is PdfAnnotation.SignatureStamp && ann.id == id) transform(ann) else ann
        }
    }

    fun updateSignatureCommitted(id: String, transform: (PdfAnnotation.SignatureStamp) -> PdfAnnotation.SignatureStamp) {
        commitAnnotations(
            annotations.map { ann ->
                if (ann is PdfAnnotation.SignatureStamp && ann.id == id) transform(ann) else ann
            },
        )
    }

    fun updateImageStampLive(id: String, transform: (PdfAnnotation.ImageStamp) -> PdfAnnotation.ImageStamp) {
        annotations = annotations.map { ann ->
            if (ann is PdfAnnotation.ImageStamp && ann.id == id) transform(ann) else ann
        }
    }

    fun deleteAnnotationCommitted(id: String) {
        commitAnnotations(annotations.filterNot { it.id == id })
    }

    fun eraseAnnotationLive(id: String) {
        val next = annotations.filterNot { it.id == id }
        if (next.size != annotations.size) {
            annotations = next
            pruneSelections(next)
        }
    }

    fun addAnnotation(ann: PdfAnnotation) {
        commitAnnotations(annotations + ann)
        when (ann) {
            is PdfAnnotation.TextNote -> {
                selectedTextNoteId = ann.id
                selectedSignatureId = null
                selectedImageStampId = null
            }
            is PdfAnnotation.SignatureStamp -> {
                selectedSignatureId = ann.id
                selectedTextNoteId = null
                selectedImageStampId = null
            }
            is PdfAnnotation.ImageStamp -> {
                selectedImageStampId = ann.id
                selectedTextNoteId = null
                selectedSignatureId = null
            }
            else -> Unit
        }
    }

    // Image / Photo Stamp picker
    val imageStampPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { imgUri ->
        if (imgUri != null) {
            scope.launch {
                val targetPage = currentPageZeroBased
                val pageOp = pageOps.getOrNull(targetPage)
                val pageBmp = pageOp?.let { renderedPages.getOrNull(it.originalIndex) }
                val swapDims = ((pageOp?.extraRotationDegrees ?: 0) % 180) != 0
                val rawW = (pageBmp?.width ?: 595).coerceAtLeast(1).toFloat()
                val rawH = (pageBmp?.height ?: 842).coerceAtLeast(1).toFloat()
                val pageW = if (swapDims) rawH else rawW
                val pageH = if (swapDims) rawW else rawH
                val stamp = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = SafFileHelper.readBytes(context, imgUri)
                        val scaled = SafFileHelper.decodeUprightBitmap(raw, maxDim = 1200)
                            ?: return@runCatching null
                        val bmpW = scaled.width.coerceAtLeast(1).toFloat()
                        val bmpH = scaled.height.coerceAtLeast(1).toFloat()
                        val outStream = ByteArrayOutputStream()
                        val format = if (scaled.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                        val quality = if (format == Bitmap.CompressFormat.PNG) 100 else 88
                        scaled.compress(format, quality, outStream)
                        val encodedBytes = outStream.toByteArray()
                        scaled.recycle()

                        val widthNorm = 0.36f
                        val heightNorm = (widthNorm * (bmpH / bmpW) * (pageW / pageH)).coerceIn(0.08f, 0.55f)
                        PdfAnnotation.ImageStamp(
                            pageIndex = targetPage,
                            xNorm = ((1f - widthNorm) / 2f).coerceIn(0.04f, 0.60f),
                            yNorm = ((1f - heightNorm) / 2f).coerceIn(0.04f, 0.75f),
                            widthNorm = widthNorm,
                            heightNorm = heightNorm,
                            imageBytes = encodedBytes,
                        )
                    }.getOrNull()
                }
                if (stamp != null) {
                    addAnnotation(stamp)
                    feedback.showSaved("Image added — drag to move or resize")
                } else {
                    feedback.showError("Could not read selected image")
                }
            }
        }
    }

    suspend fun loadPdfFromBytes(bytes: ByteArray, isInitialLoad: Boolean = false) {
        val pageBeforeReload = currentPageZeroBased
        isLoading = true
        errorMessage = null
        try {
            val file = SafFileHelper.copyToCacheFile(context, bytes, fileName)
            tempFile?.delete()
            tempFile = file
            val bitmaps = withContext(Dispatchers.Default) {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        List(renderer.pageCount) { idx ->
                            renderer.openPage(idx).use { page ->
                                val baseScale = 1.75f
                                val pageW = page.width.coerceAtLeast(1)
                                val pageH = page.height.coerceAtLeast(1)
                                val minScale = maxOf(200f / pageW, 200f / pageH, baseScale)
                                val maxScale = minOf(2048f / pageW, 2800f / pageH)
                                val effectiveScale = minOf(minScale, maxScale).coerceAtLeast(0.1f)
                                val w = (pageW * effectiveScale).roundToInt().coerceIn(1, 2048)
                                val h = (pageH * effectiveScale).roundToInt().coerceIn(1, 2800)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        }
                    }
                }
            }
            if (bitmaps.isEmpty()) {
                errorMessage = "This PDF has no pages."
                return
            }
            renderedPages = bitmaps
            currentBytes = bytes
            pageOps = bitmaps.indices.map { PageOperation(originalIndex = it) }
            annotations = emptyList()
            undoHistory = emptyList()
            redoHistory = emptyList()
            clearAllSelections()
            hasPageEdits = false
            zoomState = ZoomState()

            val targetPage = if (isInitialLoad) initialPageIndex else pageBeforeReload
            if (targetPage in 1 until bitmaps.size) {
                if (viewLayout == PdfViewLayout.GRID) {
                    viewLayout = lastReadingLayout
                }
                pendingResumePage = targetPage to isInitialLoad
            } else {
                pendingResumePage = null
            }
        } catch (e: Exception) {
            errorMessage = e.message ?: "Failed to render PDF."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(uri) {
        isPermissionError = false
        errorMessage = null
        try {
            val bytes = SafFileHelper.readBytes(context, uri)
            loadPdfFromBytes(bytes, isInitialLoad = true)
        } catch (e: Exception) {
            isPermissionError = SafFileHelper.isPermissionDeniedError(e)
            errorMessage = e.message ?: "Unable to read PDF."
            isLoading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tempFile?.delete()
        }
    }

    fun buildFinalPdfBytes(): ByteArray? {
        var bytes = currentBytes ?: return null
        if (hasPageEdits) {
            bytes = PdfToolsEngine.organizePages(bytes, pageOps)
        }
        if (annotations.isNotEmpty()) {
            bytes = PdfAnnotationEngine.burnAnnotationsIntoPdf(bytes, annotations)
        }
        return bytes
    }

    var isSaving by remember { mutableStateOf(false) }
    var pendingExitAfterSaveAs by remember { mutableStateOf(false) }

    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentType.PDF.mimeType),
    ) { destUri ->
        val shouldExitAfter = pendingExitAfterSaveAs
        pendingExitAfterSaveAs = false
        if (destUri != null && !isSaving) {
            SafFileHelper.takePersistablePermissions(context, destUri)
            scope.launch {
                isSaving = true
                try {
                    feedback.showLoading("Saving copy…")
                    val outBytes = try {
                        withContext(Dispatchers.Default) { buildFinalPdfBytes() }
                    } catch (e: Exception) {
                        feedback.showError(e.message ?: "Failed to prepare PDF for saving")
                        return@launch
                    } ?: run {
                        feedback.showError("Nothing to save")
                        return@launch
                    }
                    val ok = SafFileHelper.writeBytes(context, destUri, outBytes)
                    if (ok) {
                        PdfThumbnailCache.invalidate(destUri.toString())
                        onDocumentSaved(destUri)
                        if (!shouldExitAfter) {
                            loadPdfFromBytes(outBytes, isInitialLoad = false)
                        }
                        feedback.showSaved("Saved copy")
                        if (shouldExitAfter) {
                            delay(450L)
                            onNavigateBack()
                        }
                    } else {
                        feedback.showError("Could not write to selected location")
                    }
                } finally {
                    isSaving = false
                }
            }
        }
    }

    fun saveInPlace(exitAfter: Boolean = false) {
        if (isSaving) return
        scope.launch {
            isSaving = true
            try {
                feedback.showLoading("Saving PDF…")
                val outBytes = try {
                    withContext(Dispatchers.Default) { buildFinalPdfBytes() }
                } catch (e: Exception) {
                    feedback.showError(e.message ?: "Failed to prepare PDF for saving")
                    return@launch
                } ?: run {
                    feedback.showError("Nothing to save")
                    return@launch
                }
                val ok = SafFileHelper.writeBytes(context, uri, outBytes)
                if (ok) {
                    PdfThumbnailCache.invalidate(uri.toString())
                    if (!exitAfter) {
                        loadPdfFromBytes(outBytes, isInitialLoad = false)
                    }
                    feedback.showSaved("Saved changes")
                    if (exitAfter) {
                        delay(450L)
                        onNavigateBack()
                    }
                } else if (!settings.askWhereToSaveEveryTime && settings.defaultSaveFolderUri != null) {
                    val savedUri = SafFileHelper.saveToDefaultFolder(
                        context,
                        settings.defaultSaveFolderUri,
                        "edited_$fileName",
                        DocumentType.PDF.mimeType,
                        outBytes,
                    )
                    if (savedUri != null) {
                        PdfThumbnailCache.invalidate(savedUri.toString())
                        onDocumentSaved(savedUri)
                        if (!exitAfter) {
                            loadPdfFromBytes(outBytes, isInitialLoad = false)
                        }
                        feedback.showSaved("Saved to ${settings.defaultSaveFolderLabel}")
                        if (exitAfter) {
                            delay(450L)
                            onNavigateBack()
                        }
                    } else {
                        feedback.showInfo("Choose where to save copy")
                        pendingExitAfterSaveAs = exitAfter
                        saveAsLauncher.launch("edited_$fileName")
                    }
                } else {
                    feedback.showInfo("Read-only file — choose Save As")
                    pendingExitAfterSaveAs = exitAfter
                    saveAsLauncher.launch("edited_$fileName")
                }
            } finally {
                isSaving = false
            }
        }
    }

    BackHandler {
        if (mode != PdfViewerMode.READ) {
            mode = PdfViewerMode.READ
            clearAllSelections()
        } else if (viewLayout == PdfViewLayout.GRID) {
            switchViewLayout(lastReadingLayout)
        } else if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onNavigateBack()
        }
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

    if (showSignatureDialog) {
        SignaturePadDialog(
            initialStrokes = savedSignatureStrokes,
            onSaveSignature = { strokes ->
                showSignatureDialog = false
                scope.launch {
                    settingsRepository.setSavedSignature(PdfAnnotationEngine.encodeSignatureStrokes(strokes))
                    feedback.showSaved("Signature ready — tap a page to place")
                }
            },
            onDismiss = { showSignatureDialog = false },
        )
    }

    // Create / Edit Text Box Dialog
    val isTextDialogOpen = pendingNewTextLocation != null || editingTextNote != null
    if (isTextDialogOpen) {
        val editing = editingTextNote
        AlertDialog(
            onDismissRequest = {
                pendingNewTextLocation = null
                editingTextNote = null
            },
            title = { Text(if (editing != null) "Edit Text Box" else "Add Text Box") },
            text = {
                OutlinedTextField(
                    value = textDialogInput,
                    onValueChange = { textDialogInput = it },
                    placeholder = { Text("Type your text…") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = textDialogInput.isNotBlank(),
                    onClick = {
                        val cleaned = textDialogInput.trim()
                        if (editing != null) {
                            updateTextAnnotationCommitted(editing.id) { it.copy(text = cleaned) }
                            selectedTextNoteId = editing.id
                        } else {
                            pendingNewTextLocation?.let { (pageIdx, xNorm, yNorm) ->
                                val created = PdfAnnotation.TextNote(
                                    pageIndex = pageIdx,
                                    xNorm = xNorm.coerceIn(0.02f, 0.52f),
                                    yNorm = yNorm.coerceIn(0.02f, 0.86f),
                                    widthNorm = 0.46f,
                                    text = cleaned,
                                    colorArgb = activeColorArgb,
                                    fontSizePt = defaultFontSizePt,
                                    fontFamily = defaultFontFamily,
                                    isBold = defaultTextBold,
                                    isItalic = defaultTextItalic,
                                    hasBackground = defaultTextHasBg,
                                    textAlignment = defaultTextAlignment,
                                )
                                addAnnotation(created)
                            }
                        }
                        textDialogInput = ""
                        pendingNewTextLocation = null
                        editingTextNote = null
                    },
                ) { Text(if (editing != null) "Update" else "Place") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingNewTextLocation = null
                    editingTextNote = null
                }) { Text("Cancel") }
            },
        )
    }

    Scaffold(
        snackbarHost = { ActionFeedbackHost(feedback) },
        topBar = {
            if (chromeVisible || mode != PdfViewerMode.READ || searchVisible) {
                TopAppBar(
                    title = {
                        Text(
                            text = when (mode) {
                                PdfViewerMode.ORGANIZE -> "Organize Pages"
                                PdfViewerMode.ANNOTATE -> "Annotate PDF"
                                PdfViewerMode.READ -> fileName
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (mode != PdfViewerMode.READ) {
                                mode = PdfViewerMode.READ
                                clearAllSelections()
                            } else if (hasUnsavedChanges) {
                                showUnsavedDialog = true
                            } else {
                                onNavigateBack()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (mode == PdfViewerMode.READ) {
                            // View Layout switcher (Scroll, 1 Page, Thumbnails, Grid)
                            Box {
                                IconButton(onClick = { showLayoutMenu = true }) {
                                    Icon(
                                        imageVector = viewLayout.icon(),
                                        contentDescription = "Page view options",
                                    )
                                }
                                DropdownMenu(
                                    expanded = showLayoutMenu,
                                    onDismissRequest = { showLayoutMenu = false },
                                ) {
                                    PdfViewLayout.entries.forEach { layout ->
                                        val isCurrent = viewLayout == layout
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = layout.label,
                                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = layout.icon(),
                                                    contentDescription = null,
                                                    tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            },
                                            trailingIcon = if (isCurrent) {
                                                {
                                                    Icon(
                                                        Icons.Outlined.Check,
                                                        contentDescription = "Selected",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            } else null,
                                            onClick = {
                                                showLayoutMenu = false
                                                switchViewLayout(layout)
                                            },
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = {
                                searchVisible = !searchVisible
                                if (!searchVisible) {
                                    searchQuery = ""
                                    matchingPages = emptyList()
                                }
                            }) {
                                Icon(
                                    if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                                    contentDescription = "Search in PDF",
                                )
                            }
                        }

                        if (mode != PdfViewerMode.ORGANIZE) {
                            IconButton(onClick = {
                                if (mode == PdfViewerMode.ANNOTATE) {
                                    mode = PdfViewerMode.READ
                                    clearAllSelections()
                                } else {
                                    if (viewLayout == PdfViewLayout.GRID) {
                                        switchViewLayout(lastReadingLayout)
                                    }
                                    mode = PdfViewerMode.ANNOTATE
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Outlined.Draw,
                                    contentDescription = "Annotate PDF",
                                    tint = if (mode == PdfViewerMode.ANNOTATE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        if (mode != PdfViewerMode.READ || hasUnsavedChanges) {
                            IconButton(onClick = { saveInPlace() }) {
                                Icon(
                                    imageVector = Icons.Outlined.Save,
                                    contentDescription = "Save",
                                    tint = if (hasUnsavedChanges) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        // Combined overflow menu: Organize Pages, Save, Save As, Share
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(if (mode == PdfViewerMode.ORGANIZE) "Done Organizing" else "Organize Pages")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.GridView,
                                            contentDescription = null,
                                            tint = if (mode == PdfViewerMode.ORGANIZE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        mode = if (mode == PdfViewerMode.ORGANIZE) PdfViewerMode.READ else PdfViewerMode.ORGANIZE
                                        clearAllSelections()
                                    },
                                )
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
                                    text = { Text("Share") },
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        scope.launch {
                                            val bytes = try {
                                                withContext(Dispatchers.Default) { buildFinalPdfBytes() }
                                            } catch (e: Exception) {
                                                feedback.showError(e.message ?: "Failed to prepare PDF for sharing")
                                                return@launch
                                            } ?: return@launch
                                            SafFileHelper.shareFile(context, bytes, fileName, DocumentType.PDF.mimeType)
                                        }
                                    },
                                )
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = mode == PdfViewerMode.ANNOTATE,
                enter = if (motionEnabled) expandVertically() + fadeIn() else fadeIn(ExpressiveMotion.floatSpring(false)),
                exit = if (motionEnabled) shrinkVertically() + fadeOut() else fadeOut(ExpressiveMotion.floatSpring(false)),
            ) {
                Surface(tonalElevation = 3.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Single contextual strip above the 7-icon bar
                        val contextPanel = when {
                            selectedTextNote != null -> AnnotationTool.TEXT
                            selectedImageStampId != null -> AnnotationTool.IMAGE
                            selectedSignatureId != null -> AnnotationTool.SIGNATURE
                            else -> activeTool
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            when (contextPanel) {
                                AnnotationTool.PEN -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 2.dp),
                                    ) {
                                        // Live stroke preview dot
                                        val dotSizeDp = (4f + ((penWidthNorm - 0.002f) / 0.016f) * 14f).dp
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(22.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(dotSizeDp)
                                                    .clip(CircleShape)
                                                    .background(ComposeColor(activeColorArgb).copy(alpha = penAlpha)),
                                            )
                                        }
                                        Text("Size", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Slider(
                                            value = penWidthNorm,
                                            onValueChange = { penWidthNorm = it },
                                            valueRange = 0.002f..0.018f,
                                            modifier = Modifier.weight(1f).height(28.dp),
                                        )
                                        Text(
                                            "${(penAlpha * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Slider(
                                            value = penAlpha,
                                            onValueChange = { penAlpha = it },
                                            valueRange = 0.25f..1f,
                                            modifier = Modifier.weight(0.9f).height(28.dp),
                                        )
                                    }
                                }

                                AnnotationTool.HIGHLIGHTER -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 2.dp),
                                    ) {
                                        FilterChip(
                                            selected = highlighterStraightLine,
                                            onClick = { highlighterStraightLine = !highlighterStraightLine },
                                            label = { Text("Straight", style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.height(30.dp),
                                        )
                                        Slider(
                                            value = highlighterWidthNorm,
                                            onValueChange = { highlighterWidthNorm = it },
                                            valueRange = 0.014f..0.055f,
                                            modifier = Modifier.weight(1f).height(28.dp),
                                        )
                                        Text(
                                            "${(highlighterAlpha * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Slider(
                                            value = highlighterAlpha,
                                            onValueChange = { highlighterAlpha = it },
                                            valueRange = 0.15f..0.65f,
                                            modifier = Modifier.weight(0.85f).height(28.dp),
                                        )
                                    }
                                }

                                AnnotationTool.ERASER -> {
                                    val pageMarkCount = annotations.count { it.pageIndex == currentPageZeroBased }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = "Swipe across marks to erase",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedButton(
                                            enabled = pageMarkCount > 0,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp),
                                            onClick = {
                                                val removed = pageMarkCount
                                                commitAnnotations(annotations.filterNot { it.pageIndex == currentPageZeroBased })
                                                feedback.showDeleted("Cleared $removed mark${if (removed == 1) "" else "s"} on page ${currentPageZeroBased + 1}")
                                            },
                                        ) {
                                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Clear Page", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }

                                AnnotationTool.TEXT -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        // Cycle Font Family (Sans / Serif / Mono)
                                        TextButton(
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            onClick = {
                                                val entries = PdfFontFamily.entries
                                                val next = entries[(entries.indexOf(activeFontFamily) + 1) % entries.size]
                                                defaultFontFamily = next
                                                selectedTextNoteId?.let { id ->
                                                    updateTextAnnotationCommitted(id) { it.copy(fontFamily = next) }
                                                }
                                            },
                                        ) {
                                            Text(
                                                text = activeFontFamily.label,
                                                fontFamily = activeFontFamily.toComposeFontFamily(),
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }

                                        // Font Size Stepper (- / 14 / +)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                modifier = Modifier.size(30.dp),
                                                onClick = {
                                                    val next = (activeFontSizePt - 2f).coerceIn(10f, 36f)
                                                    defaultFontSizePt = next
                                                    selectedTextNoteId?.let { id ->
                                                        updateTextAnnotationCommitted(id) { it.copy(fontSizePt = next) }
                                                    }
                                                },
                                            ) {
                                                Icon(Icons.Outlined.Remove, contentDescription = "Decrease font size", modifier = Modifier.size(15.dp))
                                            }
                                            Text(
                                                text = "${activeFontSizePt.roundToInt()}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            IconButton(
                                                modifier = Modifier.size(30.dp),
                                                onClick = {
                                                    val next = (activeFontSizePt + 2f).coerceIn(10f, 36f)
                                                    defaultFontSizePt = next
                                                    selectedTextNoteId?.let { id ->
                                                        updateTextAnnotationCommitted(id) { it.copy(fontSizePt = next) }
                                                    }
                                                },
                                            ) {
                                                Icon(Icons.Outlined.Add, contentDescription = "Increase font size", modifier = Modifier.size(15.dp))
                                            }
                                        }

                                        // Bold, Italic, Alignment cycle, Background toggle
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                modifier = Modifier.size(32.dp),
                                                onClick = {
                                                    val next = !activeTextBold
                                                    defaultTextBold = next
                                                    selectedTextNoteId?.let { id ->
                                                        updateTextAnnotationCommitted(id) { it.copy(isBold = next) }
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    Icons.Outlined.FormatBold,
                                                    contentDescription = "Bold",
                                                    tint = if (activeTextBold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            IconButton(
                                                modifier = Modifier.size(32.dp),
                                                onClick = {
                                                    val next = !activeTextItalic
                                                    defaultTextItalic = next
                                                    selectedTextNoteId?.let { id ->
                                                        updateTextAnnotationCommitted(id) { it.copy(isItalic = next) }
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    Icons.Outlined.FormatItalic,
                                                    contentDescription = "Italic",
                                                    tint = if (activeTextItalic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            IconButton(
                                                modifier = Modifier.size(32.dp),
                                                onClick = {
                                                    val entries = PdfTextAlignment.entries
                                                    val next = entries[(entries.indexOf(activeTextAlignment) + 1) % entries.size]
                                                    defaultTextAlignment = next
                                                    selectedTextNoteId?.let { id ->
                                                        updateTextAnnotationCommitted(id) { it.copy(textAlignment = next) }
                                                    }
                                                },
                                            ) {
                                                val alignIcon = when (activeTextAlignment) {
                                                    PdfTextAlignment.LEFT -> Icons.AutoMirrored.Outlined.FormatAlignLeft
                                                    PdfTextAlignment.CENTER -> Icons.Outlined.FormatAlignCenter
                                                    PdfTextAlignment.RIGHT -> Icons.AutoMirrored.Outlined.FormatAlignRight
                                                }
                                                Icon(
                                                    imageVector = alignIcon,
                                                    contentDescription = "Text alignment: ${activeTextAlignment.label}",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            IconButton(
                                                modifier = Modifier.size(32.dp),
                                                onClick = {
                                                    val next = !activeTextHasBg
                                                    defaultTextHasBg = next
                                                    selectedTextNoteId?.let { id ->
                                                        updateTextAnnotationCommitted(id) { it.copy(hasBackground = next) }
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = if (activeTextHasBg) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                                    contentDescription = "Toggle text box background",
                                                    tint = if (activeTextHasBg) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                AnnotationTool.SHAPES -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            listOf(
                                                PdfShapeType.RECTANGLE to "Box",
                                                PdfShapeType.ARROW to "Arrow",
                                                PdfShapeType.REDACT_BOX to "Redact",
                                            ).forEach { (type, label) ->
                                                FilterChip(
                                                    selected = activeShapeType == type,
                                                    onClick = { activeShapeType = type },
                                                    leadingIcon = {
                                                        Icon(type.icon(), contentDescription = null, modifier = Modifier.size(15.dp))
                                                    },
                                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                                    modifier = Modifier.weight(1f).height(30.dp),
                                                )
                                            }
                                        }
                                        if (activeShapeType != PdfShapeType.REDACT_BOX) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text("Size", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Slider(
                                                    value = shapeWidthNorm,
                                                    onValueChange = { shapeWidthNorm = it },
                                                    valueRange = 0.002f..0.014f,
                                                    modifier = Modifier.weight(1f).height(26.dp),
                                                )
                                                Text(
                                                    "${(shapeAlpha * 100).roundToInt()}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Slider(
                                                    value = shapeAlpha,
                                                    onValueChange = { shapeAlpha = it },
                                                    valueRange = 0.25f..1f,
                                                    modifier = Modifier.weight(0.9f).height(26.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                AnnotationTool.IMAGE -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = "Drag to move • corner to resize",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedButton(
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp),
                                            onClick = { imageStampPicker.launch(arrayOf("image/*")) },
                                        ) {
                                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Pick Image", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }

                                AnnotationTool.SIGNATURE -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = if (selectedSignature != null) "Drag to move • corner to resize" else "Tap page to place signature",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedButton(
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.height(32.dp),
                                            onClick = { showSignatureDialog = true },
                                        ) {
                                            Text(
                                                if (savedSignatureStrokes.isEmpty()) "Create Signature" else "Edit Signature",
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Single-row 7-icon annotation tool selector
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                            ) {
                                AnnotationTool.entries.forEach { tool ->
                                    val selected = activeTool == tool
                                    val interactionSource = remember { MutableInteractionSource() }
                                    val bgColor by animateColorAsState(
                                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else ComposeColor.Transparent,
                                        label = "annToolBg",
                                    )
                                    val tint by animateColorAsState(
                                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        label = "annToolTint",
                                    )
                                    val corner by animateDpAsState(
                                        targetValue = if (selected) 14.dp else 9.dp,
                                        animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
                                        label = "annToolCorner",
                                    )
                                    val scale by animateFloatAsState(
                                        targetValue = if (selected) 1.12f else 1f,
                                        animationSpec = ExpressiveMotion.floatSpring(motionEnabled, bouncy = true),
                                        label = "annToolScale",
                                    )
                                    val displayIcon = if (tool == AnnotationTool.SHAPES) activeShapeType.icon() else tool.icon
                                    Surface(
                                        shape = RoundedCornerShape(corner),
                                        color = bgColor,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .expressivePressScale(interactionSource, pressedScale = 0.90f)
                                            .clip(RoundedCornerShape(corner))
                                            .clickable(
                                                interactionSource = interactionSource,
                                                indication = null,
                                            ) {
                                                activeTool = tool
                                                if (tool != AnnotationTool.TEXT) selectedTextNoteId = null
                                                if (tool != AnnotationTool.SIGNATURE) selectedSignatureId = null
                                                if (tool != AnnotationTool.IMAGE) selectedImageStampId = null
                                                if (tool == AnnotationTool.HIGHLIGHTER) {
                                                    activeColorArgb = AnnotationColors[4] // Yellow
                                                }
                                                if (tool == AnnotationTool.IMAGE) {
                                                    imageStampPicker.launch(arrayOf("image/*"))
                                                }
                                                if (tool == AnnotationTool.SIGNATURE && savedSignatureStrokes.isEmpty()) {
                                                    showSignatureDialog = true
                                                }
                                            },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = displayIcon,
                                                contentDescription = tool.label,
                                                tint = tint,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .graphicsLayer {
                                                        scaleX = scale
                                                        scaleY = scale
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Color dots (6 colors) + Snapshot Undo / Redo row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val effectiveSelectedColor = selectedTextNote?.colorArgb
                                ?: selectedSignature?.colorArgb
                                ?: activeColorArgb
                            AnnotationColors.forEach { argb ->
                                val selected = effectiveSelectedColor == argb
                                val dotScale by animateFloatAsState(
                                    targetValue = if (selected) 1.18f else 1f,
                                    animationSpec = ExpressiveMotion.floatSpring(motionEnabled, bouncy = true),
                                    label = "colorDotScale",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(25.dp)
                                        .graphicsLayer {
                                            scaleX = dotScale
                                            scaleY = dotScale
                                        }
                                        .clip(CircleShape)
                                        .background(ComposeColor(argb))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape,
                                        )
                                        .clickable {
                                            activeColorArgb = argb
                                            selectedTextNoteId?.let { id ->
                                                updateTextAnnotationCommitted(id) { it.copy(colorArgb = argb) }
                                            }
                                            selectedSignatureId?.let { id ->
                                                updateSignatureCommitted(id) { it.copy(colorArgb = argb) }
                                            }
                                        },
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                enabled = undoHistory.isNotEmpty(),
                                onClick = ::performUndo,
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                            }
                            IconButton(
                                enabled = redoHistory.isNotEmpty(),
                                onClick = ::performRedo,
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                            }
                        }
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
            LaunchedEffect(searchQuery, currentBytes, hasPageEdits, pageOps) {
                val q = searchQuery
                val bytes = currentBytes
                if (q.isBlank() || bytes == null) {
                    matchingPages = emptyList()
                    matchCursor = 0
                    return@LaunchedEffect
                }
                delay(250L)
                val found = runCatching {
                    withContext(Dispatchers.Default) {
                        val searchableBytes = if (hasPageEdits) buildFinalPdfBytes() ?: bytes else bytes
                        PdfToolsEngine.searchTextInPdf(searchableBytes, q)
                    }
                }.getOrDefault(emptyList())
                matchingPages = found
                matchCursor = 0
                if (found.isNotEmpty()) {
                    if (viewLayout == PdfViewLayout.GRID) {
                        viewLayout = lastReadingLayout
                        pendingResumePage = found[0] to false
                    } else {
                        jumpToPage(found[0])
                    }
                }
            }

            // In-document PDF Search Bar
            AnimatedVisibility(
                visible = searchVisible && mode == PdfViewerMode.READ,
                enter = if (motionEnabled) expandVertically() + fadeIn() else fadeIn(ExpressiveMotion.floatSpring(false)),
                exit = if (motionEnabled) shrinkVertically() + fadeOut() else fadeOut(ExpressiveMotion.floatSpring(false)),
            ) {
                Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search text in PDF…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        if (matchingPages.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${matchCursor + 1}/${matchingPages.size}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            IconButton(onClick = {
                                matchCursor = (matchCursor - 1).mod(matchingPages.size)
                                jumpToPage(matchingPages[matchCursor])
                            }) {
                                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous match")
                            }
                            IconButton(onClick = {
                                matchCursor = (matchCursor + 1) % matchingPages.size
                                jumpToPage(matchingPages[matchCursor])
                            }) {
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next match")
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    isLoading -> PdfDocumentSkeleton(modifier = Modifier.fillMaxSize())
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
                    else -> {
                        val contentStage = when {
                            mode == PdfViewerMode.ORGANIZE -> 0
                            mode == PdfViewerMode.READ && viewLayout == PdfViewLayout.GRID -> 1
                            else -> 2
                        }
                        AnimatedContent(
                            targetState = contentStage,
                            transitionSpec = {
                                if (motionEnabled) {
                                    (fadeIn(ExpressiveMotion.floatSpring(true)) +
                                        scaleIn(ExpressiveMotion.floatSpring(true), initialScale = 0.94f)) togetherWith
                                        (fadeOut(ExpressiveMotion.floatSpring(true)) +
                                            scaleOut(ExpressiveMotion.floatSpring(true), targetScale = 0.96f))
                                } else {
                                    fadeIn(ExpressiveMotion.floatSpring(false)) togetherWith
                                        fadeOut(ExpressiveMotion.floatSpring(false))
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "pdfModeTransition",
                        ) { stage ->
                            when (stage) {
                                0 -> {
                                    DraggablePdfPagesGrid(
                                        pageOps = pageOps,
                                        thumbnails = renderedPages,
                                        onUpdateOps = { updated ->
                                            val previousOps = pageOps
                                            if (annotations.isNotEmpty()) {
                                                annotations = PdfAnnotationEngine.remapAnnotationsForPageOps(
                                                    oldOps = previousOps,
                                                    newOps = updated,
                                                    annotations = annotations,
                                                )
                                            }
                                            if (undoHistory.isNotEmpty()) {
                                                undoHistory = undoHistory.map { snapshot ->
                                                    PdfAnnotationEngine.remapAnnotationsForPageOps(
                                                        oldOps = previousOps,
                                                        newOps = updated,
                                                        annotations = snapshot,
                                                    )
                                                }
                                            }
                                            if (redoHistory.isNotEmpty()) {
                                                redoHistory = redoHistory.map { snapshot ->
                                                    PdfAnnotationEngine.remapAnnotationsForPageOps(
                                                        oldOps = previousOps,
                                                        newOps = updated,
                                                        annotations = snapshot,
                                                    )
                                                }
                                            }
                                            pageOps = updated
                                            hasPageEdits = true
                                        },
                                        onActionMessage = { msg ->
                                            if (msg.startsWith("Removed")) {
                                                feedback.showDeleted(msg)
                                            } else {
                                                feedback.showInfo(msg)
                                            }
                                        },
                                    )
                                }
                                1 -> {
                                    // Quick-jump Page Grid overview
                                    LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 116.dp),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(pageOps) { idx, op ->
                                val bmp = renderedPages.getOrNull(op.originalIndex)
                                val isCurrent = idx == currentPageZeroBased
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier
                                        .border(
                                            width = if (isCurrent) 2.dp else 0.5.dp,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val targetLayout = lastReadingLayout
                                            viewLayout = targetLayout
                                            pendingResumePage = idx to false
                                            scope.launch {
                                                settingsRepository.setPdfViewLayout(targetLayout)
                                            }
                                        },
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(6.dp),
                                    ) {
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Page ${idx + 1}",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(0.75f)
                                                    .rotate(op.extraRotationDegrees.toFloat()),
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val isAnnotating = mode == PdfViewerMode.ANNOTATE
                        val useSinglePager = viewLayout == PdfViewLayout.SINGLE_PAGE || viewLayout == PdfViewLayout.THUMBNAILS

                        Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Focal-point zoomable viewport (supports 2-finger zoom/pan even while annotating!)
                            ZoomablePdfViewport(
                                zoomState = zoomState,
                                onZoomChange = { zoomState = it },
                                isAnnotating = isAnnotating,
                                onSingleTap = { if (!isAnnotating) chromeVisible = !chromeVisible },
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                            ) {
                                if (useSinglePager && pageOps.isNotEmpty()) {
                                    HorizontalPager(
                                        state = pagerState,
                                        userScrollEnabled = !isAnnotating && !zoomState.isZoomed,
                                        contentPadding = PaddingValues(12.dp),
                                        pageSpacing = 12.dp,
                                        modifier = Modifier.fillMaxSize(),
                                    ) { displayIdx ->
                                        val op = pageOps.getOrNull(displayIdx) ?: return@HorizontalPager
                                        val bmp = renderedPages.getOrNull(op.originalIndex) ?: return@HorizontalPager
                                        val pageAnns = annotations.filter { it.pageIndex == displayIdx }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize(),
                                        ) {
                                            PdfPageWithAnnotations(
                                                bitmap = bmp,
                                                rotationDegrees = op.extraRotationDegrees.toFloat(),
                                                pageIndex = displayIdx,
                                                pageAnnotations = pageAnns,
                                                isAnnotating = isAnnotating,
                                                activeTool = activeTool,
                                                activeShapeType = activeShapeType,
                                                activeColorArgb = activeColorArgb,
                                                penWidthNorm = penWidthNorm,
                                                penAlpha = penAlpha,
                                                highlighterWidthNorm = highlighterWidthNorm,
                                                highlighterAlpha = highlighterAlpha,
                                                highlighterStraightLine = highlighterStraightLine,
                                                shapeWidthNorm = shapeWidthNorm,
                                                shapeAlpha = shapeAlpha,
                                                selectedTextNoteId = selectedTextNoteId,
                                                selectedSignatureId = selectedSignatureId,
                                                selectedImageStampId = selectedImageStampId,
                                                savedSignatureStrokes = savedSignatureStrokes,
                                                isSearchMatch = displayIdx in matchingPages,
                                                onAddAnnotation = ::addAnnotation,
                                                onBeginMutationBatch = ::pushUndoSnapshot,
                                                onEraseAnnotationLive = ::eraseAnnotationLive,
                                                onClearSelections = ::clearAllSelections,
                                                onSelectTextNote = { id ->
                                                    selectedTextNoteId = id
                                                    if (id != null) {
                                                        selectedSignatureId = null
                                                        selectedImageStampId = null
                                                        activeTool = AnnotationTool.TEXT
                                                    }
                                                },
                                                onSelectSignature = { id ->
                                                    selectedSignatureId = id
                                                    if (id != null) {
                                                        selectedTextNoteId = null
                                                        selectedImageStampId = null
                                                        activeTool = AnnotationTool.SIGNATURE
                                                    }
                                                },
                                                onSelectImageStamp = { id ->
                                                    selectedImageStampId = id
                                                    if (id != null) {
                                                        selectedTextNoteId = null
                                                        selectedSignatureId = null
                                                        activeTool = AnnotationTool.IMAGE
                                                    }
                                                },
                                                onEditTextNote = { note ->
                                                    editingTextNote = note
                                                    textDialogInput = note.text
                                                },
                                                onUpdateTextNoteLive = ::updateTextAnnotationLive,
                                                onUpdateSignatureLive = ::updateSignatureLive,
                                                onUpdateImageStampLive = ::updateImageStampLive,
                                                onDeleteAnnotation = ::deleteAnnotationCommitted,
                                                onRequestNewTextBox = { x, y ->
                                                    textDialogInput = ""
                                                    pendingNewTextLocation = Triple(displayIdx, x, y)
                                                },
                                                onRequestSignatureSetup = { showSignatureDialog = true },
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        state = listState,
                                        userScrollEnabled = !isAnnotating && !zoomState.isZoomed,
                                        contentPadding = PaddingValues(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        itemsIndexed(pageOps) { displayIdx, op ->
                                            val bmp = renderedPages.getOrNull(op.originalIndex) ?: return@itemsIndexed
                                            val pageAnns = annotations.filter { it.pageIndex == displayIdx }
                                            PdfPageWithAnnotations(
                                                bitmap = bmp,
                                                rotationDegrees = op.extraRotationDegrees.toFloat(),
                                                pageIndex = displayIdx,
                                                pageAnnotations = pageAnns,
                                                isAnnotating = isAnnotating,
                                                activeTool = activeTool,
                                                activeShapeType = activeShapeType,
                                                activeColorArgb = activeColorArgb,
                                                penWidthNorm = penWidthNorm,
                                                penAlpha = penAlpha,
                                                highlighterWidthNorm = highlighterWidthNorm,
                                                highlighterAlpha = highlighterAlpha,
                                                highlighterStraightLine = highlighterStraightLine,
                                                shapeWidthNorm = shapeWidthNorm,
                                                shapeAlpha = shapeAlpha,
                                                selectedTextNoteId = selectedTextNoteId,
                                                selectedSignatureId = selectedSignatureId,
                                                selectedImageStampId = selectedImageStampId,
                                                savedSignatureStrokes = savedSignatureStrokes,
                                                isSearchMatch = displayIdx in matchingPages,
                                                onAddAnnotation = ::addAnnotation,
                                                onBeginMutationBatch = ::pushUndoSnapshot,
                                                onEraseAnnotationLive = ::eraseAnnotationLive,
                                                onClearSelections = ::clearAllSelections,
                                                onSelectTextNote = { id ->
                                                    selectedTextNoteId = id
                                                    if (id != null) {
                                                        selectedSignatureId = null
                                                        selectedImageStampId = null
                                                        activeTool = AnnotationTool.TEXT
                                                    }
                                                },
                                                onSelectSignature = { id ->
                                                    selectedSignatureId = id
                                                    if (id != null) {
                                                        selectedTextNoteId = null
                                                        selectedImageStampId = null
                                                        activeTool = AnnotationTool.SIGNATURE
                                                    }
                                                },
                                                onSelectImageStamp = { id ->
                                                    selectedImageStampId = id
                                                    if (id != null) {
                                                        selectedTextNoteId = null
                                                        selectedSignatureId = null
                                                        activeTool = AnnotationTool.IMAGE
                                                    }
                                                },
                                                onEditTextNote = { note ->
                                                    editingTextNote = note
                                                    textDialogInput = note.text
                                                },
                                                onUpdateTextNoteLive = ::updateTextAnnotationLive,
                                                onUpdateSignatureLive = ::updateSignatureLive,
                                                onUpdateImageStampLive = ::updateImageStampLive,
                                                onDeleteAnnotation = ::deleteAnnotationCommitted,
                                                onRequestNewTextBox = { x, y ->
                                                    textDialogInput = ""
                                                    pendingNewTextLocation = Triple(displayIdx, x, y)
                                                },
                                                onRequestSignatureSetup = { showSignatureDialog = true },
                                            )
                                        }
                                    }
                                }
                            }

                            // Interactive bottom thumbnail filmstrip in THUMBNAILS view layout
                            AnimatedVisibility(
                                visible = !isAnnotating && viewLayout == PdfViewLayout.THUMBNAILS && pageOps.isNotEmpty(),
                                enter = if (motionEnabled) expandVertically() + fadeIn() else fadeIn(ExpressiveMotion.floatSpring(false)),
                                exit = if (motionEnabled) shrinkVertically() + fadeOut() else fadeOut(ExpressiveMotion.floatSpring(false)),
                            ) {
                                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                                    LazyRow(
                                        state = thumbRowState,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        itemsIndexed(pageOps) { idx, op ->
                                            val bmp = renderedPages.getOrNull(op.originalIndex) ?: return@itemsIndexed
                                            val isSelected = idx == currentPageZeroBased
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .width(54.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { jumpToPage(idx) }
                                                    .padding(2.dp),
                                            ) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = "Page ${idx + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(0.75f)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .border(
                                                            width = if (isSelected) 2.dp else 0.75.dp,
                                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                            shape = RoundedCornerShape(6.dp),
                                                        )
                                                        .rotate(op.extraRotationDegrees.toFloat()),
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = "${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Floating zoom reset pill when zoomed in (available in both Read & Annotate modes!)
                        if (zoomState.isZoomed) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shadowElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { zoomState = ZoomState() },
                            ) {
                                Text(
                                    text = "${String.format(java.util.Locale.US, "%.1f", zoomState.scale)}×  Reset",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }

                        // Page indicator / Annotate page switcher pill
                        if (isAnnotating && pageOps.size > 1) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                tonalElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        enabled = currentPageZeroBased > 0,
                                        onClick = { jumpToPage(currentPageZeroBased - 1) },
                                    ) {
                                        Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Previous page")
                                    }
                                    Text("${currentPageZeroBased + 1} / ${pageOps.size}", style = MaterialTheme.typography.labelMedium)
                                    IconButton(
                                        enabled = currentPageZeroBased < pageOps.lastIndex,
                                        onClick = { jumpToPage(currentPageZeroBased + 1) },
                                    ) {
                                        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Next page")
                                    }
                                }
                            }
                        } else if (chromeVisible && pageOps.isNotEmpty() && viewLayout != PdfViewLayout.THUMBNAILS) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                tonalElevation = 4.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 16.dp),
                            ) {
                                Text(
                                    text = "${currentPageZeroBased + 1} / ${pageOps.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                        }
                        } // end stage Box
                    }
                } // end when (stage)
                        } // end AnimatedContent
                    } // end outer else
                }
            }
        }
    }
}

/**
 * Focal-point pinch-to-zoom & pan viewport.
 * - Read mode (`isAnnotating = false`): 2+ finger pinch/pan, 1-finger pan when zoomed, double-tap zoom, single-tap chrome toggle.
 * - Annotate mode (`isAnnotating = true`): 2+ finger pinch/pan ONLY on Initial pass so 1-finger strokes & drags are never disrupted,
 *   while adding a 2nd finger immediately intercepts and zooms cleanly without stray dots.
 */
@Composable
private fun ZoomablePdfViewport(
    zoomState: ZoomState,
    onZoomChange: (ZoomState) -> Unit,
    isAnnotating: Boolean,
    onSingleTap: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val latestZoom by rememberUpdatedState(zoomState)
    val latestOnZoomChange by rememberUpdatedState(onZoomChange)
    val latestOnSingleTap by rememberUpdatedState(onSingleTap)

    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            // 1. Tap / Double-Tap (Read mode only; dedicated slot keyed on isAnnotating)
            .pointerInput(isAnnotating) {
                if (isAnnotating) return@pointerInput
                detectTapGestures(
                    onTap = { latestOnSingleTap() },
                    onDoubleTap = { tapOffset ->
                        if (viewportSize.width > 0 && viewportSize.height > 0) {
                            latestOnZoomChange(
                                ZoomPanMath.applyDoubleTapZoom(
                                    current = latestZoom,
                                    tapX = tapOffset.x,
                                    tapY = tapOffset.y,
                                    viewportWidth = viewportSize.width.toFloat(),
                                    viewportHeight = viewportSize.height.toFloat(),
                                ),
                            )
                        }
                    },
                )
            }
            // 2. Pinch-to-Zoom & Pan (dedicated slot active in BOTH Read and Annotate modes)
            .pointerInput(isAnnotating) {
                val pass = PointerEventPass.Initial
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = pass)
                    var workingZoom = latestZoom
                    var wasMultiTouch = false
                    if (currentEvent.changes.count { it.pressed } >= 2) {
                        wasMultiTouch = true
                        currentEvent.changes.forEach { it.consume() }
                    }
                    do {
                        val event = awaitPointerEvent(pass)
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2 && viewportSize.width > 0 && viewportSize.height > 0) {
                            wasMultiTouch = true
                            val zoomChange = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (zoomChange != 1f || pan != Offset.Zero) {
                                workingZoom = ZoomPanMath.applyPinchZoom(
                                    current = workingZoom,
                                    zoomChange = zoomChange,
                                    panX = pan.x,
                                    panY = pan.y,
                                    centroidX = centroid.x,
                                    centroidY = centroid.y,
                                    viewportWidth = viewportSize.width.toFloat(),
                                    viewportHeight = viewportSize.height.toFloat(),
                                )
                                latestOnZoomChange(workingZoom)
                            }
                            event.changes.forEach { it.consume() }
                        } else if (wasMultiTouch) {
                            // Keep consuming until all fingers lift so staggered release after a pinch
                            // never scrolls/turns pages or leaves a stray mark
                            event.changes.forEach { it.consume() }
                        } else if (!isAnnotating && pressedCount == 1 && workingZoom.isZoomed && viewportSize.width > 0 && viewportSize.height > 0) {
                            val pan = event.calculatePan()
                            if (pan != Offset.Zero) {
                                workingZoom = ZoomPanMath.applyPan(
                                    current = workingZoom,
                                    panX = pan.x,
                                    panY = pan.y,
                                    viewportWidth = viewportSize.width.toFloat(),
                                    viewportHeight = viewportSize.height.toFloat(),
                                )
                                latestOnZoomChange(workingZoom)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomState.scale
                    scaleY = zoomState.scale
                    translationX = zoomState.offsetX
                    translationY = zoomState.offsetY
                },
        ) {
            content()
        }
    }
}

private fun PdfFontFamily.toComposeFontFamily(): FontFamily = when (this) {
    PdfFontFamily.SANS -> FontFamily.SansSerif
    PdfFontFamily.SERIF -> FontFamily.Serif
    PdfFontFamily.MONO -> FontFamily.Monospace
}

@Composable
private fun PdfPageWithAnnotations(
    bitmap: Bitmap,
    rotationDegrees: Float,
    pageIndex: Int,
    pageAnnotations: List<PdfAnnotation>,
    isAnnotating: Boolean,
    activeTool: AnnotationTool,
    activeShapeType: PdfShapeType,
    activeColorArgb: Int,
    penWidthNorm: Float,
    penAlpha: Float,
    highlighterWidthNorm: Float,
    highlighterAlpha: Float,
    highlighterStraightLine: Boolean,
    shapeWidthNorm: Float,
    shapeAlpha: Float,
    selectedTextNoteId: String?,
    selectedSignatureId: String?,
    selectedImageStampId: String?,
    savedSignatureStrokes: List<List<Pair<Float, Float>>>,
    isSearchMatch: Boolean,
    onAddAnnotation: (PdfAnnotation) -> Unit,
    onBeginMutationBatch: () -> Unit,
    onEraseAnnotationLive: (String) -> Unit,
    onClearSelections: () -> Unit,
    onSelectTextNote: (String?) -> Unit,
    onSelectSignature: (String?) -> Unit,
    onSelectImageStamp: (String?) -> Unit,
    onEditTextNote: (PdfAnnotation.TextNote) -> Unit,
    onUpdateTextNoteLive: (String, (PdfAnnotation.TextNote) -> PdfAnnotation.TextNote) -> Unit,
    onUpdateSignatureLive: (String, (PdfAnnotation.SignatureStamp) -> PdfAnnotation.SignatureStamp) -> Unit,
    onUpdateImageStampLive: (String, (PdfAnnotation.ImageStamp) -> PdfAnnotation.ImageStamp) -> Unit,
    onDeleteAnnotation: (String) -> Unit,
    onRequestNewTextBox: (Float, Float) -> Unit,
    onRequestSignatureSetup: () -> Unit,
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var livePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var liveShapeStart by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var liveShapeEnd by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val normalizedRotation = ((rotationDegrees.roundToInt() % 360) + 360) % 360
    val displayBitmap = remember(bitmap, normalizedRotation) {
        if (normalizedRotation == 0) {
            bitmap
        } else {
            val matrix = android.graphics.Matrix().apply { postRotate(normalizedRotation.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
    }
    val aspect = displayBitmap.width.toFloat() / displayBitmap.height.coerceAtLeast(1).toFloat()

    val latestPageAnnotations by rememberUpdatedState(pageAnnotations)
    val latestActiveTool by rememberUpdatedState(activeTool)
    val latestShapeType by rememberUpdatedState(activeShapeType)
    val latestColorArgb by rememberUpdatedState(activeColorArgb)
    val latestPenWidth by rememberUpdatedState(penWidthNorm)
    val latestPenAlpha by rememberUpdatedState(penAlpha)
    val latestHiWidth by rememberUpdatedState(highlighterWidthNorm)
    val latestHiAlpha by rememberUpdatedState(highlighterAlpha)
    val latestHiStraight by rememberUpdatedState(highlighterStraightLine)
    val latestShapeWidth by rememberUpdatedState(shapeWidthNorm)
    val latestShapeAlpha by rememberUpdatedState(shapeAlpha)
    val latestSavedSig by rememberUpdatedState(savedSignatureStrokes)

    val textNotes = remember(pageAnnotations) {
        pageAnnotations.filterIsInstance<PdfAnnotation.TextNote>()
    }
    val signatureStamps = remember(pageAnnotations) {
        pageAnnotations.filterIsInstance<PdfAnnotation.SignatureStamp>()
    }
    val imageStamps = remember(pageAnnotations) {
        pageAnnotations.filterIsInstance<PdfAnnotation.ImageStamp>()
    }
    val overlaysInteractive = isAnnotating && activeTool != AnnotationTool.ERASER

    Surface(
        shape = RoundedCornerShape(6.dp),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSearchMatch) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                else Modifier,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .onSizeChanged { boxSize = it }
                .then(
                    if (isAnnotating && (activeTool == AnnotationTool.TEXT || activeTool == AnnotationTool.SIGNATURE || activeTool == AnnotationTool.IMAGE)) {
                        Modifier.pointerInput(activeTool, savedSignatureStrokes, activeColorArgb) {
                            detectTapGestures { offset ->
                                if (boxSize.width <= 0 || boxSize.height <= 0) return@detectTapGestures
                                val x = (offset.x / boxSize.width).coerceIn(0f, 1f)
                                val y = (offset.y / boxSize.height).coerceIn(0f, 1f)
                                when (latestActiveTool) {
                                    AnnotationTool.TEXT -> onRequestNewTextBox(x, y)
                                    AnnotationTool.SIGNATURE -> {
                                        if (latestSavedSig.isEmpty()) {
                                            onRequestSignatureSetup()
                                        } else {
                                            onAddAnnotation(
                                                PdfAnnotation.SignatureStamp(
                                                    pageIndex = pageIndex,
                                                    xNorm = (x - 0.17f).coerceIn(0.02f, 0.64f),
                                                    yNorm = (y - 0.06f).coerceIn(0.02f, 0.86f),
                                                    strokes = latestSavedSig,
                                                    colorArgb = latestColorArgb,
                                                ),
                                            )
                                        }
                                    }
                                    AnnotationTool.IMAGE -> onClearSelections()
                                    else -> Unit
                                }
                            }
                        }
                    } else if (isAnnotating) {
                        // 2-finger-safe single-finger drawing, highlighting, shape dragging, and swipe-to-erase
                        Modifier.pointerInput(pageIndex, activeTool) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                if (boxSize.width <= 0 || boxSize.height <= 0) return@awaitEachGesture
                                if (down.isConsumed || currentEvent.changes.count { it.pressed } > 1 || currentEvent.changes.any { it.isConsumed }) {
                                    return@awaitEachGesture
                                }

                                onClearSelections()
                                val startPt = (down.position.x / boxSize.width).coerceIn(0f, 1f) to
                                    (down.position.y / boxSize.height).coerceIn(0f, 1f)
                                val tool = latestActiveTool
                                var abortedByMultiTouch = false
                                var eraseBatchStarted = false
                                var didMove = false

                                fun tryEraseAt(nx: Float, ny: Float) {
                                    val hitId = AnnotationHitTest.findHitAnnotationId(
                                        pageAnnotations = latestPageAnnotations,
                                        xNorm = nx,
                                        yNorm = ny,
                                    )
                                    if (hitId != null) {
                                        if (!eraseBatchStarted) {
                                            onBeginMutationBatch()
                                            eraseBatchStarted = true
                                        }
                                        onEraseAnnotationLive(hitId)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }

                                when (tool) {
                                    AnnotationTool.PEN, AnnotationTool.HIGHLIGHTER -> {
                                        livePoints = listOf(startPt)
                                    }
                                    AnnotationTool.SHAPES -> {
                                        liveShapeStart = startPt
                                        liveShapeEnd = startPt
                                    }
                                    else -> Unit
                                }
                                down.consume()

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.size > 1 || event.changes.any { it.isConsumed }) {
                                        abortedByMultiTouch = true
                                        livePoints = emptyList()
                                        liveShapeStart = null
                                        liveShapeEnd = null
                                        break
                                    }
                                    val activeChange = event.changes.firstOrNull { it.id == down.id }
                                    if (activeChange == null || !activeChange.pressed) {
                                        break
                                    }
                                    if (activeChange.positionChanged()) {
                                        didMove = true
                                        val rawPt = (activeChange.position.x / boxSize.width).coerceIn(0f, 1f) to
                                            (activeChange.position.y / boxSize.height).coerceIn(0f, 1f)
                                        when (tool) {
                                            AnnotationTool.PEN -> {
                                                livePoints = livePoints + rawPt
                                            }
                                            AnnotationTool.HIGHLIGHTER -> {
                                                if (latestHiStraight) {
                                                    val snapped = AnnotationHitTest.snapHighlighterPoint(
                                                        start = startPt,
                                                        current = rawPt,
                                                        straightLineLock = true,
                                                    )
                                                    livePoints = listOf(startPt, snapped)
                                                } else {
                                                    livePoints = livePoints + rawPt
                                                }
                                            }
                                            AnnotationTool.SHAPES -> {
                                                liveShapeEnd = rawPt
                                            }
                                            AnnotationTool.ERASER -> {
                                                tryEraseAt(rawPt.first, rawPt.second)
                                            }
                                            else -> Unit
                                        }
                                        activeChange.consume()
                                    }
                                }

                                if (!abortedByMultiTouch) {
                                    when (tool) {
                                        AnnotationTool.ERASER -> {
                                            if (!didMove) {
                                                tryEraseAt(startPt.first, startPt.second)
                                            }
                                        }
                                        AnnotationTool.PEN, AnnotationTool.HIGHLIGHTER -> {
                                            if (livePoints.size >= 2) {
                                                val isHi = tool == AnnotationTool.HIGHLIGHTER
                                                onAddAnnotation(
                                                    PdfAnnotation.InkStroke(
                                                        pageIndex = pageIndex,
                                                        points = livePoints,
                                                        colorArgb = latestColorArgb,
                                                        strokeWidthNorm = if (isHi) latestHiWidth else latestPenWidth,
                                                        isHighlighter = isHi,
                                                        alpha = if (isHi) latestHiAlpha else latestPenAlpha,
                                                    ),
                                                )
                                            }
                                        }
                                        AnnotationTool.SHAPES -> {
                                            val s = liveShapeStart
                                            val e = liveShapeEnd
                                            if (s != null && e != null &&
                                                (kotlin.math.abs(e.first - s.first) > 0.006f || kotlin.math.abs(e.second - s.second) > 0.006f)
                                            ) {
                                                onAddAnnotation(
                                                    PdfAnnotation.ShapeItem(
                                                        pageIndex = pageIndex,
                                                        startXNorm = s.first,
                                                        startYNorm = s.second,
                                                        endXNorm = e.first,
                                                        endYNorm = e.second,
                                                        shapeType = latestShapeType,
                                                        colorArgb = latestColorArgb,
                                                        strokeWidthNorm = latestShapeWidth,
                                                        alpha = if (latestShapeType == PdfShapeType.REDACT_BOX) 1f else latestShapeAlpha,
                                                    ),
                                                )
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                                livePoints = emptyList()
                                liveShapeStart = null
                                liveShapeEnd = null
                            }
                        }
                    } else Modifier,
                ),
        ) {
            Image(
                bitmap = displayBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )

            // Vector annotations overlay (ink, highlighter, shapes)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val all = buildList {
                    addAll(pageAnnotations)
                    if (livePoints.size >= 2) {
                        val isHi = activeTool == AnnotationTool.HIGHLIGHTER
                        add(
                            PdfAnnotation.InkStroke(
                                pageIndex = pageIndex,
                                points = livePoints,
                                colorArgb = activeColorArgb,
                                strokeWidthNorm = if (isHi) highlighterWidthNorm else penWidthNorm,
                                isHighlighter = isHi,
                                alpha = if (isHi) highlighterAlpha else penAlpha,
                            ),
                        )
                    }
                    val s = liveShapeStart
                    val e = liveShapeEnd
                    if (s != null && e != null) {
                        add(
                            PdfAnnotation.ShapeItem(
                                pageIndex = pageIndex,
                                startXNorm = s.first,
                                startYNorm = s.second,
                                endXNorm = e.first,
                                endYNorm = e.second,
                                shapeType = activeShapeType,
                                colorArgb = activeColorArgb,
                                strokeWidthNorm = shapeWidthNorm,
                                alpha = if (activeShapeType == PdfShapeType.REDACT_BOX) 1f else shapeAlpha,
                            ),
                        )
                    }
                }

                for (ann in all) {
                    when (ann) {
                        is PdfAnnotation.InkStroke -> {
                            val path = Path()
                            ann.points.forEachIndexed { idx, (nx, ny) ->
                                val pt = Offset(nx * size.width, ny * size.height)
                                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = ComposeColor(ann.colorArgb).copy(alpha = ann.alpha.coerceIn(0.05f, 1f)),
                                style = Stroke(
                                    width = (ann.strokeWidthNorm * size.width).coerceAtLeast(2.5f),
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
                            val strokePx = (ann.strokeWidthNorm * size.width).coerceAtLeast(2.5f)
                            val c = ComposeColor(ann.colorArgb).copy(alpha = ann.alpha.coerceIn(0.05f, 1f))
                            when (ann.shapeType) {
                                PdfShapeType.REDACT_BOX -> {
                                    drawRect(ComposeColor.Black, topLeft = Offset(left, top), size = Size(w, h))
                                }
                                PdfShapeType.RECTANGLE -> {
                                    drawRect(
                                        color = c,
                                        topLeft = Offset(left, top),
                                        size = Size(w, h),
                                        style = Stroke(width = strokePx),
                                    )
                                }
                                PdfShapeType.ARROW -> {
                                    drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = strokePx, cap = StrokeCap.Round)
                                    val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                                    val headLen = (strokePx * 4.8f).coerceAtLeast(18f).toDouble()
                                    val headAngle = Math.toRadians(28.0)
                                    drawLine(
                                        c,
                                        Offset(x2, y2),
                                        Offset(
                                            (x2 - headLen * cos(angle - headAngle)).toFloat(),
                                            (y2 - headLen * sin(angle - headAngle)).toFloat(),
                                        ),
                                        strokeWidth = strokePx,
                                        cap = StrokeCap.Round,
                                    )
                                    drawLine(
                                        c,
                                        Offset(x2, y2),
                                        Offset(
                                            (x2 - headLen * cos(angle + headAngle)).toFloat(),
                                            (y2 - headLen * sin(angle + headAngle)).toFloat(),
                                        ),
                                        strokeWidth = strokePx,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            }
                        }
                        is PdfAnnotation.TextNote,
                        is PdfAnnotation.SignatureStamp,
                        is PdfAnnotation.ImageStamp,
                        -> {
                            // Rendered as interactive overlays below
                        }
                    }
                }
            }

            // Interactive Overlays (Image Stamps, Signatures, Text Boxes)
            if (boxSize.width > 0 && boxSize.height > 0) {
                // 1. Image / Photo Stamp Overlays
                imageStamps.forEach { stamp ->
                    val isSelected = overlaysInteractive && stamp.id == selectedImageStampId
                    val decodedBmp = remember(stamp.id, stamp.imageBytes) {
                        BitmapFactory.decodeByteArray(stamp.imageBytes, 0, stamp.imageBytes.size)
                    }
                    val boxWidthDp = with(density) { (stamp.widthNorm * boxSize.width).toDp() }
                    val boxHeightDp = with(density) { (stamp.heightNorm * boxSize.height).toDp() }
                    val offsetX = (stamp.xNorm * boxSize.width).roundToInt()
                    val offsetY = (stamp.yNorm * boxSize.height).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX, offsetY) }
                            .size(width = boxWidthDp, height = boxHeightDp)
                            .then(
                                if (overlaysInteractive) {
                                    Modifier
                                        .pointerInput(stamp.id, boxSize) {
                                            detectTapGestures(onTap = { onSelectImageStamp(stamp.id) })
                                        }
                                        .pointerInput(stamp.id, boxSize) {
                                            var batchStarted = false
                                            detectDragGestures(
                                                onDragStart = {
                                                    batchStarted = false
                                                    onSelectImageStamp(stamp.id)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    if (dragAmount == Offset.Zero) return@detectDragGestures
                                                    if (!batchStarted) {
                                                        batchStarted = true
                                                        onBeginMutationBatch()
                                                    }
                                                    val dx = dragAmount.x / boxSize.width.toFloat()
                                                    val dy = dragAmount.y / boxSize.height.toFloat()
                                                    onUpdateImageStampLive(stamp.id) { cur ->
                                                        cur.copy(
                                                            xNorm = (cur.xNorm + dx).coerceIn(0.01f, (0.99f - cur.widthNorm).coerceAtLeast(0.02f)),
                                                            yNorm = (cur.yNorm + dy).coerceIn(0.01f, (0.99f - cur.heightNorm).coerceAtLeast(0.02f)),
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                } else Modifier,
                            ),
                    ) {
                        if (decodedBmp != null) {
                            Image(
                                bitmap = decodedBmp.asImageBitmap(),
                                contentDescription = "Image stamp",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                                        } else Modifier,
                                    ),
                            )
                        }
                        if (isSelected) {
                            // Top-right Delete button
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 8.dp, y = (-8).dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .clickable { onDeleteAnnotation(stamp.id) },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "Delete image stamp",
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            // Bottom-right proportional corner resize handle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 7.dp, y = 7.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(1.5.dp, ComposeColor.White, CircleShape)
                                    .pointerInput(stamp.id, boxSize) {
                                        var batchStarted = false
                                        detectDragGestures(
                                            onDragStart = { batchStarted = false },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                if (dragAmount.x == 0f) return@detectDragGestures
                                                if (!batchStarted) {
                                                    batchStarted = true
                                                    onBeginMutationBatch()
                                                }
                                                val dw = dragAmount.x / boxSize.width.toFloat()
                                                onUpdateImageStampLive(stamp.id) { cur ->
                                                    val ratio = (cur.heightNorm / cur.widthNorm.coerceAtLeast(0.01f))
                                                    val maxW = (0.98f - cur.xNorm).coerceAtLeast(0.10f)
                                                    val newW = (cur.widthNorm + dw).coerceIn(0.10f, maxW)
                                                    val maxH = (0.98f - cur.yNorm).coerceAtLeast(0.06f)
                                                    val newH = (newW * ratio).coerceIn(0.06f, maxH)
                                                    cur.copy(widthNorm = newW, heightNorm = newH)
                                                }
                                            },
                                        )
                                    },
                            )
                        }
                    }
                }

                // 2. Interactive Draggable & Resizable Signature Overlays
                signatureStamps.forEach { sig ->
                    val isSelected = overlaysInteractive && sig.id == selectedSignatureId
                    val boxWidthDp = with(density) { (sig.widthNorm * boxSize.width).toDp() }
                    val boxHeightDp = with(density) { (sig.heightNorm * boxSize.height).toDp() }
                    val offsetX = (sig.xNorm * boxSize.width).roundToInt()
                    val offsetY = (sig.yNorm * boxSize.height).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX, offsetY) }
                            .size(width = boxWidthDp, height = boxHeightDp)
                            .then(
                                if (overlaysInteractive) {
                                    Modifier
                                        .pointerInput(sig.id, boxSize) {
                                            detectTapGestures(onTap = { onSelectSignature(sig.id) })
                                        }
                                        .pointerInput(sig.id, boxSize) {
                                            var batchStarted = false
                                            detectDragGestures(
                                                onDragStart = {
                                                    batchStarted = false
                                                    onSelectSignature(sig.id)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    if (dragAmount == Offset.Zero) return@detectDragGestures
                                                    if (!batchStarted) {
                                                        batchStarted = true
                                                        onBeginMutationBatch()
                                                    }
                                                    val dx = dragAmount.x / boxSize.width.toFloat()
                                                    val dy = dragAmount.y / boxSize.height.toFloat()
                                                    onUpdateSignatureLive(sig.id) { cur ->
                                                        cur.copy(
                                                            xNorm = (cur.xNorm + dx).coerceIn(0.01f, (0.99f - cur.widthNorm).coerceAtLeast(0.02f)),
                                                            yNorm = (cur.yNorm + dy).coerceIn(0.01f, (0.99f - cur.heightNorm).coerceAtLeast(0.02f)),
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                } else Modifier,
                            ),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isSelected) {
                                        Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                                    } else Modifier,
                                ),
                        ) {
                            val strokePx = (sig.strokeWidthNorm * boxSize.width).coerceAtLeast(2.5f)
                            for (stroke in sig.strokes) {
                                val path = Path()
                                stroke.forEachIndexed { idx, (nx, ny) ->
                                    val pt = Offset(nx * size.width, ny * size.height)
                                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                                }
                                drawPath(
                                    path = path,
                                    color = ComposeColor(sig.colorArgb),
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                )
                            }
                        }
                        if (isSelected) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 8.dp, y = (-8).dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .clickable { onDeleteAnnotation(sig.id) },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "Delete signature",
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 7.dp, y = 7.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(1.5.dp, ComposeColor.White, CircleShape)
                                    .pointerInput(sig.id, boxSize) {
                                        var batchStarted = false
                                        detectDragGestures(
                                            onDragStart = { batchStarted = false },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                if (dragAmount.x == 0f) return@detectDragGestures
                                                if (!batchStarted) {
                                                    batchStarted = true
                                                    onBeginMutationBatch()
                                                }
                                                val dw = dragAmount.x / boxSize.width.toFloat()
                                                onUpdateSignatureLive(sig.id) { cur ->
                                                    val ratio = (cur.heightNorm / cur.widthNorm.coerceAtLeast(0.01f))
                                                    val maxW = (0.98f - cur.xNorm).coerceAtLeast(0.14f)
                                                    val newW = (cur.widthNorm + dw).coerceIn(0.14f, maxW)
                                                    val maxH = (0.98f - cur.yNorm).coerceAtLeast(0.05f)
                                                    val newH = (newW * ratio).coerceIn(0.05f, maxH)
                                                    cur.copy(widthNorm = newW, heightNorm = newH)
                                                }
                                            },
                                        )
                                    },
                            )
                        }
                    }
                }

                // 3. Interactive Draggable & Resizable Text Box Overlays (with Alignment)
                textNotes.forEach { note ->
                    val isSelected = overlaysInteractive && note.id == selectedTextNoteId
                    val boxWidthDp = with(density) { (note.widthNorm * boxSize.width).toDp() }
                    val fontSizeSp = with(density) {
                        (note.fontSizePt * (boxSize.width / 595f)).coerceAtLeast(10f).toSp()
                    }
                    val offsetX = (note.xNorm * boxSize.width).roundToInt()
                    val offsetY = (note.yNorm * boxSize.height).roundToInt()
                    val latestNote by rememberUpdatedState(note)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX, offsetY) }
                            .width(boxWidthDp)
                            .then(
                                if (overlaysInteractive) {
                                    Modifier
                                        .pointerInput(note.id, boxSize, isSelected) {
                                            detectTapGestures(
                                                onTap = {
                                                    if (isSelected) {
                                                        onEditTextNote(latestNote)
                                                    } else {
                                                        onSelectTextNote(note.id)
                                                    }
                                                },
                                            )
                                        }
                                        .pointerInput(note.id, boxSize) {
                                            var batchStarted = false
                                            detectDragGestures(
                                                onDragStart = {
                                                    batchStarted = false
                                                    onSelectTextNote(note.id)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    if (dragAmount == Offset.Zero) return@detectDragGestures
                                                    if (!batchStarted) {
                                                        batchStarted = true
                                                        onBeginMutationBatch()
                                                    }
                                                    val dx = dragAmount.x / boxSize.width.toFloat()
                                                    val dy = dragAmount.y / boxSize.height.toFloat()
                                                    onUpdateTextNoteLive(note.id) { cur ->
                                                        cur.copy(
                                                            xNorm = (cur.xNorm + dx).coerceIn(0.01f, (0.99f - cur.widthNorm).coerceAtLeast(0.05f)),
                                                            yNorm = (cur.yNorm + dy).coerceIn(0.01f, 0.92f),
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                } else Modifier,
                            ),
                    ) {
                        val bgColor = if (note.hasBackground) ComposeColor.White.copy(alpha = 0.90f) else ComposeColor.Transparent
                        val borderColor = when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            note.hasBackground -> ComposeColor(note.colorArgb).copy(alpha = 0.45f)
                            else -> ComposeColor.Transparent
                        }
                        val borderWidth = if (isSelected) 1.5.dp else 0.75.dp

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(bgColor)
                                .border(borderWidth, borderColor, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = note.text,
                                color = ComposeColor(note.colorArgb),
                                fontSize = fontSizeSp,
                                fontFamily = note.fontFamily.toComposeFontFamily(),
                                fontWeight = if (note.isBold) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (note.isItalic) FontStyle.Italic else FontStyle.Normal,
                                textAlign = note.textAlignment.toComposeTextAlign(),
                                lineHeight = fontSizeSp * 1.32f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        // Selected controls: Edit, Delete, and right-edge Width Resize handle
                        if (isSelected) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(y = (-26).dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .clickable { onEditTextNote(latestNote) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = "Edit text",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.error,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .clickable { onDeleteAnnotation(note.id) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Delete text box",
                                            tint = MaterialTheme.colorScheme.onError,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }

                            // Right-edge resize width drag handle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .offset(x = 7.dp)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(1.5.dp, ComposeColor.White, CircleShape)
                                    .pointerInput(note.id, boxSize) {
                                        var batchStarted = false
                                        detectDragGestures(
                                            onDragStart = { batchStarted = false },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                if (dragAmount.x == 0f) return@detectDragGestures
                                                if (!batchStarted) {
                                                    batchStarted = true
                                                    onBeginMutationBatch()
                                                }
                                                val dw = dragAmount.x / boxSize.width.toFloat()
                                                onUpdateTextNoteLive(note.id) { cur ->
                                                    val maxW = (0.98f - cur.xNorm).coerceAtLeast(0.18f)
                                                    cur.copy(widthNorm = (cur.widthNorm + dw).coerceIn(0.18f, maxW))
                                                }
                                            },
                                        )
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}
