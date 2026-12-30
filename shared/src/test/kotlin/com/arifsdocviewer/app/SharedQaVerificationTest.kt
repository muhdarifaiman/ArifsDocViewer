package com.arifsdocviewer.app

import com.arifsdocviewer.app.data.AppChangelog
import com.arifsdocviewer.app.data.DocumentSorter
import com.arifsdocviewer.app.data.DocumentType
import com.arifsdocviewer.app.data.FileSortField
import com.arifsdocviewer.app.data.RecentDocument
import com.arifsdocviewer.app.engine.docx.DocxBlock
import com.arifsdocviewer.app.engine.docx.DocxDocument
import com.arifsdocviewer.app.engine.docx.DocxEngine
import com.arifsdocviewer.app.engine.pdf.AnnotationHitTest
import com.arifsdocviewer.app.engine.pdf.PageOperation
import com.arifsdocviewer.app.engine.pdf.PageRangeParser
import com.arifsdocviewer.app.engine.pdf.PdfAnnotation
import com.arifsdocviewer.app.engine.pdf.PdfAnnotationUtils
import com.arifsdocviewer.app.engine.pdf.PdfShapeType
import com.arifsdocviewer.app.engine.pdf.SplitPlanHelper
import com.arifsdocviewer.app.engine.pptx.PptxEngine
import com.arifsdocviewer.app.engine.spreadsheet.CellData
import com.arifsdocviewer.app.engine.spreadsheet.FormulaEvaluator
import com.arifsdocviewer.app.engine.spreadsheet.SheetData
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetEngine
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetWorkbook
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SharedQaVerificationTest {

    // -------------------------------------------------------------------------
    // Fixture builders (DOCX, XLSX, CSV, PPTX, PDF)
    // -------------------------------------------------------------------------

    private fun buildZip(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun buildMinimalPdf(pageCount: Int): ByteArray {
        if (pageCount <= 0) return ByteArray(0)
        val sb = StringBuilder()
        val offsets = ArrayList<Int>()
        sb.append("%PDF-1.4\n")

        // 1: Catalog, 2: Pages, 3..(2+pageCount): Page objects
        offsets.add(sb.length)
        sb.append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        val kidsRefs = (3..(2 + pageCount)).joinToString(" ") { "$it 0 R" }
        offsets.add(sb.length)
        sb.append("2 0 obj\n<< /Type /Pages /Kids [$kidsRefs] /Count $pageCount >>\nendobj\n")

        for (i in 0 until pageCount) {
            val objNum = 3 + i
            offsets.add(sb.length)
            sb.append("$objNum 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>\nendobj\n")
        }

        val xrefOffset = sb.length
        val totalObjs = offsets.size + 1
        sb.append("xref\n0 $totalObjs\n")
        sb.append("0000000000 65535 f \n")
        for (off in offsets) {
            sb.append(String.format("%010d 00000 n \n", off))
        }
        sb.append("trailer\n<< /Size $totalObjs /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        return sb.toString().toByteArray(Charsets.US_ASCII)
    }

    private fun buildDocxFixture(
        bodyXml: String,
        media: Map<String, ByteArray> = emptyMap(),
        relsXml: String? = null,
    ): ByteArray {
        val entries = LinkedHashMap<String, ByteArray>()
        entries["word/document.xml"] = (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" " +
                "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\">\n" +
                "  <w:body>\n$bodyXml\n  </w:body>\n</w:document>"
            ).toByteArray(Charsets.UTF_8)
        if (relsXml != null) {
            entries["word/_rels/document.xml.rels"] = relsXml.trimStart().toByteArray(Charsets.UTF_8)
        }
        entries.putAll(media)
        return buildZip(entries)
    }

    private fun buildXlsxFixture(
        sheets: List<Triple<String, String, String>>,
        sharedStrings: List<String> = emptyList(),
    ): ByteArray {
        val entries = LinkedHashMap<String, ByteArray>()
        val sheetDecl = sheets.mapIndexed { idx, (name, _, _) ->
            """<sheet name="$name" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("\n")
        val relDecl = sheets.mapIndexed { idx, (_, path, _) ->
            """<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="$path"/>"""
        }.joinToString("\n")

        entries["xl/workbook.xml"] = (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">\n" +
                "  <sheets>\n$sheetDecl\n  </sheets>\n</workbook>"
            ).toByteArray(Charsets.UTF_8)
        entries["xl/_rels/workbook.xml.rels"] = (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">\n" +
                "$relDecl\n</Relationships>"
            ).toByteArray(Charsets.UTF_8)

        if (sharedStrings.isNotEmpty()) {
            val sis = sharedStrings.joinToString("") { s ->
                val escaped = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                "<si><t>$escaped</t></si>"
            }
            entries["xl/sharedStrings.xml"] = (
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" count=\"${sharedStrings.size}\" uniqueCount=\"${sharedStrings.size}\">\n" +
                    "$sis\n</sst>"
                ).toByteArray(Charsets.UTF_8)
        }

        for ((_, relPath, sheetXml) in sheets) {
            entries["xl/$relPath"] = sheetXml.trimStart().toByteArray(Charsets.UTF_8)
        }
        return buildZip(entries)
    }

    private fun buildMultiSlidePptx(
        slides: List<Triple<String, List<String>, String?>>,
        slide1Image: ByteArray? = null,
    ): ByteArray {
        val entries = LinkedHashMap<String, ByteArray>()
        val sldIds = slides.indices.joinToString("\n") { i ->
            """<p:sldId id="${256 + i}" r:id="rId${i + 1}"/>"""
        }
        val presRels = slides.indices.joinToString("\n") { i ->
            """<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${i + 1}.xml"/>"""
        }

        entries["ppt/presentation.xml"] = (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<p:presentation xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">\n" +
                "  <p:sldIdLst>\n$sldIds\n  </p:sldIdLst>\n</p:presentation>"
            ).toByteArray(Charsets.UTF_8)
        entries["ppt/_rels/presentation.xml.rels"] = (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">\n" +
                "$presRels\n</Relationships>"
            ).toByteArray(Charsets.UTF_8)

        slides.forEachIndexed { idx, (title, body, notes) ->
            val slideNum = idx + 1
            val escTitle = title.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            val bodyParas = body.joinToString("") { line ->
                val esc = line.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                "<a:p><a:r><a:t>$esc</a:t></a:r></a:p>"
            }
            val imgBlip = if (idx == 0 && slide1Image != null) {
                """<p:pic><p:blipFill><a:blip r:embed="rIdImg1"/></p:blipFill></p:pic>"""
            } else ""

            entries["ppt/slides/slide$slideNum.xml"] = (
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                    "<p:sld xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" " +
                    "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" " +
                    "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">\n" +
                    "  <p:cSld><p:spTree>\n" +
                    "    <p:sp>\n" +
                    "      <p:nvSpPr><p:cNvPr id=\"2\" name=\"Title\"/><p:cNvSpPr/><p:nvPr><p:ph type=\"title\"/></p:nvPr></p:nvSpPr>\n" +
                    "      <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:t>$escTitle</a:t></a:r></a:p></p:txBody>\n" +
                    "    </p:sp>\n" +
                    "    <p:sp>\n" +
                    "      <p:nvSpPr><p:cNvPr id=\"3\" name=\"Content\"/><p:cNvSpPr/><p:nvPr><p:ph idx=\"1\"/></p:nvPr></p:nvSpPr>\n" +
                    "      <p:txBody><a:bodyPr/><a:lstStyle/>$bodyParas</p:txBody>\n" +
                    "    </p:sp>\n" +
                    "    $imgBlip\n" +
                    "  </p:spTree></p:cSld>\n</p:sld>"
                ).toByteArray(Charsets.UTF_8)

            val relsList = ArrayList<String>()
            if (notes != null) {
                val escNotes = notes.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                entries["ppt/notesSlides/notesSlide$slideNum.xml"] = (
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                        "<p:notes xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\" " +
                        "xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\">\n" +
                        "  <p:cSld><p:spTree>\n" +
                        "    <p:sp>\n" +
                        "      <p:nvSpPr><p:cNvPr id=\"2\" name=\"Notes\"/><p:cNvSpPr/><p:nvPr><p:ph type=\"body\"/></p:nvPr></p:nvSpPr>\n" +
                        "      <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:t>$escNotes</a:t></a:r></a:p></p:txBody>\n" +
                        "    </p:sp>\n" +
                        "  </p:spTree></p:cSld>\n</p:notes>"
                    ).toByteArray(Charsets.UTF_8)
                relsList.add("""<Relationship Id="rIdNotes1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/notesSlide" Target="../notesSlides/notesSlide$slideNum.xml"/>""")
            }
            if (idx == 0 && slide1Image != null) {
                entries["ppt/media/img1.png"] = slide1Image
                relsList.add("""<Relationship Id="rIdImg1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/img1.png"/>""")
            }
            if (relsList.isNotEmpty()) {
                entries["ppt/slides/_rels/slide$slideNum.xml.rels"] = (
                    "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">\n" +
                        "${relsList.joinToString("\n")}\n</Relationships>"
                    ).toByteArray(Charsets.UTF_8)
            }
        }
        return buildZip(entries)
    }

    // -------------------------------------------------------------------------
    // 1. DocxEngine tests (valid, empty, special characters, large table)
    // -------------------------------------------------------------------------

    @Test
    fun docxEngine_validWithHeadingsFormattingImageAndSaveRoundtrip() {
        val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
        val docx = buildDocxFixture(
            bodyXml = """
                <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Main Title</w:t></w:r></w:p>
                <w:p><w:r><w:rPr><w:b/><w:i/></w:rPr><w:t>Bold Italic</w:t></w:r></w:p>
                <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr><w:r><w:t>Item 1</w:t></w:r></w:p>
                <w:p><w:r><a:blip r:embed="rId1"/></w:r></w:p>
                <w:tbl><w:tr><w:tc><w:p><w:r><w:t>A1</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>B1</w:t></w:r></w:p></w:tc></w:tr></w:tbl>
            """.trimIndent(),
            media = mapOf("word/media/pic.png" to pngBytes),
            relsXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/pic.png"/>
                </Relationships>
            """.trimIndent(),
        )

        val parsed = DocxEngine.parse(docx)
        assertEquals(5, parsed.blocks.size)
        val h1 = parsed.blocks[0] as DocxBlock.Paragraph
        assertEquals(1, h1.headingLevel)
        assertEquals("Main Title", h1.text)
        val styled = parsed.blocks[1] as DocxBlock.Paragraph
        assertTrue(styled.isBold && styled.isItalic)
        val list = parsed.blocks[2] as DocxBlock.Paragraph
        assertTrue(list.isListItem)
        val img = parsed.blocks[3] as DocxBlock.ImageBlock
        assertArrayEquals(pngBytes, img.bytes)
        val tbl = parsed.blocks[4] as DocxBlock.Table
        assertEquals(listOf(listOf("A1", "B1")), tbl.rows)

        val edited = DocxDocument(
            blocks = parsed.blocks.mapIndexed { idx, block ->
                if (idx == 0 && block is DocxBlock.Paragraph) block.copy(text = "Edited Title") else block
            },
        )
        val saved = DocxEngine.save(docx, edited)
        val reparsed = DocxEngine.parse(saved)
        assertEquals("Edited Title", (reparsed.blocks[0] as DocxBlock.Paragraph).text)
        assertArrayEquals(pngBytes, (reparsed.blocks[3] as DocxBlock.ImageBlock).bytes)
    }

    @Test
    fun docxEngine_emptyAndCorruptBytesHandledGracefully() {
        val emptyBodyDocx = buildDocxFixture(bodyXml = "")
        assertTrue(DocxEngine.parse(emptyBodyDocx).blocks.isEmpty())
        try {
            DocxEngine.parse(ByteArray(0))
            org.junit.Assert.fail("Expected IllegalArgumentException for 0-byte DOCX")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
        try {
            DocxEngine.parse("not-a-zip".toByteArray())
            org.junit.Assert.fail("Expected IllegalArgumentException for non-ZIP DOCX")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun docxEngine_savePreservesMultipleImagesInSameParagraph() {
        val png1 = byteArrayOf(1, 2, 3, 4)
        val png2 = byteArrayOf(5, 6, 7, 8)
        val docx = buildDocxFixture(
            bodyXml = """
                <w:p><w:r><a:blip r:embed="rId1"/></w:r><w:r><a:blip r:embed="rId2"/></w:r></w:p>
            """.trimIndent(),
            media = mapOf("word/media/img1.png" to png1, "word/media/img2.png" to png2),
            relsXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/img1.png"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/img2.png"/>
                </Relationships>
            """.trimIndent(),
        )
        val parsed = DocxEngine.parse(docx)
        assertEquals(2, parsed.blocks.size)
        val saved = DocxEngine.save(docx, parsed)
        val reparsed = DocxEngine.parse(saved)
        assertEquals(2, reparsed.blocks.size)
        assertArrayEquals(png1, (reparsed.blocks[0] as DocxBlock.ImageBlock).bytes)
        assertArrayEquals(png2, (reparsed.blocks[1] as DocxBlock.ImageBlock).bytes)
    }

    @Test
    fun docxEngine_specialCharactersAndLargeTableRoundtrip() {
        val specialText = "Café & <Résumé> \"Quoted\" 'Single' — 日本語 📄"
        val rowsXml = (0 until 50).joinToString("") { r ->
            val cells = (0 until 10).joinToString("") { c ->
                "<w:tc><w:p><w:r><w:t>R${r}C${c}</w:t></w:r></w:p></w:tc>"
            }
            "<w:tr>$cells</w:tr>"
        }
        val escapedSpecial = specialText
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val docx = buildDocxFixture(
            bodyXml = """
                <w:p><w:r><w:t>$escapedSpecial</w:t></w:r></w:p>
                <w:tbl>$rowsXml</w:tbl>
            """.trimIndent(),
        )

        val parsed = DocxEngine.parse(docx)
        assertEquals(2, parsed.blocks.size)
        assertEquals(specialText, (parsed.blocks[0] as DocxBlock.Paragraph).text)
        val table = parsed.blocks[1] as DocxBlock.Table
        assertEquals(50, table.rows.size)
        assertEquals(10, table.rows[0].size)
        assertEquals("R49C9", table.rows[49][9])

        val saved = DocxEngine.save(docx, parsed)
        val reparsed = DocxEngine.parse(saved)
        assertEquals(specialText, (reparsed.blocks[0] as DocxBlock.Paragraph).text)
        assertEquals("R49C9", (reparsed.blocks[1] as DocxBlock.Table).rows[49][9])
    }

    // -------------------------------------------------------------------------
    // 2. SpreadsheetEngine tests (XLSX + CSV: valid, empty, special chars, large)
    // -------------------------------------------------------------------------

    @Test
    fun spreadsheetEngine_validMultiSheetXlsxWithFormulasAndSaveRoundtrip() {
        val xlsx = buildXlsxFixture(
            sheets = listOf(
                Triple(
                    "Summary",
                    "worksheets/sheet1.xml",
                    """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1"><v>10</v></c></row>
                        <row r="2"><c r="A2" t="b"><v>1</v></c><c r="B2"><v>20</v></c></row>
                        <row r="3"><c r="A3" t="inlineStr"><is><t>Total</t></is></c><c r="B3"><f>SUM(B1:B2)</f><v>30</v></c></row>
                      </sheetData>
                    </worksheet>
                    """.trimIndent(),
                ),
                Triple(
                    "Notes",
                    "worksheets/sheet2.xml",
                    """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1"><c r="A1" t="s"><v>1</v></c></row>
                      </sheetData>
                    </worksheet>
                    """.trimIndent(),
                ),
            ),
            sharedStrings = listOf("Header", "Second Sheet"),
        )

        val wb = SpreadsheetEngine.parseXlsx(xlsx)
        assertEquals(2, wb.sheets.size)
        assertEquals("Summary", wb.sheets[0].name)
        assertEquals("Header", wb.sheets[0].cellAt(0, 0).rawValue)
        assertEquals("TRUE", wb.sheets[0].cellAt(1, 0).rawValue)
        assertEquals("Total", wb.sheets[0].cellAt(2, 0).rawValue)
        assertEquals("SUM(B1:B2)", wb.sheets[0].cellAt(2, 1).formula)
        assertEquals("30", FormulaEvaluator.evaluate("=SUM(B1:B2)", wb.sheets[0]))
        assertEquals("Second Sheet", wb.sheets[1].cellAt(0, 0).rawValue)

        val updatedRows = wb.sheets[0].rows.toMutableList()
        updatedRows[0] = listOf(CellData("Header"), CellData("25"))
        val editedWb = wb.copy(sheets = listOf(wb.sheets[0].copy(rows = updatedRows), wb.sheets[1]))
        val saved = SpreadsheetEngine.saveXlsx(xlsx, editedWb)
        val reparsed = SpreadsheetEngine.parseXlsx(saved)
        assertEquals("25", reparsed.sheets[0].cellAt(0, 1).rawValue)
        assertEquals("45", reparsed.sheets[0].cellAt(2, 1).rawValue)
    }

    @Test
    fun spreadsheetEngine_emptyXlsxAndEmptyCsv() {
        val emptyXlsx = buildXlsxFixture(
            sheets = listOf(
                Triple(
                    "Empty",
                    "worksheets/sheet1.xml",
                    """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData/>
                    </worksheet>
                    """.trimIndent(),
                ),
            ),
        )
        val wb = SpreadsheetEngine.parseXlsx(emptyXlsx)
        assertEquals(1, wb.sheets.size)
        assertEquals(0, wb.sheets[0].rowCount)
        assertEquals(0, wb.sheets[0].colCount)
        try {
            SpreadsheetEngine.parseXlsx(ByteArray(0))
            org.junit.Assert.fail("Expected IllegalArgumentException for 0-byte XLSX")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
        try {
            SpreadsheetEngine.parseXlsx("not-a-zip".toByteArray())
            org.junit.Assert.fail("Expected IllegalArgumentException for non-ZIP XLSX")
        } catch (_: IllegalArgumentException) {
            // Expected
        }

        val emptyCsv = SpreadsheetEngine.parseCsv(ByteArray(0))
        assertTrue(emptyCsv.isCsv)
        assertEquals(0, emptyCsv.sheets[0].rowCount)
    }

    @Test
    fun spreadsheetEngine_sparseSheetAndCircularAndStringRefFormulas() {
        val sparseXlsx = buildXlsxFixture(
            sheets = listOf(
                Triple(
                    "Sparse",
                    "worksheets/sheet1.xml",
                    """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1"><c r="A1" t="inlineStr"><is><t>Hello</t></is></c></row>
                        <row r="10000"><c r="Z10000"><v>99</v></c></row>
                      </sheetData>
                    </worksheet>
                    """.trimIndent(),
                ),
            ),
        )
        val wb = SpreadsheetEngine.parseXlsx(sparseXlsx)
        assertEquals(10000, wb.sheets[0].rowCount)
        assertEquals(26, wb.sheets[0].colCount)
        assertEquals("99", wb.sheets[0].cellAt(9999, 25).rawValue)

        val formulaSheet = SheetData(
            name = "Formulas",
            sheetPath = "xl/worksheets/sheet1.xml",
            rows = listOf(
                listOf(
                    CellData(rawValue = "World"),
                    CellData(rawValue = "", formula = "A1"),
                    CellData(rawValue = "", formula = "D1+1"),
                    CellData(rawValue = "", formula = "C1+1"),
                ),
            ),
        )
        assertEquals("World", FormulaEvaluator.evaluate("=A1", formulaSheet))
        assertEquals("#REF!", FormulaEvaluator.evaluate("=C1", formulaSheet))
    }

    @Test
    fun spreadsheetEngine_csvSpecialCharactersAndLargeTableRoundtrip() {
        val csvInput = "\uFEFF\"Name, Full\",\"Quote \"\"Hi\"\"\",\"Line1\nLine2\",Emoji 🚀\r\n" +
            (1..120).joinToString("\n") { r ->
                (1..15).joinToString(",") { c -> "v_${r}_${c}" }
            }
        val wb = SpreadsheetEngine.parseCsv(csvInput.toByteArray(Charsets.UTF_8), sheetName = "BigCsv")
        assertTrue(wb.isCsv)
        val sheet = wb.sheets[0]
        assertEquals(121, sheet.rowCount)
        assertEquals(15, sheet.colCount)
        assertEquals("Name, Full", sheet.cellAt(0, 0).rawValue)
        assertEquals("Quote \"Hi\"", sheet.cellAt(0, 1).rawValue)
        assertEquals("Line1\nLine2", sheet.cellAt(0, 2).rawValue)
        assertEquals("Emoji 🚀", sheet.cellAt(0, 3).rawValue)
        assertEquals("v_120_15", sheet.cellAt(120, 14).rawValue)

        val savedBytes = SpreadsheetEngine.saveCsv(wb)
        val reparsed = SpreadsheetEngine.parseCsv(savedBytes)
        assertEquals(121, reparsed.sheets[0].rowCount)
        assertEquals("Quote \"Hi\"", reparsed.sheets[0].cellAt(0, 1).rawValue)
        assertEquals("v_120_15", reparsed.sheets[0].cellAt(120, 14).rawValue)
    }

    // -------------------------------------------------------------------------
    // 3. PptxEngine tests (multi-slide, empty, special characters, reorder/edit)
    // -------------------------------------------------------------------------

    @Test
    fun pptxEngine_multiSlideWithNotesImagesSpecialCharsAndSaveRoundtrip() {
        val imgBytes = byteArrayOf(10, 20, 30, 40, 50)
        val pptx = buildMultiSlidePptx(
            slides = listOf(
                Triple("Slide 1: Résumé & Plan", listOf("Point A <1>", "Point B 🚀"), "Speaker note 1"),
                Triple("Slide 2: Financials", listOf("Revenue: \$100", "Growth: 20%"), "Speaker note 2"),
                Triple("Slide 3: Closing", listOf("Thank you!"), null),
            ),
            slide1Image = imgBytes,
        )

        val parsed = PptxEngine.parse(pptx)
        assertEquals(3, parsed.slides.size)
        assertEquals("Slide 1: Résumé & Plan", parsed.slides[0].title)
        assertEquals(listOf("Point A <1>", "Point B 🚀"), parsed.slides[0].bodyParagraphs)
        assertEquals("Speaker note 1", parsed.slides[0].speakerNotes)
        assertEquals(1, parsed.slides[0].images.size)
        assertArrayEquals(imgBytes, parsed.slides[0].images[0])
        assertEquals("Slide 3: Closing", parsed.slides[2].title)

        // Reorder slides (drop slide 2, move slide 3 before slide 1) and edit title & notes
        val edited = parsed.copy(
            slides = listOf(
                parsed.slides[2].copy(title = "New First Slide"),
                parsed.slides[0].copy(speakerNotes = "Updated note 1"),
            ),
        )
        val saved = PptxEngine.save(pptx, edited)
        val reparsed = PptxEngine.parse(saved)
        assertEquals(2, reparsed.slides.size)
        assertEquals("New First Slide", reparsed.slides[0].title)
        assertEquals("Updated note 1", reparsed.slides[1].speakerNotes)
    }

    @Test
    fun pptxEngine_emptyPptxHandledGracefully() {
        try {
            PptxEngine.parse(ByteArray(0))
            org.junit.Assert.fail("Expected IllegalArgumentException for 0-byte PPTX")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
        try {
            PptxEngine.parse("not-a-zip".toByteArray())
            org.junit.Assert.fail("Expected IllegalArgumentException for non-ZIP PPTX")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
        val emptyPres = buildMultiSlidePptx(slides = emptyList())
        assertTrue(PptxEngine.parse(emptyPres).slides.isEmpty())
    }

    @Test
    fun pptxEngine_saveCreatesSpeakerNotesWhenNotesPathWasNull() {
        val pptx = buildMultiSlidePptx(
            slides = listOf(Triple("Only Title", emptyList(), null)),
        )
        val parsed = PptxEngine.parse(pptx)
        assertNull(parsed.slides[0].notesPath)
        val edited = parsed.copy(
            slides = listOf(
                parsed.slides[0].copy(
                    bodyParagraphs = listOf("Added Bullet"),
                    speakerNotes = "Newly added note",
                ),
            ),
        )
        val saved = PptxEngine.save(pptx, edited)
        val reparsed = PptxEngine.parse(saved)
        assertEquals("Only Title", reparsed.slides[0].title)
        assertEquals(listOf("Added Bullet"), reparsed.slides[0].bodyParagraphs)
        assertEquals("Newly added note", reparsed.slides[0].speakerNotes)
    }

    // -------------------------------------------------------------------------
    // 4. PDF byte fixtures + SplitPlanHelper + PdfAnnotationUtils + PageRangeParser
    // -------------------------------------------------------------------------

    @Test
    fun pdfFixtures_validMultiPageAndEmptyBytesStructure() {
        val pdf1 = buildMinimalPdf(1)
        val pdf5 = buildMinimalPdf(5)
        val pdfEmpty = buildMinimalPdf(0)

        assertTrue(pdf1.toString(Charsets.US_ASCII).startsWith("%PDF-1.4"))
        assertTrue(pdf1.toString(Charsets.US_ASCII).contains("/Count 1"))
        assertTrue(pdf5.toString(Charsets.US_ASCII).contains("/Count 5"))
        assertTrue(pdf5.toString(Charsets.US_ASCII).trimEnd().endsWith("%%EOF"))
        assertEquals(0, pdfEmpty.size)
    }

    @Test
    fun splitPlanHelper_andPageRangeParser_coverMultiPageAndEdgeCases() {
        assertEquals(listOf(0, 1, 2, 4, 6, 7, 8), PageRangeParser.parseToZeroBasedPages("1-3, 5; 7-9, 99", 10))
        assertTrue(PageRangeParser.parseToZeroBasedPages("", 5).isEmpty())
        assertTrue(PageRangeParser.parseToZeroBasedPages("1-3", 0).isEmpty())

        assertEquals("1-5, 6-10", SplitPlanHelper.splitInHalfExpression(10))
        assertEquals("1-1", SplitPlanHelper.splitInHalfExpression(1))
        assertEquals("1, 2, 3, 4", SplitPlanHelper.splitEveryPageExpression(4))
        assertEquals("1-3, 4-6, 7", SplitPlanHelper.splitEveryNPagesExpression(7, 3))

        val parts = SplitPlanHelper.buildSplitParts("1-3, 4-5", 5)
        assertEquals(2, parts.size)
        assertEquals("p.1–3", parts[0].label)
        assertEquals(3, parts[0].pageCount)
        assertEquals(setOf(2), SplitPlanHelper.cutAfterPages(parts, 5))
        assertEquals(mapOf(0 to 0, 1 to 0, 2 to 0, 3 to 1, 4 to 1), SplitPlanHelper.pageToPartMap(parts))

        val toggledAdd = SplitPlanHelper.toggleCutAfterPage("1-5", cutAfterZeroBasedPage = 1, totalPages = 5)
        assertEquals("1-2, 3-5", toggledAdd)
        val toggledRemove = SplitPlanHelper.toggleCutAfterPage(toggledAdd, cutAfterZeroBasedPage = 1, totalPages = 5)
        assertEquals("1-5", toggledRemove)
    }

    @Test
    fun pdfAnnotationUtils_andHitTest_coverSignaturesTransformsRemappingAndWrapping() {
        val strokes = listOf(
            listOf(0.1f to 0.2f, 0.5f to 0.6f),
            listOf(0.2f to 0.8f, 0.9f to 0.1f),
        )
        val encoded = PdfAnnotationUtils.encodeSignatureStrokes(strokes)
        val decoded = PdfAnnotationUtils.decodeSignatureStrokes(encoded)
        assertEquals(strokes, decoded)
        assertTrue(PdfAnnotationUtils.decodeSignatureStrokes("   ").isEmpty())

        val wrapped = PdfAnnotationUtils.wrapLinesForWidth("Hello world\nSuperlongwordwithoutspaces", 10)
        assertEquals(listOf("Hello", "world", "Superlongw", "ordwithout", "spaces"), wrapped)

        val t0 = PdfAnnotationUtils.computeVisualTransform(10f, 20f, 600f, 800f, 0)
        assertEquals(10f to 20f, t0.transformPoint(0f, 0f))
        val t90 = PdfAnnotationUtils.computeVisualTransform(0f, 0f, 600f, 800f, 90)
        assertEquals(800f, t90.visualWidth, 0.01f)
        assertEquals(600f, t90.visualHeight, 0.01f)
        val t180 = PdfAnnotationUtils.computeVisualTransform(0f, 0f, 600f, 800f, 180)
        assertEquals(600f to 800f, t180.transformPoint(0f, 0f))
        val t270 = PdfAnnotationUtils.computeVisualTransform(0f, 0f, 600f, 800f, 270)
        assertEquals(0f to 800f, t270.transformPoint(0f, 0f))

        val oldOps = listOf(PageOperation(0), PageOperation(1), PageOperation(2))
        val newOps = listOf(PageOperation(2), PageOperation(0)) // page 1 deleted, page 2 moved to 0, page 0 moved to 1
        val anns = listOf(
            PdfAnnotation.InkStroke(id = "ink0", pageIndex = 0, points = listOf(0.1f to 0.1f, 0.2f to 0.2f), colorArgb = 0xFF000000.toInt()),
            PdfAnnotation.TextNote(id = "txt1", pageIndex = 1, xNorm = 0.2f, yNorm = 0.3f, text = "Delete me", colorArgb = 0xFF000000.toInt()),
            PdfAnnotation.ShapeItem(id = "shp2", pageIndex = 2, startXNorm = 0.1f, startYNorm = 0.1f, endXNorm = 0.4f, endYNorm = 0.4f, shapeType = PdfShapeType.RECTANGLE, colorArgb = 0xFF000000.toInt()),
            PdfAnnotation.SignatureStamp(id = "sig2", pageIndex = 2, xNorm = 0.5f, yNorm = 0.5f, strokes = strokes),
            PdfAnnotation.ImageStamp(id = "img0", pageIndex = 0, xNorm = 0.1f, yNorm = 0.6f, imageBytes = byteArrayOf(1, 2)),
        )
        val remapped = PdfAnnotationUtils.remapAnnotationsForPageOps(oldOps, newOps, anns)
        assertEquals(4, remapped.size)
        assertEquals(1, remapped.first { it.id == "ink0" }.pageIndex)
        assertEquals(0, remapped.first { it.id == "shp2" }.pageIndex)
        assertEquals(0, remapped.first { it.id == "sig2" }.pageIndex)
        assertEquals(1, remapped.first { it.id == "img0" }.pageIndex)
        assertNull(remapped.firstOrNull { it.id == "txt1" })

        assertEquals("ink0", AnnotationHitTest.findHitAnnotationId(anns, 0.15f, 0.15f))
        assertEquals(0L, PdfAnnotationUtils.estimateCompressedSizeBytes(0L, 50))
        assertTrue(PdfAnnotationUtils.compressionDescriptor(85).startsWith("Light"))
        assertTrue(PdfAnnotationUtils.compressionDescriptor(60).startsWith("Balanced"))
        assertTrue(PdfAnnotationUtils.compressionDescriptor(30).startsWith("Strong"))
    }

    // -------------------------------------------------------------------------
    // 5. Hidden filenames & DocumentSorter
    // -------------------------------------------------------------------------

    @Test
    fun documentType_hiddenFilenamesAndSupportedExtensions() {
        assertEquals(DocumentType.UNKNOWN, DocumentType.fromMimeOrName(null, ".DS_Store"))
        assertEquals(DocumentType.UNKNOWN, DocumentType.fromMimeOrName(null, ".hidden"))
        assertEquals(DocumentType.UNKNOWN, DocumentType.fromMimeOrName(null, "Thumbs.db"))
        // AppleDouble metadata file still has .pdf suffix, verifying why scanners filter leading '.' names separately
        assertEquals(DocumentType.PDF, DocumentType.fromMimeOrName(null, "._file.pdf"))
        assertEquals(DocumentType.DOCX, DocumentType.fromMimeOrName(null, "Resume.DOCX"))
        assertEquals(DocumentType.XLSX, DocumentType.fromMimeOrName(null, "Budget.xlsx"))
        assertEquals(DocumentType.CSV, DocumentType.fromMimeOrName("text/comma-separated-values", "export.txt"))
        assertEquals(DocumentType.PPTX, DocumentType.fromMimeOrName(null, "Deck.pptx"))
    }

    @Test
    fun documentSorter_allSortFieldsPinnedOrderingAndTieBreakers() {
        val docs = listOf(
            RecentDocument("u1", "beta.pdf", DocumentType.PDF, sizeBytes = 500, lastOpenedEpochMs = 100L, modifiedEpochMs = 300L, addedEpochMs = 200L, isPinned = false),
            RecentDocument("u2", "Alpha.docx", DocumentType.DOCX, sizeBytes = 1000, lastOpenedEpochMs = 0L, modifiedEpochMs = 500L, addedEpochMs = 100L, isPinned = false),
            RecentDocument("u3", "pinned.xlsx", DocumentType.XLSX, sizeBytes = 50, lastOpenedEpochMs = 10L, modifiedEpochMs = 10L, addedEpochMs = 10L, isPinned = true),
            RecentDocument("u4", "charlie.csv", DocumentType.CSV, sizeBytes = 200, lastOpenedEpochMs = 200L, modifiedEpochMs = 100L, addedEpochMs = 300L, isPinned = false),
        )

        // Pinned always first
        for (field in FileSortField.entries) {
            val asc = DocumentSorter.sort(docs, field, ascending = true)
            val desc = DocumentSorter.sort(docs, field, ascending = false)
            assertEquals("pinned.xlsx", asc.first().displayName)
            assertEquals("pinned.xlsx", desc.first().displayName)
        }

        val byNameAsc = DocumentSorter.sort(docs, FileSortField.NAME, ascending = true).map { it.displayName }
        assertEquals(listOf("pinned.xlsx", "Alpha.docx", "beta.pdf", "charlie.csv"), byNameAsc)

        val bySizeDesc = DocumentSorter.sort(docs, FileSortField.SIZE, ascending = false).map { it.displayName }
        assertEquals(listOf("pinned.xlsx", "Alpha.docx", "beta.pdf", "charlie.csv"), bySizeDesc)

        val byRecentDesc = DocumentSorter.sort(docs, FileSortField.RECENTLY_VIEWED, ascending = false).map { it.displayName }
        assertEquals(listOf("pinned.xlsx", "charlie.csv", "beta.pdf", "Alpha.docx"), byRecentDesc)

        assertTrue(DocumentSorter.sort(emptyList(), FileSortField.NAME, true).isEmpty())
    }

    // -------------------------------------------------------------------------
    // 6. AppChangelog
    // -------------------------------------------------------------------------

    @Test
    fun appChangelog_consistencyAndLaunchTrigger() {
        val releases = AppChangelog.allReleases
        assertTrue(releases.isNotEmpty())
        assertEquals(AppChangelog.CURRENT_VERSION_CODE, AppChangelog.currentRelease.versionCode)
        assertEquals(AppChangelog.CURRENT_VERSION_NAME, AppChangelog.currentRelease.versionName)

        for (i in 0 until releases.lastIndex) {
            assertTrue(
                "Releases must be strictly descending by versionCode",
                releases[i].versionCode > releases[i + 1].versionCode,
            )
        }
        for (release in releases) {
            assertTrue(release.headline.isNotBlank())
            assertTrue(release.items.isNotEmpty())
            assertFalse(release.items.any { it.title.isBlank() || it.detail.isBlank() })
        }

        assertTrue(AppChangelog.shouldShowOnLaunch(AppChangelog.CURRENT_VERSION_CODE - 1))
        assertFalse(AppChangelog.shouldShowOnLaunch(AppChangelog.CURRENT_VERSION_CODE))
        assertFalse(AppChangelog.shouldShowOnLaunch(AppChangelog.CURRENT_VERSION_CODE + 1))
    }
}
