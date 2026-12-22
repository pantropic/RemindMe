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

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.PathParser
import com.ak.remindme.core.model.WidgetShape
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object ExpressivePaths {
    private const val SCALLOP_SVG =
        "M60,4 C67.2,4 71.4,12.3 78.2,14.5 C85,16.7 93.3,12 99.1,16.2 C104.9,20.4 103.8,29.7 108.2,35.5 C112.6,41.3 121.6,42 123.8,48.8 C126,55.6 120,63.1 120,70 C120,76.9 126,84.4 123.8,91.2 C121.6,98 112.6,98.7 108.2,104.5 C103.8,110.3 104.9,119.6 99.1,123.8 C93.3,128 85,123.3 78.2,125.5 C71.4,127.7 67.2,136 60,136 C52.8,136 48.6,127.7 41.8,125.5 C35,123.3 26.7,128 20.9,123.8 C15.1,119.6 16.2,110.3 11.8,104.5 C7.4,98.7 -1.6,98 -3.8,91.2 C-6,84.4 0,76.9 0,70 C0,63.1 -6,55.6 -3.8,48.8 C-1.6,42 7.4,41.3 11.8,35.5 C16.2,29.7 15.1,20.4 20.9,16.2 C26.7,12 35,16.7 41.8,14.5 C48.6,12.3 52.8,4 60,4 Z"

    private const val ARCH_SVG =
        "M16,64 C16,32 35.7,12 60,12 C84.3,12 104,32 104,64 L104,92 C104,101 97,108 88,108 L32,108 C23,108 16,101 16,92 Z"

    private const val BLOB_SVG =
        "M62,12 C86,10 108,26 110,51 C112,75 98,100 75,107 C51,114 24,103 14,81 C4,58 14,28 36,18 C45,14 53,13 62,12 Z"

    private const val SLANTED_SVG =
        "M22,24 C22,16.3 28.3,10 36,10 L98,10 C105.7,10 112,16.3 112,24 L112,74 C112,93.9 95.9,110 76,110 L22,110 C14.3,110 8,103.7 8,96 L8,46 C8,33.8 14.2,24 22,24 Z"

    private const val GEM_SVG =
        "M36,10 L84,10 L110,36 L110,84 L84,110 L36,110 L10,84 L10,36 Z"

    private const val CLOVER_SVG =
        "M60,6 C74,6 77,20 88,26 C99,32 114,28 118,42 C122,56 110,65 110,78 C110,91 122,100 118,114 C114,128 99,124 88,130 C77,136 74,150 60,150 C46,150 43,136 32,130 C21,124 6,128 2,114 C-2,100 10,91 10,78 C10,65 -2,56 2,42 C6,28 21,32 32,26 C43,20 46,6 60,6 Z"

    fun buildAndroidShapePath(shape: WidgetShape, width: Float, height: Float, pad: Float = 0f): android.graphics.Path {
        val w = (width - pad * 2f).coerceAtLeast(1f)
        val h = (height - pad * 2f).coerceAtLeast(1f)
        val out = android.graphics.Path()

        when (shape) {
            WidgetShape.ROUNDED -> {
                val r = min(w, h) * 0.16f
                out.addRoundRect(pad, pad, pad + w, pad + h, r, r, android.graphics.Path.Direction.CW)
            }
            WidgetShape.PILL -> {
                val r = min(w, h) * 0.42f
                out.addRoundRect(pad, pad, pad + w, pad + h, r, r, android.graphics.Path.Direction.CW)
            }
            WidgetShape.ARCH -> {
                val topR = min(w, h) * 0.46f
                val botR = min(w, h) * 0.16f
                out.addRoundRect(
                    pad, pad, pad + w, pad + h,
                    floatArrayOf(topR, topR, topR, topR, botR, botR, botR, botR),
                    android.graphics.Path.Direction.CW,
                )
            }
            WidgetShape.SLANTED -> {
                val rBig = min(w, h) * 0.24f
                val rSmall = min(w, h) * 0.09f
                out.addRoundRect(
                    pad, pad, pad + w, pad + h,
                    floatArrayOf(rBig, rBig, rSmall, rSmall, rBig, rBig, rSmall, rSmall),
                    android.graphics.Path.Direction.CW,
                )
            }
            WidgetShape.GEM -> {
                val cx = w * 0.08f
                val cy = h * 0.11f
                out.moveTo(pad + cx, pad)
                out.lineTo(pad + w - cx, pad)
                out.lineTo(pad + w, pad + cy)
                out.lineTo(pad + w, pad + h - cy)
                out.lineTo(pad + w - cx, pad + h)
                out.lineTo(pad + cx, pad + h)
                out.lineTo(pad, pad + h - cy)
                out.lineTo(pad, pad + cy)
                out.close()
            }
            WidgetShape.SCALLOP -> {
                out.set(parseAndFit(SCALLOP_SVG, pad, pad, w, h))
            }
            WidgetShape.CLOVER -> {
                val cx = pad + w / 2f
                val cy = pad + h / 2f
                val rx = w / 2f
                val ry = h / 2f
                val lobes = 4
                val steps = 120
                for (i in 0..steps) {
                    val theta = (2.0 * Math.PI * i) / steps
                    val mod = 0.88 + 0.12 * cos(lobes * (theta - Math.PI / 4.0))
                    val x = cx + (rx * mod * cos(theta)).toFloat()
                    val y = cy + (ry * mod * sin(theta)).toFloat()
                    if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
                }
                out.close()
            }
            WidgetShape.BLOB -> {
                out.set(parseAndFit(BLOB_SVG, pad, pad, w, h))
            }
        }
        return out
    }

    fun buildGlyphPath(shape: WidgetShape, size: Float): android.graphics.Path = when (shape) {
        WidgetShape.SCALLOP -> parseAndFit(SCALLOP_SVG, 0f, 0f, size, size)
        WidgetShape.CLOVER -> {
            val p = android.graphics.Path()
            val r = size * 0.27f
            p.addCircle(size * 0.35f, size * 0.35f, r, android.graphics.Path.Direction.CW)
            p.addCircle(size * 0.65f, size * 0.35f, r, android.graphics.Path.Direction.CW)
            p.addCircle(size * 0.35f, size * 0.65f, r, android.graphics.Path.Direction.CW)
            p.addCircle(size * 0.65f, size * 0.65f, r, android.graphics.Path.Direction.CW)
            p
        }
        WidgetShape.ARCH -> parseAndFit(ARCH_SVG, 0f, 0f, size, size)
        WidgetShape.GEM -> parseAndFit(GEM_SVG, 0f, 0f, size, size)
        WidgetShape.BLOB -> parseAndFit(BLOB_SVG, 0f, 0f, size, size)
        WidgetShape.SLANTED -> parseAndFit(SLANTED_SVG, 0f, 0f, size, size)
        WidgetShape.PILL -> android.graphics.Path().apply {
            addRoundRect(size * 0.05f, size * 0.18f, size * 0.95f, size * 0.82f, size * 0.32f, size * 0.32f, android.graphics.Path.Direction.CW)
        }
        WidgetShape.ROUNDED -> parseAndFit(CLOVER_SVG, 0f, 0f, size, size)
    }

    private fun parseAndFit(svgData: String, left: Float, top: Float, width: Float, height: Float): android.graphics.Path {
        val parsed = PathParser.createPathFromPathData(svgData) ?: android.graphics.Path()
        val bounds = android.graphics.RectF()
        parsed.computeBounds(bounds, true)
        if (bounds.width() <= 0f || bounds.height() <= 0f) return parsed
        val matrix = android.graphics.Matrix()
        matrix.postTranslate(-bounds.left, -bounds.top)
        matrix.postScale(width / bounds.width(), height / bounds.height())
        matrix.postTranslate(left, top)
        parsed.transform(matrix)
        return parsed
    }
}

class ExpressiveWidgetShape(private val widgetShape: WidgetShape) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = ExpressivePaths.buildAndroidShapePath(widgetShape, size.width, size.height).asComposePath()
        return Outline.Generic(path)
    }
}

@Composable
fun ScallopBadge(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawPath(ExpressivePaths.buildGlyphPath(WidgetShape.SCALLOP, size.minDimension).asComposePath(), color = color)
    }
}

@Composable
fun BlossomBadge(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawPath(ExpressivePaths.buildGlyphPath(WidgetShape.CLOVER, size.minDimension).asComposePath(), color = color)
    }
}

@Composable
fun ArchBadge(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawPath(ExpressivePaths.buildGlyphPath(WidgetShape.ARCH, size.minDimension).asComposePath(), color = color)
    }
}

@Composable
fun ShapeGlyphIcon(shape: WidgetShape, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = if (shape == WidgetShape.ROUNDED) {
            Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(Offset(size.width * 0.1f, size.height * 0.1f), Size(size.width * 0.8f, size.height * 0.8f)),
                        cornerRadius = CornerRadius(size.minDimension * 0.25f),
                    ),
                )
            }
        } else {
            ExpressivePaths.buildGlyphPath(shape, size.minDimension).asComposePath()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
fun ExpressiveAccentShape(shape: WidgetShape, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val path = ExpressivePaths.buildGlyphPath(shape, size.minDimension).asComposePath()
        val m = Matrix()
        m.reset()
        drawPath(path = path, color = color)
    }
}
