package com.arifsdocviewer.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentSorterTest {

    private val docAlpha = RecentDocument(
        uriString = "file:///alpha.pdf",
        displayName = "Alpha.pdf",
        type = DocumentType.PDF,
        sizeBytes = 500_000L,
        lastOpenedEpochMs = 1_000L,
        modifiedEpochMs = 5_000L,
        addedEpochMs = 2_000L,
        isPinned = false,
    )

    private val docBeta = RecentDocument(
        uriString = "file:///beta.docx",
        displayName = "beta.docx",
        type = DocumentType.DOCX,
        sizeBytes = 200_000L,
        lastOpenedEpochMs = 3_000L,
        modifiedEpochMs = 3_000L,
        addedEpochMs = 6_000L,
        isPinned = false,
    )

    private val docGammaUnopened = RecentDocument(
        uriString = "file:///gamma.xlsx",
        displayName = "Gamma.xlsx",
        type = DocumentType.XLSX,
        sizeBytes = 900_000L,
        lastOpenedEpochMs = 0L,
        modifiedEpochMs = 8_000L,
        addedEpochMs = 4_000L,
        isPinned = false,
    )

    private val docPinnedOld = RecentDocument(
        uriString = "file:///z_pinned.pptx",
        displayName = "Z_Pinned.pptx",
        type = DocumentType.PPTX,
        sizeBytes = 100_000L,
        lastOpenedEpochMs = 500L,
        modifiedEpochMs = 1_000L,
        addedEpochMs = 1_000L,
        isPinned = true,
    )

    private val docPinnedNew = RecentDocument(
        uriString = "file:///a_pinned.pdf",
        displayName = "A_Pinned.pdf",
        type = DocumentType.PDF,
        sizeBytes = 800_000L,
        lastOpenedEpochMs = 2_000L,
        modifiedEpochMs = 9_000L,
        addedEpochMs = 9_000L,
        isPinned = true,
    )

    private val sample = listOf(docAlpha, docBeta, docGammaUnopened, docPinnedOld, docPinnedNew)

    @Test
    fun sortByRecentlyViewed_placesPinnedFirstAndOpenedBeforeUnopened() {
        val desc = DocumentSorter.sort(sample, FileSortField.RECENTLY_VIEWED, ascending = false)
        assertEquals(
            listOf("A_Pinned.pdf", "Z_Pinned.pptx", "beta.docx", "Alpha.pdf", "Gamma.xlsx"),
            desc.map { it.displayName },
        )
    }

    @Test
    fun sortByName_respectsCaseInsensitiveAscAndDescWhileKeepingPinnedOnTop() {
        val asc = DocumentSorter.sort(sample, FileSortField.NAME, ascending = true)
        assertEquals(
            listOf("A_Pinned.pdf", "Z_Pinned.pptx", "Alpha.pdf", "beta.docx", "Gamma.xlsx"),
            asc.map { it.displayName },
        )

        val desc = DocumentSorter.sort(sample, FileSortField.NAME, ascending = false)
        assertEquals(
            listOf("Z_Pinned.pptx", "A_Pinned.pdf", "Gamma.xlsx", "beta.docx", "Alpha.pdf"),
            desc.map { it.displayName },
        )
    }

    @Test
    fun sortByModifiedAndAddedDate_ordersCorrectly() {
        val modDesc = DocumentSorter.sort(sample, FileSortField.MODIFIED_DATE, ascending = false)
        assertEquals(
            listOf("A_Pinned.pdf", "Z_Pinned.pptx", "Gamma.xlsx", "Alpha.pdf", "beta.docx"),
            modDesc.map { it.displayName },
        )

        val addedDesc = DocumentSorter.sort(sample, FileSortField.ADDED_DATE, ascending = false)
        assertEquals(
            listOf("A_Pinned.pdf", "Z_Pinned.pptx", "beta.docx", "Gamma.xlsx", "Alpha.pdf"),
            addedDesc.map { it.displayName },
        )
    }

    @Test
    fun sortBySizeAndType_ordersCorrectly() {
        val sizeDesc = DocumentSorter.sort(sample, FileSortField.SIZE, ascending = false)
        assertEquals(
            listOf("A_Pinned.pdf", "Z_Pinned.pptx", "Gamma.xlsx", "Alpha.pdf", "beta.docx"),
            sizeDesc.map { it.displayName },
        )

        val typeAsc = DocumentSorter.sort(sample, FileSortField.TYPE, ascending = true)
        assertEquals(
            // Pinned: PDF ("PDF") < PowerPoint ("PowerPoint")
            // Unpinned: Excel ("Excel") < PDF ("PDF") < Word ("Word")
            listOf("A_Pinned.pdf", "Z_Pinned.pptx", "Gamma.xlsx", "Alpha.pdf", "beta.docx"),
            typeAsc.map { it.displayName },
        )
    }
}
