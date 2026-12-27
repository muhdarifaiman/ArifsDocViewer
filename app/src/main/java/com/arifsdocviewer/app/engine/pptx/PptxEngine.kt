package com.arifsdocviewer.app.engine.pptx

import com.arifsdocviewer.app.engine.ooxml.ZipXmlUtils
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.InputStream

data class SlideData(
    val slideId: String,
    val slidePath: String,
    val notesPath: String?,
    val title: String,
    val bodyParagraphs: List<String>,
    val speakerNotes: String,
    val images: List<ByteArray> = emptyList(),
)

data class PptxPresentation(
    val slides: List<SlideData>,
)

object PptxEngine {
    private const val A_NS = "http://schemas.openxmlformats.org/drawingml/2006/main"

    fun parse(bytes: ByteArray): PptxPresentation = parse(ByteArrayInputStream(bytes))

    fun parse(inputStream: InputStream): PptxPresentation {
        val entries = ZipXmlUtils.readZipEntries(inputStream)
        val presBytes = entries["ppt/presentation.xml"] ?: return PptxPresentation(emptyList())
        val presRels = parseRels(entries["ppt/_rels/presentation.xml.rels"])

        val presDoc = ZipXmlUtils.parseXml(presBytes)
        val sldIds = ZipXmlUtils.descendantsByLocalName(presDoc.documentElement, "sldId")

        val slides = ArrayList<SlideData>()
        for (sldId in sldIds) {
            val id = ZipXmlUtils.attrByLocalName(sldId, "id") ?: continue
            val rId = ZipXmlUtils.attrByLocalName(sldId, "id")?.let {
                // r:id attribute vs numeric id attribute
                findRelIdAttribute(sldId)
            } ?: continue
            val target = presRels[rId] ?: continue
            val slidePath = resolvePptPath("ppt/", target)
            val slideBytes = entries[slidePath] ?: continue

            val slideRelsPath = relsPathFor(slidePath)
            val slideRels = parseRels(entries[slideRelsPath])

            val (title, body) = parseSlideText(slideBytes)
            val images = extractSlideImages(slideBytes, slideRels, entries)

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
                ),
            )
        }
        return PptxPresentation(slides = slides)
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
            replaceTxBodyParagraphs(doc, titleShape, listOf(newTitle) + newBody)
        }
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
}
