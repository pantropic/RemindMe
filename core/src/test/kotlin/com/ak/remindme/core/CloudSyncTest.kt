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
import com.ak.remindme.core.backup.BackupInput
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.LockedNotePayload
import com.ak.remindme.core.crypto.RecoveryKeyFiles
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlock
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.normalizeReminder
import com.ak.remindme.core.model.starterNotes
import com.ak.remindme.core.sync.CloudSyncConfig
import com.ak.remindme.core.sync.CloudSyncCore
import com.ak.remindme.core.sync.CloudSyncTransport
import com.ak.remindme.core.sync.RemoteDoc
import com.ak.remindme.core.sync.SyncCrypto
import com.ak.remindme.core.sync.SyncMerge
import com.ak.remindme.core.sync.SyncSnapshot
import com.ak.remindme.core.sync.WrongSyncKeyException
import com.ak.remindme.core.sync.noteKey
import com.ak.remindme.core.sync.reminderKey
import com.ak.remindme.core.sync.runSyncCycle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

private class MemoryTransport : CloudSyncTransport {
    var content: String? = null
    var version = 0
    var writes = 0
    override suspend fun read(name: String) = content?.let { RemoteDoc(it, version.toString()) }
    override suspend fun write(name: String, content: String, expectedVersion: String?): Boolean {
        if (expectedVersion != this.content?.let { version.toString() }) return false
        this.content = content
        version++
        writes++
        return true
    }
}

class CloudSyncTest {
    private val keypair = CryptoVault.generatePqcKeypair()

    private fun reminder(uid: String, id: Long, title: String, at: Long) =
        Reminder(id = id, title = title, dueDate = 2_000_000_000_000L, uid = uid, updatedAt = at)

    private fun note(id: String, title: String, at: Long) =
        Note(id = id, title = title, blocks = listOf(NoteBlock("b", NoteBlockType.PARAGRAPH, title)), createdAt = 1L, updatedAt = at)

    @Test
    fun `validateRemoteSyncUrl allows HTTPS and loopback bridges only`() {
        assertEquals("https://c.example.com/dav", CloudSyncCore.validateRemoteSyncUrl("https://c.example.com/dav/"))
        assertEquals("http://127.0.0.1:8080", CloudSyncCore.validateRemoteSyncUrl("http://127.0.0.1:8080/"))
        assertThrows(Exception::class.java) { CloudSyncCore.validateRemoteSyncUrl("http://evil.example.com/dav") }
        assertThrows(Exception::class.java) { CloudSyncCore.validateRemoteSyncUrl("javascript:alert(1)") }
        assertEquals("Remindme/nested", CloudSyncCore.sanitizeRemotePath("../../Remindme/nested/.."))
    }

    @Test
    fun `two devices converge and deletions propagate`() = runTest {
        val remote = MemoryTransport()
        val a = SyncSnapshot(reminders = listOf(reminder("a", 1, "from A", 10)), notes = listOf(note("n1", "A note", 10)))
        val first = runSyncCycle(remote, keypair, a, 0, 0)
        assertTrue(first.uploaded)

        val b = SyncSnapshot(reminders = listOf(reminder("b", 1, "from B", 20)))
        val second = runSyncCycle(remote, keypair, b, 0, 0)
        assertEquals(setOf("from A", "from B"), second.merged.reminders.map { it.title }.toSet())
        assertEquals(2, second.merged.reminders.map { it.id }.toSet().size)
        assertEquals(1, second.merged.notes.size)

        val deleted = second.merged.copy(
            reminders = second.merged.reminders.filter { it.uid != "a" },
            notes = emptyList(),
            tombstones = mapOf(reminderKey(reminder("a", 1, "", 0)) to 30L, noteKey(note("n1", "", 0)) to 30L),
        )
        runSyncCycle(remote, keypair, deleted, second.generation, 25)
        val aAgain = runSyncCycle(remote, keypair, first.merged, first.generation, 15)
        assertEquals(listOf("from B"), aAgain.merged.reminders.map { it.title })
        assertTrue(aAgain.merged.notes.isEmpty())
        assertFalse(aAgain.uploaded)
    }

    @Test
    fun `newest edit wins and a concurrent note edit keeps a conflict copy`() {
        val local = SyncSnapshot(notes = listOf(note("n", "local edit", 200)))
        val remote = SyncSnapshot(notes = listOf(note("n", "remote edit", 300)))
        val merged = SyncMerge.merge(local, remote, lastSyncAt = 100)
        assertEquals(2, merged.notes.size)
        assertEquals("remote edit", merged.notes.first { it.id == "n" }.title)
        assertEquals(2, SyncMerge.merge(merged, remote, lastSyncAt = 100).notes.size)
    }

    @Test
    fun `an untouched starter note never overwrites an edited one`() {
        val edited = starterNotes(1_000_000_000L).first().copy(title = "Mine", updatedAt = 1_000_000_500L)
        val freshInstall = starterNotes(2_000_000_000L).first()
        val merged = SyncMerge.merge(SyncSnapshot(notes = listOf(freshInstall)), SyncSnapshot(notes = listOf(edited)))
        assertEquals("Mine", merged.notes.single().title)
    }

    @Test
    fun `sync file is encrypted authenticated and bound to the key`() = runTest {
        val env = CryptoVault.sealLockedNote("locked", LockedNotePayload("SECRET_TITLE", emptyList()), "password-1", keypair.publicKey, hideTitle = true)
        val snapshot = SyncSnapshot(
            reminders = listOf(reminder("a", 1, "PLAINTEXT_MARKER", 10)),
            notes = listOf(Note(id = "locked", title = "SECRET_TITLE", blocks = emptyList(), lockedEnvelope = env)),
            settings = AppSettingsSnapshot(cloudSyncConfig = CloudSyncConfig(remoteUrl = "https://private.example")),
        )
        val text = SyncCrypto.seal(snapshot, keypair, 1)
        listOf("PLAINTEXT_MARKER", "SECRET_TITLE", "private.example").forEach { assertFalse(text.contains(it)) }
        assertNull(SyncCrypto.open(text, keypair).first.settings?.cloudSyncConfig)
        assertThrows(WrongSyncKeyException::class.java) { SyncCrypto.open(text, CryptoVault.generatePqcKeypair()) }
        assertThrows(IllegalStateException::class.java) {
            SyncCrypto.open(text.replace("\"generation\": 1", "\"generation\": 9"), keypair)
        }
        val remote = MemoryTransport().apply { content = text; version = 1 }
        try {
            runSyncCycle(remote, CryptoVault.generatePqcKeypair(), SyncSnapshot(), 0, 0)
        } catch (_: WrongSyncKeyException) {
        }
        assertEquals(0, remote.writes)
    }

    @Test
    fun `restore is authoritative over the next sync`() {
        val current = SyncSnapshot(reminders = listOf(reminder("a", 1, "newer", 50), reminder("b", 2, "added later", 50)))
        val restored = SyncMerge.asRestore(current, SyncSnapshot(reminders = listOf(reminder("a", 1, "old", 10))), now = 100)
        val merged = SyncMerge.merge(restored, current)
        assertEquals(listOf("old"), merged.reminders.map { it.title })
    }

    @Test
    fun `recovery key file is password protected and verified`() {
        val password = "correct horse battery".toCharArray()
        val text = RecoveryKeyFiles.seal(keypair, password)
        assertFalse(text.contains(keypair.secretKey))
        assertEquals(keypair.secretKey, RecoveryKeyFiles.open(text, password).secretKey)
        assertThrows(IllegalArgumentException::class.java) { RecoveryKeyFiles.open(text, "wrong password!".toCharArray()) }
    }

    @Test
    fun `large backups restore`() {
        val text = Base64.getEncoder().encodeToString(CryptoVault.randomBytes(4 * 1024 * 1024))
        val zip = BackupArchive.createBackupZip(
            BackupInput(emptyList(), listOf(note("big", text, 1)), emptyList(), emptyList(), AppSettingsSnapshot(), keypair),
        )
        assertEquals(text, BackupArchive.restoreBackupZip(zip.bytes).notes.single().title)
        assertNotNull(BackupArchive.inspectBackupZip(zip.bytes))
    }

    @Test
    fun `legacy reminders get a stable identity`() {
        val legacy = Reminder(id = 3, title = "x", dueDate = 5)
        assertEquals(normalizeReminder(legacy).uid, normalizeReminder(legacy).uid)
        assertTrue(normalizeReminder(legacy).uid.isNotBlank())
    }

    private class OwnCopy(private val files: MutableMap<String, String>, private val device: String) : CloudSyncTransport {
        var beforeFirstWrite: (suspend () -> Unit)? = null
        override val writesOwnCopy = true
        override suspend fun read(name: String) = files[device]?.let { RemoteDoc(it, null) }
        override suspend fun readAll(name: String) = files.values.map { RemoteDoc(it, null) }
        override suspend fun write(name: String, content: String, expectedVersion: String?): Boolean {
            beforeFirstWrite?.also { beforeFirstWrite = null }?.invoke()
            files[device] = content
            return true
        }
    }

    @Test
    fun `simultaneous writers lose nothing without conditional writes`() = runTest {
        val files = mutableMapOf<String, String>()
        val a = OwnCopy(files, "a")
        val b = OwnCopy(files, "b")
        a.beforeFirstWrite = { runSyncCycle(b, keypair, SyncSnapshot(notes = listOf(note("n", "from B", 300))), 1, 100) }
        val result = runSyncCycle(a, keypair, SyncSnapshot(notes = listOf(note("n", "from A", 200))), 1, 100)
        assertEquals(setOf("from B", "from A (conflict copy)"), result.merged.notes.map { it.title }.toSet())
    }

    @Test
    fun `a joining device takes the shared settings`() = runTest {
        val remote = MemoryTransport()
        runSyncCycle(remote, keypair, SyncSnapshot(settings = AppSettingsSnapshot(vibrateEnabled = false, updatedAt = 10)), 0, 0)
        val joined = runSyncCycle(remote, keypair, SyncSnapshot(settings = AppSettingsSnapshot(updatedAt = 99)), 0, 0)
        assertFalse(joined.merged.settings!!.vibrateEnabled)
    }

    @Test
    fun `the shared key file says which key it holds without the password`() {
        val text = RecoveryKeyFiles.seal(keypair, "correct horse battery".toCharArray())
        assertEquals(keypair.fingerprint, RecoveryKeyFiles.fingerprintOf(text))
    }

    @Test
    fun `the locked key travels inside the single sync file`() = runTest {
        val remote = MemoryTransport()
        val locked = RecoveryKeyFiles.seal(keypair, "abc123!".toCharArray(), minLength = 6)
        runSyncCycle(remote, keypair, SyncSnapshot(), 0, 0, lockedKey = locked)
        val other = runSyncCycle(remote, keypair, SyncSnapshot(), 0, 0)
        assertEquals(locked, other.lockedKey)
    }
}
