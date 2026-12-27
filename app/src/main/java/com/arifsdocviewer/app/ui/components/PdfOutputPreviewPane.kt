package com.arifsdocviewer.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arifsdocviewer.app.data.SafFileHelper
import com.arifsdocviewer.app.engine.pdf.PdfToolsEngine
import kotlinx.coroutines.launch

/**
 * Step 2 reusable final PDF preview pane used across every PDF tool.
 * Renders real pages of the generated output PDF(s) in memory so the user can swipe
 * through and visually confirm results before saving anything to storage.
 */
@Composable
fun PdfOutputPreviewPane(
    outputs: List<Pair<String, ByteArray>>,
    activeOutputIndex: Int,
    onSelectOutputIndex: (Int) -> Unit,
    statusSummary: String?,
    isPasswordProtectedOutput: Boolean,
    ocrExtractedText: String?,
    onCopyOcrText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val safeIndex = activeOutputIndex.coerceIn(0, (outputs.size - 1).coerceAtLeast(0))
    val activeItem = outputs.getOrNull(safeIndex)

    var previewBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isRenderingPreview by remember { mutableStateOf(false) }
    var renderFailed by remember { mutableStateOf(false) }

    LaunchedEffect(activeItem?.first, activeItem?.second) {
        val item = activeItem ?: return@LaunchedEffect
        if (isPasswordProtectedOutput) {
            previewBitmaps = emptyList()
            isRenderingPreview = false
            renderFailed = false
            return@LaunchedEffect
        }
        isRenderingPreview = true
        renderFailed = false
        val rendered = runCatching {
            PdfToolsEngine.renderThumbnails(context, item.second, targetWidthPx = 720, maxPages = 60)
        }.getOrNull()
        if (rendered != null && rendered.isNotEmpty()) {
            previewBitmaps = rendered
        } else {
            previewBitmaps = emptyList()
            renderFailed = true
        }
        isRenderingPreview = false
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        // Result Summary Card
        if (activeItem != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeItem.first,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val detail = buildString {
                            append(SafFileHelper.formatFileSize(activeItem.second.size.toLong()))
                            if (previewBitmaps.isNotEmpty()) {
                                append("  •  ${previewBitmaps.size} page")
                                if (previewBitmaps.size != 1) append("s")
                            }
                            if (!statusSummary.isNullOrBlank()) {
                                append("\n")
                                append(statusSummary)
                            }
                        }
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Multi-part selector tabs (for Split PDF)
        if (outputs.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemsIndexed(outputs) { idx, (name, bytes) ->
                    FilterChip(
                        selected = idx == safeIndex,
                        onClick = { onSelectOutputIndex(idx) },
                        label = {
                            Text(
                                text = "Part ${idx + 1} (${SafFileHelper.formatFileSize(bytes.size.toLong())})",
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        }

        // Visual Page Pager Preview
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(16.dp),
                ),
        ) {
            when {
                isPasswordProtectedOutput -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                        Text(
                            text = "AES-128 Encrypted PDF Ready",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Page previews are hidden because this PDF is now password-protected. Tap Save below to store your locked PDF.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                isRenderingPreview -> {
                    PdfDocumentSkeleton(modifier = Modifier.fillMaxSize())
                }

                renderFailed || previewBitmaps.isEmpty() -> {
                    Text(
                        text = "Preview unavailable for this PDF, but the output file is ready to save.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    )
                }

                else -> {
                    val pagerState = rememberPagerState(pageCount = { previewBitmaps.size })
                    var currentPage by remember { mutableIntStateOf(0) }
                    LaunchedEffect(pagerState.currentPage) {
                        currentPage = pagerState.currentPage
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                pageSpacing = 12.dp,
                                modifier = Modifier.fillMaxSize(),
                            ) { pageIdx ->
                                val bmp = previewBitmaps.getOrNull(pageIdx) ?: return@HorizontalPager
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        shadowElevation = 3.dp,
                                        color = Color.White,
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .aspectRatio(
                                                (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat())
                                                    .coerceIn(0.45f, 1.8f),
                                                matchHeightConstraintsFirst = true,
                                            ),
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Preview page ${pageIdx + 1}",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }

                            // Page counter pill
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = "${(currentPage + 1).coerceAtMost(previewBitmaps.size)} / ${previewBitmaps.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        // Compact thumbnail filmstrip when > 1 page
                        if (previewBitmaps.size > 1) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                itemsIndexed(previewBitmaps) { idx, thumb ->
                                    val selected = idx == currentPage
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                scope.launch { pagerState.animateScrollToPage(idx) }
                                            }
                                            .padding(2.dp),
                                    ) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = "Page ${idx + 1}",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .height(50.dp)
                                                .aspectRatio(0.75f)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(Color.White)
                                                .border(
                                                    width = if (selected) 2.dp else 0.5.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                    shape = RoundedCornerShape(5.dp),
                                                ),
                                        )
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // OCR Extracted Text preview & quick Copy
        ocrExtractedText?.takeIf { it.isNotBlank() }?.let { extracted ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Extracted OCR Text",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            onClick = { onCopyOcrText(extracted) },
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = extracted.take(360),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
