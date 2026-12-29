package com.arifsdocviewer.app.engine.docx

import com.arifsdocviewer.app.engine.ooxml.ZipXmlUtils
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.UUID

sealed class DocxBlock {
    abstract val id: String

    data class Paragraph(
        override val id: String = UUID.randomUUID().toString(),
        val text: String,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val headingLevel: Int = 0, // 0 = body, 1..3 = Heading 1..3
        val isListItem: Boolean = false,
    ) : DocxBlock()

    data class Table(
        override val id: String = UUID.randomUUID().toString(),
        val rows: List<List<String>>,
    ) : DocxBlock()

    data class ImageBlock(
        override val id: String = UUID.randomUUID().toString(),
        val relId: String,
        val targetPath: String,
        val bytes: ByteArray,
    ) : DocxBlock() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ImageBlock) return false
            return id == other.id && relId == other.relId && targetPath == other.targetPath && bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int {
            var result = id.hashCode()
            result = 31 * result + relId.hashCode()
            result = 31 * result + targetPath.hashCode()
            result = 31 * result + bytes.contentHashCode()
            return result
        }
    }
}

data class DocxDocument(
    val blocks: List<DocxBlock>,
)

object DocxEngine {
    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    fun parse(bytes: ByteArray): DocxDocument = parse(ByteArrayInputStream(bytes))

    fun parse(inputStream: InputStream): DocxDocument {
        val entries = ZipXmlUtils.readZipEntries(inputStream)
        val docXml = entries["word/document.xml"]
            ?: return DocxDocument(emptyList())

        val relsMap = parseRelationships(entries["word/_rels/document.xml.rels"])
        val doc = ZipXmlUtils.parseXml(docXml)
        val body = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "body").firstOrNull()
            ?: return DocxDocument(emptyList())

        val blocks = ArrayList<DocxBlock>()
        for (child in ZipXmlUtils.childElements(body)) {
            when (child.localName ?: child.nodeName.substringAfter(':')) {
                "p" -> {
                    val blipIds = ZipXmlUtils.descendantsByLocalName(child, "blip")
                        .mapNotNull { ZipXmlUtils.attrByLocalName(it, "embed") }
                    for (relId in blipIds) {
                        val target = relsMap[relId] ?: continue
                        val mediaPath = ZipXmlUtils.resolveOoxmlPath("word/", target)
                        val imgBytes = entries[mediaPath]
                        if (imgBytes != null) {
                            blocks.add(
                                DocxBlock.ImageBlock(
                                    relId = relId,
                                    targetPath = mediaPath,
                                    bytes = imgBytes,
                                ),
                            )
                        }
                    }

                    val text = extractParagraphText(child)
                    if (text.isNotEmpty() || blipIds.isEmpty()) {
                        val pPr = ZipXmlUtils.firstChildElement(child, "pPr")
                        val styleVal = pPr?.let { ZipXmlUtils.firstChildElement(it, "pStyle") }
                            ?.let { ZipXmlUtils.attrByLocalName(it, "val") }
                            .orEmpty()
                        val headingLevel = when {
                            styleVal.equals("Heading1", ignoreCase = true) || styleVal.equals("Title", ignoreCase = true) -> 1
                            styleVal.equals("Heading2", ignoreCase = true) || styleVal.equals("Subtitle", ignoreCase = true) -> 2
                            styleVal.equals("Heading3", ignoreCase = true) -> 3
                            else -> 0
                        }
                        val isListItem = pPr?.let { ZipXmlUtils.firstChildElement(it, "numPr") } != null
                        val runs = ZipXmlUtils.childElements(child, "r")
                        val hasBold = runs.isNotEmpty() && runs.all { run ->
                            val rPr = ZipXmlUtils.firstChildElement(run, "rPr")
                            rPr != null && ZipXmlUtils.firstChildElement(rPr, "b") != null
                        }
                        val hasItalic = runs.isNotEmpty() && runs.all { run ->
                            val rPr = ZipXmlUtils.firstChildElement(run, "rPr")
                            rPr != null && ZipXmlUtils.firstChildElement(rPr, "i") != null
                        }
                        blocks.add(
                            DocxBlock.Paragraph(
                                text = text,
                                isBold = hasBold,
                                isItalic = hasItalic,
                                headingLevel = headingLevel,
                                isListItem = isListItem,
                            ),
                        )
                    }
                }
                "tbl" -> {
                    val rows = ZipXmlUtils.childElements(child, "tr").map { tr ->
                        ZipXmlUtils.childElements(tr, "tc").map { tc ->
                            ZipXmlUtils.childElements(tc, "p")
                                .joinToString("\n") { extractParagraphText(it) }
                        }
                    }
                    if (rows.isNotEmpty()) {
                        blocks.add(DocxBlock.Table(rows = rows))
                    }
                }
            }
        }
        return DocxDocument(blocks = blocks)
    }

    /**
     * Non-destructively updates word/document.xml inside the original DOCX archive,
     * preserving all styles, themes, media, relationships, and section properties.
     */
    fun save(originalBytes: ByteArray, edited: DocxDocument): ByteArray {
        val entries = ZipXmlUtils.readZipEntries(ByteArrayInputStream(originalBytes))
        val docXmlBytes = entries["word/document.xml"]
            ?: throw IllegalStateException("Invalid DOCX: missing word/document.xml")

        val doc = ZipXmlUtils.parseXml(docXmlBytes)
        val body = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "body").firstOrNull()
            ?: throw IllegalStateException("Invalid DOCX: missing w:body")

        // Preserve trailing w:sectPr and existing drawing paragraphs keyed by relId
        val preservedSectPr = ZipXmlUtils.firstChildElement(body, "sectPr")
        val existingImageParagraphs = HashMap<String, Element>()
        for (child in ZipXmlUtils.childElements(body, "p")) {
            val blip = ZipXmlUtils.descendantsByLocalName(child, "blip").firstOrNull()
            val relId = blip?.let { ZipXmlUtils.attrByLocalName(it, "embed") }
            if (relId != null && relId !in existingImageParagraphs) {
                val cloned = child.cloneNode(true) as Element
                for (r in ZipXmlUtils.childElements(cloned, "r")) {
                    if (ZipXmlUtils.descendantsByLocalName(r, "blip").isEmpty()) {
                        cloned.removeChild(r)
                    }
                }
                existingImageParagraphs[relId] = cloned
            }
        }

        // Clear body children
        while (body.firstChild != null) {
            body.removeChild(body.firstChild)
        }

        // Rebuild body from edited blocks
        for (block in edited.blocks) {
            when (block) {
                is DocxBlock.Paragraph -> body.appendChild(buildParagraphElement(doc, block))
                is DocxBlock.Table -> body.appendChild(buildTableElement(doc, block))
                is DocxBlock.ImageBlock -> {
                    val preserved = existingImageParagraphs[block.relId]
                    if (preserved != null) {
                        body.appendChild(preserved)
                    }
                }
            }
        }

        if (preservedSectPr != null) {
            body.appendChild(preservedSectPr)
        }

        val updatedDocXml = ZipXmlUtils.serializeXml(doc)
        return ZipXmlUtils.writeZipWithUpdates(
            originalZipBytes = originalBytes,
            updatedEntries = mapOf("word/document.xml" to updatedDocXml),
        )
    }

    private fun buildParagraphElement(doc: Document, paragraph: DocxBlock.Paragraph): Element {
        val p = doc.createElementNS(W_NS, "w:p")
        if (paragraph.headingLevel in 1..3 || paragraph.isListItem) {
            val pPr = doc.createElementNS(W_NS, "w:pPr")
            if (paragraph.headingLevel in 1..3) {
                val pStyle = doc.createElementNS(W_NS, "w:pStyle")
                pStyle.setAttributeNS(W_NS, "w:val", "Heading${paragraph.headingLevel}")
                pPr.appendChild(pStyle)
            }
            if (paragraph.isListItem) {
                val numPr = doc.createElementNS(W_NS, "w:numPr")
                val ilvl = doc.createElementNS(W_NS, "w:ilvl")
                ilvl.setAttributeNS(W_NS, "w:val", "0")
                val numId = doc.createElementNS(W_NS, "w:numId")
                numId.setAttributeNS(W_NS, "w:val", "1")
                numPr.appendChild(ilvl)
                numPr.appendChild(numId)
                pPr.appendChild(numPr)
            }
            p.appendChild(pPr)
        }
        val lines = paragraph.text.split("\n")
        val r = doc.createElementNS(W_NS, "w:r")
        if (paragraph.isBold || paragraph.isItalic) {
            val rPr = doc.createElementNS(W_NS, "w:rPr")
            if (paragraph.isBold) rPr.appendChild(doc.createElementNS(W_NS, "w:b"))
            if (paragraph.isItalic) rPr.appendChild(doc.createElementNS(W_NS, "w:i"))
            r.appendChild(rPr)
        }
        lines.forEachIndexed { idx, line ->
            if (idx > 0) {
                r.appendChild(doc.createElementNS(W_NS, "w:br"))
            }
            val t = doc.createElementNS(W_NS, "w:t")
            t.setAttribute("xml:space", "preserve")
            t.textContent = line
            r.appendChild(t)
        }
        p.appendChild(r)
        return p
    }

    private fun buildTableElement(doc: Document, table: DocxBlock.Table): Element {
        val tbl = doc.createElementNS(W_NS, "w:tbl")
        for (row in table.rows) {
            val tr = doc.createElementNS(W_NS, "w:tr")
            for (cellText in row) {
                val tc = doc.createElementNS(W_NS, "w:tc")
                val p = buildParagraphElement(doc, DocxBlock.Paragraph(text = cellText))
                tc.appendChild(p)
                tr.appendChild(tc)
            }
            tbl.appendChild(tr)
        }
        return tbl
    }

    private fun extractParagraphText(pElement: Element): String {
        val sb = StringBuilder()
        for (r in ZipXmlUtils.childElements(pElement, "r")) {
            val children = r.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node is Element) {
                    when (node.localName ?: node.nodeName.substringAfter(':')) {
                        "t" -> sb.append(node.textContent.orEmpty())
                        "tab" -> sb.append("\t")
                        "br", "cr" -> sb.append("\n")
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun parseRelationships(relsBytes: ByteArray?): Map<String, String> {
        if (relsBytes == null) return emptyMap()
        val doc = ZipXmlUtils.parseXml(relsBytes)
        val map = HashMap<String, String>()
        for (rel in ZipXmlUtils.descendantsByLocalName(doc.documentElement, "Relationship")) {
            val id = ZipXmlUtils.attrByLocalName(rel, "Id")
            val target = ZipXmlUtils.attrByLocalName(rel, "Target")
            if (id != null && target != null) {
                map[id] = target
            }
        }
        return map
    }
}
