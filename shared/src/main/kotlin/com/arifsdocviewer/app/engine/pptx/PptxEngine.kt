package com.arifsdocviewer.app.engine.pptx

import com.arifsdocviewer.app.engine.ooxml.ZipXmlUtils
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.InputStream

enum class PptxTextAlign {
    LEFT,
    CENTER,
    RIGHT,
}

data class PptxRun(
    val text: String,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val fontSizePt: Float? = null,
    val colorHex: String? = null,
)

data class PptxParagraph(
    val runs: List<PptxRun>,
    val align: PptxTextAlign = PptxTextAlign.LEFT,
    val isBullet: Boolean = false,
)

sealed class PptxElement {
    data class ShapeBox(
        val xNorm: Float,
        val yNorm: Float,
        val wNorm: Float,
        val hNorm: Float,
        val fillHex: String? = null,
        val borderHex: String? = null,
        val borderWidthPt: Float = 1f,
        val paragraphs: List<PptxParagraph> = emptyList(),
        val isRoundRect: Boolean = false,
    ) : PptxElement()

    data class PictureBox(
        val xNorm: Float,
        val yNorm: Float,
        val wNorm: Float,
        val hNorm: Float,
        val bytes: ByteArray,
    ) : PptxElement() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is PictureBox) return false
            return xNorm == other.xNorm && yNorm == other.yNorm && wNorm == other.wNorm && hNorm == other.hNorm && bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int {
            var result = xNorm.hashCode()
            result = 31 * result + yNorm.hashCode()
            result = 31 * result + wNorm.hashCode()
            result = 31 * result + hNorm.hashCode()
            result = 31 * result + bytes.contentHashCode()
            return result
        }
    }
}

data class SlideData(
    val slideId: String,
    val slidePath: String,
    val notesPath: String?,
    val title: String,
    val bodyParagraphs: List<String>,
    val speakerNotes: String,
    val images: List<ByteArray> = emptyList(),
    val backgroundHex: String? = null,
    val elements: List<PptxElement> = emptyList(),
)

data class PptxPresentation(
    val slides: List<SlideData>,
    val slideWidthEmu: Long = 12192000L,
    val slideHeightEmu: Long = 6858000L,
) {
    val aspectRatio: Float
        get() = (slideWidthEmu.toFloat() / slideHeightEmu.coerceAtLeast(1L).toFloat()).coerceIn(0.5f, 3.0f)
}

object PptxEngine {
    private const val A_NS = "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val P_NS = "http://schemas.openxmlformats.org/presentationml/2006/main"
    private const val R_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val RELS_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val NOTES_REL_TYPE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/notesSlide"
    private const val SLIDE_REL_TYPE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide"

    fun parse(bytes: ByteArray): PptxPresentation = parse(ByteArrayInputStream(bytes))

    fun parse(inputStream: InputStream): PptxPresentation {
        val entries = ZipXmlUtils.readZipEntries(inputStream)
        val presBytes = entries["ppt/presentation.xml"]
            ?: throw IllegalArgumentException("Invalid PPTX: missing ppt/presentation.xml")
        val presRels = parseRels(entries["ppt/_rels/presentation.xml.rels"])

        val presDoc = ZipXmlUtils.parseXml(presBytes)
        val sldSz = ZipXmlUtils.descendantsByLocalName(presDoc.documentElement, "sldSz").firstOrNull()
        val slideWidthEmu = sldSz?.getAttribute("cx")?.toLongOrNull()?.takeIf { it > 0L } ?: 12192000L
        val slideHeightEmu = sldSz?.getAttribute("cy")?.toLongOrNull()?.takeIf { it > 0L } ?: 6858000L
        val sldIds = ZipXmlUtils.descendantsByLocalName(presDoc.documentElement, "sldId")

        val slides = ArrayList<SlideData>()
        for (sldId in sldIds) {
            val id = sldId.getAttribute("id").takeIf { it.isNotBlank() } ?: continue
            val rId = findRelIdAttribute(sldId) ?: continue
            val target = presRels[rId] ?: continue
            val slidePath = resolvePptPath("ppt/", target)
            val slideBytes = entries[slidePath] ?: continue

            val slideRelsPath = relsPathFor(slidePath)
            val slideRels = parseRels(entries[slideRelsPath])

            val (title, body) = parseSlideText(slideBytes)
            val images = extractSlideImages(slideBytes, slideRels, entries)
            val (bgHex, elements) = parseSlideVisuals(
                slideBytes = slideBytes,
                slideRels = slideRels,
                entries = entries,
                slideWidthEmu = slideWidthEmu,
                slideHeightEmu = slideHeightEmu,
            )

            val notesTarget = slideRels.values.firstOrNull { it.contains("notesSlides/") }
            val notesPath = notesTarget?.let { resolvePptPath(parentDir(slidePath), it) }
            val speakerNotes = notesPath?.let { entries[it] }?.let { parseNotesText(it) }.orEmpty()

            slides.add(
                SlideData(
                    slideId = id,
                    slidePath = slidePath,
                    notesPath = notesPath,
                    title = title,
                    bodyParagraphs = body,
                    speakerNotes = speakerNotes,
                    images = images,
                    backgroundHex = bgHex,
                    elements = elements,
                ),
            )
        }
        return PptxPresentation(
            slides = slides,
            slideWidthEmu = slideWidthEmu,
            slideHeightEmu = slideHeightEmu,
        )
    }

    /**
     * Non-destructively writes edited slide titles, body paragraphs, speaker notes,
     * and slide ordering/deletions back into the original PPTX archive.
     */
    fun save(originalBytes: ByteArray, edited: PptxPresentation): ByteArray {
        val entries = ZipXmlUtils.readZipEntries(ByteArrayInputStream(originalBytes))
        val updated = HashMap<String, ByteArray>()

        // 1. Update slide order / deletions in ppt/presentation.xml
        entries["ppt/presentation.xml"]?.let { presBytes ->
            val presDoc = ZipXmlUtils.parseXml(presBytes)
            val sldIdLst = ZipXmlUtils.descendantsByLocalName(presDoc.documentElement, "sldIdLst").firstOrNull()
            if (sldIdLst != null) {
                val existingById = HashMap<String, Element>()
                for (child in ZipXmlUtils.childElements(sldIdLst, "sldId")) {
                    val id = child.getAttribute("id")
                    if (id.isNotBlank()) existingById[id] = child
                }
                while (sldIdLst.firstChild != null) {
                    sldIdLst.removeChild(sldIdLst.firstChild)
                }
                for (slide in edited.slides) {
                    existingById[slide.slideId]?.let { sldIdLst.appendChild(it) }
                }
                updated["ppt/presentation.xml"] = ZipXmlUtils.serializeXml(presDoc)
            }
        }

        // 2. Update text frames in each slide XML and notes XML
        for (slide in edited.slides) {
            entries[slide.slidePath]?.let { slideBytes ->
                val slideDoc = ZipXmlUtils.parseXml(slideBytes)
                updateSlideText(slideDoc, slide.title, slide.bodyParagraphs)
                updated[slide.slidePath] = ZipXmlUtils.serializeXml(slideDoc)
            }
            val notesPath = slide.notesPath
            if (notesPath != null && entries.containsKey(notesPath)) {
                val notesDoc = ZipXmlUtils.parseXml(entries[notesPath]!!)
                updateNotesText(notesDoc, slide.speakerNotes)
                updated[notesPath] = ZipXmlUtils.serializeXml(notesDoc)
            } else if (slide.speakerNotes.isNotBlank()) {
                var idx = 1
                while (entries.containsKey("ppt/notesSlides/notesSlide$idx.xml") ||
                    updated.containsKey("ppt/notesSlides/notesSlide$idx.xml")
                ) {
                    idx++
                }
                val newNotesPath = "ppt/notesSlides/notesSlide$idx.xml"
                updated[newNotesPath] = buildNotesXml(slide.speakerNotes)

                val slideRelsPath = relsPathFor(slide.slidePath)
                val existingSlideRels = updated[slideRelsPath] ?: entries[slideRelsPath]
                updated[slideRelsPath] = addRelationshipEntry(
                    existingRelsBytes = existingSlideRels,
                    type = NOTES_REL_TYPE,
                    target = "../notesSlides/notesSlide$idx.xml",
                )

                val notesRelsPath = relsPathFor(newNotesPath)
                val slideFile = slide.slidePath.substringAfterLast('/')
                updated[notesRelsPath] = addRelationshipEntry(
                    existingRelsBytes = null,
                    type = SLIDE_REL_TYPE,
                    target = "../slides/$slideFile",
                )
            }
        }

        return ZipXmlUtils.writeZipWithUpdates(
            originalZipBytes = originalBytes,
            updatedEntries = updated,
        )
    }

    private fun parseSlideText(slideBytes: ByteArray): Pair<String, List<String>> {
        val doc = ZipXmlUtils.parseXml(slideBytes)
        val shapes = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "sp")
        var title = ""
        val body = ArrayList<String>()

        for (sp in shapes) {
            val phType = ZipXmlUtils.descendantsByLocalName(sp, "ph")
                .firstOrNull()
                ?.let { ZipXmlUtils.attrByLocalName(it, "type") }
                .orEmpty()
            val txBody = ZipXmlUtils.firstChildElement(sp, "txBody") ?: continue
            val paragraphs = ZipXmlUtils.childElements(txBody, "p").map { p ->
                ZipXmlUtils.descendantsByLocalName(p, "t").joinToString("") { it.textContent.orEmpty() }
            }.filter { it.isNotBlank() }

            if (paragraphs.isEmpty()) continue
            if ((phType == "title" || phType == "ctrTitle") && title.isEmpty()) {
                title = paragraphs.joinToString(" ")
            } else if (phType != "sldNum" && phType != "ftr" && phType != "dt") {
                if (title.isEmpty() && body.isEmpty()) {
                    title = paragraphs.first()
                    body.addAll(paragraphs.drop(1))
                } else {
                    body.addAll(paragraphs)
                }
            }
        }
        return title to body
    }

    private fun updateSlideText(doc: Document, newTitle: String, newBody: List<String>) {
        val shapes = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "sp")
        var titleShape: Element? = null
        var bodyShape: Element? = null

        for (sp in shapes) {
            val phType = ZipXmlUtils.descendantsByLocalName(sp, "ph")
                .firstOrNull()
                ?.let { ZipXmlUtils.attrByLocalName(it, "type") }
                .orEmpty()
            val txBody = ZipXmlUtils.firstChildElement(sp, "txBody") ?: continue
            if ((phType == "title" || phType == "ctrTitle") && titleShape == null) {
                titleShape = txBody
            } else if (phType != "sldNum" && phType != "ftr" && phType != "dt" && bodyShape == null) {
                bodyShape = txBody
            }
        }
        if (titleShape == null && bodyShape != null) {
            titleShape = bodyShape
            bodyShape = null
        }

        if (titleShape != null && bodyShape != null) {
            replaceTxBodyParagraphs(doc, titleShape, listOf(newTitle))
            replaceTxBodyParagraphs(doc, bodyShape, newBody)
        } else if (titleShape != null) {
            replaceTxBodyParagraphs(doc, titleShape, listOf(newTitle))
            if (newBody.isNotEmpty()) {
                val spTree = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "spTree").firstOrNull()
                if (spTree != null) {
                    val createdTxBody = appendBodyShape(doc, spTree)
                    replaceTxBodyParagraphs(doc, createdTxBody, newBody)
                }
            }
        }
    }

    private fun appendBodyShape(doc: Document, spTree: Element): Element {
        val sp = doc.createElementNS(P_NS, "p:sp")
        val nvSpPr = doc.createElementNS(P_NS, "p:nvSpPr")
        val cNvPr = doc.createElementNS(P_NS, "p:cNvPr")
        val nextId = (ZipXmlUtils.descendantsByLocalName(spTree, "cNvPr").size + 100).toString()
        cNvPr.setAttribute("id", nextId)
        cNvPr.setAttribute("name", "Content Placeholder $nextId")
        val cNvSpPr = doc.createElementNS(P_NS, "p:cNvSpPr")
        val nvPr = doc.createElementNS(P_NS, "p:nvPr")
        val ph = doc.createElementNS(P_NS, "p:ph")
        ph.setAttribute("type", "body")
        nvPr.appendChild(ph)
        nvSpPr.appendChild(cNvPr)
        nvSpPr.appendChild(cNvSpPr)
        nvSpPr.appendChild(nvPr)

        val spPr = doc.createElementNS(P_NS, "p:spPr")
        val txBody = doc.createElementNS(P_NS, "p:txBody")
        txBody.appendChild(doc.createElementNS(A_NS, "a:bodyPr"))
        txBody.appendChild(doc.createElementNS(A_NS, "a:lstStyle"))

        sp.appendChild(nvSpPr)
        sp.appendChild(spPr)
        sp.appendChild(txBody)
        spTree.appendChild(sp)
        return txBody
    }

    private fun buildNotesXml(notes: String): ByteArray {
        val lines = notes.split("\n").ifEmpty { listOf("") }
        val paragraphs = lines.joinToString("") { line ->
            "<a:p><a:r><a:t>${ZipXmlUtils.escapeXml(line)}</a:t></a:r></a:p>"
        }
        val xml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:notes xmlns:a="$A_NS" xmlns:r="$R_NS" xmlns:p="$P_NS">
  <p:cSld>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr/>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="2" name="Notes Placeholder"/><p:cNvSpPr/><p:nvPr><p:ph type="body"/></p:nvPr></p:nvSpPr>
        <p:spPr/>
        <p:txBody><a:bodyPr/><a:lstStyle/>$paragraphs</p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
</p:notes>"""
        return xml.toByteArray(Charsets.UTF_8)
    }

    private fun addRelationshipEntry(
        existingRelsBytes: ByteArray?,
        type: String,
        target: String,
    ): ByteArray {
        if (existingRelsBytes == null) {
            val xml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="$RELS_NS">
  <Relationship Id="rId1" Type="${ZipXmlUtils.escapeXml(type)}" Target="${ZipXmlUtils.escapeXml(target)}"/>
</Relationships>"""
            return xml.toByteArray(Charsets.UTF_8)
        }
        val doc = ZipXmlUtils.parseXml(existingRelsBytes)
        val root = doc.documentElement
        val existingIds = ZipXmlUtils.descendantsByLocalName(root, "Relationship")
            .mapNotNull { ZipXmlUtils.attrByLocalName(it, "Id") }
            .toSet()
        var idx = 1
        while ("rId$idx" in existingIds) idx++
        val rel = doc.createElementNS(RELS_NS, "Relationship")
        rel.setAttribute("Id", "rId$idx")
        rel.setAttribute("Type", type)
        rel.setAttribute("Target", target)
        root.appendChild(rel)
        return ZipXmlUtils.serializeXml(doc)
    }

    private fun parseNotesText(notesBytes: ByteArray): String {
        val doc = ZipXmlUtils.parseXml(notesBytes)
        val shapes = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "sp")
        for (sp in shapes) {
            val phType = ZipXmlUtils.descendantsByLocalName(sp, "ph")
                .firstOrNull()
                ?.let { ZipXmlUtils.attrByLocalName(it, "type") }
            if (phType == "body") {
                val txBody = ZipXmlUtils.firstChildElement(sp, "txBody") ?: continue
                return ZipXmlUtils.childElements(txBody, "p").joinToString("\n") { p ->
                    ZipXmlUtils.descendantsByLocalName(p, "t").joinToString("") { it.textContent.orEmpty() }
                }.trim()
            }
        }
        return ""
    }

    private fun updateNotesText(doc: Document, notes: String) {
        val shapes = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "sp")
        val targetTxBody = shapes.firstNotNullOfOrNull { sp ->
            val phType = ZipXmlUtils.descendantsByLocalName(sp, "ph")
                .firstOrNull()
                ?.let { ZipXmlUtils.attrByLocalName(it, "type") }
            if (phType == "body") ZipXmlUtils.firstChildElement(sp, "txBody") else null
        } ?: return
        replaceTxBodyParagraphs(doc, targetTxBody, notes.split("\n"))
    }

    private fun replaceTxBodyParagraphs(doc: Document, txBody: Element, lines: List<String>) {
        // Keep bodyPr and lstStyle, replace a:p children
        val existingPs = ZipXmlUtils.childElements(txBody, "p")
        val templateRPr = existingPs.firstOrNull()
            ?.let { ZipXmlUtils.descendantsByLocalName(it, "rPr").firstOrNull() }
            ?.cloneNode(true)
        for (p in existingPs) {
            txBody.removeChild(p)
        }
        val safeLines = if (lines.isEmpty()) listOf("") else lines
        for (line in safeLines) {
            val p = doc.createElementNS(A_NS, "a:p")
            val r = doc.createElementNS(A_NS, "a:r")
            if (templateRPr != null) {
                r.appendChild(templateRPr.cloneNode(true))
            }
            val t = doc.createElementNS(A_NS, "a:t")
            t.textContent = line
            r.appendChild(t)
            p.appendChild(r)
            txBody.appendChild(p)
        }
    }

    private fun extractSlideImages(
        slideBytes: ByteArray,
        slideRels: Map<String, String>,
        entries: Map<String, ByteArray>,
    ): List<ByteArray> {
        val doc = ZipXmlUtils.parseXml(slideBytes)
        val blips = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "blip")
        val images = ArrayList<ByteArray>()
        for (blip in blips) {
            val rId = ZipXmlUtils.attrByLocalName(blip, "embed") ?: continue
            val target = slideRels[rId] ?: continue
            val path = resolvePptPath("ppt/slides/", target)
            entries[path]?.let { images.add(it) }
        }
        return images
    }

    private fun findRelIdAttribute(element: Element): String? {
        val attrs = element.attributes
        for (i in 0 until attrs.length) {
            val attr = attrs.item(i)
            val ns = attr.namespaceURI.orEmpty()
            val local = attr.localName ?: attr.nodeName.substringAfter(':')
            if (local == "id" && (ns.contains("relationships") || attr.nodeName.startsWith("r:"))) {
                return attr.nodeValue
            }
        }
        return null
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

    private fun relsPathFor(entryPath: String): String {
        val dir = parentDir(entryPath)
        val file = entryPath.substringAfterLast('/')
        return "${dir}_rels/$file.rels"
    }

    private fun parentDir(path: String): String {
        val idx = path.lastIndexOf('/')
        return if (idx >= 0) path.substring(0, idx + 1) else ""
    }

    private fun resolvePptPath(baseDir: String, relative: String): String {
        if (relative.startsWith("/")) return relative.removePrefix("/")
        val segments = (baseDir + relative).split('/').filter { it.isNotEmpty() }
        val stack = ArrayDeque<String>()
        for (seg in segments) {
            when (seg) {
                "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeLast()
                else -> stack.addLast(seg)
            }
        }
        return stack.joinToString("/")
    }

    private fun parseSlideVisuals(
        slideBytes: ByteArray,
        slideRels: Map<String, String>,
        entries: Map<String, ByteArray>,
        slideWidthEmu: Long,
        slideHeightEmu: Long,
    ): Pair<String?, List<PptxElement>> {
        val doc = ZipXmlUtils.parseXml(slideBytes)
        val bgHex = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "bg")
            .firstOrNull()
            ?.let { bg -> ZipXmlUtils.descendantsByLocalName(bg, "srgbClr").firstOrNull() }
            ?.getAttribute("val")
            ?.takeIf { it.isNotBlank() }

        val spTree = ZipXmlUtils.descendantsByLocalName(doc.documentElement, "spTree").firstOrNull()
            ?: return bgHex to emptyList()

        val elements = ArrayList<PptxElement>()
        for (child in ZipXmlUtils.childElements(spTree)) {
            when (child.localName ?: child.nodeName.substringAfter(':')) {
                "sp" -> {
                    val phType = ZipXmlUtils.descendantsByLocalName(child, "ph").firstOrNull()
                        ?.getAttribute("type")
                        .orEmpty()
                    val spPr = ZipXmlUtils.firstChildElement(child, "spPr")
                    val bounds = parseXfrmBounds(spPr, slideWidthEmu, slideHeightEmu)
                        ?: defaultPlaceholderBounds(phType)
                        ?: continue

                    val fillHex = spPr?.let { ZipXmlUtils.firstChildElement(it, "solidFill") }
                        ?.let { ZipXmlUtils.descendantsByLocalName(it, "srgbClr").firstOrNull() }
                        ?.getAttribute("val")
                        ?.takeIf { it.isNotBlank() }
                    val ln = spPr?.let { ZipXmlUtils.firstChildElement(it, "ln") }
                    val borderHex = ln?.let { ZipXmlUtils.firstChildElement(it, "solidFill") }
                        ?.let { ZipXmlUtils.descendantsByLocalName(it, "srgbClr").firstOrNull() }
                        ?.getAttribute("val")
                        ?.takeIf { it.isNotBlank() }
                    val borderWidthPt = ln?.getAttribute("w")?.toFloatOrNull()?.div(12700f)?.coerceIn(0.5f, 6f) ?: 1f
                    val isRoundRect = spPr?.let { ZipXmlUtils.firstChildElement(it, "prstGeom") }
                        ?.getAttribute("prst")
                        ?.contains("round", ignoreCase = true) == true

                    val paragraphs = parseShapeParagraphs(child, phType)
                    if (paragraphs.isNotEmpty() || fillHex != null || borderHex != null) {
                        elements.add(
                            PptxElement.ShapeBox(
                                xNorm = bounds[0],
                                yNorm = bounds[1],
                                wNorm = bounds[2],
                                hNorm = bounds[3],
                                fillHex = fillHex,
                                borderHex = borderHex,
                                borderWidthPt = borderWidthPt,
                                paragraphs = paragraphs,
                                isRoundRect = isRoundRect,
                            ),
                        )
                    }
                }
                "pic" -> {
                    val spPr = ZipXmlUtils.firstChildElement(child, "spPr")
                    val bounds = parseXfrmBounds(spPr, slideWidthEmu, slideHeightEmu) ?: continue
                    val blip = ZipXmlUtils.descendantsByLocalName(child, "blip").firstOrNull() ?: continue
                    val relId = ZipXmlUtils.attrByLocalName(blip, "embed") ?: continue
                    val target = slideRels[relId] ?: continue
                    val mediaPath = resolvePptPath("ppt/slides/", target)
                    val imgBytes = entries[mediaPath] ?: continue
                    elements.add(
                        PptxElement.PictureBox(
                            xNorm = bounds[0],
                            yNorm = bounds[1],
                            wNorm = bounds[2],
                            hNorm = bounds[3],
                            bytes = imgBytes,
                        ),
                    )
                }
            }
        }
        return bgHex to elements
    }

    private fun parseXfrmBounds(spPr: Element?, slideWidthEmu: Long, slideHeightEmu: Long): FloatArray? {
        val xfrm = spPr?.let { ZipXmlUtils.firstChildElement(it, "xfrm") } ?: return null
        val off = ZipXmlUtils.firstChildElement(xfrm, "off") ?: return null
        val ext = ZipXmlUtils.firstChildElement(xfrm, "ext") ?: return null
        val x = off.getAttribute("x").toFloatOrNull() ?: return null
        val y = off.getAttribute("y").toFloatOrNull() ?: return null
        val w = ext.getAttribute("cx").toFloatOrNull() ?: return null
        val h = ext.getAttribute("cy").toFloatOrNull() ?: return null
        val sw = slideWidthEmu.coerceAtLeast(1L).toFloat()
        val sh = slideHeightEmu.coerceAtLeast(1L).toFloat()
        return floatArrayOf(
            (x / sw).coerceIn(0f, 1f),
            (y / sh).coerceIn(0f, 1f),
            (w / sw).coerceIn(0.02f, 1f),
            (h / sh).coerceIn(0.02f, 1f),
        )
    }

    private fun defaultPlaceholderBounds(phType: String): FloatArray? = when {
        phType.equals("title", ignoreCase = true) || phType.equals("ctrTitle", ignoreCase = true) ->
            floatArrayOf(0.07f, 0.08f, 0.86f, 0.16f)
        phType.equals("subTitle", ignoreCase = true) ->
            floatArrayOf(0.12f, 0.30f, 0.76f, 0.18f)
        phType.isBlank() || phType.equals("body", ignoreCase = true) ->
            floatArrayOf(0.07f, 0.27f, 0.86f, 0.62f)
        else -> null
    }

    private fun parseShapeParagraphs(shapeEl: Element, phType: String): List<PptxParagraph> {
        val txBody = ZipXmlUtils.firstChildElement(shapeEl, "txBody") ?: return emptyList()
        val isTitle = phType.equals("title", ignoreCase = true) || phType.equals("ctrTitle", ignoreCase = true)
        val out = ArrayList<PptxParagraph>()
        for (p in ZipXmlUtils.childElements(txBody, "p")) {
            val pPr = ZipXmlUtils.firstChildElement(p, "pPr")
            val algn = pPr?.getAttribute("algn")?.lowercase()
            val align = when (algn) {
                "ctr" -> PptxTextAlign.CENTER
                "r" -> PptxTextAlign.RIGHT
                else -> if (phType.equals("ctrTitle", ignoreCase = true)) PptxTextAlign.CENTER else PptxTextAlign.LEFT
            }
            val hasBullet = pPr != null && (
                ZipXmlUtils.firstChildElement(pPr, "buChar") != null ||
                    ZipXmlUtils.firstChildElement(pPr, "buAutoNum") != null
                ) && ZipXmlUtils.firstChildElement(pPr, "buNone") == null

            val runs = ArrayList<PptxRun>()
            for (r in ZipXmlUtils.childElements(p, "r")) {
                val t = ZipXmlUtils.firstChildElement(r, "t")?.textContent.orEmpty()
                if (t.isEmpty()) continue
                val rPr = ZipXmlUtils.firstChildElement(r, "rPr")
                val sz = rPr?.getAttribute("sz")?.toFloatOrNull()?.div(100f)
                    ?: if (isTitle) 28f else null
                val bold = rPr?.getAttribute("b") == "1" || isTitle
                val italic = rPr?.getAttribute("i") == "1"
                val underline = rPr?.getAttribute("u")?.let { it != "none" } == true
                val colorHex = rPr?.let { ZipXmlUtils.firstChildElement(it, "solidFill") }
                    ?.let { ZipXmlUtils.descendantsByLocalName(it, "srgbClr").firstOrNull() }
                    ?.getAttribute("val")
                    ?.takeIf { it.isNotBlank() }
                runs.add(PptxRun(text = t, isBold = bold, isItalic = italic, isUnderline = underline, fontSizePt = sz, colorHex = colorHex))
            }
            if (runs.isNotEmpty()) {
                out.add(PptxParagraph(runs = runs, align = align, isBullet = hasBullet))
            }
        }
        return out
    }
}
