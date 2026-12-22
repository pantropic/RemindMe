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

import com.ak.remindme.core.backup.BackupArchive
import com.ak.remindme.core.backup.BackupChecksumStatus
import com.ak.remindme.core.backup.BackupInput
import com.ak.remindme.core.backup.SafeUnzipLimits
import com.ak.remindme.core.backup.ZipEngine
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.LockedNotePayload
import com.ak.remindme.core.model.AlarmSoundId
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.ColorSeed
import com.ak.remindme.core.model.DarkSurface
import com.ak.remindme.core.model.DefaultStartTab
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.LockedNoteAccent
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlock
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.NoteColor
import com.ak.remindme.core.model.NoteColorMode
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.ThemeMode
import com.ak.remindme.core.model.WidgetColor
import com.ak.remindme.core.model.WidgetDesign
import com.ak.remindme.core.model.WidgetKind
import com.ak.remindme.core.model.WidgetShape
import com.ak.remindme.core.model.WidgetThemeMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class BackupArchiveTest {
    private val sampleSettings = AppSettingsSnapshot(
        alarmSound = AlarmSoundId.CHIME,
        vibrateEnabled = false,
        themeMode = ThemeMode.DARK,
        darkSurface = DarkSurface.AMOLED,
        colorSeed = ColorSeed.ROSE,
        snoozePresets = listOf(10, 25, 60),
        defaultStartTab = DefaultStartTab.NOTES,
        noteColorMode = NoteColorMode.UNIFIED,
        lockedNoteAccent = LockedNoteAccent.TEAL,
    )

    private val sampleReminders = listOf(
        Reminder(
            id = 1L,
            title = "SECRET_REMINDER_TITLE_991",
            description = "Call dentist about checkup",
            dueDate = System.currentTimeMillis() + 3_600_000L,
        ),
    )

    private val sampleWidgets = listOf(
        HomeWidgetConfig(
            id = "w-1",
            kind = WidgetKind.TIMER,
            addedAt = System.currentTimeMillis(),
            wide = false,
            shape = WidgetShape.ARCH,
            design = WidgetDesign.EXPRESSIVE,
            color = WidgetColor.ROSE,
            themeMode = WidgetThemeMode.AMOLED,
        ),
    )

    private fun makeSampleNotes(kpPublicKey: String): List<Note> {
        val now = System.currentTimeMillis()
        val env = CryptoVault.sealLockedNote(
            noteId = "note-locked-1",
            payload = LockedNotePayload(
                title = "TOP_SECRET_TITLE_XYZ",
                blocks = listOf(NoteBlock("lb-1", NoteBlockType.PARAGRAPH, "SUPER_SECRET_BODY_42")),
                labels = listOf("Private"),
            ),
            password = "lockpw99",
            vaultPublicKeyB64 = kpPublicKey,
            hideTitle = true,
        )
        return listOf(
            Note(
                id = "note-open-1",
                title = "OPEN_NOTE_MARKER_123",
                blocks = listOf(NoteBlock("b-1", NoteBlockType.PARAGRAPH, "Visible plain note content")),
                color = NoteColor.DEFAULT,
                pinned = true,
                labels = listOf("Personal"),
                createdAt = now,
                updatedAt = now,
            ),
            Note(
                id = "note-locked-1",
                title = "",
                blocks = listOf(NoteBlock("leaked", NoteBlockType.PARAGRAPH, "SHOULD_BE_STRIPPED")),
                color = NoteColor.DEFAULT,
                pinned = false,
                labels = listOf("Private"),
                locked = true,
                lockedEnvelope = env,
                showTitleWhenLocked = false,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    @Test
    fun `zipEngine roundtrips entries and validates CRC-32`() {
        val archive = ZipEngine.buildZipArchive(
            linkedMapOf(
                "alpha.bin" to "hello world".toByteArray(StandardCharsets.UTF_8),
                "blob/deadbeef.bin" to byteArrayOf(0, 1, 2, 3, 250.toByte(), 251.toByte(), 252.toByte(), 255.toByte()),
            ),
        )
        val parsed = ZipEngine.parseZipArchive(archive, SafeUnzipLimits(16, 1024))
        assertEquals("hello world", String(parsed["alpha.bin"]!!, StandardCharsets.UTF_8))
        assertArrayEquals(
            byteArrayOf(0, 1, 2, 3, 250.toByte(), 251.toByte(), 252.toByte(), 255.toByte()),
            parsed["blob/deadbeef.bin"],
        )
        assertEquals(0xCBF43926L, ZipEngine.crc32("123456789".toByteArray(StandardCharsets.UTF_8)))

        val tampered = archive.copyOf()
        val idx = (0 until tampered.size - 1).first { tampered[it] == 'h'.code.toByte() && tampered[it + 1] == 'e'.code.toByte() }
        tampered[idx] = (tampered[idx].toInt() xor 0xFF).toByte()
        assertThrows(Exception::class.java) {
            ZipEngine.parseZipArchive(tampered, SafeUnzipLimits(16, 1024))
        }
    }

    @Test
    fun `zipEngine rejects path traversal entries`() {
        assertThrows(Exception::class.java) {
            ZipEngine.buildZipArchive(mapOf("../evil.txt" to byteArrayOf(1, 2, 3)))
        }
    }

    @Test
    fun `validateBackupPassword enforces 12-20 chars in standard mode and lifts limit in advanced mode`() {
        assertNotNull(BackupArchive.validateBackupPassword("", false))
        assertNotNull(BackupArchive.validateBackupPassword("short11char", false))
        assertNull(BackupArchive.validateBackupPassword("exactly12chr", false))
        assertNull(BackupArchive.validateBackupPassword("12345678901234567890", false))
        assertNotNull(BackupArchive.validateBackupPassword("123456789012345678901", false))

        assertNotNull(BackupArchive.validateBackupPassword("", true))
        assertNotNull(BackupArchive.validateBackupPassword("1234567", true))
        assertNull(BackupArchive.validateBackupPassword("12345678", true))
        assertNull(BackupArchive.validateBackupPassword("x".repeat(64), true))
    }

    @Test
    fun `unprotected backup zip hides raw content strips locked plaintext and omits pqcSecretKey`() {
        val kp = CryptoVault.generatePqcKeypair()
        val notes = makeSampleNotes(kp.publicKey)
        val created = BackupArchive.createBackupZip(
            BackupInput(
                reminders = sampleReminders,
                notes = notes,
                noteLabels = listOf("Personal", "Private", "Ideas"),
                widgets = sampleWidgets,
                settings = sampleSettings,
                keypair = kp,
            ),
        )
        assertFalse(created.isPasswordProtected)
        assertTrue(Regex("^RemindMe-backup-\\d{4}-\\d{2}-\\d{2}-[0-9a-f]{6}\\.zip$").matches(created.filename))

        val rawAscii = String(created.bytes, StandardCharsets.ISO_8859_1)
        listOf(
            "SECRET_REMINDER_TITLE_991",
            "OPEN_NOTE_MARKER_123",
            "SUPER_SECRET_BODY_42",
            "notes.json",
            "reminders.json",
            "SHOULD_BE_STRIPPED",
        ).forEach { forbidden ->
            assertFalse("Raw zip leaked $forbidden", rawAscii.contains(forbidden))
        }

        val info = BackupArchive.inspectBackupZip(created.bytes)
        assertFalse(info.isPasswordProtected)

        val restored = BackupArchive.restoreBackupZip(created.bytes)
        assertNull(restored.pqcSecretKey)
        assertEquals(sampleSettings, restored.settings)
        assertEquals("SECRET_REMINDER_TITLE_991", restored.reminders[0].title)
        assertEquals(listOf("Personal", "Private", "Ideas"), restored.noteLabels)
        assertEquals(WidgetShape.ARCH, restored.widgets[0].shape)

        val restoredLocked = restored.notes.first { it.id == "note-locked-1" }
        assertTrue(restoredLocked.locked)
        assertTrue(restoredLocked.blocks.isEmpty())
        assertEquals("", restoredLocked.title)
        val unlocked = CryptoVault.unsealLockedNoteWithPassword(restoredLocked.lockedEnvelope!!, "lockpw99")
        assertEquals("TOP_SECRET_TITLE_XYZ", unlocked.title)
        assertEquals("SUPER_SECRET_BODY_42", unlocked.blocks[0].text)
    }

    @Test
    fun `password protected backup zip enforces auth tamper detection and advanced mode passwords`() {
        val kp = CryptoVault.generatePqcKeypair()
        val notes = makeSampleNotes(kp.publicKey)
        val standardPw = "StrongPass!142"
        val input = BackupInput(
            reminders = sampleReminders,
            notes = notes,
            noteLabels = listOf("Personal", "Private"),
            widgets = sampleWidgets,
            settings = sampleSettings,
            keypair = kp,
        )

        val created = BackupArchive.createBackupZip(input, password = standardPw, advancedMode = false)
        assertTrue(created.isPasswordProtected)
        assertTrue(BackupArchive.inspectBackupZip(created.bytes).isPasswordProtected)

        assertThrows(Exception::class.java) { BackupArchive.restoreBackupZip(created.bytes) }
        assertThrows(Exception::class.java) { BackupArchive.restoreBackupZip(created.bytes, "WrongPassword!1") }

        val restored = BackupArchive.restoreBackupZip(created.bytes, standardPw)
        assertEquals(kp.secretKey, restored.pqcSecretKey)
        assertEquals(kp.publicKey, restored.pqcPublicKey)
        assertEquals(sampleSettings, restored.settings)

        val restoredLocked = restored.notes.first { it.id == "note-locked-1" }
        assertTrue(restoredLocked.locked)
        assertTrue(restoredLocked.blocks.isEmpty())

        val files = ZipEngine.parseZipArchive(
            created.bytes,
            SafeUnzipLimits(BackupArchive.MAX_BACKUP_ENTRIES, BackupArchive.MAX_BACKUP_UNCOMPRESSED_BYTES),
        ).toMutableMap()
        val shardKey = files.keys.first { it.startsWith("blob/") }
        files[shardKey] = files[shardKey]!!.copyOf().also { it[0] = (it[0].toInt() xor 0xAA).toByte() }
        val tamperedZip = ZipEngine.buildZipArchive(files)
        assertThrows(Exception::class.java) {
            BackupArchive.restoreBackupZip(tamperedZip, standardPw)
        }

        val shortAdv = BackupArchive.createBackupZip(input, password = "abcdefgh", advancedMode = true)
        assertEquals(1, BackupArchive.restoreBackupZip(shortAdv.bytes, "abcdefgh").reminders.size)

        val longPw = "correct-horse-battery-staple-quantum-backup-2026"
        val longAdv = BackupArchive.createBackupZip(input, password = longPw, advancedMode = true)
        assertEquals(
            LockedNoteAccent.TEAL,
            BackupArchive.restoreBackupZip(longAdv.bytes, longPw).settings.lockedNoteAccent,
        )
    }

    @Test
    fun `embedded integrity chk verifies clean exports and warns WITHOUT locking out on tamper or removal`() {
        val kp = CryptoVault.generatePqcKeypair()
        val notes = makeSampleNotes(kp.publicKey)
        val exported = BackupArchive.createBackupZip(
            BackupInput(
                reminders = sampleReminders,
                notes = notes,
                noteLabels = listOf("Personal", "Private"),
                widgets = sampleWidgets,
                settings = sampleSettings,
                keypair = kp,
            ),
        )

        val cleanFiles = ZipEngine.parseZipArchive(
            exported.bytes,
            SafeUnzipLimits(BackupArchive.MAX_BACKUP_ENTRIES, BackupArchive.MAX_BACKUP_UNCOMPRESSED_BYTES),
        )
        assertNotNull(cleanFiles["integrity.chk"])
        val chkJson = String(cleanFiles["integrity.chk"]!!, StandardCharsets.UTF_8)
        assertTrue(chkJson.contains("SHA-256"))
        assertTrue(chkJson.contains(exported.checksumFingerprint))

        val cleanInfo = BackupArchive.inspectBackupZip(exported.bytes)
        assertEquals(BackupChecksumStatus.VERIFIED, cleanInfo.checksum.status)
        assertNull(cleanInfo.checksum.warning)

        val tamperedChkFiles = cleanFiles.toMutableMap()
        val originalChk = String(tamperedChkFiles["integrity.chk"]!!, StandardCharsets.UTF_8)
        tamperedChkFiles["integrity.chk"] = originalChk
            .replace(Regex("\"digestHex\"\\s*:\\s*\"[0-9a-f]+\""), "\"digestHex\": \"${"0".repeat(64)}\"")
            .toByteArray(StandardCharsets.UTF_8)
        val tamperedZip = ZipEngine.buildZipArchive(tamperedChkFiles)

        val tamperedInfo = BackupArchive.inspectBackupZip(tamperedZip)
        assertEquals(BackupChecksumStatus.MISMATCH, tamperedInfo.checksum.status)
        assertTrue(tamperedInfo.checksum.warning?.contains("tampered", ignoreCase = true) == true || tamperedInfo.checksum.warning?.contains("accessed", ignoreCase = true) == true)

        val tamperedRestore = BackupArchive.restoreBackupZipWithReport(tamperedZip)
        assertEquals(BackupChecksumStatus.MISMATCH, tamperedRestore.checksum.status)
        assertEquals("SECRET_REMINDER_TITLE_991", tamperedRestore.payload.reminders[0].title)
        val lockedAfterTamper = tamperedRestore.payload.notes.first { it.id == "note-locked-1" }
        assertTrue(lockedAfterTamper.locked)
        assertTrue(lockedAfterTamper.blocks.isEmpty())

        val missingChkFiles = cleanFiles.toMutableMap().apply { remove("integrity.chk") }
        val missingZip = ZipEngine.buildZipArchive(missingChkFiles)
        val missingRestore = BackupArchive.restoreBackupZipWithReport(missingZip)
        assertEquals(BackupChecksumStatus.MISSING, missingRestore.checksum.status)
        assertTrue(missingRestore.checksum.warning?.contains("No embedded checksum", ignoreCase = true) == true)
        assertEquals(1, missingRestore.payload.reminders.size)
    }
}
