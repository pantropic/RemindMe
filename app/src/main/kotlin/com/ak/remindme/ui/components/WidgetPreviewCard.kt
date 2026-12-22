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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.logic.formatDayShort
import com.ak.remindme.core.logic.formatTimeMillis
import com.ak.remindme.core.logic.formatTimerClock
import com.ak.remindme.core.logic.formatTimerDaysHours
import com.ak.remindme.core.logic.getNextFutureReminder
import com.ak.remindme.core.logic.getThisWeeksReminders
import com.ak.remindme.core.logic.getTodaysReminders
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.WidgetColor
import com.ak.remindme.core.model.WidgetDesign
import com.ak.remindme.core.model.WidgetKind
import com.ak.remindme.core.model.WidgetShape
import com.ak.remindme.core.model.WidgetThemeMode
import com.ak.remindme.ui.theme.LocalIsDarkTheme
import com.ak.remindme.ui.theme.resolveWidgetColors

@Composable
fun WidgetPreviewCard(
    kind: WidgetKind,
    reminders: List<Reminder>,
    notes: List<Note>,
    now: Long,
    shape: WidgetShape = WidgetShape.ROUNDED,
    design: WidgetDesign = WidgetDesign.EXPRESSIVE,
    color: WidgetColor = WidgetColor.APP,
    themeMode: WidgetThemeMode = WidgetThemeMode.SYSTEM,
    noteId: String? = null,
    isPreview: Boolean = false,
    onStrikeOff: (Reminder) -> Unit = {},
    onOpenReminder: ((Reminder) -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onToggleWide: (() -> Unit)? = null,
    wide: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val appScheme = MaterialTheme.colorScheme
    val systemDark = LocalIsDarkTheme.current
    val wc = resolveWidgetColors(color, themeMode, appScheme, systemDark)

    val outerShape = ExpressiveWidgetShape(shape)
    val outerBg = when (design) {
        WidgetDesign.EXPRESSIVE -> if (themeMode == WidgetThemeMode.AMOLED) Color.Black else wc.primaryContainer
        WidgetDesign.TONAL -> wc.surface
        WidgetDesign.OUTLINED, WidgetDesign.SPLIT -> wc.surfaceInner
    }
    val outerFg = if (design == WidgetDesign.EXPRESSIVE && themeMode != WidgetThemeMode.AMOLED) wc.onPrimaryContainer else wc.onSurface
    val border = BorderStroke(
        width = if (design == WidgetDesign.OUTLINED) 2.dp else 1.dp,
        color = if (design == WidgetDesign.OUTLINED) wc.primary else wc.outline.copy(alpha = 0.35f),
    )

    val entries = if (kind == WidgetKind.TODAY) getTodaysReminders(reminders, now) else getThisWeeksReminders(reminders, now)
    val nextEntry = if (kind == WidgetKind.TIMER) getNextFutureReminder(reminders, now) else entries.firstOrNull()
    val remainingMs = nextEntry?.let { (it.triggerAt - now).coerceAtLeast(0L) } ?: 0L
    val timerReadout = when {
        nextEntry != null && remainingMs > AppConstants.MS_DAY -> formatTimerDaysHours(remainingMs)
        nextEntry != null -> formatTimerClock(remainingMs)
        isPreview -> formatTimerClock(2 * 3_600_000L + 14 * 60_000L + (59_000L - (now % 60_000L)))
        else -> "--:--"
    }
    val title = when (kind) {
        WidgetKind.TODAY -> "Today's Reminders"
        WidgetKind.WEEK -> "This Week's Reminders"
        WidgetKind.COMBINED -> "Reminders & Notes"
        WidgetKind.TIMER -> "Next Alarm Timer"
        WidgetKind.NOTE -> "Pinned Note"
    }

    val activeNotes = notes.filter { it.trashedAt == null && !it.archived }
    val singleNote = (noteId?.let { id -> activeNotes.firstOrNull { it.id == id } }) ?: activeNotes.firstOrNull()

    Surface(
        shape = outerShape,
        color = outerBg,
        border = border,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (design != WidgetDesign.SPLIT) {
                ExpressiveAccentShape(
                    shape = shape,
                    color = wc.primary.copy(alpha = 0.16f),
                    modifier = Modifier
                        .size(92.dp)
                        .align(Alignment.TopEnd),
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (design == WidgetDesign.SPLIT) Modifier.background(wc.primary).padding(horizontal = 16.dp, vertical = 12.dp) else Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val headerFg = if (design == WidgetDesign.SPLIT) wc.onPrimary else outerFg
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        if (kind != WidgetKind.TIMER) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (design == WidgetDesign.SPLIT) wc.primaryContainer else wc.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (kind == WidgetKind.NOTE) {
                                    Icon(RemindMeIcons.Notes, contentDescription = null, tint = if (design == WidgetDesign.SPLIT) wc.onPrimaryContainer else wc.onPrimary, modifier = Modifier.size(18.dp))
                                } else {
                                    Text("${if (entries.isNotEmpty()) entries.size else if (isPreview) 2 else 0}", color = if (design == WidgetDesign.SPLIT) wc.onPrimaryContainer else wc.onPrimary, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleSmall, color = headerFg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (kind == WidgetKind.NOTE) singleNote?.title ?: "Quick note preview" else if (nextEntry != null || isPreview) "Next in $timerReadout" else "All clear",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = headerFg.copy(alpha = 0.75f),
                                maxLines = 1,
                            )
                        }
                    }

                    if (!isPreview) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            onEdit?.let {
                                IconButton(onClick = it, modifier = Modifier.size(30.dp)) {
                                    Icon(RemindMeIcons.Edit, contentDescription = "Customize", tint = headerFg, modifier = Modifier.size(16.dp))
                                }
                            }
                            onToggleWide?.let {
                                Text(
                                    text = if (wide) "1×" else "2×",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = headerFg,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = it)
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                )
                            }
                            onRemove?.let {
                                IconButton(onClick = it, modifier = Modifier.size(30.dp)) {
                                    Icon(RemindMeIcons.Close, contentDescription = "Remove", tint = headerFg, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = if (design == WidgetDesign.SPLIT) 12.dp else 0.dp)) {
                    when (kind) {
                        WidgetKind.TIMER -> {
                            val progress = if (nextEntry != null) {
                                val window = if (remainingMs > 3L * AppConstants.MS_HOUR) AppConstants.MS_DAY else 2L * AppConstants.MS_HOUR
                                (1f - (remainingMs.toFloat() / window.toFloat())).coerceIn(0.06f, 1f)
                            } else if (isPreview) 0.68f else 0.08f
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Box(modifier = Modifier.size(88.dp), contentAlignment = Alignment.Center) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawCircle(color = outerFg.copy(alpha = 0.14f), style = Stroke(width = 14f))
                                        drawArc(
                                            color = wc.primary,
                                            startAngle = -90f,
                                            sweepAngle = 360f * progress,
                                            useCenter = false,
                                            style = Stroke(width = 14f, cap = StrokeCap.Round),
                                        )
                                    }
                                    Text(timerReadout, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold), color = outerFg)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Next upcoming alarm", style = MaterialTheme.typography.labelSmall, color = outerFg.copy(alpha = 0.65f))
                                    Text(
                                        nextEntry?.reminder?.title ?: if (isPreview) "Morning workout" else "No alarm set",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = outerFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        nextEntry?.let { "${formatDayShort(it.triggerAt, now)} · ${formatTimeMillis(it.triggerAt)}" }
                                            ?: if (isPreview) "Today · 07:30 AM" else "Tap + to add one",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = outerFg.copy(alpha = 0.72f),
                                    )
                                }
                            }
                        }

                        WidgetKind.NOTE -> {
                            Surface(shape = RoundedCornerShape(18.dp), color = wc.surfaceInner, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (singleNote == null) {
                                        Text("Create a note to pin it here", style = MaterialTheme.typography.bodySmall, color = wc.onMuted)
                                    } else if (singleNote.locked || singleNote.lockedEnvelope != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(RemindMeIcons.Lock, contentDescription = null, tint = wc.primary, modifier = Modifier.size(16.dp))
                                            Text("Encrypted note", style = MaterialTheme.typography.bodySmall, color = wc.onMuted)
                                        }
                                    } else {
                                        Text(singleNote.title.ifBlank { "Untitled note" }, style = MaterialTheme.typography.titleSmall, color = wc.onSurface, maxLines = 1)
                                        singleNote.blocks.filter { it.type != NoteBlockType.DIVIDER && it.type != NoteBlockType.SKETCH }.take(3).forEach { b ->
                                            val prefix = if (b.type == NoteBlockType.CHECKBOX) (if (b.checked == true) "☑ " else "☐ ") else ""
                                            Text("$prefix${b.text}", style = MaterialTheme.typography.bodySmall, color = wc.onMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            Surface(shape = RoundedCornerShape(18.dp), color = wc.surfaceInner.copy(alpha = 0.9f), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val visible = entries.take(3)
                                    if (visible.isEmpty()) {
                                        if (isPreview) {
                                            Text("○ Team sync · 10:30 AM", style = MaterialTheme.typography.bodySmall, color = wc.onSurface)
                                            Text("○ Evening walk · 06:00 PM", style = MaterialTheme.typography.bodySmall, color = wc.onSurface)
                                        } else {
                                            Text(if (kind == WidgetKind.TODAY) "No alarms left today" else "No upcoming alarms this week", style = MaterialTheme.typography.bodySmall, color = wc.onMuted)
                                        }
                                    } else {
                                        visible.forEach { entry ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = !isPreview) { onOpenReminder?.invoke(entry.reminder) },
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.Transparent,
                                                    border = BorderStroke(2.dp, wc.primary),
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .clickable(enabled = !isPreview) { onStrikeOff(entry.reminder) },
                                                ) {}
                                                Text(entry.reminder.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = wc.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                Text(
                                                    if (kind == WidgetKind.TODAY) formatTimeMillis(entry.triggerAt) else formatDayShort(entry.triggerAt, now),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                    color = wc.onMuted,
                                                )
                                            }
                                        }
                                    }
                                    if (kind == WidgetKind.COMBINED && activeNotes.isNotEmpty()) {
                                        Spacer(Modifier.height(2.dp))
                                        val note = activeNotes.first()
                                        Text(
                                            text = if (note.locked || note.lockedEnvelope != null) "🔒 Encrypted note" else "Note: ${note.title.ifBlank { "Untitled" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = wc.primary,
                                            maxLines = 1,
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
