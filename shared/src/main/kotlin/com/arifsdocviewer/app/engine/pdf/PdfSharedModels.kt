package com.arifsdocviewer.app.engine.pdf

import java.util.UUID

data class PageOperation(
    val originalIndex: Int, // 0-indexed
    val extraRotationDegrees: Int = 0, // 0, 90, 180, 270
)

enum class CompressionLevel(
    val label: String,
    val description: String,
    val jpegQuality: Float,
    val maxImageDimension: Int,
) {
    LOW("Light Compression", "Best visual quality, smaller savings", 0.82f, 2000),
    MEDIUM("Balanced", "Good quality & noticeable size reduction", 0.60f, 1400),
    HIGH("Strong Compression", "Smallest file size for sharing", 0.38f, 960),
}

enum class PageSizeOption(val label: String) {
    A4("A4 Portrait"),
    LETTER("US Letter"),
    FIT_IMAGE("Fit to Image"),
}

enum class ImageMarginOption(val label: String, val marginPoints: Float) {
    NONE("No Margin", 0f),
    NORMAL("Normal Margin", 24f),
}

enum class WatermarkPosition(val label: String) {
    DIAGONAL_CENTER("Center"),
    TILED("Tiled Grid"),
    TOP_HEADER("Top"),
    BOTTOM_FOOTER("Bottom"),
}

data class WatermarkConfig(
    val text: String = "CONFIDENTIAL",
    val colorArgb: Int = 0xFF505A6E.toInt(),
    val opacity: Float = 0.25f,
    val rotationDegrees: Float = 38f,
    val fontSizeScale: Float = 1.0f,
    val position: WatermarkPosition = WatermarkPosition.DIAGONAL_CENTER,
    val addPageNumbers: Boolean = true,
)

data class CompressionResult(
    val bytes: ByteArray,
    val originalSizeBytes: Int,
    val compressedSizeBytes: Int,
    val imagesRecompressed: Int,
)

enum class PdfShapeType(val label: String) {
    RECTANGLE("Box"),
    ARROW("Arrow"),
    REDACT_BOX("Redact"),
}

enum class PdfFontFamily(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono"),
}

enum class PdfTextAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
}

sealed class PdfAnnotation {
    abstract val id: String
    abstract val pageIndex: Int

    data class InkStroke(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val points: List<Pair<Float, Float>>, // normalized 0..1 (x, y from top-left)
        val colorArgb: Int,
        val strokeWidthNorm: Float = 0.005f,
        val isHighlighter: Boolean = false,
        val alpha: Float = if (isHighlighter) 0.35f else 1f,
    ) : PdfAnnotation()

    data class TextNote(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val xNorm: Float, // top-left X of text box (0..1)
        val yNorm: Float, // top-left Y of text box (0..1)
        val widthNorm: Float = 0.46f,
        val text: String,
        val colorArgb: Int,
        val fontSizePt: Float = 14f,
        val fontFamily: PdfFontFamily = PdfFontFamily.SANS,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val hasBackground: Boolean = true,
        val textAlignment: PdfTextAlignment = PdfTextAlignment.LEFT,
    ) : PdfAnnotation()

    data class ShapeItem(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val startXNorm: Float,
        val startYNorm: Float,
        val endXNorm: Float,
        val endYNorm: Float,
        val shapeType: PdfShapeType,
        val colorArgb: Int,
        val strokeWidthNorm: Float = 0.004f,
        val alpha: Float = 1f,
    ) : PdfAnnotation()

    data class SignatureStamp(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val xNorm: Float,
        val yNorm: Float,
        val widthNorm: Float = 0.34f,
        val heightNorm: Float = 0.12f,
        val strokes: List<List<Pair<Float, Float>>>, // each stroke in 0..1 box coords
        val colorArgb: Int = 0xFF0F172A.toInt(),
        val strokeWidthNorm: Float = 0.0032f,
    ) : PdfAnnotation()

    data class ImageStamp(
        override val id: String = UUID.randomUUID().toString(),
        override val pageIndex: Int,
        val xNorm: Float,
        val yNorm: Float,
        val widthNorm: Float = 0.36f,
        val heightNorm: Float = 0.24f,
        val imageBytes: ByteArray,
    ) : PdfAnnotation() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ImageStamp) return false
            return id == other.id &&
                pageIndex == other.pageIndex &&
                xNorm == other.xNorm &&
                yNorm == other.yNorm &&
                widthNorm == other.widthNorm &&
                heightNorm == other.heightNorm &&
                imageBytes.contentEquals(other.imageBytes)
        }

        override fun hashCode(): Int {
            var result = id.hashCode()
            result = 31 * result + pageIndex
            result = 31 * result + xNorm.hashCode()
            result = 31 * result + yNorm.hashCode()
            result = 31 * result + widthNorm.hashCode()
            result = 31 * result + heightNorm.hashCode()
            result = 31 * result + imageBytes.contentHashCode()
            return result
        }
    }
}

data class PageVisualTransform(
    val visualWidth: Float,
    val visualHeight: Float,
    val a: Float,
    val b: Float,
    val c: Float,
    val d: Float,
    val e: Float,
    val f: Float,
) {
    fun transformPoint(vx: Float, vy: Float): Pair<Float, Float> {
        val px = a * vx + c * vy + e
        val py = b * vx + d * vy + f
        return px to py
    }
}

object PdfAnnotationUtils {

    fun encodeSignatureStrokes(strokes: List<List<Pair<Float, Float>>>): String =
        strokes.filter { it.size >= 2 }.joinToString(";") { stroke ->
            stroke.joinToString(",") { (x, y) -> "$x:$y" }
        }

    fun decodeSignatureStrokes(encoded: String?): List<List<Pair<Float, Float>>> {
        if (encoded.isNullOrBlank()) return emptyList()
        return encoded.split(";").mapNotNull { strokeStr ->
            val pts = strokeStr.split(",").mapNotNull { ptStr ->
                val parts = ptStr.split(":")
                if (parts.size == 2) {
                    val x = parts[0].toFloatOrNull()
                    val y = parts[1].toFloatOrNull()
                    if (x != null && y != null) x to y else null
                } else null
            }
            if (pts.size >= 2) pts else null
        }
    }

    fun wrapLinesForWidth(text: String, maxCharsPerLine: Int): List<String> {
        val limit = maxCharsPerLine.coerceAtLeast(4)
        val result = ArrayList<String>()
        for (rawLine in text.split('\n')) {
            val words = rawLine.trimEnd().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                result.add("")
                continue
            }
            val current = StringBuilder()
            for (word in words) {
                if (current.isEmpty()) {
                    if (word.length <= limit) {
                        current.append(word)
                    } else {
                        var idx = 0
                        while (idx < word.length) {
                            val end = (idx + limit).coerceAtMost(word.length)
                            val chunk = word.substring(idx, end)
                            if (end < word.length) result.add(chunk) else current.append(chunk)
                            idx = end
                        }
                    }
                } else if (current.length + 1 + word.length <= limit) {
                    current.append(' ').append(word)
                } else {
                    result.add(current.toString())
                    current.setLength(0)
                    if (word.length <= limit) {
                        current.append(word)
                    } else {
                        var idx = 0
                        while (idx < word.length) {
                            val end = (idx + limit).coerceAtMost(word.length)
                            val chunk = word.substring(idx, end)
                            if (end < word.length) result.add(chunk) else current.append(chunk)
                            idx = end
                        }
                    }
                }
            }
            if (current.isNotEmpty()) {
                result.add(current.toString())
            }
        }
        return result
    }

    fun computeVisualTransform(
        lowerLeftX: Float,
        lowerLeftY: Float,
        rawWidth: Float,
        rawHeight: Float,
        rotationDegrees: Int,
    ): PageVisualTransform {
        val rot = ((rotationDegrees % 360) + 360) % 360
        return when (rot) {
            90 -> PageVisualTransform(
                visualWidth = rawHeight,
                visualHeight = rawWidth,
                a = 0f,
                b = 1f,
                c = -1f,
                d = 0f,
                e = lowerLeftX + rawWidth,
                f = lowerLeftY,
            )
            180 -> PageVisualTransform(
                visualWidth = rawWidth,
                visualHeight = rawHeight,
                a = -1f,
                b = 0f,
                c = 0f,
                d = -1f,
                e = lowerLeftX + rawWidth,
                f = lowerLeftY + rawHeight,
            )
            270 -> PageVisualTransform(
                visualWidth = rawHeight,
                visualHeight = rawWidth,
                a = 0f,
                b = -1f,
                c = 1f,
                d = 0f,
                e = lowerLeftX,
                f = lowerLeftY + rawHeight,
            )
            else -> PageVisualTransform(
                visualWidth = rawWidth,
                visualHeight = rawHeight,
                a = 1f,
                b = 0f,
                c = 0f,
                d = 1f,
                e = lowerLeftX,
                f = lowerLeftY,
            )
        }
    }

    fun remapAnnotationsForPageOps(
        oldOps: List<PageOperation>,
        newOps: List<PageOperation>,
        annotations: List<PdfAnnotation>,
    ): List<PdfAnnotation> {
        if (annotations.isEmpty()) return annotations
        val newIndexByOriginal = HashMap<Int, Int>(newOps.size)
        newOps.forEachIndexed { idx, op ->
            if (!newIndexByOriginal.containsKey(op.originalIndex)) {
                newIndexByOriginal[op.originalIndex] = idx
            }
        }
        return annotations.mapNotNull { ann ->
            val oldOp = oldOps.getOrNull(ann.pageIndex) ?: return@mapNotNull null
            val newDisplayIdx = newIndexByOriginal[oldOp.originalIndex] ?: return@mapNotNull null
            if (newDisplayIdx == ann.pageIndex) {
                ann
            } else {
                when (ann) {
                    is PdfAnnotation.InkStroke -> ann.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.TextNote -> ann.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.ShapeItem -> ann.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.SignatureStamp -> ann.copy(pageIndex = newDisplayIdx)
                    is PdfAnnotation.ImageStamp -> ann.copy(pageIndex = newDisplayIdx)
                }
            }
        }
    }

    fun estimateCompressedSizeBytes(originalSizeBytes: Long, qualityPercent: Int): Long {
        if (originalSizeBytes <= 0L) return 0L
        val q = qualityPercent.coerceIn(20, 95)
        val factor = (0.18f + ((q - 20f) / 75f) * 0.67f).coerceIn(0.18f, 0.85f)
        return (originalSizeBytes * factor).toLong().coerceAtLeast(1L)
    }

    fun compressionDescriptor(qualityPercent: Int): String = when {
        qualityPercent >= 80 -> "Light • Best visual clarity"
        qualityPercent >= 50 -> "Balanced • Recommended"
        else -> "Strong • Smallest file size"
    }
}
