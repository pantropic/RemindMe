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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.WidgetCatalog
import com.ak.remindme.core.model.WidgetKind

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WidgetCustomizerSheet(
    isEdit: Boolean,
    initial: HomeWidgetConfig,
    reminders: List<Reminder>,
    notes: List<Note>,
    now: Long,
    onDismiss: () -> Unit,
    onConfirm: (HomeWidgetConfig) -> Unit,
    onPinToLauncher: (HomeWidgetConfig) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var draft by remember(initial) { mutableStateOf(initial) }
    val availableNotes = notes.filter { it.trashedAt == null && !it.archived }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(if (isEdit) "Edit widget" else "Customize widget", style = MaterialTheme.typography.headlineMedium)

            Surface(shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    WidgetPreviewCard(
                        kind = draft.kind,
                        reminders = reminders,
                        notes = notes,
                        now = now,
                        shape = draft.shape,
                        design = draft.design,
                        color = draft.color,
                        themeMode = draft.themeMode,
                        noteId = draft.noteId,
                        wide = draft.wide,
                        isPreview = true,
                    )
                }
            }

            Text("Shape", style = MaterialTheme.typography.labelLarge, color = cs.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetCatalog.shapes.forEach { s ->
                    val active = draft.shape == s.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) cs.primaryContainer else cs.surfaceContainer,
                        border = if (active) BorderStroke(2.dp, cs.primary) else null,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { draft = draft.copy(shape = s.id) },
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ShapeGlyphIcon(s.id, if (active) cs.onPrimaryContainer else cs.onSurfaceVariant, Modifier.size(22.dp))
                            Text(s.label, style = MaterialTheme.typography.labelSmall, color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant)
                        }
                    }
                }
            }

            Text("Design", style = MaterialTheme.typography.labelLarge, color = cs.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetCatalog.designs.forEach { d ->
                    val active = draft.design == d.id
                    Surface(
                        shape = CircleShape,
                        color = if (active) cs.primary else cs.surfaceContainerHighest,
                        modifier = Modifier.clip(CircleShape).clickable { draft = draft.copy(design = d.id) },
                    ) {
                        Text(d.label, style = MaterialTheme.typography.labelLarge, color = if (active) cs.onPrimary else cs.onSurface, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }

            Text("Surface mode", style = MaterialTheme.typography.labelLarge, color = cs.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetCatalog.themeModes.forEach { m ->
                    val active = draft.themeMode == m.id
                    Surface(
                        shape = CircleShape,
                        color = if (active) cs.secondaryContainer else cs.surfaceContainerHighest,
                        modifier = Modifier.clip(CircleShape).clickable { draft = draft.copy(themeMode = m.id) },
                    ) {
                        Text(m.label, style = MaterialTheme.typography.labelLarge, color = if (active) cs.onSecondaryContainer else cs.onSurface, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }

            Text("Color", style = MaterialTheme.typography.labelLarge, color = cs.primary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WidgetCatalog.colors.forEach { c ->
                    val active = draft.color == c.id
                    Surface(
                        shape = CircleShape,
                        color = if (active) cs.primaryContainer else cs.surfaceContainer,
                        modifier = Modifier.clip(CircleShape).clickable { draft = draft.copy(color = c.id) },
                    ) {
                        Row(modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(c.swatchArgb?.let { Color(it) } ?: cs.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (active) Icon(RemindMeIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                            Text(c.label, style = MaterialTheme.typography.labelMedium, color = if (active) cs.onPrimaryContainer else cs.onSurface)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Size", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                listOf(false to "Compact (1×)", true to "Wide (2×)").forEach { (isWide, label) ->
                    val active = draft.wide == isWide
                    Surface(
                        shape = CircleShape,
                        color = if (active) cs.primary else cs.surfaceContainerHighest,
                        modifier = Modifier.clip(CircleShape).clickable { draft = draft.copy(wide = isWide) },
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) cs.onPrimary else cs.onSurface, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }

            if (draft.kind == WidgetKind.NOTE && availableNotes.isNotEmpty()) {
                Text("Pinned note", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableNotes.take(8).forEach { n ->
                        val active = (draft.noteId ?: availableNotes.first().id) == n.id
                        Surface(
                            shape = CircleShape,
                            color = if (active) cs.primaryContainer else cs.surfaceContainerHighest,
                            modifier = Modifier.clip(CircleShape).clickable { draft = draft.copy(noteId = n.id) },
                        ) {
                            Text(
                                text = n.title.ifBlank { "Untitled" },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) cs.onPrimaryContainer else cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { onPinToLauncher(draft) }, shape = CircleShape) {
                    Icon(RemindMeIcons.Widgets, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pin to launcher")
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(onClick = { onConfirm(draft) }, shape = CircleShape) {
                    Text(if (isEdit) "Save" else "Add")
                }
            }
        }
    }
}
