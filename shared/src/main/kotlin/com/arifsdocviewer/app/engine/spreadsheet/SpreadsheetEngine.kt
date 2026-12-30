package com.arifsdocviewer.app.engine.spreadsheet

import com.arifsdocviewer.app.engine.ooxml.ZipXmlUtils
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import kotlin.math.abs

data class CellData(
    val rawValue: String = "",
    val formula: String? = null,
) {
    val editableInput: String
        get() = if (!formula.isNullOrBlank()) "=$formula" else rawValue
}

data class SheetData(
    val name: String,
    val sheetPath: String,
    val rows: List<List<CellData>>,
) {
    val rowCount: Int get() = rows.size
    val colCount: Int get() = rows.maxOfOrNull { it.size } ?: 0

    fun cellAt(row: Int, col: Int): CellData =
        rows.getOrNull(row)?.getOrNull(col) ?: CellData()
}

data class SpreadsheetWorkbook(
    val sheets: List<SheetData>,
    val isCsv: Boolean = false,
)

object SpreadsheetEngine {
    private const val SS_NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"

    fun columnIndexToName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    fun cellRefToIndices(ref: String): Pair<Int, Int>? {
        val clean = ref.replace("$", "").uppercase()
        var i = 0
        while (i < clean.length && clean[i].isLetter()) i++
        if (i == 0 || i == clean.length) return null
        val colPart = clean.substring(0, i)
        val rowPart = clean.substring(i).toIntOrNull() ?: return null
        var col = 0
        for (ch in colPart) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return (rowPart - 1) to (col - 1)
    }

    fun parseCsv(bytes: ByteArray, sheetName: String = "Sheet1"): SpreadsheetWorkbook {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        val rows = ArrayList<List<CellData>>()
        val currentRow = ArrayList<CellData>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(parseCellInput(field.toString()))
                    field.setLength(0)
                }
                ch == '\r' -> {
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(parseCellInput(field.toString()))
                    field.setLength(0)
                    rows.add(currentRow.toList())
                    currentRow.clear()
                }
                ch == '\n' -> {
                    currentRow.add(parseCellInput(field.toString()))
                    field.setLength(0)
                    rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(parseCellInput(field.toString()))
            rows.add(currentRow.toList())
        }
        val normalized = normalizeRows(rows)
        return SpreadsheetWorkbook(
            sheets = listOf(SheetData(name = sheetName, sheetPath = "csv", rows = normalized)),
            isCsv = true,
        )
    }

    fun saveCsv(workbook: SpreadsheetWorkbook): ByteArray {
        val sheet = workbook.sheets.firstOrNull() ?: return ByteArray(0)
        val sb = StringBuilder()
        sheet.rows.forEachIndexed { rowIdx, row ->
            if (rowIdx > 0) sb.append('\n')
            row.forEachIndexed { colIdx, cell ->
                if (colIdx > 0) sb.append(',')
                val value = cell.editableInput
                if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
                    sb.append('"').append(value.replace("\"", "\"\"")).append('"')
                } else {
                    sb.append(value)
                }
            }
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun parseXlsx(bytes: ByteArray): SpreadsheetWorkbook = parseXlsx(ByteArrayInputStream(bytes))

    fun parseXlsx(inputStream: InputStream): SpreadsheetWorkbook {
        val entries = ZipXmlUtils.readZipEntries(inputStream)
        val sharedStrings = parseSharedStrings(entries["xl/sharedStrings.xml"])
        val workbookBytes = entries["xl/workbook.xml"]
            ?: throw IllegalArgumentException("Invalid XLSX: missing xl/workbook.xml")
        val relsMap = parseRels(entries["xl/_rels/workbook.xml.rels"])

        val wbDoc = ZipXmlUtils.parseXml(workbookBytes)
        val sheetElements = ZipXmlUtils.descendantsByLocalName(wbDoc.documentElement, "sheet")
        val sheets = ArrayList<SheetData>()

        for ((idx, sheetEl) in sheetElements.withIndex()) {
            val name = ZipXmlUtils.attrByLocalName(sheetEl, "name") ?: "Sheet${idx + 1}"
            val rId = ZipXmlUtils.attrByLocalName(sheetEl, "id")
            val target = rId?.let { relsMap[it] } ?: "worksheets/sheet${idx + 1}.xml"
            val path = ZipXmlUtils.resolveOoxmlPath("xl/", target)
            val sheetBytes = entries[path] ?: continue
            val parsedRows = parseWorksheet(sheetBytes, sharedStrings)
            sheets.add(SheetData(name = name, sheetPath = path, rows = parsedRows))
        }

        return SpreadsheetWorkbook(sheets = sheets, isCsv = false)
    }

    /**
     * Non-destructively updates modified worksheet XMLs inside the original XLSX archive.
     */
    fun saveXlsx(originalBytes: ByteArray, edited: SpreadsheetWorkbook): ByteArray {
        val entries = ZipXmlUtils.readZipEntries(ByteArrayInputStream(originalBytes))
        val updated = HashMap<String, ByteArray>()

        for (sheet in edited.sheets) {
            val originalSheetBytes = entries[sheet.sheetPath] ?: continue
            val doc = ZipXmlUtils.parseXml(originalSheetBytes)
            val sheetDataEl = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "sheetData").firstOrNull()
                ?: continue

            while (sheetDataEl.firstChild != null) {
                sheetDataEl.removeChild(sheetDataEl.firstChild)
            }

            sheet.rows.forEachIndexed { rIdx, rowCells ->
                if (rowCells is EmptyRowList) return@forEachIndexed
                val rowEl = doc.createElementNS(SS_NS, "row")
                rowEl.setAttribute("r", (rIdx + 1).toString())
                if (rowCells is SparseRowList) {
                    for ((cIdx, cell) in rowCells.entriesSorted()) {
                        if (cell.rawValue.isNotEmpty() || !cell.formula.isNullOrBlank()) {
                            rowEl.appendChild(buildCellElement(doc, rIdx, cIdx, cell, sheet))
                        }
                    }
                } else {
                    rowCells.forEachIndexed { cIdx, cell ->
                        if (cell.rawValue.isNotEmpty() || !cell.formula.isNullOrBlank()) {
                            rowEl.appendChild(buildCellElement(doc, rIdx, cIdx, cell, sheet))
                        }
                    }
                }
                if (rowEl.hasChildNodes()) {
                    sheetDataEl.appendChild(rowEl)
                }
            }
            updated[sheet.sheetPath] = ZipXmlUtils.serializeXml(doc)
        }

        return ZipXmlUtils.writeZipWithUpdates(
            originalZipBytes = originalBytes,
            updatedEntries = updated,
        )
    }

    fun parseCellInput(input: String): CellData {
        val trimmed = input.trim()
        return if (trimmed.startsWith("=") && trimmed.length > 1) {
            CellData(rawValue = "", formula = trimmed.substring(1))
        } else {
            CellData(rawValue = input, formula = null)
        }
    }

    private fun buildCellElement(
        doc: Document,
        rowIdx: Int,
        colIdx: Int,
        cell: CellData,
        sheet: SheetData,
    ): Element {
        val ref = "${columnIndexToName(colIdx)}${rowIdx + 1}"
        val c = doc.createElementNS(SS_NS, "c")
        c.setAttribute("r", ref)

        if (!cell.formula.isNullOrBlank()) {
            val f = doc.createElementNS(SS_NS, "f")
            f.textContent = cell.formula
            c.appendChild(f)
            val evaluated = FormulaEvaluator.evaluate(cell.formula, sheet)
            if (evaluated.toDoubleOrNull() != null) {
                val v = doc.createElementNS(SS_NS, "v")
                v.textContent = evaluated
                c.appendChild(v)
            }
        } else if (cell.rawValue.toDoubleOrNull() != null) {
            val v = doc.createElementNS(SS_NS, "v")
            v.textContent = cell.rawValue
            c.appendChild(v)
        } else {
            c.setAttribute("t", "inlineStr")
            val isEl = doc.createElementNS(SS_NS, "is")
            val t = doc.createElementNS(SS_NS, "t")
            t.setAttribute("xml:space", "preserve")
            t.textContent = cell.rawValue
            isEl.appendChild(t)
            c.appendChild(isEl)
        }
        return c
    }

    private fun parseSharedStrings(bytes: ByteArray?): List<String> {
        if (bytes == null) return emptyList()
        val doc = ZipXmlUtils.parseXml(bytes)
        return ZipXmlUtils.descendantsByLocalName(doc.documentElement, "si").map { si ->
            ZipXmlUtils.descendantsByLocalName(si, "t").joinToString("") { it.textContent.orEmpty() }
        }
    }

    private fun parseRels(bytes: ByteArray?): Map<String, String> {
        if (bytes == null) return emptyMap()
        val doc = ZipXmlUtils.parseXml(bytes)
        val map = HashMap<String, String>()
        for (rel in ZipXmlUtils.descendantsByLocalName(doc.documentElement, "Relationship")) {
            val id = ZipXmlUtils.attrByLocalName(rel, "Id")
            val target = ZipXmlUtils.attrByLocalName(rel, "Target")
            if (id != null && target != null) map[id] = target
        }
        return map
    }

    private fun parseWorksheet(bytes: ByteArray, sharedStrings: List<String>): List<List<CellData>> {
        val doc = ZipXmlUtils.parseXml(bytes)
        val sheetData = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "sheetData").firstOrNull()
            ?: return emptyList()

        val grid = HashMap<Pair<Int, Int>, CellData>()
        var maxRow = -1
        var maxCol = -1

        for (rowEl in ZipXmlUtils.childElements(sheetData, "row")) {
            val fallbackRowIdx = (ZipXmlUtils.attrByLocalName(rowEl, "r")?.toIntOrNull() ?: (maxRow + 2)) - 1
            var fallbackCol = 0
            for (cEl in ZipXmlUtils.childElements(rowEl, "c")) {
                val ref = ZipXmlUtils.attrByLocalName(cEl, "r")
                val (rIdx, cIdx) = ref?.let { cellRefToIndices(it) } ?: (fallbackRowIdx to fallbackCol)
                fallbackCol = cIdx + 1

                val type = ZipXmlUtils.attrByLocalName(cEl, "t")
                val fEl = ZipXmlUtils.firstChildElement(cEl, "f")
                val vEl = ZipXmlUtils.firstChildElement(cEl, "v")
                val isEl = ZipXmlUtils.firstChildElement(cEl, "is")

                val rawVal = when (type) {
                    "s" -> {
                        val idx = vEl?.textContent?.trim()?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> {
                        isEl?.let { ZipXmlUtils.descendantsByLocalName(it, "t").joinToString("") { t -> t.textContent.orEmpty() } }
                            .orEmpty()
                    }
                    "b" -> if (vEl?.textContent?.trim() == "1") "TRUE" else "FALSE"
                    else -> vEl?.textContent.orEmpty()
                }
                val formula = fEl?.textContent?.takeIf { it.isNotBlank() }
                grid[rIdx to cIdx] = CellData(rawValue = rawVal, formula = formula)
                if (rIdx > maxRow) maxRow = rIdx
                if (cIdx > maxCol) maxCol = cIdx
            }
        }

        if (maxRow < 0 || maxCol < 0) return emptyList()
        val colCount = maxCol + 1
        val byRow = HashMap<Int, MutableMap<Int, CellData>>()
        for ((coords, cell) in grid) {
            byRow.getOrPut(coords.first) { HashMap() }[coords.second] = cell
        }
        val emptyRow = EmptyRowList(colCount)
        return List(maxRow + 1) { r ->
            val rowMap = byRow[r]
            if (rowMap == null) emptyRow else SparseRowList(rowMap, colCount)
        }
    }

    private fun normalizeRows(rows: List<List<CellData>>): List<List<CellData>> {
        val maxCols = rows.maxOfOrNull { it.size } ?: 0
        return rows.map { row ->
            if (row.size < maxCols) row + List(maxCols - row.size) { CellData() } else row
        }
    }
}

private val EMPTY_CELL = CellData()

private class EmptyRowList(override val size: Int) : AbstractList<CellData>() {
    override fun get(index: Int): CellData {
        if (index !in 0 until size) throw IndexOutOfBoundsException("Index $index out of bounds for length $size")
        return EMPTY_CELL
    }
}

private class SparseRowList(
    private val cellsByCol: Map<Int, CellData>,
    override val size: Int,
) : AbstractList<CellData>() {
    override fun get(index: Int): CellData {
        if (index !in 0 until size) throw IndexOutOfBoundsException("Index $index out of bounds for length $size")
        return cellsByCol[index] ?: EMPTY_CELL
    }

    fun entriesSorted(): List<Map.Entry<Int, CellData>> =
        cellsByCol.entries.sortedBy { it.key }
}

/**
 * Lightweight on-device spreadsheet formula evaluator.
 * Supports SUM, AVERAGE, MIN, MAX, COUNT, IF, cell references (A1), ranges (A1:B5),
 * and arithmetic expressions (+, -, *, /, parentheses).
 */
object FormulaEvaluator {

    private class FormulaErrorException(val code: String) : RuntimeException(code)

    fun displayValue(cell: CellData, sheet: SheetData, depth: Int = 0): String {
        val formula = cell.formula?.takeIf { it.isNotBlank() } ?: return cell.rawValue
        if (depth > 16) return "#REF!"
        return evaluate(formula, sheet, depth + 1)
    }

    fun evaluate(formula: String, sheet: SheetData, depth: Int = 0): String {
        val expr = formula.trim().removePrefix("=")
        if (expr.isEmpty()) return ""
        val trimmedExpr = expr.trim()
        val directCoords = SpreadsheetEngine.cellRefToIndices(trimmedExpr)
        if (directCoords != null) {
            val disp = displayValue(sheet.cellAt(directCoords.first, directCoords.second), sheet, depth + 1)
            if (disp == "#REF!" || disp == "#ERR") return disp
            val num = disp.toDoubleOrNull()
            return if (num != null) formatNumber(num) else disp
        }
        return try {
            val resolved = resolveFunctionsAndRefs(expr, sheet, depth)
            val result = evalArithmetic(resolved)
            formatNumber(result)
        } catch (e: FormulaErrorException) {
            e.code
        } catch (_: Exception) {
            // Fallback for string-returning IF(...) or non-numeric formulas
            try {
                evalStringFormula(expr, sheet, depth) ?: "#ERR"
            } catch (e: FormulaErrorException) {
                e.code
            }
        }
    }

    private fun evalStringFormula(expr: String, sheet: SheetData, depth: Int): String? {
        val upper = expr.uppercase()
        if (!upper.startsWith("IF(") || !expr.endsWith(")")) return null
        val inner = expr.substring(3, expr.length - 1)
        val args = splitTopLevelArgs(inner)
        if (args.size < 2) return null
        val cond = evaluateCondition(args[0], sheet, depth)
        val chosen = if (cond) args[1] else args.getOrNull(2).orEmpty()
        val trimmed = chosen.trim()
        return if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) {
            trimmed.substring(1, trimmed.length - 1)
        } else {
            evaluate(trimmed, sheet, depth + 1)
        }
    }

    private fun evaluateCondition(cond: String, sheet: SheetData, depth: Int): Boolean {
        val ops = listOf(">=", "<=", "<>", "!=", "=", ">", "<")
        for (op in ops) {
            val idx = indexOfOutsideQuotes(cond, op)
            if (idx > 0) {
                val leftStr = cond.substring(0, idx).trim()
                val rightStr = cond.substring(idx + op.length).trim()
                val left = runCatching { evalArithmetic(resolveFunctionsAndRefs(leftStr, sheet, depth)) }.getOrNull()
                val right = runCatching { evalArithmetic(resolveFunctionsAndRefs(rightStr, sheet, depth)) }.getOrNull()
                if (left != null && right != null) {
                    return when (op) {
                        ">=" -> left >= right
                        "<=" -> left <= right
                        "<>", "!=" -> abs(left - right) > 1e-9
                        "=" -> abs(left - right) <= 1e-9
                        ">" -> left > right
                        "<" -> left < right
                        else -> false
                    }
                }
                val leftText = resolveConditionString(leftStr, sheet, depth)
                val rightText = resolveConditionString(rightStr, sheet, depth)
                return when (op) {
                    "=" -> leftText.equals(rightText, ignoreCase = true)
                    "<>", "!=" -> !leftText.equals(rightText, ignoreCase = true)
                    ">=" -> leftText >= rightText
                    "<=" -> leftText <= rightText
                    ">" -> leftText > rightText
                    "<" -> leftText < rightText
                    else -> false
                }
            }
        }
        return false
    }

    private fun indexOfOutsideQuotes(input: String, op: String): Int {
        var inQuotes = false
        var i = 0
        while (i <= input.length - op.length) {
            val ch = input[i]
            if (ch == '"') {
                inQuotes = !inQuotes
            } else if (!inQuotes && input.startsWith(op, i)) {
                return i
            }
            i++
        }
        return -1
    }

    private fun resolveConditionString(token: String, sheet: SheetData, depth: Int): String {
        val trimmed = token.trim()
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2) {
            return trimmed.substring(1, trimmed.length - 1)
        }
        val coords = SpreadsheetEngine.cellRefToIndices(trimmed)
        if (coords != null) {
            return displayValue(sheet.cellAt(coords.first, coords.second), sheet, depth + 1)
        }
        return trimmed
    }

    private fun resolveFunctionsAndRefs(expr: String, sheet: SheetData, depth: Int): String {
        var current = expr
        val fnNames = listOf("AVERAGE", "COUNT", "SUM", "AVG", "MIN", "MAX", "IF")
        var guard = 0
        while (guard++ < 32) {
            val call = findFirstFunctionCall(current, fnNames) ?: break
            val (startIdx, endIdx, fn, argsRaw) = call
            val replacement = if (fn == "IF") {
                val args = splitTopLevelArgs(argsRaw)
                if (args.size >= 2) {
                    val cond = evaluateCondition(args[0], sheet, depth)
                    val branch = if (cond) args[1] else args.getOrNull(2) ?: "0"
                    resolveFunctionsAndRefs(branch.trim(), sheet, depth)
                } else {
                    "0"
                }
            } else {
                val values = collectNumericValues(argsRaw, sheet, depth)
                val agg = when (fn) {
                    "SUM" -> values.sum()
                    "AVERAGE", "AVG" -> if (values.isEmpty()) 0.0 else values.average()
                    "MIN" -> values.minOrNull() ?: 0.0
                    "MAX" -> values.maxOrNull() ?: 0.0
                    "COUNT" -> values.size.toDouble()
                    else -> 0.0
                }
                agg.toString()
            }
            current = current.substring(0, startIdx) + replacement + current.substring(endIdx)
        }

        val cellRefRegex = Regex("""(?<![0-9.])\$?[A-Za-z]{1,3}\$?[0-9]{1,6}(?![0-9.])""")
        current = cellRefRegex.replace(current) { match ->
            val coords = SpreadsheetEngine.cellRefToIndices(match.value)
            if (coords != null) {
                val cell = sheet.cellAt(coords.first, coords.second)
                val disp = displayValue(cell, sheet, depth + 1)
                if (disp == "#REF!") throw FormulaErrorException("#REF!")
                val v = disp.toDoubleOrNull() ?: 0.0
                v.toString()
            } else {
                "0"
            }
        }
        return current
    }

    private data class FunctionCallMatch(
        val startIdx: Int,
        val endIdx: Int,
        val fnName: String,
        val argsRaw: String,
    )

    private fun findFirstFunctionCall(expr: String, fnNames: List<String>): FunctionCallMatch? {
        var inQuotes = false
        var i = 0
        while (i < expr.length) {
            val ch = expr[i]
            if (ch == '"') {
                inQuotes = !inQuotes
                i++
                continue
            }
            if (!inQuotes) {
                val prevOk = i == 0 || (!expr[i - 1].isLetterOrDigit() && expr[i - 1] != '_')
                if (prevOk) {
                    for (fn in fnNames) {
                        val openParenIdx = i + fn.length
                        if (openParenIdx < expr.length &&
                            expr.regionMatches(i, fn, 0, fn.length, ignoreCase = true) &&
                            expr[openParenIdx] == '('
                        ) {
                            var parenDepth = 1
                            var j = openParenIdx + 1
                            var innerQuotes = false
                            while (j < expr.length && parenDepth > 0) {
                                val c = expr[j]
                                if (c == '"') {
                                    innerQuotes = !innerQuotes
                                } else if (!innerQuotes) {
                                    if (c == '(') parenDepth++
                                    else if (c == ')') parenDepth--
                                }
                                j++
                            }
                            if (parenDepth == 0) {
                                return FunctionCallMatch(
                                    startIdx = i,
                                    endIdx = j,
                                    fnName = fn,
                                    argsRaw = expr.substring(openParenIdx + 1, j - 1),
                                )
                            }
                        }
                    }
                }
            }
            i++
        }
        return null
    }

    private fun collectNumericValues(argsRaw: String, sheet: SheetData, depth: Int): List<Double> {
        val result = ArrayList<Double>()
        for (part in splitTopLevelArgs(argsRaw)) {
            val token = part.trim()
            if (token.isEmpty()) continue
            if (token.contains(':')) {
                val endpoints = token.split(':')
                val start = SpreadsheetEngine.cellRefToIndices(endpoints[0].trim())
                val end = SpreadsheetEngine.cellRefToIndices(endpoints[1].trim())
                if (start != null && end != null) {
                    val rStart = minOf(start.first, end.first)
                    val rEnd = maxOf(start.first, end.first)
                    val cStart = minOf(start.second, end.second)
                    val cEnd = maxOf(start.second, end.second)
                    for (r in rStart..rEnd) {
                        for (c in cStart..cEnd) {
                            val disp = displayValue(sheet.cellAt(r, c), sheet, depth + 1)
                            if (disp == "#REF!") throw FormulaErrorException("#REF!")
                            disp.toDoubleOrNull()?.let { result.add(it) }
                        }
                    }
                }
            } else {
                val coords = SpreadsheetEngine.cellRefToIndices(token)
                if (coords != null) {
                    val disp = displayValue(sheet.cellAt(coords.first, coords.second), sheet, depth + 1)
                    if (disp == "#REF!") throw FormulaErrorException("#REF!")
                    disp.toDoubleOrNull()?.let { result.add(it) }
                } else {
                    val direct = token.toDoubleOrNull()
                    if (direct != null) {
                        result.add(direct)
                    } else {
                        runCatching { evalArithmetic(resolveFunctionsAndRefs(token, sheet, depth)) }
                            .getOrNull()
                            ?.let { result.add(it) }
                    }
                }
            }
        }
        return result
    }

    private fun splitTopLevelArgs(input: String): List<String> {
        val parts = ArrayList<String>()
        val sb = StringBuilder()
        var depth = 0
        var inQuotes = false
        for (ch in input) {
            when {
                ch == '"' -> {
                    inQuotes = !inQuotes
                    sb.append(ch)
                }
                !inQuotes && ch == '(' -> {
                    depth++
                    sb.append(ch)
                }
                !inQuotes && ch == ')' -> {
                    depth--
                    sb.append(ch)
                }
                !inQuotes && ch == ',' && depth == 0 -> {
                    parts.add(sb.toString())
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) parts.add(sb.toString())
        return parts
    }

    private fun evalArithmetic(expr: String): Double {
        return object {
            var pos = -1
            var ch = 0

            fun nextChar() {
                ch = if (++pos < expr.length) expr[pos].code else -1
            }

            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) {
                    nextChar()
                    return true
                }
                return false
            }

            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                if (pos < expr.length) throw IllegalArgumentException("Unexpected char: ${ch.toChar()}")
                return x
            }

            fun parseExpression(): Double {
                var x = parseTerm()
                while (true) {
                    x = when {
                        eat('+'.code) -> x + parseTerm()
                        eat('-'.code) -> x - parseTerm()
                        else -> return x
                    }
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    x = when {
                        eat('*'.code) -> x * parseFactor()
                        eat('/'.code) -> {
                            val denom = parseFactor()
                            if (abs(denom) < 1e-12) throw ArithmeticException("Division by zero")
                            x / denom
                        }
                        else -> return x
                    }
                }
            }

            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                val startPos = pos
                val x: Double
                if (eat('('.code)) {
                    x = parseExpression()
                    if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                        nextChar()
                    }
                    if (ch == 'E'.code || ch == 'e'.code) {
                        nextChar()
                        if (ch == '+'.code || ch == '-'.code) {
                            nextChar()
                        }
                        while (ch in '0'.code..'9'.code) {
                            nextChar()
                        }
                    }
                    x = expr.substring(startPos, pos).toDouble()
                } else {
                    throw IllegalArgumentException("Unexpected: ${ch.toChar()}")
                }
                return x
            }
        }.parse()
    }

    private fun formatNumber(value: Double): String {
        return if (value.isNaN() || value.isInfinite()) {
            "#ERR"
        } else if (abs(value - value.toLong()) < 1e-9) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    }
}
