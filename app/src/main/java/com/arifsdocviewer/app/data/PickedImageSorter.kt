package com.arifsdocviewer.app.data

data class PickedImageItem(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val modifiedEpochMs: Long,
    val addedOrder: Int,
)

enum class ImageSortField(
    val label: String,
    val shortLabel: String,
    val defaultAscending: Boolean,
) {
    ADDED_ORDER("Added order", "Order", true),
    NAME("Name", "Name", true),
    MODIFIED_DATE("Modified date", "Modified", false),
    SIZE("File size", "Size", false),
}

/**
 * Pure-Kotlin sorter for picked image lists (JPG to PDF).
 */
object PickedImageSorter {

    fun sort(
        items: List<PickedImageItem>,
        field: ImageSortField,
        ascending: Boolean,
    ): List<PickedImageItem> {
        if (items.size <= 1) return items
        val asc: Comparator<PickedImageItem> = when (field) {
            ImageSortField.ADDED_ORDER -> compareBy { it.addedOrder }
            ImageSortField.NAME -> compareBy { it.displayName.lowercase() }
            ImageSortField.MODIFIED_DATE -> compareBy { it.modifiedEpochMs }
            ImageSortField.SIZE -> compareBy { it.sizeBytes.coerceAtLeast(0L) }
        }
        val effective = if (ascending) asc else asc.reversed()
        return items.sortedWith(
            effective.thenBy { it.displayName.lowercase() }.thenBy { it.addedOrder },
        )
    }
}
