package com.arifsdocviewer.app.ui.tools

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.data.AppSettings
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.FileSortField
import com.arifsdocviewer.app.data.FilesViewMode
import com.arifsdocviewer.app.data.ImageSortField
import com.arifsdocviewer.app.data.PickedImageItem
import com.arifsdocviewer.app.data.PickedImageSorter
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.engine.docx.DocxEngine
import com.arifsdocviewer.app.engine.pdf.OfficeToPdfConverter
import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.engine.pdf.PageRangeParser
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import com.arifsdocviewer.app.engine.pdf.PdfToolsEngine
import com.arifsdocviewer.app.engine.pdf.SplitPlanHelper
import com.arifsdocviewer.app.engine.pdf.WatermarkConfig
import com.arifsdocviewer.app.engine.pdf.WatermarkPosition
import com.arifsdocviewer.app.engine.pptx.PptxEngine
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetEngine
import com.arifsdocviewer.app.ui.components.ActionFeedbackHost
import com.arifsdocviewer.app.ui.components.CompressionSliderCard
import com.arifsdocviewer.app.ui.components.ConversionPagePreviewCard
import com.arifsdocviewer.app.ui.components.DocumentPickerPane
import com.arifsdocviewer.app.ui.components.DraggablePdfPagesGrid
import com.arifsdocviewer.app.ui.components.PdfOutputPreviewPane
import com.arifsdocviewer.app.ui.components.SelectedImagesPane
import com.arifsdocviewer.app.ui.components.WatermarkPreviewCard
import com.arifsdocviewer.app.ui.components.rememberActionFeedbackState
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class ToolFlowStep { CONFIGURE, PREVIEW }

private val WatermarkColors = listOf(
    0xFF505A6E.toInt(), // Slate Gray
    0xFFD32F2F.toInt(), // Red
    0xFF1976D2.toInt(), // Blue
    0xFF2E7D32.toInt(), // Green
    0xFF0F172A.toInt(), // Charcoal
)

private val SplitPartColors = listOf(
    Color(0xFF1E6AD6), // Blue
    Color(0xFF2E7D32), // Emerald
    Color(0xFFD97706), // Amber
    Color(0xFF7C3AED), // Violet
    Color(0xFF00838F), // Teal
    Color(0xFFC2185B), // Rose
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PdfToolFlowScreen(
    tool: PdfToolType,
    recentDocuments: List<RecentDocument>,
    settings: AppSettings,
    isScanning: Boolean,
    onToggleViewMode: (FilesViewMode) -> Unit,
    onSelectSort: (FileSortField, Boolean) -> Unit,
    initialSharedUris: List<Uri> = emptyList(),
    initialPreviewOutputs: List<Pair<String, ByteArray>> = emptyList(),
    initialPreviewStatus: String? = null,
    onNavigateBack: () -> Unit,
    onOpenGeneratedPdf: (Uri, String) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val motionEnabled = LocalMotionEnabled.current
    val feedback = rememberActionFeedbackState()
    val clipboard = LocalClipboardManager.current

    val startedWithDirectPreview = initialPreviewOutputs.isNotEmpty()
    var step by remember {
        mutableStateOf(if (startedWithDirectPreview) ToolFlowStep.PREVIEW else ToolFlowStep.CONFIGURE)
    }

    var isBusy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf(initialPreviewStatus) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // Input state
    var selectedFiles by remember {
        mutableStateOf(
            initialSharedUris.map { uri -> uri to SafFileHelper.getMetadata(context, uri).displayName },
        )
    }
    var nextImageOrder by remember { mutableIntStateOf(initialSharedUris.size) }
    var pickedImages by remember {
        mutableStateOf<List<PickedImageItem>>(
            if (tool == PdfToolType.JPG_TO_PDF) {
                initialSharedUris.mapIndexed { idx, uri ->
                    val meta = SafFileHelper.getMetadata(context, uri)
                    PickedImageItem(
                        uriString = uri.toString(),
                        displayName = meta.displayName,
                        sizeBytes = meta.sizeBytes,
                        modifiedEpochMs = meta.modifiedEpochMs,
                        addedOrder = idx,
                    )
                }
            } else emptyList(),
        )
    }
    var imageSortField by remember { mutableStateOf(ImageSortField.ADDED_ORDER) }
    var imageSortAscending by remember { mutableStateOf(true) }

    var primaryPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var thumbnails by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var totalPdfPageCount by remember { mutableIntStateOf(0) }

    // Tool-specific options initialized from AppSettings defaults
    var pageRangeInput by remember { mutableStateOf("1-1") }
    var selectedPageIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var organizeOps by remember { mutableStateOf<List<PageOperation>>(emptyList()) }
    var compressionQualityPercent by remember { mutableIntStateOf(settings.compressionQualityPercent) }
    var selectedFileSizeBytes by remember { mutableStateOf(0L) }
    var pageSizeOption by remember { mutableStateOf(settings.defaultPageSize) }
    var passwordInput by remember { mutableStateOf("") }
    var watermarkConfig by remember { mutableStateOf(WatermarkConfig()) }
    var ocrProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var ocrExtractedText by remember { mutableStateOf<String?>(null) }

    // Output state (Step 2)
    var outputPdfs by remember { mutableStateOf(initialPreviewOutputs) }
    var activeOutputIndex by remember { mutableIntStateOf(0) }
    var savedOutputIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }

    // System Back: Step 2 returns to Step 1 (unless direct-launched Scan to PDF); Step 1 exits to Tools
    BackHandler {
        if (step == ToolFlowStep.PREVIEW && tool != PdfToolType.SCAN_TO_PDF) {
            step = ToolFlowStep.CONFIGURE
        } else {
            onNavigateBack()
        }
    }

    // Filter recent files compatible with this tool
    val compatibleRecents = remember(recentDocuments, tool) {
        recentDocuments.filter { doc ->
            when (tool) {
                PdfToolType.WORD_TO_PDF -> doc.type == DocumentType.DOCX
                PdfToolType.PPT_TO_PDF -> doc.type == DocumentType.PPTX
                PdfToolType.EXCEL_TO_PDF -> doc.type == DocumentType.XLSX || doc.type == DocumentType.CSV
                PdfToolType.JPG_TO_PDF, PdfToolType.SCAN_TO_PDF -> false
                else -> doc.type == DocumentType.PDF
            }
        }
    }

    fun formatToolError(e: Throwable, fallback: String): String {
        val msg = e.message.orEmpty()
        if (msg.contains("password", ignoreCase = true) || msg.contains("encrypted", ignoreCase = true)) {
            return if (tool == PdfToolType.UNLOCK_PDF) {
                "Incorrect password — please check the password and try again."
            } else {
                "This PDF is password-protected. Use Unlock PDF first."
            }
        }
        if (SafFileHelper.isPermissionDeniedError(e)) {
            return "File access expired — tap Browse to re-select this file."
        }
        return msg.ifBlank { fallback }
    }

    fun loadSingleSelectedFile(uri: Uri, name: String) {
        selectedFiles = listOf(uri to name)
        selectedFileSizeBytes = SafFileHelper.getMetadata(context, uri).sizeBytes.coerceAtLeast(0L)
        outputPdfs = emptyList()
        savedOutputIndices = emptySet()
        statusText = null
        errorText = null
        ocrExtractedText = null

        if (tool in setOf(
                PdfToolType.SPLIT_PDF,
                PdfToolType.REMOVE_PAGES,
                PdfToolType.EXTRACT_PAGES,
                PdfToolType.ORGANIZE_PDF,
            )
        ) {
            scope.launch {
                isBusy = true
                try {
                    val bytes = SafFileHelper.readBytes(context, uri)
                    val totalPages = withContext(Dispatchers.Default) {
                        PdfToolsEngine.getPageCount(bytes)
                    }
                    val thumbs = PdfToolsEngine.renderThumbnails(context, bytes)
                    thumbnails = thumbs
                    totalPdfPageCount = totalPages
                    primaryPdfBytes = bytes
                    organizeOps = (0 until totalPages).map { PageOperation(originalIndex = it) }
                    selectedPageIndices = emptySet()
                    pageRangeInput = SplitPlanHelper.splitInHalfExpression(totalPages)
                } catch (e: Exception) {
                    errorText = formatToolError(e, "Failed to load PDF pages.")
                } finally {
                    isBusy = false
                }
            }
        }
    }

    val isSingleFileTool = tool != PdfToolType.MERGE_PDF &&
        tool != PdfToolType.JPG_TO_PDF &&
        tool != PdfToolType.SCAN_TO_PDF

    LaunchedEffect(Unit) {
        if (isSingleFileTool && !startedWithDirectPreview && initialSharedUris.size == 1) {
            val uri = initialSharedUris.first()
            val name = selectedFiles.firstOrNull()?.second ?: SafFileHelper.getMetadata(context, uri).displayName
            loadSingleSelectedFile(uri, name)
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(DocumentType.PDF.mimeType),
    ) { destUri ->
        val idx = activeOutputIndex
        val item = outputPdfs.getOrNull(idx)
        if (destUri != null && item != null) {
            SafFileHelper.takePersistablePermissions(context, destUri)
            scope.launch {
                feedback.showLoading("Saving ${item.first}…")
                val ok = SafFileHelper.writeBytes(context, destUri, item.second)
                if (ok) {
                    savedOutputIndices = savedOutputIndices + idx
                    feedback.showSaved("Saved ${item.first}")
                    if (outputPdfs.size == 1) {
                        delay(450L)
                        onOpenGeneratedPdf(destUri, item.first)
                    }
                } else {
                    feedback.showError("Failed to save PDF")
                }
            }
        }
    }

    fun saveOutputItem(idx: Int) {
        val item = outputPdfs.getOrNull(idx) ?: return
        activeOutputIndex = idx
        if (!settings.askWhereToSaveEveryTime && settings.defaultSaveFolderUri != null) {
            scope.launch {
                feedback.showLoading("Saving ${item.first}…")
                val savedUri = SafFileHelper.saveToDefaultFolder(
                    context = context,
                    treeUriString = settings.defaultSaveFolderUri,
                    fileName = item.first,
                    mimeType = DocumentType.PDF.mimeType,
                    bytes = item.second,
                )
                if (savedUri != null) {
                    savedOutputIndices = savedOutputIndices + idx
                    feedback.showSaved("Saved to ${settings.defaultSaveFolderLabel}")
                    if (outputPdfs.size == 1) {
                        delay(450L)
                        onOpenGeneratedPdf(savedUri, item.first)
                    }
                } else {
                    feedback.showInfo("Choose where to save PDF")
                    savePdfLauncher.launch(item.first)
                }
            }
        } else {
            savePdfLauncher.launch(item.first)
        }
    }

    fun saveAllOutputsToDefaultFolder() {
        val folderUri = settings.defaultSaveFolderUri ?: return
        scope.launch {
            feedback.showLoading("Saving ${outputPdfs.size} PDF files…")
            var firstSaved: Pair<Uri, String>? = null
            var savedCount = 0
            outputPdfs.forEachIndexed { idx, (name, bytes) ->
                val uri = SafFileHelper.saveToDefaultFolder(
                    context = context,
                    treeUriString = folderUri,
                    fileName = name,
                    mimeType = DocumentType.PDF.mimeType,
                    bytes = bytes,
                )
                if (uri != null) {
                    savedCount++
                    savedOutputIndices = savedOutputIndices + idx
                    if (firstSaved == null) firstSaved = uri to name
                }
            }
            if (savedCount == outputPdfs.size && firstSaved != null) {
                feedback.showSaved("Saved $savedCount files to ${settings.defaultSaveFolderLabel}")
                delay(450L)
                onOpenGeneratedPdf(firstSaved!!.first, firstSaved!!.second)
            } else if (savedCount > 0) {
                feedback.showInfo("Saved $savedCount of ${outputPdfs.size} files")
            } else {
                feedback.showError("Failed to save files — choose location manually")
                savePdfLauncher.launch(outputPdfs.getOrNull(activeOutputIndex)?.first ?: "split.pdf")
            }
        }
    }

    val singleFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val meta = SafFileHelper.getMetadata(context, uri)
            loadSingleSelectedFile(uri, meta.displayName)
        }
    }

    fun syncPickedImages(updated: List<PickedImageItem>) {
        pickedImages = updated
        selectedFiles = updated.map { Uri.parse(it.uriString) to it.displayName }
        outputPdfs = emptyList()
        savedOutputIndices = emptySet()
        errorText = null
    }

    val multiFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            if (tool == PdfToolType.JPG_TO_PDF) {
                val added = uris.map { uri ->
                    val meta = SafFileHelper.getMetadata(context, uri)
                    PickedImageItem(
                        uriString = uri.toString(),
                        displayName = meta.displayName,
                        sizeBytes = meta.sizeBytes,
                        modifiedEpochMs = meta.modifiedEpochMs,
                        addedOrder = nextImageOrder++,
                    )
                }
                val combined = PickedImageSorter.sort(
                    pickedImages + added,
                    imageSortField,
                    imageSortAscending,
                )
                syncPickedImages(combined)
                feedback.showInfo("Added ${added.size} image(s)")
            } else {
                val mapped = uris.map { uri -> uri to SafFileHelper.getMetadata(context, uri).displayName }
                selectedFiles = selectedFiles + mapped
                outputPdfs = emptyList()
                savedOutputIndices = emptySet()
                errorText = null
                feedback.showInfo("Added ${mapped.size} file(s)")
            }
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pdfUri = scanResult?.pdf?.uri
            if (pdfUri != null) {
                scope.launch {
                    isBusy = true
                    feedback.showLoading("Preparing scanned PDF preview…")
                    try {
                        val bytes = SafFileHelper.readBytes(context, pdfUri)
                        outputPdfs = listOf("scanned_document.pdf" to bytes)
                        activeOutputIndex = 0
                        savedOutputIndices = emptySet()
                        statusText = "Scanned ${scanResult.pdf?.pageCount ?: 1} page(s) to PDF."
                        step = ToolFlowStep.PREVIEW
                        feedback.dismiss()
                    } catch (e: Exception) {
                        errorText = e.message ?: "Failed to read scanned PDF."
                        feedback.showError(errorText!!)
                    } finally {
                        isBusy = false
                    }
                }
            }
        }
    }

    fun launchDocumentScanner() {
        if (activity == null) {
            errorText = "Scanner requires an Activity context."
            return
        }
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { e ->
                errorText = e.message ?: "Document scanner unavailable on this device."
                feedback.showError(errorText!!)
            }
    }

    fun openDeviceBrowser() {
        when (tool) {
            PdfToolType.MERGE_PDF -> multiFilePicker.launch(arrayOf(DocumentType.PDF.mimeType))
            PdfToolType.JPG_TO_PDF -> multiFilePicker.launch(arrayOf("image/*"))
            PdfToolType.WORD_TO_PDF -> singleFilePicker.launch(arrayOf(DocumentType.DOCX.mimeType))
            PdfToolType.PPT_TO_PDF -> singleFilePicker.launch(arrayOf(DocumentType.PPTX.mimeType))
            PdfToolType.EXCEL_TO_PDF -> singleFilePicker.launch(
                arrayOf(DocumentType.XLSX.mimeType, DocumentType.CSV.mimeType, "text/comma-separated-values"),
            )
            PdfToolType.SCAN_TO_PDF -> launchDocumentScanner()
            else -> singleFilePicker.launch(arrayOf(DocumentType.PDF.mimeType))
        }
    }

    fun generatePreview() {
        if (tool == PdfToolType.SCAN_TO_PDF) {
            launchDocumentScanner()
            return
        }
        scope.launch {
            isBusy = true
            errorText = null
            statusText = null
            ocrProgress = null
            feedback.showLoading("Generating preview…")
            try {
                when (tool) {
                    PdfToolType.MERGE_PDF -> {
                        if (selectedFiles.size < 2) error("Select at least 2 PDFs to merge.")
                        val allBytes = selectedFiles.map { SafFileHelper.readBytes(context, it.first) }
                        val merged = withContext(Dispatchers.Default) { PdfToolsEngine.mergePdfs(allBytes) }
                        outputPdfs = listOf("merged_${selectedFiles.size}_files.pdf" to merged)
                        statusText = "Combined ${selectedFiles.size} PDFs into one document."
                    }

                    PdfToolType.SPLIT_PDF -> {
                        val bytes = primaryPdfBytes ?: error("Select a PDF first.")
                        val totalPages = totalPdfPageCount.coerceAtLeast(thumbnails.size)
                        val ranges = PageRangeParser.parseToZeroBasedRanges(pageRangeInput, totalPages)
                        if (ranges.isEmpty()) error("Enter valid page ranges (e.g. 1-2, 3-4).")
                        val parts = withContext(Dispatchers.Default) { PdfToolsEngine.splitPdf(bytes, ranges) }
                        outputPdfs = parts
                        statusText = "Split into ${parts.size} PDF file(s)."
                    }

                    PdfToolType.REMOVE_PAGES -> {
                        val bytes = primaryPdfBytes ?: error("Select a PDF first.")
                        if (selectedPageIndices.isEmpty()) error("Tap at least one page to remove.")
                        val out = withContext(Dispatchers.Default) {
                            PdfToolsEngine.removePages(bytes, selectedPageIndices)
                        }
                        outputPdfs = listOf("pages_removed.pdf" to out)
                        statusText = "Removed ${selectedPageIndices.size} page(s)."
                    }

                    PdfToolType.EXTRACT_PAGES -> {
                        val bytes = primaryPdfBytes ?: error("Select a PDF first.")
                        if (selectedPageIndices.isEmpty()) error("Tap at least one page to extract.")
                        val out = withContext(Dispatchers.Default) {
                            PdfToolsEngine.extractPages(bytes, selectedPageIndices.sorted())
                        }
                        outputPdfs = listOf("extracted_pages.pdf" to out)
                        statusText = "Extracted ${selectedPageIndices.size} page(s)."
                    }

                    PdfToolType.ORGANIZE_PDF -> {
                        val bytes = primaryPdfBytes ?: error("Select a PDF first.")
                        val out = withContext(Dispatchers.Default) {
                            PdfToolsEngine.organizePages(bytes, organizeOps)
                        }
                        outputPdfs = listOf("organized.pdf" to out)
                        statusText = "Organized ${organizeOps.size} page(s)."
                    }

                    PdfToolType.SCAN_TO_PDF -> Unit

                    PdfToolType.COMPRESS_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select a PDF first.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val res = PdfToolsEngine.compressPdf(bytes, compressionQualityPercent)
                        outputPdfs = listOf("compressed_$name" to res.bytes)
                        val savedPct = if (res.originalSizeBytes > 0) {
                            (((res.originalSizeBytes.toLong() - res.compressedSizeBytes.toLong()) * 100L) / res.originalSizeBytes.toLong())
                                .toInt()
                                .coerceAtLeast(0)
                        } else 0
                        statusText = "${SafFileHelper.formatFileSize(res.originalSizeBytes.toLong())} → " +
                            "${SafFileHelper.formatFileSize(res.compressedSizeBytes.toLong())} ($savedPct% smaller, ${res.imagesRecompressed} images optimized)"
                    }

                    PdfToolType.REPAIR_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select a PDF first.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val res = withContext(Dispatchers.Default) { PdfToolsEngine.repairPdf(bytes) }
                        outputPdfs = listOf("repaired_$name" to res.bytes)
                        statusText = res.message
                    }

                    PdfToolType.OCR_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select a PDF first.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val res = PdfToolsEngine.ocrPdf(context, bytes) { cur, total ->
                            ocrProgress = cur to total
                        }
                        outputPdfs = listOf("ocr_$name" to res.searchablePdfBytes)
                        ocrExtractedText = res.extractedText
                        statusText = "Recognized text across ${res.pagesProcessed} page(s) and embedded searchable layer."
                    }

                    PdfToolType.WATERMARK_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select a PDF first.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val out = withContext(Dispatchers.Default) {
                            PdfToolsEngine.addWatermarkAndPageNumbers(
                                pdfBytes = bytes,
                                config = watermarkConfig,
                            )
                        }
                        outputPdfs = listOf("watermarked_$name" to out)
                        statusText = "Applied watermark (${watermarkConfig.position.label})."
                    }

                    PdfToolType.PROTECT_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select a PDF first.")
                        if (passwordInput.isEmpty()) error("Enter a password to protect this PDF.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val out = withContext(Dispatchers.Default) {
                            PdfToolsEngine.protectPdf(bytes, passwordInput)
                        }
                        outputPdfs = listOf("protected_$name" to out)
                        statusText = "Encrypted PDF with AES-128 password protection."
                    }

                    PdfToolType.UNLOCK_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select a PDF first.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val out = withContext(Dispatchers.Default) {
                            PdfToolsEngine.unlockPdf(bytes, passwordInput)
                        }
                        outputPdfs = listOf("unlocked_$name" to out)
                        statusText = "Unlocked PDF and removed password encryption."
                    }

                    PdfToolType.JPG_TO_PDF -> {
                        if (selectedFiles.isEmpty()) error("Select at least one image.")
                        val out = PdfToolsEngine.imagesToPdf(
                            context = context,
                            imageUris = selectedFiles.map { it.first },
                            pageSize = pageSizeOption,
                            marginOption = settings.defaultImageMargin,
                            qualityPercent = settings.compressionQualityPercent,
                        )
                        outputPdfs = listOf("images_${selectedFiles.size}.pdf" to out)
                        statusText = "Converted ${selectedFiles.size} image(s) (${pageSizeOption.label})."
                    }

                    PdfToolType.WORD_TO_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select a DOCX file first.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val out = withContext(Dispatchers.Default) {
                            OfficeToPdfConverter.docxToPdf(DocxEngine.parse(bytes))
                        }
                        outputPdfs = listOf("${name.substringBeforeLast('.')}.pdf" to out)
                        statusText = "Converted Word document to PDF."
                    }

                    PdfToolType.PPT_TO_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select a PPTX file first.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val out = withContext(Dispatchers.Default) {
                            OfficeToPdfConverter.pptxToPdf(PptxEngine.parse(bytes))
                        }
                        outputPdfs = listOf("${name.substringBeforeLast('.')}.pdf" to out)
                        statusText = "Converted PowerPoint presentation to PDF."
                    }

                    PdfToolType.EXCEL_TO_PDF -> {
                        val (uri, name) = selectedFiles.firstOrNull() ?: error("Select an XLSX or CSV file first.")
                        val bytes = SafFileHelper.readBytes(context, uri)
                        val isCsv = name.endsWith(".csv", ignoreCase = true)
                        val out = withContext(Dispatchers.Default) {
                            val wb = if (isCsv) SpreadsheetEngine.parseCsv(bytes) else SpreadsheetEngine.parseXlsx(bytes)
                            OfficeToPdfConverter.spreadsheetToPdf(wb)
                        }
                        outputPdfs = listOf("${name.substringBeforeLast('.')}.pdf" to out)
                        statusText = "Converted spreadsheet to PDF."
                    }
                }

                if (outputPdfs.isNotEmpty()) {
                    activeOutputIndex = 0
                    savedOutputIndices = emptySet()
                    step = ToolFlowStep.PREVIEW
                    feedback.dismiss()
                }
            } catch (e: Exception) {
                errorText = formatToolError(e, "Operation failed.")
                feedback.showError(errorText!!)
            } finally {
                isBusy = false
            }
        }
    }

    val effectiveTotalPages = totalPdfPageCount.coerceAtLeast(thumbnails.size)

    val splitParts = remember(pageRangeInput, effectiveTotalPages) {
        if (tool == PdfToolType.SPLIT_PDF && effectiveTotalPages > 0) {
            SplitPlanHelper.buildSplitParts(pageRangeInput, effectiveTotalPages)
        } else emptyList()
    }

    val canPreview = when (tool) {
        PdfToolType.MERGE_PDF -> selectedFiles.size >= 2
        PdfToolType.SPLIT_PDF -> primaryPdfBytes != null && splitParts.isNotEmpty()
        PdfToolType.REMOVE_PAGES -> primaryPdfBytes != null && selectedPageIndices.isNotEmpty() && selectedPageIndices.size < effectiveTotalPages
        PdfToolType.EXTRACT_PAGES -> primaryPdfBytes != null && selectedPageIndices.isNotEmpty()
        PdfToolType.ORGANIZE_PDF -> primaryPdfBytes != null && organizeOps.isNotEmpty()
        PdfToolType.PROTECT_PDF -> selectedFiles.isNotEmpty() && passwordInput.isNotEmpty()
        PdfToolType.JPG_TO_PDF -> pickedImages.isNotEmpty()
        PdfToolType.SCAN_TO_PDF -> true
        else -> selectedFiles.isNotEmpty()
    }

    Scaffold(
        snackbarHost = { ActionFeedbackHost(feedback) },
        topBar = {
            TopAppBar(
                title = { Text(tool.title) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (step == ToolFlowStep.PREVIEW && tool != PdfToolType.SCAN_TO_PDF) {
                            step = ToolFlowStep.CONFIGURE
                        } else {
                            onNavigateBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    if (step == ToolFlowStep.CONFIGURE) {
                        FilledTonalButton(
                            enabled = !isBusy,
                            onClick = { openDeviceBrowser() },
                        ) {
                            Icon(
                                imageVector = when (tool) {
                                    PdfToolType.SCAN_TO_PDF -> Icons.Outlined.DocumentScanner
                                    PdfToolType.MERGE_PDF, PdfToolType.JPG_TO_PDF -> Icons.Outlined.Add
                                    else -> Icons.Outlined.FolderOpen
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when (tool) {
                                    PdfToolType.SCAN_TO_PDF -> "Scan"
                                    PdfToolType.MERGE_PDF -> "Browse"
                                    PdfToolType.JPG_TO_PDF -> "Add Images"
                                    else -> "Files"
                                },
                            )
                        }

                        Button(
                            enabled = !isBusy && canPreview,
                            onClick = { generatePreview() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (tool == PdfToolType.SCAN_TO_PDF) "Open Camera Scanner" else "Preview Result")
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = {
                                if (tool == PdfToolType.SCAN_TO_PDF) {
                                    launchDocumentScanner()
                                } else {
                                    step = ToolFlowStep.CONFIGURE
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (tool == PdfToolType.SCAN_TO_PDF) {
                                    Icons.Outlined.DocumentScanner
                                } else {
                                    Icons.AutoMirrored.Outlined.ArrowBack
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (tool == PdfToolType.SCAN_TO_PDF) "Scan Again" else "Edit")
                        }

                        val hasDefaultFolder = !settings.askWhereToSaveEveryTime && settings.defaultSaveFolderUri != null
                        val isMultiPart = outputPdfs.size > 1
                        val currentSaved = activeOutputIndex in savedOutputIndices

                        Button(
                            enabled = !isBusy && outputPdfs.isNotEmpty(),
                            onClick = {
                                if (isMultiPart && hasDefaultFolder) {
                                    saveAllOutputsToDefaultFolder()
                                } else {
                                    saveOutputItem(activeOutputIndex)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (currentSaved) Icons.Outlined.Check else Icons.Outlined.SaveAs,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    isMultiPart && hasDefaultFolder -> "Save All (${outputPdfs.size})"
                                    isMultiPart && currentSaved -> "Saved Part ${activeOutputIndex + 1} (Again)"
                                    isMultiPart -> "Save Part ${activeOutputIndex + 1}"
                                    hasDefaultFolder -> "Save to Folder"
                                    else -> "Save & Open"
                                },
                            )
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Compact 2-Step Guided Indicator
            ToolStepIndicator(
                currentStep = step,
                onTapStep1 = {
                    if (tool != PdfToolType.SCAN_TO_PDF) step = ToolFlowStep.CONFIGURE
                },
                canTapStep2 = outputPdfs.isNotEmpty(),
                onTapStep2 = {
                    if (outputPdfs.isNotEmpty()) step = ToolFlowStep.PREVIEW
                },
            )

            if (isBusy) {
                ocrProgress?.let { (cur, total) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Running OCR: page $cur of $total…", style = MaterialTheme.typography.labelMedium)
                        LinearProgressIndicator(
                            progress = { cur.toFloat() / total.coerceAtLeast(1).toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } ?: LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            errorText?.let { err ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            // Smooth Shared-Axis X transition between Step 1 (Configure) and Step 2 (Preview & Save)
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (!motionEnabled) {
                        fadeIn(ExpressiveMotion.effectsFadeIn(false)) togetherWith
                            fadeOut(ExpressiveMotion.effectsFadeOut(false))
                    } else {
                        val dir = if (targetState == ToolFlowStep.PREVIEW) 1 else -1
                        (slideInHorizontally(ExpressiveMotion.spatialOffset(true)) { dir * it / 4 } +
                            fadeIn(ExpressiveMotion.effectsFadeIn(true))) togetherWith
                            (slideOutHorizontally(ExpressiveMotion.spatialOffset(true)) { -dir * it / 5 } +
                                fadeOut(ExpressiveMotion.effectsFadeOut(true)))
                    }
                },
                modifier = Modifier.weight(1f),
                label = "toolStepTransition",
            ) { activeStep ->
                when (activeStep) {
                    ToolFlowStep.CONFIGURE -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (isSingleFileTool && selectedFiles.isEmpty()) {
                                DocumentPickerPane(
                                    title = "Recent Files",
                                    documents = compatibleRecents,
                                    emptyMessage = "No matching recent files yet. Tap \"Files\" below to browse your device.",
                                    viewMode = settings.filesViewMode,
                                    sortField = settings.fileSortField,
                                    sortAscending = settings.fileSortAscending,
                                    isScanning = isScanning,
                                    multiSelect = false,
                                    selectedOrderMap = emptyMap(),
                                    onToggleViewMode = onToggleViewMode,
                                    onSelectSort = onSelectSort,
                                    onSelectDocument = { doc ->
                                        loadSingleSelectedFile(Uri.parse(doc.uriString), doc.displayName)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                if (isSingleFileTool && selectedFiles.isNotEmpty()) {
                                    val (_, activeName) = selectedFiles.first()
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        tonalElevation = 1.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = activeName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            TextButton(onClick = {
                                                selectedFiles = emptyList()
                                                primaryPdfBytes = null
                                                thumbnails = emptyList()
                                                totalPdfPageCount = 0
                                                organizeOps = emptyList()
                                                selectedPageIndices = emptySet()
                                                selectedFileSizeBytes = 0L
                                                outputPdfs = emptyList()
                                                savedOutputIndices = emptySet()
                                                statusText = null
                                                errorText = null
                                            }) {
                                                Text("Change")
                                            }
                                        }
                                    }
                                }

                                when (tool) {
                                    PdfToolType.MERGE_PDF -> {
                                        val selectedOrderMap = remember(selectedFiles) {
                                            selectedFiles.mapIndexed { idx, pair -> pair.first.toString() to (idx + 1) }.toMap()
                                        }

                                        if (selectedFiles.isNotEmpty()) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Text(
                                                        text = "Selected to Merge (${selectedFiles.size})",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    TextButton(
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                        onClick = {
                                                            selectedFiles = emptyList()
                                                            outputPdfs = emptyList()
                                                            feedback.showInfo("Cleared merge selection")
                                                        },
                                                    ) {
                                                        Text("Clear")
                                                    }
                                                }
                                                LazyRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    itemsIndexed(selectedFiles, key = { idx, item -> "${item.first}_$idx" }) { idx, (_, name) ->
                                                        Surface(
                                                            shape = RoundedCornerShape(12.dp),
                                                            color = MaterialTheme.colorScheme.primaryContainer,
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                                            ) {
                                                                Surface(
                                                                    shape = CircleShape,
                                                                    color = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(20.dp),
                                                                ) {
                                                                    Box(contentAlignment = Alignment.Center) {
                                                                        Text(
                                                                            text = "${idx + 1}",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = MaterialTheme.colorScheme.onPrimary,
                                                                            fontWeight = FontWeight.Bold,
                                                                        )
                                                                    }
                                                                }
                                                                Text(
                                                                    text = name,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.widthIn(max = 150.dp),
                                                                )
                                                                IconButton(
                                                                    onClick = {
                                                                        selectedFiles = selectedFiles.toMutableList().apply { removeAt(idx) }
                                                                        outputPdfs = emptyList()
                                                                    },
                                                                    modifier = Modifier.size(22.dp),
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Outlined.Close,
                                                                        contentDescription = "Remove",
                                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                        modifier = Modifier.size(14.dp),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        DocumentPickerPane(
                                            title = "Recent PDFs",
                                            documents = compatibleRecents,
                                            emptyMessage = "No recent PDFs yet. Tap \"Browse\" below to pick PDFs from your device.",
                                            viewMode = settings.filesViewMode,
                                            sortField = settings.fileSortField,
                                            sortAscending = settings.fileSortAscending,
                                            isScanning = isScanning,
                                            multiSelect = true,
                                            selectedOrderMap = selectedOrderMap,
                                            onToggleViewMode = onToggleViewMode,
                                            onSelectSort = onSelectSort,
                                            onSelectDocument = { doc ->
                                                val uri = Uri.parse(doc.uriString)
                                                val alreadyAdded = doc.uriString in selectedOrderMap
                                                selectedFiles = if (alreadyAdded) {
                                                    selectedFiles.filterNot { it.first.toString() == doc.uriString }
                                                } else {
                                                    selectedFiles + (uri to doc.displayName)
                                                }
                                                outputPdfs = emptyList()
                                                errorText = null
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    PdfToolType.JPG_TO_PDF -> {
                                        ConversionPagePreviewCard(
                                            pageSize = pageSizeOption,
                                            marginOption = settings.defaultImageMargin,
                                            qualityPercent = compressionQualityPercent,
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            PageSizeOption.entries.forEach { opt ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .clickable { pageSizeOption = opt }
                                                        .padding(end = 8.dp),
                                                ) {
                                                    RadioButton(selected = pageSizeOption == opt, onClick = { pageSizeOption = opt })
                                                    Text(opt.label, style = MaterialTheme.typography.bodyMedium)
                                                }
                                            }
                                        }
                                        SelectedImagesPane(
                                            images = pickedImages,
                                            viewMode = settings.filesViewMode,
                                            sortField = imageSortField,
                                            sortAscending = imageSortAscending,
                                            onToggleViewMode = onToggleViewMode,
                                            onSelectSort = { field, asc ->
                                                imageSortField = field
                                                imageSortAscending = asc
                                                syncPickedImages(PickedImageSorter.sort(pickedImages, field, asc))
                                                feedback.showInfo("Sorted images by ${field.label}")
                                            },
                                            onMoveImage = { from, to ->
                                                if (from in pickedImages.indices && to in pickedImages.indices) {
                                                    val mutable = pickedImages.toMutableList()
                                                    val moved = mutable.removeAt(from)
                                                    mutable.add(to, moved)
                                                    syncPickedImages(mutable)
                                                }
                                            },
                                            onRemoveImage = { target ->
                                                syncPickedImages(
                                                    pickedImages.filterNot {
                                                        it.uriString == target.uriString && it.addedOrder == target.addedOrder
                                                    },
                                                )
                                                feedback.showDeleted("Removed ${target.displayName}")
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    PdfToolType.SPLIT_PDF -> {
                                        if (thumbnails.isNotEmpty()) {
                                            val pagePartMap = remember(splitParts) { SplitPlanHelper.pageToPartMap(splitParts) }
                                            val cutAfterSet = remember(splitParts, effectiveTotalPages) {
                                                SplitPlanHelper.cutAfterPages(splitParts, effectiveTotalPages)
                                            }

                                            // Quick split presets
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                val halfExpr = SplitPlanHelper.splitInHalfExpression(effectiveTotalPages)
                                                val everyExpr = SplitPlanHelper.splitEveryPageExpression(effectiveTotalPages)
                                                val every2Expr = SplitPlanHelper.splitEveryNPagesExpression(effectiveTotalPages, 2)

                                                FilterChip(
                                                    selected = pageRangeInput.trim() == halfExpr,
                                                    onClick = { pageRangeInput = halfExpr },
                                                    label = { Text("Split in half") },
                                                )
                                                FilterChip(
                                                    selected = pageRangeInput.trim() == everyExpr,
                                                    onClick = { pageRangeInput = everyExpr },
                                                    label = { Text("Every page") },
                                                )
                                                if (effectiveTotalPages > 2) {
                                                    FilterChip(
                                                        selected = pageRangeInput.trim() == every2Expr,
                                                        onClick = { pageRangeInput = every2Expr },
                                                        label = { Text("Every 2 pages") },
                                                    )
                                                }
                                            }

                                            OutlinedTextField(
                                                value = pageRangeInput,
                                                onValueChange = { pageRangeInput = it },
                                                label = { Text("Page ranges ($effectiveTotalPages pages total)") },
                                                placeholder = { Text("e.g. 1-3, 4-6") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )

                                            // Color-coded Part summary pills
                                            if (splitParts.isNotEmpty()) {
                                                LazyRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    items(splitParts, key = { "${it.partIndex}_${it.label}" }) { part ->
                                                        val partColor = SplitPartColors[part.partIndex % SplitPartColors.size]
                                                        Surface(
                                                            shape = RoundedCornerShape(10.dp),
                                                            color = partColor.copy(alpha = 0.14f),
                                                            modifier = Modifier.border(
                                                                1.dp,
                                                                partColor.copy(alpha = 0.45f),
                                                                RoundedCornerShape(10.dp),
                                                            ),
                                                        ) {
                                                            Text(
                                                                text = "Part ${part.partIndex + 1}: ${part.label} (${part.pageCount}p)",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = partColor,
                                                                fontWeight = FontWeight.SemiBold,
                                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Text(
                                                text = "Tap any page thumbnail to toggle a split cut after it",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )

                                            // Color-coded visual Split preview grid
                                            LazyVerticalGrid(
                                                columns = GridCells.Adaptive(minSize = 112.dp),
                                                contentPadding = PaddingValues(bottom = 12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                itemsIndexed(thumbnails) { idx, bmp ->
                                                    val assignedPart = pagePartMap[idx]
                                                    val hasCutAfter = idx in cutAfterSet
                                                    val partColor = assignedPart?.let {
                                                        SplitPartColors[it % SplitPartColors.size]
                                                    } ?: MaterialTheme.colorScheme.outlineVariant

                                                    Card(
                                                        shape = RoundedCornerShape(12.dp),
                                                        colors = CardDefaults.cardColors(
                                                            containerColor = if (assignedPart != null) {
                                                                partColor.copy(alpha = 0.08f)
                                                            } else {
                                                                MaterialTheme.colorScheme.surfaceContainerLow
                                                            },
                                                        ),
                                                        modifier = Modifier
                                                            .alpha(if (assignedPart != null) 1f else 0.45f)
                                                            .border(
                                                                width = if (assignedPart != null) 2.dp else 0.5.dp,
                                                                color = partColor,
                                                                shape = RoundedCornerShape(12.dp),
                                                            )
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .clickable(enabled = idx < effectiveTotalPages - 1) {
                                                                pageRangeInput = SplitPlanHelper.toggleCutAfterPage(
                                                                    currentExpression = pageRangeInput,
                                                                    cutAfterZeroBasedPage = idx,
                                                                    totalPages = effectiveTotalPages,
                                                                )
                                                            },
                                                    ) {
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier.padding(6.dp),
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .aspectRatio(0.75f),
                                                            ) {
                                                                Image(
                                                                    bitmap = bmp.asImageBitmap(),
                                                                    contentDescription = "Page ${idx + 1}",
                                                                    contentScale = ContentScale.Fit,
                                                                    modifier = Modifier
                                                                        .fillMaxSize()
                                                                        .clip(RoundedCornerShape(6.dp))
                                                                        .background(Color.White),
                                                                )
                                                                // Top-left Part badge
                                                                Surface(
                                                                    shape = RoundedCornerShape(6.dp),
                                                                    color = if (assignedPart != null) partColor else MaterialTheme.colorScheme.surfaceVariant,
                                                                    modifier = Modifier
                                                                        .align(Alignment.TopStart)
                                                                        .padding(4.dp),
                                                                ) {
                                                                    Text(
                                                                        text = if (assignedPart != null) "Part ${assignedPart + 1}" else "Skip",
                                                                        color = if (assignedPart != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                                    )
                                                                }
                                                                // Bottom-right scissors cut indicator
                                                                if (hasCutAfter) {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(8.dp),
                                                                        color = MaterialTheme.colorScheme.errorContainer,
                                                                        modifier = Modifier
                                                                            .align(Alignment.BottomEnd)
                                                                            .padding(4.dp),
                                                                    ) {
                                                                        Row(
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                                        ) {
                                                                            Icon(
                                                                                imageVector = Icons.Outlined.ContentCut,
                                                                                contentDescription = "Split after page ${idx + 1}",
                                                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                                                modifier = Modifier.size(12.dp),
                                                                            )
                                                                            Spacer(Modifier.width(2.dp))
                                                                            Text(
                                                                                text = "Cut",
                                                                                fontSize = 9.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            Spacer(Modifier.height(4.dp))
                                                            Text(
                                                                text = "Page ${idx + 1}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Medium,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    PdfToolType.PROTECT_PDF, PdfToolType.UNLOCK_PDF -> {
                                        OutlinedTextField(
                                            value = passwordInput,
                                            onValueChange = { passwordInput = it },
                                            label = {
                                                Text(if (tool == PdfToolType.PROTECT_PDF) "New PDF Password" else "Current PDF Password")
                                            },
                                            visualTransformation = PasswordVisualTransformation(),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }

                                    PdfToolType.WATERMARK_PDF -> {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .verticalScroll(rememberScrollState())
                                                .padding(bottom = 12.dp),
                                        ) {
                                            WatermarkPreviewCard(config = watermarkConfig)

                                            OutlinedTextField(
                                                value = watermarkConfig.text,
                                                onValueChange = { watermarkConfig = watermarkConfig.copy(text = it) },
                                                label = { Text("Custom Watermark Text") },
                                                placeholder = { Text("e.g. CONFIDENTIAL, DRAFT, DO NOT COPY") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )

                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                listOf("CONFIDENTIAL", "DRAFT", "COPY", "INTERNAL").forEach { preset ->
                                                    FilterChip(
                                                        selected = watermarkConfig.text.equals(preset, ignoreCase = true),
                                                        onClick = { watermarkConfig = watermarkConfig.copy(text = preset) },
                                                        label = { Text(preset) },
                                                    )
                                                }
                                            }

                                            Text("Placement", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                WatermarkPosition.entries.forEach { pos ->
                                                    FilterChip(
                                                        selected = watermarkConfig.position == pos,
                                                        onClick = { watermarkConfig = watermarkConfig.copy(position = pos) },
                                                        label = { Text(pos.label) },
                                                    )
                                                }
                                            }

                                            Text("Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                WatermarkColors.forEach { argb ->
                                                    val selected = watermarkConfig.colorArgb == argb
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(argb))
                                                            .border(
                                                                width = if (selected) 2.5.dp else 1.dp,
                                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                                shape = CircleShape,
                                                            )
                                                            .clickable { watermarkConfig = watermarkConfig.copy(colorArgb = argb) },
                                                    )
                                                }
                                            }

                                            Column {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text("Opacity", style = MaterialTheme.typography.labelMedium)
                                                    Text("${(watermarkConfig.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                                                }
                                                Slider(
                                                    value = watermarkConfig.opacity,
                                                    onValueChange = { watermarkConfig = watermarkConfig.copy(opacity = it) },
                                                    valueRange = 0.10f..0.85f,
                                                )
                                            }

                                            Column {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text("Text Size", style = MaterialTheme.typography.labelMedium)
                                                    Text("${(watermarkConfig.fontSizeScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                                                }
                                                Slider(
                                                    value = watermarkConfig.fontSizeScale,
                                                    onValueChange = { watermarkConfig = watermarkConfig.copy(fontSizeScale = it) },
                                                    valueRange = 0.6f..1.6f,
                                                )
                                            }

                                            if (watermarkConfig.position == WatermarkPosition.DIAGONAL_CENTER ||
                                                watermarkConfig.position == WatermarkPosition.TILED
                                            ) {
                                                Column {
                                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text("Rotation Angle", style = MaterialTheme.typography.labelMedium)
                                                        Text("${watermarkConfig.rotationDegrees.roundToInt()}°", style = MaterialTheme.typography.labelMedium)
                                                    }
                                                    Slider(
                                                        value = watermarkConfig.rotationDegrees,
                                                        onValueChange = { watermarkConfig = watermarkConfig.copy(rotationDegrees = it) },
                                                        valueRange = -60f..60f,
                                                    )
                                                }
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text("Add bottom page numbers (1 / N)", modifier = Modifier.weight(1f))
                                                Switch(
                                                    checked = watermarkConfig.addPageNumbers,
                                                    onCheckedChange = { watermarkConfig = watermarkConfig.copy(addPageNumbers = it) },
                                                )
                                            }
                                        }
                                    }

                                    PdfToolType.COMPRESS_PDF -> {
                                        val sampleBytes = if (selectedFileSizeBytes > 0L) selectedFileSizeBytes else 10L * 1024L * 1024L
                                        val sampleLabel = if (selectedFileSizeBytes > 0L) {
                                            selectedFiles.firstOrNull()?.second ?: "Estimated size"
                                        } else {
                                            "Estimated (10 MB sample)"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            tonalElevation = 1.dp,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            CompressionSliderCard(
                                                qualityPercent = compressionQualityPercent,
                                                onQualityChange = { compressionQualityPercent = it },
                                                sampleOriginalSizeBytes = sampleBytes,
                                                sampleLabel = sampleLabel,
                                                modifier = Modifier.padding(14.dp),
                                            )
                                        }
                                    }

                                    PdfToolType.REMOVE_PAGES, PdfToolType.EXTRACT_PAGES -> {
                                        if (thumbnails.isNotEmpty()) {
                                            Text(
                                                text = if (tool == PdfToolType.REMOVE_PAGES) {
                                                    "Tap pages to remove (${selectedPageIndices.size} selected)"
                                                } else {
                                                    "Tap pages to extract (${selectedPageIndices.size} selected)"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                            LazyVerticalGrid(
                                                columns = GridCells.Adaptive(minSize = 112.dp),
                                                contentPadding = PaddingValues(bottom = 12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                itemsIndexed(thumbnails) { idx, bmp ->
                                                    val isSelected = idx in selectedPageIndices
                                                    Card(
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .border(
                                                                width = if (isSelected) 2.5.dp else 0.5.dp,
                                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                                shape = RoundedCornerShape(10.dp),
                                                            )
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable {
                                                                selectedPageIndices = if (isSelected) {
                                                                    selectedPageIndices - idx
                                                                } else {
                                                                    selectedPageIndices + idx
                                                                }
                                                            },
                                                    ) {
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier.padding(6.dp),
                                                        ) {
                                                            Image(
                                                                bitmap = bmp.asImageBitmap(),
                                                                contentDescription = "Page ${idx + 1}",
                                                                contentScale = ContentScale.Fit,
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .aspectRatio(0.75f),
                                                            )
                                                            Spacer(Modifier.height(4.dp))
                                                            Text("Page ${idx + 1}", style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    PdfToolType.ORGANIZE_PDF -> {
                                        if (thumbnails.isNotEmpty()) {
                                            DraggablePdfPagesGrid(
                                                pageOps = organizeOps,
                                                thumbnails = thumbnails,
                                                onUpdateOps = { organizeOps = it },
                                                onActionMessage = { msg ->
                                                    if (msg.startsWith("Removed")) feedback.showDeleted(msg)
                                                    else feedback.showInfo(msg)
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }

                                    else -> {
                                        // Ready card for Repair, OCR, Word/Excel/PPT -> PDF once file is selected
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "Ready to process. Tap \"Preview Result\" below to inspect the final PDF before saving.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ToolFlowStep.PREVIEW -> {
                        PdfOutputPreviewPane(
                            outputs = outputPdfs,
                            activeOutputIndex = activeOutputIndex,
                            onSelectOutputIndex = { activeOutputIndex = it },
                            statusSummary = statusText,
                            isPasswordProtectedOutput = tool == PdfToolType.PROTECT_PDF,
                            ocrExtractedText = ocrExtractedText,
                            onCopyOcrText = { text ->
                                clipboard.setText(AnnotatedString(text))
                                feedback.showSaved("Copied text to clipboard")
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolStepIndicator(
    currentStep: ToolFlowStep,
    onTapStep1: () -> Unit,
    canTapStep2: Boolean,
    onTapStep2: () -> Unit,
) {
    val isStep2 = currentStep == ToolFlowStep.PREVIEW
    val step1Bg by animateColorAsState(
        targetValue = if (!isStep2) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "step1Bg",
    )
    val step2Bg by animateColorAsState(
        targetValue = if (isStep2) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "step2Bg",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = step1Bg,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onTapStep1),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isStep2) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp),
                            )
                        } else {
                            Text(
                                text = "1",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Configure",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (!isStep2) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (!isStep2) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp),
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = step2Bg,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = canTapStep2, onClick = onTapStep2),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isStep2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.size(18.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "2",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isStep2) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Preview & Save",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isStep2) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isStep2) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
