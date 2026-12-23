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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ak.remindme.core.logic.formatDateMillis
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.LockedNoteAccent
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.NoteColor
import com.ak.remindme.core.model.NoteColorMode
import com.ak.remindme.core.model.NoteViewMode
import com.ak.remindme.ui.components.BlossomBadge
import com.ak.remindme.ui.components.LockModalMode
import com.ak.remindme.ui.components.NoteLockDialog
import com.ak.remindme.ui.components.RemindMeIcons
import com.ak.remindme.ui.components.formatInlineMarkdown
import com.ak.remindme.ui.theme.AppPalettes
import com.ak.remindme.ui.theme.LocalDarkSurface
import com.ak.remindme.ui.theme.LocalIsDarkTheme

private sealed interface NotesFilter {
    data object All : NotesFilter
    data object Pinned : NotesFilter
    data object Checklists : NotesFilter
    data object Locked : NotesFilter
    data object Archive : NotesFilter
    data object Trash : NotesFilter
    data class Label(val name: String) : NotesFilter
}

private data class FolderItem(val label: String, val count: Int, val icon: ImageVector, val filter: NotesFilter)

@Composable
fun NotesScreen(
    notes: List<Note>,
    labels: List<String>,
    unlockedNotes: Map<String, Note>,
    noteColorMode: NoteColorMode,
    noteViewMode: NoteViewMode,
    lockedNoteAccent: LockedNoteAccent,
    autoOpenNoteId: String?,
    onEditorOpenChange: (Boolean) -> Unit,
    onConsumeAutoOpen: () -> Unit,
    onNoteViewModeChange: (NoteViewMode) -> Unit,
    onAddLabel: (String) -> Unit,
    onCreateNote: (NoteBlockType, String) -> Unit,
    onSaveNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onToggleCheckbox: (Note, String) -> Unit,
    onToggleArchive: (Note) -> Unit,
    onDuplicate: (Note) -> Unit,
    onTrash: (Note) -> Unit,
    onRestoreFromTrash: (Note) -> Unit,
    onDeletePermanently: (Note) -> Unit,
    onEmptyTrash: () -> Unit,
    onLockNote: suspend (Note, String, Boolean) -> Unit,
    onUnlockNote: suspend (Note, String) -> String?,
    onRelockNote: (String, Note) -> Unit,
    onRemoveLock: suspend (Note, String) -> String?,
    onExportNoteMd: (Note) -> Unit,
    onExportAllMd: (List<Note>) -> Unit,
    onRecoverNote: (Note) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var quickTitle by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<NotesFilter>(NotesFilter.All) }
    var selectedNoteId by remember { mutableStateOf<String?>(null) }
    var unlockTarget by remember { mutableStateOf<Note?>(null) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }

    LaunchedEffect(autoOpenNoteId) {
        if (autoOpenNoteId != null) {
            selectedNoteId = autoOpenNoteId
            onConsumeAutoOpen()
        }
    }

    val activeAll = notes.filter { it.trashedAt == null && !it.archived }
    val folders = listOf(
        FolderItem("All notes", activeAll.size, RemindMeIcons.Notes, NotesFilter.All),
        FolderItem("Pinned", activeAll.count { it.pinned }, RemindMeIcons.Pin, NotesFilter.Pinned),
        FolderItem("Checklists", activeAll.count { !it.locked && it.lockedEnvelope == null && it.blocks.any { b -> b.type == NoteBlockType.CHECKBOX } }, RemindMeIcons.CheckboxOutline, NotesFilter.Checklists),
        FolderItem("Locked", notes.count { it.trashedAt == null && (it.locked || it.lockedEnvelope != null) }, RemindMeIcons.Lock, NotesFilter.Locked),
        FolderItem("Archive", notes.count { it.trashedAt == null && it.archived }, RemindMeIcons.Archive, NotesFilter.Archive),
        FolderItem("Trash", notes.count { it.trashedAt != null }, RemindMeIcons.Delete, NotesFilter.Trash),
    )

    val filtered = remember(notes, filter, query, unlockedNotes) {
        val q = query.trim().lowercase()
        notes.filter { n ->
            val matchFolder = when (val f = filter) {
                NotesFilter.Trash -> n.trashedAt != null
                NotesFilter.Archive -> n.trashedAt == null && n.archived
                NotesFilter.Locked -> n.trashedAt == null && (n.locked || n.lockedEnvelope != null)
                NotesFilter.All -> n.trashedAt == null && !n.archived
                NotesFilter.Pinned -> n.trashedAt == null && !n.archived && n.pinned
                NotesFilter.Checklists -> n.trashedAt == null && !n.archived && !n.locked && n.lockedEnvelope == null && n.blocks.any { it.type == NoteBlockType.CHECKBOX }
                is NotesFilter.Label -> n.trashedAt == null && !n.archived && f.name in n.labels
            }
            if (!matchFolder) return@filter false
            if (q.isEmpty()) return@filter true
            val eff = unlockedNotes[n.id] ?: n
            eff.title.lowercase().contains(q) ||
                eff.labels.any { it.lowercase().contains(q) } ||
                (!eff.locked && eff.blocks.any { it.text.lowercase().contains(q) })
        }
    }

    val activeNoteRaw = selectedNoteId?.let { id -> notes.firstOrNull { it.id == id } }
    val activeNote = activeNoteRaw?.let { raw ->
        unlockedNotes[raw.id] ?: if (raw.locked || raw.lockedEnvelope != null) null else raw
    }

    LaunchedEffect(activeNote != null) { onEditorOpenChange(activeNote != null) }

    if (activeNote != null) {
        NoteEditorScreen(
            note = activeNote,
            allLabels = labels,
            noteColorMode = noteColorMode,
            lockedNoteAccent = lockedNoteAccent,
            onAddLabel = onAddLabel,
            onSaveDraft = onSaveNote,
            onClose = { selectedNoteId = null },
            onToggleArchive = onToggleArchive,
            onDuplicate = onDuplicate,
            onTrash = { onTrash(it); selectedNoteId = null },
            onRestoreFromTrash = onRestoreFromTrash,
            onDeletePermanently = { onDeletePermanently(it); selectedNoteId = null },
            onLockNote = { n, pw, hide ->
                onLockNote(n, pw, hide)
                selectedNoteId = null
            },
            onRelockSession = { id, latestDraft ->
                onRelockNote(id, latestDraft)
                selectedNoteId = null
            },
            onRemoveLock = onRemoveLock,
            onExportMarkdown = onExportNoteMd,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = quickTitle,
                onValueChange = { quickTitle = it },
                placeholder = { Text("Take a note…") },
                singleLine = true,
                shape = CircleShape,
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onCreateNote(NoteBlockType.CHECKBOX, ""); }) {
                            Icon(RemindMeIcons.CheckboxOutline, contentDescription = "New checklist", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onCreateNote(NoteBlockType.PARAGRAPH, quickTitle.trim()); quickTitle = "" }) {
                            Icon(RemindMeIcons.Add, contentDescription = "New note", tint = cs.primary, modifier = Modifier.size(22.dp))
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )

            IconButton(
                onClick = {
                    onNoteViewModeChange(if (noteViewMode == NoteViewMode.GRID) NoteViewMode.LIST else NoteViewMode.GRID)
                },
            ) {
                Icon(
                    if (noteViewMode == NoteViewMode.GRID) RemindMeIcons.ListView else RemindMeIcons.GridView,
                    contentDescription = if (noteViewMode == NoteViewMode.GRID) "Switch to list view" else "Switch to grid view",
                    tint = cs.onSurfaceVariant,
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search notes") },
                singleLine = true,
                leadingIcon = { Icon(RemindMeIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                shape = CircleShape,
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = cs.secondaryContainer,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = filtered.isNotEmpty()) {
                        onExportAllMd(filtered.map { unlockedNotes[it.id] ?: it })
                    },
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(RemindMeIcons.Download, contentDescription = "Export all .md", tint = cs.onSecondaryContainer, modifier = Modifier.size(18.dp))
                    Text(".md", style = MaterialTheme.typography.labelLarge, color = cs.onSecondaryContainer)
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            folders.forEach { item ->
                val active = filter == item.filter
                Surface(
                    shape = CircleShape,
                    color = if (active) cs.secondaryContainer else cs.surfaceContainerLow,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { filter = item.filter },
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(item.icon, contentDescription = null, tint = if (active) cs.onSecondaryContainer else cs.onSurfaceVariant, modifier = Modifier.size(15.dp))
                        Text(item.label, style = MaterialTheme.typography.labelLarge, color = if (active) cs.onSecondaryContainer else cs.onSurfaceVariant)
                        Text("${item.count}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = (if (active) cs.onSecondaryContainer else cs.onSurfaceVariant).copy(alpha = 0.7f))
                    }
                }
            }
            labels.forEach { lbl ->
                val target = NotesFilter.Label(lbl)
                val active = filter == target
                Surface(
                    shape = CircleShape,
                    color = if (active) cs.primaryContainer else cs.surfaceContainerLow,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { filter = target },
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(RemindMeIcons.Label, contentDescription = null, tint = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Text(lbl, style = MaterialTheme.typography.labelLarge, color = if (active) cs.onPrimaryContainer else cs.onSurfaceVariant)
                    }
                }
            }
        }

        if (filter == NotesFilter.Trash && notes.any { it.trashedAt != null }) {
            Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Deleted notes stay here until emptied.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    TextButton(onClick = { confirmEmptyTrash = true }) {
                        Text("Empty trash", color = cs.error)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Surface(shape = RoundedCornerShape(28.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(vertical = 48.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        BlossomBadge(cs.tertiaryContainer, Modifier.fillMaxSize())
                        Icon(RemindMeIcons.Notes, contentDescription = null, tint = cs.onTertiaryContainer, modifier = Modifier.size(30.dp))
                    }
                    Text(
                        if (query.isNotBlank()) "No notes match “$query”" else "No notes here yet",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "Capture checklists, rich text, code snippets, or sketches in full screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    if (filter == NotesFilter.All && query.isBlank()) {
                        Button(onClick = { onCreateNote(NoteBlockType.PARAGRAPH, "") }, shape = CircleShape) {
                            Icon(RemindMeIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create note")
                        }
                    }
                }
            }
        } else if (noteViewMode == NoteViewMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 165.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 100.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(filtered, key = { it.id }) { note ->
                    NoteCardItem(
                        note = note,
                        displayNote = unlockedNotes[note.id] ?: note,
                        isLockedSealed = (note.locked || note.lockedEnvelope != null) && unlockedNotes[note.id] == null,
                        noteColorMode = noteColorMode,
                        lockedNoteAccent = lockedNoteAccent,
                        onOpen = {
                            if ((note.locked || note.lockedEnvelope != null) && unlockedNotes[note.id] == null) {
                                unlockTarget = note
                            } else {
                                selectedNoteId = note.id
                            }
                        },
                        onTogglePin = { onTogglePin(note) },
                        onToggleCheckbox = { blockId -> onToggleCheckbox(unlockedNotes[note.id] ?: note, blockId) },
                        onRestore = { onRestoreFromTrash(note) },
                        onTrash = { onTrash(note) },
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 100.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(filtered, key = { it.id }) { note ->
                    NoteCardItem(
                        note = note,
                        displayNote = unlockedNotes[note.id] ?: note,
                        isLockedSealed = (note.locked || note.lockedEnvelope != null) && unlockedNotes[note.id] == null,
                        noteColorMode = noteColorMode,
                        lockedNoteAccent = lockedNoteAccent,
                        onOpen = {
                            if ((note.locked || note.lockedEnvelope != null) && unlockedNotes[note.id] == null) {
                                unlockTarget = note
                            } else {
                                selectedNoteId = note.id
                            }
                        },
                        onTogglePin = { onTogglePin(note) },
                        onToggleCheckbox = { blockId -> onToggleCheckbox(unlockedNotes[note.id] ?: note, blockId) },
                        onRestore = { onRestoreFromTrash(note) },
                        onTrash = { onTrash(note) },
                    )
                }
            }
        }
    }

    if (confirmEmptyTrash) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            title = { Text("Empty trash?") },
            text = { Text("All notes in Trash are deleted permanently, on every synced device. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { confirmEmptyTrash = false; selectedNoteId = null; onEmptyTrash() }) {
                    Text("Delete permanently", color = cs.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmEmptyTrash = false }) { Text("Cancel") } },
        )
    }

    unlockTarget?.let { target ->
        NoteLockDialog(
            mode = LockModalMode.UNLOCK,
            noteTitle = target.title.ifBlank { "Encrypted note" },
            onDismiss = { unlockTarget = null },
            onConfirmLock = { _, _ -> },
            onConfirmUnlock = { pw ->
                val err = onUnlockNote(target, pw)
                if (err == null) {
                    val id = target.id
                    unlockTarget = null
                    selectedNoteId = id
                }
                err
            },
            onConfirmRemove = { null },
            onForgotPassword = {
                unlockTarget = null
                onRecoverNote(target)
            },
        )
    }
}

@Composable
private fun NoteCardItem(
    note: Note,
    displayNote: Note,
    isLockedSealed: Boolean,
    noteColorMode: NoteColorMode,
    lockedNoteAccent: LockedNoteAccent,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleCheckbox: (String) -> Unit,
    onRestore: () -> Unit,
    onTrash: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val darkSurface = LocalDarkSurface.current
    val isLocked = note.locked || note.lockedEnvelope != null
    val lockAccent = Color(AppConstants.getLockedNoteAccentArgb(lockedNoteAccent))
    val useCustomColor = noteColorMode == NoteColorMode.CUSTOM
    val cardBg = if (useCustomColor) AppPalettes.noteSurfaceColor(note.color, isDark, darkSurface, cs.surfaceContainerLow) else cs.surfaceContainerLow
    val cardFg = if (useCustomColor) AppPalettes.noteContentColor(isDark) else cs.onSurface

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = if (useCustomColor && note.color != NoteColor.DEFAULT) null else BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpen),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(end = 0.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .fillMaxHeight()
                            .background(lockAccent),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .padding(start = if (isLocked) 18.dp else 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isLockedSealed) note.title.ifBlank { "Locked note" } else displayNote.title.ifBlank { "Untitled note" },
                        style = MaterialTheme.typography.titleMedium,
                        color = cardFg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isLocked) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(lockAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(RemindMeIcons.Lock, contentDescription = "Locked", tint = lockAccent, modifier = Modifier.size(13.dp))
                        }
                    }
                    if (note.trashedAt == null && !isLockedSealed) {
                        IconButton(onClick = onTogglePin, modifier = Modifier.size(26.dp)) {
                            Icon(RemindMeIcons.Pin, contentDescription = "Pin", tint = if (note.pinned) cs.primary else cardFg.copy(alpha = 0.6f), modifier = Modifier.size(15.dp))
                        }
                    }
                }

                if (isLockedSealed) {
                    Surface(shape = RoundedCornerShape(14.dp), color = cardFg.copy(alpha = 0.06f), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(RemindMeIcons.Lock, contentDescription = null, tint = lockAccent, modifier = Modifier.size(22.dp))
                            Text("Password protected", style = MaterialTheme.typography.labelMedium, color = cardFg.copy(alpha = 0.85f))
                            Text("Tap to unlock", style = MaterialTheme.typography.bodySmall, color = cardFg.copy(alpha = 0.6f))
                        }
                    }
                } else {
                    val previewBlocks = displayNote.blocks.filter { it.type != NoteBlockType.CHECKBOX || it.checked != true }.take(4)
                    val checkedCount = displayNote.blocks.count { it.type == NoteBlockType.CHECKBOX && it.checked == true }
                    previewBlocks.forEach { block ->
                        if (block.type == NoteBlockType.CHECKBOX) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .clickable { onToggleCheckbox(block.id) },
                                ) {
                                    Surface(shape = RoundedCornerShape(3.dp), color = Color.Transparent, border = BorderStroke(1.5.dp, cardFg.copy(alpha = 0.5f)), modifier = Modifier.fillMaxSize()) {}
                                }
                                Text(formatInlineMarkdown(block.text, cardFg.copy(alpha = 0.1f)), style = MaterialTheme.typography.bodyMedium, color = cardFg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else if (block.type == NoteBlockType.CODE) {
                            Surface(shape = RoundedCornerShape(8.dp), color = cardFg.copy(alpha = 0.08f)) {
                                Text(block.text, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = cardFg, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(6.dp))
                            }
                        } else if (block.type != NoteBlockType.DIVIDER && block.type != NoteBlockType.SKETCH && block.text.isNotBlank()) {
                            Text(
                                text = formatInlineMarkdown(block.text, cardFg.copy(alpha = 0.1f)),
                                style = if (block.type == NoteBlockType.HEADING1 || block.type == NoteBlockType.HEADING2) {
                                    MaterialTheme.typography.titleSmall
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                                color = cardFg.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (checkedCount > 0) {
                        Text("+ $checkedCount checked", style = MaterialTheme.typography.labelSmall, color = cardFg.copy(alpha = 0.6f))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatDateMillis(note.updatedAt) + (note.labels.firstOrNull()?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = cardFg.copy(alpha = 0.55f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (note.trashedAt != null) {
                        IconButton(onClick = onRestore, modifier = Modifier.size(26.dp)) {
                            Icon(RemindMeIcons.Restore, contentDescription = "Restore", tint = cardFg, modifier = Modifier.size(15.dp))
                        }
                    } else {
                        IconButton(onClick = onTrash, modifier = Modifier.size(26.dp)) {
                            Icon(RemindMeIcons.Delete, contentDescription = "Trash", tint = cs.error, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}
