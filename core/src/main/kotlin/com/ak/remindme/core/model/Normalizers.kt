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

package com.ak.remindme.core.model

import com.ak.remindme.core.backup.sanitizeNoteZeroLeak
import java.util.UUID

fun isSafeSketchDataUrl(value: String?): Boolean =
    value != null &&
        value.startsWith("data:image/png;base64,") &&
        value.length < AppConstants.MAX_SKETCH_DATA_URL_LENGTH

fun createNoteBlock(
    type: NoteBlockType = NoteBlockType.PARAGRAPH,
    text: String = "",
    checked: Boolean = false,
    indent: Int? = null,
    imageData: String? = null,
): NoteBlock = NoteBlock(
    id = UUID.randomUUID().toString(),
    type = type,
    text = text,
    checked = checked,
    indent = indent?.coerceIn(0, 3),
    imageData = if (isSafeSketchDataUrl(imageData)) imageData else null,
)

fun sortReminders(items: List<Reminder>): List<Reminder> =
    items.sortedWith(compareBy<Reminder> { if (it.completed) 1 else 0 }.thenBy { it.dueDate })

fun normalizeReminder(reminder: Reminder): Reminder =
    reminder.copy(
        uid = reminder.uid.ifBlank { "legacy-${reminder.id}-${reminder.dueDate}-${reminder.title.hashCode()}" },
        skippedOccurrenceMillis = reminder.skippedOccurrenceMillis.takeLast(50),
    )

fun sortNotes(notes: List<Note>): List<Note> =
    notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.updatedAt })

fun normalizeNote(note: Note): Note {
    val dedupedLabels = note.labels
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    if (note.lockedEnvelope != null) {
        return sanitizeNoteZeroLeak(
            note.copy(labels = dedupedLabels),
        )
    }

    val safeBlocks = note.blocks.map { b ->
        b.copy(
            id = b.id.ifBlank { UUID.randomUUID().toString() },
            checked = b.checked ?: false,
            indent = b.indent?.coerceIn(0, 3),
            imageData = if (isSafeSketchDataUrl(b.imageData)) b.imageData else null,
        )
    }.ifEmpty { listOf(createNoteBlock(NoteBlockType.PARAGRAPH, "")) }

    return note.copy(
        locked = false,
        lockedEnvelope = null,
        showTitleWhenLocked = true,
        blocks = safeBlocks,
        labels = dedupedLabels,
    )
}

fun normalizeSnoozePresets(presets: List<Int>): List<Int> {
    val cleaned = presets
        .filter { it in AppConstants.MIN_SNOOZE_MINUTES..AppConstants.MAX_SNOOZE_MINUTES }
        .distinct()
        .sorted()
        .take(AppConstants.MAX_SNOOZE_PRESETS)
    return cleaned.ifEmpty { AppConstants.DEFAULT_SNOOZE_PRESETS_MIN }
}

fun normalizeLabels(labels: List<String>): List<String> {
    val cleaned = labels
        .map { it.trim().take(AppConstants.MAX_LABEL_LENGTH) }
        .filter { it.isNotEmpty() }
        .distinct()
    return cleaned.ifEmpty { DEFAULT_NOTE_LABELS }
}

fun starterNotes(now: Long = System.currentTimeMillis()): List<Note> = listOf(
    Note(
        id = "seed-welcome",
        title = "Welcome to Notes",
        color = NoteColor.DEFAULT,
        pinned = true,
        labels = listOf("Personal"),
        createdAt = now - 3_600_000L,
        updatedAt = now - 3_600_000L,
        blocks = listOf(
            createNoteBlock(
                NoteBlockType.PARAGRAPH,
                "Everything you need from **Keep** and **Apple Notes**, stored privately inside your encrypted `Remindme/` vault.",
            ),
            createNoteBlock(NoteBlockType.CHECKBOX, "Try typing / for headings, lists, code, or sketches", false),
            createNoteBlock(NoteBlockType.CHECKBOX, "Lock a private note with a 6–20 character password", false),
            createNoteBlock(NoteBlockType.CHECKBOX, "Export any note as clean Markdown (.md)", true),
        ),
    ),
    Note(
        id = "seed-groceries",
        title = "Weekend Checklist",
        color = NoteColor.DEFAULT,
        pinned = false,
        labels = listOf("Personal"),
        createdAt = now - 7_200_000L,
        updatedAt = now - 7_200_000L,
        blocks = listOf(
            createNoteBlock(NoteBlockType.CHECKBOX, "Fresh coffee beans", false),
            createNoteBlock(NoteBlockType.CHECKBOX, "Oat milk & sourdough", false),
            createNoteBlock(NoteBlockType.CHECKBOX, "Avocados & cherry tomatoes", false),
            createNoteBlock(NoteBlockType.DIVIDER, ""),
            createNoteBlock(NoteBlockType.QUOTE, "Pick up the bakery loaf before 4 PM."),
        ),
    ),
    Note(
        id = "seed-ideas",
        title = "Cloud Sync Architecture",
        color = NoteColor.DEFAULT,
        pinned = false,
        labels = listOf("Ideas", "Work"),
        createdAt = now - 10_800_000L,
        updatedAt = now - 10_800_000L,
        blocks = listOf(
            createNoteBlock(NoteBlockType.HEADING2, "Encryption envelope"),
            createNoteBlock(NoteBlockType.BULLET, "Content encrypted with XChaCha20-Poly1305 (24-byte nonce)"),
            createNoteBlock(NoteBlockType.BULLET, "Key exchange powered by post-quantum ML-KEM-768"),
            createNoteBlock(NoteBlockType.BULLET, "Connect Nextcloud, Google Drive, Dropbox, OneDrive, or WebDAV later"),
        ),
    ),
)

fun defaultWidgets(now: Long = System.currentTimeMillis()): List<HomeWidgetConfig> = listOf(
    HomeWidgetConfig(
        id = "w-today-default",
        kind = WidgetKind.TODAY,
        addedAt = now - 2000L,
        wide = false,
        shape = WidgetShape.ROUNDED,
        design = WidgetDesign.EXPRESSIVE,
        color = WidgetColor.APP,
        themeMode = WidgetThemeMode.SYSTEM,
    ),
    HomeWidgetConfig(
        id = "w-timer-default",
        kind = WidgetKind.TIMER,
        addedAt = now - 1500L,
        wide = false,
        shape = WidgetShape.ARCH,
        design = WidgetDesign.EXPRESSIVE,
        color = WidgetColor.IRIS,
        themeMode = WidgetThemeMode.SYSTEM,
    ),
    HomeWidgetConfig(
        id = "w-combined-default",
        kind = WidgetKind.COMBINED,
        addedAt = now - 1000L,
        wide = true,
        shape = WidgetShape.ROUNDED,
        design = WidgetDesign.TONAL,
        color = WidgetColor.APP,
        themeMode = WidgetThemeMode.SYSTEM,
    ),
)
