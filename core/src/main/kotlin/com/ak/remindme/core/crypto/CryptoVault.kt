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

import com.ak.remindme.core.backup.sanitizeNoteIdForFilename
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.isSafeSketchDataUrl as modelIsSafeSketchDataUrl
import com.google.crypto.tink.aead.internal.InsecureNonceXChaCha20Poly1305
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.generators.SCrypt
import org.bouncycastle.crypto.params.HKDFParameters
import org.bouncycastle.pqc.crypto.mlkem.MLKEMExtractor
import org.bouncycastle.pqc.crypto.mlkem.MLKEMGenerator
import org.bouncycastle.pqc.crypto.mlkem.MLKEMKeyGenerationParameters
import org.bouncycastle.pqc.crypto.mlkem.MLKEMKeyPairGenerator
import org.bouncycastle.pqc.crypto.mlkem.MLKEMParameters
import org.bouncycastle.pqc.crypto.mlkem.MLKEMPrivateKeyParameters
import org.bouncycastle.pqc.crypto.mlkem.MLKEMPublicKeyParameters
import java.nio.CharBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays

data class XChaChaEncrypted(
    val nonce: ByteArray,
    val ciphertext: ByteArray,
)

data class KemEncapsulation(
    val kemCiphertext: ByteArray,
    val sharedSecret: ByteArray,
)

object CryptoVault {
    const val XCHACHA_NONCE_LEN = 24
    const val SALT_LEN = 16
    const val KEY_LEN = 32

    val DEFAULT_SCRYPT_PARAMS = ScryptParams(n = 32768, r = 8, p = 1, dkLen = KEY_LEN)

    fun requireSafeKdfParams(params: ScryptParams) {
        require(
            params.n in 2..131072 && Integer.bitCount(params.n) == 1 &&
                params.r in 1..8 && params.p in 1..4 && params.dkLen == KEY_LEN,
        ) { "Unsupported key-derivation settings." }
    }

    val HKDF_INFO_VAULT: ByteArray =
        "remindme-pqc-vault-xchacha20-v1".toByteArray(StandardCharsets.UTF_8)
    val HKDF_INFO_NOTE_PQC: ByteArray =
        "remindme-pqc-note-recovery-v1".toByteArray(StandardCharsets.UTF_8)

    private val secureRandom = SecureRandom()

    fun generateXChaChaNonce(): ByteArray = ByteArray(XCHACHA_NONCE_LEN).also(secureRandom::nextBytes)

    fun randomBytes(length: Int): ByteArray = ByteArray(length).also(secureRandom::nextBytes)

    fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    fun bytesToHexLower(bytes: ByteArray): String {
        val hex = "0123456789abcdef"
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = hex[v ushr 4]
            out[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(out)
    }

    fun formatFingerprintHex(hex: String): String {
        val upper = hex.uppercase().take(16).padEnd(16, '0')
        return "${upper.substring(0, 4)}-${upper.substring(4, 8)}-${upper.substring(8, 12)}-${upper.substring(12, 16)}"
    }

    fun computeKeyFingerprint(publicKeyB64: String): String {
        val digest = sha256(Base64Codec.decode(publicKeyB64))
        return formatFingerprintHex(bytesToHexLower(digest.copyOf(8)))
    }

    fun validateNotePassword(password: String): String? = when {
        password.length < AppConstants.NOTE_PASSWORD_MIN_LENGTH ->
            "Password must be at least ${AppConstants.NOTE_PASSWORD_MIN_LENGTH} characters."
        password.length > AppConstants.NOTE_PASSWORD_MAX_LENGTH ->
            "Password must be ${AppConstants.NOTE_PASSWORD_MAX_LENGTH} characters or fewer."
        else -> null
    }

    fun validateNotePassword(password: CharArray): String? = when {
        password.size < AppConstants.NOTE_PASSWORD_MIN_LENGTH ->
            "Password must be at least ${AppConstants.NOTE_PASSWORD_MIN_LENGTH} characters."
        password.size > AppConstants.NOTE_PASSWORD_MAX_LENGTH ->
            "Password must be ${AppConstants.NOTE_PASSWORD_MAX_LENGTH} characters or fewer."
        else -> null
    }

    fun charArrayToUtf8Bytes(chars: CharArray): ByteArray {
        val byteBuffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(chars))
        return try {
            val out = ByteArray(byteBuffer.remaining())
            byteBuffer.get(out)
            out
        } finally {
            if (byteBuffer.hasArray()) {
                Arrays.fill(byteBuffer.array(), 0.toByte())
            }
        }
    }

    fun hkdfSha256(
        ikm: ByteArray,
        salt: ByteArray,
        info: ByteArray,
        length: Int = KEY_LEN,
    ): ByteArray {
        val generator = HKDFBytesGenerator(SHA256Digest())
        generator.init(HKDFParameters(ikm, salt, info))
        val out = ByteArray(length)
        generator.generateBytes(out, 0, length)
        return out
    }

    fun scryptDerive(
        passwordBytes: ByteArray,
        salt: ByteArray,
        params: ScryptParams = DEFAULT_SCRYPT_PARAMS,
    ): ByteArray = SCrypt.generate(passwordBytes, salt, params.n, params.r, params.p, params.dkLen)

    fun generatePqcKeypair(createdAt: Long = System.currentTimeMillis()): PqcKeypair {
        val generator = MLKEMKeyPairGenerator()
        generator.init(MLKEMKeyGenerationParameters(secureRandom, MLKEMParameters.ml_kem_768))
        val pair = generator.generateKeyPair()
        val pk = (pair.public as MLKEMPublicKeyParameters).encoded
        val sk = (pair.private as MLKEMPrivateKeyParameters).encoded
        val pkB64 = Base64Codec.encode(pk)
        val skB64 = Base64Codec.encode(sk)
        Arrays.fill(sk, 0.toByte())
        return PqcKeypair(
            algorithm = "ML-KEM-768",
            publicKey = pkB64,
            secretKey = skB64,
            fingerprint = computeKeyFingerprint(pkB64),
            createdAt = createdAt,
        )
    }

    fun mlKemEncapsulate(publicKeyBytes: ByteArray): KemEncapsulation {
        val pubParams = MLKEMPublicKeyParameters(MLKEMParameters.ml_kem_768, publicKeyBytes)
        val kemGen = MLKEMGenerator(secureRandom)
        val enc = kemGen.generateEncapsulated(pubParams)
        return KemEncapsulation(
            kemCiphertext = enc.encapsulation,
            sharedSecret = enc.secret,
        )
    }

    fun mlKemDecapsulate(kemCiphertext: ByteArray, secretKeyBytes: ByteArray): ByteArray {
        val privParams = MLKEMPrivateKeyParameters(MLKEMParameters.ml_kem_768, secretKeyBytes)
        val extractor = MLKEMExtractor(privParams)
        return extractor.extractSecret(kemCiphertext)
    }

    fun encryptWithXChaCha(
        key: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray = ByteArray(0),
    ): XChaChaEncrypted {
        val nonce = generateXChaChaNonce()
        val cipher = InsecureNonceXChaCha20Poly1305(key)
        val ciphertext = cipher.encrypt(nonce, plaintext, aad)
        return XChaChaEncrypted(nonce = nonce, ciphertext = ciphertext)
    }

    fun decryptWithXChaCha(
        key: ByteArray,
        nonce: ByteArray,
        ciphertext: ByteArray,
        aad: ByteArray = ByteArray(0),
    ): ByteArray {
        val cipher = InsecureNonceXChaCha20Poly1305(key)
        return cipher.decrypt(nonce, ciphertext, aad)
    }

    fun sealLockedNote(
        noteId: String,
        payload: LockedNotePayload,
        password: String,
        vaultPublicKeyB64: String,
        hideTitle: Boolean = false,
        lockedAt: Long = System.currentTimeMillis(),
    ): LockedNoteEnvelope {
        val pwChars = password.toCharArray()
        return try {
            sealLockedNote(noteId, payload, pwChars, vaultPublicKeyB64, hideTitle, lockedAt)
        } finally {
            Arrays.fill(pwChars, '\u0000')
        }
    }

    fun sealLockedNote(
        noteId: String,
        payload: LockedNotePayload,
        password: CharArray,
        vaultPublicKeyB64: String,
        hideTitle: Boolean = false,
        lockedAt: Long = System.currentTimeMillis(),
    ): LockedNoteEnvelope {
        val validationError = validateNotePassword(password)
        if (validationError != null) throw IllegalArgumentException(validationError)

        val salt = randomBytes(SALT_LEN)
        val pwBytes = charArrayToUtf8Bytes(password)
        val passwordKey = try {
            scryptDerive(pwBytes, salt, DEFAULT_SCRYPT_PARAMS)
        } finally {
            Arrays.fill(pwBytes, 0.toByte())
        }
        val session = LockedNoteSession(noteId, DEFAULT_SCRYPT_PARAMS, salt, passwordKey, vaultPublicKeyB64)
        return try {
            resealLockedNote(session, payload, hideTitle, lockedAt)
        } finally {
            session.wipe()
        }
    }

    fun resealLockedNote(
        session: LockedNoteSession,
        payload: LockedNotePayload,
        hideTitle: Boolean = false,
        lockedAt: Long = System.currentTimeMillis(),
    ): LockedNoteEnvelope {
        check(!session.isWiped) { "This note has been re-locked." }
        val aadStr = noteAad(session.noteId)
        val aad = aadStr.toByteArray(StandardCharsets.UTF_8)
        val cek = randomBytes(KEY_LEN)
        var sharedSecret: ByteArray? = null
        var pqcKek: ByteArray? = null
        val plaintext = RemindMeJson.encodeToString(LockedNotePayload.serializer(), payload)
            .toByteArray(StandardCharsets.UTF_8)

        try {
            val contentEnc = encryptWithXChaCha(cek, plaintext, aad)
            val pwWrap = encryptWithXChaCha(session.passwordKey, cek, aad)
            val kem = mlKemEncapsulate(Base64Codec.decode(session.vaultPublicKeyB64))
            sharedSecret = kem.sharedSecret
            pqcKek = hkdfSha256(sharedSecret, session.salt, HKDF_INFO_NOTE_PQC, KEY_LEN)
            val pqcWrap = encryptWithXChaCha(pqcKek, cek, aad)

            return LockedNoteEnvelope(
                version = 1,
                cipher = "XChaCha20-Poly1305",
                kem = "ML-KEM-768",
                kdf = "scrypt",
                kdfParams = session.kdfParams,
                salt = Base64Codec.encode(session.salt),
                passwordWrapNonce = Base64Codec.encode(pwWrap.nonce),
                passwordWrappedCek = Base64Codec.encode(pwWrap.ciphertext),
                pqcKemCiphertext = Base64Codec.encode(kem.kemCiphertext),
                pqcWrapNonce = Base64Codec.encode(pqcWrap.nonce),
                pqcWrappedCek = Base64Codec.encode(pqcWrap.ciphertext),
                contentNonce = Base64Codec.encode(contentEnc.nonce),
                contentCiphertext = Base64Codec.encode(contentEnc.ciphertext),
                aad = aadStr,
                lockedAt = lockedAt,
                hideTitle = hideTitle,
            )
        } finally {
            Arrays.fill(cek, 0.toByte())
            Arrays.fill(plaintext, 0.toByte())
            sharedSecret?.let { Arrays.fill(it, 0.toByte()) }
            pqcKek?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    private fun noteAad(noteId: String) = "remindme:note:$noteId:v1"

    fun openLockedNote(
        noteId: String,
        envelope: LockedNoteEnvelope,
        password: CharArray,
        vaultPublicKeyB64: String,
    ): Pair<LockedNotePayload, LockedNoteSession> {
        require(envelope.aad == noteAad(noteId)) { "This encrypted content belongs to a different note." }
        requireSafeKdfParams(envelope.kdfParams)
        val salt = Base64Codec.decode(envelope.salt)
        val pwBytes = charArrayToUtf8Bytes(password)
        val passwordKey = try {
            scryptDerive(pwBytes, salt, envelope.kdfParams)
        } finally {
            Arrays.fill(pwBytes, 0.toByte())
        }
        return try {
            decryptNote(envelope, passwordKey) to
                LockedNoteSession(noteId, envelope.kdfParams, salt, passwordKey, vaultPublicKeyB64)
        } catch (e: Exception) {
            Arrays.fill(passwordKey, 0.toByte())
            throw e
        }
    }

    private fun decryptNote(envelope: LockedNoteEnvelope, passwordKey: ByteArray): LockedNotePayload {
        val aad = envelope.aad.toByteArray(StandardCharsets.UTF_8)
        var cek: ByteArray? = null
        var plaintext: ByteArray? = null
        try {
            cek = try {
                decryptWithXChaCha(
                    key = passwordKey,
                    nonce = Base64Codec.decode(envelope.passwordWrapNonce),
                    ciphertext = Base64Codec.decode(envelope.passwordWrappedCek),
                    aad = aad,
                )
            } catch (_: Exception) {
                throw IllegalArgumentException("Incorrect password. Unable to decrypt note.")
            }
            plaintext = decryptWithXChaCha(
                key = cek,
                nonce = Base64Codec.decode(envelope.contentNonce),
                ciphertext = Base64Codec.decode(envelope.contentCiphertext),
                aad = aad,
            )
            return RemindMeJson.decodeFromString(
                LockedNotePayload.serializer(),
                String(plaintext, StandardCharsets.UTF_8),
            )
        } finally {
            cek?.let { Arrays.fill(it, 0.toByte()) }
            plaintext?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    fun unsealLockedNoteWithPassword(
        envelope: LockedNoteEnvelope,
        password: String,
    ): LockedNotePayload {
        val pwChars = password.toCharArray()
        return try {
            unsealLockedNoteWithPassword(envelope, pwChars)
        } finally {
            Arrays.fill(pwChars, '\u0000')
        }
    }

    fun unsealLockedNoteWithPassword(
        envelope: LockedNoteEnvelope,
        password: CharArray,
    ): LockedNotePayload {
        requireSafeKdfParams(envelope.kdfParams)
        val pwBytes = charArrayToUtf8Bytes(password)
        val passwordKey = scryptDerive(pwBytes, Base64Codec.decode(envelope.salt), envelope.kdfParams)
        return try {
            decryptNote(envelope, passwordKey)
        } finally {
            Arrays.fill(pwBytes, 0.toByte())
            Arrays.fill(passwordKey, 0.toByte())
        }
    }

    fun isMatchingKeypair(publicKeyB64: String, secretKeyB64: String): Boolean = try {
        val kem = mlKemEncapsulate(Base64Codec.decode(publicKeyB64))
        val secret = mlKemDecapsulate(kem.kemCiphertext, Base64Codec.decode(secretKeyB64))
        MessageDigest.isEqual(secret, kem.sharedSecret)
    } catch (_: Exception) {
        false
    }
    fun unsealLockedNoteWithPqc(
        envelope: LockedNoteEnvelope,
        vaultSecretKeyB64: String,
    ): LockedNotePayload {
        val aad = envelope.aad.toByteArray(StandardCharsets.UTF_8)
        val salt = Base64Codec.decode(envelope.salt)
        val skBytes = Base64Codec.decode(vaultSecretKeyB64)
        var sharedSecret: ByteArray? = null
        var pqcKek: ByteArray? = null
        var cek: ByteArray? = null
        var plaintext: ByteArray? = null

        try {
            sharedSecret = mlKemDecapsulate(Base64Codec.decode(envelope.pqcKemCiphertext), skBytes)
            pqcKek = hkdfSha256(sharedSecret, salt, HKDF_INFO_NOTE_PQC, KEY_LEN)
            cek = decryptWithXChaCha(
                key = pqcKek,
                nonce = Base64Codec.decode(envelope.pqcWrapNonce),
                ciphertext = Base64Codec.decode(envelope.pqcWrappedCek),
                aad = aad,
            )
            plaintext = decryptWithXChaCha(
                key = cek,
                nonce = Base64Codec.decode(envelope.contentNonce),
                ciphertext = Base64Codec.decode(envelope.contentCiphertext),
                aad = aad,
            )
            return RemindMeJson.decodeFromString(
                LockedNotePayload.serializer(),
                String(plaintext, StandardCharsets.UTF_8),
            )
        } finally {
            Arrays.fill(skBytes, 0.toByte())
            sharedSecret?.let { Arrays.fill(it, 0.toByte()) }
            pqcKek?.let { Arrays.fill(it, 0.toByte()) }
            cek?.let { Arrays.fill(it, 0.toByte()) }
            plaintext?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    inline fun <reified T> sealVaultFile(
        kind: VaultFileKind,
        data: T,
        vaultPublicKeyB64: String,
        fileId: String = kind.wireName(),
        updatedAt: Long = System.currentTimeMillis(),
    ): EncryptedVaultFileEnvelope =
        sealVaultFileWithSerializer(kind, data, serializer(), vaultPublicKeyB64, fileId, updatedAt)

    fun <T> sealVaultFileWithSerializer(
        kind: VaultFileKind,
        data: T,
        dataSerializer: KSerializer<T>,
        vaultPublicKeyB64: String,
        fileId: String = kind.wireName(),
        updatedAt: Long = System.currentTimeMillis(),
    ): EncryptedVaultFileEnvelope {
        val salt = randomBytes(SALT_LEN)
        val aadStr = "remindme:vault:${kind.wireName()}:$fileId:v1"
        val aad = aadStr.toByteArray(StandardCharsets.UTF_8)
        val pkBytes = Base64Codec.decode(vaultPublicKeyB64)
        val kem = mlKemEncapsulate(pkBytes)
        val key = hkdfSha256(kem.sharedSecret, salt, HKDF_INFO_VAULT, KEY_LEN)
        val plaintext = RemindMeJson.encodeToString(dataSerializer, data)
            .toByteArray(StandardCharsets.UTF_8)

        return try {
            val enc = encryptWithXChaCha(key, plaintext, aad)
            EncryptedVaultFileEnvelope(
                version = 1,
                kind = kind,
                cipher = "XChaCha20-Poly1305",
                kem = "ML-KEM-768",
                salt = Base64Codec.encode(salt),
                kemCiphertext = Base64Codec.encode(kem.kemCiphertext),
                nonce = Base64Codec.encode(enc.nonce),
                ciphertext = Base64Codec.encode(enc.ciphertext),
                aad = aadStr,
                updatedAt = updatedAt,
            )
        } finally {
            Arrays.fill(kem.sharedSecret, 0.toByte())
            Arrays.fill(key, 0.toByte())
            Arrays.fill(plaintext, 0.toByte())
        }
    }

    inline fun <reified T> unsealVaultFile(
        envelope: EncryptedVaultFileEnvelope,
        vaultSecretKeyB64: String,
    ): T = unsealVaultFileWithSerializer(envelope, serializer(), vaultSecretKeyB64)

    fun <T> unsealVaultFileWithSerializer(
        envelope: EncryptedVaultFileEnvelope,
        dataSerializer: KSerializer<T>,
        vaultSecretKeyB64: String,
    ): T {
        require(envelope.aad.startsWith("remindme:vault:${envelope.kind.wireName()}:")) { "Vault file has been swapped or altered." }
        val salt = Base64Codec.decode(envelope.salt)
        val aad = envelope.aad.toByteArray(StandardCharsets.UTF_8)
        val skBytes = Base64Codec.decode(vaultSecretKeyB64)
        var sharedSecret: ByteArray? = null
        var key: ByteArray? = null
        var plaintext: ByteArray? = null

        return try {
            sharedSecret = mlKemDecapsulate(Base64Codec.decode(envelope.kemCiphertext), skBytes)
            key = hkdfSha256(sharedSecret, salt, HKDF_INFO_VAULT, KEY_LEN)
            plaintext = decryptWithXChaCha(
                key = key,
                nonce = Base64Codec.decode(envelope.nonce),
                ciphertext = Base64Codec.decode(envelope.ciphertext),
                aad = aad,
            )
            RemindMeJson.decodeFromString(
                dataSerializer,
                String(plaintext, StandardCharsets.UTF_8),
            )
        } finally {
            Arrays.fill(skBytes, 0.toByte())
            sharedSecret?.let { Arrays.fill(it, 0.toByte()) }
            key?.let { Arrays.fill(it, 0.toByte()) }
            plaintext?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    fun buildVaultManifest(
        fingerprint: String,
        noteIds: List<String>,
        includeSettings: Boolean = false,
        includeSyncChecksum: Boolean = false,
        updatedAt: Long = System.currentTimeMillis(),
    ): VaultManifest {
        val files = buildList {
            add("manifest.json")
            add("pqc-public.key.json")
            add("reminders.enc.json")
            add("widgets.enc.json")
            if (includeSettings) add("settings.enc.json")
            if (includeSyncChecksum) add("sync-checksum.json")
            noteIds.forEach { id -> add("notes/${sanitizeNoteIdForFilename(id)}.enc.json") }
            add("README.txt")
        }
        return VaultManifest(
            format = "remindme-encrypted-vault",
            version = 1,
            folderName = AppConstants.VAULT_FOLDER_NAME,
            cipher = "XChaCha20-Poly1305",
            kem = "ML-KEM-768",
            kdf = "scrypt + HKDF-SHA256",
            pqcPublicKeyFingerprint = fingerprint,
            updatedAt = updatedAt,
            cloudSyncReady = true,
            files = files,
        )
    }

    fun buildVaultReadme(fingerprint: String): String = listOf(
        "Remind Me! Encrypted Vault",
        "==========================",
        "",
        "Folder: Remindme/",
        "Encryption: XChaCha20-Poly1305 (24-byte random nonce, authenticated with Poly1305)",
        "Key Exchange: ML-KEM-768 (NIST FIPS 203 post-quantum KEM) + HKDF-SHA256",
        "Locked Notes KDF: scrypt (N=32768, r=8, p=1) per-note salt + dual PQC recovery slot",
        "Vault Public Key Fingerprint: $fingerprint",
        "",
        "You can sync this entire Remindme/ folder with Google Drive, iCloud, Dropbox,",
        "OneDrive, Nextcloud/WebDAV, Syncthing, or any custom self-hosted cloud storage.",
        "Do NOT edit .enc.json files manually or Poly1305 authentication will reject them.",
        "",
    ).joinToString("\n")

    fun isSafeSketchDataUrl(value: String?): Boolean = modelIsSafeSketchDataUrl(value)
}

fun VaultFileKind.wireName(): String = when (this) {
    VaultFileKind.REMINDERS -> "reminders"
    VaultFileKind.NOTE -> "note"
    VaultFileKind.WIDGETS -> "widgets"
    VaultFileKind.SETTINGS -> "settings"
}
