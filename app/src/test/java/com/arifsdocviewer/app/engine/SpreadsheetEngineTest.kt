package com.arifsdocviewer.app.engine

import com.arifsdocviewer.app.engine.spreadsheet.CellData
import com.arifsdocviewer.app.engine.spreadsheet.FormulaEvaluator
import com.arifsdocviewer.app.engine.spreadsheet.SheetData
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetEngine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SpreadsheetEngineTest {

    @Test
    fun csvParseEditAndSave_handlesQuotesAndFormulas() {
        val csv = "Item,Price,Qty,Total\n\"Widget, A\",10,3,=B2*C2\nGadget,25,2,=B3*C3"
        val wb = SpreadsheetEngine.parseCsv(csv.toByteArray(Charsets.UTF_8))
        val sheet = wb.sheets.first()

        assertEquals("Widget, A", sheet.cellAt(1, 0).rawValue)
        assertEquals("30", FormulaEvaluator.displayValue(sheet.cellAt(1, 3), sheet))
        assertEquals("50", FormulaEvaluator.displayValue(sheet.cellAt(2, 3), sheet))

        val savedCsv = SpreadsheetEngine.saveCsv(wb).toString(Charsets.UTF_8)
        val reparsed = SpreadsheetEngine.parseCsv(savedCsv.toByteArray(Charsets.UTF_8))
        assertEquals("Widget, A", reparsed.sheets.first().cellAt(1, 0).rawValue)
        assertEquals("B2*C2", reparsed.sheets.first().cellAt(1, 3).formula)
    }

    @Test
    fun formulaEvaluator_supportsAggregatesAndConditionals() {
        val sheet = SheetData(
            name = "Data",
            sheetPath = "xl/worksheets/sheet1.xml",
            rows = listOf(
                listOf(CellData("10"), CellData("20")),
                listOf(CellData("30"), CellData("40")),
                listOf(CellData("", "SUM(A1:B2)"), CellData("", "AVERAGE(A1:B2)")),
                listOf(CellData("", "MIN(A1:B2)"), CellData("", "MAX(A1:B2)")),
                listOf(CellData("", "COUNT(A1:B2)"), CellData("", "IF(A3>50, \"High\", \"Low\")")),
            ),
        )

        assertEquals("100", FormulaEvaluator.displayValue(sheet.cellAt(2, 0), sheet))
        assertEquals("25", FormulaEvaluator.displayValue(sheet.cellAt(2, 1), sheet))
        assertEquals("10", FormulaEvaluator.displayValue(sheet.cellAt(3, 0), sheet))
        assertEquals("40", FormulaEvaluator.displayValue(sheet.cellAt(3, 1), sheet))
        assertEquals("4", FormulaEvaluator.displayValue(sheet.cellAt(4, 0), sheet))
        assertEquals("High", FormulaEvaluator.displayValue(sheet.cellAt(4, 1), sheet))
    }

    @Test
    fun xlsxParseAndSave_roundTripsEdits() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("xl/workbook.xml"))
            zos.write(
                """
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="Budget" sheetId="1" r:id="rId1"/></sheets>
                </workbook>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zos.write(
                """
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Target="worksheets/sheet1.xml"/>
                </Relationships>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
            zos.write(
                """
                <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <si><t>Rent</t></si>
                </sst>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zos.write(
                """
                <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <sheetData>
                    <row r="1">
                      <c r="A1" t="s"><v>0</v></c>
                      <c r="B1"><v>1500</v></c>
                    </row>
                  </sheetData>
                </worksheet>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()
        }

        val origBytes = out.toByteArray()
        val wb = SpreadsheetEngine.parseXlsx(origBytes)
        assertEquals("Budget", wb.sheets[0].name)
        assertEquals("Rent", wb.sheets[0].cellAt(0, 0).rawValue)
        assertEquals("1500", wb.sheets[0].cellAt(0, 1).rawValue)

        val edited = wb.copy(
            sheets = listOf(
                wb.sheets[0].copy(
                    rows = listOf(listOf(CellData("Mortgage"), CellData("1800"))),
                ),
            ),
        )
        val saved = SpreadsheetEngine.saveXlsx(origBytes, edited)
        val reparsed = SpreadsheetEngine.parseXlsx(saved)
        assertEquals("Mortgage", reparsed.sheets[0].cellAt(0, 0).rawValue)
        assertEquals("1800", reparsed.sheets[0].cellAt(0, 1).rawValue)
    }
}
