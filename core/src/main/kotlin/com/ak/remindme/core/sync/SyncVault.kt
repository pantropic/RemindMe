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
import com.ak.remindme.core.crypto.Base64Codec
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.PqcKeypair
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.RemindMePrettyJson
import com.ak.remindme.core.model.Reminder
import kotlinx.serialization.Serializable
import java.nio.charset.StandardCharsets
import java.util.Arrays

const val SYNC_FILE_NAME = "remindme-sync.enc.json"

const val SYNC_KEY_FILE_NAME = "remindme-sync-key.json"
private const val SYNC_FORMAT = "remindme-sync"
private const val MAX_SYNC_PLAINTEXT_BYTES = 50 * 1024 * 1024

@Serializable
data class SyncSnapshot(
    val reminders: List<Reminder> = emptyList(),
    val notes: List<Note> = emptyList(),
    val noteLabels: List<String> = emptyList(),
    val widgets: List<HomeWidgetConfig> = emptyList(),
    val tombstones: Map<String, Long> = emptyMap(),
    val settings: AppSettingsSnapshot? = null,
)

@Serializable
data class SyncEnvelope(
    val format: String,
    val version: Int,
    val keyFingerprint: String,
    val generation: Long,
    val updatedAt: Long,
    val nonce: String,
    val ciphertext: String,
    val lockedKey: String = "",
)

class WrongSyncKeyException(val fingerprint: String) : IllegalStateException(
    "The synced data was encrypted with another device's key ($fingerprint). " +
        "Import that device's recovery key first. Nothing was changed.",
)

object SyncCrypto {
    private val SALT = "remindme-sync-salt-v1".toByteArray(StandardCharsets.UTF_8)
    private val INFO = "remindme-sync-xchacha20-v1".toByteArray(StandardCharsets.UTF_8)

    private fun key(keypair: PqcKeypair): ByteArray {
        val secret = Base64Codec.decode(keypair.secretKey)
        return try {
            CryptoVault.hkdfSha256(secret, SALT, INFO)
        } finally {
            Arrays.fill(secret, 0.toByte())
        }
    }

    private fun aad(fingerprint: String, generation: Long, updatedAt: Long) =
        "$SYNC_FORMAT:1:$fingerprint:$generation:$updatedAt".toByteArray(StandardCharsets.UTF_8)

    fun looksLikeSyncFile(text: String): Boolean = text.contains("\"$SYNC_FORMAT\"")

    fun seal(snapshot: SyncSnapshot, keypair: PqcKeypair, generation: Long, updatedAt: Long = System.currentTimeMillis(), lockedKey: String = ""): String {
        val safe = snapshot.copy(notes = sanitizeNotesZeroLeak(snapshot.notes), settings = snapshot.settings?.portable())
        val plain = ZipEngine.compressPayload(
            RemindMeJson.encodeToString(SyncSnapshot.serializer(), safe).toByteArray(StandardCharsets.UTF_8),
        )
        val key = key(keypair)
        try {
            val enc = CryptoVault.encryptWithXChaCha(key, plain, aad(keypair.fingerprint, generation, updatedAt))
            return RemindMePrettyJson.encodeToString(
                SyncEnvelope.serializer(),
                SyncEnvelope(
                    SYNC_FORMAT, 1, keypair.fingerprint, generation, updatedAt,
                    Base64Codec.encode(enc.nonce), Base64Codec.encode(enc.ciphertext), lockedKey,
                ),
            )
        } finally {
            Arrays.fill(key, 0.toByte())
        }
    }

    fun open(text: String, keypair: PqcKeypair): Pair<SyncSnapshot, SyncEnvelope> {
        val env = RemindMeJson.decodeFromString(SyncEnvelope.serializer(), text)
        require(env.format == SYNC_FORMAT && env.version == 1) { "Unsupported sync file. Update the app." }
        if (env.keyFingerprint != keypair.fingerprint) throw WrongSyncKeyException(env.keyFingerprint)
        val key = key(keypair)
        val plain = try {
            CryptoVault.decryptWithXChaCha(
                key,
                Base64Codec.decode(env.nonce),
                Base64Codec.decode(env.ciphertext),
                aad(env.keyFingerprint, env.generation, env.updatedAt),
            )
        } catch (_: Exception) {
            throw IllegalStateException("The synced file failed authentication (damaged or tampered). Nothing was changed.")
        } finally {
            Arrays.fill(key, 0.toByte())
        }
        val json = String(ZipEngine.decompressPayload(plain, MAX_SYNC_PLAINTEXT_BYTES), StandardCharsets.UTF_8)
        val snapshot = RemindMeJson.decodeFromString(SyncSnapshot.serializer(), json)
        return snapshot.copy(notes = sanitizeNotesZeroLeak(snapshot.notes)) to env
    }
}

fun AppSettingsSnapshot.portable(): AppSettingsSnapshot = copy(cloudSyncConfig = null)