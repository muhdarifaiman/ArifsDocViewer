package com.arifsdocviewer.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class SafFileMetadata(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String?,
    val type: DocumentType,
    val modifiedEpochMs: Long = 0L,
    val addedEpochMs: Long = 0L,
)

object SafFileHelper {

    private fun fileCreationOrModifiedMs(file: File): Pair<Long, Long> {
        val modified = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
        val created = runCatching {
            val attrs = java.nio.file.Files.readAttributes(
                file.toPath(),
                java.nio.file.attribute.BasicFileAttributes::class.java,
            )
            attrs.creationTime().toMillis().takeIf { it > 0L } ?: modified
        }.getOrDefault(modified)
        return modified to created
    }

    /**
     * Pure-Kotlin parser that extracts the relative path on primary external storage from an
     * Android ExternalStorageProvider SAF URI, e.g.:
     * `content://com.android.externalstorage.documents/document/primary%3ADownload%2Ffoo.pdf` -> `Download/foo.pdf`
     * Also handles `/tree/.../document/primary%3A...` and preserves literal `+` characters.
     */
    fun parseExternalStorageRelativePath(uriString: String): String? {
        val prefix = "content://com.android.externalstorage.documents/"
        if (!uriString.startsWith(prefix)) return null
        val withoutQuery = uriString.substringBefore('?').substringBefore('#')
        val docMarker = "/document/"
        val docIdx = withoutQuery.lastIndexOf(docMarker)
        if (docIdx < 0) return null
        val encodedDocId = withoutQuery.substring(docIdx + docMarker.length)
        if (encodedDocId.isBlank()) return null
        val decoded = runCatching {
            // Preserve literal '+' characters before URL-decoding percent escapes
            java.net.URLDecoder.decode(encodedDocId.replace("+", "%2B"), "UTF-8")
        }.getOrNull() ?: return null
        if (!decoded.startsWith("primary:", ignoreCase = true)) return null
        val relPath = decoded.substringAfter(':').trimStart('/')
        if (relPath.isBlank()) return null
        val segments = relPath.split('/')
        if (segments.any { it == ".." || it == "." }) return null
        return relPath
    }

    /**
     * Resolves an ExternalStorageProvider `primary:` URI (or `file://` URI) to a directly readable
     * on-device [File] when storage access permits (e.g., All Files Access granted).
     */
    fun resolveAccessibleFallbackFile(uri: Uri): File? {
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            return File(path).takeIf { it.exists() && it.canRead() }
        }
        val relPath = parseExternalStorageRelativePath(uri.toString()) ?: return null
        return runCatching {
            val root = android.os.Environment.getExternalStorageDirectory() ?: return@runCatching null
            val candidate = File(root, relPath)
            candidate.takeIf { it.exists() && it.isFile && it.canRead() }
        }.getOrNull()
    }

    /**
     * Returns true if [uri] is readable right now via either SAF ContentResolver or direct-file fallback.
     */
    fun canReadUri(context: Context, uri: Uri): Boolean {
        if (uri.scheme == "file") {
            val path = uri.path ?: return false
            val f = File(path)
            return f.exists() && f.canRead()
        }
        val safReadable = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
        if (safReadable) return true
        return resolveAccessibleFallbackFile(uri) != null
    }

    fun isPermissionDeniedError(throwable: Throwable): Boolean {
        var cur: Throwable? = throwable
        while (cur != null) {
            val msg = cur.message.orEmpty()
            if (msg.contains("Permission Denial", ignoreCase = true)) return true
            if (cur is SecurityException) {
                val isPdfPasswordError = msg.contains("password", ignoreCase = true) ||
                    cur.stackTrace.any { it.className.startsWith("android.graphics.pdf.PdfRenderer") }
                if (!isPdfPasswordError) return true
            }
            cur = cur.cause
        }
        return false
    }

    fun takePersistablePermissions(context: Context, uri: Uri) {
        if (uri.scheme == "file") return
        val resolver = context.contentResolver
        try {
            resolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            try {
                resolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                // Transient URI (e.g., from an external app's FileProvider); still readable for session
            }
        }
    }

    /**
     * If [uri] is a transient content:// grant (e.g. from WhatsApp or another app's FileProvider)
     * that cannot be persisted across app updates/restarts, copies it into `filesDir/imported_docs`
     * while session read access is active and returns a durable `file://` URI.
     */
    fun persistTransientUriIfNeeded(context: Context, uri: Uri): Uri {
        if (uri.scheme != "content") return uri
        takePersistablePermissions(context, uri)
        val hasPersisted = runCatching {
            context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        }.getOrDefault(false)
        if (hasPersisted) return uri

        return runCatching {
            val meta = getMetadata(context, uri)
            val safeName = meta.displayName.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "document" }
            val key = uri.toString().hashCode().toUInt().toString(16)
            val dir = File(context.filesDir, "imported_docs").apply { mkdirs() }
            val dest = File(dir, "${key}_$safeName")
            if (!dest.exists() || (meta.sizeBytes > 0L && dest.length() != meta.sizeBytes)) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching uri
            }
            if (dest.exists() && dest.length() > 0L) Uri.fromFile(dest) else uri
        }.getOrDefault(uri)
    }

    fun getMetadata(context: Context, uri: Uri): SafFileMetadata {
        if (uri.scheme == "file") {
            val file = uri.path?.let { File(it) }
            val name = file?.name ?: uri.lastPathSegment ?: "Document"
            val size = file?.takeIf { it.exists() }?.length() ?: -1L
            val (modified, created) = if (file != null && file.exists()) {
                fileCreationOrModifiedMs(file)
            } else {
                val now = System.currentTimeMillis()
                now to now
            }
            val docType = DocumentType.fromMimeOrName(null, name)
            return SafFileMetadata(
                uri = uri,
                displayName = name,
                sizeBytes = size,
                mimeType = docType.mimeType,
                type = docType,
                modifiedEpochMs = modified,
                addedEpochMs = created,
            )
        }

        val resolver = context.contentResolver
        val mimeType = runCatching { resolver.getType(uri) }.getOrNull()
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Document"
        var sizeBytes = -1L
        var modifiedMs = 0L

        runCatching {
            resolver.query(
                uri,
                arrayOf(
                    OpenableColumns.DISPLAY_NAME,
                    OpenableColumns.SIZE,
                    android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                ),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                    val modIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                        modifiedMs = cursor.getLong(modIdx)
                    }
                }
            }
        }
        // Fallback to direct File metadata if SAF query was blocked by an expired grant
        if (sizeBytes < 0L || modifiedMs <= 0L) {
            resolveAccessibleFallbackFile(uri)?.let { file ->
                displayName = file.name
                sizeBytes = file.length()
                val (mod, _) = fileCreationOrModifiedMs(file)
                modifiedMs = mod
            }
        }
        if (modifiedMs <= 0L) {
            modifiedMs = runCatching {
                androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)?.lastModified() ?: 0L
            }.getOrDefault(0L)
        }
        val effectiveMod = modifiedMs.takeIf { it > 0L } ?: System.currentTimeMillis()

        val docType = DocumentType.fromMimeOrName(mimeType, displayName)
        return SafFileMetadata(
            uri = uri,
            displayName = displayName,
            sizeBytes = sizeBytes,
            mimeType = mimeType,
            type = docType,
            modifiedEpochMs = effectiveMod,
            addedEpochMs = effectiveMod,
        )
    }

    suspend fun readBytes(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        if (uri.scheme == "file") {
            val path = uri.path ?: throw IOException("Invalid file path.")
            return@withContext File(path).readBytes()
        }
        try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IOException("Unable to open file for reading.")
        } catch (sec: SecurityException) {
            resolveAccessibleFallbackFile(uri)?.let { return@withContext it.readBytes() }
            throw sec
        }
    }

    suspend fun writeBytes(context: Context, uri: Uri, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
        if (uri.scheme == "file") {
            return@withContext runCatching {
                val path = uri.path ?: return@runCatching false
                File(path).writeBytes(bytes)
                true
            }.getOrDefault(false)
        }
        try {
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return@withContext false
            true
        } catch (_: Exception) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: return@withContext false
                true
            } catch (_: Exception) {
                resolveAccessibleFallbackFile(uri)?.takeIf { it.canWrite() }?.let { file ->
                    runCatching {
                        file.writeBytes(bytes)
                        true
                    }.getOrDefault(false)
                } ?: false
            }
        }
    }

    suspend fun copyToCacheFile(context: Context, bytes: ByteArray, fileName: String): File =
        withContext(Dispatchers.IO) {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val cacheDir = File(context.cacheDir, "docs").apply { mkdirs() }
            val file = File(cacheDir, "${System.currentTimeMillis()}_$safeName")
            file.writeBytes(bytes)
            file
        }

    fun shareFile(context: Context, bytes: ByteArray, fileName: String, mimeType: String) {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(shareDir, safeName)
        file.writeBytes(bytes)
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share $fileName"))
    }

    suspend fun saveToDefaultFolder(
        context: Context,
        treeUriString: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            val dir = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, treeUri)
                ?: return@runCatching null
            if (!dir.canWrite()) return@runCatching null
            val cleanName = fileName.substringBeforeLast('.')
            val created = dir.createFile(mimeType, cleanName) ?: return@runCatching null
            val written = writeBytes(context, created.uri, bytes)
            if (written) {
                created.uri
            } else {
                runCatching { created.delete() }
                null
            }
        }.getOrNull()
    }

    fun resolveFolderLabel(context: Context, treeUri: Uri): String {
        val doc = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, treeUri)
        return doc?.name?.takeIf { it.isNotBlank() }
            ?: treeUri.lastPathSegment?.substringAfterLast(':')
            ?: "Selected Folder"
    }

    fun releaseFolderPermission(context: Context, treeUriString: String) {
        runCatching {
            val uri = Uri.parse(treeUriString)
            context.contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }

    fun hasAllFilesAccess(): Boolean =
        android.os.Environment.isExternalStorageManager()

    fun openAllFilesAccessSettings(context: Context) {
        val intent = Intent(
            android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
        }
    }

    /**
     * Permanently deletes a document from device storage across file://, SAF content://,
     * and MediaStore URIs. Returns true if the file was deleted on disk.
     */
    suspend fun deleteFileFromDevice(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (uri.scheme == "file") {
                val path = uri.path ?: return@runCatching false
                val file = File(path)
                if (!file.exists()) return@runCatching true
                return@runCatching file.delete()
            }
            val resolver = context.contentResolver
            if (android.provider.DocumentsContract.isDocumentUri(context, uri)) {
                val deleted = runCatching {
                    android.provider.DocumentsContract.deleteDocument(resolver, uri)
                }.getOrDefault(false)
                if (deleted) return@runCatching true
            }
            val docDeleted = runCatching {
                androidx.documentfile.provider.DocumentFile.fromSingleUri(context, uri)?.delete() == true
            }.getOrDefault(false)
            if (docDeleted) return@runCatching true

            val rows = runCatching { resolver.delete(uri, null, null) }.getOrDefault(0)
            if (rows > 0) return@runCatching true

            resolveAccessibleFallbackFile(uri)?.delete() == true
        }.getOrDefault(false)
    }

    /**
     * Directly scans the device's root Downloads directory (and 1 level of subfolders)
     * when All Files Access is granted, bypassing Android's SAF root-Downloads restriction.
     */
    suspend fun scanDeviceDownloadsDirectly(maxResults: Int = 250): List<RecentDocument> =
        withContext(Dispatchers.IO) {
            if (!hasAllFilesAccess()) return@withContext emptyList()
            val results = ArrayList<RecentDocument>()
            runCatching {
                val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                )
                if (downloadsDir == null || !downloadsDir.exists() || !downloadsDir.isDirectory) {
                    return@runCatching
                }
                fun collect(dir: File, depth: Int) {
                    if (results.size >= maxResults) return
                    val children = dir.listFiles() ?: return
                    for (child in children) {
                        if (results.size >= maxResults) break
                        if (child.isHidden || child.name.startsWith(".") || child.name.startsWith("._")) continue
                        if (child.isDirectory && depth < 1) {
                            collect(child, depth + 1)
                        } else if (child.isFile) {
                            val type = DocumentType.fromMimeOrName(null, child.name)
                            if (type != DocumentType.UNKNOWN) {
                                val (modified, created) = fileCreationOrModifiedMs(child)
                                results.add(
                                    RecentDocument(
                                        uriString = Uri.fromFile(child).toString(),
                                        displayName = child.name,
                                        type = type,
                                        sizeBytes = child.length(),
                                        lastOpenedEpochMs = 0L,
                                        modifiedEpochMs = modified,
                                        addedEpochMs = created,
                                        isPinned = false,
                                    ),
                                )
                            }
                        }
                    }
                }
                collect(downloadsDir, 0)
            }
            results.sortedByDescending { it.modifiedEpochMs }
        }

    /**
     * Initial URI pointing Android's OpenDocumentTree folder picker directly at Downloads.
     */
    fun downloadsInitialUri(): Uri =
        Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload")

    /**
     * Scans a user-linked SAF folder (such as Downloads or a Downloads subfolder) for all
     * supported documents (PDF, DOCX, XLSX, CSV, PPTX), up to 1 level of subfolders.
     */
    suspend fun scanFolderForDocuments(
        context: Context,
        treeUriString: String,
        maxResults: Int = 200,
    ): List<RecentDocument> = withContext(Dispatchers.IO) {
        val results = ArrayList<RecentDocument>()
        runCatching {
            val root = androidx.documentfile.provider.DocumentFile.fromTreeUri(
                context,
                Uri.parse(treeUriString),
            ) ?: return@runCatching

            fun collect(dir: androidx.documentfile.provider.DocumentFile, depth: Int) {
                if (results.size >= maxResults) return
                for (child in dir.listFiles()) {
                    if (results.size >= maxResults) break
                    val name = child.name ?: continue
                    if (name.startsWith(".") || name.startsWith("._")) continue
                    if (child.isDirectory && depth < 1) {
                        collect(child, depth + 1)
                    } else if (child.isFile) {
                        val type = DocumentType.fromMimeOrName(child.type, name)
                        if (type != DocumentType.UNKNOWN) {
                            val mod = child.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
                            results.add(
                                RecentDocument(
                                    uriString = child.uri.toString(),
                                    displayName = name,
                                    type = type,
                                    sizeBytes = child.length(),
                                    lastOpenedEpochMs = 0L,
                                    modifiedEpochMs = mod,
                                    addedEpochMs = mod,
                                    isPinned = false,
                                ),
                            )
                        }
                    }
                }
            }
            collect(root, 0)
        }
        results.sortedByDescending { it.modifiedEpochMs }
    }

    /**
     * Automatically reads any supported documents accessible via Android's MediaStore.Downloads
     * without requiring broad storage permissions.
     */
    suspend fun scanMediaStoreDownloads(context: Context): List<RecentDocument> = withContext(Dispatchers.IO) {
        val results = ArrayList<RecentDocument>()
        runCatching {
            val collection = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                android.provider.MediaStore.Downloads._ID,
                android.provider.MediaStore.Downloads.DISPLAY_NAME,
                android.provider.MediaStore.Downloads.MIME_TYPE,
                android.provider.MediaStore.Downloads.SIZE,
                android.provider.MediaStore.Downloads.DATE_MODIFIED,
                android.provider.MediaStore.Downloads.DATE_ADDED,
            )
            val sortOrder = "${android.provider.MediaStore.Downloads.DATE_MODIFIED} DESC"
            context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Downloads._ID)
                val nameCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Downloads.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Downloads.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Downloads.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Downloads.DATE_MODIFIED)
                val addCol = cursor.getColumnIndex(android.provider.MediaStore.Downloads.DATE_ADDED)

                while (cursor.moveToNext() && results.size < 150) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    if (name.startsWith(".") || name.startsWith("._")) continue
                    val mime = cursor.getString(mimeCol)
                    val type = DocumentType.fromMimeOrName(mime, name)
                    if (type != DocumentType.UNKNOWN) {
                        val contentUri = android.content.ContentUris.withAppendedId(collection, id)
                        val modMs = cursor.getLong(modCol) * 1000L
                        val addMs = if (addCol >= 0 && !cursor.isNull(addCol)) {
                            cursor.getLong(addCol) * 1000L
                        } else {
                            modMs
                        }
                        results.add(
                            RecentDocument(
                                uriString = contentUri.toString(),
                                displayName = name,
                                type = type,
                                sizeBytes = cursor.getLong(sizeCol),
                                lastOpenedEpochMs = 0L,
                                modifiedEpochMs = modMs,
                                addedEpochMs = addMs.takeIf { it > 0L } ?: modMs,
                                isPinned = false,
                            ),
                        )
                    }
                }
            }
        }
        results
    }

    fun buildDuplicateFileName(originalName: String): String {
        val dotIdx = originalName.lastIndexOf('.')
        return if (dotIdx > 0) {
            "${originalName.substring(0, dotIdx)} (copy)${originalName.substring(dotIdx)}"
        } else {
            "$originalName (copy)"
        }
    }

    fun sanitizeFileName(rawName: String): String {
        val cleaned = rawName.trim().replace(Regex("[/\\\\\\u0000]"), "_")
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") "" else cleaned
    }

    /**
     * Renames a document on device storage (supports file://, SAF content://, and direct-file fallback).
     * Returns the updated Uri on success, or null if read-only / unsupported.
     */
    suspend fun renameFile(context: Context, uri: Uri, newName: String): Uri? = withContext(Dispatchers.IO) {
        val cleanName = sanitizeFileName(newName)
        if (cleanName.isBlank()) return@withContext null
        runCatching {
            if (uri.scheme == "file") {
                val path = uri.path ?: return@runCatching null
                val src = File(path)
                val parent = src.parentFile ?: return@runCatching null
                val dest = File(parent, cleanName)
                if (dest.exists()) return@runCatching null
                return@runCatching if (src.renameTo(dest)) Uri.fromFile(dest) else null
            }
            if (android.provider.DocumentsContract.isDocumentUri(context, uri)) {
                val renamed = runCatching {
                    android.provider.DocumentsContract.renameDocument(context.contentResolver, uri, cleanName)
                }.getOrNull()
                if (renamed != null) return@runCatching renamed
            }
            resolveAccessibleFallbackFile(uri)?.let { src ->
                val parent = src.parentFile ?: return@let null
                val dest = File(parent, cleanName)
                if (dest.exists()) return@let null
                if (src.renameTo(dest)) return@runCatching Uri.fromFile(dest)
            }
            null
        }.getOrNull()
    }

    /**
     * Duplicates a file beside the original (for file://) or into [defaultSaveFolderUri] if available.
     * Returns the newly created Uri, or null if a Save As dialog fallback is needed.
     */
    suspend fun duplicateFile(
        context: Context,
        uri: Uri,
        copyFileName: String,
        mimeType: String,
        defaultSaveFolderUri: String?,
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readBytes(context, uri)
            if (uri.scheme == "file") {
                val path = uri.path
                val parent = path?.let { File(it).parentFile }
                if (parent != null && parent.canWrite()) {
                    var dest = File(parent, copyFileName)
                    var counter = 2
                    val dot = copyFileName.lastIndexOf('.')
                    while (dest.exists() && counter < 100) {
                        val nextName = if (dot > 0) {
                            "${copyFileName.substring(0, dot)} $counter${copyFileName.substring(dot)}"
                        } else {
                            "$copyFileName $counter"
                        }
                        dest = File(parent, nextName)
                        counter++
                    }
                    dest.writeBytes(bytes)
                    return@runCatching Uri.fromFile(dest)
                }
            }
            if (!defaultSaveFolderUri.isNullOrBlank()) {
                return@runCatching saveToDefaultFolder(
                    context = context,
                    treeUriString = defaultSaveFolderUri,
                    fileName = copyFileName,
                    mimeType = mimeType,
                    bytes = bytes,
                )
            }
            null
        }.getOrNull()
    }

    /**
     * Shares multiple documents at once via FileProvider and Intent.ACTION_SEND_MULTIPLE.
     */
    suspend fun shareMultipleFiles(
        context: Context,
        docs: List<RecentDocument>,
    ): Boolean = withContext(Dispatchers.IO) {
        if (docs.isEmpty()) return@withContext false
        runCatching {
            val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val uris = ArrayList<Uri>()
            for ((idx, doc) in docs.withIndex()) {
                val bytes = readBytes(context, Uri.parse(doc.uriString))
                val safeName = doc.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val outFile = File(shareDir, "${idx + 1}_$safeName")
                outFile.writeBytes(bytes)
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile,
                )
                uris.add(contentUri)
            }
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(intent, "Share ${docs.size} files"))
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Reads page count directly via ParcelFileDescriptor + PdfRenderer for File Info dialog.
     */
    suspend fun getPdfPageCount(context: Context, uri: Uri): Int? = withContext(Dispatchers.IO) {
        var pfd: android.os.ParcelFileDescriptor? = null
        var renderer: android.graphics.pdf.PdfRenderer? = null
        try {
            pfd = if (uri.scheme == "file") {
                val path = uri.path ?: return@withContext null
                val file = File(path)
                if (!file.exists()) return@withContext null
                android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                try {
                    context.contentResolver.openFileDescriptor(uri, "r")
                } catch (_: SecurityException) {
                    resolveAccessibleFallbackFile(uri)?.let { file ->
                        android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                    }
                } ?: return@withContext null
            }
            renderer = android.graphics.pdf.PdfRenderer(pfd)
            renderer.pageCount
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    /**
     * Decodes raw image bytes safely with subsampling up to `maxDim` and applies EXIF orientation
     * so portrait camera photos and mirrored images appear upright.
     */
    fun decodeUprightBitmap(bytes: ByteArray, maxDim: Int = 2200): android.graphics.Bitmap? {
        if (bytes.isEmpty()) return null
        val boundsOpts = android.graphics.BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        val targetLimit = maxDim.coerceAtLeast(64)
        while ((rawW / sampleSize) > targetLimit * 2 || (rawH / sampleSize) > targetLimit * 2) {
            sampleSize *= 2
        }
        val decodeOpts = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val decoded = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return null

        val orientation = runCatching {
            android.media.ExifInterface(java.io.ByteArrayInputStream(bytes)).getAttributeInt(
                android.media.ExifInterface.TAG_ORIENTATION,
                android.media.ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(android.media.ExifInterface.ORIENTATION_NORMAL)

        val matrix = android.graphics.Matrix()
        when (orientation) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            android.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            android.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
        }

        val oriented = if (!matrix.isIdentity) {
            runCatching {
                android.graphics.Bitmap.createBitmap(
                    decoded,
                    0,
                    0,
                    decoded.width,
                    decoded.height,
                    matrix,
                    true,
                ).also {
                    if (it !== decoded) decoded.recycle()
                }
            }.getOrDefault(decoded)
        } else {
            decoded
        }

        val maxSide = maxOf(oriented.width, oriented.height)
        return if (maxSide > targetLimit) {
            val ratio = targetLimit.toFloat() / maxSide.toFloat()
            val nw = (oriented.width * ratio).toInt().coerceAtLeast(1)
            val nh = (oriented.height * ratio).toInt().coerceAtLeast(1)
            android.graphics.Bitmap.createScaledBitmap(oriented, nw, nh, true).also {
                if (it !== oriented) oriented.recycle()
            }
        } else {
            oriented
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 0) return ""
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
