package com.arifsdocviewer.app.engine.ooxml

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

internal object ZipXmlUtils {

    fun readZipEntries(inputStream: InputStream): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (entries.isEmpty()) {
            throw IllegalArgumentException("File is empty or not a valid ZIP archive.")
        }
        return entries
    }

    fun writeZipWithUpdates(
        originalZipBytes: ByteArray,
        updatedEntries: Map<String, ByteArray>,
        removedEntries: Set<String> = emptySet(),
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val written = HashSet<String>()
        ZipOutputStream(output).use { zos ->
            ZipInputStream(ByteArrayInputStream(originalZipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory && name !in removedEntries) {
                        val content = updatedEntries[name] ?: zis.readBytes()
                        zos.putNextEntry(ZipEntry(name))
                        zos.write(content)
                        zos.closeEntry()
                        written.add(name)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            // Write any brand-new entries not present in the original archive
            for ((name, bytes) in updatedEntries) {
                if (name !in written && name !in removedEntries) {
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }
        }
        return output.toByteArray()
    }

    fun parseXml(bytes: ByteArray): Document {
        val prefix = String(bytes, 0, bytes.size.coerceAtMost(8192), Charsets.UTF_8)
        if (prefix.contains("<!DOCTYPE", ignoreCase = true) || prefix.contains("<!ENTITY", ignoreCase = true)) {
            throw IllegalArgumentException("XML DOCTYPE and ENTITY declarations are not permitted.")
        }
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { isXIncludeAware = false }
            runCatching { isExpandEntityReferences = false }
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    fun serializeXml(doc: Document): ByteArray {
        val transformer = TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
            setOutputProperty(OutputKeys.INDENT, "no")
        }
        val out = ByteArrayOutputStream()
        transformer.transform(DOMSource(doc), StreamResult(out))
        return out.toByteArray()
    }

    fun childElements(parent: Node, localName: String? = null): List<Element> {
        val result = ArrayList<Element>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element) {
                val nodeLocal = node.localName ?: node.nodeName.substringAfter(':')
                if (localName == null || nodeLocal == localName) {
                    result.add(node)
                }
            }
        }
        return result
    }

    fun firstChildElement(parent: Node, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element) {
                val nodeLocal = node.localName ?: node.nodeName.substringAfter(':')
                if (nodeLocal == localName) return node
            }
        }
        return null
    }

    fun descendantsByLocalName(parent: Element, localName: String): List<Element> {
        val result = ArrayList<Element>()
        val list = parent.getElementsByTagNameNS("*", localName)
        for (i in 0 until list.length) {
            val node = list.item(i)
            if (node is Element) result.add(node)
        }
        return result
    }

    fun attrByLocalName(element: Element, localName: String): String? {
        val attrs = element.attributes
        for (i in 0 until attrs.length) {
            val attr = attrs.item(i)
            val attrLocal = attr.localName ?: attr.nodeName.substringAfter(':')
            if (attrLocal == localName) return attr.nodeValue
        }
        return null
    }

    fun escapeXml(text: String): String = buildString(text.length) {
        for (c in text) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(c)
            }
        }
    }

    fun resolveOoxmlPath(baseDir: String, relative: String): String {
        val normalizedBase = if (baseDir.isEmpty() || baseDir.endsWith("/")) baseDir else "$baseDir/"
        val raw = if (relative.startsWith("/")) relative.removePrefix("/") else normalizedBase + relative
        val segments = raw.split('/').filter { it.isNotEmpty() }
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
