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

package com.ak.remindme.core

import com.ak.remindme.core.logic.noteToMarkdown
import com.ak.remindme.core.logic.toMarkdownFilename
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlock
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.NoteColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownExporterTest {
    @Test
    fun `noteToMarkdown serializes rich blocks cleanly`() {
        val note = Note(
            id = "n1",
            title = "Sprint Plan",
            color = NoteColor.DEFAULT,
            pinned = false,
            labels = listOf("Work", "Planning"),
            createdAt = 1L,
            updatedAt = 2L,
            blocks = listOf(
                NoteBlock("1", NoteBlockType.HEADING2, "Goals"),
                NoteBlock("2", NoteBlockType.CHECKBOX, "Ship vault", checked = true),
                NoteBlock("3", NoteBlockType.CHECKBOX, "Test widgets", checked = false, indent = 1),
                NoteBlock("4", NoteBlockType.NUMBERED, "First step"),
                NoteBlock("5", NoteBlockType.NUMBERED, "Second step"),
                NoteBlock("6", NoteBlockType.CODE, "console.log(\"ok\")"),
            ),
        )

        val md = noteToMarkdown(note)
        assertTrue(md.contains("# Sprint Plan"))
        assertTrue(md.contains("Tags: #Work #Planning"))
        assertTrue(md.contains("- [x] Ship vault"))
        assertTrue(md.contains("  - [ ] Test widgets"))
        assertTrue(md.contains("1. First step"))
        assertTrue(md.contains("2. Second step"))
        assertTrue(md.contains("```\nconsole.log(\"ok\")\n```"))
    }

    @Test
    fun `noteToMarkdown protects locked notes from leaking content`() {
        val lockedNote = Note(
            id = "n2",
            title = "Secret",
            color = NoteColor.BUTTER,
            pinned = false,
            labels = emptyList(),
            locked = true,
            createdAt = 1L,
            updatedAt = 2L,
            blocks = listOf(NoteBlock("1", NoteBlockType.PARAGRAPH, "should not leak")),
        )
        val md = noteToMarkdown(lockedNote)
        assertFalse(md.contains("should not leak"))
        assertTrue(md.contains("XChaCha20-Poly1305"))
    }

    @Test
    fun `toMarkdownFilename generates safe slugs`() {
        assertEquals("my-notes-2026.md", toMarkdownFilename("My Notes / 2026!"))
        assertEquals("note.md", toMarkdownFilename("   "))
    }
}
