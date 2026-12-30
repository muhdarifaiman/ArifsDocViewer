package com.arifsdocviewer.app.data

enum class AppPlatform {
    ALL,
    ANDROID,
    DESKTOP,
}

data class ChangelogItem(
    val title: String,
    val detail: String,
    val platform: AppPlatform = AppPlatform.ALL,
)

data class ReleaseChangelog(
    val versionCode: Int,
    val versionName: String,
    val headline: String,
    val items: List<ChangelogItem>,
)

/**
 * Single source of truth for per-version first-launch changelogs and release history.
 * Update CURRENT_VERSION_CODE / CURRENT_VERSION_NAME (matching app/build.gradle.kts)
 * and prepend the new ReleaseChangelog to allReleases for every new build.
 */
object AppChangelog {

    const val CURRENT_VERSION_CODE = 51
    const val CURRENT_VERSION_NAME = "5.0.1"

    val allReleases: List<ReleaseChangelog> = listOf(
        ReleaseChangelog(
            versionCode = 51,
            versionName = "5.0.1",
            headline = "Bug fixes in v5.0.1",
            items = listOf(
                ChangelogItem(
                    title = "Word, Excel & PowerPoint Opening Fix",
                    detail = "Fixed an XML parser compatibility error on Android when opening .docx, .xlsx, and .pptx documents.",
                    platform = AppPlatform.ANDROID,
                ),
                ChangelogItem(
                    title = "Keep WhatsApp & External Files Accessible",
                    detail = "Saved a durable copy of files opened from WhatsApp and other apps so reopening them from Recents after an app update no longer fails.",
                    platform = AppPlatform.ANDROID,
                ),
                ChangelogItem(
                    title = "macOS App Launch Fix",
                    detail = "Fixed macOS app bundle naming and runtime modules so Arif's DocuTools launches reliably on macOS.",
                    platform = AppPlatform.DESKTOP,
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 50,
            versionName = "5.0",
            headline = "Welcome to Arif's DocuTools v5.0",
            items = listOf(
                ChangelogItem(
                    title = "Renamed to Arif's DocuTools",
                    detail = "Updated the app name while keeping all your existing files, settings, and in-app updates intact.",
                ),
                ChangelogItem(
                    title = "True MS Word Page-Layout Viewer",
                    detail = "Word (.docx) documents now render on white paper pages with margins, text colors, highlights, bold/italic/underline/strikethrough, alignments, styled tables, and pinch-to-zoom — plus an Edit toggle.",
                ),
                ChangelogItem(
                    title = "True PowerPoint Slide Canvas Viewer",
                    detail = "PowerPoint (.pptx) decks now render at their exact 16:9 / 4:3 slide aspect ratio with positioned text boxes, shape fills, slide backgrounds, and images — plus an Edit Slide toggle.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 43,
            versionName = "4.1",
            headline = "A Warmer, Smoother v4.1",
            items = listOf(
                ChangelogItem(
                    title = "Material Expressive Motion & Polish",
                    detail = "Added smooth spring screen and tab transitions, hover/press micro-interactions, skeleton loading states, animated action feedback overlays, and What's New.",
                    platform = AppPlatform.DESKTOP,
                ),
                ChangelogItem(
                    title = "Friendly Empty States & Quick-Start Tips",
                    detail = "Redesigned empty screens with warm illustrations, drag-and-drop guidance, and a dismissible Quick-Start tip strip so anyone can jump right in.",
                ),
                ChangelogItem(
                    title = "Guided 2-Step PDF Tools & Plain-Language Hints",
                    detail = "Added a clear Step 1 / Step 2 progress bar in PDF Tools, everyday-friendly labels and examples, and post-save quick actions.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 42,
            versionName = "4.0.2",
            headline = "What's new in v4.0.2",
            items = listOf(
                ChangelogItem(
                    title = "Unified App Icon & Smaller Desktop Installers",
                    detail = "Matched the macOS and Windows app icons to the mobile icon and trimmed unused runtime modules to significantly reduce desktop installer size.",
                    platform = AppPlatform.DESKTOP,
                ),
                ChangelogItem(
                    title = "macOS Menu Bar, Desktop Thumbnails & Shared Previews",
                    detail = "Added native macOS menu bar shortcuts (File, View, Tools), PDF Page 1 thumbnail previews on Desktop, shared conversion & compression preview controls, and stopped automatic Downloads scanning on Desktop.",
                    platform = AppPlatform.DESKTOP,
                ),
                ChangelogItem(
                    title = "Hidden System File Filtering",
                    detail = "Filtered out hidden files, dotfiles, and AppleDouble metadata when scanning folders.",
                    platform = AppPlatform.ANDROID,
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 41,
            versionName = "4.0.1",
            headline = "Bug fixes in v4.0.1",
            items = listOf(
                ChangelogItem(
                    title = "Desktop In-App Updates & File Dialog Fix",
                    detail = "Fixed macOS and Windows file/folder picker dialogs crashing on the UI thread, added Organize Pages controls, and added automatic in-app installer downloads (.dmg, .msi, .exe) with live progress.",
                    platform = AppPlatform.DESKTOP,
                ),
                ChangelogItem(
                    title = "PDF Viewer, Annotations & Tools Reliability",
                    detail = "Fixed rotated PDF page alignment for annotations and OCR, tall text-note rendering, large PDF thumbnail memory usage, and shared-image/encrypted-PDF handling.",
                ),
                ChangelogItem(
                    title = "Spreadsheet Formulas, Office Viewers & Security",
                    detail = "Fixed scientific notation and nested expressions in spreadsheet formulas, hardened XML parsing against XXE, and improved DOCX/PPTX/XLSX saving and state resets.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 40,
            versionName = "4.0",
            headline = "What's new in v4.0",
            items = listOf(
                ChangelogItem(
                    title = "macOS & Windows Desktop Apps",
                    detail = "Now runs natively on macOS (.dmg) and Windows (.msi / .exe) with full PDF, Word, Excel/CSV, and PowerPoint viewing, editing, annotations, PDF tools, and drag-and-drop support.",
                    platform = AppPlatform.DESKTOP,
                ),
                ChangelogItem(
                    title = "Shared Multi-Platform Core",
                    detail = "Unified Office document engines, PDF page math, and self-hosted update checking.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 34,
            versionName = "3.2",
            headline = "What's new in v3.2",
            items = listOf(
                ChangelogItem(
                    title = "Self-Hosted In-App APK Updates",
                    detail = "Automatically checks GitHub Releases on launch (and on demand via Settings → Check for Updates), shows release notes, streams the APK download with live progress, and launches Android's installer.",
                ),
                ChangelogItem(
                    title = "Bug Fix: ExternalStorageProvider Permission Denial",
                    detail = "Added direct storage fallback and automatic Recents URI healing when older SAF links lose read permission, persisted Save As permissions across restarts, and added a one-tap Re-select File recovery screen.",
                ),
                ChangelogItem(
                    title = "Bug Fix: Bitmap Crash Prevention During Transitions",
                    detail = "Eliminated unsafe manual bitmap recycling on active Compose UI frames across PDF Viewer, PDF Tools, and Output Preview.",
                ),
                ChangelogItem(
                    title = "Bug Fix: Rotated PDF Annotations & Page Reordering",
                    detail = "Fixed saved annotations misaligning on 90°/180°/270° rotated or cropped PDFs, and remapped annotations automatically when pages are reordered or deleted in Organize Pages.",
                ),
                ChangelogItem(
                    title = "Bug Fix: Portrait Photo Orientation & Single-Image Share",
                    detail = "Auto-oriented EXIF portrait photos in Images to PDF and PDF Image Stamps, added direct single-image Share Sheet support, and used SAF fallback for image reading.",
                ),
                ChangelogItem(
                    title = "Bug Fix: Recents Sync, Search Debouncing & Spreadsheet Edits",
                    detail = "Synced Save As and Export to PDF copies directly to Recents, debounced full-PDF text search, fixed Grid View page jumps (including Page 1), guarded viewer saves, and fixed editing sparse spreadsheet rows.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 32,
            versionName = "3.1.1",
            headline = "Bug fixes in v3.1.1",
            items = listOf(
                ChangelogItem(
                    title = "Bug Fix: Infinite PDF Loading on Reopen",
                    detail = "Fixed a layout-attachment deadlock when resuming a PDF at its remembered last page or reloading after saving changes on page 2+.",
                ),
                ChangelogItem(
                    title = "Bug Fix: 2-Finger Zoom & Pan in Annotate Mode",
                    detail = "Fixed pinch-to-zoom and 2-finger panning not responding while annotating PDFs, with staggered finger lift-off and Eraser pinch protection.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 31,
            versionName = "3.1",
            headline = "What's new in v3.1",
            items = listOf(
                ChangelogItem(
                    title = "Pro PDF Annotation Studio",
                    detail = "2-finger zoom & pan while annotating, swipe-to-erase + Clear Page with full Undo/Redo, thickness & opacity sliders, straight-line highlighter lock, and Left/Center/Right text alignment.",
                ),
                ChangelogItem(
                    title = "Interactive Signatures & Image Stamps",
                    detail = "Insert photos or logos onto PDF pages, and drag, proportionally resize, recolor, or delete placed signatures and images anytime.",
                ),
                ChangelogItem(
                    title = "Remember Last Page per PDF",
                    detail = "PDFs automatically reopen right on the last page you were reading.",
                ),
                ChangelogItem(
                    title = "Home Batch Actions & Quick File Menu",
                    detail = "Long-press files on Home to batch Merge PDFs, Share, or Delete, and use the ⋮ menu to Rename, Duplicate, or view File Info.",
                ),
                ChangelogItem(
                    title = "Smart Cache Manager & Changelog History",
                    detail = "Automatic 24h stale-cache cleanup on startup, a live Storage & Cache card in Settings, and a Previous Versions viewer right inside this dialog.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 30,
            versionName = "3.0",
            headline = "What's new in v3.0",
            items = listOf(
                ChangelogItem(
                    title = "2-Step Preview & Confirm for All PDF Tools",
                    detail = "Configure files and options in Step 1, then visually swipe through the generated PDF pages in Step 2 before saving.",
                ),
                ChangelogItem(
                    title = "Visual Split PDF & Direct Scan to PDF",
                    detail = "Color-coded Split PDF page thumbnails with tap-to-cut cues & presets, plus immediate camera launch for Scan to PDF.",
                ),
                ChangelogItem(
                    title = "Cohesive Material 3 Expressive Motion & Fit-to-Image Fix",
                    detail = "Layered screen transitions with zero background flash, and fixed the Fit to Image padding crash.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 29,
            versionName = "2.9",
            headline = "What's new in v2.9",
            items = listOf(
                ChangelogItem(
                    title = "Thumbnail/List View & Sorter in All PDF Tools",
                    detail = "Unified 2-column Thumbnail Grid, List toggle, 6-field Sorter, and quick Search across all single-file tools, Merge PDF (with numbered order badges), and JPG to PDF.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 28,
            versionName = "2.8",
            headline = "What's new in v2.8",
            items = listOf(
                ChangelogItem(
                    title = "Version Changelog on First Launch",
                    detail = "Automatically highlights what changed once after each update and stays accessible in Settings → About.",
                ),
            ),
        ),
        ReleaseChangelog(
            versionCode = 27,
            versionName = "2.7",
            headline = "What's new in v2.7",
            items = listOf(
                ChangelogItem(
                    title = "Thumbnail Grid, Sorting, Delete Confirmation & Skeletons",
                    detail = "Added Home Thumbnail/List toggle, persisted 6-field sorting, two-option Delete confirmation, shimmer skeleton loading, animated action feedback, and consistent Back navigation to Files.",
                ),
            ),
        ),
    )

    val currentRelease: ReleaseChangelog
        get() = allReleases.first()

    fun releasesFor(platform: AppPlatform): List<ReleaseChangelog> = allReleases.mapNotNull { rel ->
        val filtered = rel.items.filter { it.platform == AppPlatform.ALL || it.platform == platform }
        if (filtered.isEmpty()) null else rel.copy(items = filtered)
    }

    fun currentReleaseFor(platform: AppPlatform): ReleaseChangelog =
        releasesFor(platform).firstOrNull() ?: currentRelease

    fun shouldShowOnLaunch(
        lastSeenVersionCode: Int,
        currentVersionCode: Int = CURRENT_VERSION_CODE,
    ): Boolean = currentVersionCode > lastSeenVersionCode
}
