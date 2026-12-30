package com.arifsdocviewer.app

import com.arifsdocviewer.app.data.AppChangelog
import com.arifsdocviewer.app.engine.docx.DocxBlock
import com.arifsdocviewer.app.engine.docx.DocxEngine
import com.arifsdocviewer.app.engine.ooxml.ZipXmlUtils
import com.arifsdocviewer.app.engine.pdf.PageRangeParser
import com.arifsdocviewer.app.engine.pptx.PptxEngine
import com.arifsdocviewer.app.engine.spreadsheet.CellData
import com.arifsdocviewer.app.engine.spreadsheet.FormulaEvaluator
import com.arifsdocviewer.app.engine.spreadsheet.SheetData
import com.arifsdocviewer.app.engine.spreadsheet.SpreadsheetEngine
import com.arifsdocviewer.app.update.AppUpdaterCore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ServerSocket
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread

class SharedEnginesTest {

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

    @Test
    fun zipXmlUtils_blocksDoctypeAndXxe() {
        val xxeXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE foo [
              <!ENTITY xxe SYSTEM "file:///etc/passwd">
            ]>
            <root>&xxe;</root>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        try {
            ZipXmlUtils.parseXml(xxeXml)
            fail("Expected parseXml to reject DOCTYPE / XXE payload")
        } catch (expected: Exception) {
            // Expected SAXParseException when disallow-doctype-decl is enabled
        }
    }

    @Test
    fun formulaEvaluator_handlesScientificNotationAndNestedExpressions() {
        val sheet = SheetData(
            name = "Test",
            sheetPath = "xl/worksheets/sheet1.xml",
            rows = listOf(
                listOf(CellData("2"), CellData("3"), CellData("Yes")),
                listOf(CellData("0.00001"), CellData("0.00002"), CellData("")),
            ),
        )

        assertEquals("1", FormulaEvaluator.evaluate("=1e-5 * 100000", sheet))
        assertEquals("1001", FormulaEvaluator.evaluate("=1e+3 + 1", sheet))
        assertEquals("10000000001", FormulaEvaluator.evaluate("=1.0E10 + 1", sheet))
        assertEquals("0.0003", FormulaEvaluator.evaluate("=SUM(0.0001, 0.0002)", sheet))
        assertEquals("10", FormulaEvaluator.evaluate("=SUM((A1+B1), 5)", sheet))
        assertEquals("6", FormulaEvaluator.evaluate("=SUM(1+2, 3)", sheet))
        assertEquals("10", FormulaEvaluator.evaluate("=IF(C1=\"Yes\", 10, 20)", sheet))
        assertEquals("NO", FormulaEvaluator.evaluate("=IF(C1=\"No\", \"OK\", \"NO\")", sheet))
    }

    @Test
    fun formulaEvaluator_usesLocaleUsForDecimalFormatting() {
        val prev = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val sheet = SheetData(
                name = "Test",
                sheetPath = "xl/worksheets/sheet1.xml",
                rows = listOf(listOf(CellData("3"), CellData("2"))),
            )
            assertEquals("1.5", FormulaEvaluator.evaluate("=A1/B1", sheet))
        } finally {
            Locale.setDefault(prev)
        }
    }

    @Test
    fun spreadsheetEngine_resolvesRootRelativeSheetTargets() {
        val xlsx = buildZip(
            mapOf(
                "xl/workbook.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets>
                        <sheet name="Data" sheetId="1" r:id="rId1"/>
                      </sheets>
                    </workbook>
                """.trimIndent().toByteArray(),
                "xl/_rels/workbook.xml.rels" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="/xl/worksheets/sheet1.xml"/>
                    </Relationships>
                """.trimIndent().toByteArray(),
                "xl/worksheets/sheet1.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1"><c r="A1"><v>42</v></c></row>
                      </sheetData>
                    </worksheet>
                """.trimIndent().toByteArray(),
            ),
        )

        val wb = SpreadsheetEngine.parseXlsx(xlsx)
        assertEquals(1, wb.sheets.size)
        assertEquals("42", wb.sheets[0].cellAt(0, 0).rawValue)
    }

    @Test
    fun pptxEngine_preservesSlideWhenRelIdPrecedesNumericId() {
        val pptx = buildZip(
            mapOf(
                "ppt/presentation.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <p:sldIdLst>
                        <p:sldId r:id="rId2" id="256"/>
                      </p:sldIdLst>
                    </p:presentation>
                """.trimIndent().toByteArray(),
                "ppt/_rels/presentation.xml.rels" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide1.xml"/>
                    </Relationships>
                """.trimIndent().toByteArray(),
                "ppt/slides/slide1.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                           xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                      <p:cSld><p:spTree>
                        <p:sp>
                          <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
                          <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:t>Hello</a:t></a:r></a:p></p:txBody>
                        </p:sp>
                      </p:spTree></p:cSld>
                    </p:sld>
                """.trimIndent().toByteArray(),
            ),
        )

        val parsed = PptxEngine.parse(pptx)
        assertEquals(1, parsed.slides.size)
        assertEquals("256", parsed.slides[0].slideId)

        val edited = parsed.copy(slides = listOf(parsed.slides[0].copy(title = "Updated")))
        val saved = PptxEngine.save(pptx, edited)
        val reparsed = PptxEngine.parse(saved)
        assertEquals(1, reparsed.slides.size)
        assertEquals("Updated", reparsed.slides[0].title)
    }

    @Test
    fun docxEngine_resolvesRootRelativeImagesAndPreservesListWithoutDuplicatingText() {
        val fakePng = byteArrayOf(1, 2, 3, 4)
        val docx = buildZip(
            mapOf(
                "word/document.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                                xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                      <w:body>
                        <w:p>
                          <w:r><a:blip r:embed="rId1"/></w:r>
                          <w:r><w:t>Caption</w:t></w:r>
                        </w:p>
                        <w:p>
                          <w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr>
                          <w:r><w:t>Bullet item</w:t></w:r>
                        </w:p>
                      </w:body>
                    </w:document>
                """.trimIndent().toByteArray(),
                "word/_rels/document.xml.rels" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="/word/media/img1.png"/>
                    </Relationships>
                """.trimIndent().toByteArray(),
                "word/media/img1.png" to fakePng,
            ),
        )

        val parsed = DocxEngine.parse(docx)
        assertEquals(3, parsed.blocks.size)
        val img = parsed.blocks[0] as DocxBlock.ImageBlock
        assertArrayEquals(fakePng, img.bytes)
        val cap = parsed.blocks[1] as DocxBlock.Paragraph
        assertEquals("Caption", cap.text)
        val bullet = parsed.blocks[2] as DocxBlock.Paragraph
        assertTrue(bullet.isListItem)

        val saved = DocxEngine.save(
            docx,
            parsed.copy(
                blocks = listOf(
                    img,
                    cap.copy(text = "New Caption"),
                    bullet,
                ),
            ),
        )
        val reparsed = DocxEngine.parse(saved)
        assertEquals(3, reparsed.blocks.size)
        assertEquals("New Caption", (reparsed.blocks[1] as DocxBlock.Paragraph).text)
        assertTrue((reparsed.blocks[2] as DocxBlock.Paragraph).isListItem)
    }

    @Test
    fun pageRangeParser_skipsOutOfBoundsAndClampsPartialOverlaps() {
        assertEquals(emptyList<Int>(), PageRangeParser.parseToZeroBasedPages("10-20", 5))
        assertEquals(emptyList<Int>(), PageRangeParser.parseToZeroBasedPages("0-0", 5))
        assertEquals(emptyList<IntRange>(), PageRangeParser.parseToZeroBasedRanges("10-20", 5))
        assertEquals(listOf(2, 3, 4), PageRangeParser.parseToZeroBasedPages("3-20", 5))
        assertEquals(listOf(0, 1), PageRangeParser.parseToZeroBasedPages("0-2", 5))
        assertEquals(listOf(2..4), PageRangeParser.parseToZeroBasedRanges("3-20", 5))
    }

    @Test
    fun appUpdaterCore_parsesDesktopUrlsAndSkipsNestedJson() {
        val json = """
            {
              "versionCode": 41,
              "versionName": "4.0.1",
              "releaseNotes": "Bug fixes",
              "apkUrl": "https://example.com/app.apk",
              "windowsMsiUrl": "https://example.com/app.msi",
              "windowsExeUrl": "https://example.com/app.exe",
              "macDmgUrl": "https://example.com/app.dmg",
              "meta": { "nested": [1, 2, {"a": "b"}], "flag": true },
              "assets": ["a", "b"]
            }
        """.trimIndent()

        val info = AppUpdaterCore.parseVersionJson(json)
        assertEquals(41, info.versionCode)
        assertEquals("4.0.1", info.versionName)
        assertEquals("https://example.com/app.apk", info.apkUrl)
        assertEquals("https://example.com/app.msi", info.windowsMsiUrl)
        assertEquals("https://example.com/app.exe", info.windowsExeUrl)
        assertEquals("https://example.com/app.dmg", info.macDmgUrl)
        assertNotNull(AppChangelog.currentRelease)
        assertEquals(AppChangelog.CURRENT_VERSION_CODE, AppChangelog.currentRelease.versionCode)
        assertEquals(AppChangelog.CURRENT_VERSION_NAME, AppChangelog.currentRelease.versionName)
        assertFalse(AppChangelog.shouldShowOnLaunch(AppChangelog.CURRENT_VERSION_CODE))
    }

    @Test
    fun appUpdaterCore_rejectsNonHttpSchemesAndUnsafeRedirects() {
        try {
            AppUpdaterCore.openConnectionFollowingRedirects("file:///etc/passwd")
            fail("Expected IOException for file:// URL")
        } catch (expected: IOException) {
            // expected
        }

        ServerSocket(0).use { server ->
            val port = server.localPort
            val t = thread {
                server.accept().use { client ->
                    client.getInputStream().bufferedReader().readLine()
                    val resp = "HTTP/1.1 302 Found\r\nLocation: file:///etc/passwd\r\nConnection: close\r\n\r\n"
                    client.getOutputStream().write(resp.toByteArray(Charsets.US_ASCII))
                    client.getOutputStream().flush()
                }
            }
            try {
                AppUpdaterCore.openConnectionFollowingRedirects("http://127.0.0.1:$port/version.json")
                fail("Expected IOException for redirect to file://")
            } catch (expected: IOException) {
                assertTrue(expected.message.orEmpty().contains("Unsupported redirect URL scheme"))
            } finally {
                t.join(2000)
            }
        }
    }

    @Test
    fun engines_throwOnZeroByteOrNonZipInput() {
        val junk = "not a zip".toByteArray()
        for (input in listOf(ByteArray(0), junk)) {
            try {
                DocxEngine.parse(input)
                fail("Expected DocxEngine.parse to throw")
            } catch (_: IllegalArgumentException) {
            }
            try {
                SpreadsheetEngine.parseXlsx(input)
                fail("Expected SpreadsheetEngine.parseXlsx to throw")
            } catch (_: IllegalArgumentException) {
            }
            try {
                PptxEngine.parse(input)
                fail("Expected PptxEngine.parse to throw")
            } catch (_: IllegalArgumentException) {
            }
        }
        try {
            DocxEngine.save(ByteArray(0), com.arifsdocviewer.app.engine.docx.DocxDocument(emptyList()))
            fail("Expected DocxEngine.save(0-byte) to throw")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun spreadsheetEngine_handlesSparseSheetsCircularRefsAndStringRefs() {
        val xlsx = buildZip(
            mapOf(
                "xl/workbook.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="Sparse" sheetId="1" r:id="rId1"/></sheets>
                    </workbook>
                """.trimIndent().toByteArray(),
                "xl/_rels/workbook.xml.rels" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                    </Relationships>
                """.trimIndent().toByteArray(),
                "xl/worksheets/sheet1.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="5000"><c r="XFD5000"><v>99</v></c></row>
                      </sheetData>
                    </worksheet>
                """.trimIndent().toByteArray(),
            ),
        )
        val wb = SpreadsheetEngine.parseXlsx(xlsx)
        assertEquals(5000, wb.sheets[0].rowCount)
        assertEquals("99", wb.sheets[0].cellAt(4999, 16383).rawValue)
        val saved = SpreadsheetEngine.saveXlsx(xlsx, wb)
        val reparsed = SpreadsheetEngine.parseXlsx(saved)
        assertEquals("99", reparsed.sheets[0].cellAt(4999, 16383).rawValue)

        val circSheet = SheetData(
            name = "Circ",
            sheetPath = "xl/worksheets/sheet1.xml",
            rows = listOf(
                listOf(
                    CellData(formula = "B1"),
                    CellData(formula = "A1"),
                    CellData(rawValue = "Hello"),
                ),
            ),
        )
        assertEquals("#REF!", FormulaEvaluator.evaluate("=A1+1", circSheet))
        assertEquals("#REF!", FormulaEvaluator.evaluate("=SUM(A1:B1)", circSheet))
        assertEquals("Hello", FormulaEvaluator.evaluate("=C1", circSheet))
    }

    @Test
    fun docxEngine_preservesMultipleImagesInSameParagraph() {
        val img1 = byteArrayOf(1, 2, 3)
        val img2 = byteArrayOf(4, 5, 6)
        val docx = buildZip(
            mapOf(
                "word/document.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                                xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                      <w:body>
                        <w:p>
                          <w:r><a:blip r:embed="rId1"/></w:r>
                          <w:r><a:blip r:embed="rId2"/></w:r>
                        </w:p>
                      </w:body>
                    </w:document>
                """.trimIndent().toByteArray(),
                "word/_rels/document.xml.rels" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/img1.png"/>
                      <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/img2.png"/>
                    </Relationships>
                """.trimIndent().toByteArray(),
                "word/media/img1.png" to img1,
                "word/media/img2.png" to img2,
            ),
        )
        val parsed = DocxEngine.parse(docx)
        assertEquals(2, parsed.blocks.size)
        val saved = DocxEngine.save(docx, parsed)
        val reparsed = DocxEngine.parse(saved)
        assertEquals(2, reparsed.blocks.size)
        assertArrayEquals(img1, (reparsed.blocks[0] as DocxBlock.ImageBlock).bytes)
        assertArrayEquals(img2, (reparsed.blocks[1] as DocxBlock.ImageBlock).bytes)
    }

    @Test
    fun pptxEngine_doesNotMergeBodyIntoTitleAndSavesNewNotes() {
        val pptx = buildZip(
            mapOf(
                "ppt/presentation.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                                    xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <p:sldIdLst><p:sldId id="256" r:id="rId1"/></p:sldIdLst>
                    </p:presentation>
                """.trimIndent().toByteArray(),
                "ppt/_rels/presentation.xml.rels" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide1.xml"/>
                    </Relationships>
                """.trimIndent().toByteArray(),
                "ppt/slides/slide1.xml" to """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                           xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                      <p:cSld><p:spTree>
                        <p:sp>
                          <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
                          <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:t>Only Title</a:t></a:r></a:p></p:txBody>
                        </p:sp>
                      </p:spTree></p:cSld>
                    </p:sld>
                """.trimIndent().toByteArray(),
            ),
        )
        val parsed = PptxEngine.parse(pptx)
        val edited = parsed.copy(
            slides = listOf(
                parsed.slides[0].copy(
                    title = "Only Title",
                    bodyParagraphs = listOf("Bullet 1", "Bullet 2"),
                    speakerNotes = "New speaker note",
                ),
            ),
        )
        val saved = PptxEngine.save(pptx, edited)
        val reparsed = PptxEngine.parse(saved)
        assertEquals("Only Title", reparsed.slides[0].title)
        assertEquals(listOf("Bullet 1", "Bullet 2"), reparsed.slides[0].bodyParagraphs)
        assertEquals("New speaker note", reparsed.slides[0].speakerNotes)
    }
}
