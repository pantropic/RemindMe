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

package com.ak.remindme.core.logic

import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlock
import com.ak.remindme.core.model.NoteBlockType

fun noteToMarkdown(note: Note): String {
    val lines = mutableListOf<String>()
    val isLocked = note.locked || note.lockedEnvelope != null

    if (isLocked) {
        val hideTitle = note.lockedEnvelope?.hideTitle == true
        if (!hideTitle && note.title.trim().isNotEmpty()) {
            lines += "# ${note.title.trim()}"
            lines += ""
        }
        lines += "> This note is encrypted with XChaCha20-Poly1305 and ML-KEM-768."
        return lines.joinToString("\n") + "\n"
    }

    if (note.title.trim().isNotEmpty()) {
        lines += "# ${note.title.trim()}"
        lines += ""
    }

    if (note.labels.isNotEmpty()) {
        lines += "Tags: ${note.labels.joinToString(" ") { "#${it.replace(Regex("\\s+"), "-")}" }}"
        lines += ""
    }

    var numberedIndex = 1
    for (block in note.blocks) {
        if (block.type == NoteBlockType.NUMBERED) {
            lines += blockToMarkdown(block, numberedIndex)
            numberedIndex++
        } else {
            numberedIndex = 1
            lines += blockToMarkdown(block, 1)
        }
    }

    return lines.joinToString("\n").trimEnd() + "\n"
}

private fun blockToMarkdown(block: NoteBlock, numIndex: Int): String {
    val pad = block.indent?.takeIf { it > 0 }?.let { "  ".repeat(minOf(it, 3)) } ?: ""
    return when (block.type) {
        NoteBlockType.HEADING1 -> "# ${block.text}"
        NoteBlockType.HEADING2 -> "## ${block.text}"
        NoteBlockType.CHECKBOX -> "$pad- [${if (block.checked == true) "x" else " "}] ${block.text}"
        NoteBlockType.BULLET -> "$pad- ${block.text}"
        NoteBlockType.NUMBERED -> "$pad$numIndex. ${block.text}"
        NoteBlockType.QUOTE -> "> ${block.text}"
        NoteBlockType.CODE -> "```\n${block.text}\n```"
        NoteBlockType.SKETCH -> "![Sketch](sketch-${block.id}.png)"
        NoteBlockType.DIVIDER -> "---"
        NoteBlockType.PARAGRAPH -> block.text
    }
}

fun notesToMarkdownBundle(notes: List<Note>): String =
    notes
        .map { noteToMarkdown(it).trimEnd() }
        .filter { it.isNotEmpty() }
        .joinToString("\n\n---\n\n") + "\n"

fun toMarkdownFilename(title: String): String {
    val slug = title
        .lowercase()
        .trim()
        .replace(Regex("[^a-z0-9\\u4e00-\\u9fff]+"), "-")
        .replace(Regex("^-+|-+$"), "")
    return "${slug.ifEmpty { "note" }}.md"
}
