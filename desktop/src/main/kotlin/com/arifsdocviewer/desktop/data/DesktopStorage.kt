package com.arifsdocviewer.desktop.data

import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.FileSortField
import com.arifsdocviewer.app.data.FilesViewMode
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.engine.pdf.CompressionLevel
import com.arifsdocviewer.app.engine.pdf.ImageMarginOption
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import com.arifsdocviewer.app.update.AppUpdaterCore
import com.arifsdocviewer.app.update.DownloadProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter
import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale
import java.util.Properties
import javax.swing.JFileChooser
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter

enum class DesktopAppearanceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

enum class DesktopColorTheme(val label: String) {
    OCEAN_BLUE("Ocean Blue"),
    FOREST_GREEN("Forest Green"),
    SUNSET_AMBER("Sunset Amber"),
    LAVENDER_MIST("Lavender Mist"),
    CRIMSON_ROSE("Crimson Rose"),
}

enum class DesktopPdfViewLayout(val label: String) {
    SCROLL("Continuous Scroll"),
    SINGLE_PAGE("1 Page at a Time"),
    THUMBNAILS("Page + Thumbnails"),
    GRID("Page Grid"),
}

data class WatchedFolder(
    val path: String,
    val label: String,
)

data class DesktopSettings(
    val appearanceMode: DesktopAppearanceMode = DesktopAppearanceMode.SYSTEM,
    val colorTheme: DesktopColorTheme = DesktopColorTheme.OCEAN_BLUE,
    val motionEnabled: Boolean = true,
    val pdfViewLayout: DesktopPdfViewLayout = DesktopPdfViewLayout.SCROLL,
    val filesViewMode: FilesViewMode = FilesViewMode.LIST,
    val fileSortField: FileSortField = FileSortField.RECENTLY_VIEWED,
    val sortAscending: Boolean = false,
    val rememberLastPage: Boolean = true,
    val compressionLevel: CompressionLevel = CompressionLevel.MEDIUM,
    val compressionQualityPercent: Int = 65,
    val defaultPageSize: PageSizeOption = PageSizeOption.A4,
    val defaultImageMargin: ImageMarginOption = ImageMarginOption.NORMAL,
    val defaultSaveFolder: String? = null,
    val watchedFolders: List<WatchedFolder> = emptyList(),
    val savedSignatureJson: String? = null,
    val hasSeenQuickStartTip: Boolean = false,
    val lastSeenVersionCode: Int = 0,
)

object DesktopAppDirs {
    fun dataDir(): File {
        val os = System.getProperty("os.name").orEmpty().lowercase(Locale.US)
        val home = System.getProperty("user.home")
        val base = when {
            os.contains("mac") -> File(home, "Library/Application Support/ArifsDocViewer")
            os.contains("win") -> {
                val appData = System.getenv("APPDATA")
                if (!appData.isNullOrBlank()) File(appData, "ArifsDocViewer") else File(home, ".arifsdocviewer")
            }
            else -> File(home, ".local/share/ArifsDocViewer")
        }
        if (!base.exists()) base.mkdirs()
        return base
    }
}

class DesktopSettingsRepository {
    private val file = File(DesktopAppDirs.dataDir(), "settings.properties")
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<DesktopSettings> = _settings.asStateFlow()

    private fun load(): DesktopSettings {
        if (!file.exists()) return DesktopSettings(watchedFolders = emptyList())
        val props = Properties()
        runCatching { file.inputStream().use { props.load(it) } }

        val foldersRaw = props.getProperty("watchedFolders")
        val folders = if (foldersRaw.isNullOrBlank()) {
            emptyList()
        } else {
            foldersRaw.split("|").mapNotNull { entry ->
                if (entry.isBlank()) null
                else {
                    val f = File(entry)
                    WatchedFolder(f.absolutePath, f.name.ifBlank { entry })
                }
            }
        }

        return DesktopSettings(
            appearanceMode = enumValueOr(props.getProperty("appearanceMode"), DesktopAppearanceMode.SYSTEM),
            colorTheme = enumValueOr(props.getProperty("colorTheme"), DesktopColorTheme.OCEAN_BLUE),
            motionEnabled = props.getProperty("motionEnabled")?.toBooleanStrictOrNull() ?: true,
            pdfViewLayout = enumValueOr(props.getProperty("pdfViewLayout"), DesktopPdfViewLayout.SCROLL),
            filesViewMode = enumValueOr(props.getProperty("filesViewMode"), FilesViewMode.LIST),
            fileSortField = enumValueOr(props.getProperty("fileSortField"), FileSortField.RECENTLY_VIEWED),
            sortAscending = props.getProperty("sortAscending")?.toBooleanStrictOrNull() ?: false,
            rememberLastPage = props.getProperty("rememberLastPage")?.toBooleanStrictOrNull() ?: true,
            compressionLevel = enumValueOr(props.getProperty("compressionLevel"), CompressionLevel.MEDIUM),
            compressionQualityPercent = (props.getProperty("compressionQualityPercent")?.toIntOrNull() ?: 65).coerceIn(20, 95),
            defaultPageSize = enumValueOr(props.getProperty("defaultPageSize"), PageSizeOption.A4),
            defaultImageMargin = enumValueOr(props.getProperty("defaultImageMargin"), ImageMarginOption.NORMAL),
            defaultSaveFolder = props.getProperty("defaultSaveFolder")?.takeIf { it.isNotBlank() },
            watchedFolders = folders,
            savedSignatureJson = props.getProperty("savedSignatureJson")?.takeIf { it.isNotBlank() },
            hasSeenQuickStartTip = props.getProperty("hasSeenQuickStartTip")?.toBooleanStrictOrNull() ?: false,
            lastSeenVersionCode = props.getProperty("lastSeenVersionCode")?.toIntOrNull() ?: 0,
        )
    }

    fun update(transform: (DesktopSettings) -> DesktopSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        save(next)
    }

    private fun save(s: DesktopSettings) {
        val props = Properties().apply {
            setProperty("appearanceMode", s.appearanceMode.name)
            setProperty("colorTheme", s.colorTheme.name)
            setProperty("motionEnabled", s.motionEnabled.toString())
            setProperty("pdfViewLayout", s.pdfViewLayout.name)
            setProperty("filesViewMode", s.filesViewMode.name)
            setProperty("fileSortField", s.fileSortField.name)
            setProperty("sortAscending", s.sortAscending.toString())
            setProperty("rememberLastPage", s.rememberLastPage.toString())
            setProperty("compressionLevel", s.compressionLevel.name)
            setProperty("compressionQualityPercent", s.compressionQualityPercent.toString())
            setProperty("defaultPageSize", s.defaultPageSize.name)
            setProperty("defaultImageMargin", s.defaultImageMargin.name)
            setProperty("defaultSaveFolder", s.defaultSaveFolder.orEmpty())
            setProperty("watchedFolders", s.watchedFolders.joinToString("|") { it.path })
            setProperty("savedSignatureJson", s.savedSignatureJson.orEmpty())
            setProperty("hasSeenQuickStartTip", s.hasSeenQuickStartTip.toString())
            setProperty("lastSeenVersionCode", s.lastSeenVersionCode.toString())
        }
        runCatching { file.outputStream().use { props.store(it, "ArifsDocViewer Desktop Settings") } }
    }

    private inline fun <reified T : Enum<T>> enumValueOr(name: String?, fallback: T): T {
        if (name.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
    }
}

class DesktopRecentFilesRepository {
    private val file = File(DesktopAppDirs.dataDir(), "recents.properties")
    private val _recents = MutableStateFlow(load())
    val recents: StateFlow<List<RecentDocument>> = _recents.asStateFlow()

    private fun load(): List<RecentDocument> {
        if (!file.exists()) return emptyList()
        val props = Properties()
        runCatching { file.inputStream().use { props.load(it) } }
        val count = props.getProperty("count")?.toIntOrNull() ?: 0
        val list = ArrayList<RecentDocument>(count)
        for (i in 0 until count) {
            val path = props.getProperty("item.$i.path") ?: continue
            val f = File(path)
            if (!f.exists()) continue
            val name = props.getProperty("item.$i.name") ?: f.name
            val type = DocumentType.fromMimeOrName(null, name)
            val size = props.getProperty("item.$i.size")?.toLongOrNull() ?: f.length()
            val lastOpened = props.getProperty("item.$i.lastOpened")?.toLongOrNull() ?: 0L
            val modified = props.getProperty("item.$i.modified")?.toLongOrNull() ?: f.lastModified()
            val added = props.getProperty("item.$i.added")?.toLongOrNull() ?: modified
            val pinned = props.getProperty("item.$i.pinned")?.toBooleanStrictOrNull() ?: false
            val lastPage = props.getProperty("item.$i.lastPage")?.toIntOrNull() ?: 0
            list.add(
                RecentDocument(
                    uriString = f.absolutePath,
                    displayName = name,
                    type = type,
                    sizeBytes = size,
                    lastOpenedEpochMs = lastOpened,
                    modifiedEpochMs = modified,
                    addedEpochMs = added,
                    isPinned = pinned,
                    lastPageIndex = lastPage,
                ),
            )
        }
        return list
    }

    private fun persist(list: List<RecentDocument>) {
        val props = Properties()
        props.setProperty("count", list.size.toString())
        list.forEachIndexed { i, doc ->
            props.setProperty("item.$i.path", doc.uriString)
            props.setProperty("item.$i.name", doc.displayName)
            props.setProperty("item.$i.size", doc.sizeBytes.toString())
            props.setProperty("item.$i.lastOpened", doc.lastOpenedEpochMs.toString())
            props.setProperty("item.$i.modified", doc.modifiedEpochMs.toString())
            props.setProperty("item.$i.added", doc.addedEpochMs.toString())
            props.setProperty("item.$i.pinned", doc.isPinned.toString())
            props.setProperty("item.$i.lastPage", doc.lastPageIndex.toString())
        }
        runCatching { file.outputStream().use { props.store(it, "ArifsDocViewer Desktop Recents") } }
    }

    fun recordOpened(fileOnDisk: File) {
        val now = System.currentTimeMillis()
        val absPath = fileOnDisk.absolutePath
        val existing = _recents.value.find { it.uriString == absPath }
        val (mod, added) = DesktopFileHelper.fileTimestamps(fileOnDisk)
        val entry = RecentDocument(
            uriString = absPath,
            displayName = fileOnDisk.name,
            type = DocumentType.fromMimeOrName(null, fileOnDisk.name),
            sizeBytes = fileOnDisk.length(),
            lastOpenedEpochMs = now,
            modifiedEpochMs = mod,
            addedEpochMs = added,
            isPinned = existing?.isPinned ?: false,
            lastPageIndex = existing?.lastPageIndex ?: 0,
        )
        val updated = listOf(entry) + _recents.value.filterNot { it.uriString == absPath }.take(60)
        _recents.value = updated
        persist(updated)
    }

    fun updateLastPage(path: String, pageIndex: Int) {
        val updated = _recents.value.map {
            if (it.uriString == path) it.copy(lastPageIndex = pageIndex.coerceAtLeast(0)) else it
        }
        _recents.value = updated
        persist(updated)
    }

    fun getLastPage(path: String): Int =
        _recents.value.find { it.uriString == path }?.lastPageIndex ?: 0

    fun togglePin(doc: RecentDocument) {
        val exists = _recents.value.any { it.uriString == doc.uriString }
        val updated = if (exists) {
            _recents.value.map {
                if (it.uriString == doc.uriString) it.copy(isPinned = !it.isPinned) else it
            }
        } else {
            listOf(doc.copy(isPinned = true)) + _recents.value
        }
        _recents.value = updated
        persist(updated)
    }

    fun renameRecent(oldPath: String, newFile: File) {
        val updated = _recents.value.map {
            if (it.uriString == oldPath) {
                it.copy(uriString = newFile.absolutePath, displayName = newFile.name)
            } else it
        }
        _recents.value = updated
        persist(updated)
    }

    fun removeRecent(path: String) {
        val updated = _recents.value.filterNot { it.uriString == path }
        _recents.value = updated
        persist(updated)
    }
}

object DesktopFileHelper {

    fun fileTimestamps(file: File): Pair<Long, Long> {
        val modified = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
        val created = runCatching {
            val attrs = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java)
            attrs.creationTime().toMillis().takeIf { it > 0L } ?: modified
        }.getOrDefault(modified)
        return modified to created
    }

    suspend fun scanFolders(folders: List<WatchedFolder>): List<RecentDocument> = withContext(Dispatchers.IO) {
        val seen = LinkedHashSet<String>()
        val results = ArrayList<RecentDocument>()
        for (folder in folders) {
            val dir = File(folder.path)
            if (!dir.exists() || !dir.isDirectory) continue
            dir.listFiles()?.forEach { child ->
                if (!child.isFile || child.isHidden || child.name.startsWith(".") || child.name.startsWith("._")) return@forEach
                val type = DocumentType.fromMimeOrName(null, child.name)
                if (type == DocumentType.UNKNOWN) return@forEach
                val abs = child.absolutePath
                if (seen.add(abs)) {
                    val (mod, added) = fileTimestamps(child)
                    results.add(
                        RecentDocument(
                            uriString = abs,
                            displayName = child.name,
                            type = type,
                            sizeBytes = child.length(),
                            lastOpenedEpochMs = 0L,
                            modifiedEpochMs = mod,
                            addedEpochMs = added,
                        ),
                    )
                }
            }
        }
        results
    }

    private fun isWindows(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase(Locale.US).contains("win")

    private fun ensureSystemLookAndFeel() {
        runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
    }

    suspend fun pickOpenFile(
        title: String = "Open Document",
        allowedExtensions: Set<String> = setOf("pdf", "docx", "xlsx", "csv", "pptx"),
    ): File? = withContext(Dispatchers.Main) {
        if (isWindows()) {
            ensureSystemLookAndFeel()
            val chooser = JFileChooser().apply {
                dialogTitle = title
                fileSelectionMode = JFileChooser.FILES_ONLY
                isFileHidingEnabled = true
                if (allowedExtensions.isNotEmpty()) {
                    val label = allowedExtensions.joinToString(", ") { "*.$it" }
                    fileFilter = FileNameExtensionFilter("Supported Files ($label)", *allowedExtensions.toTypedArray())
                }
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                chooser.selectedFile
            } else null
        } else {
            val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply {
                filenameFilter = FilenameFilter { _, name ->
                    !name.startsWith(".") && !name.startsWith("._") &&
                        name.substringAfterLast('.', "").lowercase(Locale.US) in allowedExtensions
                }
                isVisible = true
            }
            val chosen = if (dialog.file != null && dialog.directory != null) {
                File(dialog.directory, dialog.file)
            } else null
            dialog.dispose()
            chosen
        }
    }

    suspend fun pickOpenMultipleFiles(
        title: String = "Select Files",
        allowedExtensions: Set<String>,
    ): List<File> = withContext(Dispatchers.Main) {
        if (isWindows()) {
            ensureSystemLookAndFeel()
            val chooser = JFileChooser().apply {
                dialogTitle = title
                fileSelectionMode = JFileChooser.FILES_ONLY
                isFileHidingEnabled = true
                isMultiSelectionEnabled = true
                if (allowedExtensions.isNotEmpty()) {
                    val label = allowedExtensions.joinToString(", ") { "*.$it" }
                    fileFilter = FileNameExtensionFilter("Supported Files ($label)", *allowedExtensions.toTypedArray())
                }
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                chooser.selectedFiles?.toList().orEmpty()
            } else emptyList()
        } else {
            val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply {
                isMultipleMode = true
                filenameFilter = FilenameFilter { _, name ->
                    !name.startsWith(".") && !name.startsWith("._") &&
                        name.substringAfterLast('.', "").lowercase(Locale.US) in allowedExtensions
                }
                isVisible = true
            }
            val chosen = dialog.files?.toList().orEmpty()
            dialog.dispose()
            chosen
        }
    }

    suspend fun pickSaveFile(
        defaultName: String,
        title: String = "Save As",
    ): File? = withContext(Dispatchers.Main) {
        val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE).apply {
            file = defaultName
            isVisible = true
        }
        val chosen = if (dialog.file != null && dialog.directory != null) {
            File(dialog.directory, dialog.file)
        } else null
        dialog.dispose()
        chosen
    }

    suspend fun pickFolder(title: String = "Choose Folder"): File? = withContext(Dispatchers.Main) {
        ensureSystemLookAndFeel()
        val chooser = JFileChooser().apply {
            dialogTitle = title
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            isAcceptAllFileFilterUsed = false
        }
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            chooser.selectedFile
        } else null
    }

    fun openInOsExplorer(file: File) {
        runCatching {
            if (Desktop.isDesktopSupported()) {
                val target = if (file.isDirectory) file else (file.parentFile ?: file)
                Desktop.getDesktop().open(target)
            }
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 0) return ""
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}

object DesktopOtaUpdater {

    suspend fun downloadInstaller(
        url: String,
        fileName: String,
        onProgress: (DownloadProgress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(DesktopAppDirs.dataDir(), "updates").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val destFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")
        if (partFile.exists()) partFile.delete()

        val conn = AppUpdaterCore.openConnectionFollowingRedirects(url)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IOException("Download failed with HTTP $code.")
            }
            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            onProgress(DownloadProgress(0L, totalBytes))

            conn.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(DownloadProgress(downloaded, totalBytes))
                    }
                    output.flush()
                }
            }
        } catch (e: Exception) {
            partFile.delete()
            throw e
        } finally {
            conn.disconnect()
        }

        if (destFile.exists()) destFile.delete()
        if (!partFile.renameTo(destFile)) {
            partFile.copyTo(destFile, overwrite = true)
            partFile.delete()
        }
        destFile
    }

    fun launchInstaller(file: File): Result<Unit> = runCatching {
        if (!file.exists()) error("Installer file not found: ${file.absolutePath}")
        val os = System.getProperty("os.name").orEmpty().lowercase(Locale.US)
        when {
            os.contains("win") -> {
                if (file.extension.equals("msi", ignoreCase = true)) {
                    ProcessBuilder("msiexec", "/i", file.absolutePath).start()
                } else {
                    ProcessBuilder(file.absolutePath).start()
                }
            }
            os.contains("mac") -> {
                ProcessBuilder("open", file.absolutePath).start()
            }
            else -> {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().open(file)
                } else {
                    error("Opening installers is not supported on this OS.")
                }
            }
        }
    }
}
