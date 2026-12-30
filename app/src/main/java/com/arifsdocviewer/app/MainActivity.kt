package com.arifsdocviewer.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.arifsdocviewer.app.data.AppCacheManager
import com.arifsdocviewer.app.data.AppChangelog
import com.arifsdocviewer.app.data.AppSettings
import com.arifsdocviewer.app.data.AppSettingsRepository
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.PdfThumbnailCache
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.data.RecentFilesRepository
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.ui.components.ActionFeedbackHost
import com.arifsdocviewer.app.ui.components.AppUpdateDialog
import com.arifsdocviewer.app.ui.components.WhatsNewDialog
import com.arifsdocviewer.app.ui.components.rememberActionFeedbackState
import com.arifsdocviewer.app.update.AppUpdater
import com.arifsdocviewer.app.update.RemoteVersionInfo
import com.arifsdocviewer.app.update.UpdateCheckResult
import com.arifsdocviewer.app.ui.home.FilesScreen
import com.arifsdocviewer.app.ui.settings.SettingsScreen
import com.arifsdocviewer.app.ui.theme.ArifsDocViewerTheme
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import com.arifsdocviewer.app.ui.tools.PdfToolFlowScreen
import com.arifsdocviewer.app.ui.tools.PdfToolType
import com.arifsdocviewer.app.ui.tools.ToolsScreen
import com.arifsdocviewer.app.ui.viewer.DocxViewerScreen
import com.arifsdocviewer.app.ui.viewer.PdfViewerScreen
import com.arifsdocviewer.app.ui.viewer.PptxViewerScreen
import com.arifsdocviewer.app.ui.viewer.SpreadsheetViewerScreen
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch

private enum class HomeTab(val label: String) {
    FILES("Files"),
    TOOLS("Tools"),
}

private sealed class IncomingIntentPayload {
    data class SingleFile(val uri: Uri, val mimeType: String? = null) : IncomingIntentPayload()
    data class MultipleFiles(val uris: List<Uri>, val mimeType: String?) : IncomingIntentPayload()
}

private sealed class AppScreen {
    data object Home : AppScreen()
    data object Settings : AppScreen()
    data class Viewer(
        val uri: Uri,
        val fileName: String,
        val type: DocumentType,
        val initialPageIndex: Int = 0,
    ) : AppScreen()
    data class ToolFlow(
        val tool: PdfToolType,
        val sharedUris: List<Uri> = emptyList(),
        val previewOutputs: List<Pair<String, ByteArray>> = emptyList(),
        val previewStatus: String? = null,
    ) : AppScreen()
}

class MainActivity : ComponentActivity() {
    private var pendingIntentPayload by mutableStateOf<IncomingIntentPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val context = LocalContext.current
            val settingsRepo = remember(context) { AppSettingsRepository(context) }
            val loadedSettings by settingsRepo.settings.collectAsState(initial = null)
            val settings = loadedSettings ?: AppSettings()

            ArifsDocViewerTheme(
                appearanceMode = settings.appearanceMode,
                colorTheme = settings.colorTheme,
                motionEnabled = settings.motionEnabled,
            ) {
                ArifsDocViewerRoot(
                    settings = settings,
                    isSettingsLoaded = loadedSettings != null,
                    settingsRepository = settingsRepo,
                    incomingPayload = pendingIntentPayload,
                    onConsumeIncomingPayload = { pendingIntentPayload = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    pendingIntentPayload = IncomingIntentPayload.SingleFile(uri, intent.type)
                }
            }
            Intent.ACTION_SEND -> {
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                } ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                streamUri?.let { uri ->
                    pendingIntentPayload = IncomingIntentPayload.SingleFile(uri, intent.type)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }.orEmpty()
                if (uris.isNotEmpty()) {
                    pendingIntentPayload = IncomingIntentPayload.MultipleFiles(uris, intent.type)
                }
            }
        }
    }
}

@Composable
private fun ArifsDocViewerRoot(
    settings: AppSettings,
    isSettingsLoaded: Boolean,
    settingsRepository: AppSettingsRepository,
    incomingPayload: IncomingIntentPayload?,
    onConsumeIncomingPayload: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val motionEnabled = LocalMotionEnabled.current
    val repository = remember(context) { RecentFilesRepository(context) }
    val recentDocs by repository.recentDocuments.collectAsState(initial = emptyList())
    val homeFeedback = rememberActionFeedbackState()

    // Automatically prune stale temp/shared cache files older than 24 hours on launch
    LaunchedEffect(Unit) {
        AppCacheManager.pruneStaleCache(context)
    }

    var hasAllFilesAccess by remember { mutableStateOf(SafFileHelper.hasAllFilesAccess()) }
    var syncedFolderDocs by remember { mutableStateOf<List<RecentDocument>>(emptyList()) }
    var hiddenSyncedUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var syncNonce by remember { mutableIntStateOf(0) }
    var isScanningFolders by remember { mutableStateOf(true) }
    var notifyNextSyncDone by remember { mutableStateOf(false) }

    // Fallback Save As state for duplicating read-only SAF documents
    var pendingDuplicatePayload by remember { mutableStateOf<Pair<String, ByteArray>?>(null) }
    val duplicateSaveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*"),
    ) { destUri ->
        val payload = pendingDuplicatePayload
        pendingDuplicatePayload = null
        if (destUri != null && payload != null) {
            SafFileHelper.takePersistablePermissions(context, destUri)
            scope.launch {
                val ok = SafFileHelper.writeBytes(context, destUri, payload.second)
                if (ok) {
                    repository.recordOpened(destUri)
                    syncNonce++
                    homeFeedback.showSaved("Saved duplicate ${payload.first}")
                } else {
                    homeFeedback.showError("Could not save duplicate")
                }
            }
        }
    }

    // Refresh All Files Access & synced folders automatically whenever returning from Android Settings
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val granted = SafFileHelper.hasAllFilesAccess()
                if (granted != hasAllFilesAccess || granted) {
                    hasAllFilesAccess = granted
                    syncNonce++
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatically scan user-selected allowed folders + optionally root Downloads (only if enabled)
    LaunchedEffect(hasAllFilesAccess, settings.syncRootDownloads, settings.allowedFolders, syncNonce) {
        isScanningFolders = true
        val fromDownloads = if (hasAllFilesAccess && settings.syncRootDownloads) {
            SafFileHelper.scanDeviceDownloadsDirectly()
        } else emptyList()
        val fromSelectedFolders = settings.allowedFolders.flatMap { folder ->
            SafFileHelper.scanFolderForDocuments(context, folder.uriString)
        }
        val fromMediaStore = SafFileHelper.scanMediaStoreDownloads(context)
        val combined = fromSelectedFolders + fromDownloads + fromMediaStore
        syncedFolderDocs = combined
        isScanningFolders = false
        if (notifyNextSyncDone) {
            notifyNextSyncDone = false
            homeFeedback.showInfo("Synced ${combined.distinctBy { it.uriString }.size} documents")
        }
    }

    val downloadsActive = hasAllFilesAccess && settings.syncRootDownloads
    val effectiveSyncedLabel = when {
        downloadsActive && settings.allowedFolders.size == 1 ->
            "Downloads + ${settings.allowedFolders.first().label}"
        downloadsActive && settings.allowedFolders.size > 1 ->
            "Downloads + ${settings.allowedFolders.size} folders"
        downloadsActive -> "Downloads"
        settings.allowedFolders.size == 1 -> settings.allowedFolders.first().label
        settings.allowedFolders.size > 1 -> "${settings.allowedFolders.size} folders"
        else -> null
    }

    // Persist any transparent ExternalStorageProvider content:// -> live URI upgrades into RecentFilesRepository
    // so Remove/Delete/Rename/Pin always operate on the exact stored URI key.
    LaunchedEffect(recentDocs, syncedFolderDocs) {
        if (recentDocs.isEmpty() || syncedFolderDocs.isEmpty()) return@LaunchedEffect
        val syncedByUri = syncedFolderDocs.associateBy { it.uriString }
        val syncedByNameSize = syncedFolderDocs.associateBy { it.displayName to it.sizeBytes }
        val syncedByName = syncedFolderDocs.associateBy { it.displayName }
        for (recent in recentDocs) {
            if (recent.uriString.startsWith("content://com.android.externalstorage.documents/") &&
                syncedByUri[recent.uriString] == null
            ) {
                val matchedLive = syncedByNameSize[recent.displayName to recent.sizeBytes]
                    ?: if (recent.sizeBytes <= 0L) syncedByName[recent.displayName] else null
                if (matchedLive != null && matchedLive.uriString != recent.uriString) {
                    repository.renameRecent(
                        oldUriString = recent.uriString,
                        newUriString = matchedLive.uriString,
                        newDisplayName = matchedLive.displayName,
                    )
                }
            }
        }
    }

    // Unified document list: recents (with pin, lastOpened, lastPageIndex preserved) enriched with live folder timestamps.
    // If an older ExternalStorageProvider content:// recent matches a live synced file:// or tree document,
    // transparently upgrade to the readable live URI so expired grants never shadow working synced files.
    val allDocuments = remember(recentDocs, syncedFolderDocs, hiddenSyncedUris) {
        val syncedByUri = syncedFolderDocs.associateBy { it.uriString }
        val syncedByNameSize = syncedFolderDocs.associateBy { it.displayName to it.sizeBytes }
        val syncedByName = syncedFolderDocs.associateBy { it.displayName }
        val byUri = LinkedHashMap<String, RecentDocument>()
        recentDocs.forEach { recent ->
            if (recent.uriString in hiddenSyncedUris) return@forEach
            val directLive = syncedByUri[recent.uriString]
            val isExternalSafDoc = recent.uriString.startsWith("content://com.android.externalstorage.documents/")
            val matchedLive = directLive ?: if (isExternalSafDoc) {
                syncedByNameSize[recent.displayName to recent.sizeBytes]
                    ?: if (recent.sizeBytes <= 0L) syncedByName[recent.displayName] else null
            } else null

            val resolved = if (matchedLive != null) {
                recent.copy(
                    uriString = matchedLive.uriString,
                    sizeBytes = if (matchedLive.sizeBytes > 0L) matchedLive.sizeBytes else recent.sizeBytes,
                    modifiedEpochMs = matchedLive.modifiedEpochMs.takeIf { it > 0L } ?: recent.modifiedEpochMs,
                    addedEpochMs = matchedLive.addedEpochMs.takeIf { it > 0L } ?: recent.addedEpochMs,
                )
            } else {
                recent
            }
            if (resolved.uriString in hiddenSyncedUris) return@forEach
            byUri.putIfAbsent(resolved.uriString, resolved)
        }
        val seenNameSize = byUri.values.map { it.displayName to it.sizeBytes }.toMutableSet()
        for (doc in syncedFolderDocs) {
            if (doc.uriString in hiddenSyncedUris) continue
            if (doc.uriString !in byUri && (doc.displayName to doc.sizeBytes) !in seenNameSize) {
                byUri[doc.uriString] = doc
                seenNameSize.add(doc.displayName to doc.sizeBytes)
            }
        }
        byUri.values.toList()
    }

    var activeTab by remember { mutableStateOf(HomeTab.FILES) }
    var currentScreen by remember { mutableStateOf<AppScreen>(AppScreen.Home) }
    var showFirstLaunchChangelog by remember { mutableStateOf(false) }
    var hasCheckedChangelog by remember { mutableStateOf(false) }
    var staleUriBeingRelinked by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isSettingsLoaded, settings.lastSeenChangelogVersionCode, currentScreen) {
        if (isSettingsLoaded && !hasCheckedChangelog && currentScreen == AppScreen.Home) {
            hasCheckedChangelog = true
            if (AppChangelog.shouldShowOnLaunch(settings.lastSeenChangelogVersionCode)) {
                showFirstLaunchChangelog = true
            }
        }
    }

    var availableUpdate by remember { mutableStateOf<RemoteVersionInfo?>(null) }

    LaunchedEffect(Unit) {
        val installedCode = AppUpdater.getInstalledVersionCode(context)
            .takeIf { it > 0 } ?: AppChangelog.CURRENT_VERSION_CODE
        val result = AppUpdater.checkForUpdate(
            versionJsonUrl = BuildConfig.UPDATE_VERSION_URL,
            installedVersionCode = installedCode,
        )
        if (result is UpdateCheckResult.UpdateAvailable) {
            availableUpdate = result.info
        }
    }

    if (showFirstLaunchChangelog) {
        WhatsNewDialog(
            changelog = AppChangelog.currentReleaseFor(com.arifsdocviewer.app.data.AppPlatform.ANDROID),
            onDismiss = {
                showFirstLaunchChangelog = false
                scope.launch {
                    settingsRepository.markChangelogSeen(AppChangelog.CURRENT_VERSION_CODE)
                }
            },
        )
    } else {
        availableUpdate?.let { remote ->
            AppUpdateDialog(
                currentVersionName = BuildConfig.VERSION_NAME,
                remoteInfo = remote,
                onDismiss = { availableUpdate = null },
            )
        }
    }

    // Pressing system Back while on Tools tab always returns to the Files landing page before exiting
    BackHandler(enabled = currentScreen == AppScreen.Home && activeTab != HomeTab.FILES) {
        activeTab = HomeTab.FILES
    }

    suspend fun openUriInternal(uri: Uri, overridePageIndex: Int? = null) {
        // If an expired ExternalStorageProvider URI can be resolved to an accessible on-device File,
        // upgrade it cleanly before opening and update Recents so future opens succeed immediately.
        val effectiveUri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (uri.scheme != "file") {
                val directSafOk = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
                if (!directSafOk) {
                    SafFileHelper.resolveAccessibleFallbackFile(uri)?.let { file ->
                        val upgraded = Uri.fromFile(file)
                        repository.renameRecent(uri.toString(), upgraded.toString(), file.name)
                        return@withContext upgraded
                    }
                    return@withContext uri
                }
                return@withContext SafFileHelper.persistTransientUriIfNeeded(context, uri)
            }
            uri
        }
        val meta = repository.recordOpened(effectiveUri)
        if (overridePageIndex != null && overridePageIndex > 0) {
            repository.updateLastPage(effectiveUri.toString(), overridePageIndex)
        }
        val savedPage = overridePageIndex?.takeIf { it > 0 }
            ?: repository.getLastPage(effectiveUri.toString())
        currentScreen = AppScreen.Viewer(
            uri = effectiveUri,
            fileName = meta.displayName,
            type = meta.type,
            initialPageIndex = savedPage,
        )
    }

    fun openUri(uri: Uri) {
        scope.launch { openUriInternal(uri) }
    }

    // Direct camera scanner launcher for Scan to PDF (skips intermediate page completely)
    val directScannerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pdfUri = scanResult?.pdf?.uri
            if (pdfUri != null) {
                scope.launch {
                    homeFeedback.showLoading("Preparing scanned PDF preview…")
                    runCatching {
                        SafFileHelper.readBytes(context, pdfUri)
                    }.onSuccess { bytes ->
                        homeFeedback.dismiss()
                        val pages = scanResult.pdf?.pageCount ?: 1
                        currentScreen = AppScreen.ToolFlow(
                            tool = PdfToolType.SCAN_TO_PDF,
                            previewOutputs = listOf("scanned_document.pdf" to bytes),
                            previewStatus = "Scanned $pages page(s) to PDF.",
                        )
                    }.onFailure { err ->
                        homeFeedback.showError(err.message ?: "Failed to read scanned PDF")
                    }
                }
            }
        }
    }

    fun launchDirectCameraScanner() {
        if (activity == null) {
            homeFeedback.showError("Scanner requires an Activity context")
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
                directScannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { e ->
                homeFeedback.showError(e.message ?: "Document scanner unavailable on this device")
            }
    }

    LaunchedEffect(incomingPayload) {
        when (incomingPayload) {
            is IncomingIntentPayload.SingleFile -> {
                val resolvedMime = incomingPayload.mimeType
                    ?.takeUnless { it == "*/*" || it == "application/octet-stream" }
                    ?: runCatching { context.contentResolver.getType(incomingPayload.uri) }.getOrNull()
                if (resolvedMime?.startsWith("image/") == true) {
                    activeTab = HomeTab.TOOLS
                    currentScreen = AppScreen.ToolFlow(PdfToolType.JPG_TO_PDF, listOf(incomingPayload.uri))
                } else {
                    openUri(incomingPayload.uri)
                }
                onConsumeIncomingPayload()
            }
            is IncomingIntentPayload.MultipleFiles -> {
                val rawMime = incomingPayload.mimeType
                    ?.takeUnless { it == "*/*" || it == "application/octet-stream" }
                val allImages = if (rawMime != null) {
                    rawMime.startsWith("image/")
                } else {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val imageExts = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif")
                        incomingPayload.uris.all { uri ->
                            val resolved = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                            if (resolved != null && resolved != "*/*" && resolved != "application/octet-stream") {
                                resolved.startsWith("image/")
                            } else {
                                val ext = SafFileHelper.getMetadata(context, uri).displayName
                                    .substringAfterLast('.', "").lowercase()
                                ext in imageExts
                            }
                        }
                    }
                }
                val targetTool = if (allImages) PdfToolType.JPG_TO_PDF else PdfToolType.MERGE_PDF
                activeTab = HomeTab.TOOLS
                currentScreen = AppScreen.ToolFlow(targetTool, incomingPayload.uris)
                onConsumeIncomingPayload()
            }
            null -> Unit
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val stale = staleUriBeingRelinked
        staleUriBeingRelinked = null
        if (uri != null) {
            if (stale != null && stale != uri.toString()) {
                scope.launch {
                    val preservedPage = repository.getLastPage(stale)
                    repository.removeRecent(stale)
                    openUriInternal(uri, overridePageIndex = preservedPage.takeIf { it > 0 })
                }
            } else {
                openUri(uri)
            }
        }
    }

    val selectFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            val label = SafFileHelper.resolveFolderLabel(context, treeUri)
            scope.launch {
                settingsRepository.addAllowedFolder(treeUri.toString(), label)
                syncNonce++
                homeFeedback.showSaved("Linked folder: $label")
            }
        }
    }

    // Opaque themed root Surface guarantees zero raw-window background flash during screen transitions
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
    ) {
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                expressiveScreenTransition(
                    from = initialState,
                    to = targetState,
                    motionEnabled = motionEnabled,
                )
            },
            label = "mainScreenTransition",
        ) { screen ->
            when (screen) {
                AppScreen.Home -> {
                    Scaffold(
                        snackbarHost = { ActionFeedbackHost(homeFeedback) },
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = activeTab == HomeTab.FILES,
                                    onClick = { activeTab = HomeTab.FILES },
                                    icon = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                                    label = { Text(HomeTab.FILES.label) },
                                )
                                NavigationBarItem(
                                    selected = activeTab == HomeTab.TOOLS,
                                    onClick = { activeTab = HomeTab.TOOLS },
                                    icon = { Icon(Icons.Outlined.Build, contentDescription = null) },
                                    label = { Text(HomeTab.TOOLS.label) },
                                )
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = innerPadding.calculateBottomPadding()),
                        ) {
                            AnimatedContent(
                                targetState = activeTab,
                                transitionSpec = {
                                    if (!motionEnabled) {
                                        fadeIn(ExpressiveMotion.effectsFadeIn(false)) togetherWith
                                            fadeOut(ExpressiveMotion.effectsFadeOut(false))
                                    } else {
                                        val dir = if (targetState == HomeTab.TOOLS) 1 else -1
                                        (slideInHorizontally(ExpressiveMotion.spatialOffset(true)) { dir * it / 6 } +
                                            fadeIn(ExpressiveMotion.effectsFadeIn(true, 200))) togetherWith
                                            (slideOutHorizontally(ExpressiveMotion.spatialOffset(true)) { -dir * it / 8 } +
                                                fadeOut(ExpressiveMotion.effectsFadeOut(true, 150)))
                                    }
                                },
                                label = "homeTabTransition",
                            ) { tab ->
                                when (tab) {
                                    HomeTab.FILES -> FilesScreen(
                                        recentDocuments = allDocuments,
                                        watchedFolderLabel = effectiveSyncedLabel,
                                        isScanning = isScanningFolders,
                                        viewMode = settings.filesViewMode,
                                        sortField = settings.fileSortField,
                                        sortAscending = settings.fileSortAscending,
                                        onToggleViewMode = { mode ->
                                            scope.launch { settingsRepository.setFilesViewMode(mode) }
                                        },
                                        onSelectSort = { field, asc ->
                                            scope.launch { settingsRepository.setFileSort(field, asc) }
                                        },
                                        onSelectFolders = {
                                            selectFolderLauncher.launch(SafFileHelper.downloadsInitialUri())
                                        },
                                        onAllowDownloadsFolder = {
                                            SafFileHelper.openAllFilesAccessSettings(context)
                                        },
                                        onRefreshFolder = {
                                            notifyNextSyncDone = true
                                            homeFeedback.showLoading("Refreshing folders…")
                                            syncNonce++
                                        },
                                        onOpenFilePicker = {
                                            openDocumentLauncher.launch(DocumentType.supportedOpenMimeTypes)
                                        },
                                        onOpenRecent = { recent ->
                                            openUri(Uri.parse(recent.uriString))
                                        },
                                        onTogglePin = { doc ->
                                            scope.launch {
                                                if (recentDocs.none { it.uriString == doc.uriString }) {
                                                    repository.recordOpened(Uri.parse(doc.uriString))
                                                }
                                                repository.togglePin(doc.uriString)
                                                homeFeedback.showInfo(
                                                    if (doc.isPinned) "Unpinned ${doc.displayName}" else "Pinned ${doc.displayName}",
                                                )
                                            }
                                        },
                                        onRenameFile = { doc, newName ->
                                            scope.launch {
                                                homeFeedback.showLoading("Renaming…")
                                                val cleanName = SafFileHelper.sanitizeFileName(newName)
                                                val renamedUri = SafFileHelper.renameFile(
                                                    context = context,
                                                    uri = Uri.parse(doc.uriString),
                                                    newName = cleanName,
                                                )
                                                if (renamedUri != null) {
                                                    SafFileHelper.takePersistablePermissions(context, renamedUri)
                                                    PdfThumbnailCache.invalidate(doc.uriString)
                                                    repository.renameRecent(doc.uriString, renamedUri.toString(), cleanName)
                                                    syncNonce++
                                                    homeFeedback.showSaved("Renamed to $cleanName")
                                                } else {
                                                    homeFeedback.showError("Cannot rename this file (read-only or name exists)")
                                                }
                                            }
                                        },
                                        onDuplicateFile = { doc ->
                                            scope.launch {
                                                homeFeedback.showLoading("Duplicating ${doc.displayName}…")
                                                val copyName = SafFileHelper.buildDuplicateFileName(doc.displayName)
                                                val createdUri = SafFileHelper.duplicateFile(
                                                    context = context,
                                                    uri = Uri.parse(doc.uriString),
                                                    copyFileName = copyName,
                                                    mimeType = doc.type.mimeType,
                                                    defaultSaveFolderUri = settings.defaultSaveFolderUri,
                                                )
                                                if (createdUri != null) {
                                                    repository.recordOpened(createdUri)
                                                    syncNonce++
                                                    homeFeedback.showSaved("Duplicated as $copyName")
                                                } else {
                                                    val bytes = runCatching {
                                                        SafFileHelper.readBytes(context, Uri.parse(doc.uriString))
                                                    }.getOrNull()
                                                    if (bytes != null) {
                                                        pendingDuplicatePayload = copyName to bytes
                                                        homeFeedback.showInfo("Choose where to save copy")
                                                        duplicateSaveAsLauncher.launch(copyName)
                                                    } else {
                                                        homeFeedback.showError("Could not read file to duplicate")
                                                    }
                                                }
                                            }
                                        },
                                        onRemoveFromApp = { doc ->
                                            hiddenSyncedUris = hiddenSyncedUris + doc.uriString
                                            scope.launch {
                                                repository.removeRecent(doc.uriString)
                                                homeFeedback.showDeleted("Removed ${doc.displayName} from app")
                                            }
                                        },
                                        onDeleteFromDevice = { doc ->
                                            scope.launch {
                                                homeFeedback.showLoading("Deleting ${doc.displayName}…")
                                                val deleted = SafFileHelper.deleteFileFromDevice(
                                                    context,
                                                    Uri.parse(doc.uriString),
                                                )
                                                if (deleted) {
                                                    PdfThumbnailCache.invalidate(doc.uriString)
                                                    hiddenSyncedUris = hiddenSyncedUris + doc.uriString
                                                    repository.removeRecent(doc.uriString)
                                                    syncNonce++
                                                    homeFeedback.showDeleted("Deleted ${doc.displayName} from device")
                                                } else {
                                                    homeFeedback.showError("Couldn't delete file from storage")
                                                }
                                            }
                                        },
                                        onBatchMergePdfs = { pdfDocs ->
                                            val uris = pdfDocs.map { Uri.parse(it.uriString) }
                                            if (uris.size >= 2) {
                                                activeTab = HomeTab.TOOLS
                                                currentScreen = AppScreen.ToolFlow(
                                                    tool = PdfToolType.MERGE_PDF,
                                                    sharedUris = uris,
                                                )
                                            }
                                        },
                                        onBatchShareFiles = { batch ->
                                            scope.launch {
                                                homeFeedback.showLoading("Preparing ${batch.size} files to share…")
                                                val ok = SafFileHelper.shareMultipleFiles(context, batch)
                                                if (ok) {
                                                    homeFeedback.dismiss()
                                                } else {
                                                    homeFeedback.showError("Could not share selected files")
                                                }
                                            }
                                        },
                                        onBatchRemoveFromApp = { batch ->
                                            hiddenSyncedUris = hiddenSyncedUris + batch.map { it.uriString }
                                            scope.launch {
                                                batch.forEach { repository.removeRecent(it.uriString) }
                                                homeFeedback.showDeleted("Removed ${batch.size} files from app")
                                            }
                                        },
                                        onBatchDeleteFromDevice = { batch ->
                                            scope.launch {
                                                homeFeedback.showLoading("Deleting ${batch.size} files…")
                                                var deletedCount = 0
                                                batch.forEach { doc ->
                                                    val ok = SafFileHelper.deleteFileFromDevice(context, Uri.parse(doc.uriString))
                                                    if (ok) {
                                                        deletedCount++
                                                        PdfThumbnailCache.invalidate(doc.uriString)
                                                        hiddenSyncedUris = hiddenSyncedUris + doc.uriString
                                                        repository.removeRecent(doc.uriString)
                                                    }
                                                }
                                                syncNonce++
                                                if (deletedCount > 0) {
                                                    homeFeedback.showDeleted("Deleted $deletedCount of ${batch.size} files from device")
                                                } else {
                                                    homeFeedback.showError("Couldn't delete selected files from storage")
                                                }
                                            }
                                        },
                                        onOpenSettings = { currentScreen = AppScreen.Settings },
                                    )

                                    HomeTab.TOOLS -> ToolsScreen(
                                        onSelectTool = { tool ->
                                            if (tool == PdfToolType.SCAN_TO_PDF) {
                                                launchDirectCameraScanner()
                                            } else {
                                                currentScreen = AppScreen.ToolFlow(tool)
                                            }
                                        },
                                        onOpenSettings = { currentScreen = AppScreen.Settings },
                                    )
                                }
                            }
                        }
                    }
                }

                AppScreen.Settings -> {
                    SettingsScreen(
                        settings = settings,
                        settingsRepository = settingsRepository,
                        onNavigateBack = { currentScreen = AppScreen.Home },
                    )
                }

                is AppScreen.Viewer -> {
                    val closeViewer: () -> Unit = {
                        activeTab = HomeTab.FILES
                        currentScreen = AppScreen.Home
                    }
                    val reselectFile: () -> Unit = {
                        staleUriBeingRelinked = screen.uri.toString()
                        openDocumentLauncher.launch(DocumentType.supportedOpenMimeTypes)
                    }
                    val removeStaleFromRecents: () -> Unit = {
                        val staleStr = screen.uri.toString()
                        hiddenSyncedUris = hiddenSyncedUris + staleStr
                        scope.launch {
                            repository.removeRecent(staleStr)
                            homeFeedback.showDeleted("Removed ${screen.fileName} from Recents")
                        }
                        closeViewer()
                    }
                    val recordSavedDocument: (Uri) -> Unit = { savedUri ->
                        scope.launch {
                            repository.recordOpened(savedUri)
                            syncNonce++
                        }
                    }
                    when (screen.type) {
                        DocumentType.PDF -> PdfViewerScreen(
                            uri = screen.uri,
                            fileName = screen.fileName,
                            settings = settings,
                            settingsRepository = settingsRepository,
                            initialPageIndex = screen.initialPageIndex,
                            onPageChanged = { page ->
                                scope.launch { repository.updateLastPage(screen.uri.toString(), page) }
                            },
                            onDocumentSaved = recordSavedDocument,
                            onReselectFile = reselectFile,
                            onRemoveFromRecents = removeStaleFromRecents,
                            onNavigateBack = closeViewer,
                        )

                        DocumentType.DOCX -> DocxViewerScreen(
                            uri = screen.uri,
                            fileName = screen.fileName,
                            onDocumentSaved = recordSavedDocument,
                            onReselectFile = reselectFile,
                            onRemoveFromRecents = removeStaleFromRecents,
                            onNavigateBack = closeViewer,
                        )

                        DocumentType.XLSX -> SpreadsheetViewerScreen(
                            uri = screen.uri,
                            fileName = screen.fileName,
                            isCsv = false,
                            onDocumentSaved = recordSavedDocument,
                            onReselectFile = reselectFile,
                            onRemoveFromRecents = removeStaleFromRecents,
                            onNavigateBack = closeViewer,
                        )

                        DocumentType.CSV -> SpreadsheetViewerScreen(
                            uri = screen.uri,
                            fileName = screen.fileName,
                            isCsv = true,
                            onDocumentSaved = recordSavedDocument,
                            onReselectFile = reselectFile,
                            onRemoveFromRecents = removeStaleFromRecents,
                            onNavigateBack = closeViewer,
                        )

                        DocumentType.PPTX -> PptxViewerScreen(
                            uri = screen.uri,
                            fileName = screen.fileName,
                            onDocumentSaved = recordSavedDocument,
                            onReselectFile = reselectFile,
                            onRemoveFromRecents = removeStaleFromRecents,
                            onNavigateBack = closeViewer,
                        )

                        DocumentType.UNKNOWN -> PdfViewerScreen(
                            uri = screen.uri,
                            fileName = screen.fileName,
                            settings = settings,
                            settingsRepository = settingsRepository,
                            initialPageIndex = screen.initialPageIndex,
                            onPageChanged = { page ->
                                scope.launch { repository.updateLastPage(screen.uri.toString(), page) }
                            },
                            onDocumentSaved = recordSavedDocument,
                            onReselectFile = reselectFile,
                            onRemoveFromRecents = removeStaleFromRecents,
                            onNavigateBack = closeViewer,
                        )
                    }
                }

                is AppScreen.ToolFlow -> {
                    PdfToolFlowScreen(
                        tool = screen.tool,
                        recentDocuments = allDocuments,
                        settings = settings,
                        isScanning = isScanningFolders,
                        onToggleViewMode = { mode ->
                            scope.launch { settingsRepository.setFilesViewMode(mode) }
                        },
                        onSelectSort = { field, asc ->
                            scope.launch { settingsRepository.setFileSort(field, asc) }
                        },
                        initialSharedUris = screen.sharedUris,
                        initialPreviewOutputs = screen.previewOutputs,
                        initialPreviewStatus = screen.previewStatus,
                        onNavigateBack = { currentScreen = AppScreen.Home },
                        onOpenGeneratedPdf = { uri, name ->
                            scope.launch {
                                repository.recordOpened(uri)
                                syncNonce++
                                activeTab = HomeTab.FILES
                                currentScreen = AppScreen.Viewer(uri, name, DocumentType.PDF)
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Cohesive Material 3 Expressive layered screen transitions:
 * - Uses critically damped effects curves for opacity (never underdamped springs on alpha).
 * - Layers forward screens on top (targetContentZIndex = 1f) while the base screen gently recedes,
 *   and peels the top screen cleanly back off on Back (targetContentZIndex = 0f).
 */
private fun expressiveScreenTransition(
    from: AppScreen,
    to: AppScreen,
    motionEnabled: Boolean,
): ContentTransform {
    if (!motionEnabled) {
        return ContentTransform(
            targetContentEnter = fadeIn(ExpressiveMotion.effectsFadeIn(false)),
            initialContentExit = fadeOut(ExpressiveMotion.effectsFadeOut(false)),
            targetContentZIndex = if (to !is AppScreen.Home) 1f else 0f,
        )
    }

    // Opening a document: layered container-style zoom + subtle lift on top of receding Home
    if (to is AppScreen.Viewer) {
        return ContentTransform(
            targetContentEnter = scaleIn(ExpressiveMotion.spatialScale(true), initialScale = 0.92f) +
                slideInVertically(ExpressiveMotion.spatialOffset(true)) { it / 16 } +
                fadeIn(ExpressiveMotion.effectsFadeIn(true, 220)),
            initialContentExit = scaleOut(ExpressiveMotion.spatialScale(true), targetScale = 0.95f) +
                fadeOut(ExpressiveMotion.effectsFadeOut(true, 220), targetAlpha = 0.72f),
            targetContentZIndex = 1f,
        )
    }

    // Closing a document: Viewer peels smoothly down off the top while Home springs forward underneath
    if (from is AppScreen.Viewer && to is AppScreen.Home) {
        return ContentTransform(
            targetContentEnter = scaleIn(ExpressiveMotion.spatialScale(true), initialScale = 0.95f) +
                fadeIn(ExpressiveMotion.effectsFadeIn(true, 220), initialAlpha = 0.72f),
            initialContentExit = scaleOut(ExpressiveMotion.spatialScale(true), targetScale = 0.92f) +
                slideOutVertically(ExpressiveMotion.spatialOffset(true)) { it / 16 } +
                fadeOut(ExpressiveMotion.effectsFadeOut(true, 180)),
            targetContentZIndex = 0f,
        )
    }

    // Pushing forward into Settings or any PDF Tool: layered M3 Expressive Shared-Axis X + subtle scale
    if (to !is AppScreen.Home) {
        return ContentTransform(
            targetContentEnter = slideInHorizontally(ExpressiveMotion.spatialOffset(true)) { it / 4 } +
                scaleIn(ExpressiveMotion.spatialScale(true), initialScale = 0.96f) +
                fadeIn(ExpressiveMotion.effectsFadeIn(true, 220)),
            initialContentExit = slideOutHorizontally(ExpressiveMotion.spatialOffset(true)) { -it / 10 } +
                scaleOut(ExpressiveMotion.spatialScale(true), targetScale = 0.95f) +
                fadeOut(ExpressiveMotion.effectsFadeOut(true, 220), targetAlpha = 0.72f),
            targetContentZIndex = 1f,
        )
    }

    // Returning back from Settings or PDF Tool to Home: top screen peels cleanly off to the right
    return ContentTransform(
        targetContentEnter = slideInHorizontally(ExpressiveMotion.spatialOffset(true)) { -it / 10 } +
            scaleIn(ExpressiveMotion.spatialScale(true), initialScale = 0.95f) +
            fadeIn(ExpressiveMotion.effectsFadeIn(true, 220), initialAlpha = 0.72f),
        initialContentExit = slideOutHorizontally(ExpressiveMotion.spatialOffset(true)) { it / 4 } +
            scaleOut(ExpressiveMotion.spatialScale(true), targetScale = 0.96f) +
            fadeOut(ExpressiveMotion.effectsFadeOut(true, 180)),
        targetContentZIndex = 0f,
    )
}
