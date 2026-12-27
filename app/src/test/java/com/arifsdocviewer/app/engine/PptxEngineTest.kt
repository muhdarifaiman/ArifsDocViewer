package com.arifsdocviewer.app.engine

import com.arifsdocviewer.app.engine.pptx.PptxEngine
import com.arifsdocviewer.app.engine.pptx.PptxPresentation
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PptxEngineTest {

    private fun buildSamplePptx(): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("ppt/presentation.xml"))
            zos.write(
                """
                <p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <p:sldIdLst>
                    <p:sldId id="256" r:id="rId1"/>
                    <p:sldId id="257" r:id="rId2"/>
                  </p:sldIdLst>
                </p:presentation>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("ppt/_rels/presentation.xml.rels"))
            zos.write(
                """
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Target="slides/slide1.xml"/>
                  <Relationship Id="rId2" Target="slides/slide2.xml"/>
                </Relationships>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("ppt/slides/slide1.xml"))
            zos.write(
                """
                <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                       xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                  <p:cSld><p:spTree>
                    <p:sp>
                      <p:nvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
                      <p:txBody><a:bodyPr/><a:p><a:r><a:t>Intro Slide</a:t></a:r></a:p></p:txBody>
                    </p:sp>
                    <p:sp>
                      <p:nvSpPr><p:nvPr><p:ph type="body"/></p:nvPr></p:nvSpPr>
                      <p:txBody><a:bodyPr/><a:p><a:r><a:t>First bullet</a:t></a:r></a:p></p:txBody>
                    </p:sp>
                  </p:spTree></p:cSld>
                </p:sld>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("ppt/slides/_rels/slide1.xml.rels"))
            zos.write(
                """
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Target="../notesSlides/notesSlide1.xml"/>
                </Relationships>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("ppt/notesSlides/notesSlide1.xml"))
            zos.write(
                """
                <p:notes xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                         xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                  <p:cSld><p:spTree>
                    <p:sp>
                      <p:nvSpPr><p:nvPr><p:ph type="body"/></p:nvPr></p:nvSpPr>
                      <p:txBody><a:bodyPr/><a:p><a:r><a:t>Welcome note</a:t></a:r></a:p></p:txBody>
                    </p:sp>
                  </p:spTree></p:cSld>
                </p:notes>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("ppt/slides/slide2.xml"))
            zos.write(
                """
                <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                       xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                  <p:cSld><p:spTree>
                    <p:sp>
                      <p:nvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
                      <p:txBody><a:bodyPr/><a:p><a:r><a:t>Second Slide</a:t></a:r></a:p></p:txBody>
                    </p:sp>
                  </p:spTree></p:cSld>
                </p:sld>
                """.trimIndent().toByteArray(),
            )
            zos.closeEntry()
        }
        return out.toByteArray()
    }

    @Test
    fun parseEditReorderAndSave_preservesChanges() {
        val original = buildSamplePptx()
        val parsed = PptxEngine.parse(original)

        assertEquals(2, parsed.slides.size)
        assertEquals("Intro Slide", parsed.slides[0].title)
        assertEquals(listOf("First bullet"), parsed.slides[0].bodyParagraphs)
        assertEquals("Welcome note", parsed.slides[0].speakerNotes)

        // Edit slide 1 and swap order with slide 2
        val editedSlide1 = parsed.slides[0].copy(
            title = "Updated Intro",
            bodyParagraphs = listOf("Bullet A", "Bullet B"),
            speakerNotes = "Speak slowly",
        )
        val saved = PptxEngine.save(original, PptxPresentation(listOf(parsed.slides[1], editedSlide1)))
        val reparsed = PptxEngine.parse(saved)

        assertEquals(2, reparsed.slides.size)
        assertEquals("Second Slide", reparsed.slides[0].title)
        assertEquals("Updated Intro", reparsed.slides[1].title)
        assertEquals(listOf("Bullet A", "Bullet B"), reparsed.slides[1].bodyParagraphs)
        assertEquals("Speak slowly", reparsed.slides[1].speakerNotes)
    }
}
