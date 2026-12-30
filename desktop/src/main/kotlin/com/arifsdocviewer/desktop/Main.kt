package com.arifsdocviewer.desktop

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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.arifsdocviewer.app.data.AppChangelog
import com.arifsdocviewer.app.data.DocumentSorter
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.FileSortField
import com.arifsdocviewer.app.data.FilesViewMode
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.engine.pdf.ImageMarginOption
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import com.arifsdocviewer.app.update.AppUpdaterCore
import com.arifsdocviewer.app.update.DownloadProgress
import com.arifsdocviewer.app.update.RemoteVersionInfo
import com.arifsdocviewer.app.update.UpdateCheckResult
import com.arifsdocviewer.desktop.data.DesktopAppearanceMode
import com.arifsdocviewer.desktop.data.DesktopColorTheme
import com.arifsdocviewer.desktop.data.DesktopFileHelper
import com.arifsdocviewer.desktop.data.DesktopOtaUpdater
import com.arifsdocviewer.desktop.data.DesktopRecentFilesRepository
import com.arifsdocviewer.desktop.data.DesktopSettings
import com.arifsdocviewer.desktop.data.DesktopSettingsRepository
import com.arifsdocviewer.desktop.data.DesktopThumbnailCache
import com.arifsdocviewer.desktop.data.WatchedFolder
import com.arifsdocviewer.desktop.ui.DesktopActionFeedbackOverlay
import com.arifsdocviewer.desktop.ui.DesktopActionFeedbackState
import com.arifsdocviewer.desktop.ui.DesktopAppTheme
import com.arifsdocviewer.desktop.ui.DesktopCompressionSliderCard
import com.arifsdocviewer.desktop.ui.DesktopConversionPagePreviewCard
import com.arifsdocviewer.desktop.ui.DesktopDocxViewerScreen
import com.arifsdocviewer.desktop.ui.DesktopEmptyDeskCard
import com.arifsdocviewer.desktop.ui.DesktopQuickStartBanner
import com.arifsdocviewer.desktop.ui.DesktopWhatsNewDialog
import com.arifsdocviewer.desktop.ui.DesktopPdfTool
import com.arifsdocviewer.desktop.ui.DesktopPdfViewerScreen
import com.arifsdocviewer.desktop.ui.DesktopPptxViewerScreen
import com.arifsdocviewer.desktop.ui.DesktopSpreadsheetViewerScreen
import com.arifsdocviewer.desktop.ui.DesktopToolFlowScreen
import com.arifsdocviewer.desktop.ui.DesktopToolsGrid
import com.arifsdocviewer.desktop.ui.previewSwatches
import kotlinx.coroutines.launch
import java.awt.Desktop
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import java.net.URI
import java.util.Locale

private const val GITHUB_RELEASES_URL = "https://github.com/muhdarifaiman/ArifsDocuTools/releases/latest"
private const val UPDATE_VERSION_JSON_URL = "https://github.com/muhdarifaiman/ArifsDocuTools/releases/latest/download/version.json"

private enum class DesktopTab { FILES, TOOLS }

private sealed class DesktopScreen {
    data object Home : DesktopScreen()
    data object Settings : DesktopScreen()
    data class Viewer(val file: File, val type: DocumentType, val initialPage: Int = 0) : DesktopScreen()
    data class ToolFlow(val tool: DesktopPdfTool, val files: List<File> = emptyList()) : DesktopScreen()
}

private sealed interface DesktopMenuAction {
    data object OpenFile : DesktopMenuAction
    data object CloseDocument : DesktopMenuAction
    data object CheckUpdates : DesktopMenuAction
    data object OpenSettings : DesktopMenuAction
    data object ShowFiles : DesktopMenuAction
    data object ShowTools : DesktopMenuAction
    data object ToggleViewMode : DesktopMenuAction
    data class LaunchTool(val tool: DesktopPdfTool) : DesktopMenuAction
}

fun main(args: Array<String>) {
    Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
        runCatching {
            val logFile = File(com.arifsdocviewer.desktop.data.DesktopAppDirs.dataDir(), "crash.log")
            logFile.writeText("${java.time.Instant.now()}\n${throwable.stackTraceToString()}")
        }
    }
    val osName = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT)
    if (osName.contains("mac")) {
        runCatching {
            System.setProperty("apple.laf.useScreenMenuBar", "true")
            System.setProperty("apple.awt.application.name", "Arif's DocuTools")
        }
    }
    application {
        val isMac = remember {
            System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT).contains("mac")
        }
        val initialFile = args.firstOrNull()?.let { File(it) }?.takeIf { it.exists() && it.isFile }
        val windowState = rememberWindowState(width = 1140.dp, height = 760.dp)
        val settingsRepo = remember { DesktopSettingsRepository() }
        val recentsRepo = remember { DesktopRecentFilesRepository() }
        val settings by settingsRepo.settings.collectAsState()

        var pendingOpenFile by remember { mutableStateOf(initialFile) }
        var openFileRequestNonce by remember { mutableIntStateOf(0) }
        var pendingMenuAction by remember { mutableStateOf<Pair<Int, DesktopMenuAction>?>(null) }
        var menuActionNonce by remember { mutableIntStateOf(0) }
        fun dispatchMenu(action: DesktopMenuAction) {
            menuActionNonce++
            pendingMenuAction = menuActionNonce to action
        }

        val appIcon = remember {
            runCatching {
                val stream = object {}.javaClass.classLoader.getResourceAsStream("icon.png")
                stream?.use { javax.imageio.ImageIO.read(it) }?.let { img ->
                    androidx.compose.ui.graphics.painter.BitmapPainter(img.toComposeImageBitmap())
                }
            }.getOrNull()
        }

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "Arif's DocuTools",
            icon = appIcon,
            onKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown && (event.isCtrlPressed || event.isMetaPressed) && event.key == Key.O) {
                    openFileRequestNonce++
                    true
                } else {
                    false
                }
            },
        ) {
            MenuBar {
                Menu("File") {
                    Item(
                        text = "Open…",
                        shortcut = KeyShortcut(Key.O, meta = isMac, ctrl = !isMac),
                        onClick = { dispatchMenu(DesktopMenuAction.OpenFile) },
                    )
                    Item(
                        text = "Close Document",
                        shortcut = KeyShortcut(Key.W, meta = isMac, ctrl = !isMac),
                        onClick = { dispatchMenu(DesktopMenuAction.CloseDocument) },
                    )
                    Separator()
                    Item(
                        text = "Check for Updates…",
                        onClick = { dispatchMenu(DesktopMenuAction.CheckUpdates) },
                    )
                    Item(
                        text = "Settings…",
                        shortcut = KeyShortcut(Key.Comma, meta = isMac, ctrl = !isMac),
                        onClick = { dispatchMenu(DesktopMenuAction.OpenSettings) },
                    )
                }
                Menu("View") {
                    Item(
                        text = "Files",
                        shortcut = KeyShortcut(Key.One, meta = isMac, ctrl = !isMac),
                        onClick = { dispatchMenu(DesktopMenuAction.ShowFiles) },
                    )
                    Item(
                        text = "PDF Tools",
                        shortcut = KeyShortcut(Key.Two, meta = isMac, ctrl = !isMac),
                        onClick = { dispatchMenu(DesktopMenuAction.ShowTools) },
                    )
                    Separator()
                    Item(
                        text = "Toggle List / Thumbnail View",
                        onClick = { dispatchMenu(DesktopMenuAction.ToggleViewMode) },
                    )
                }
                Menu("Tools") {
                    DesktopPdfTool.entries.forEach { tool ->
                        Item(
                            text = tool.title,
                            onClick = { dispatchMenu(DesktopMenuAction.LaunchTool(tool)) },
                        )
                    }
                }
            }
        DisposableEffect(window) {
            val dropTarget = DropTarget(
                window,
                object : DropTargetAdapter() {
                    override fun drop(dtde: DropTargetDropEvent) {
                        var completed = false
                        runCatching {
                            val transferable = dtde.transferable
                            if (!transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                                dtde.rejectDrop()
                                return
                            }
                            dtde.acceptDrop(DnDConstants.ACTION_COPY)
                            @Suppress("UNCHECKED_CAST")
                            val dropped = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File>
                            val firstValid = dropped?.firstOrNull {
                                it.isFile && DocumentType.fromMimeOrName(null, it.name) != DocumentType.UNKNOWN
                            }
                            if (firstValid != null) {
                                pendingOpenFile = firstValid
                                dtde.dropComplete(true)
                            } else {
                                dtde.dropComplete(false)
                            }
                            completed = true
                        }.onFailure {
                            if (!completed) runCatching { dtde.dropComplete(false) }
                        }
                    }
                },
            )
            onDispose { dropTarget.isActive = false }
        }

        DesktopAppTheme(
            appearanceMode = settings.appearanceMode,
            colorTheme = settings.colorTheme,
            motionEnabled = settings.motionEnabled,
        ) {
            DesktopRoot(
                settings = settings,
                settingsRepository = settingsRepo,
                recentsRepository = recentsRepo,
                incomingFile = pendingOpenFile,
                openFileRequestNonce = openFileRequestNonce,
                pendingMenuAction = pendingMenuAction,
                onConsumeIncomingFile = { pendingOpenFile = null },
            )
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DesktopRoot(
    settings: DesktopSettings,
    settingsRepository: DesktopSettingsRepository,
    recentsRepository: DesktopRecentFilesRepository,
    incomingFile: File?,
    openFileRequestNonce: Int,
    pendingMenuAction: Pair<Int, DesktopMenuAction>?,
    onConsumeIncomingFile: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val recents by recentsRepository.recents.collectAsState()

    var currentScreen by remember { mutableStateOf<DesktopScreen>(DesktopScreen.Home) }
    var activeTab by remember { mutableStateOf(DesktopTab.FILES) }
    var syncedDocs by remember { mutableStateOf<List<RecentDocument>>(emptyList()) }
    var syncNonce by remember { mutableIntStateOf(0) }
    var availableUpdate by remember { mutableStateOf<RemoteVersionInfo?>(null) }

    fun openDocument(file: File) {
        if (!file.exists()) return
        val type = DocumentType.fromMimeOrName(null, file.name)
        val resumePage = if (type == DocumentType.PDF && settings.rememberLastPage) {
            recentsRepository.getLastPage(file.absolutePath)
        } else 0
        recentsRepository.recordOpened(file)
        currentScreen = DesktopScreen.Viewer(file, type, resumePage)
    }

    LaunchedEffect(incomingFile) {
        if (incomingFile != null) {
            openDocument(incomingFile)
            onConsumeIncomingFile()
        }
    }

    LaunchedEffect(openFileRequestNonce) {
        if (openFileRequestNonce > 0) {
            DesktopFileHelper.pickOpenFile()?.let(::openDocument)
        }
    }

    var feedbackState by remember { mutableStateOf<DesktopActionFeedbackState>(DesktopActionFeedbackState.Idle) }
    var viewerCloseRequestNonce by remember { mutableIntStateOf(0) }
    var pendingPostCloseAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun navigateSafely(action: () -> Unit) {
        if (currentScreen is DesktopScreen.Viewer) {
            pendingPostCloseAction = action
            viewerCloseRequestNonce++
        } else {
            action()
        }
    }

    LaunchedEffect(pendingMenuAction) {
        val action = pendingMenuAction?.second ?: return@LaunchedEffect
        when (action) {
            DesktopMenuAction.OpenFile -> {
                DesktopFileHelper.pickOpenFile()?.let { file ->
                    navigateSafely { openDocument(file) }
                }
            }
            DesktopMenuAction.CloseDocument -> {
                if (currentScreen !is DesktopScreen.Home) {
                    navigateSafely { currentScreen = DesktopScreen.Home }
                }
            }
            DesktopMenuAction.CheckUpdates -> {
                when (val res = AppUpdaterCore.checkForUpdate(UPDATE_VERSION_JSON_URL, AppChangelog.CURRENT_VERSION_CODE)) {
                    is UpdateCheckResult.UpdateAvailable -> availableUpdate = res.info
                    is UpdateCheckResult.UpToDate -> {
                        feedbackState = DesktopActionFeedbackState.Success(
                            title = "You're up to date (v${AppChangelog.CURRENT_VERSION_NAME})",
                        )
                    }
                    is UpdateCheckResult.Error -> {
                        feedbackState = DesktopActionFeedbackState.Error(message = res.message)
                    }
                }
            }
            DesktopMenuAction.OpenSettings -> navigateSafely { currentScreen = DesktopScreen.Settings }
            DesktopMenuAction.ShowFiles -> {
                navigateSafely {
                    activeTab = DesktopTab.FILES
                    currentScreen = DesktopScreen.Home
                }
            }
            DesktopMenuAction.ShowTools -> {
                navigateSafely {
                    activeTab = DesktopTab.TOOLS
                    currentScreen = DesktopScreen.Home
                }
            }
            DesktopMenuAction.ToggleViewMode -> {
                settingsRepository.update {
                    val nextMode = if (it.filesViewMode == FilesViewMode.LIST) FilesViewMode.THUMBNAIL else FilesViewMode.LIST
                    it.copy(filesViewMode = nextMode)
                }
            }
            is DesktopMenuAction.LaunchTool -> {
                navigateSafely { currentScreen = DesktopScreen.ToolFlow(action.tool) }
            }
        }
    }

    LaunchedEffect(settings.watchedFolders, syncNonce) {
        syncedDocs = DesktopFileHelper.scanFolders(settings.watchedFolders)
    }

    LaunchedEffect(Unit) {
        val result = AppUpdaterCore.checkForUpdate(UPDATE_VERSION_JSON_URL, AppChangelog.CURRENT_VERSION_CODE)
        if (result is UpdateCheckResult.UpdateAvailable) {
            availableUpdate = result.info
        }
    }

    val allDocs = remember(recents, syncedDocs, settings.fileSortField, settings.sortAscending) {
        val recentByPath = recents.associateBy { it.uriString }
        val merged = LinkedHashMap<String, RecentDocument>()
        recents.forEach { merged[it.uriString] = it }
        syncedDocs.forEach { doc ->
            if (!merged.containsKey(doc.uriString)) merged[doc.uriString] = doc
        }
        DocumentSorter.sort(merged.values.toList(), settings.fileSortField, settings.sortAscending)
    }

    var showWhatsNew by remember(settings.lastSeenVersionCode) {
        mutableStateOf(settings.lastSeenVersionCode < AppChangelog.CURRENT_VERSION_CODE)
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    if (!settings.motionEnabled) {
                        fadeIn(tween(60)) togetherWith fadeOut(tween(40))
                    } else if (targetState is DesktopScreen.Home) {
                        (fadeIn(tween(220)) + slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 10 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally { it / 8 })
                    } else {
                        (fadeIn(tween(240)) + slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 8 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally { -it / 10 })
                    }
                },
                label = "desktop_screen_transition",
            ) { screen ->
                when (screen) {
                    DesktopScreen.Home -> {
                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbar) },
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Text(
                                            if (activeTab == DesktopTab.FILES) "Arif's DocuTools" else "PDF Tools",
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    },
                                    actions = {
                                        if (activeTab == DesktopTab.FILES) {
                                            var showSortMenu by remember { mutableStateOf(false) }
                                            IconButton(onClick = { syncNonce++ }) {
                                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh folders")
                                            }
                                            IconButton(onClick = {
                                                val next = if (settings.filesViewMode == FilesViewMode.LIST) FilesViewMode.THUMBNAIL else FilesViewMode.LIST
                                                settingsRepository.update { it.copy(filesViewMode = next) }
                                            }) {
                                                Icon(
                                                    if (settings.filesViewMode == FilesViewMode.LIST) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                                                    contentDescription = "Toggle view",
                                                )
                                            }
                                            Box {
                                                IconButton(onClick = { showSortMenu = true }) {
                                                    Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Sort")
                                                }
                                                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                                    FileSortField.entries.forEach { field ->
                                                        DropdownMenuItem(
                                                            text = { Text(field.label) },
                                                            trailingIcon = if (settings.fileSortField == field) {
                                                                { Icon(Icons.Outlined.Check, null) }
                                                            } else null,
                                                            onClick = {
                                                                showSortMenu = false
                                                                val asc = if (settings.fileSortField == field) !settings.sortAscending else field.defaultAscending
                                                                settingsRepository.update { it.copy(fileSortField = field, sortAscending = asc) }
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        IconButton(onClick = { currentScreen = DesktopScreen.Settings }) {
                                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                                        }
                                    },
                                )
                            },
                            floatingActionButton = {
                                if (activeTab == DesktopTab.FILES) {
                                    FloatingActionButton(onClick = {
                                        scope.launch { DesktopFileHelper.pickOpenFile()?.let(::openDocument) }
                                    }) {
                                        Icon(Icons.Outlined.FolderOpen, contentDescription = "Open file")
                                    }
                                }
                            },
                        ) { innerPadding ->
                            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                                NavigationRail {
                                    NavigationRailItem(
                                        selected = activeTab == DesktopTab.FILES,
                                        onClick = { activeTab = DesktopTab.FILES },
                                        icon = { Icon(Icons.Outlined.Folder, null) },
                                        label = { Text("Files") },
                                    )
                                    NavigationRailItem(
                                        selected = activeTab == DesktopTab.TOOLS,
                                        onClick = { activeTab = DesktopTab.TOOLS },
                                        icon = { Icon(Icons.Outlined.Build, null) },
                                        label = { Text("Tools") },
                                    )
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    AnimatedContent(
                                        targetState = activeTab,
                                        transitionSpec = {
                                            if (!settings.motionEnabled) {
                                                fadeIn(tween(60)) togetherWith fadeOut(tween(40))
                                            } else {
                                                fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                                            }
                                        },
                                        label = "desktop_tab_transition",
                                    ) { tab ->
                                        if (tab == DesktopTab.FILES) {
                                            DesktopFilesContent(
                                                docs = allDocs,
                                                viewMode = settings.filesViewMode,
                                                motionEnabled = settings.motionEnabled,
                                                showQuickStartTip = !settings.hasSeenQuickStartTip,
                                                onDismissQuickStartTip = {
                                                    settingsRepository.update { it.copy(hasSeenQuickStartTip = true) }
                                                },
                                                onOpenFileDialog = {
                                                    scope.launch { DesktopFileHelper.pickOpenFile()?.let(::openDocument) }
                                                },
                                                onOpenTools = { activeTab = DesktopTab.TOOLS },
                                                onOpen = { doc -> openDocument(File(doc.uriString)) },
                                                onTogglePin = { doc -> recentsRepository.togglePin(doc) },
                                                onRevealInFolder = { doc -> DesktopFileHelper.openInOsExplorer(File(doc.uriString)) },
                                                onDelete = { doc ->
                                                    val f = File(doc.uriString)
                                                    if (!f.exists() || f.delete()) {
                                                        recentsRepository.removeRecent(doc.uriString)
                                                        syncNonce++
                                                        feedbackState = DesktopActionFeedbackState.Success(
                                                            title = "Removed \"${doc.displayName}\"",
                                                        )
                                                    } else {
                                                        feedbackState = DesktopActionFeedbackState.Error(
                                                            message = "Could not delete \"${doc.displayName}\"",
                                                        )
                                                    }
                                                },
                                            )
                                        } else {
                                            DesktopToolsGrid(onSelectTool = { tool -> currentScreen = DesktopScreen.ToolFlow(tool) })
                                        }
                                    }
                                }
                            }
                        }
                    }

                    DesktopScreen.Settings -> {
                        DesktopSettingsScreen(
                            settings = settings,
                            settingsRepository = settingsRepository,
                            onUpdateFound = { availableUpdate = it },
                            onNavigateBack = { currentScreen = DesktopScreen.Home },
                        )
                    }

                    is DesktopScreen.Viewer -> {
                        val close: () -> Unit = {
                            val next = pendingPostCloseAction
                            pendingPostCloseAction = null
                            if (next != null) next() else currentScreen = DesktopScreen.Home
                        }
                        val onCloseCancelled: () -> Unit = {
                            pendingPostCloseAction = null
                        }
                        val onSaved: (File) -> Unit = { saved ->
                            recentsRepository.recordOpened(saved)
                            syncNonce++
                            feedbackState = DesktopActionFeedbackState.Success(
                                title = "Saved ${saved.name}",
                                subtitle = saved.parent.orEmpty(),
                                file = saved,
                            )
                        }
                        when (screen.type) {
                            DocumentType.PDF, DocumentType.UNKNOWN -> DesktopPdfViewerScreen(
                                file = screen.file,
                                settings = settings,
                                settingsRepository = settingsRepository,
                                initialPageIndex = screen.initialPage,
                                onPageChanged = { p ->
                                    if (settings.rememberLastPage) recentsRepository.updateLastPage(screen.file.absolutePath, p)
                                },
                                onDocumentSaved = onSaved,
                                onNavigateBack = close,
                                closeRequestNonce = viewerCloseRequestNonce,
                                onCloseCancelled = onCloseCancelled,
                            )
                            DocumentType.DOCX -> DesktopDocxViewerScreen(
                                file = screen.file,
                                onDocumentSaved = onSaved,
                                onNavigateBack = close,
                                closeRequestNonce = viewerCloseRequestNonce,
                                onCloseCancelled = onCloseCancelled,
                            )
                            DocumentType.XLSX -> DesktopSpreadsheetViewerScreen(
                                file = screen.file,
                                isCsv = false,
                                onDocumentSaved = onSaved,
                                onNavigateBack = close,
                                closeRequestNonce = viewerCloseRequestNonce,
                                onCloseCancelled = onCloseCancelled,
                            )
                            DocumentType.CSV -> DesktopSpreadsheetViewerScreen(
                                file = screen.file,
                                isCsv = true,
                                onDocumentSaved = onSaved,
                                onNavigateBack = close,
                                closeRequestNonce = viewerCloseRequestNonce,
                                onCloseCancelled = onCloseCancelled,
                            )
                            DocumentType.PPTX -> DesktopPptxViewerScreen(
                                file = screen.file,
                                onDocumentSaved = onSaved,
                                onNavigateBack = close,
                                closeRequestNonce = viewerCloseRequestNonce,
                                onCloseCancelled = onCloseCancelled,
                            )
                        }
                    }

                    is DesktopScreen.ToolFlow -> {
                        DesktopToolFlowScreen(
                            tool = screen.tool,
                            recentDocs = allDocs,
                            settings = settings,
                            initialSelectedFiles = screen.files,
                            onOpenGeneratedPdf = { f ->
                                recentsRepository.recordOpened(f)
                                syncNonce++
                                feedbackState = DesktopActionFeedbackState.Success(
                                    title = "Created ${f.name}",
                                    subtitle = f.parent.orEmpty(),
                                    file = f,
                                )
                                currentScreen = DesktopScreen.Viewer(f, DocumentType.PDF, 0)
                            },
                            onNavigateBack = { currentScreen = DesktopScreen.Home },
                        )
                    }
                }
            }

            DesktopActionFeedbackOverlay(
                state = feedbackState,
                motionEnabled = settings.motionEnabled,
                onDismiss = { feedbackState = DesktopActionFeedbackState.Idle },
                onOpenFile = ::openDocument,
                onRevealInFolder = { DesktopFileHelper.openInOsExplorer(it) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showWhatsNew) {
        DesktopWhatsNewDialog(
            onDismiss = {
                showWhatsNew = false
                settingsRepository.update { it.copy(lastSeenVersionCode = AppChangelog.CURRENT_VERSION_CODE) }
            },
        )
    }

    availableUpdate?.let { remote ->
        var isDownloading by remember(remote) { mutableStateOf(false) }
        var progress by remember(remote) { mutableStateOf<DownloadProgress?>(null) }
        var downloadError by remember(remote) { mutableStateOf<String?>(null) }
        var downloadedFile by remember(remote) { mutableStateOf<File?>(null) }
        val installer = remember(remote) { selectDesktopInstaller(remote) }

        fun openReleasesInBrowser() {
            runCatching {
                if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(GITHUB_RELEASES_URL))
            }
        }

        AlertDialog(
            onDismissRequest = { if (!isDownloading) availableUpdate = null },
            icon = { Icon(Icons.Outlined.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Update Available — v${remote.versionName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Installed: v${AppChangelog.CURRENT_VERSION_NAME} → New: v${remote.versionName}")
                    if (remote.releaseNotes.isNotBlank()) {
                        Text(remote.releaseNotes, style = MaterialTheme.typography.bodySmall)
                    }
                    if (isDownloading) {
                        val frac = progress?.fraction
                        if (frac != null) {
                            LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                            Text(
                                "${DesktopFileHelper.formatFileSize(progress!!.downloadedBytes)} / ${DesktopFileHelper.formatFileSize(progress!!.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            progress?.let {
                                Text(
                                    "Downloaded ${DesktopFileHelper.formatFileSize(it.downloadedBytes)}…",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                    downloadError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                when {
                    downloadedFile != null -> {
                        Button(onClick = {
                            DesktopOtaUpdater.launchInstaller(downloadedFile!!).onSuccess {
                                availableUpdate = null
                            }.onFailure { e ->
                                downloadError = e.message ?: "Failed to launch installer."
                            }
                        }) {
                            Text("Install Now")
                        }
                    }
                    installer != null -> {
                        Button(
                            enabled = !isDownloading,
                            onClick = {
                                scope.launch {
                                    isDownloading = true
                                    downloadError = null
                                    try {
                                        val file = DesktopOtaUpdater.downloadInstaller(installer.first, installer.second) { p ->
                                            progress = p
                                        }
                                        downloadedFile = file
                                        DesktopOtaUpdater.launchInstaller(file).onSuccess {
                                            availableUpdate = null
                                        }.onFailure { e ->
                                            downloadError = e.message ?: "Downloaded, but failed to launch installer."
                                        }
                                    } catch (e: Exception) {
                                        downloadError = e.message ?: "Download failed."
                                    } finally {
                                        isDownloading = false
                                    }
                                }
                            },
                        ) {
                            Text(if (isDownloading) "Downloading…" else "Download & Install")
                        }
                    }
                    else -> {
                        Button(onClick = {
                            availableUpdate = null
                            openReleasesInBrowser()
                        }) {
                            Text("Download Installer")
                        }
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (installer != null) {
                        TextButton(
                            enabled = !isDownloading,
                            onClick = {
                                availableUpdate = null
                                openReleasesInBrowser()
                            },
                        ) {
                            Text("GitHub Releases")
                        }
                    }
                    TextButton(
                        enabled = !isDownloading,
                        onClick = { availableUpdate = null },
                    ) {
                        Text("Later")
                    }
                }
            },
        )
    }
}

private fun selectDesktopInstaller(remote: RemoteVersionInfo): Pair<String, String>? {
    val os = System.getProperty("os.name").orEmpty().lowercase(Locale.US)
    return when {
        os.contains("win") -> {
            val url = remote.windowsMsiUrl?.takeIf { it.isNotBlank() }
                ?: remote.windowsExeUrl?.takeIf { it.isNotBlank() }
                ?: return null
            val name = if (url.endsWith(".exe", ignoreCase = true)) {
                "Arif's DocuTools-windows.exe"
            } else {
                "Arif's DocuTools-windows.msi"
            }
            url to name
        }
        os.contains("mac") -> {
            val url = remote.macDmgUrl?.takeIf { it.isNotBlank() } ?: return null
            url to "Arif's DocuTools-macos.dmg"
        }
        else -> null
    }
}

@Composable
private fun DesktopFilesContent(
    docs: List<RecentDocument>,
    viewMode: FilesViewMode,
    motionEnabled: Boolean,
    showQuickStartTip: Boolean,
    onDismissQuickStartTip: () -> Unit,
    onOpenFileDialog: () -> Unit,
    onOpenTools: () -> Unit,
    onOpen: (RecentDocument) -> Unit,
    onTogglePin: (RecentDocument) -> Unit,
    onRevealInFolder: (RecentDocument) -> Unit,
    onDelete: (RecentDocument) -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<RecentDocument?>(null) }

    if (docs.isEmpty()) {
        DesktopEmptyDeskCard(
            onOpenFile = onOpenFileDialog,
            onOpenTools = onOpenTools,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            if (showQuickStartTip) {
                DesktopQuickStartBanner(
                    onOpenFile = onOpenFileDialog,
                    onOpenTools = onOpenTools,
                    onDismiss = onDismissQuickStartTip,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                )
            }
            if (viewMode == FilesViewMode.THUMBNAIL) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(200.dp),
                    contentPadding = PaddingValues(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(docs, key = { it.uriString }) { doc ->
                        DesktopDocCard(doc, motionEnabled, onOpen, onTogglePin, onRevealInFolder, { pendingDelete = doc })
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    items(docs, key = { it.uriString }) { doc ->
                        DesktopDocRow(doc, motionEnabled, onOpen, onTogglePin, onRevealInFolder, { pendingDelete = doc })
                    }
                }
            }
        }
    }

    pendingDelete?.let { doc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete File?") },
            text = { Text("Permanently delete \"${doc.displayName}\" from your device? This cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    pendingDelete = null
                    onDelete(doc)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DesktopDocRow(
    doc: RecentDocument,
    motionEnabled: Boolean,
    onOpen: (RecentDocument) -> Unit,
    onTogglePin: (RecentDocument) -> Unit,
    onRevealInFolder: (RecentDocument) -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (hovered && motionEnabled) 1.008f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "row_hover_scale",
    )
    val pdfThumb by produceState<ImageBitmap?>(null, doc.uriString, doc.type) {
        if (doc.type == DocumentType.PDF) {
            value = DesktopThumbnailCache.getOrRenderPdfPage1(File(doc.uriString))
        }
    }
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) { onOpen(doc) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val thumb = pdfThumb
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = doc.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(docIcon(doc.type), null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(doc.displayName, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (doc.isPinned) Icon(Icons.Outlined.PushPin, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Text(
                    "${doc.type.displayName} • ${DesktopFileHelper.formatFileSize(doc.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "Options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (doc.isPinned) "Unpin" else "Pin to Top") }, onClick = { menu = false; onTogglePin(doc) })
                    DropdownMenuItem(text = { Text("Show in Folder") }, onClick = { menu = false; onRevealInFolder(doc) })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun DesktopDocCard(
    doc: RecentDocument,
    motionEnabled: Boolean,
    onOpen: (RecentDocument) -> Unit,
    onTogglePin: (RecentDocument) -> Unit,
    onRevealInFolder: (RecentDocument) -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (hovered && motionEnabled) 1.02f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_hover_scale",
    )
    val pdfThumb by produceState<ImageBitmap?>(null, doc.uriString, doc.type) {
        if (doc.type == DocumentType.PDF) {
            value = DesktopThumbnailCache.getOrRenderPdfPage1(File(doc.uriString))
        }
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) { onOpen(doc) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Badge { Text(doc.type.shortBadge) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (doc.isPinned) Icon(Icons.Outlined.PushPin, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.MoreVert, null, modifier = Modifier.size(18.dp))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(if (doc.isPinned) "Unpin" else "Pin to Top") }, onClick = { menu = false; onTogglePin(doc) })
                            DropdownMenuItem(text = { Text("Show in Folder") }, onClick = { menu = false; onRevealInFolder(doc) })
                            DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val thumb = pdfThumb
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = doc.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        docIcon(doc.type),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Text(doc.displayName, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(DesktopFileHelper.formatFileSize(doc.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun docIcon(type: DocumentType) = when (type) {
    DocumentType.PDF -> Icons.Outlined.PictureAsPdf
    DocumentType.DOCX -> Icons.Outlined.Description
    DocumentType.XLSX, DocumentType.CSV -> Icons.Outlined.TableChart
    DocumentType.PPTX -> Icons.Outlined.Slideshow
    DocumentType.UNKNOWN -> Icons.Outlined.Description
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DesktopSettingsScreen(
    settings: DesktopSettings,
    settingsRepository: DesktopSettingsRepository,
    onUpdateFound: (RemoteVersionInfo) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var isChecking by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DesktopAppearanceMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.appearanceMode == mode,
                                    onClick = { settingsRepository.update { it.copy(appearanceMode = mode) } },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DesktopColorTheme.entries.forEach { preset ->
                                val swatches = preset.previewSwatches(false)
                                FilterChip(
                                    selected = settings.colorTheme == preset,
                                    onClick = { settingsRepository.update { it.copy(colorTheme = preset) } },
                                    leadingIcon = {
                                        Box(Modifier.size(14.dp).clip(CircleShape).background(swatches.first()))
                                    },
                                    label = { Text(preset.label) },
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Remember last opened PDF page", modifier = Modifier.weight(1f))
                            Switch(
                                checked = settings.rememberLastPage,
                                onCheckedChange = { v -> settingsRepository.update { it.copy(rememberLastPage = v) } },
                            )
                        }
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                        Text("Conversion & PDF Defaults", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        DesktopConversionPagePreviewCard(
                            pageSize = settings.defaultPageSize,
                            marginOption = settings.defaultImageMargin,
                            qualityPercent = settings.compressionQualityPercent,
                        )
                        Text("Default JPG to PDF Page Size", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PageSizeOption.entries.forEach { option ->
                                FilterChip(
                                    selected = settings.defaultPageSize == option,
                                    onClick = { settingsRepository.update { it.copy(defaultPageSize = option) } },
                                    label = { Text(option.label) },
                                )
                            }
                        }
                        Text("Default Image Margin", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ImageMarginOption.entries.forEach { option ->
                                FilterChip(
                                    selected = settings.defaultImageMargin == option,
                                    onClick = { settingsRepository.update { it.copy(defaultImageMargin = option) } },
                                    label = { Text(option.label) },
                                )
                            }
                        }
                        DesktopCompressionSliderCard(
                            qualityPercent = settings.compressionQualityPercent,
                            onQualityChange = { quality ->
                                settingsRepository.update { it.copy(compressionQualityPercent = quality) }
                            },
                        )
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Linked Folders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            OutlinedButton(onClick = {
                                scope.launch {
                                    val dir = DesktopFileHelper.pickFolder("Link a Folder") ?: return@launch
                                    val folder = WatchedFolder(dir.absolutePath, dir.name.ifBlank { dir.absolutePath })
                                    settingsRepository.update {
                                        if (it.watchedFolders.any { w -> w.path == folder.path }) it
                                        else it.copy(watchedFolders = it.watchedFolders + folder)
                                    }
                                }
                            }) {
                                Icon(Icons.Outlined.Add, null)
                                Spacer(Modifier.width(4.dp))
                                Text("Add Folder")
                            }
                        }
                        if (settings.watchedFolders.isEmpty()) {
                            Text(
                                "No folders linked yet. You can open files anytime, or link a folder here to keep its documents handy.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        settings.watchedFolders.forEach { folder ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${folder.label} (${folder.path})", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                IconButton(onClick = {
                                    settingsRepository.update { it.copy(watchedFolders = it.watchedFolders.filterNot { w -> w.path == folder.path }) }
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
                        Text("About & Updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Arif's DocuTools v${AppChangelog.CURRENT_VERSION_NAME} (build ${AppChangelog.CURRENT_VERSION_CODE})")
                        OutlinedButton(
                            enabled = !isChecking,
                            onClick = {
                                scope.launch {
                                    isChecking = true
                                    when (val res = AppUpdaterCore.checkForUpdate(UPDATE_VERSION_JSON_URL, AppChangelog.CURRENT_VERSION_CODE)) {
                                        is UpdateCheckResult.UpdateAvailable -> onUpdateFound(res.info)
                                        is UpdateCheckResult.UpToDate -> snackbar.showSnackbar("You're up to date (v${AppChangelog.CURRENT_VERSION_NAME})")
                                        is UpdateCheckResult.Error -> snackbar.showSnackbar(res.message)
                                    }
                                    isChecking = false
                                }
                            },
                        ) {
                            Text(if (isChecking) "Checking for Updates…" else "Check for Updates")
                        }
                    }
                }
            }
        }
    }
}
