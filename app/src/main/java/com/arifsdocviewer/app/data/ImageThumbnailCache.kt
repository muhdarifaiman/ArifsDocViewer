package com.arifsdocviewer.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections

/**
 * Lightweight thread-safe in-memory thumbnail cache for images picked in JPG-to-PDF.
 * Decodes memory-efficient downsampled Bitmaps on Dispatchers.IO.
 */
object ImageThumbnailCache {

    private const val MAX_ENTRIES = 48

    private val cache = object : LruCache<String, Bitmap>(MAX_ENTRIES) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }

    private val failedKeys = Collections.synchronizedSet(HashSet<String>())

    fun getCached(uriString: String): Bitmap? = synchronized(cache) { cache.get(uriString) }

    fun clearAll() {
        synchronized(cache) { cache.evictAll() }
        synchronized(failedKeys) { failedKeys.clear() }
    }

    suspend fun loadThumbnail(
        context: Context,
        uriString: String,
        targetWidthPx: Int = 320,
    ): Bitmap? {
        getCached(uriString)?.let { return it }
        if (uriString in failedKeys) return null

        return withContext(Dispatchers.IO) {
            getCached(uriString)?.let { return@withContext it }
            val decoded = decodeDownsampled(context, Uri.parse(uriString), targetWidthPx)
            if (decoded != null) {
                synchronized(cache) { cache.put(uriString, decoded) }
            } else {
                failedKeys.add(uriString)
            }
            decoded
        }
    }

    private fun decodeDownsampled(
        context: Context,
        uri: Uri,
        targetWidthPx: Int,
    ): Bitmap? = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return@runCatching null

        var sample = 1
        val target = targetWidthPx.coerceIn(160, 480)
        while ((srcW / (sample * 2)) >= target && (srcH / (sample * 2)) >= target) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        openStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }.getOrNull()

    private fun openStream(context: Context, uri: Uri) =
        if (uri.scheme == "file") {
            uri.path?.let { File(it) }?.takeIf { it.exists() }?.inputStream()
        } else {
            try {
                context.contentResolver.openInputStream(uri)
            } catch (_: SecurityException) {
                SafFileHelper.resolveAccessibleFallbackFile(uri)?.inputStream()
            }
        }
}
