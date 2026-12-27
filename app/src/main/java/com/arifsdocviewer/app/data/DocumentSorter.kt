package com.arifsdocviewer.app.data

enum class FilesViewMode {
    LIST,
    THUMBNAIL,
}

enum class FileSortField(
    val label: String,
    val shortLabel: String,
    val defaultAscending: Boolean,
) {
    RECENTLY_VIEWED("Recently viewed", "Recent", false),
    MODIFIED_DATE("Modified date", "Modified", false),
    ADDED_DATE("Added date", "Added", false),
    NAME("Name", "Name", true),
    SIZE("File size", "Size", false),
    TYPE("File type", "Type", true),
}

/**
 * Pure-Kotlin document sorting engine.
 * Always keeps pinned documents at the top while sorting pinned and unpinned groups
 * by the selected field and direction, with a deterministic case-insensitive name tie-breaker.
 */
object DocumentSorter {

    fun sort(
        items: List<RecentDocument>,
        field: FileSortField,
        ascending: Boolean,
    ): List<RecentDocument> {
        if (items.size <= 1) return items
        val fieldComparator = comparatorFor(field, ascending)
        return items.sortedWith(
            compareByDescending<RecentDocument> { it.isPinned }
                .then(fieldComparator)
                .thenBy { it.displayName.lowercase() },
        )
    }

    private fun comparatorFor(
        field: FileSortField,
        ascending: Boolean,
    ): Comparator<RecentDocument> {
        val asc: Comparator<RecentDocument> = when (field) {
            FileSortField.RECENTLY_VIEWED -> Comparator { a, b ->
                val aOpened = a.lastOpenedEpochMs > 0L
                val bOpened = b.lastOpenedEpochMs > 0L
                // Opened documents always group together relative to never-opened synced docs
                val openCmp = aOpened.compareTo(bOpened)
                if (openCmp != 0) {
                    openCmp
                } else if (aOpened) {
                    a.lastOpenedEpochMs.compareTo(b.lastOpenedEpochMs)
                } else {
                    a.modifiedEpochMs.compareTo(b.modifiedEpochMs)
                }
            }
            FileSortField.MODIFIED_DATE -> compareBy { it.modifiedEpochMs }
            FileSortField.ADDED_DATE -> compareBy { it.addedEpochMs }
            FileSortField.NAME -> compareBy { it.displayName.lowercase() }
            FileSortField.SIZE -> compareBy { it.sizeBytes.coerceAtLeast(0L) }
            FileSortField.TYPE -> compareBy { it.type.displayName.lowercase() }
        }
        return if (ascending) asc else asc.reversed()
    }
}
