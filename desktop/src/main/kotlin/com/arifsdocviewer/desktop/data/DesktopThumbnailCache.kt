package com.arifsdocviewer.desktop.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import java.io.File
import java.util.Collections

/**
 * In-memory LRU thumbnail cache for Desktop PDF files (renders page 1 at thumbnail DPI).
 */
object DesktopThumbnailCache {
    private const val MAX_ENTRIES = 80
    private val cache: MutableMap<String, ImageBitmap> = Collections.synchronizedMap(
        object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
                size > MAX_ENTRIES
        },
    )

    fun invalidate(path: String) {
        val prefix = "$path:"
        synchronized(cache) {
            val it = cache.keys.iterator()
            while (it.hasNext()) {
                val k = it.next()
                if (k == path || k.startsWith(prefix)) {
                    it.remove()
                }
            }
        }
    }

    suspend fun getOrRenderPdfPage1(file: File): ImageBitmap? {
        val key = "${file.absolutePath}:${file.lastModified()}"
        cache[key]?.let { return it }
        if (!file.exists() || !file.isFile) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                PDDocument.load(file).use { doc ->
                    if (doc.numberOfPages <= 0) return@use null
                    val bmp = PDFRenderer(doc).renderImageWithDPI(0, 48f, ImageType.RGB)
                    bmp.toComposeImageBitmap().also { cache[key] = it }
                }
            }.getOrNull()
        }
    }
}
