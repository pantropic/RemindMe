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

package com.ak.remindme.core.sync

import com.ak.remindme.core.backup.ZipEngine
import com.ak.remindme.core.backup.sanitizeNotesZeroLeak
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.model.RemindMeJson
import java.nio.charset.StandardCharsets

const val APP_FOLDER_NAME = "RemindMe"
const val APP_FILE_NAME = "remindme.rmdata"

object AppFile {
    private val HEADER = byteArrayOf('R'.code.toByte(), 'M'.code.toByte(), 'D'.code.toByte(), 1)
    private const val NONCE_BYTES = 24
    private const val MAX_PLAINTEXT_BYTES = 50 * 1024 * 1024

    private val key = CryptoVault.hkdfSha256(
        "com.ak.remindme.app-file".toByteArray(StandardCharsets.UTF_8),
        "remindme-app-file-salt-v1".toByteArray(StandardCharsets.UTF_8),
        "remindme-app-file-key-v1".toByteArray(StandardCharsets.UTF_8),
    )

    fun seal(snapshot: SyncSnapshot): ByteArray {
        val safe = snapshot.copy(notes = sanitizeNotesZeroLeak(snapshot.notes), settings = snapshot.settings?.portable())
        val plain = ZipEngine.compressPayload(
            RemindMeJson.encodeToString(SyncSnapshot.serializer(), safe).toByteArray(StandardCharsets.UTF_8),
        )
        val sealed = CryptoVault.encryptWithXChaCha(key, plain, HEADER)
        return HEADER + sealed.nonce + sealed.ciphertext
    }

    fun open(bytes: ByteArray): SyncSnapshot {
        require(bytes.size > HEADER.size + NONCE_BYTES && bytes.copyOfRange(0, HEADER.size).contentEquals(HEADER)) {
            "This is not a RemindMe file."
        }
        val plain = CryptoVault.decryptWithXChaCha(
            key,
            bytes.copyOfRange(HEADER.size, HEADER.size + NONCE_BYTES),
            bytes.copyOfRange(HEADER.size + NONCE_BYTES, bytes.size),
            HEADER,
        )
        val json = String(ZipEngine.decompressPayload(plain, MAX_PLAINTEXT_BYTES), StandardCharsets.UTF_8)
        val snapshot = RemindMeJson.decodeFromString(SyncSnapshot.serializer(), json)
        return snapshot.copy(notes = sanitizeNotesZeroLeak(snapshot.notes))
    }
}
