/*
 * Remind Me! – set alarms and notes for specific future dates.
 * Copyright (C) 2026 pantropic
 * Fork of RemindMe by VishnuSanal (GPL-3.0).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.ak.remindme.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.ak.remindme.core.crypto.Base64Codec
import com.ak.remindme.core.crypto.CryptoVault
import java.io.ByteArrayOutputStream

private data class SketchStroke(val points: List<Offset>, val color: Color, val strokeWidth: Float)

private val PEN_COLORS = listOf(
    Color(0xFF191B23),
    Color(0xFF3B5BA9),
    Color(0xFF326942),
    Color(0xFFBA1A1A),
    Color(0xFFB86B00),
    Color(0xFF705574),
)

@Composable
fun SketchPadDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val strokes = remember { mutableStateListOf<SketchStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var penColor by remember { mutableStateOf(PEN_COLORS.first()) }
    var penSize by remember { mutableFloatStateOf(4f) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 440)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Add sketch", style = MaterialTheme.typography.titleLarge)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(800f / 440f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.dp, Color.Black.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(penColor, penSize) {
                            detectDragGestures(
                                onDragStart = { start -> activePoints = listOf(start) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activePoints = activePoints + change.position
                                },
                                onDragEnd = {
                                    if (activePoints.size > 1) {
                                        strokes += SketchStroke(activePoints, penColor, penSize)
                                    }
                                    activePoints = emptyList()
                                },
                                onDragCancel = { activePoints = emptyList() },
                            )
                        },
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        fun drawStroke(s: SketchStroke) {
                            val path = androidx.compose.ui.graphics.Path()
                            s.points.forEachIndexed { i, pt ->
                                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = s.color,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = s.strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                        strokes.forEach(::drawStroke)
                        if (activePoints.size > 1) drawStroke(SketchStroke(activePoints, penColor, penSize))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PEN_COLORS.forEach { c ->
                        val active = c == penColor
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(if (active) Modifier.border(3.dp, cs.primaryContainer, CircleShape) else Modifier)
                                .clickable { penColor = c },
                        )
                    }
                }

                Slider(value = penSize, onValueChange = { penSize = it }, valueRange = 2f..12f)

                errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error) }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    FilledTonalButton(onClick = { strokes.clear(); errorMsg = null }, shape = CircleShape) { Text("Clear") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        shape = CircleShape,
                        onClick = {
                            if (strokes.isEmpty()) {
                                onDismiss()
                                return@Button
                            }
                            val targetW = 800
                            val targetH = 440
                            val scaleX = if (canvasSize.width > 0) targetW.toFloat() / canvasSize.width else 1f
                            val scaleY = if (canvasSize.height > 0) targetH.toFloat() / canvasSize.height else 1f
                            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            val c = AndroidCanvas(bitmap)
                            c.drawColor(android.graphics.Color.WHITE)
                            for (s in strokes) {
                                val p = android.graphics.Path()
                                s.points.forEachIndexed { idx, pt ->
                                    if (idx == 0) p.moveTo(pt.x * scaleX, pt.y * scaleY)
                                    else p.lineTo(pt.x * scaleX, pt.y * scaleY)
                                }
                                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = s.color.toArgb()
                                    style = Paint.Style.STROKE
                                    strokeWidth = s.strokeWidth * ((scaleX + scaleY) / 2f)
                                    strokeCap = Paint.Cap.ROUND
                                    strokeJoin = Paint.Join.ROUND
                                }
                                c.drawPath(p, paint)
                            }
                            val out = ByteArrayOutputStream()
                            bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                            val dataUrl = "data:image/png;base64," + Base64Codec.encode(out.toByteArray())
                            if (CryptoVault.isSafeSketchDataUrl(dataUrl)) {
                                onSave(dataUrl)
                            } else {
                                errorMsg = "Sketch exceeded the 2 MB PNG limit. Try clearing some strokes."
                            }
                        },
                    ) { Text("Insert sketch") }
                }
            }
        }
    }
}
