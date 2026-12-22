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

package com.ak.remindme.core.crypto

import com.ak.remindme.core.model.NoteBlock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ScryptParams(
    @SerialName("N")
    val n: Int = 16384,
    val r: Int = 8,
    val p: Int = 1,
    val dkLen: Int = 32,
)

@Serializable
data class PqcKeypair(
    val algorithm: String = "ML-KEM-768",
    val publicKey: String,
    val secretKey: String,
    val fingerprint: String,
    val createdAt: Long = 0L,
)

@Serializable
data class PqcPublicKeyFile(
    val algorithm: String = "ML-KEM-768",
    val fingerprint: String,
    val publicKey: String,
    val updatedAt: Long,
)

@Serializable
data class PqcRecoveryKeyFile(
    val format: String = "remindme-pqc-recovery-key",
    val version: Int = 1,
    val algorithm: String = "ML-KEM-768",
    val fingerprint: String,
    val publicKey: String,
    val secretKey: String,
    val createdAt: Long,
    val warning: String = "Keep this file strictly private. Anyone with this key can decrypt your vault files.",
)

@Serializable
data class LockedNotePayload(
    val title: String,
    val blocks: List<NoteBlock>,
    val labels: List<String> = emptyList(),
)

@Serializable
data class LockedNoteEnvelope(
    val version: Int = 1,
    val cipher: String = "XChaCha20-Poly1305",
    val kem: String = "ML-KEM-768",
    val kdf: String = "scrypt",
    val kdfParams: ScryptParams = ScryptParams(),
    val salt: String,
    val passwordWrapNonce: String,
    val passwordWrappedCek: String,
    val pqcKemCiphertext: String,
    val pqcWrapNonce: String,
    val pqcWrappedCek: String,
    val contentNonce: String,
    val contentCiphertext: String,
    val aad: String,
    val lockedAt: Long,
    val hideTitle: Boolean? = false,
)

@Serializable
enum class VaultFileKind {
    @SerialName("reminders")
    REMINDERS,

    @SerialName("note")
    NOTE,

    @SerialName("widgets")
    WIDGETS,

    @SerialName("settings")
    SETTINGS,
}

@Serializable
data class EncryptedVaultFileEnvelope(
    val version: Int = 1,
    val kind: VaultFileKind,
    val cipher: String = "XChaCha20-Poly1305",
    val kem: String = "ML-KEM-768",
    val salt: String,
    val kemCiphertext: String,
    val nonce: String,
    val ciphertext: String,
    val aad: String,
    val updatedAt: Long,
)

@Serializable
data class VaultManifest(
    val format: String = "remindme-encrypted-vault",
    val version: Int = 1,
    val folderName: String = "Remindme",
    val cipher: String = "XChaCha20-Poly1305",
    val kem: String = "ML-KEM-768",
    val kdf: String = "scrypt + HKDF-SHA256",
    val pqcPublicKeyFingerprint: String,
    val updatedAt: Long,
    val cloudSyncReady: Boolean = true,
    val files: List<String>,
)

@Serializable
data class VaultExportBundle(
    val manifest: VaultManifest,
    val pqcPublicKey: String,
    val reminders: EncryptedVaultFileEnvelope,
    val widgets: EncryptedVaultFileEnvelope,
    val settings: EncryptedVaultFileEnvelope? = null,
    val notes: Map<String, EncryptedVaultFileEnvelope> = emptyMap(),
)
