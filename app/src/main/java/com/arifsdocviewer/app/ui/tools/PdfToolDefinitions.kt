package com.arifsdocviewer.app.ui.tools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.BrandingWatermark
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.ui.graphics.vector.ImageVector

enum class PdfToolCategory(val title: String) {
    ORGANIZE("Organize PDF"),
    OPTIMIZE("Optimize & Security"),
    CONVERT("Convert to PDF"),
}

enum class PdfToolType(
    val title: String,
    val subtitle: String,
    val category: PdfToolCategory,
    val icon: ImageVector,
) {
    MERGE_PDF(
        title = "Merge PDF",
        subtitle = "Combine multiple PDFs in order",
        category = PdfToolCategory.ORGANIZE,
        icon = Icons.AutoMirrored.Outlined.CallMerge,
    ),
    SPLIT_PDF(
        title = "Split PDF",
        subtitle = "Split a PDF by page ranges",
        category = PdfToolCategory.ORGANIZE,
        icon = Icons.AutoMirrored.Outlined.CallSplit,
    ),
    REMOVE_PAGES(
        title = "Remove Pages",
        subtitle = "Delete unwanted pages",
        category = PdfToolCategory.ORGANIZE,
        icon = Icons.Outlined.RemoveCircleOutline,
    ),
    EXTRACT_PAGES(
        title = "Extract Pages",
        subtitle = "Save selected pages as a new PDF",
        category = PdfToolCategory.ORGANIZE,
        icon = Icons.Outlined.ContentCut,
    ),
    ORGANIZE_PDF(
        title = "Organize PDF",
        subtitle = "Hold to reorder, rotate, or delete",
        category = PdfToolCategory.ORGANIZE,
        icon = Icons.Outlined.GridView,
    ),
    SCAN_TO_PDF(
        title = "Scan to PDF",
        subtitle = "Scan paper documents with camera",
        category = PdfToolCategory.ORGANIZE,
        icon = Icons.Outlined.DocumentScanner,
    ),
    COMPRESS_PDF(
        title = "Compress PDF",
        subtitle = "Reduce file size offline",
        category = PdfToolCategory.OPTIMIZE,
        icon = Icons.Outlined.Compress,
    ),
    REPAIR_PDF(
        title = "Repair PDF",
        subtitle = "Rebuild damaged PDF structure",
        category = PdfToolCategory.OPTIMIZE,
        icon = Icons.Outlined.AutoFixHigh,
    ),
    OCR_PDF(
        title = "OCR PDF",
        subtitle = "Make scanned PDFs searchable",
        category = PdfToolCategory.OPTIMIZE,
        icon = Icons.Outlined.TextFields,
    ),
    WATERMARK_PDF(
        title = "Watermark & Numbers",
        subtitle = "Stamp watermark or page numbers",
        category = PdfToolCategory.OPTIMIZE,
        icon = Icons.AutoMirrored.Outlined.BrandingWatermark,
    ),
    PROTECT_PDF(
        title = "Protect PDF",
        subtitle = "Lock a PDF with AES-128 password",
        category = PdfToolCategory.OPTIMIZE,
        icon = Icons.Outlined.Lock,
    ),
    UNLOCK_PDF(
        title = "Unlock PDF",
        subtitle = "Remove password from a PDF",
        category = PdfToolCategory.OPTIMIZE,
        icon = Icons.Outlined.LockOpen,
    ),
    JPG_TO_PDF(
        title = "JPG to PDF",
        subtitle = "Convert photos & images to PDF",
        category = PdfToolCategory.CONVERT,
        icon = Icons.Outlined.Image,
    ),
    WORD_TO_PDF(
        title = "Word to PDF",
        subtitle = "Convert DOCX files to PDF",
        category = PdfToolCategory.CONVERT,
        icon = Icons.Outlined.Description,
    ),
    PPT_TO_PDF(
        title = "PowerPoint to PDF",
        subtitle = "Convert PPTX decks to PDF",
        category = PdfToolCategory.CONVERT,
        icon = Icons.Outlined.Slideshow,
    ),
    EXCEL_TO_PDF(
        title = "Excel to PDF",
        subtitle = "Convert XLSX / CSV sheets to PDF",
        category = PdfToolCategory.CONVERT,
        icon = Icons.Outlined.TableChart,
    ),
}
