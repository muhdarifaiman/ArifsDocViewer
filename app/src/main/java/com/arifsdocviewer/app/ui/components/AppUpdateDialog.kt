package com.arifsdocviewer.app.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.update.AppUpdater
import com.arifsdocviewer.app.update.DownloadProgress
import com.arifsdocviewer.app.update.RemoteVersionInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private sealed class UpdateDialogStage {
    data object Prompt : UpdateDialogStage()
    data class Downloading(val progress: DownloadProgress) : UpdateDialogStage()
    data class NeedInstallPermission(val apkFile: File) : UpdateDialogStage()
    data class ReadyToInstall(val apkFile: File) : UpdateDialogStage()
    data class Failed(val message: String) : UpdateDialogStage()
}

/**
 * Self-hosted APK update dialog that displays release notes, streams the APK download with
 * live progress, handles Android's "Allow from this source" permission flow, and launches
 * the system package installer.
 */
@Composable
fun AppUpdateDialog(
    currentVersionName: String,
    remoteInfo: RemoteVersionInfo,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stage by remember(remoteInfo) { mutableStateOf<UpdateDialogStage>(UpdateDialogStage.Prompt) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose { downloadJob?.cancel() }
    }

    fun launchInstallerOrRequestPermission(apkFile: File) {
        if (AppUpdater.canInstallPackages(context)) {
            runCatching {
                context.startActivity(AppUpdater.createInstallApkIntent(context, apkFile))
                stage = UpdateDialogStage.ReadyToInstall(apkFile)
            }.onFailure { e ->
                stage = UpdateDialogStage.Failed(e.message ?: "Could not launch system installer.")
            }
        } else {
            stage = UpdateDialogStage.NeedInstallPermission(apkFile)
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        val pendingFile = (stage as? UpdateDialogStage.NeedInstallPermission)?.apkFile
        if (pendingFile != null && pendingFile.exists()) {
            if (AppUpdater.canInstallPackages(context)) {
                launchInstallerOrRequestPermission(pendingFile)
            }
        }
    }

    fun startDownload() {
        downloadJob?.cancel()
        stage = UpdateDialogStage.Downloading(DownloadProgress(0L, -1L))
        downloadJob = scope.launch {
            try {
                val apkFile = AppUpdater.downloadApk(
                    context = context,
                    apkUrl = remoteInfo.apkUrl,
                    onProgress = { progress ->
                        stage = UpdateDialogStage.Downloading(progress)
                    },
                )
                launchInstallerOrRequestPermission(apkFile)
            } catch (_: CancellationException) {
                stage = UpdateDialogStage.Prompt
            } catch (e: Exception) {
                stage = UpdateDialogStage.Failed(e.message ?: "Download failed.")
            }
        }
    }

    val canDismissOnOutsideTap = stage !is UpdateDialogStage.Downloading

    AlertDialog(
        onDismissRequest = {
            if (canDismissOnOutsideTap) onDismiss()
        },
        icon = {
            Icon(
                imageVector = when (stage) {
                    is UpdateDialogStage.NeedInstallPermission -> Icons.Outlined.Security
                    is UpdateDialogStage.Downloading -> Icons.Outlined.Download
                    else -> Icons.Outlined.SystemUpdate
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = when (stage) {
                    is UpdateDialogStage.Prompt -> "Update Available"
                    is UpdateDialogStage.Downloading -> "Downloading v${remoteInfo.versionName}…"
                    is UpdateDialogStage.NeedInstallPermission -> "Allow App Installs"
                    is UpdateDialogStage.ReadyToInstall -> "Ready to Install"
                    is UpdateDialogStage.Failed -> "Update Failed"
                },
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                when (val current = stage) {
                    is UpdateDialogStage.Prompt -> {
                        Text(
                            text = "v$currentVersionName → v${remoteInfo.versionName} (build ${remoteInfo.versionCode})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (remoteInfo.releaseNotes.isNotBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                Text(
                                    text = remoteInfo.releaseNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Text(
                                text = "A newer version of Arif's DocuTools is ready to download and install.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is UpdateDialogStage.Downloading -> {
                        val frac = current.progress.fraction
                        if (frac != null) {
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "${SafFileHelper.formatFileSize(current.progress.downloadedBytes)} / ${SafFileHelper.formatFileSize(current.progress.totalBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${(frac * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = if (current.progress.downloadedBytes > 0L) {
                                    "Downloaded ${SafFileHelper.formatFileSize(current.progress.downloadedBytes)}…"
                                } else {
                                    "Connecting to download server…"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is UpdateDialogStage.NeedInstallPermission -> {
                        Text(
                            text = "Android requires you to enable \"Allow from this source\" for Arif's DocuTools before installing the downloaded APK.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "Tap Open Settings, enable the toggle, then press Back to continue installing automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    is UpdateDialogStage.ReadyToInstall -> {
                        Text(
                            text = "Arif's DocuTools v${remoteInfo.versionName} has been downloaded. Follow the system installer prompt to finish updating.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    is UpdateDialogStage.Failed -> {
                        Text(
                            text = current.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (val current = stage) {
                is UpdateDialogStage.Prompt -> {
                    Button(onClick = ::startDownload) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Update Now")
                    }
                }
                is UpdateDialogStage.Downloading -> {
                    TextButton(
                        onClick = {
                            downloadJob?.cancel()
                            onDismiss()
                        },
                    ) {
                        Text("Cancel")
                    }
                }
                is UpdateDialogStage.NeedInstallPermission -> {
                    Button(
                        onClick = {
                            unknownSourcesLauncher.launch(AppUpdater.createUnknownSourcesSettingsIntent(context))
                        },
                    ) {
                        Text("Open Settings")
                    }
                }
                is UpdateDialogStage.ReadyToInstall -> {
                    Button(onClick = { launchInstallerOrRequestPermission(current.apkFile) }) {
                        Text("Install Again")
                    }
                }
                is UpdateDialogStage.Failed -> {
                    Button(onClick = ::startDownload) {
                        Text("Retry")
                    }
                }
            }
        },
        dismissButton = {
            if (stage !is UpdateDialogStage.Downloading) {
                TextButton(onClick = onDismiss) {
                    Text(if (stage is UpdateDialogStage.Prompt) "Later" else "Close")
                }
            }
        },
    )
}
