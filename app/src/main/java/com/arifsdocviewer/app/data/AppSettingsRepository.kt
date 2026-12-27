package com.arifsdocviewer.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arifsdocviewer.app.engine.pdf.CompressionLevel
import com.arifsdocviewer.app.engine.pdf.ImageMarginOption
import com.arifsdocviewer.app.engine.pdf.PageSizeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

enum class AppearanceMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black"),
}

enum class ColorThemePreset(val label: String, val subtitle: String) {
    DYNAMIC("Material You", "Adapts to wallpaper"),
    SLATE_INDIGO("Slate Indigo", "Cool minimalist blue"),
    FOREST_SAGE("Forest Sage", "Calm green tint"),
    WARM_PAPER("Warm Paper", "Soft sepia stone"),
}

enum class PdfViewLayout(val label: String) {
    SCROLL("Scroll"),
    SINGLE_PAGE("1 Page"),
    THUMBNAILS("Thumbnails"),
    GRID("Grid"),
}

data class SyncedFolder(
    val uriString: String,
    val label: String,
)

/**
 * Pure-Kotlin codec for storing multiple user-selected folders in Preferences DataStore
 * without depending on Android's org.json stubs during JVM unit tests.
 */
object SyncedFolderCodec {
    private fun escape(s: String): String =
        s.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A")

    private fun unescape(s: String): String =
        s.replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")

    fun encode(folders: List<SyncedFolder>): String =
        folders
            .distinctBy { it.uriString }
            .joinToString("\n") { "${escape(it.uriString)}|${escape(it.label)}" }

    fun decode(raw: String?): List<SyncedFolder> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("\n").mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val idx = line.indexOf('|')
            if (idx <= 0) return@mapNotNull null
            val uri = unescape(line.substring(0, idx))
            val label = unescape(line.substring(idx + 1)).ifBlank { "Folder" }
            SyncedFolder(uriString = uri, label = label)
        }.distinctBy { it.uriString }
    }
}

data class AppSettings(
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val colorTheme: ColorThemePreset = ColorThemePreset.DYNAMIC,
    val motionEnabled: Boolean = true,
    val pdfViewLayout: PdfViewLayout = PdfViewLayout.SCROLL,
    val filesViewMode: FilesViewMode = FilesViewMode.LIST,
    val fileSortField: FileSortField = FileSortField.RECENTLY_VIEWED,
    val fileSortAscending: Boolean = false,
    val defaultSaveFolderUri: String? = null,
    val defaultSaveFolderLabel: String = "Ask every time",
    val askWhereToSaveEveryTime: Boolean = true,
    val allowedFolders: List<SyncedFolder> = emptyList(),
    val syncRootDownloads: Boolean = true,
    val defaultPageSize: PageSizeOption = PageSizeOption.A4,
    val defaultCompressionLevel: CompressionLevel = CompressionLevel.MEDIUM,
    val compressionQualityPercent: Int = 65,
    val defaultImageMargin: ImageMarginOption = ImageMarginOption.NORMAL,
    val savedSignatureJson: String? = null,
    val lastSeenChangelogVersionCode: Int = 0,
)

class AppSettingsRepository(private val context: Context) {

    private object Keys {
        val APPEARANCE = stringPreferencesKey("appearance_mode")
        val COLOR_THEME = stringPreferencesKey("color_theme")
        val MOTION_ENABLED = booleanPreferencesKey("motion_enabled")
        val PDF_VIEW_LAYOUT = stringPreferencesKey("pdf_view_layout")
        val FILES_VIEW_MODE = stringPreferencesKey("files_view_mode")
        val FILE_SORT_FIELD = stringPreferencesKey("file_sort_field")
        val FILE_SORT_ASCENDING = booleanPreferencesKey("file_sort_ascending")
        val DEFAULT_FOLDER_URI = stringPreferencesKey("default_save_folder_uri")
        val DEFAULT_FOLDER_LABEL = stringPreferencesKey("default_save_folder_label")
        val ASK_EVERY_TIME = booleanPreferencesKey("ask_where_to_save")
        val ALLOWED_FOLDERS = stringPreferencesKey("allowed_folders_list")
        val SYNC_ROOT_DOWNLOADS = booleanPreferencesKey("sync_root_downloads")
        // Legacy single-folder keys kept for seamless migration
        val LEGACY_WATCHED_URI = stringPreferencesKey("watched_folder_uri")
        val LEGACY_WATCHED_LABEL = stringPreferencesKey("watched_folder_label")
        val PAGE_SIZE = stringPreferencesKey("default_page_size")
        val COMPRESSION = stringPreferencesKey("default_compression")
        val COMPRESSION_QUALITY = intPreferencesKey("compression_quality_percent")
        val IMAGE_MARGIN = stringPreferencesKey("default_image_margin")
        val SIGNATURE_JSON = stringPreferencesKey("saved_signature_json")
        val LAST_SEEN_CHANGELOG_VERSION = intPreferencesKey("last_seen_changelog_version_code")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val decodedFolders = SyncedFolderCodec.decode(prefs[Keys.ALLOWED_FOLDERS]).toMutableList()
        // Seamlessly migrate any legacy single watched folder if not already in list
        val legacyUri = prefs[Keys.LEGACY_WATCHED_URI]?.takeIf { it.isNotBlank() }
        if (legacyUri != null && decodedFolders.none { it.uriString == legacyUri }) {
            decodedFolders.add(
                SyncedFolder(
                    uriString = legacyUri,
                    label = prefs[Keys.LEGACY_WATCHED_LABEL]?.takeIf { it.isNotBlank() } ?: "Selected Folder",
                ),
            )
        }

        val sortField = enumOrDefault(prefs[Keys.FILE_SORT_FIELD], FileSortField.RECENTLY_VIEWED)
        AppSettings(
            appearanceMode = enumOrDefault(prefs[Keys.APPEARANCE], AppearanceMode.SYSTEM),
            colorTheme = enumOrDefault(prefs[Keys.COLOR_THEME], ColorThemePreset.DYNAMIC),
            motionEnabled = prefs[Keys.MOTION_ENABLED] ?: true,
            pdfViewLayout = enumOrDefault(prefs[Keys.PDF_VIEW_LAYOUT], PdfViewLayout.SCROLL),
            filesViewMode = enumOrDefault(prefs[Keys.FILES_VIEW_MODE], FilesViewMode.LIST),
            fileSortField = sortField,
            fileSortAscending = prefs[Keys.FILE_SORT_ASCENDING] ?: sortField.defaultAscending,
            defaultSaveFolderUri = prefs[Keys.DEFAULT_FOLDER_URI]?.takeIf { it.isNotBlank() },
            defaultSaveFolderLabel = prefs[Keys.DEFAULT_FOLDER_LABEL] ?: "Ask every time",
            askWhereToSaveEveryTime = prefs[Keys.ASK_EVERY_TIME] ?: true,
            allowedFolders = decodedFolders,
            syncRootDownloads = prefs[Keys.SYNC_ROOT_DOWNLOADS] ?: true,
            defaultPageSize = enumOrDefault(prefs[Keys.PAGE_SIZE], PageSizeOption.A4),
            defaultCompressionLevel = enumOrDefault(prefs[Keys.COMPRESSION], CompressionLevel.MEDIUM),
            compressionQualityPercent = (prefs[Keys.COMPRESSION_QUALITY] ?: 65).coerceIn(20, 95),
            defaultImageMargin = enumOrDefault(prefs[Keys.IMAGE_MARGIN], ImageMarginOption.NORMAL),
            savedSignatureJson = prefs[Keys.SIGNATURE_JSON]?.takeIf { it.isNotBlank() },
            lastSeenChangelogVersionCode = prefs[Keys.LAST_SEEN_CHANGELOG_VERSION] ?: 0,
        )
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        context.settingsDataStore.edit { it[Keys.APPEARANCE] = mode.name }
    }

    suspend fun setColorTheme(preset: ColorThemePreset) {
        context.settingsDataStore.edit { it[Keys.COLOR_THEME] = preset.name }
    }

    suspend fun setMotionEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.MOTION_ENABLED] = enabled }
    }

    suspend fun setPdfViewLayout(layout: PdfViewLayout) {
        context.settingsDataStore.edit { it[Keys.PDF_VIEW_LAYOUT] = layout.name }
    }

    suspend fun setFilesViewMode(mode: FilesViewMode) {
        context.settingsDataStore.edit { it[Keys.FILES_VIEW_MODE] = mode.name }
    }

    suspend fun setFileSort(field: FileSortField, ascending: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.FILE_SORT_FIELD] = field.name
            prefs[Keys.FILE_SORT_ASCENDING] = ascending
        }
    }

    suspend fun markChangelogSeen(versionCode: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_SEEN_CHANGELOG_VERSION] = versionCode
        }
    }

    suspend fun addAllowedFolder(uriString: String, label: String) {
        if (uriString.isBlank()) return
        context.settingsDataStore.edit { prefs ->
            val current = SyncedFolderCodec.decode(prefs[Keys.ALLOWED_FOLDERS]).toMutableList()
            current.removeAll { it.uriString == uriString }
            current.add(SyncedFolder(uriString = uriString, label = label.ifBlank { "Selected Folder" }))
            prefs[Keys.ALLOWED_FOLDERS] = SyncedFolderCodec.encode(current)
            prefs.remove(Keys.LEGACY_WATCHED_URI)
            prefs.remove(Keys.LEGACY_WATCHED_LABEL)
        }
    }

    suspend fun removeAllowedFolder(uriString: String) {
        context.settingsDataStore.edit { prefs ->
            val updated = SyncedFolderCodec.decode(prefs[Keys.ALLOWED_FOLDERS])
                .filterNot { it.uriString == uriString }
            prefs[Keys.ALLOWED_FOLDERS] = SyncedFolderCodec.encode(updated)
            if (prefs[Keys.LEGACY_WATCHED_URI] == uriString) {
                prefs.remove(Keys.LEGACY_WATCHED_URI)
                prefs.remove(Keys.LEGACY_WATCHED_LABEL)
            }
        }
    }

    suspend fun setSyncRootDownloads(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SYNC_ROOT_DOWNLOADS] = enabled }
    }

    suspend fun setDefaultSaveFolder(uriString: String?, label: String) {
        context.settingsDataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) {
                prefs.remove(Keys.DEFAULT_FOLDER_URI)
                prefs[Keys.DEFAULT_FOLDER_LABEL] = "Ask every time"
                prefs[Keys.ASK_EVERY_TIME] = true
            } else {
                prefs[Keys.DEFAULT_FOLDER_URI] = uriString
                prefs[Keys.DEFAULT_FOLDER_LABEL] = label
                prefs[Keys.ASK_EVERY_TIME] = false
            }
        }
    }

    suspend fun setAskWhereToSaveEveryTime(ask: Boolean) {
        context.settingsDataStore.edit { it[Keys.ASK_EVERY_TIME] = ask }
    }

    suspend fun setDefaultPageSize(size: PageSizeOption) {
        context.settingsDataStore.edit { it[Keys.PAGE_SIZE] = size.name }
    }

    suspend fun setDefaultCompressionLevel(level: CompressionLevel) {
        context.settingsDataStore.edit { it[Keys.COMPRESSION] = level.name }
    }

    suspend fun setCompressionQualityPercent(percent: Int) {
        context.settingsDataStore.edit { it[Keys.COMPRESSION_QUALITY] = percent.coerceIn(20, 95) }
    }

    suspend fun setDefaultImageMargin(margin: ImageMarginOption) {
        context.settingsDataStore.edit { it[Keys.IMAGE_MARGIN] = margin.name }
    }

    suspend fun setSavedSignature(json: String?) {
        context.settingsDataStore.edit { prefs ->
            if (json.isNullOrBlank()) prefs.remove(Keys.SIGNATURE_JSON)
            else prefs[Keys.SIGNATURE_JSON] = json
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
