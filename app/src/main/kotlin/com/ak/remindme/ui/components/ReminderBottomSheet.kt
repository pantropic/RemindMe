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

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Switch
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.logic.formatDate
import com.ak.remindme.core.logic.formatInterval
import com.ak.remindme.core.logic.formatTime
import com.ak.remindme.core.logic.getPatternLabel
import com.ak.remindme.core.logic.getUnitLabel
import com.ak.remindme.core.logic.nextRegularOccurrence
import com.ak.remindme.core.logic.splitInterval
import com.ak.remindme.core.model.RecurrencePattern
import com.ak.remindme.core.model.RecurrenceUnit
import com.ak.remindme.core.model.Reminder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderBottomSheet(
    reminder: Reminder?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String?,
        dueDate: Long,
        recurrencePattern: RecurrencePattern?,
        recurrenceIntervalMillis: Long?,
        persistent: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(reminder?.title ?: "") }
    var description by remember { mutableStateOf(reminder?.description ?: "") }
    val recurring = reminder?.recurrencePattern != null && reminder.recurrencePattern != RecurrencePattern.NONE
    val initialMillis = remember(reminder) {
        reminder?.let {
            val now = System.currentTimeMillis()
            if (recurring) nextRegularOccurrence(it, now) else it.snoozedUntil?.takeIf { s -> s > now } ?: it.dueDate
        }
    }
    var dueDateTime by remember {
        mutableStateOf(
            if (initialMillis != null) {
                Instant.ofEpochMilli(initialMillis).atZone(zone).toLocalDateTime()
            } else {
                val base = LocalDateTime.now().plusHours(1).withSecond(0).withNano(0)
                val roundedMin = ((base.minute + 4) / 5) * 5
                if (roundedMin >= 60) base.plusHours(1).withMinute(0) else base.withMinute(roundedMin)
            },
        )
    }
    var pattern by remember { mutableStateOf(reminder?.recurrencePattern) }
    val initialCustom = remember(reminder) {
        if (reminder?.recurrencePattern == RecurrencePattern.CUSTOM && reminder.recurrenceIntervalMillis != null) {
            splitInterval(reminder.recurrenceIntervalMillis!!).let { it.first.toString() to it.second }
        } else {
            "" to RecurrenceUnit.MINUTES
        }
    }
    var customCount by remember { mutableStateOf(initialCustom.first) }
    var customUnit by remember { mutableStateOf(initialCustom.second) }
    var persistent by remember { mutableStateOf(reminder?.persistent ?: false) }
    var showPatternMenu by remember { mutableStateOf(false) }
    var showUnitMenu by remember { mutableStateOf(false) }

    val parsedCount = customCount.toIntOrNull()
    val customIntervalMs = if (parsedCount != null && parsedCount > 0) parsedCount * customUnit.unitMillis else null
    val pickedMillis = dueDateTime.atZone(zone).toInstant().toEpochMilli()
    val untouched = reminder != null && recurring && pattern == reminder.recurrencePattern &&
        dueDateTime == initialMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime() }
    val dueMillis = if (untouched) reminder!!.dueDate else pickedMillis
    val valid = (untouched || pickedMillis > System.currentTimeMillis()) &&
        title.trim().isNotEmpty() &&
        (pattern != RecurrencePattern.CUSTOM || (parsedCount != null && parsedCount > 0))

    LaunchedEffect(pickedMillis) {
        if (initialMillis != null && pickedMillis > initialMillis + 60_000L) persistent = false
    }
    val cs = MaterialTheme.colorScheme

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = cs.surfaceContainerLow) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (reminder != null) "Edit reminder" else "New reminder",
                style = MaterialTheme.typography.headlineMedium,
                color = cs.onSurface,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            PinToggle(
                checked = persistent,
                glow = !persistent && reminder == null && title.trim().length >= 3,
                onCheckedChange = { persistent = it },
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("In 25 min" to 25L, "In 1 hour" to 60L, "In 3 hours" to 180L, "Tomorrow" to 1440L).forEach { (label, min) ->
                    Surface(
                        shape = CircleShape,
                        color = cs.secondaryContainer,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                dueDateTime = LocalDateTime.now().plusMinutes(min).withSecond(0).withNano(0)
                            },
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = cs.onSecondaryContainer, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }

            Surface(shape = RoundedCornerShape(24.dp), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d -> dueDateTime = dueDateTime.withYear(y).withMonth(m + 1).withDayOfMonth(d) },
                                    dueDateTime.year,
                                    dueDateTime.monthValue - 1,
                                    dueDateTime.dayOfMonth,
                                ).show()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(RemindMeIcons.Calendar, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                            Text("Date", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(formatDate(dueDateTime), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                TimePickerDialog(
                                    context,
                                    { _, h, min -> dueDateTime = dueDateTime.withHour(h).withMinute(min).withSecond(0) },
                                    dueDateTime.hour,
                                    dueDateTime.minute,
                                    false,
                                ).show()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(RemindMeIcons.Alarm, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                            Text("Time", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(formatTime(dueDateTime), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace))
                    }

                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant)

                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPatternMenu = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(RemindMeIcons.Repeat, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                                Text("Repeat", style = MaterialTheme.typography.titleSmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (pattern == RecurrencePattern.CUSTOM) formatInterval(customIntervalMs) else getPatternLabel(pattern),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Icon(RemindMeIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(expanded = showPatternMenu, onDismissRequest = { showPatternMenu = false }) {
                            RecurrencePattern.entries.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(getPatternLabel(p)) },
                                    onClick = {
                                        pattern = if (p == RecurrencePattern.NONE) null else p
                                        showPatternMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (pattern == RecurrencePattern.CUSTOM) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customCount,
                        onValueChange = { customCount = it.filter(Char::isDigit).take(4) },
                        label = { Text("Repeat every") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = cs.secondaryContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showUnitMenu = true },
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(getUnitLabel(customUnit), style = MaterialTheme.typography.labelLarge, color = cs.onSecondaryContainer)
                                Icon(RemindMeIcons.ChevronDown, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(16.dp))
                            }
                        }
                        DropdownMenu(expanded = showUnitMenu, onDismissRequest = { showUnitMenu = false }) {
                            RecurrenceUnit.entries.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(getUnitLabel(u)) },
                                    onClick = {
                                        customUnit = u
                                        showUnitMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (dueMillis <= System.currentTimeMillis()) {
                Text("Choose a future date and time to schedule this alarm.", style = MaterialTheme.typography.bodySmall, color = cs.error)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(
                    enabled = valid,
                    onClick = {
                        onSave(
                            title.trim(),
                            description.trim().ifEmpty { null },
                            dueMillis,
                            pattern,
                            if (pattern == RecurrencePattern.CUSTOM) customIntervalMs else null,
                            persistent,
                        )
                    },
                    shape = CircleShape,
                ) {
                    Text("Save")
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun PinToggle(checked: Boolean, glow: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val pulse by rememberInfiniteTransition(label = "pin_glow").animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pin_glow_alpha",
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (glow) cs.primaryContainer.copy(alpha = 0.25f + pulse * 0.35f) else cs.surfaceContainer,
        border = if (glow) BorderStroke(2.dp, cs.primary.copy(alpha = pulse)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Keep in notifications", style = MaterialTheme.typography.titleSmall)
                Text("Stays pinned with a countdown until it is due", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}