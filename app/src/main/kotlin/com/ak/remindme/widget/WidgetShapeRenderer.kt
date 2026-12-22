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

package com.ak.remindme.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import com.ak.remindme.core.model.WidgetDesign
import com.ak.remindme.core.model.WidgetShape
import com.ak.remindme.core.model.WidgetThemeMode
import com.ak.remindme.ui.components.ExpressivePaths
import com.ak.remindme.ui.theme.ResolvedWidgetColors

object WidgetShapeRenderer {
    fun renderBackgroundBitmap(
        shape: WidgetShape,
        design: WidgetDesign,
        themeMode: WidgetThemeMode,
        colors: ResolvedWidgetColors,
        widthPx: Int = 640,
        heightPx: Int = 360,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val strokeWidth = if (design == WidgetDesign.OUTLINED) 8f else 3f
        val path = ExpressivePaths.buildAndroidShapePath(
            shape = shape,
            width = widthPx.toFloat(),
            height = heightPx.toFloat(),
            pad = strokeWidth / 2f + 2f,
        )

        val bgColor = when (design) {
            WidgetDesign.EXPRESSIVE -> if (themeMode == WidgetThemeMode.AMOLED) 0xFF000000.toInt() else colors.primaryContainer.toArgb()
            WidgetDesign.TONAL -> colors.surface.toArgb()
            WidgetDesign.OUTLINED, WidgetDesign.SPLIT -> colors.surfaceInner.toArgb()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = bgColor
        }
        canvas.drawPath(path, fillPaint)

        canvas.save()
        canvas.clipPath(path)
        if (design == WidgetDesign.SPLIT) {
            val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = colors.primary.toArgb()
            }
            canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx * 0.30f, bandPaint)
        } else {
            val accentPath = ExpressivePaths.buildGlyphPath(shape, heightPx * 0.56f)
            canvas.translate(widthPx - heightPx * 0.36f, -heightPx * 0.16f)
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = colors.primary.copy(alpha = 0.16f).toArgb()
            }
            canvas.drawPath(accentPath, accentPaint)
        }
        canvas.restore()

        val borderColor = when {
            design == WidgetDesign.OUTLINED -> colors.primary.toArgb()
            themeMode == WidgetThemeMode.AMOLED -> colors.outline.toArgb()
            else -> colors.outline.copy(alpha = 0.32f).toArgb()
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = borderColor
        }
        canvas.drawPath(path, strokePaint)

        return bitmap
    }
}
