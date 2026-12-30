package com.arifsdocviewer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.ui.theme.accentColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DocumentTypeBadge(
    type: DocumentType,
    modifier: Modifier = Modifier,
) {
    val accent = type.accentColor()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = type.shortBadge,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun UnsavedChangesDialog(
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unsaved changes") },
        text = { Text("You have unsaved edits in this document. Save before leaving?") },
        confirmButton = {
            TextButton(onClick = onSave) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDiscard) {
                Text("Discard", color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

@Composable
fun DeleteFileConfirmationDialog(
    fileName: String,
    onRemoveFromApp: () -> Unit,
    onDeleteFromDevice: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove or delete file?") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "\"Remove from app\" only removes this entry from Arif's DocuTools and keeps the file safely on your phone.\n\n\"Delete from device\" permanently deletes the file from storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    FilledTonalButton(
                        onClick = onRemoveFromApp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Remove from app")
                    }
                    Button(
                        onClick = onDeleteFromDevice,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Delete from device")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun BatchDeleteConfirmationDialog(
    count: Int,
    onRemoveFromApp: () -> Unit,
    onDeleteFromDevice: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove or delete $count ${if (count == 1) "file" else "files"}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "\"Remove from app\" removes the selected entries from Arif's DocuTools while keeping the files on your phone.\n\n\"Delete from device\" permanently deletes all $count selected files from storage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    FilledTonalButton(
                        onClick = onRemoveFromApp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Remove $count from app")
                    }
                    Button(
                        onClick = onDeleteFromDevice,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Delete $count from device")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun RenameFileDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val dotIdx = currentName.lastIndexOf('.')
    val originalExt = if (dotIdx > 0 && dotIdx < currentName.lastIndex) currentName.substring(dotIdx) else ""
    var input by remember(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename file") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("File name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (originalExt.isNotEmpty()) {
                    Text(
                        text = "Extension $originalExt will be preserved if omitted.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            val trimmed = input.trim()
            TextButton(
                enabled = trimmed.isNotEmpty() && trimmed != currentName && !trimmed.contains('/'),
                onClick = {
                    val finalName = if (originalExt.isNotEmpty() && !trimmed.contains('.')) {
                        "$trimmed$originalExt"
                    } else {
                        trimmed
                    }
                    onConfirm(finalName)
                },
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun FileInfoDialog(
    doc: RecentDocument,
    pageCount: Int?,
    isLoadingPages: Boolean,
    onDismiss: () -> Unit,
) {
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()) }
    val sourceLabel = remember(doc.uriString) {
        when {
            doc.uriString.startsWith("file://") -> "Device storage"
            doc.uriString.contains("media/external") -> "MediaStore / Downloads"
            else -> "Document provider (SAF)"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "File Info",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = doc.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                InfoKeyValueRow("Format", doc.type.displayName)
                InfoKeyValueRow("Size", if (doc.sizeBytes > 0L) SafFileHelper.formatFileSize(doc.sizeBytes) else "Unknown")
                if (doc.type == DocumentType.PDF) {
                    val pagesText = when {
                        isLoadingPages -> "Counting…"
                        pageCount != null && pageCount > 0 -> "$pageCount ${if (pageCount == 1) "page" else "pages"}"
                        else -> "Unknown"
                    }
                    InfoKeyValueRow("Pages", pagesText)
                    if (doc.lastPageIndex > 0) {
                        InfoKeyValueRow("Resume page", "Page ${doc.lastPageIndex + 1}")
                    }
                }
                if (doc.modifiedEpochMs > 0L) {
                    InfoKeyValueRow("Modified", dateFmt.format(Date(doc.modifiedEpochMs)))
                }
                if (doc.addedEpochMs > 0L) {
                    InfoKeyValueRow("Added", dateFmt.format(Date(doc.addedEpochMs)))
                }
                if (doc.lastOpenedEpochMs > 0L) {
                    InfoKeyValueRow("Last viewed", dateFmt.format(Date(doc.lastOpenedEpochMs)))
                }
                InfoKeyValueRow("Storage", sourceLabel)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
}

@Composable
private fun InfoKeyValueRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FileAccessExpiredCard(
    fileName: String,
    onReselectFile: () -> Unit,
    onRemoveFromRecents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(20.dp),
        ) {
            Text(
                text = "File access expired",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = fileName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Android revoked temporary read permission for this link (common after opening a file from another app or updating the app). Re-select the file to restore access, or remove this entry from Recents.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                Button(
                    onClick = onReselectFile,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Re-select File")
                }
                FilledTonalButton(
                    onClick = onRemoveFromRecents,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Remove from Recents")
                }
            }
        }
    }
}


