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

import com.ak.remindme.core.sync.AppFile
import com.ak.remindme.core.sync.SyncSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class AppFileTest {
    private val snapshot = SyncSnapshot(noteLabels = listOf("groceries-label"), tombstones = mapOf("gone" to 5L))

    @Test
    fun `app file round trips and is not readable as text`() {
        val bytes = AppFile.seal(snapshot)
        assertFalse(String(bytes, Charsets.UTF_8).contains("groceries-label"))
        assertEquals(snapshot, AppFile.open(bytes))
    }

    @Test
    fun `damaged or foreign files are rejected`() {
        val bytes = AppFile.seal(snapshot)
        bytes[bytes.size - 1] = (bytes[bytes.size - 1] + 1).toByte()
        assertThrows(Exception::class.java) { AppFile.open(bytes) }
        assertThrows(IllegalArgumentException::class.java) { AppFile.open("hello".toByteArray()) }
    }
}
