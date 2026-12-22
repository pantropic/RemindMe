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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.logic.formatCountdown
import com.ak.remindme.core.logic.formatSnoozeMinutes
import com.ak.remindme.core.logic.formatTimeMillis
import com.ak.remindme.core.model.Reminder

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeadsUpBanner(
    reminder: Reminder,
    triggerAt: Long,
    remainingMs: Long,
    snoozePresets: List<Int>,
    onMarkComplete: (Reminder) -> Unit,
    onPostpone: (Reminder) -> Unit,
    onSnooze: (Reminder, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var snoozeExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cs.tertiaryContainer,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(cs.tertiary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(RemindMeIcons.BellRing, contentDescription = null, tint = cs.onTertiary, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Starts in ${formatCountdown(remainingMs)} · ${formatTimeMillis(triggerAt)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = cs.onTertiaryContainer.copy(alpha = 0.8f),
                    )
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    reminder.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onTertiaryContainer.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onMarkComplete(reminder) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = cs.tertiary, contentColor = cs.onTertiary),
                ) {
                    Icon(RemindMeIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark complete")
                }

                Button(
                    onClick = { onPostpone(reminder) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.onTertiaryContainer.copy(alpha = 0.12f),
                        contentColor = cs.onTertiaryContainer,
                    ),
                ) {
                    Text("Postpone")
                }

                Box {
                    Button(
                        onClick = { snoozeExpanded = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.onTertiaryContainer.copy(alpha = 0.12f),
                            contentColor = cs.onTertiaryContainer,
                        ),
                    ) {
                        Icon(RemindMeIcons.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Snooze")
                        Spacer(Modifier.width(2.dp))
                        Icon(RemindMeIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = snoozeExpanded, onDismissRequest = { snoozeExpanded = false }) {
                        snoozePresets.forEach { min ->
                            DropdownMenuItem(
                                text = { Text(formatSnoozeMinutes(min)) },
                                onClick = {
                                    snoozeExpanded = false
                                    onSnooze(reminder, min)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
