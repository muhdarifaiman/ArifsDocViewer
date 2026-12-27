package com.arifsdocviewer.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PickedImageSorterTest {

    private val img1 = PickedImageItem(
        uriString = "content://img/1",
        displayName = "zeta.jpg",
        sizeBytes = 300_000L,
        modifiedEpochMs = 2_000L,
        addedOrder = 0,
    )

    private val img2 = PickedImageItem(
        uriString = "content://img/2",
        displayName = "Alpha.png",
        sizeBytes = 900_000L,
        modifiedEpochMs = 5_000L,
        addedOrder = 1,
    )

    private val img3 = PickedImageItem(
        uriString = "content://img/3",
        displayName = "middle.jpg",
        sizeBytes = 100_000L,
        modifiedEpochMs = 1_000L,
        addedOrder = 2,
    )

    private val sample = listOf(img1, img2, img3)

    @Test
    fun sortByAddedOrder_ascAndDesc() {
        val asc = PickedImageSorter.sort(sample.reversed(), ImageSortField.ADDED_ORDER, ascending = true)
        assertEquals(listOf("zeta.jpg", "Alpha.png", "middle.jpg"), asc.map { it.displayName })

        val desc = PickedImageSorter.sort(sample, ImageSortField.ADDED_ORDER, ascending = false)
        assertEquals(listOf("middle.jpg", "Alpha.png", "zeta.jpg"), desc.map { it.displayName })
    }

    @Test
    fun sortByName_caseInsensitiveAscAndDesc() {
        val asc = PickedImageSorter.sort(sample, ImageSortField.NAME, ascending = true)
        assertEquals(listOf("Alpha.png", "middle.jpg", "zeta.jpg"), asc.map { it.displayName })

        val desc = PickedImageSorter.sort(sample, ImageSortField.NAME, ascending = false)
        assertEquals(listOf("zeta.jpg", "middle.jpg", "Alpha.png"), desc.map { it.displayName })
    }

    @Test
    fun sortByModifiedDateAndSize_ordersCorrectly() {
        val modDesc = PickedImageSorter.sort(sample, ImageSortField.MODIFIED_DATE, ascending = false)
        assertEquals(listOf("Alpha.png", "zeta.jpg", "middle.jpg"), modDesc.map { it.displayName })

        val sizeDesc = PickedImageSorter.sort(sample, ImageSortField.SIZE, ascending = false)
        assertEquals(listOf("Alpha.png", "zeta.jpg", "middle.jpg"), sizeDesc.map { it.displayName })

        val sizeAsc = PickedImageSorter.sort(sample, ImageSortField.SIZE, ascending = true)
        assertEquals(listOf("middle.jpg", "zeta.jpg", "Alpha.png"), sizeAsc.map { it.displayName })
    }
}
