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

import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.RemindMePrettyJson
import kotlinx.serialization.Serializable
import java.nio.charset.StandardCharsets
import java.util.Arrays

@Serializable
data class ProtectedRecoveryKeyFile(
    val format: String,
    val version: Int,
    val kdfParams: ScryptParams,
    val salt: String,
    val nonce: String,
    val ciphertext: String,
    val fingerprint: String = "",
    val passwordSetAt: Long = 0L,
)

object RecoveryKeyFiles {
    private const val FORMAT = "remindme-pqc-recovery-key-encrypted"
    private val AAD = FORMAT.toByteArray(StandardCharsets.UTF_8)

    fun isProtected(text: String): Boolean = text.contains(FORMAT)

    fun plainText(keypair: PqcKeypair): String =
        "Remind Me! recovery key\n" +
            "Keep this file private. Anyone who has it can open your locked notes and synced data.\n" +
            "To use it: open a locked note, choose Forgot password, then pick this file.\n\n" +
            RemindMePrettyJson.encodeToString(
                PqcRecoveryKeyFile.serializer(),
                PqcRecoveryKeyFile(
                    fingerprint = keypair.fingerprint,
                    publicKey = keypair.publicKey,
                    secretKey = keypair.secretKey,
                    createdAt = keypair.createdAt,
                ),
            )

    fun fingerprintOf(text: String): String? =
        runCatching { RemindMeJson.decodeFromString(ProtectedRecoveryKeyFile.serializer(), text).fingerprint }
            .getOrNull()?.takeIf { it.isNotEmpty() }

    fun passwordSetAt(text: String): Long =
        runCatching { RemindMeJson.decodeFromString(ProtectedRecoveryKeyFile.serializer(), text).passwordSetAt }.getOrDefault(0L)

    fun seal(
        keypair: PqcKeypair,
        password: CharArray,
        params: ScryptParams = CryptoVault.DEFAULT_SCRYPT_PARAMS,
        minLength: Int = AppConstants.RECOVERY_PASSWORD_MIN_LENGTH,
    ): String {
        require(password.size >= minLength) { "Use at least $minLength characters." }
        val plain = RemindMeJson.encodeToString(
            PqcRecoveryKeyFile.serializer(),
            PqcRecoveryKeyFile(
                fingerprint = keypair.fingerprint,
                publicKey = keypair.publicKey,
                secretKey = keypair.secretKey,
                createdAt = keypair.createdAt,
            ),
        ).toByteArray(StandardCharsets.UTF_8)
        val salt = CryptoVault.randomBytes(CryptoVault.SALT_LEN)
        val pwBytes = CryptoVault.charArrayToUtf8Bytes(password)
        val key = CryptoVault.scryptDerive(pwBytes, salt, params)
        try {
            val enc = CryptoVault.encryptWithXChaCha(key, plain, AAD)
            return RemindMePrettyJson.encodeToString(
                ProtectedRecoveryKeyFile.serializer(),
                ProtectedRecoveryKeyFile(
                    format = FORMAT,
                    version = 1,
                    kdfParams = params,
                    salt = Base64Codec.encode(salt),
                    nonce = Base64Codec.encode(enc.nonce),
                    ciphertext = Base64Codec.encode(enc.ciphertext),
                    fingerprint = keypair.fingerprint,
                    passwordSetAt = System.currentTimeMillis(),
                ),
            )
        } finally {
            Arrays.fill(pwBytes, 0.toByte())
            Arrays.fill(key, 0.toByte())
            Arrays.fill(plain, 0.toByte())
        }
    }

    fun open(text: String, password: CharArray): PqcKeypair {
        val json = if (text.contains(FORMAT)) {
            val file = RemindMeJson.decodeFromString(ProtectedRecoveryKeyFile.serializer(), text)
            CryptoVault.requireSafeKdfParams(file.kdfParams)
            val pwBytes = CryptoVault.charArrayToUtf8Bytes(password)
            val key = CryptoVault.scryptDerive(pwBytes, Base64Codec.decode(file.salt), file.kdfParams)
            try {
                String(
                    CryptoVault.decryptWithXChaCha(key, Base64Codec.decode(file.nonce), Base64Codec.decode(file.ciphertext), AAD),
                    StandardCharsets.UTF_8,
                )
            } catch (_: Exception) {
                throw IllegalArgumentException("Wrong recovery password, or the file is damaged.")
            } finally {
                Arrays.fill(pwBytes, 0.toByte())
                Arrays.fill(key, 0.toByte())
            }
        } else {
            text.substring(maxOf(0, text.indexOf('{')))
        }
        val parsed = RemindMeJson.decodeFromString(PqcRecoveryKeyFile.serializer(), json)
        require(parsed.algorithm == "ML-KEM-768" && CryptoVault.isMatchingKeypair(parsed.publicKey, parsed.secretKey)) {
            "Invalid ML-KEM-768 recovery key file."
        }
        return PqcKeypair(
            algorithm = "ML-KEM-768",
            publicKey = parsed.publicKey,
            secretKey = parsed.secretKey,
            fingerprint = CryptoVault.computeKeyFingerprint(parsed.publicKey),
            createdAt = if (parsed.createdAt > 0L) parsed.createdAt else System.currentTimeMillis(),
        )
    }
}