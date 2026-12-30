package com.arifsdocviewer.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.engine.docx.DocxAlignment
import com.arifsdocviewer.app.engine.docx.DocxBlock
import com.arifsdocviewer.app.engine.docx.DocxDocument
import com.arifsdocviewer.app.engine.pptx.PptxElement
import com.arifsdocviewer.app.engine.pptx.PptxTextAlign
import com.arifsdocviewer.app.engine.pptx.SlideData
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

private data class DesktopDocxPageSlice(
    val pageNumber: Int,
    val indexedBlocks: List<Pair<Int, DocxBlock>>,
)

@Composable
fun DesktopDocxPaperPagesView(
    blocks: List<DocxBlock>,
    docMeta: DocxDocument,
    searchQuery: String,
    zoom: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val pages = remember(blocks) {
        val result = ArrayList<DesktopDocxPageSlice>()
        var current = ArrayList<Pair<Int, DocxBlock>>()
        blocks.forEachIndexed { idx, block ->
            if (block is DocxBlock.Paragraph && block.hasPageBreakBefore && current.isNotEmpty()) {
                result.add(DesktopDocxPageSlice(result.size + 1, current))
                current = ArrayList()
            }
            current.add(idx to block)
        }
        if (current.isNotEmpty() || result.isEmpty()) {
            result.add(DesktopDocxPageSlice(result.size + 1, current))
        }
        result
    }

    val deskBg = if (isSystemInDarkTheme()) Color(0xFF1A1D22) else Color(0xFFE9EDF2)
    val padH = ((docMeta.marginLeftPt / 72f) * 36f * zoom).coerceIn(20f, 72f).dp
    val padV = ((docMeta.marginTopPt / 72f) * 32f * zoom).coerceIn(20f, 64f).dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(deskBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(pages, key = { _, p -> p.pageNumber }) { _, page ->
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(4.dp),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, Color(0xFFD8DEE6)),
                    modifier = Modifier.widthIn(max = (760f * zoom).coerceIn(480f, 1280f).dp).fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = padH, vertical = padV),
                    ) {
                        page.indexedBlocks.forEach { (_, block) ->
                            val isHit = searchQuery.isNotBlank() && when (block) {
                                is DocxBlock.Paragraph -> block.text.contains(searchQuery, ignoreCase = true)
                                is DocxBlock.Table -> block.rows.any { row -> row.any { it.contains(searchQuery, ignoreCase = true) } }
                                is DocxBlock.ImageBlock -> false
                            }
                            Box(
                                modifier = if (isHit) {
                                    Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFFFF3B0), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                } else Modifier.fillMaxWidth(),
                            ) {
                                when (block) {
                                    is DocxBlock.Paragraph -> DesktopWordParagraphView(block, zoom)
                                    is DocxBlock.Table -> DesktopWordTableView(block, zoom)
                                    is DocxBlock.ImageBlock -> {
                                        val bmp = remember(block.id) { decodeDesktopImage(block.bytes) }
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = null,
                                                contentScale = ContentScale.FillWidth,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (pages.size > 1) {
                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(color = Color(0xFFECEFF4))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Page ${page.pageNumber} of ${pages.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF6B7280),
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopWordParagraphView(
    block: DocxBlock.Paragraph,
    zoom: Float,
) {
    val baseFontPt = when (block.headingLevel) {
        1 -> 22f
        2 -> 17.5f
        3 -> 14.5f
        else -> 11.5f
    }
    val baseSp = (baseFontPt * 1.15f * zoom).coerceIn(10f, 44f).sp
    val textAlign = when (block.alignment) {
        DocxAlignment.CENTER -> TextAlign.Center
        DocxAlignment.RIGHT -> TextAlign.End
        DocxAlignment.JUSTIFY -> TextAlign.Justify
        DocxAlignment.LEFT -> TextAlign.Start
    }
    val indentDp = ((block.indentLeftPt / 2.2f) * zoom).coerceIn(0f, 56f).dp
    val spaceBefore = ((block.spaceBeforePt / 2.2f) * zoom).coerceIn(0f, 24f).dp
    val spaceAfter = ((block.spaceAfterPt / 2.2f) * zoom).coerceIn(4f, 24f).dp

    val annotated = remember(block, zoom) {
        buildAnnotatedString {
            if (block.isListItem || block.listMarker != null) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = Color(0xFF1F2328))) {
                    append("${block.listMarker ?: "•"}  ")
                }
            }
            if (block.runs.isNotEmpty()) {
                block.runs.forEach { run ->
                    val runSp = run.fontSizePt?.let { (it * 1.15f * zoom).coerceIn(9f, 46f).sp } ?: baseSp
                    val deco = when {
                        run.isUnderline && run.isStrikethrough -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                        run.isUnderline -> TextDecoration.Underline
                        run.isStrikethrough -> TextDecoration.LineThrough
                        else -> TextDecoration.None
                    }
                    val color = parseDesktopHexColor(run.colorHex) ?: Color(0xFF1F2328)
                    val bg = parseDesktopHexColor(run.highlightHex) ?: Color.Transparent
                    withStyle(
                        SpanStyle(
                            fontSize = runSp,
                            fontWeight = if (run.isBold || block.headingLevel > 0) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = deco,
                            color = color,
                            background = bg,
                        ),
                    ) {
                        append(run.text)
                    }
                }
            } else {
                withStyle(
                    SpanStyle(
                        fontSize = baseSp,
                        fontWeight = if (block.isBold || block.headingLevel > 0) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (block.isItalic) FontStyle.Italic else FontStyle.Normal,
                        color = Color(0xFF1F2328),
                    ),
                ) {
                    append(block.text)
                }
            }
        }
    }

    Text(
        text = annotated,
        style = TextStyle(
            fontSize = baseSp,
            lineHeight = (baseSp.value * 1.45f).sp,
            textAlign = textAlign,
            color = Color(0xFF1F2328),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp, top = spaceBefore, bottom = spaceAfter),
    )
}

@Composable
private fun DesktopWordTableView(
    table: DocxBlock.Table,
    zoom: Float,
) {
    val borderColor = Color(0xFFCBD5E1)
    val fontSize = (11f * 1.15f * zoom).coerceIn(9f, 24f).sp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .border(1.dp, borderColor),
    ) {
        table.rows.forEachIndexed { rIdx, row ->
            val rowBgs = table.cellBackgrounds.getOrNull(rIdx).orEmpty()
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEachIndexed { cIdx, cell ->
                    val cellBg = parseDesktopHexColor(rowBgs.getOrNull(cIdx))
                        ?: if (rIdx == 0) Color(0xFFF1F5F9) else Color.White
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(cellBg)
                            .border(0.5.dp, borderColor)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = cell,
                            fontSize = fontSize,
                            fontWeight = if (rIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = Color(0xFF1F2328),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DesktopPptxSlideCanvasView(
    slide: SlideData,
    aspectRatio: Float,
    modifier: Modifier = Modifier,
) {
    val bgColor = parseDesktopHexColor(slide.backgroundHex) ?: Color.White
    val stageBg = if (isSystemInDarkTheme()) Color(0xFF181B20) else Color(0xFFE7ECF2)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(stageBg)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = bgColor,
            shape = RoundedCornerShape(6.dp),
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, Color(0xFFD0D7DE)),
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxWidth()
                .aspectRatio(aspectRatio),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val canvasW = maxWidth
                val canvasH = maxHeight
                val scaleFactor = canvasW.value / 720f

                if (slide.elements.isNotEmpty()) {
                    slide.elements.forEach { el ->
                        when (el) {
                            is PptxElement.ShapeBox -> {
                                val fillColor = parseDesktopHexColor(el.fillHex) ?: Color.Transparent
                                val borderColor = parseDesktopHexColor(el.borderHex)
                                val shape = if (el.isRoundRect) RoundedCornerShape(8.dp) else RoundedCornerShape(2.dp)
                                Box(
                                    modifier = Modifier
                                        .offset(x = canvasW * el.xNorm, y = canvasH * el.yNorm)
                                        .size(width = canvasW * el.wNorm, height = canvasH * el.hNorm)
                                        .clip(shape)
                                        .background(fillColor)
                                        .then(
                                            if (borderColor != null) Modifier.border(el.borderWidthPt.dp, borderColor, shape)
                                            else Modifier,
                                        )
                                        .padding(horizontal = (6f * scaleFactor).coerceIn(3f, 12f).dp, vertical = (4f * scaleFactor).coerceIn(2f, 10f).dp),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy((3f * scaleFactor).coerceIn(2f, 8f).dp),
                                        modifier = Modifier.fillMaxSize(),
                                    ) {
                                        el.paragraphs.forEach { para ->
                                            val align = when (para.align) {
                                                PptxTextAlign.CENTER -> TextAlign.Center
                                                PptxTextAlign.RIGHT -> TextAlign.End
                                                PptxTextAlign.LEFT -> TextAlign.Start
                                            }
                                            val text = buildAnnotatedString {
                                                if (para.isBullet) append("•  ")
                                                para.runs.forEach { run ->
                                                    val sp = ((run.fontSizePt ?: 16f) * scaleFactor * 1.1f).coerceIn(8f, 42f).sp
                                                    withStyle(
                                                        SpanStyle(
                                                            fontSize = sp,
                                                            fontWeight = if (run.isBold) FontWeight.Bold else FontWeight.Normal,
                                                            fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                                                            textDecoration = if (run.isUnderline) TextDecoration.Underline else TextDecoration.None,
                                                            color = parseDesktopHexColor(run.colorHex) ?: Color(0xFF1F2328),
                                                        ),
                                                    ) {
                                                        append(run.text)
                                                    }
                                                }
                                            }
                                            Text(
                                                text = text,
                                                textAlign = align,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                            is PptxElement.PictureBox -> {
                                val bmp = remember(el.bytes.size, el.xNorm, el.yNorm) { decodeDesktopImage(el.bytes) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .offset(x = canvasW * el.xNorm, y = canvasH * el.yNorm)
                                            .size(width = canvasW * el.wNorm, height = canvasH * el.hNorm),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy((10f * scaleFactor).coerceIn(6f, 18f).dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding((28f * scaleFactor).coerceIn(14f, 36f).dp),
                    ) {
                        if (slide.title.isNotBlank()) {
                            Text(
                                text = slide.title,
                                fontSize = (26f * scaleFactor).coerceIn(15f, 32f).sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F2328),
                            )
                        }
                        slide.bodyParagraphs.forEach { bullet ->
                            if (bullet.isNotBlank()) {
                                Text(
                                    text = "•  $bullet",
                                    fontSize = (16f * scaleFactor).coerceIn(11f, 22f).sp,
                                    color = Color(0xFF2D333B),
                                )
                            }
                        }
                        if (slide.images.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                            ) {
                                slide.images.forEach { imgBytes ->
                                    val bmp = remember(imgBytes.size) { decodeDesktopImage(imgBytes) }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun decodeDesktopImage(bytes: ByteArray): ImageBitmap? = runCatching {
    ImageIO.read(ByteArrayInputStream(bytes))?.toComposeImageBitmap()
}.getOrNull()

private fun parseDesktopHexColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val clean = hex.trim().removePrefix("#")
    val value = clean.toLongOrNull(16) ?: return null
    return when (clean.length) {
        6 -> Color((0xFF000000L or value).toInt())
        8 -> Color(value.toInt())
        else -> null
    }
}
