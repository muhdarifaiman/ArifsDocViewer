package com.arifsdocviewer.app.engine.docx

import com.arifsdocviewer.app.engine.ooxml.ZipXmlUtils
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.UUID

enum class DocxAlignment {
    LEFT,
    CENTER,
    RIGHT,
    JUSTIFY,
}

data class DocxRun(
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val fontSizePt: Float? = null,
    val colorHex: String? = null,
    val highlightHex: String? = null,
    val fontFamily: String? = null,
)

sealed class DocxBlock {
    abstract val id: String

    data class Paragraph(
        override val id: String = UUID.randomUUID().toString(),
        val text: String,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val headingLevel: Int = 0, // 0 = body, 1..3 = Heading 1..3
        val isListItem: Boolean = false,
        val runs: List<DocxRun> = emptyList(),
        val alignment: DocxAlignment = DocxAlignment.LEFT,
        val spaceBeforePt: Float = 0f,
        val spaceAfterPt: Float = 6f,
        val indentLeftPt: Float = 0f,
        val listMarker: String? = null,
        val hasPageBreakBefore: Boolean = false,
    ) : DocxBlock()

    data class Table(
        override val id: String = UUID.randomUUID().toString(),
        val rows: List<List<String>>,
        val cellBackgrounds: List<List<String?>> = emptyList(),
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
    val pageWidthPt: Float = 595f,
    val pageHeightPt: Float = 842f,
    val marginTopPt: Float = 72f,
    val marginBottomPt: Float = 72f,
    val marginLeftPt: Float = 72f,
    val marginRightPt: Float = 72f,
)

object DocxEngine {
    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

    fun parse(bytes: ByteArray): DocxDocument = parse(ByteArrayInputStream(bytes))

    fun parse(inputStream: InputStream): DocxDocument {
        val entries = ZipXmlUtils.readZipEntries(inputStream)
        val docXml = entries["word/document.xml"]
            ?: throw IllegalArgumentException("Invalid DOCX: missing word/document.xml")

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
                    val hasPageBreak = hasPageBreakInParagraph(child)
                    if (text.isNotEmpty() || blipIds.isEmpty() || hasPageBreak) {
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
                        val alignment = parseAlignment(pPr)
                        val spacingEl = pPr?.let { ZipXmlUtils.firstChildElement(it, "spacing") }
                        val spaceBeforePt = spacingEl?.let { ZipXmlUtils.attrByLocalName(it, "before")?.toFloatOrNull()?.div(20f) } ?: 0f
                        val spaceAfterPt = spacingEl?.let { ZipXmlUtils.attrByLocalName(it, "after")?.toFloatOrNull()?.div(20f) } ?: 6f
                        val indentLeftPt = pPr?.let { ZipXmlUtils.firstChildElement(it, "ind") }
                            ?.let { ZipXmlUtils.attrByLocalName(it, "left")?.toFloatOrNull()?.div(20f) } ?: 0f
                        val pageBreakBefore = hasPageBreak || (pPr?.let { ZipXmlUtils.firstChildElement(it, "pageBreakBefore") } != null)

                        val parsedRuns = parseDocxRuns(child, styleVal)
                        val hasBold = parsedRuns.isNotEmpty() && parsedRuns.all { it.isBold }
                        val hasItalic = parsedRuns.isNotEmpty() && parsedRuns.all { it.isItalic }
                        blocks.add(
                            DocxBlock.Paragraph(
                                text = text,
                                isBold = hasBold,
                                isItalic = hasItalic,
                                headingLevel = headingLevel,
                                isListItem = isListItem,
                                runs = parsedRuns,
                                alignment = alignment,
                                spaceBeforePt = spaceBeforePt,
                                spaceAfterPt = spaceAfterPt,
                                indentLeftPt = indentLeftPt,
                                listMarker = if (isListItem) "•" else null,
                                hasPageBreakBefore = pageBreakBefore,
                            ),
                        )
                    }
                }
                "tbl" -> {
                    val rows = ArrayList<List<String>>()
                    val backgrounds = ArrayList<List<String?>>()
                    for (tr in ZipXmlUtils.childElements(child, "tr")) {
                        val rowTexts = ArrayList<String>()
                        val rowBgs = ArrayList<String?>()
                        for (tc in ZipXmlUtils.childElements(tr, "tc")) {
                            rowTexts.add(
                                ZipXmlUtils.childElements(tc, "p")
                                    .joinToString("\n") { extractParagraphText(it) },
                            )
                            val fill = ZipXmlUtils.firstChildElement(tc, "tcPr")
                                ?.let { ZipXmlUtils.firstChildElement(it, "shd") }
                                ?.let { ZipXmlUtils.attrByLocalName(it, "fill") }
                                ?.takeIf { it.isNotBlank() && !it.equals("auto", ignoreCase = true) }
                            rowBgs.add(fill)
                        }
                        rows.add(rowTexts)
                        backgrounds.add(rowBgs)
                    }
                    if (rows.isNotEmpty()) {
                        blocks.add(DocxBlock.Table(rows = rows, cellBackgrounds = backgrounds))
                    }
                }
            }
        }
        val sectPr = ZipXmlUtils.firstChildElement(body, "sectPr")
        val pgSz = sectPr?.let { ZipXmlUtils.firstChildElement(it, "pgSz") }
        val pgMar = sectPr?.let { ZipXmlUtils.firstChildElement(it, "pgMar") }
        return DocxDocument(
            blocks = blocks,
            pageWidthPt = pgSz?.let { ZipXmlUtils.attrByLocalName(it, "w")?.toFloatOrNull()?.div(20f) } ?: 595f,
            pageHeightPt = pgSz?.let { ZipXmlUtils.attrByLocalName(it, "h")?.toFloatOrNull()?.div(20f) } ?: 842f,
            marginTopPt = pgMar?.let { ZipXmlUtils.attrByLocalName(it, "top")?.toFloatOrNull()?.div(20f) } ?: 72f,
            marginBottomPt = pgMar?.let { ZipXmlUtils.attrByLocalName(it, "bottom")?.toFloatOrNull()?.div(20f) } ?: 72f,
            marginLeftPt = pgMar?.let { ZipXmlUtils.attrByLocalName(it, "left")?.toFloatOrNull()?.div(20f) } ?: 72f,
            marginRightPt = pgMar?.let { ZipXmlUtils.attrByLocalName(it, "right")?.toFloatOrNull()?.div(20f) } ?: 72f,
        )
    }

    /**
     * Non-destructively updates word/document.xml inside the original DOCX archive,
     * preserving all styles, themes, media, relationships, and section properties.
     */
    fun save(originalBytes: ByteArray, edited: DocxDocument): ByteArray {
        if (originalBytes.isEmpty()) {
            throw IllegalArgumentException("Cannot save empty DOCX file.")
        }
        val entries = ZipXmlUtils.readZipEntries(ByteArrayInputStream(originalBytes))
        val docXmlBytes = entries["word/document.xml"]
            ?: throw IllegalArgumentException("Invalid DOCX: missing word/document.xml")

        val doc = ZipXmlUtils.parseXml(docXmlBytes)
        val body = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "body").firstOrNull()
            ?: throw IllegalStateException("Invalid DOCX: missing w:body")

        // Preserve trailing w:sectPr and existing drawing paragraphs keyed by relId
        val preservedSectPr = ZipXmlUtils.firstChildElement(body, "sectPr")
        val existingImageParagraphs = HashMap<String, Element>()
        for (child in ZipXmlUtils.childElements(body, "p")) {
            val blips = ZipXmlUtils.descendantsByLocalName(child, "blip")
            for (blip in blips) {
                val relId = ZipXmlUtils.attrByLocalName(blip, "embed")
                if (relId != null && relId !in existingImageParagraphs) {
                    val cloned = child.cloneNode(true) as Element
                    for (r in ZipXmlUtils.childElements(cloned, "r")) {
                        val runBlips = ZipXmlUtils.descendantsByLocalName(r, "blip")
                        if (runBlips.none { ZipXmlUtils.attrByLocalName(it, "embed") == relId }) {
                            cloned.removeChild(r)
                        }
                    }
                    existingImageParagraphs[relId] = cloned
                }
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

    private fun parseDocxRuns(pElement: Element, styleVal: String): List<DocxRun> {
        val result = ArrayList<DocxRun>()
        val isTitle = styleVal.equals("Title", ignoreCase = true)
        for (r in ZipXmlUtils.childElements(pElement, "r")) {
            val sb = StringBuilder()
            val children = r.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node is Element) {
                    when (node.localName ?: node.nodeName.substringAfter(':')) {
                        "t" -> sb.append(node.textContent.orEmpty())
                        "tab" -> sb.append("\t")
                        "br", "cr" -> {
                            val brType = ZipXmlUtils.attrByLocalName(node, "type")
                            if (!brType.equals("page", ignoreCase = true)) sb.append("\n")
                        }
                    }
                }
            }
            val runText = sb.toString()
            if (runText.isEmpty()) continue
            val rPr = ZipXmlUtils.firstChildElement(r, "rPr")
            val isBold = isOnFlag(rPr, "b") || isTitle
            val isItalic = isOnFlag(rPr, "i")
            val uEl = rPr?.let { ZipXmlUtils.firstChildElement(it, "u") }
            val uVal = uEl?.let { ZipXmlUtils.attrByLocalName(it, "val") }
            val isUnderline = uEl != null && !uVal.equals("none", ignoreCase = true)
            val isStrike = isOnFlag(rPr, "strike") || isOnFlag(rPr, "dstrike")
            val fontSizePt = rPr?.let { ZipXmlUtils.firstChildElement(it, "sz") }
                ?.let { ZipXmlUtils.attrByLocalName(it, "val")?.toFloatOrNull()?.div(2f) }
            val colorHex = rPr?.let { ZipXmlUtils.firstChildElement(it, "color") }
                ?.let { ZipXmlUtils.attrByLocalName(it, "val") }
                ?.takeIf { it.isNotBlank() && !it.equals("auto", ignoreCase = true) }
            val highlightName = rPr?.let { ZipXmlUtils.firstChildElement(it, "highlight") }
                ?.let { ZipXmlUtils.attrByLocalName(it, "val") }
            val highlightHex = parseHighlightHex(highlightName)
            val fontFamily = rPr?.let { ZipXmlUtils.firstChildElement(it, "rFonts") }
                ?.let { ZipXmlUtils.attrByLocalName(it, "ascii") ?: ZipXmlUtils.attrByLocalName(it, "hAnsi") }
            result.add(
                DocxRun(
                    text = runText,
                    isBold = isBold,
                    isItalic = isItalic,
                    isUnderline = isUnderline,
                    isStrikethrough = isStrike,
                    fontSizePt = fontSizePt,
                    colorHex = colorHex,
                    highlightHex = highlightHex,
                    fontFamily = fontFamily,
                ),
            )
        }
        return result
    }

    private fun isOnFlag(rPr: Element?, name: String): Boolean {
        val el = rPr?.let { ZipXmlUtils.firstChildElement(it, name) } ?: return false
        val valAttr = ZipXmlUtils.attrByLocalName(el, "val") ?: return true
        return !valAttr.equals("0", ignoreCase = true) && !valAttr.equals("false", ignoreCase = true)
    }

    private fun parseAlignment(pPr: Element?): DocxAlignment {
        val jc = pPr?.let { ZipXmlUtils.firstChildElement(it, "jc") }
            ?.let { ZipXmlUtils.attrByLocalName(it, "val") }
            ?.lowercase()
        return when (jc) {
            "center" -> DocxAlignment.CENTER
            "right", "end" -> DocxAlignment.RIGHT
            "both", "distribute" -> DocxAlignment.JUSTIFY
            else -> DocxAlignment.LEFT
        }
    }

    private fun hasPageBreakInParagraph(pElement: Element): Boolean {
        for (br in ZipXmlUtils.descendantsByLocalName(pElement, "br")) {
            if (ZipXmlUtils.attrByLocalName(br, "type").equals("page", ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private fun parseHighlightHex(name: String?): String? = when (name?.lowercase()) {
        "yellow" -> "FFFF00"
        "green" -> "00FF00"
        "cyan" -> "00FFFF"
        "magenta" -> "FF00FF"
        "blue" -> "0000FF"
        "red" -> "FF0000"
        "darkblue" -> "000080"
        "darkcyan" -> "008080"
        "darkgreen" -> "008000"
        "darkmagenta" -> "800080"
        "darkred" -> "800000"
        "darkyellow" -> "808000"
        "darkgray" -> "808080"
        "lightgray" -> "D3D3D3"
        "black" -> "000000"
        else -> null
    }
}
