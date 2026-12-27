package com.arifsdocviewer.app.engine.pdf

data class SplitPartSummary(
    val partIndex: Int,
    val range: IntRange,
    val label: String,
    val pageCount: Int,
)

/**
 * Pure-Kotlin helper that powers the visual Split PDF preview, color-coded page badges,
 * quick presets, and tap-to-toggle split boundaries.
 */
object SplitPlanHelper {

    fun buildSplitParts(expression: String, totalPages: Int): List<SplitPartSummary> {
        val ranges = PageRangeParser.parseToZeroBasedRanges(expression, totalPages)
        return ranges.mapIndexed { idx, range ->
            val startOne = range.first + 1
            val endOne = range.last + 1
            val label = if (startOne == endOne) "p.$startOne" else "p.$startOne–$endOne"
            SplitPartSummary(
                partIndex = idx,
                range = range,
                label = label,
                pageCount = (range.last - range.first + 1).coerceAtLeast(0),
            )
        }
    }

    /**
     * Maps each 0-based page index to the first split part index that includes it.
     */
    fun pageToPartMap(parts: List<SplitPartSummary>): Map<Int, Int> {
        val map = LinkedHashMap<Int, Int>()
        for (part in parts) {
            for (p in part.range) {
                if (p !in map) {
                    map[p] = part.partIndex
                }
            }
        }
        return map
    }

    /**
     * Returns the set of 0-based page indices immediately followed by a split boundary
     * (excluding the very last page of the document).
     */
    fun cutAfterPages(parts: List<SplitPartSummary>, totalPages: Int): Set<Int> {
        if (totalPages <= 1 || parts.isEmpty()) return emptySet()
        val cuts = LinkedHashSet<Int>()
        for (i in 0 until parts.lastIndex) {
            val boundary = parts[i].range.last
            if (boundary in 0 until (totalPages - 1)) {
                cuts.add(boundary)
            }
        }
        return cuts
    }

    /**
     * Toggles a split cut immediately after [cutAfterZeroBasedPage] and returns a clean
     * 1-indexed range expression covering all pages [1..totalPages].
     */
    fun toggleCutAfterPage(
        currentExpression: String,
        cutAfterZeroBasedPage: Int,
        totalPages: Int,
    ): String {
        if (totalPages <= 1) return "1-1"
        if (cutAfterZeroBasedPage !in 0 until (totalPages - 1)) return currentExpression

        val existingParts = buildSplitParts(currentExpression, totalPages)
        val cuts = cutAfterPages(existingParts, totalPages).toMutableSet()
        if (cutAfterZeroBasedPage in cuts) {
            cuts.remove(cutAfterZeroBasedPage)
        } else {
            cuts.add(cutAfterZeroBasedPage)
        }
        return expressionFromCuts(cuts, totalPages)
    }

    fun expressionFromCuts(cuts: Set<Int>, totalPages: Int): String {
        if (totalPages <= 0) return ""
        if (totalPages == 1) return "1-1"
        val sortedCuts = cuts.filter { it in 0 until (totalPages - 1) }.sorted()
        val segments = ArrayList<String>()
        var startZero = 0
        for (cut in sortedCuts) {
            segments.add(formatRange(startZero + 1, cut + 1))
            startZero = cut + 1
        }
        if (startZero < totalPages) {
            segments.add(formatRange(startZero + 1, totalPages))
        }
        return segments.joinToString(", ")
    }

    fun splitInHalfExpression(totalPages: Int): String {
        if (totalPages <= 1) return "1-1"
        val mid = totalPages / 2
        return "${formatRange(1, mid)}, ${formatRange(mid + 1, totalPages)}"
    }

    fun splitEveryPageExpression(totalPages: Int): String {
        if (totalPages <= 0) return ""
        return (1..totalPages).joinToString(", ")
    }

    fun splitEveryNPagesExpression(totalPages: Int, chunkSize: Int): String {
        if (totalPages <= 0) return ""
        val step = chunkSize.coerceAtLeast(1)
        val parts = ArrayList<String>()
        var start = 1
        while (start <= totalPages) {
            val end = (start + step - 1).coerceAtMost(totalPages)
            parts.add(formatRange(start, end))
            start = end + 1
        }
        return parts.joinToString(", ")
    }

    private fun formatRange(startOne: Int, endOne: Int): String =
        if (startOne == endOne) "$startOne" else "$startOne-$endOne"
}
