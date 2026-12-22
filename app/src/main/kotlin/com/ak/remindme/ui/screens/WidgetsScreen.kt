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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.WidgetColor
import com.ak.remindme.core.model.WidgetDesign
import com.ak.remindme.core.model.WidgetKind
import com.ak.remindme.core.model.WidgetShape
import com.ak.remindme.core.model.WidgetThemeMode
import com.ak.remindme.ui.components.RemindMeIcons
import com.ak.remindme.ui.components.WidgetCustomizerSheet
import com.ak.remindme.ui.components.WidgetPreviewCard

private data class CatalogEntry(
    val kind: WidgetKind,
    val title: String,
    val description: String,
    val defaultShape: WidgetShape,
    val defaultDesign: WidgetDesign,
    val defaultColor: WidgetColor,
    val defaultWide: Boolean,
)

private val GALLERY = listOf(
    CatalogEntry(WidgetKind.TODAY, "Today's Reminders", "Upcoming alarms due today with instant strike-off.", WidgetShape.ROUNDED, WidgetDesign.EXPRESSIVE, WidgetColor.APP, false),
    CatalogEntry(WidgetKind.WEEK, "This Week's Reminders", "Your next 7 days at a glance with early completion.", WidgetShape.BLOB, WidgetDesign.TONAL, WidgetColor.SAGE, false),
    CatalogEntry(WidgetKind.COMBINED, "Reminders & Notes", "Upcoming alarms paired with pinned Keep-style notes.", WidgetShape.SLANTED, WidgetDesign.SPLIT, WidgetColor.OCEAN, true),
    CatalogEntry(WidgetKind.TIMER, "Next Alarm Timer", "Live countdown readout to your next scheduled alarm (any future date).", WidgetShape.ARCH, WidgetDesign.EXPRESSIVE, WidgetColor.ROSE, false),
    CatalogEntry(WidgetKind.NOTE, "Pinned Note", "Pin a selected checklist or note right on your home screen.", WidgetShape.SCALLOP, WidgetDesign.EXPRESSIVE, WidgetColor.AMBER, false),
)

@Composable
fun WidgetsScreen(
    widgets: List<HomeWidgetConfig>,
    reminders: List<Reminder>,
    notes: List<Note>,
    now: Long,
    onAddWidget: (HomeWidgetConfig) -> Unit,
    onUpdateWidget: (HomeWidgetConfig) -> Unit,
    onRemoveWidget: (String) -> Unit,
    onToggleWide: (String) -> Unit,
    onPinToLauncher: (HomeWidgetConfig) -> Unit,
    onStrikeOff: (Reminder) -> Unit,
    onOpenReminder: (Reminder) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var sheetState by remember { mutableStateOf<Pair<Boolean, HomeWidgetConfig>?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text(
                "Preview each Material 3 Expressive widget with live countdown timers, customize its shape, design, color, and Light / Dark grey / AMOLED surface, then pin it directly to your home screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }

        item {
            Text("Widget Gallery · Live Previews", style = MaterialTheme.typography.labelLarge, color = cs.primary)
        }

        items(GALLERY, key = { it.kind.name }) { entry ->
            val defaultCfg = HomeWidgetConfig(
                id = "draft-${entry.kind.name.lowercase()}",
                kind = entry.kind,
                wide = entry.defaultWide,
                shape = entry.defaultShape,
                design = entry.defaultDesign,
                color = entry.defaultColor,
                themeMode = WidgetThemeMode.SYSTEM,
            )
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WidgetPreviewCard(
                        kind = entry.kind,
                        reminders = reminders,
                        notes = notes,
                        now = now,
                        shape = entry.defaultShape,
                        design = entry.defaultDesign,
                        color = entry.defaultColor,
                        isPreview = true,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium)
                        Text(entry.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onPinToLauncher(defaultCfg) }, shape = CircleShape, modifier = Modifier.weight(1f)) {
                            Icon(RemindMeIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add to home")
                        }
                        FilledTonalButton(onClick = { sheetState = false to defaultCfg }, shape = CircleShape) {
                            Icon(RemindMeIcons.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Customize")
                        }
                    }
                }
            }
        }

        item {
            Text("On your dashboard · ${widgets.size}", style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.padding(top = 8.dp))
        }

        items(widgets, key = { it.id }) { widget ->
            WidgetPreviewCard(
                kind = widget.kind,
                reminders = reminders,
                notes = notes,
                now = now,
                shape = widget.shape,
                design = widget.design,
                color = widget.color,
                themeMode = widget.themeMode,
                noteId = widget.noteId,
                wide = widget.wide,
                onStrikeOff = onStrikeOff,
                onOpenReminder = onOpenReminder,
                onEdit = { sheetState = true to widget },
                onToggleWide = { onToggleWide(widget.id) },
                onRemove = { onRemoveWidget(widget.id) },
            )
        }
    }

    sheetState?.let { (isEdit, cfg) ->
        WidgetCustomizerSheet(
            isEdit = isEdit,
            initial = cfg,
            reminders = reminders,
            notes = notes,
            now = now,
            onDismiss = { sheetState = null },
            onConfirm = { updated ->
                if (isEdit) onUpdateWidget(updated) else onAddWidget(updated)
                sheetState = null
            },
            onPinToLauncher = { pinCfg ->
                onPinToLauncher(pinCfg)
                if (!isEdit) onAddWidget(pinCfg)
                sheetState = null
            },
        )
    }
}
