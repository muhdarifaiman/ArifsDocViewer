package com.arifsdocviewer.app.engine.pdf

object PageRangeParser {

    /**
     * Parses a 1-indexed range expression like "1-3, 5, 7-9" into sorted unique 0-indexed page numbers
     * bounded by [0, totalPages - 1].
     */
    fun parseToZeroBasedPages(expression: String, totalPages: Int): List<Int> {
        if (totalPages <= 0 || expression.isBlank()) return emptyList()
        val result = LinkedHashSet<Int>()
        for (token in expression.split(',', ';')) {
            val trimmed = token.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.contains('-')) {
                val parts = trimmed.split('-', limit = 2)
                val start = parts[0].trim().toIntOrNull() ?: continue
                val end = parts[1].trim().toIntOrNull() ?: continue
                val rawLow = minOf(start, end)
                val rawHigh = maxOf(start, end)
                if (rawHigh < 1 || rawLow > totalPages) continue
                val low = rawLow.coerceIn(1, totalPages)
                val high = rawHigh.coerceIn(1, totalPages)
                for (p in low..high) {
                    result.add(p - 1)
                }
            } else {
                val single = trimmed.toIntOrNull() ?: continue
                if (single in 1..totalPages) {
                    result.add(single - 1)
                }
            }
        }
        return result.toList()
    }

    /**
     * Parses a 1-indexed range expression into a list of 0-indexed IntRanges for Split PDF.
     */
    fun parseToZeroBasedRanges(expression: String, totalPages: Int): List<IntRange> {
        if (totalPages <= 0 || expression.isBlank()) return emptyList()
        val ranges = ArrayList<IntRange>()
        for (token in expression.split(',', ';')) {
            val trimmed = token.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.contains('-')) {
                val parts = trimmed.split('-', limit = 2)
                val start = parts[0].trim().toIntOrNull() ?: continue
                val end = parts[1].trim().toIntOrNull() ?: continue
                val rawLow = minOf(start, end)
                val rawHigh = maxOf(start, end)
                if (rawHigh < 1 || rawLow > totalPages) continue
                val low = rawLow.coerceIn(1, totalPages) - 1
                val high = rawHigh.coerceIn(1, totalPages) - 1
                ranges.add(low..high)
            } else {
                val single = trimmed.toIntOrNull() ?: continue
                if (single in 1..totalPages) {
                    val idx = single - 1
                    ranges.add(idx..idx)
                }
            }
        }
        return ranges
    }
}
