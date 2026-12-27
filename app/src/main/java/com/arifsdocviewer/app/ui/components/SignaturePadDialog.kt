package com.arifsdocviewer.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

@Composable
fun SignaturePadDialog(
    initialStrokes: List<List<Pair<Float, Float>>>,
    onSaveSignature: (List<List<Pair<Float, Float>>>) -> Unit,
    onDismiss: () -> Unit,
) {
    var strokes by remember { mutableStateOf(initialStrokes) }
    var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Draw Signature") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Sign inside the box below. It will be saved for one-tap stamping on any PDF.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    if (canvasSize.width > 0 && canvasSize.height > 0) {
                                        val norm = (pos.x / canvasSize.width).coerceIn(0f, 1f) to
                                            (pos.y / canvasSize.height).coerceIn(0f, 1f)
                                        activeStroke = listOf(norm)
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    if (canvasSize.width > 0 && canvasSize.height > 0) {
                                        val p = change.position
                                        val norm = (p.x / canvasSize.width).coerceIn(0f, 1f) to
                                            (p.y / canvasSize.height).coerceIn(0f, 1f)
                                        activeStroke = activeStroke + norm
                                    }
                                },
                                onDragEnd = {
                                    if (activeStroke.size >= 2) {
                                        strokes = strokes + listOf(activeStroke)
                                    }
                                    activeStroke = emptyList()
                                },
                                onDragCancel = { activeStroke = emptyList() },
                            )
                        },
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val allStrokes = if (activeStroke.size >= 2) strokes + listOf(activeStroke) else strokes
                        for (s in allStrokes) {
                            val path = Path()
                            s.forEachIndexed { idx, (nx, ny) ->
                                val pt = Offset(nx * size.width, ny * size.height)
                                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFF0F172A),
                                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { strokes = emptyList() }) {
                        Text("Clear")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = strokes.isNotEmpty(),
                onClick = { onSaveSignature(strokes) },
            ) {
                Text("Use Signature")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
