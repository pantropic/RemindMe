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

package com.ak.remindme.core.backup

import com.ak.remindme.core.model.Note

fun sanitizeNoteZeroLeak(note: Note): Note {
    val env = note.lockedEnvelope ?: return note
    val hideTitle = env.hideTitle == true
    return note.copy(
        locked = true,
        blocks = emptyList(),
        title = if (hideTitle) "" else note.title,
        showTitleWhenLocked = !hideTitle,
    )
}

fun sanitizeNotesZeroLeak(notes: List<Note>): List<Note> = notes.map(::sanitizeNoteZeroLeak)

fun sanitizeNoteIdForFilename(id: String): String {
    val replaced = id.replace(Regex("[^a-zA-Z0-9._-]"), "_").replace("..", "_")
    val cleaned = replaced.trim('.', '_')
    return if (cleaned.isEmpty()) "note" else cleaned.take(120)
}
