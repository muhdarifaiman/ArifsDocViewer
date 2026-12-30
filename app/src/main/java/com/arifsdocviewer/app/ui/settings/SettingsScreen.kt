package com.arifsdocviewer.app.ui.settings

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.BuildConfig
import com.arifsdocviewer.app.data.AppCacheManager
import com.arifsdocviewer.app.data.AppChangelog
import com.arifsdocviewer.app.data.AppSettings
import com.arifsdocviewer.app.data.AppSettingsRepository
import com.arifsdocviewer.app.data.AppearanceMode
import com.arifsdocviewer.app.data.CacheStats
import com.arifsdocviewer.app.data.ColorThemePreset
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.engine.pdf.ImageMarginOption
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import com.arifsdocviewer.app.ui.components.ActionFeedbackHost
import com.arifsdocviewer.app.ui.components.AppUpdateDialog
import com.arifsdocviewer.app.ui.components.CompressionSliderCard
import com.arifsdocviewer.app.ui.components.ConversionPagePreviewCard
import com.arifsdocviewer.app.ui.components.WhatsNewDialog
import com.arifsdocviewer.app.ui.components.rememberActionFeedbackState
import com.arifsdocviewer.app.ui.theme.ExpressiveMotion
import com.arifsdocviewer.app.ui.theme.LocalMotionEnabled
import com.arifsdocviewer.app.ui.theme.expressivePressScale
import com.arifsdocviewer.app.ui.theme.previewSwatches
import com.arifsdocviewer.app.update.AppUpdater
import com.arifsdocviewer.app.update.RemoteVersionInfo
import com.arifsdocviewer.app.update.UpdateCheckResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    settingsRepository: AppSettingsRepository,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedback = rememberActionFeedbackState()
    var showChangelogDialog by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var pendingUpdateInfo by remember { mutableStateOf<RemoteVersionInfo?>(null) }
    var cacheStats by remember { mutableStateOf<CacheStats?>(null) }
    var downloadsAllowed by remember { mutableStateOf(SafFileHelper.hasAllFilesAccess()) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                downloadsAllowed = SafFileHelper.hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        cacheStats = AppCacheManager.computeCacheStats(context)
    }
    val systemDark = isSystemInDarkTheme()
    val previewDark = when (settings.appearanceMode) {
        AppearanceMode.SYSTEM -> systemDark
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK, AppearanceMode.AMOLED -> true
    }

    // Pressing system Back in Settings always returns to Home instead of exiting the app
    BackHandler(onBack = onNavigateBack)

    val saveFolderPicker = rememberLauncherForActivityResult(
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
                settingsRepository.setDefaultSaveFolder(treeUri.toString(), label)
                feedback.showSaved("Default save folder: $label")
            }
        }
    }

    val addAllowedFolderPicker = rememberLauncherForActivityResult(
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
                feedback.showSaved("Added folder: $label")
            }
        }
    }

    Scaffold(
        snackbarHost = { ActionFeedbackHost(feedback) },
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // 1. Appearance & Visual Color Palette Swatches
            item {
                SettingsSection("Appearance") {
                    Text(
                        text = "Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppearanceMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.appearanceMode == mode,
                                onClick = { scope.launch { settingsRepository.setAppearanceMode(mode) } },
                                label = { Text(mode.label) },
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Color Palette",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ColorThemePreset.entries.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEach { preset ->
                                    ColorPaletteSwatchCard(
                                        preset = preset,
                                        selected = settings.colorTheme == preset,
                                        useDark = previewDark,
                                        onClick = { scope.launch { settingsRepository.setColorTheme(preset) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Motion & Material Expressive Animations
            item {
                SettingsSection("Motion") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Expressive Animations", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (settings.motionEnabled) {
                                    "Lively Material 3 spring transitions and tactile feedback"
                                } else {
                                    "Reduced motion — instant transitions everywhere"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.motionEnabled,
                            onCheckedChange = { enabled ->
                                scope.launch { settingsRepository.setMotionEnabled(enabled) }
                            },
                        )
                    }
                }
            }

            // 3. Granular Folder Access Control (Selected Folders + Optional Root Downloads)
            item {
                SettingsSection("Folder Access & Auto-Populate") {
                    Text(
                        text = "Selected Folders (Recommended)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Grant access only to the exact folders you pick — no all-files permission required.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))

                    if (settings.allowedFolders.isEmpty()) {
                        Text(
                            text = "No folders selected yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            settings.allowedFolders.forEach { folder ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = folder.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = {
                                                val stillUsedAsSaveDest = settings.defaultSaveFolderUri == folder.uriString
                                                if (!stillUsedAsSaveDest) {
                                                    SafFileHelper.releaseFolderPermission(context, folder.uriString)
                                                }
                                                scope.launch {
                                                    settingsRepository.removeAllowedFolder(folder.uriString)
                                                    feedback.showDeleted(
                                                        if (stillUsedAsSaveDest) {
                                                            "Removed ${folder.label} from watched folders"
                                                        } else {
                                                            "Removed ${folder.label} & revoked access"
                                                        },
                                                    )
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Remove folder access",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { addAllowedFolderPicker.launch(SafFileHelper.downloadsInitialUri()) },
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Folder")
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "Root Downloads Access (Optional)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (downloadsAllowed) {
                            "Only scans your Downloads folder when toggled on — never scans unrelated storage."
                        } else {
                            "Only needed if you want to sync the root Downloads folder (Android restricts selecting root Downloads in the folder picker)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))

                    if (downloadsAllowed) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Sync root Downloads folder",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = settings.syncRootDownloads,
                                onCheckedChange = { enabled ->
                                    scope.launch { settingsRepository.setSyncRootDownloads(enabled) }
                                },
                            )
                        }
                        TextButton(
                            onClick = { SafFileHelper.openAllFilesAccessSettings(context) },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            Text("Manage system permission")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { SafFileHelper.openAllFilesAccessSettings(context) },
                        ) {
                            Icon(Icons.Outlined.FolderShared, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Allow Root Downloads")
                        }
                    }
                }
            }

            // 4. Default Saving Destination
            item {
                SettingsSection("Default Saving Destination") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ask where to save every time", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (settings.askWhereToSaveEveryTime) {
                                    "Opens Android's Save As dialog for every export"
                                } else {
                                    "Saves automatically to ${settings.defaultSaveFolderLabel}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.askWhereToSaveEveryTime,
                            onCheckedChange = { ask ->
                                if (!ask && settings.defaultSaveFolderUri == null) {
                                    saveFolderPicker.launch(SafFileHelper.downloadsInitialUri())
                                } else {
                                    scope.launch { settingsRepository.setAskWhereToSaveEveryTime(ask) }
                                }
                            },
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(onClick = { saveFolderPicker.launch(SafFileHelper.downloadsInitialUri()) }) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (settings.defaultSaveFolderUri == null) "Choose Folder" else "Change Folder (${settings.defaultSaveFolderLabel})",
                            )
                        }
                        if (settings.defaultSaveFolderUri != null) {
                            IconButton(onClick = {
                                scope.launch {
                                    settingsRepository.setDefaultSaveFolder(null, "Ask every time")
                                    feedback.showDeleted("Cleared default save folder")
                                }
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear default folder")
                            }
                        }
                    }
                }
            }

            // 5. Conversion & PDF Defaults (with Live Preview & Slider)
            item {
                SettingsSection("Conversion & PDF Defaults") {
                    ConversionPagePreviewCard(
                        pageSize = settings.defaultPageSize,
                        marginOption = settings.defaultImageMargin,
                        qualityPercent = settings.compressionQualityPercent,
                    )

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Default Page Size (Images & Exports)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PageSizeOption.entries.forEach { size ->
                            FilterChip(
                                selected = settings.defaultPageSize == size,
                                onClick = { scope.launch { settingsRepository.setDefaultPageSize(size) } },
                                label = { Text(size.label) },
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Default Image Margin",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageMarginOption.entries.forEach { margin ->
                            FilterChip(
                                selected = settings.defaultImageMargin == margin,
                                onClick = { scope.launch { settingsRepository.setDefaultImageMargin(margin) } },
                                label = { Text(margin.label) },
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Default Compression Quality",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    CompressionSliderCard(
                        qualityPercent = settings.compressionQualityPercent,
                        onQualityChange = { q ->
                            scope.launch { settingsRepository.setCompressionQualityPercent(q) }
                        },
                    )
                }
            }

            // 6. Saved Signature management
            if (settings.savedSignatureJson != null) {
                item {
                    SettingsSection("Saved Signature") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "Reusable PDF signature is saved on this device.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(onClick = {
                                scope.launch {
                                    settingsRepository.setSavedSignature(null)
                                    feedback.showDeleted("Cleared saved signature")
                                }
                            }) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            // 7. Storage & Cache
            item {
                SettingsSection("Storage & Cache") {
                    val stats = cacheStats
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (stats != null) {
                                    "Cache used: ${SafFileHelper.formatFileSize(stats.diskBytes)} (${stats.fileCount} temp ${if (stats.fileCount == 1) "file" else "files"})"
                                } else {
                                    "Calculating cache size…"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Stale temp & shared files older than 24h are cleaned automatically on launch.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val freed = AppCacheManager.clearAllCache(context)
                                    cacheStats = AppCacheManager.computeCacheStats(context)
                                    val msg = if (freed > 0L) {
                                        "Cleared ${SafFileHelper.formatFileSize(freed)} cache"
                                    } else {
                                        "Cleared thumbnail cache"
                                    }
                                    feedback.showSaved(msg)
                                }
                            },
                        ) {
                            Text("Clear Cache")
                        }
                    }
                }
            }

            // 8. About, Updates & Changelog
            item {
                SettingsSection("About & Updates") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Arif's DocuTools",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { showChangelogDialog = true }) {
                            Text("What's New")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        enabled = !isCheckingUpdate,
                        onClick = {
                            scope.launch {
                                isCheckingUpdate = true
                                feedback.showLoading("Checking for updates…")
                                val installedCode = AppUpdater.getInstalledVersionCode(context)
                                    .takeIf { it > 0 } ?: BuildConfig.VERSION_CODE
                                when (
                                    val result = AppUpdater.checkForUpdate(
                                        versionJsonUrl = BuildConfig.UPDATE_VERSION_URL,
                                        installedVersionCode = installedCode,
                                    )
                                ) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        feedback.dismiss()
                                        pendingUpdateInfo = result.info
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        feedback.showSaved("You're up to date (v${BuildConfig.VERSION_NAME})")
                                    }
                                    is UpdateCheckResult.Error -> {
                                        feedback.showError(result.message)
                                    }
                                }
                                isCheckingUpdate = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (isCheckingUpdate) "Checking for Updates…" else "Check for Updates")
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showChangelogDialog) {
        WhatsNewDialog(
            changelog = AppChangelog.currentReleaseFor(com.arifsdocviewer.app.data.AppPlatform.ANDROID),
            onDismiss = { showChangelogDialog = false },
        )
    }

    pendingUpdateInfo?.let { remote ->
        AppUpdateDialog(
            currentVersionName = BuildConfig.VERSION_NAME,
            remoteInfo = remote,
            onDismiss = { pendingUpdateInfo = null },
        )
    }
}

@Composable
private fun ColorPaletteSwatchCard(
    preset: ColorThemePreset,
    selected: Boolean,
    useDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val swatches = preset.previewSwatches(useDark)
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        label = "paletteBorder",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 2.dp else 1.dp,
        animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
        label = "paletteBorderWidth",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 18.dp else 14.dp,
        animationSpec = ExpressiveMotion.dpSpring(motionEnabled),
        label = "paletteCorner",
    )

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        tonalElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier
            .expressivePressScale(interactionSource)
            .border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    swatches.forEach { swatchColor ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), CircleShape),
                        )
                    }
                }
                if (selected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Text(
                text = preset.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}
