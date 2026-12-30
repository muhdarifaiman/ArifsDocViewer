package com.arifsdocviewer.desktop.ui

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.BrandingWatermark
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.engine.docx.DocxEngine
import com.arifsdocviewer.app.engine.pdf.CompressionLevel
import com.arifsdocviewer.app.engine.pdf.ImageMarginOption
import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import com.arifsdocviewer.app.engine.pdf.SplitPlanHelper
import com.arifsdocviewer.app.engine.pdf.WatermarkConfig
import com.arifsdocviewer.app.engine.pdf.WatermarkPosition
import com.arifsdocviewer.app.engine.pptx.PptxEngine
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetEngine
import com.arifsdocviewer.desktop.data.DesktopFileHelper
import com.arifsdocviewer.desktop.data.DesktopSettings
import com.arifsdocviewer.desktop.engine.DesktopPdfEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class DesktopPdfTool(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    MERGE_PDF("Merge PDF", "Combine 2+ PDFs into one", Icons.Outlined.Merge),
    SPLIT_PDF("Split PDF", "Split into multiple PDFs by page ranges", Icons.Outlined.ContentCut),
    REMOVE_PAGES("Remove Pages", "Delete selected pages from a PDF", Icons.Outlined.DeleteSweep),
    EXTRACT_PAGES("Extract Pages", "Save selected pages into a new PDF", Icons.Outlined.AutoAwesome),
    ORGANIZE_PDF("Organize Pages", "Reorder or rotate PDF pages", Icons.Outlined.GridView),
    COMPRESS_PDF("Compress PDF", "Reduce PDF file size offline", Icons.Outlined.Compress),
    JPG_TO_PDF("Images to PDF", "Convert PNG / JPG into PDF", Icons.Outlined.Image),
    WATERMARK_PDF("Watermark & Numbers", "Stamp custom text & page numbers", Icons.AutoMirrored.Outlined.BrandingWatermark),
    PROTECT_PDF("Protect PDF", "Encrypt PDF with a password", Icons.Outlined.Lock),
    UNLOCK_PDF("Unlock PDF", "Remove password protection", Icons.Outlined.LockOpen),
    WORD_TO_PDF("Word to PDF", "Convert .docx to PDF", Icons.Outlined.Description),
    EXCEL_TO_PDF("Excel to PDF", "Convert .xlsx / .csv to PDF", Icons.Outlined.TableChart),
    PPT_TO_PDF("PowerPoint to PDF", "Convert .pptx to PDF", Icons.Outlined.Slideshow),
}

@Composable
fun DesktopToolsGrid(
    onSelectTool: (DesktopPdfTool) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(210.dp),
        contentPadding = PaddingValues(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        items(DesktopPdfTool.entries) { tool ->
            Card(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectTool(tool) },
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(tool.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(tool.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(tool.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopToolFlowScreen(
    tool: DesktopPdfTool,
    recentDocs: List<RecentDocument>,
    settings: DesktopSettings,
    initialSelectedFiles: List<File> = emptyList(),
    onOpenGeneratedPdf: (File) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var selectedFiles by remember { mutableStateOf(initialSelectedFiles) }
    var imageFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var primaryPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var thumbnails by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var selectedPages by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var pageOps by remember { mutableStateOf<List<PageOperation>>(emptyList()) }

    var splitRanges by remember { mutableStateOf("1-2") }
    var compressionQuality by remember { mutableIntStateOf(settings.compressionQualityPercent) }
    var pageSize by remember { mutableStateOf(settings.defaultPageSize) }
    var imageMargin by remember { mutableStateOf(settings.defaultImageMargin) }
    var watermarkConfig by remember { mutableStateOf(WatermarkConfig()) }
    var password by remember { mutableStateOf("") }

    var isBusy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var stepPreview by remember { mutableStateOf(false) }
    var outputs by remember { mutableStateOf<List<Pair<String, ByteArray>>>(emptyList()) }
    var activeOutputIdx by remember { mutableIntStateOf(0) }
    var previewThumbs by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }

    val matchingDocs = remember(recentDocs, tool) {
        recentDocs.filter { doc ->
            when (tool) {
                DesktopPdfTool.WORD_TO_PDF -> doc.type == DocumentType.DOCX
                DesktopPdfTool.PPT_TO_PDF -> doc.type == DocumentType.PPTX
                DesktopPdfTool.EXCEL_TO_PDF -> doc.type == DocumentType.XLSX || doc.type == DocumentType.CSV
                DesktopPdfTool.JPG_TO_PDF -> false
                else -> doc.type == DocumentType.PDF
            }
        }
    }

    fun loadPrimaryPdf(file: File) {
        errorText = null
        if (tool in setOf(DesktopPdfTool.SPLIT_PDF, DesktopPdfTool.REMOVE_PAGES, DesktopPdfTool.EXTRACT_PAGES, DesktopPdfTool.ORGANIZE_PDF)) {
            primaryPdfBytes = null
            thumbnails = emptyList()
            pageOps = emptyList()
            selectedPages = emptySet()
            selectedFiles = emptyList()
            scope.launch {
                isBusy = true
                try {
                    val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                    val thumbs = DesktopPdfEngine.renderThumbnails(bytes)
                    selectedFiles = listOf(file)
                    primaryPdfBytes = bytes
                    thumbnails = thumbs
                    pageOps = thumbs.indices.map { PageOperation(it) }
                    selectedPages = emptySet()
                    splitRanges = SplitPlanHelper.splitInHalfExpression(thumbs.size)
                } catch (e: Exception) {
                    errorText = e.message ?: "Failed to read PDF."
                } finally {
                    isBusy = false
                }
            }
        } else {
            selectedFiles = listOf(file)
        }
    }

    LaunchedEffect(initialSelectedFiles) {
        if (initialSelectedFiles.isNotEmpty()) {
            when (tool) {
                DesktopPdfTool.JPG_TO_PDF -> imageFiles = initialSelectedFiles
                DesktopPdfTool.MERGE_PDF -> selectedFiles = initialSelectedFiles
                else -> if (initialSelectedFiles.size == 1) loadPrimaryPdf(initialSelectedFiles.first())
            }
        }
    }

    LaunchedEffect(stepPreview, activeOutputIdx, outputs) {
        if (!stepPreview) return@LaunchedEffect
        val item = outputs.getOrNull(activeOutputIdx) ?: return@LaunchedEffect
        if (tool == DesktopPdfTool.PROTECT_PDF) {
            previewThumbs = emptyList()
            return@LaunchedEffect
        }
        previewThumbs = runCatching { DesktopPdfEngine.renderThumbnails(item.second, dpi = 72f, maxPages = 40) }.getOrDefault(emptyList())
    }

    fun runPreview() {
        scope.launch {
            isBusy = true
            errorText = null
            try {
                outputs = when (tool) {
                    DesktopPdfTool.MERGE_PDF -> {
                        val out = DesktopPdfEngine.mergePdfs(selectedFiles)
                        listOf("merged_${selectedFiles.first().nameWithoutExtension}.pdf" to out)
                    }
                    DesktopPdfTool.SPLIT_PDF -> {
                        val bytes = primaryPdfBytes ?: error("Choose a PDF first.")
                        withContext(Dispatchers.Default) { DesktopPdfEngine.splitPdf(bytes, splitRanges) }
                    }
                    DesktopPdfTool.REMOVE_PAGES -> {
                        val bytes = primaryPdfBytes ?: error("Choose a PDF first.")
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.removePages(bytes, selectedPages) }
                        listOf("trimmed_${selectedFiles.first().name}" to out)
                    }
                    DesktopPdfTool.EXTRACT_PAGES -> {
                        val bytes = primaryPdfBytes ?: error("Choose a PDF first.")
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.extractPages(bytes, selectedPages) }
                        listOf("extracted_${selectedFiles.first().name}" to out)
                    }
                    DesktopPdfTool.ORGANIZE_PDF -> {
                        val bytes = primaryPdfBytes ?: error("Choose a PDF first.")
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.organizePages(bytes, pageOps) }
                        listOf("organized_${selectedFiles.first().name}" to out)
                    }
                    DesktopPdfTool.COMPRESS_PDF -> {
                        val file = selectedFiles.firstOrNull() ?: error("Choose a PDF first.")
                        val res = withContext(Dispatchers.Default) {
                            DesktopPdfEngine.compressPdfWithQuality(file.readBytes(), compressionQuality)
                        }
                        listOf("compressed_${file.name}" to res.bytes)
                    }
                    DesktopPdfTool.JPG_TO_PDF -> {
                        val out = DesktopPdfEngine.imagesToPdf(imageFiles, pageSize, imageMargin, compressionQuality)
                        listOf("images_to_pdf.pdf" to out)
                    }
                    DesktopPdfTool.WATERMARK_PDF -> {
                        val file = selectedFiles.firstOrNull() ?: error("Choose a PDF first.")
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.addWatermark(file.readBytes(), watermarkConfig) }
                        listOf("watermarked_${file.name}" to out)
                    }
                    DesktopPdfTool.PROTECT_PDF -> {
                        val file = selectedFiles.firstOrNull() ?: error("Choose a PDF first.")
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.protectPdf(file.readBytes(), password) }
                        listOf("protected_${file.name}" to out)
                    }
                    DesktopPdfTool.UNLOCK_PDF -> {
                        val file = selectedFiles.firstOrNull() ?: error("Choose a PDF first.")
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.unlockPdf(file.readBytes(), password) }
                        listOf("unlocked_${file.name}" to out)
                    }
                    DesktopPdfTool.WORD_TO_PDF -> {
                        val file = selectedFiles.firstOrNull() ?: error("Choose a Word file first.")
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.docxToPdf(DocxEngine.parse(file.readBytes())) }
                        listOf("${file.nameWithoutExtension}.pdf" to out)
                    }
                    DesktopPdfTool.EXCEL_TO_PDF -> {
                        val file = selectedFiles.firstOrNull() ?: error("Choose a Spreadsheet first.")
                        val isCsv = file.extension.equals("csv", ignoreCase = true)
                        val wb = withContext(Dispatchers.Default) {
                            if (isCsv) SpreadsheetEngine.parseCsv(file.readBytes()) else SpreadsheetEngine.parseXlsx(file.readBytes())
                        }
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.spreadsheetToPdf(wb) }
                        listOf("${file.nameWithoutExtension}.pdf" to out)
                    }
                    DesktopPdfTool.PPT_TO_PDF -> {
                        val file = selectedFiles.firstOrNull() ?: error("Choose a PowerPoint file first.")
                        val out = withContext(Dispatchers.Default) { DesktopPdfEngine.pptxToPdf(PptxEngine.parse(file.readBytes())) }
                        listOf("${file.nameWithoutExtension}.pdf" to out)
                    }
                }
                activeOutputIdx = 0
                stepPreview = true
            } catch (e: Exception) {
                errorText = e.message ?: "Operation failed."
            } finally {
                isBusy = false
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(if (stepPreview) "${tool.title} — Preview" else tool.title) },
                navigationIcon = {
                    IconButton(onClick = { if (stepPreview) stepPreview = false else onNavigateBack() }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DesktopToolStepHeader(
                step = if (stepPreview) 2 else 1,
                step1Label = "Pick File & Options",
                step2Label = "Preview & Save",
                motionEnabled = settings.motionEnabled,
            )
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            errorText?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (stepPreview) {
                var savedIndices by remember(outputs) { mutableStateOf<Set<Int>>(emptySet()) }
                val item = outputs.getOrNull(activeOutputIdx)
                if (outputs.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(outputs) { idx, pair ->
                            FilterChip(
                                selected = activeOutputIdx == idx,
                                onClick = { activeOutputIdx = idx },
                                leadingIcon = if (idx in savedIndices) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null) }
                                } else null,
                                label = { Text(pair.first) },
                            )
                        }
                    }
                }
                if (item != null) {
                    Text("${item.first} • ${DesktopFileHelper.formatFileSize(item.second.size.toLong())}", fontWeight = FontWeight.SemiBold)
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (tool == DesktopPdfTool.PROTECT_PDF) {
                            Text("Password-protected PDF ready to save.", modifier = Modifier.align(Alignment.Center))
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(180.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                itemsIndexed(previewThumbs) { idx, bmp ->
                                    Card {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                                            Image(bmp, null, modifier = Modifier.fillMaxWidth().aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1)))
                                            Text("Page ${idx + 1}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { stepPreview = false }, modifier = Modifier.weight(1f)) {
                            Text("Back to Options")
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    val dest = DesktopFileHelper.pickSaveFile(item.first, "Save Output PDF") ?: return@launch
                                    try {
                                        withContext(Dispatchers.IO) { dest.writeBytes(item.second) }
                                        savedIndices = savedIndices + activeOutputIdx
                                        if (outputs.size <= 1) {
                                            onOpenGeneratedPdf(dest)
                                        } else {
                                            snackbar.showSnackbar("Saved ${dest.name} (${savedIndices.size}/${outputs.size})")
                                        }
                                    } catch (e: Exception) {
                                        errorText = e.message ?: "Failed to save ${dest.name}."
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.SaveAs, null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (activeOutputIdx in savedIndices) "Save Again" else "Save PDF")
                        }
                        if (outputs.size > 1) {
                            OutlinedButton(onClick = onNavigateBack, modifier = Modifier.weight(1f)) {
                                Text("Done")
                            }
                        }
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                ) {
                    if (tool == DesktopPdfTool.JPG_TO_PDF) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = {
                                scope.launch {
                                    val picked = DesktopFileHelper.pickOpenMultipleFiles("Select Images", setOf("jpg", "jpeg", "png"))
                                    if (picked.isNotEmpty()) imageFiles = imageFiles + picked
                                }
                            }) {
                                Icon(Icons.Outlined.FolderOpen, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Choose Images (${imageFiles.size} selected)")
                            }
                            if (imageFiles.isNotEmpty()) {
                                TextButton(onClick = { imageFiles = emptyList() }) {
                                    Text("Clear")
                                }
                            }
                        }
                        if (imageFiles.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                imageFiles.forEachIndexed { idx, imgFile ->
                                    Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                "${idx + 1}. ${imgFile.name}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                enabled = idx > 0,
                                                onClick = {
                                                    val m = imageFiles.toMutableList()
                                                    m.add(idx - 1, m.removeAt(idx))
                                                    imageFiles = m
                                                },
                                            ) { Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Move Up") }
                                            IconButton(
                                                enabled = idx < imageFiles.lastIndex,
                                                onClick = {
                                                    val m = imageFiles.toMutableList()
                                                    m.add(idx + 1, m.removeAt(idx))
                                                    imageFiles = m
                                                },
                                            ) { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Move Down") }
                                            IconButton(
                                                onClick = { imageFiles = imageFiles.toMutableList().apply { removeAt(idx) } },
                                            ) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove") }
                                        }
                                    }
                                }
                            }
                        }
                        DesktopConversionPagePreviewCard(
                            pageSize = pageSize,
                            marginOption = imageMargin,
                            qualityPercent = settings.compressionQualityPercent,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PageSizeOption.entries.forEach { opt ->
                                FilterChip(selected = pageSize == opt, onClick = { pageSize = opt }, label = { Text(opt.label) })
                            }
                        }
                        if (pageSize != PageSizeOption.FIT_IMAGE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ImageMarginOption.entries.forEach { m ->
                                    FilterChip(selected = imageMargin == m, onClick = { imageMargin = m }, label = { Text(m.label) })
                                }
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = {
                                scope.launch {
                                    val exts = when (tool) {
                                        DesktopPdfTool.WORD_TO_PDF -> setOf("docx")
                                        DesktopPdfTool.PPT_TO_PDF -> setOf("pptx")
                                        DesktopPdfTool.EXCEL_TO_PDF -> setOf("xlsx", "csv")
                                        else -> setOf("pdf")
                                    }
                                    if (tool == DesktopPdfTool.MERGE_PDF) {
                                        val files = DesktopFileHelper.pickOpenMultipleFiles("Select PDFs to Merge", exts)
                                        if (files.isNotEmpty()) selectedFiles = selectedFiles + files
                                    } else {
                                        DesktopFileHelper.pickOpenFile("Select File", exts)?.let(::loadPrimaryPdf)
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.FolderOpen, null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (tool == DesktopPdfTool.MERGE_PDF) "Add PDF Files" else "Browse File")
                            }
                            if (tool == DesktopPdfTool.MERGE_PDF && selectedFiles.isNotEmpty()) {
                                TextButton(onClick = { selectedFiles = emptyList() }) {
                                    Text("Clear")
                                }
                            } else if (selectedFiles.isNotEmpty()) {
                                Text(
                                    selectedFiles.joinToString(", ") { it.name },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (tool == DesktopPdfTool.MERGE_PDF && selectedFiles.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                selectedFiles.forEachIndexed { idx, pdfFile ->
                                    Surface(shape = RoundedCornerShape(8.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                "${idx + 1}. ${pdfFile.name}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                enabled = idx > 0,
                                                onClick = {
                                                    val m = selectedFiles.toMutableList()
                                                    m.add(idx - 1, m.removeAt(idx))
                                                    selectedFiles = m
                                                },
                                            ) { Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Move Up") }
                                            IconButton(
                                                enabled = idx < selectedFiles.lastIndex,
                                                onClick = {
                                                    val m = selectedFiles.toMutableList()
                                                    m.add(idx + 1, m.removeAt(idx))
                                                    selectedFiles = m
                                                },
                                            ) { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Move Down") }
                                            IconButton(
                                                onClick = { selectedFiles = selectedFiles.toMutableList().apply { removeAt(idx) } },
                                            ) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove") }
                                        }
                                    }
                                }
                            }
                        }

                        if (selectedFiles.isEmpty() && matchingDocs.isNotEmpty()) {
                            Text("Or pick from recent files:", style = MaterialTheme.typography.labelLarge)
                            matchingDocs.take(8).forEach { doc ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val f = File(doc.uriString)
                                            if (tool == DesktopPdfTool.MERGE_PDF) selectedFiles = selectedFiles + f else loadPrimaryPdf(f)
                                        },
                                ) {
                                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(doc.displayName, fontWeight = FontWeight.Medium)
                                        Text(DesktopFileHelper.formatFileSize(doc.sizeBytes), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        when (tool) {
                            DesktopPdfTool.SPLIT_PDF -> {
                                OutlinedTextField(
                                    value = splitRanges,
                                    onValueChange = { splitRanges = it },
                                    label = { Text("Split Ranges (e.g. 1-3, 4-6)") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            DesktopPdfTool.REMOVE_PAGES, DesktopPdfTool.EXTRACT_PAGES -> {
                                if (thumbnails.isNotEmpty()) {
                                    Text("Click pages to select (${selectedPages.size} selected):")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        itemsIndexed(thumbnails) { idx, bmp ->
                                            val sel = idx in selectedPages
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .width(96.dp)
                                                    .border(if (sel) 2.5.dp else 0.5.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        selectedPages = if (sel) selectedPages - idx else selectedPages + idx
                                                    },
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(4.dp)) {
                                                    Image(bmp, null, modifier = Modifier.fillMaxWidth().aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1)))
                                                    Text("p.${idx + 1}", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            DesktopPdfTool.ORGANIZE_PDF -> {
                                if (thumbnails.isNotEmpty()) {
                                    Text("Reorder, rotate, or remove pages (${pageOps.size} pages):")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        itemsIndexed(pageOps) { idx, op ->
                                            val bmp = thumbnails.getOrNull(op.originalIndex)
                                            Card(
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.width(140.dp),
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(6.dp),
                                                ) {
                                                    if (bmp != null) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(140.dp),
                                                        ) {
                                                            Image(
                                                                bmp,
                                                                contentDescription = null,
                                                                contentScale = ContentScale.Fit,
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .graphicsLayer { rotationZ = op.extraRotationDegrees.toFloat() },
                                                            )
                                                        }
                                                    }
                                                    val rotText = if (op.extraRotationDegrees != 0) " (${op.extraRotationDegrees}°)" else ""
                                                    Text("p.${op.originalIndex + 1}$rotText", style = MaterialTheme.typography.labelSmall)
                                                    Row(
                                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    ) {
                                                        IconButton(
                                                            enabled = idx > 0,
                                                            onClick = {
                                                                val mutable = pageOps.toMutableList()
                                                                val item = mutable.removeAt(idx)
                                                                mutable.add(idx - 1, item)
                                                                pageOps = mutable
                                                            },
                                                        ) {
                                                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Move Left")
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                val mutable = pageOps.toMutableList()
                                                                mutable[idx] = op.copy(extraRotationDegrees = (op.extraRotationDegrees + 90) % 360)
                                                                pageOps = mutable
                                                            },
                                                        ) {
                                                            Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = "Rotate 90°")
                                                        }
                                                        IconButton(
                                                            enabled = pageOps.size > 1,
                                                            onClick = {
                                                                val mutable = pageOps.toMutableList()
                                                                mutable.removeAt(idx)
                                                                pageOps = mutable
                                                            },
                                                        ) {
                                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove Page")
                                                        }
                                                        IconButton(
                                                            enabled = idx < pageOps.lastIndex,
                                                            onClick = {
                                                                val mutable = pageOps.toMutableList()
                                                                val item = mutable.removeAt(idx)
                                                                mutable.add(idx + 1, item)
                                                                pageOps = mutable
                                                            },
                                                        ) {
                                                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Move Right")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            DesktopPdfTool.COMPRESS_PDF -> {
                                val origSize = selectedFiles.firstOrNull()?.length()?.coerceAtLeast(1L) ?: (10L * 1024L * 1024L)
                                DesktopCompressionSliderCard(
                                    qualityPercent = compressionQuality,
                                    onQualityChange = { compressionQuality = it },
                                    sampleOriginalSizeBytes = origSize,
                                    sampleLabel = if (selectedFiles.isNotEmpty()) "Estimated output" else "Estimated (10 MB sample)",
                                )
                            }
                            DesktopPdfTool.WATERMARK_PDF -> {
                                OutlinedTextField(
                                    value = watermarkConfig.text,
                                    onValueChange = { watermarkConfig = watermarkConfig.copy(text = it) },
                                    label = { Text("Watermark Text") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    WatermarkPosition.entries.forEach { pos ->
                                        FilterChip(selected = watermarkConfig.position == pos, onClick = { watermarkConfig = watermarkConfig.copy(position = pos) }, label = { Text(pos.label) })
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Add page numbers", modifier = Modifier.weight(1f))
                                    Switch(checked = watermarkConfig.addPageNumbers, onCheckedChange = { watermarkConfig = watermarkConfig.copy(addPageNumbers = it) })
                                }
                            }
                            DesktopPdfTool.PROTECT_PDF, DesktopPdfTool.UNLOCK_PDF -> {
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text(if (tool == DesktopPdfTool.PROTECT_PDF) "Set Password" else "Enter Current Password") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            else -> Unit
                        }
                    }
                }

                val canProceed = when (tool) {
                    DesktopPdfTool.MERGE_PDF -> selectedFiles.size >= 2
                    DesktopPdfTool.JPG_TO_PDF -> imageFiles.isNotEmpty()
                    DesktopPdfTool.ORGANIZE_PDF -> selectedFiles.isNotEmpty() && pageOps.isNotEmpty()
                    DesktopPdfTool.PROTECT_PDF, DesktopPdfTool.UNLOCK_PDF -> selectedFiles.isNotEmpty() && password.isNotEmpty()
                    else -> selectedFiles.isNotEmpty()
                }
                Button(
                    enabled = canProceed && !isBusy,
                    onClick = ::runPreview,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Preview Output PDF")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
                }
            }
        }
    }
}
