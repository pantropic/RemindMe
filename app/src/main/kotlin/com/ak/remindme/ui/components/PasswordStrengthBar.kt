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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.logic.passwordStrength
import com.ak.remindme.core.logic.passwordStrengthLabel

private val Red = Color(0xFFD93025)
private val Orange = Color(0xFFF29900)
private val Green = Color(0xFF1E8E3E)
private val Gold = Color(0xFFE6AC00)

@Composable
fun PasswordStrengthBar(password: String) {
    val score = passwordStrength(password)
    val target = when {
        score >= 0.9f -> Gold
        score >= 0.55f -> lerp(Orange, Green, ((score - 0.55f) / 0.2f).coerceIn(0f, 1f))
        else -> lerp(Red, Orange, ((score - 0.25f) / 0.3f).coerceIn(0f, 1f))
    }
    val color by animateColorAsState(target, label = "strength_color")
    val fraction by animateFloatAsState(score, label = "strength_width")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color),
            )
        }
        if (password.isNotEmpty()) {
            Text(passwordStrengthLabel(score), style = MaterialTheme.typography.labelMedium, color = color)
        }
    }
}
