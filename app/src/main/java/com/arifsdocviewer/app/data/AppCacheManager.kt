package com.arifsdocviewer.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class CacheStats(
    val diskBytes: Long,
    val fileCount: Int,
)

/**
 * Manages ArifsDocViewer's temporary disk cache (docs/, shared/, OCR/thumb temp files)
 * and in-memory thumbnail LruCaches.
 */
object AppCacheManager {

    private const val DEFAULT_MAX_AGE_MS = 24L * 60L * 60L * 1000L // 24 hours

    /**
     * Automatically deletes stale temp & shared files older than [maxAgeMs] on app launch.
     */
    suspend fun pruneStaleCache(
        context: Context,
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS,
    ): Int = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - maxAgeMs
        var deletedCount = 0
        runCatching {
            for (file in collectManagedCacheFiles(context.cacheDir)) {
                if (file.lastModified() in 1L until cutoff) {
                    if (file.delete()) deletedCount++
                }
            }
        }
        deletedCount
    }

    /**
     * Calculates current disk cache usage for Settings -> Storage & Cache.
     */
    suspend fun computeCacheStats(context: Context): CacheStats = withContext(Dispatchers.IO) {
        var bytes = 0L
        var count = 0
        runCatching {
            for (file in collectManagedCacheFiles(context.cacheDir)) {
                bytes += file.length().coerceAtLeast(0L)
                count++
            }
        }
        CacheStats(diskBytes = bytes, fileCount = count)
    }

    /**
     * Clears all managed disk cache files and evicts in-memory PDF/Image thumbnail caches.
     * Returns total bytes freed from disk.
     */
    suspend fun clearAllCache(context: Context): Long = withContext(Dispatchers.IO) {
        var freedBytes = 0L
        runCatching {
            for (file in collectManagedCacheFiles(context.cacheDir)) {
                val len = file.length().coerceAtLeast(0L)
                if (file.delete()) {
                    freedBytes += len
                }
            }
        }
        PdfThumbnailCache.clearAll()
        ImageThumbnailCache.clearAll()
        freedBytes
    }

    private fun collectManagedCacheFiles(cacheDir: File): List<File> {
        val results = ArrayList<File>()
        listOf("docs", "shared").forEach { sub ->
            val dir = File(cacheDir, sub)
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { child ->
                    if (child.isFile) results.add(child)
                }
            }
        }
        cacheDir.listFiles()?.forEach { child ->
            if (child.isFile && (child.name.startsWith("ocr_src_") || child.name.startsWith("thumb_"))) {
                results.add(child)
            }
        }
        return results
    }
}
