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

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.logic.formatRecurrence
import com.ak.remindme.core.logic.getNextActiveTrigger
import com.ak.remindme.core.logic.parseMillisToDeviceTimeFormat
import com.ak.remindme.core.model.RecurrencePattern
import com.ak.remindme.core.model.Reminder

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderCard(
    reminder: Reminder,
    now: Long,
    onClick: () -> Unit,
    onStrikeOff: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isCompleted = reminder.completed
    val nextTrigger = getNextActiveTrigger(reminder, now)
    val isSnoozed = reminder.snoozedUntil != null && !isCompleted
    val isRecurring = reminder.recurrencePattern != null && reminder.recurrencePattern != RecurrencePattern.NONE
    val isOverdue = !isCompleted && !isRecurring && nextTrigger != null && nextTrigger < now

    val cardBg = when {
        isOverdue -> cs.errorContainer.copy(alpha = 0.35f)
        isCompleted -> cs.surfaceContainerLow
        else -> cs.surfaceContainerLowest
    }
    val borderColor = when {
        isOverdue -> cs.error.copy(alpha = 0.3f)
        else -> cs.outlineVariant.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isCompleted) 0.72f else 1f)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = CircleShape,
                    color = if (isCompleted) cs.primary else Color.Transparent,
                    border = if (isCompleted) null else BorderStroke(2.dp, if (isOverdue) cs.error else cs.outline),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onStrikeOff),
                ) {
                    if (isCompleted) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(RemindMeIcons.Check, contentDescription = "Reopen", tint = cs.onPrimary, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = when {
                            isOverdue -> cs.error
                            isCompleted -> cs.onSurfaceVariant
                            else -> cs.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    reminder.description?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(RemindMeIcons.Delete, contentDescription = "Delete", tint = cs.error, modifier = Modifier.size(20.dp))
                }
            }

            val remaining = nextTrigger?.minus(now)
            if (!isCompleted && remaining != null && remaining in 1..COUNTDOWN_WINDOW_MS) {
                Surface(shape = RoundedCornerShape(16.dp), color = cs.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Rings in " + countdownText(remaining),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                            color = cs.onPrimaryContainer,
                        )
                        LinearProgressIndicator(
                            progress = { remaining.toFloat() / COUNTDOWN_WINDOW_MS },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(RemindMeIcons.Calendar, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp))
                    Text(
                        text = parseMillisToDeviceTimeFormat(reminder.dueDate),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = cs.onSurfaceVariant,
                    )
                }

                when {
                    isSnoozed && nextTrigger != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(RemindMeIcons.Snooze, contentDescription = null, tint = cs.tertiary, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Snoozed: ${parseMillisToDeviceTimeFormat(nextTrigger)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = cs.tertiary,
                        )
                    }
                    !isCompleted && isRecurring && nextTrigger != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(RemindMeIcons.Repeat, contentDescription = null, tint = cs.secondary, modifier = Modifier.size(14.dp))
                        Text(
                            text = "${formatRecurrence(reminder)} · ${parseMillisToDeviceTimeFormat(nextTrigger)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = cs.secondary,
                        )
                    }
                    isOverdue -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(RemindMeIcons.Warning, contentDescription = null, tint = cs.error, modifier = Modifier.size(14.dp))
                        Text("Overdue", style = MaterialTheme.typography.labelMedium, color = cs.error)
                    }
                    isCompleted -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(RemindMeIcons.Check, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp))
                        Text("Marked done", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(RemindMeIcons.Alarm, contentDescription = null, tint = cs.secondary, modifier = Modifier.size(14.dp))
                        Text("Alarm set", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private const val COUNTDOWN_WINDOW_MS = 24 * 60 * 60 * 1000L

private fun countdownText(ms: Long): String {
    val total = (ms + 999) / 1000
    return "%02d:%02d:%02d".format(total / 3600, total % 3600 / 60, total % 60)
}
