package com.arifsdocviewer.app.ui.viewer

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.engine.pdf.OfficeToPdfConverter
import com.arifsdocviewer.app.engine.spreadsheet.CellData
import com.arifsdocviewer.app.engine.spreadsheet.FormulaEvaluator
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetEngine
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetWorkbook
import com.arifsdocviewer.app.ui.components.ActionFeedbackHost
import com.arifsdocviewer.app.ui.components.SpreadsheetSkeleton
import com.arifsdocviewer.app.ui.components.UnsavedChangesDialog
import com.arifsdocviewer.app.ui.components.rememberActionFeedbackState
import kotlinx.coroutines.Dispatchers
import com.arifsdocviewer.app.ui.components.FileAccessExpiredCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpreadsheetViewerScreen(
    uri: Uri,
    fileName: String,
    isCsv: Boolean,
    onDocumentSaved: (Uri) -> Unit = {},
    onReselectFile: () -> Unit = {},
    onRemoveFromRecents: () -> Unit = {},
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedback = rememberActionFeedbackState()

    var originalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var workbook by remember { mutableStateOf<SpreadsheetWorkbook?>(null) }
    var activeSheetIndex by remember { mutableIntStateOf(0) }
    var selectedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var formulaBarText by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isPermissionError by remember { mutableStateOf(false) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(uri) {
        isLoading = true
        errorMessage = null
        isPermissionError = false
        try {
            val bytes = SafFileHelper.readBytes(context, uri)
            val parsed = withContext(Dispatchers.Default) {
                if (isCsv) SpreadsheetEngine.parseCsv(bytes) else SpreadsheetEngine.parseXlsx(bytes)
            }
            originalBytes = bytes
            workbook = parsed
        } catch (e: Exception) {
            isPermissionError = SafFileHelper.isPermissionDeniedError(e)
            errorMessage = e.message ?: "Unable to open spreadsheet."
        } finally {
            isLoading = false
        }
    }

    fun serializeWorkbook(): ByteArray? {
        val wb = workbook ?: return null
        return if (wb.isCsv) {
            SpreadsheetEngine.saveCsv(wb)
        } else {
            val orig = originalBytes ?: return null
            SpreadsheetEngine.saveXlsx(orig, wb)
        }
    }

    val mimeType = if (isCsv) DocumentType.CSV.mimeType else DocumentType.XLSX.mimeType
    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(mimeType),
    ) { destUri ->
        if (destUri != null) {
            SafFileHelper.takePersistablePermissions(context, destUri)
            scope.launch {
                feedback.showLoading("Saving copy…")
                val out = try {
                    withContext(Dispatchers.Default) { serializeWorkbook() }
                } catch (e: Exception) {
                    feedback.showError(e.message ?: "Failed to save spreadsheet")
                    return@launch
                } ?: run {
                    feedback.showError("Nothing to save")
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
                val wb = workbook ?: return@launch
                feedback.showLoading("Exporting to PDF…")
                val pdfBytes = try {
                    withContext(Dispatchers.Default) { OfficeToPdfConverter.spreadsheetToPdf(wb) }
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
            feedback.showLoading("Saving changes…")
            val out = try {
                withContext(Dispatchers.Default) { serializeWorkbook() }
            } catch (e: Exception) {
                feedback.showError(e.message ?: "Failed to save spreadsheet")
                return@launch
            } ?: run {
                feedback.showError("Nothing to save")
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

    fun commitCellEdit() {
        val wb = workbook ?: return
        val (r, c) = selectedCell ?: return
        val sheet = wb.sheets.getOrNull(activeSheetIndex) ?: return
        val newCell = SpreadsheetEngine.parseCellInput(formulaBarText)
        val updatedRows = sheet.rows.mapIndexed { rIdx, row ->
            if (rIdx != r) {
                row
            } else {
                val targetSize = maxOf(row.size, c + 1)
                List(targetSize) { cIdx ->
                    if (cIdx == c) newCell else row.getOrNull(cIdx) ?: CellData()
                }
            }
        }
        val updatedSheets = wb.sheets.mapIndexed { idx, s ->
            if (idx == activeSheetIndex) s.copy(rows = updatedRows) else s
        }
        workbook = wb.copy(sheets = updatedSheets)
        hasUnsavedChanges = true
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
                            contentDescription = "Search cells",
                        )
                    }
                    if (hasUnsavedChanges) {
                        IconButton(onClick = { saveInPlace() }) {
                            Icon(
                                imageVector = Icons.Outlined.Save,
                                contentDescription = "Save",
                                tint = MaterialTheme.colorScheme.primary,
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
                                        val bytes = try {
                                            withContext(Dispatchers.Default) {
                                                if (hasUnsavedChanges) serializeWorkbook() else originalBytes
                                            }
                                        } catch (e: Exception) {
                                            feedback.showError(e.message ?: "Failed to prepare spreadsheet for sharing")
                                            return@launch
                                        } ?: return@launch
                                        SafFileHelper.shareFile(context, bytes, fileName, mimeType)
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
                isLoading -> SpreadsheetSkeleton(modifier = Modifier.fillMaxSize())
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
                    val wb = workbook ?: return@Box
                    val activeSheet = wb.sheets.getOrNull(activeSheetIndex)

                    Column(modifier = Modifier.fillMaxSize()) {
                        if (searchVisible) {
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search cells in sheet…") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            HorizontalDivider()
                        }

                        // Formula / Value Editor Bar
                        selectedCell?.let { (r, c) ->
                            val cellRef = "${SpreadsheetEngine.columnIndexToName(c)}${r + 1}"
                            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = cellRef,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(42.dp),
                                    )
                                    OutlinedTextField(
                                        value = formulaBarText,
                                        onValueChange = { formulaBarText = it },
                                        placeholder = { Text("Value or =SUM(A1:A5)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { commitCellEdit() }) {
                                        Icon(Icons.Outlined.Check, contentDescription = "Apply cell edit")
                                    }
                                }
                            }
                            HorizontalDivider()
                        }

                        // Quick Row / Column add bar
                        if (activeSheet != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                TextButton(onClick = {
                                    val cols = activeSheet.colCount.coerceAtLeast(1)
                                    val updatedSheets = wb.sheets.mapIndexed { idx, s ->
                                        if (idx == activeSheetIndex) {
                                            s.copy(rows = s.rows + listOf(List(cols) { CellData() }))
                                        } else s
                                    }
                                    workbook = wb.copy(sheets = updatedSheets)
                                    hasUnsavedChanges = true
                                }) {
                                    Icon(Icons.Outlined.Add, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Row")
                                }
                                TextButton(onClick = {
                                    val updatedSheets = wb.sheets.mapIndexed { idx, s ->
                                        if (idx == activeSheetIndex) {
                                            val newRows = if (s.rows.isEmpty()) {
                                                listOf(listOf(CellData()))
                                            } else {
                                                s.rows.map { it + CellData() }
                                            }
                                            s.copy(rows = newRows)
                                        } else s
                                    }
                                    workbook = wb.copy(sheets = updatedSheets)
                                    hasUnsavedChanges = true
                                }) {
                                    Icon(Icons.Outlined.Add, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Column")
                                }
                            }
                        }

                        // 2D Scrollable Spreadsheet Grid
                        if (activeSheet != null) {
                            val hScroll = rememberScrollState()
                            val vScroll = rememberScrollState()
                            val borderColor = MaterialTheme.colorScheme.outlineVariant
                            val headerBg = MaterialTheme.colorScheme.surfaceContainerHigh
                            val selectedBorder = MaterialTheme.colorScheme.primary
                            val colCount = activeSheet.colCount.coerceAtLeast(1)

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(hScroll)
                                    .verticalScroll(vScroll),
                            ) {
                                // Column header row (A, B, C...)
                                Row {
                                    Box(
                                        modifier = Modifier
                                            .width(44.dp)
                                            .height(34.dp)
                                            .background(headerBg)
                                            .border(0.5.dp, borderColor),
                                    )
                                    for (c in 0 until colCount) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .width(116.dp)
                                                .height(34.dp)
                                                .background(headerBg)
                                                .border(0.5.dp, borderColor),
                                        ) {
                                            Text(
                                                text = SpreadsheetEngine.columnIndexToName(c),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }

                                // Data rows
                                activeSheet.rows.forEachIndexed { rIdx, row ->
                                    Row {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .width(44.dp)
                                                .height(38.dp)
                                                .background(headerBg)
                                                .border(0.5.dp, borderColor),
                                        ) {
                                            Text(
                                                text = (rIdx + 1).toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                        for (cIdx in 0 until colCount) {
                                            val cell = row.getOrNull(cIdx) ?: CellData()
                                            val display = remember(cell, activeSheet) {
                                                FormulaEvaluator.displayValue(cell, activeSheet)
                                            }
                                            val isSelected = selectedCell == (rIdx to cIdx)
                                            val isSearchMatch = searchQuery.isNotBlank() &&
                                                display.contains(searchQuery, ignoreCase = true)
                                            Box(
                                                contentAlignment = Alignment.CenterStart,
                                                modifier = Modifier
                                                    .width(116.dp)
                                                    .height(38.dp)
                                                    .background(
                                                        when {
                                                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                                            isSearchMatch -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                                                            else -> MaterialTheme.colorScheme.surface
                                                        },
                                                    )
                                                    .border(
                                                        width = if (isSelected) 1.5.dp else 0.5.dp,
                                                        color = if (isSelected) selectedBorder else borderColor,
                                                    )
                                                    .clickable {
                                                        selectedCell = rIdx to cIdx
                                                        formulaBarText = cell.editableInput
                                                    }
                                                    .padding(horizontal = 8.dp),
                                            ) {
                                                Text(
                                                    text = display,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Sheet Tabs for multi-sheet XLSX
                        if (wb.sheets.size > 1) {
                            HorizontalDivider()
                            ScrollableTabRow(selectedTabIndex = activeSheetIndex) {
                                wb.sheets.forEachIndexed { idx, sheet ->
                                    Tab(
                                        selected = activeSheetIndex == idx,
                                        onClick = {
                                            activeSheetIndex = idx
                                            selectedCell = null
                                        },
                                        text = { Text(sheet.name) },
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
