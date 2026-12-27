package com.arifsdocviewer.app.engine

import com.arifsdocviewer.app.engine.docx.DocxBlock
import com.arifsdocviewer.app.engine.docx.DocxDocument
import com.arifsdocviewer.app.engine.docx.DocxEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class DocxEngineTest {

    private fun buildSampleDocx(): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("word/styles.xml"))
            zos.write("<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"/>".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("word/document.xml"))
            val xml = """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body>
                    <w:p>
                      <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                      <w:r><w:t>Project Proposal</w:t></w:r>
                    </w:p>
                    <w:p>
                      <w:r><w:rPr><w:b/></w:rPr><w:t>Summary text</w:t></w:r>
                    </w:p>
                    <w:tbl>
                      <w:tr>
                        <w:tc><w:p><w:r><w:t>Item</w:t></w:r></w:p></w:tc>
                        <w:tc><w:p><w:r><w:t>Cost</w:t></w:r></w:p></w:tc>
                      </w:tr>
                      <w:tr>
                        <w:tc><w:p><w:r><w:t>Laptop</w:t></w:r></w:p></w:tc>
                        <w:tc><w:p><w:r><w:t>1200</w:t></w:r></w:p></w:tc>
                      </w:tr>
                    </w:tbl>
                    <w:sectPr/>
                  </w:body>
                </w:document>
            """.trimIndent()
            zos.write(xml.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return out.toByteArray()
    }

    @Test
    fun parseAndNonDestructiveSave_preservesStylesAndAppliesEdits() {
        val original = buildSampleDocx()
        val parsed = DocxEngine.parse(original)

        assertEquals(3, parsed.blocks.size)
        val heading = parsed.blocks[0] as DocxBlock.Paragraph
        assertEquals("Project Proposal", heading.text)
        assertEquals(1, heading.headingLevel)

        val boldPara = parsed.blocks[1] as DocxBlock.Paragraph
        assertEquals("Summary text", boldPara.text)
        assertTrue(boldPara.isBold)

        val table = parsed.blocks[2] as DocxBlock.Table
        assertEquals(listOf("Laptop", "1200"), table.rows[1])

        // Edit paragraph and table cell
        val editedBlocks = listOf(
            heading.copy(text = "Updated Proposal"),
            boldPara.copy(text = "Revised summary", isItalic = true),
            table.copy(rows = listOf(table.rows[0], listOf("Laptop", "1500"))),
        )
        val savedBytes = DocxEngine.save(original, DocxDocument(editedBlocks))

        // Verify untouched zip entry word/styles.xml is preserved
        val entryNames = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(savedBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entryNames.add(e.name)
                e = zis.nextEntry
            }
        }
        assertTrue("word/styles.xml" in entryNames)

        // Re-parse and verify edits
        val reparsed = DocxEngine.parse(savedBytes)
        assertEquals(3, reparsed.blocks.size)
        assertEquals("Updated Proposal", (reparsed.blocks[0] as DocxBlock.Paragraph).text)
        val reparsedP2 = reparsed.blocks[1] as DocxBlock.Paragraph
        assertEquals("Revised summary", reparsedP2.text)
        assertTrue(reparsedP2.isBold)
        assertTrue(reparsedP2.isItalic)
        assertEquals("1500", (reparsed.blocks[2] as DocxBlock.Table).rows[1][1])
    }
}
