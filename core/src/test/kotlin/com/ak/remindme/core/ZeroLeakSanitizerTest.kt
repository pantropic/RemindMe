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

import com.ak.remindme.core.backup.sanitizeNoteIdForFilename
import com.ak.remindme.core.backup.sanitizeNotesZeroLeak
import com.ak.remindme.core.crypto.LockedNoteEnvelope
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlock
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.normalizeNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeroLeakSanitizerTest {
    private fun fakeEnvelope(hideTitle: Boolean) = LockedNoteEnvelope(
        salt = "salt",
        passwordWrapNonce = "n1",
        passwordWrappedCek = "c1",
        pqcKemCiphertext = "kem",
        pqcWrapNonce = "n2",
        pqcWrappedCek = "c2",
        contentNonce = "n3",
        contentCiphertext = "ct",
        aad = "remindme:note:x:v1",
        lockedAt = 1L,
        hideTitle = hideTitle,
    )

    @Test
    fun `sanitizeNotesZeroLeak forces lock and strips blocks even when locked flag is false`() {
        val leaked = Note(
            id = "secret-1",
            title = "LEAKED TITLE",
            blocks = listOf(NoteBlock("b1", NoteBlockType.PARAGRAPH, "LEAKED BODY")),
            locked = false,
            lockedEnvelope = fakeEnvelope(hideTitle = true),
            showTitleWhenLocked = true,
        )
        val sanitized = sanitizeNotesZeroLeak(listOf(leaked)).single()
        assertTrue(sanitized.locked)
        assertTrue(sanitized.blocks.isEmpty())
        assertEquals("", sanitized.title)
        assertFalse(sanitized.showTitleWhenLocked)

        val normalized = normalizeNote(leaked)
        assertTrue(normalized.locked)
        assertTrue(normalized.blocks.isEmpty())
        assertEquals("", normalized.title)
        assertFalse(normalized.showTitleWhenLocked)
    }

    @Test
    fun `sanitizeNoteIdForFilename strips unsafe characters and traversal`() {
        assertEquals("abc_def_ghi", sanitizeNoteIdForFilename("../../abc/def:ghi"))
        assertEquals("note-123_a.b", sanitizeNoteIdForFilename("note-123_a.b"))
        assertEquals("note", sanitizeNoteIdForFilename("///"))
    }
}
