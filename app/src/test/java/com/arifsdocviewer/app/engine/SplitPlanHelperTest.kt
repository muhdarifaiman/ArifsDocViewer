package com.arifsdocviewer.app.engine

import com.arifsdocviewer.app.engine.pdf.SplitPlanHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitPlanHelperTest {

    @Test
    fun buildSplitPartsAndPageMap_handlesContiguousAndSinglePages() {
        val parts = SplitPlanHelper.buildSplitParts("1-3, 4, 5-6", totalPages = 6)
        assertEquals(3, parts.size)
        assertEquals("p.1–3", parts[0].label)
        assertEquals(3, parts[0].pageCount)
        assertEquals("p.4", parts[1].label)
        assertEquals(1, parts[1].pageCount)
        assertEquals("p.5–6", parts[2].label)
        assertEquals(2, parts[2].pageCount)

        val map = SplitPlanHelper.pageToPartMap(parts)
        assertEquals(mapOf(0 to 0, 1 to 0, 2 to 0, 3 to 1, 4 to 2, 5 to 2), map)
        assertEquals(setOf(2, 3), SplitPlanHelper.cutAfterPages(parts, totalPages = 6))
    }

    @Test
    fun toggleCutAfterPage_addsAndRemovesBoundariesCleanly() {
        // Start with 6 pages split in half: "1-3, 4-6" (cut after index 2)
        val addedCut = SplitPlanHelper.toggleCutAfterPage("1-3, 4-6", cutAfterZeroBasedPage = 0, totalPages = 6)
        assertEquals("1, 2-3, 4-6", addedCut)

        // Removing the cut after index 2 merges 2-3 and 4-6 into 2-6
        val removedCut = SplitPlanHelper.toggleCutAfterPage(addedCut, cutAfterZeroBasedPage = 2, totalPages = 6)
        assertEquals("1, 2-6", removedCut)
    }

    @Test
    fun presets_generateExpectedExpressions() {
        assertEquals("1-3, 4-6", SplitPlanHelper.splitInHalfExpression(6))
        assertEquals("1-2, 3-5", SplitPlanHelper.splitInHalfExpression(5))
        assertEquals("1, 2, 3, 4", SplitPlanHelper.splitEveryPageExpression(4))
        assertEquals("1-2, 3-4, 5", SplitPlanHelper.splitEveryNPagesExpression(5, 2))
    }
}
