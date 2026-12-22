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

import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.LockedNotePayload
import com.ak.remindme.core.crypto.VaultFileKind
import com.ak.remindme.core.model.NoteBlock
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.Reminder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class CryptoVaultTest {
    @Test
    fun `validateNotePassword enforces 8 to 64 chars with no complexity rules`() {
        assertNotNull(CryptoVault.validateNotePassword(""))
        assertNotNull(CryptoVault.validateNotePassword("1234567"))
        assertNull(CryptoVault.validateNotePassword("12345678"))
        assertNull(CryptoVault.validateNotePassword("abcdefgh"))
        assertNull(CryptoVault.validateNotePassword("a".repeat(64)))
        assertNotNull(CryptoVault.validateNotePassword("a".repeat(65)))
    }

    @Test
    fun `ML-KEM-768 keypair plus XChaCha20-Poly1305 roundtrip and tamper detection`() {
        val kp = CryptoVault.generatePqcKeypair()
        assertEquals("ML-KEM-768", kp.algorithm)
        assertTrue(Regex("^[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}-[0-9A-F]{4}$").matches(kp.fingerprint))

        val key = ByteArray(32) { 7 }
        val aad = "remindme:test:v1".toByteArray(StandardCharsets.UTF_8)
        val msg = "secret quantum-safe note".toByteArray(StandardCharsets.UTF_8)
        val enc = CryptoVault.encryptWithXChaCha(key, msg, aad)
        assertEquals(24, enc.nonce.size)

        val decrypted = CryptoVault.decryptWithXChaCha(key, enc.nonce, enc.ciphertext, aad)
        assertArrayEquals(msg, decrypted)

        val tampered = enc.ciphertext.copyOf()
        tampered[0] = (tampered[0].toInt() xor 0xFF).toByte()
        assertThrows(Exception::class.java) {
            CryptoVault.decryptWithXChaCha(key, enc.nonce, tampered, aad)
        }

        assertThrows(Exception::class.java) {
            CryptoVault.decryptWithXChaCha(
                key,
                enc.nonce,
                enc.ciphertext,
                "wrong-aad".toByteArray(StandardCharsets.UTF_8),
            )
        }
    }

    @Test
    fun `two encryptions of the same input never share a nonce`() {
        val key = ByteArray(32) { 9 }
        val msg = "identical plaintext payload".toByteArray(StandardCharsets.UTF_8)
        val aad = "remindme:nonce-test:v1".toByteArray(StandardCharsets.UTF_8)

        val first = CryptoVault.encryptWithXChaCha(key, msg, aad)
        val second = CryptoVault.encryptWithXChaCha(key, msg, aad)
        assertFalse(first.nonce.contentEquals(second.nonce))
        assertFalse(first.ciphertext.contentEquals(second.ciphertext))

        val seenNonces = HashSet<String>()
        repeat(64) {
            val nonceHex = CryptoVault.bytesToHexLower(CryptoVault.generateXChaChaNonce())
            assertTrue("Duplicate nonce detected!", seenNonces.add(nonceHex))
        }
    }

    @Test
    fun `locked note seal and unseal hides plaintext and enforces password or PQC key`() {
        val kp = CryptoVault.generatePqcKeypair()
        val payload = LockedNotePayload(
            title = "Private Journal",
            blocks = listOf(NoteBlock("b1", NoteBlockType.PARAGRAPH, "Top secret passphrase 9942!")),
            labels = listOf("Personal"),
        )

        val envelope = CryptoVault.sealLockedNote("note-123", payload, "simple-pw", kp.publicKey, hideTitle = true)
        assertEquals("XChaCha20-Poly1305", envelope.cipher)
        assertEquals("ML-KEM-768", envelope.kem)
        assertEquals(true, envelope.hideTitle)

        val serialized = com.ak.remindme.core.model.RemindMeJson.encodeToString(
            com.ak.remindme.core.crypto.LockedNoteEnvelope.serializer(),
            envelope,
        )
        assertFalse(serialized.contains("Top secret passphrase"))
        assertFalse(serialized.contains("Private Journal"))
        assertFalse(serialized.contains("simple-pw"))

        assertThrows(Exception::class.java) {
            CryptoVault.unsealLockedNoteWithPassword(envelope, "wrong1")
        }

        val unlocked = CryptoVault.unsealLockedNoteWithPassword(envelope, "simple-pw")
        assertEquals(payload, unlocked)

        val pqcUnlocked = CryptoVault.unsealLockedNoteWithPqc(envelope, kp.secretKey)
        assertEquals(payload, pqcUnlocked)

        val resealed = CryptoVault.sealLockedNote("note-123", payload, "simple-pw", kp.publicKey, hideTitle = true)
        assertNotEquals(envelope.contentNonce, resealed.contentNonce)
        assertNotEquals(envelope.passwordWrapNonce, resealed.passwordWrapNonce)
        assertNotEquals(envelope.pqcWrapNonce, resealed.pqcWrapNonce)
    }

    @Test
    fun `vault file encryption roundtrip and manifest generation`() {
        val kp = CryptoVault.generatePqcKeypair()
        val otherKp = CryptoVault.generatePqcKeypair()
        val data = listOf(
            Reminder(
                id = 1L,
                title = "Dentist appointment",
                dueDate = 1_760_000_000_000L,
            ),
        )
        val env = CryptoVault.sealVaultFile(VaultFileKind.REMINDERS, data, kp.publicKey)
        assertEquals("XChaCha20-Poly1305", env.cipher)
        assertEquals("ML-KEM-768", env.kem)
        assertFalse(
            com.ak.remindme.core.model.RemindMeJson.encodeToString(
                com.ak.remindme.core.crypto.EncryptedVaultFileEnvelope.serializer(),
                env,
            ).contains("Dentist"),
        )

        val decrypted: List<Reminder> = CryptoVault.unsealVaultFile(env, kp.secretKey)
        assertEquals(data, decrypted)

        assertThrows(Exception::class.java) {
            CryptoVault.unsealVaultFile<List<Reminder>>(env, otherKp.secretKey)
        }

        val manifest = CryptoVault.buildVaultManifest(
            fingerprint = kp.fingerprint,
            noteIds = listOf("n1", "n2"),
            includeSettings = true,
            includeSyncChecksum = true,
        )
        assertEquals("Remindme", manifest.folderName)
        assertTrue(manifest.files.contains("notes/n1.enc.json"))
        assertTrue(manifest.files.contains("reminders.enc.json"))
        assertTrue(manifest.files.contains("settings.enc.json"))
        assertTrue(manifest.files.contains("sync-checksum.json"))
    }

    @Test
    fun `isSafeSketchDataUrl permits only PNG base64 URLs`() {
        assertTrue(CryptoVault.isSafeSketchDataUrl("data:image/png;base64,iVBORw0KGgo="))
        assertFalse(CryptoVault.isSafeSketchDataUrl("data:image/svg+xml;base64,PHN2Zz4="))
        assertFalse(CryptoVault.isSafeSketchDataUrl("javascript:alert(1)"))
    }
}
