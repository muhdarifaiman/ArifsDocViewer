package com.arifsdocviewer.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections

/**
 * Lightweight, thread-safe in-memory Page-1 PDF thumbnail cache.
 * Renders directly from ParcelFileDescriptor (zero temp-file copies) on Dispatchers.IO.
 */
object PdfThumbnailCache {

    private const val MAX_ENTRIES = 48

    private val cache = object : LruCache<String, Bitmap>(MAX_ENTRIES) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }

    // Track keys that failed (e.g., encrypted or corrupted PDFs) so we don't repeatedly re-open them
    private val failedKeys = Collections.synchronizedSet(HashSet<String>())

    fun getCached(cacheKey: String): Bitmap? = synchronized(cache) { cache.get(cacheKey) }

    fun invalidate(uriString: String) {
        synchronized(cache) {
            val snapshot = cache.snapshot().keys.filter { it.startsWith("$uriString|") }
            snapshot.forEach { cache.remove(it) }
        }
        synchronized(failedKeys) {
            failedKeys.removeAll { it.startsWith("$uriString|") }
        }
    }

    fun clearAll() {
        synchronized(cache) { cache.evictAll() }
        synchronized(failedKeys) { failedKeys.clear() }
    }

    suspend fun loadFirstPageThumbnail(
        context: Context,
        uriString: String,
        cacheKey: String,
        targetWidthPx: Int = 320,
    ): Bitmap? {
        getCached(cacheKey)?.let { return it }
        if (cacheKey in failedKeys) return null

        return withContext(Dispatchers.IO) {
            getCached(cacheKey)?.let { return@withContext it }
            val rendered = renderPageZero(context, Uri.parse(uriString), targetWidthPx)
            if (rendered != null) {
                synchronized(cache) { cache.put(cacheKey, rendered) }
            } else {
                failedKeys.add(cacheKey)
            }
            rendered
        }
    }

    private fun renderPageZero(
        context: Context,
        uri: Uri,
        targetWidthPx: Int,
    ): Bitmap? {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        return try {
            pfd = if (uri.scheme == "file") {
                val path = uri.path ?: return null
                val file = File(path)
                if (!file.exists()) return null
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                try {
                    context.contentResolver.openFileDescriptor(uri, "r")
                } catch (_: SecurityException) {
                    SafFileHelper.resolveAccessibleFallbackFile(uri)?.let { file ->
                        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    }
                } ?: return null
            }
            renderer = PdfRenderer(pfd)
            if (renderer.pageCount <= 0) return null
            renderer.openPage(0).use { page ->
                val safeW = page.width.coerceAtLeast(1)
                val safeH = page.height.coerceAtLeast(1)
                val outW = targetWidthPx.coerceIn(160, 480)
                val outH = ((outW.toFloat() / safeW) * safeH).toInt().coerceIn(160, 720)
                val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }
}
