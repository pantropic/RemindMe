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

package com.ak.remindme.core.backup

import com.ak.remindme.core.crypto.Base64Codec
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.PqcKeypair
import com.ak.remindme.core.crypto.ScryptParams
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.RemindMePrettyJson
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.sync.portable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.ZoneId
import java.util.Arrays

@Serializable
enum class BackupChecksumStatus {
    @SerialName("verified")
    VERIFIED,

    @SerialName("mismatch")
    MISMATCH,

    @SerialName("missing")
    MISSING,
}

@Serializable
data class BackupPayload(
    val version: Int,
    val appId: String,
    val createdAt: Long,
    val reminders: List<Reminder>,
    val notes: List<Note>,
    val noteLabels: List<String> = emptyList(),
    val widgets: List<HomeWidgetConfig>,
    val settings: AppSettingsSnapshot,
    val pqcPublicKey: String,
    val pqcSecretKey: String? = null,
)

data class BackupChecksumReport(
    val status: BackupChecksumStatus,
    val expected: String?,
    val actual: String,
    val warning: String?,
    val crcMismatches: List<String>,
)

data class BackupArchiveInfo(
    val archiveId: String,
    val version: Int,
    val createdAt: Long,
    val isPasswordProtected: Boolean,
    val shardCount: Int,
    val checksum: BackupChecksumReport,
)

data class RestoreBackupResult(
    val payload: BackupPayload,
    val checksum: BackupChecksumReport,
)

data class CreatedBackupZip(
    val filename: String,
    val bytes: ByteArray,
    val isPasswordProtected: Boolean,
    val checksumFingerprint: String,
)

data class BackupInput(
    val reminders: List<Reminder>,
    val notes: List<Note>,
    val noteLabels: List<String>,
    val widgets: List<HomeWidgetConfig>,
    val settings: AppSettingsSnapshot,
    val keypair: PqcKeypair,
)

@Serializable
private data class EmbeddedChecksumFile(
    val algorithm: String,
    val digestHex: String,
    val fingerprint: String,
    val entryCount: Int? = null,
    val createdAt: Long? = null,
    val note: String? = null,
)

@Serializable
private data class BinaryManifestBody(
    val archiveId: String,
    val version: Int,
    val createdAt: Long,
    val protected: Boolean,
    val shards: List<String>,
    val totalCipherBytes: Int,
)

@Serializable
private data class PasswordMetaBody(
    val cipher: String,
    val kdf: String,
    val kdfParams: ScryptParams,
    val salt: String,
    val pwWrapNonce: String,
    val pwWrappedCek: String,
    val contentNonce: String,
    val aad: String,
)

@Serializable
private data class PasswordKdfBody(
    val kem: String,
    val kemCiphertext: String,
    val pqcWrapNonce: String,
    val pqcWrappedCek: String,
)

@Serializable
private data class UnprotectedMetaBody(
    val s: String,
    val n: String,
    val a: String,
)

@Serializable
private data class UnprotectedKdfBody(
    val k: String,
    val t: String,
)

private data class ArchiveDigest(
    val digestHex: String,
    val fingerprint: String,
    val entryCount: Int,
)

object BackupArchive {
    private val MAGIC_MANIFEST = byteArrayOf(0x52, 0x4D, 0x58, 0x32)
    private val MAGIC_META = byteArrayOf(0x52, 0x4D, 0x42, 0x32)
    private val MAGIC_KDF = byteArrayOf(0x52, 0x4B, 0x44, 0x32)
    private const val CHECKSUM_ENTRY = "integrity.chk"
    private const val ARCHIVE_VERSION = 2
    private const val SALT_LEN = 16
    private const val KEY_LEN = 32
    private const val MIN_SHARD_SIZE = 24 * 1024
    private const val MAX_SHARDS = 48

    const val MAX_BACKUP_ZIP_BYTES = 25 * 1024 * 1024
    const val MAX_BACKUP_ENTRIES = 64
    const val MAX_BACKUP_UNCOMPRESSED_BYTES = 50 * 1024 * 1024

    private val HKDF_INFO_BACKUP_PW = "remindme-backup-pw-wrap-v2".toByteArray(StandardCharsets.UTF_8)
    private val HKDF_INFO_BACKUP_PQC = "remindme-backup-pqc-wrap-v2".toByteArray(StandardCharsets.UTF_8)
    private val HKDF_INFO_OBFUSCATED = "remindme-backup-hidden-mask-v2".toByteArray(StandardCharsets.UTF_8)
    private val MANIFEST_MASK_SALT = "rm-manifest-salt".toByteArray(StandardCharsets.UTF_8)

    fun formatChecksumFingerprint(hex: String): String = CryptoVault.formatFingerprintHex(hex)

    private fun concatBytes(vararg chunks: ByteArray): ByteArray {
        val total = chunks.sumOf { it.size }
        val out = ByteArray(total)
        var offset = 0
        for (chunk in chunks) {
            System.arraycopy(chunk, 0, out, offset, chunk.size)
            offset += chunk.size
        }
        return out
    }

    private fun xorBytes(a: ByteArray, b: ByteArray): ByteArray =
        ByteArray(a.size) { i -> (a[i].toInt() xor b[i % b.size].toInt()).toByte() }

    private fun hasMagic(bytes: ByteArray, magic: ByteArray): Boolean {
        if (bytes.size < magic.size) return false
        for (i in magic.indices) {
            if (bytes[i] != magic[i]) return false
        }
        return true
    }

    private fun deriveManifestMask(salt: ByteArray): ByteArray =
        CryptoVault.hkdfSha256(salt, MANIFEST_MASK_SALT, HKDF_INFO_OBFUSCATED, 64)

    private fun wrapOpaqueBinary(magic: ByteArray, jsonText: String, maskKey: ByteArray): ByteArray {
        val compressed = ZipEngine.compressPayload(jsonText.toByteArray(StandardCharsets.UTF_8))
        val masked = xorBytes(compressed, maskKey)
        return concatBytes(magic, masked)
    }

    private fun unwrapOpaqueBinary(raw: ByteArray, magic: ByteArray, maskKey: ByteArray): String {
        if (!hasMagic(raw, magic)) {
            throw IllegalArgumentException("Invalid or corrupted backup archive header.")
        }
        val masked = raw.copyOfRange(magic.size, raw.size)
        val compressed = xorBytes(masked, maskKey)
        val inflated = ZipEngine.decompressPayload(compressed, 2 * 1024 * 1024)
        return String(inflated, StandardCharsets.UTF_8)
    }

    private fun computeArchiveDigestHex(files: Map<String, ByteArray>): ArchiveDigest {
        val names = files.keys.filter { it != CHECKSUM_ENTRY }.sorted()
        val buffer = ByteArrayOutputStream()
        for (name in names) {
            val data = files[name]!!
            buffer.write("$name\u0000${data.size}\u0000".toByteArray(StandardCharsets.UTF_8))
            buffer.write(data)
            buffer.write(0xFF)
        }
        val digestHex = CryptoVault.bytesToHexLower(CryptoVault.sha256(buffer.toByteArray()))
        return ArchiveDigest(
            digestHex = digestHex,
            fingerprint = formatChecksumFingerprint(digestHex),
            entryCount = names.size,
        )
    }

    private fun verifyArchiveChecksum(
        files: Map<String, ByteArray>,
        crcMismatches: List<String>,
    ): BackupChecksumReport {
        val computed = computeArchiveDigestHex(files)
        val rawCheck = files[CHECKSUM_ENTRY]
            ?: return BackupChecksumReport(
                status = BackupChecksumStatus.MISSING,
                expected = null,
                actual = computed.fingerprint,
                warning = "Caution: No embedded checksum was found inside this backup. It may be from an older version or could have been accessed/modified by another party. Proceed carefully — import is still allowed.",
                crcMismatches = crcMismatches,
            )

        val parsed = try {
            RemindMeJson.decodeFromString(
                EmbeddedChecksumFile.serializer(),
                String(rawCheck, StandardCharsets.UTF_8),
            )
        } catch (_: Exception) {
            return BackupChecksumReport(
                status = BackupChecksumStatus.MISMATCH,
                expected = null,
                actual = computed.fingerprint,
                warning = "Caution: The checksum inside this backup could not be read. This export might have been accessed or tampered with by another party. You can still import it, so review your data cautiously.",
                crcMismatches = crcMismatches,
            )
        }

        val expectedFingerprint = formatChecksumFingerprint(parsed.digestHex)
        val digestMatches = parsed.digestHex.equals(computed.digestHex, ignoreCase = true)
        val countMatches = parsed.entryCount == null || parsed.entryCount == computed.entryCount

        return if (!digestMatches || !countMatches || crcMismatches.isNotEmpty()) {
            BackupChecksumReport(
                status = BackupChecksumStatus.MISMATCH,
                expected = expectedFingerprint,
                actual = computed.fingerprint,
                warning = "Caution: Checksum mismatch detected. This export might have been accessed or tampered with by another party. You are not locked out — proceed cautiously if you still want to import it.",
                crcMismatches = crcMismatches,
            )
        } else {
            BackupChecksumReport(
                status = BackupChecksumStatus.VERIFIED,
                expected = expectedFingerprint,
                actual = computed.fingerprint,
                warning = null,
                crcMismatches = emptyList(),
            )
        }
    }

    fun validateBackupPassword(password: String, advancedMode: Boolean): String? =
        if (advancedMode) {
            if (password.length < AppConstants.NOTE_PASSWORD_MIN_LENGTH) {
                "Use at least ${AppConstants.NOTE_PASSWORD_MIN_LENGTH} characters."
            } else {
                null
            }
        } else {
            when {
                password.length < AppConstants.BACKUP_PASSWORD_MIN_LENGTH ->
                    "Password must be at least ${AppConstants.BACKUP_PASSWORD_MIN_LENGTH} characters (or enable Advanced mode)."
                password.length > AppConstants.BACKUP_PASSWORD_MAX_LENGTH ->
                    "Password must be ${AppConstants.BACKUP_PASSWORD_MAX_LENGTH} characters or fewer (or enable Advanced mode)."
                else -> null
            }
        }

    fun buildBackupFilename(nowMillis: Long = System.currentTimeMillis()): String {
        val d = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        val yyyy = d.year
        val mm = d.monthValue.toString().padStart(2, '0')
        val dd = d.dayOfMonth.toString().padStart(2, '0')
        val suffix = CryptoVault.bytesToHexLower(CryptoVault.randomBytes(3))
        return "RemindMe-backup-$yyyy-$mm-$dd-$suffix.zip"
    }

    fun createBackupZip(
        input: BackupInput,
        password: String? = null,
        advancedMode: Boolean = false,
        createdAt: Long = System.currentTimeMillis(),
    ): CreatedBackupZip {
        val pw = password ?: ""
        val hasPassword = pw.isNotEmpty()
        if (hasPassword) {
            val err = validateBackupPassword(pw, advancedMode)
            if (err != null) throw IllegalArgumentException(err)
        }

        val archiveId = CryptoVault.bytesToHexLower(CryptoVault.randomBytes(12))
        val payload = BackupPayload(
            version = ARCHIVE_VERSION,
            appId = AppConstants.APP_ID,
            createdAt = createdAt,
            reminders = input.reminders,
            notes = sanitizeNotesZeroLeak(input.notes),
            noteLabels = input.noteLabels,
            widgets = input.widgets,
            settings = input.settings.portable(),
            pqcPublicKey = input.keypair.publicKey,
            pqcSecretKey = if (hasPassword) input.keypair.secretKey else null,
        )

        val payloadBytes = RemindMeJson.encodeToString(BackupPayload.serializer(), payload)
            .toByteArray(StandardCharsets.UTF_8)
        require(payloadBytes.size <= MAX_BACKUP_UNCOMPRESSED_BYTES) { "Too much data for one backup (50 MB limit). Remove some sketches." }
        val compressedPayload = ZipEngine.compressPayload(payloadBytes)
        val cek = CryptoVault.randomBytes(KEY_LEN)
        val salt = CryptoVault.randomBytes(SALT_LEN)
        val aadStr = "remindme:backup:$archiveId:v$ARCHIVE_VERSION:${if (hasPassword) "pw" else "hid"}"
        val aad = aadStr.toByteArray(StandardCharsets.UTF_8)

        val contentEnc = CryptoVault.encryptWithXChaCha(cek, compressedPayload, aad)
        val shards = mutableListOf<String>()
        val files = LinkedHashMap<String, ByteArray>()

        val shardSize = maxOf(MIN_SHARD_SIZE, (contentEnc.ciphertext.size + MAX_SHARDS - 1) / MAX_SHARDS)
        var offset = 0
        while (offset < contentEnc.ciphertext.size) {
            val end = minOf(offset + shardSize, contentEnc.ciphertext.size)
            val shardName = "blob/${CryptoVault.bytesToHexLower(CryptoVault.randomBytes(6))}.bin"
            shards += shardName
            files[shardName] = contentEnc.ciphertext.copyOfRange(offset, end)
            offset = end
        }

        val manifestSalt = CryptoVault.randomBytes(SALT_LEN)
        val manifestMask = deriveManifestMask(manifestSalt)
        val metaMask = deriveManifestMask(concatBytes(manifestSalt, byteArrayOf(0x01)))
        val kdfMask = deriveManifestMask(concatBytes(manifestSalt, byteArrayOf(0x02)))

        try {
            if (hasPassword) {
                val kdfParams = CryptoVault.DEFAULT_SCRYPT_PARAMS
                val pwBytes = pw.toByteArray(StandardCharsets.UTF_8)
                val pwKey = CryptoVault.scryptDerive(pwBytes, salt, kdfParams)
                val pwKek = CryptoVault.hkdfSha256(pwKey, salt, HKDF_INFO_BACKUP_PW, KEY_LEN)
                val pwWrap = CryptoVault.encryptWithXChaCha(pwKek, cek, aad)

                val pkBytes = Base64Codec.decode(input.keypair.publicKey)
                val kem = CryptoVault.mlKemEncapsulate(pkBytes)
                val pqcKek = CryptoVault.hkdfSha256(kem.sharedSecret, salt, HKDF_INFO_BACKUP_PQC, KEY_LEN)
                val pqcWrap = CryptoVault.encryptWithXChaCha(pqcKek, cek, aad)

                Arrays.fill(pwBytes, 0.toByte())
                Arrays.fill(pwKey, 0.toByte())
                Arrays.fill(pwKek, 0.toByte())
                Arrays.fill(kem.sharedSecret, 0.toByte())
                Arrays.fill(pqcKek, 0.toByte())

                val metaBody = PasswordMetaBody(
                    cipher = "XChaCha20-Poly1305",
                    kdf = "scrypt",
                    kdfParams = kdfParams,
                    salt = Base64Codec.encode(salt),
                    pwWrapNonce = Base64Codec.encode(pwWrap.nonce),
                    pwWrappedCek = Base64Codec.encode(pwWrap.ciphertext),
                    contentNonce = Base64Codec.encode(contentEnc.nonce),
                    aad = aadStr,
                )
                val kdfBody = PasswordKdfBody(
                    kem = "ML-KEM-768",
                    kemCiphertext = Base64Codec.encode(kem.kemCiphertext),
                    pqcWrapNonce = Base64Codec.encode(pqcWrap.nonce),
                    pqcWrappedCek = Base64Codec.encode(pqcWrap.ciphertext),
                )

                files["meta.rmb"] = wrapOpaqueBinary(
                    MAGIC_META,
                    RemindMeJson.encodeToString(PasswordMetaBody.serializer(), metaBody),
                    metaMask,
                )
                files["vault.kdf"] = wrapOpaqueBinary(
                    MAGIC_KDF,
                    RemindMeJson.encodeToString(PasswordKdfBody.serializer(), kdfBody),
                    kdfMask,
                )
            } else {
                val shareA = CryptoVault.randomBytes(KEY_LEN)
                val shareB = xorBytes(cek, shareA)

                files["meta.rmb"] = wrapOpaqueBinary(
                    MAGIC_META,
                    RemindMeJson.encodeToString(
                        UnprotectedMetaBody.serializer(),
                        UnprotectedMetaBody(
                            s = Base64Codec.encode(shareA),
                            n = Base64Codec.encode(contentEnc.nonce),
                            a = aadStr,
                        ),
                    ),
                    metaMask,
                )
                files["vault.kdf"] = wrapOpaqueBinary(
                    MAGIC_KDF,
                    RemindMeJson.encodeToString(
                        UnprotectedKdfBody.serializer(),
                        UnprotectedKdfBody(
                            k = Base64Codec.encode(shareB),
                            t = Base64Codec.encode(salt),
                        ),
                    ),
                    kdfMask,
                )
            }
        } finally {
            Arrays.fill(cek, 0.toByte())
        }

        val manifest = BinaryManifestBody(
            archiveId = archiveId,
            version = ARCHIVE_VERSION,
            createdAt = createdAt,
            protected = hasPassword,
            shards = shards,
            totalCipherBytes = contentEnc.ciphertext.size,
        )
        val manifestPayload = wrapOpaqueBinary(
            MAGIC_MANIFEST,
            RemindMeJson.encodeToString(BinaryManifestBody.serializer(), manifest),
            manifestMask,
        )
        files["manifest.rmx"] = concatBytes(manifestSalt, manifestPayload)

        val digest = computeArchiveDigestHex(files)
        val checksumObj = EmbeddedChecksumFile(
            algorithm = "SHA-256",
            digestHex = digest.digestHex,
            fingerprint = digest.fingerprint,
            entryCount = digest.entryCount,
            createdAt = createdAt,
            note = "SHA-256 checksum for detecting accidental damage. It is not a signature.",
        )
        files[CHECKSUM_ENTRY] = RemindMePrettyJson.encodeToString(
            EmbeddedChecksumFile.serializer(),
            checksumObj,
        ).toByteArray(StandardCharsets.UTF_8)

        val bytes = ZipEngine.buildZipArchive(files, createdAt)
        require(bytes.size <= MAX_BACKUP_ZIP_BYTES) { "Too much data for one backup (25 MB limit). Remove some sketches." }
        return CreatedBackupZip(
            filename = buildBackupFilename(createdAt),
            bytes = bytes,
            isPasswordProtected = hasPassword,
            checksumFingerprint = digest.fingerprint,
        )
    }

    private fun safeUnzipWarnOnly(zipBytes: ByteArray): Pair<Map<String, ByteArray>, List<String>> {
        if (zipBytes.isEmpty()) {
            throw IllegalArgumentException("The selected backup file is empty.")
        }
        if (zipBytes.size > MAX_BACKUP_ZIP_BYTES) {
            throw IllegalArgumentException("Backup file exceeds the 25 MB safety limit.")
        }
        val report = ZipEngine.parseZipArchiveWithReport(
            zipBytes = zipBytes,
            limits = SafeUnzipLimits(
                maxEntries = MAX_BACKUP_ENTRIES,
                maxTotalBytes = MAX_BACKUP_UNCOMPRESSED_BYTES,
            ),
            ignoreCrcMismatch = true,
        )
        return report.files to report.crcMismatches
    }

    private fun readManifestFromZip(files: Map<String, ByteArray>): Pair<BinaryManifestBody, ByteArray> {
        val rawManifest = files["manifest.rmx"]
        if (rawManifest == null || rawManifest.size <= SALT_LEN + MAGIC_MANIFEST.size) {
            throw IllegalArgumentException("Missing or invalid Remind Me! backup manifest.")
        }
        val manifestSalt = rawManifest.copyOfRange(0, SALT_LEN)
        val manifestMask = deriveManifestMask(manifestSalt)
        val jsonText = unwrapOpaqueBinary(
            rawManifest.copyOfRange(SALT_LEN, rawManifest.size),
            MAGIC_MANIFEST,
            manifestMask,
        )
        val manifest = RemindMeJson.decodeFromString(BinaryManifestBody.serializer(), jsonText)
        if (manifest.archiveId.isEmpty() || manifest.shards.isEmpty()) {
            throw IllegalArgumentException("Corrupted backup manifest.")
        }
        return manifest to manifestSalt
    }

    fun inspectBackupZip(zipBytes: ByteArray): BackupArchiveInfo {
        val (files, crcMismatches) = safeUnzipWarnOnly(zipBytes)
        val checksum = verifyArchiveChecksum(files, crcMismatches)
        val (manifest, _) = readManifestFromZip(files)
        return BackupArchiveInfo(
            archiveId = manifest.archiveId,
            version = manifest.version,
            createdAt = manifest.createdAt,
            isPasswordProtected = manifest.protected,
            shardCount = manifest.shards.size,
            checksum = checksum,
        )
    }

    fun restoreBackupZipWithReport(
        zipBytes: ByteArray,
        password: String? = null,
    ): RestoreBackupResult {
        val (files, crcMismatches) = safeUnzipWarnOnly(zipBytes)
        val checksum = verifyArchiveChecksum(files, crcMismatches)
        val (manifest, manifestSalt) = readManifestFromZip(files)

        val metaRaw = files["meta.rmb"]
        val kdfRaw = files["vault.kdf"]
        if (metaRaw == null || kdfRaw == null) {
            throw IllegalArgumentException("Backup archive is missing required encryption metadata.")
        }

        val shardOut = ByteArrayOutputStream(manifest.totalCipherBytes)
        for (shardName in manifest.shards) {
            ZipEngine.assertSafeArchivePath(shardName)
            val chunk = files[shardName]
                ?: throw IllegalArgumentException("Backup archive is incomplete (missing encrypted shard).")
            shardOut.write(chunk)
        }
        val contentCiphertext = shardOut.toByteArray()
        if (contentCiphertext.size != manifest.totalCipherBytes) {
            throw IllegalArgumentException("Backup archive integrity check failed (unexpected shard size).")
        }

        val metaMask = deriveManifestMask(concatBytes(manifestSalt, byteArrayOf(0x01)))
        val kdfMask = deriveManifestMask(concatBytes(manifestSalt, byteArrayOf(0x02)))

        val cek: ByteArray
        val contentNonce: ByteArray
        val aad: ByteArray

        if (manifest.protected) {
            if (password.isNullOrEmpty()) {
                throw IllegalArgumentException("This backup is password protected. Enter the backup password.")
            }
            val meta = RemindMeJson.decodeFromString(
                PasswordMetaBody.serializer(),
                unwrapOpaqueBinary(metaRaw, MAGIC_META, metaMask),
            )
            CryptoVault.requireSafeKdfParams(meta.kdfParams)
            val salt = Base64Codec.decode(meta.salt)
            val pwBytes = password.toByteArray(StandardCharsets.UTF_8)
            val pwKey = CryptoVault.scryptDerive(pwBytes, salt, meta.kdfParams)
            val pwKek = CryptoVault.hkdfSha256(pwKey, salt, HKDF_INFO_BACKUP_PW, KEY_LEN)
            aad = meta.aad.toByteArray(StandardCharsets.UTF_8)
            contentNonce = Base64Codec.decode(meta.contentNonce)
            try {
                cek = CryptoVault.decryptWithXChaCha(
                    key = pwKek,
                    nonce = Base64Codec.decode(meta.pwWrapNonce),
                    ciphertext = Base64Codec.decode(meta.pwWrappedCek),
                    aad = aad,
                )
            } catch (_: Exception) {
                throw IllegalArgumentException("Incorrect backup password or corrupted archive.")
            } finally {
                Arrays.fill(pwBytes, 0.toByte())
                Arrays.fill(pwKey, 0.toByte())
                Arrays.fill(pwKek, 0.toByte())
            }
        } else {
            val meta = RemindMeJson.decodeFromString(
                UnprotectedMetaBody.serializer(),
                unwrapOpaqueBinary(metaRaw, MAGIC_META, metaMask),
            )
            val kdf = RemindMeJson.decodeFromString(
                UnprotectedKdfBody.serializer(),
                unwrapOpaqueBinary(kdfRaw, MAGIC_KDF, kdfMask),
            )
            cek = xorBytes(Base64Codec.decode(meta.s), Base64Codec.decode(kdf.k))
            contentNonce = Base64Codec.decode(meta.n)
            aad = meta.a.toByteArray(StandardCharsets.UTF_8)
        }

        val compressedPayload = try {
            CryptoVault.decryptWithXChaCha(cek, contentNonce, contentCiphertext, aad)
        } catch (_: Exception) {
            throw IllegalArgumentException("Backup authentication failed — file may be corrupted or modified.")
        } finally {
            Arrays.fill(cek, 0.toByte())
        }

        val parsed = try {
            val inflated = ZipEngine.decompressPayload(compressedPayload, MAX_BACKUP_UNCOMPRESSED_BYTES)
            RemindMeJson.decodeFromString(
                BackupPayload.serializer(),
                String(inflated, StandardCharsets.UTF_8),
            )
        } catch (_: Exception) {
            throw IllegalArgumentException("Backup contents could not be decoded.")
        }

        val safePayload = parsed.copy(notes = sanitizeNotesZeroLeak(parsed.notes), settings = parsed.settings.portable())
        return RestoreBackupResult(payload = safePayload, checksum = checksum)
    }

    fun restoreBackupZip(zipBytes: ByteArray, password: String? = null): BackupPayload =
        restoreBackupZipWithReport(zipBytes, password).payload
}
