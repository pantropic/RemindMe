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

package com.ak.remindme.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.logic.formatDateMillis
import com.ak.remindme.core.logic.formatElapsedSeconds
import com.ak.remindme.core.logic.formatSnoozeMinutes
import com.ak.remindme.core.logic.formatTimeMillis
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.ui.components.RemindMeIcons
import com.ak.remindme.ui.components.ScallopBadge
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlarmScreen(
    reminder: Reminder,
    snoozePresets: List<Int>,
    onDismiss: () -> Unit,
    onSnooze: (Int) -> Unit,
) {
    var elapsedSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(reminder.id, reminder.dueDate) {
        while (true) {
            delay(1_000L)
            elapsedSec++
        }
    }

    val pulse = rememberInfiniteTransition(label = "alarm_pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "scale",
    )

    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .size(96.dp),
            contentAlignment = Alignment.Center,
        ) {
            ScallopBadge(color = cs.primaryContainer, modifier = Modifier.fillMaxSize())
            Icon(RemindMeIcons.BellRing, contentDescription = "Alarm", tint = cs.onPrimaryContainer, modifier = Modifier.size(44.dp))
        }

        Text(
            text = formatTimeMillis(reminder.dueDate),
            style = MaterialTheme.typography.displayLarge.copy(fontFamily = FontFamily.Monospace),
            color = cs.onBackground,
        )
        Text(
            text = formatDateMillis(reminder.dueDate),
            style = MaterialTheme.typography.bodyLarge,
            color = cs.onSurfaceVariant,
        )

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                )
                reminder.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }

        Text(
            text = "Ringing for ${formatElapsedSeconds(elapsedSec)}",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
            color = cs.primary,
        )

        Spacer(Modifier.weight(1f))
        Button(
            onClick = onDismiss,
            shape = CircleShape,
            modifier = Modifier
                .size(184.dp)
                .scale(scale),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(RemindMeIcons.Check, contentDescription = null, modifier = Modifier.size(48.dp))
                Text("Dismiss", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Snooze", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            snoozePresets.forEach { minutes ->
                FilledTonalButton(
                    onClick = { onSnooze(minutes) },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.height(56.dp),
                ) {
                    Icon(RemindMeIcons.Snooze, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(formatSnoozeMinutes(minutes), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
