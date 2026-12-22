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
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.EncryptedVaultFileEnvelope
import com.ak.remindme.core.crypto.LockedNoteEnvelope
import com.ak.remindme.core.crypto.LockedNotePayload
import com.ak.remindme.core.crypto.PqcKeypair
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
import com.ak.remindme.core.model.RecurrencePattern
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.ThemeMode
import com.ak.remindme.core.model.WidgetColor
import com.ak.remindme.core.model.WidgetDesign
import com.ak.remindme.core.model.WidgetKind
import com.ak.remindme.core.model.WidgetShape
import com.ak.remindme.core.model.WidgetThemeMode
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

@Serializable
private data class VectorKeysAndMeta(
    val keypair: PqcKeypair,
    val notePassword: String,
    val backupPassword: String,
    val expectedNotePayload: LockedNotePayload,
    val expectedReminderId: Long,
    val expectedReminderTitle: String,
    val expectedOpenNoteTitle: String,
    val expectedOpenNoteBody: String,
    val protectedBackupChecksum: String,
    val unprotectedBackupChecksum: String,
)

class InteropVectorTest {
    private fun loadVectorBytes(filename: String): ByteArray {
        val stream = javaClass.classLoader?.getResourceAsStream("vectors/$filename")
            ?: error("Missing test vector resource: vectors/$filename")
        return stream.use { it.readBytes() }
    }

    private fun loadVectorText(filename: String): String =
        String(loadVectorBytes(filename), StandardCharsets.UTF_8)

    private fun loadMeta(): VectorKeysAndMeta =
        RemindMeJson.decodeFromString(VectorKeysAndMeta.serializer(), loadVectorText("keys-and-meta.json"))

    @Test
    fun `decrypts vault file vector with BouncyCastle ML-KEM-768 and Tink XChaCha20-Poly1305`() {
        val meta = loadMeta()
        assertEquals(meta.keypair.fingerprint, CryptoVault.computeKeyFingerprint(meta.keypair.publicKey))

        val env = RemindMeJson.decodeFromString(
            EncryptedVaultFileEnvelope.serializer(),
            loadVectorText("vault-reminders.enc.json"),
        )
        val reminders: List<Reminder> = CryptoVault.unsealVaultFile(env, meta.keypair.secretKey)
        assertEquals(1, reminders.size)
        assertEquals(meta.expectedReminderId, reminders[0].id)
        assertEquals(meta.expectedReminderTitle, reminders[0].title)
        assertEquals(RecurrencePattern.WEEKLY, reminders[0].recurrencePattern)
    }

    @Test
    fun `decrypts locked note vector via both password slot and ML-KEM-768 recovery slot`() {
        val meta = loadMeta()
        val env = RemindMeJson.decodeFromString(
            LockedNoteEnvelope.serializer(),
            loadVectorText("locked-note.json"),
        )

        val viaPassword = CryptoVault.unsealLockedNoteWithPassword(env, meta.notePassword)
        assertEquals(meta.expectedNotePayload, viaPassword)

        val viaPqc = CryptoVault.unsealLockedNoteWithPqc(env, meta.keypair.secretKey)
        assertEquals(meta.expectedNotePayload, viaPqc)
    }

    @Test
    fun `decrypts protected and unprotected backup zip vectors with verified checksum`() {
        val meta = loadMeta()

        val protBytes = loadVectorBytes("backup-protected.zip")
        val protInfo = BackupArchive.inspectBackupZip(protBytes)
        assertTrue(protInfo.isPasswordProtected)
        assertEquals(BackupChecksumStatus.VERIFIED, protInfo.checksum.status)
        assertEquals(meta.protectedBackupChecksum, protInfo.checksum.actual)

        val protRestored = BackupArchive.restoreBackupZipWithReport(protBytes, meta.backupPassword)
        assertEquals(BackupChecksumStatus.VERIFIED, protRestored.checksum.status)
        assertEquals(meta.keypair.secretKey, protRestored.payload.pqcSecretKey)
        assertEquals(meta.expectedReminderId, protRestored.payload.reminders[0].id)
        assertEquals(meta.expectedReminderTitle, protRestored.payload.reminders[0].title)
        assertEquals(DarkSurface.AMOLED, protRestored.payload.settings.darkSurface)
        assertEquals(ColorSeed.OCEAN, protRestored.payload.settings.colorSeed)
        assertEquals(LockedNoteAccent.TEAL, protRestored.payload.settings.lockedNoteAccent)
        val protLocked = protRestored.payload.notes.first { it.id == "vector-locked-note-1" }
        assertTrue(protLocked.locked)
        assertTrue(protLocked.blocks.isEmpty())
        assertEquals("", protLocked.title)
        assertEquals(
            meta.expectedNotePayload,
            CryptoVault.unsealLockedNoteWithPassword(protLocked.lockedEnvelope!!, meta.notePassword),
        )

        val unprotBytes = loadVectorBytes("backup-unprotected.zip")
        val unprotInfo = BackupArchive.inspectBackupZip(unprotBytes)
        assertFalse(unprotInfo.isPasswordProtected)
        assertEquals(BackupChecksumStatus.VERIFIED, unprotInfo.checksum.status)
        assertEquals(meta.unprotectedBackupChecksum, unprotInfo.checksum.actual)

        val unprotRestored = BackupArchive.restoreBackupZipWithReport(unprotBytes)
        assertNull(unprotRestored.payload.pqcSecretKey)
        val openNote = unprotRestored.payload.notes.first { it.id == "vector-open-note-1" }
        assertEquals(meta.expectedOpenNoteTitle, openNote.title)
        assertEquals(meta.expectedOpenNoteBody, openNote.blocks[0].text)
    }

    @Test
    fun `encrypted envelopes and backup match v2_1 JSON wire schema`() {
        val meta = loadMeta()
        val noteEnv = CryptoVault.sealLockedNote(
            noteId = "kotlin-note-1",
            payload = meta.expectedNotePayload,
            password = meta.notePassword,
            vaultPublicKeyB64 = meta.keypair.publicKey,
            hideTitle = true,
        )
        val noteJson = RemindMeJson.encodeToString(LockedNoteEnvelope.serializer(), noteEnv)
        assertTrue(noteJson.contains("\"N\":32768"))
        assertTrue(noteJson.contains("\"cipher\":\"XChaCha20-Poly1305\""))
        assertTrue(noteJson.contains("\"kem\":\"ML-KEM-768\""))
        assertTrue(noteJson.contains("\"aad\":\"remindme:note:kotlin-note-1:v1\""))

        val reminderJson = RemindMeJson.encodeToString(
            Reminder.serializer(),
            Reminder(id = 7L, title = "Check schema", dueDate = 1_765_000_000_000L),
        )
        assertTrue(reminderJson.contains("\"_id\":7"))
        assertFalse(reminderJson.contains("\"id\":7"))

        val created = BackupArchive.createBackupZip(
            BackupInput(
                reminders = listOf(Reminder(id = 7L, title = "Kotlin backup", dueDate = 1_765_000_000_000L)),
                notes = listOf(
                    Note(
                        id = "kotlin-note-1",
                        title = "Leaked?",
                        blocks = listOf(NoteBlock("x", NoteBlockType.PARAGRAPH, "nope")),
                        color = NoteColor.DEFAULT,
                        locked = false,
                        lockedEnvelope = noteEnv,
                    ),
                ),
                noteLabels = listOf("Personal"),
                widgets = listOf(
                    HomeWidgetConfig(
                        id = "w-k",
                        kind = WidgetKind.TODAY,
                        shape = WidgetShape.ROUNDED,
                        design = WidgetDesign.EXPRESSIVE,
                        color = WidgetColor.APP,
                        themeMode = WidgetThemeMode.SYSTEM,
                    ),
                ),
                settings = AppSettingsSnapshot(
                    themeMode = ThemeMode.SYSTEM,
                    defaultStartTab = DefaultStartTab.REMINDERS,
                    noteColorMode = NoteColorMode.UNIFIED,
                ),
                keypair = meta.keypair,
            ),
            password = meta.backupPassword,
        )
        assertNotNull(created.checksumFingerprint)
        val restored = BackupArchive.restoreBackupZipWithReport(created.bytes, meta.backupPassword)
        assertEquals(BackupChecksumStatus.VERIFIED, restored.checksum.status)
        val restoredLocked = restored.payload.notes.single()
        assertTrue(restoredLocked.locked)
        assertTrue(restoredLocked.blocks.isEmpty())
        assertEquals("", restoredLocked.title)
    }
}
