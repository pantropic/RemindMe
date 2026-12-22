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

package com.ak.remindme.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.documentfile.provider.DocumentFile
import com.ak.remindme.core.backup.sanitizeNotesZeroLeak
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.EncryptedVaultFileEnvelope
import com.ak.remindme.core.crypto.PqcKeypair
import com.ak.remindme.core.crypto.RecoveryKeyFiles
import com.ak.remindme.core.crypto.VaultExportBundle
import com.ak.remindme.core.crypto.VaultFileKind
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.sync.CloudSettingsBundle
import com.ak.remindme.core.sync.CloudSyncTransport
import com.ak.remindme.core.sync.RemoteDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

data class VaultStatus(
    val fingerprint: String,
    val algorithm: String = "XChaCha20-Poly1305 + ML-KEM-768",
    val folderName: String = AppConstants.VAULT_FOLDER_NAME,
    val folderConnected: Boolean,
    val connectedParentName: String?,
    val lastSyncedAt: Long?,
    val fileCount: Int,
    val files: List<String>,
)

data class DecryptedVaultData(
    val reminders: List<Reminder>,
    val notes: List<Note>,
    val widgets: List<HomeWidgetConfig>,
    val settings: AppSettingsSnapshot? = null,
    val noteLabels: List<String>? = null,
)

class KeyUnavailableException : IllegalStateException(
    "The encryption key could not be read from the Android Keystore. Restart the device and try again, " +
        "or import your recovery key.",
)

class VaultStorage(private val context: Context) {
    private val keyPqcKeypairEnc = stringPreferencesKey("com_ak_remindme_pqc_keypair_ks_v1")
    private val keyFolderUri = stringPreferencesKey("com_ak_remindme_saf_folder_uri")
    private val keyFolderLabel = stringPreferencesKey("com_ak_remindme_saf_folder_label")

    private suspend fun pref(key: androidx.datastore.preferences.core.Preferences.Key<String>): String? =
        context.remindMeDataStore.data.map { it[key] }.first()

    suspend fun getOrCreateKeypair(): PqcKeypair = withContext(Dispatchers.IO) {
        keyMutex.withLock {
            val enc = pref(keyPqcKeypairEnc)
            if (enc == null) {
                CryptoVault.generatePqcKeypair().also { persistKeypair(it) }
            } else {
                KeystoreCrypto.decrypt(enc)
                    ?.let { runCatching { RemindMeJson.decodeFromString(PqcKeypair.serializer(), it) }.getOrNull() }
                    ?.takeIf { it.algorithm == "ML-KEM-768" && it.publicKey.isNotEmpty() && it.secretKey.isNotEmpty() }
                    ?: throw KeyUnavailableException()
            }
        }
    }

    private suspend fun persistKeypair(kp: PqcKeypair) {
        val encrypted = KeystoreCrypto.encrypt(RemindMeJson.encodeToString(PqcKeypair.serializer(), kp))
        context.remindMeDataStore.edit { it[keyPqcKeypairEnc] = encrypted }
    }

    suspend fun restoreKeypairFromKeys(publicKey: String, secretKey: String): PqcKeypair {
        require(CryptoVault.isMatchingKeypair(publicKey, secretKey)) { "The keys in this backup do not belong together." }
        val kp = PqcKeypair(
            algorithm = "ML-KEM-768",
            publicKey = publicKey,
            secretKey = secretKey,
            fingerprint = CryptoVault.computeKeyFingerprint(publicKey),
            createdAt = System.currentTimeMillis(),
        )
        keyMutex.withLock { persistKeypair(kp) }
        return kp
    }

    suspend fun exportRecoveryKey(password: CharArray): String = RecoveryKeyFiles.seal(getOrCreateKeypair(), password)

    suspend fun importRecoveryKey(text: String, password: CharArray): PqcKeypair {
        val kp = RecoveryKeyFiles.open(text, password)
        keyMutex.withLock { persistKeypair(kp) }
        return kp
    }

    suspend fun connectFolderUri(treeUri: Uri): String = withContext(Dispatchers.IO) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(treeUri, flags)
        val label = DocumentFile.fromTreeUri(context, treeUri)?.name ?: "Folder"
        context.remindMeDataStore.edit { prefs ->
            prefs[keyFolderUri] = treeUri.toString()
            prefs[keyFolderLabel] = label
        }
        label
    }

    suspend fun disconnectFolder() = withContext(Dispatchers.IO) {
        pref(keyFolderUri)?.let {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.releasePersistableUriPermission(Uri.parse(it), flags)
            }
        }
        context.remindMeDataStore.edit { prefs ->
            prefs.remove(keyFolderUri)
            prefs.remove(keyFolderLabel)
        }
    }

    suspend fun folderUri(): String? = pref(keyFolderUri)

    private fun vaultDir(uri: String, create: Boolean): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, Uri.parse(uri)) ?: return null
        if (root.name == AppConstants.VAULT_FOLDER_NAME) return root
        return root.findFile(AppConstants.VAULT_FOLDER_NAME)
            ?: if (create) root.createDirectory(AppConstants.VAULT_FOLDER_NAME) else null
    }

    private fun readText(file: DocumentFile): String =
        context.contentResolver.openInputStream(file.uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
            ?: error("Couldn't read ${file.name} from the connected folder.")

    private fun writeText(dir: DocumentFile, name: String, content: String) {
        val file = dir.findFile(name)
            ?: dir.createFile("application/octet-stream", name)
            ?: error("Couldn't create $name in the connected folder.")
        val stream = context.contentResolver.openOutputStream(file.uri, "wt")
            ?: error("Couldn't write $name to the connected folder.")
        stream.bufferedWriter(StandardCharsets.UTF_8).use { it.write(content) }
    }

    private fun versionOf(content: String) =
        CryptoVault.bytesToHexLower(CryptoVault.sha256(content.toByteArray(StandardCharsets.UTF_8)))

    suspend fun folderTransport(): CloudSyncTransport? {
        val uri = folderUri() ?: return null
        fun dir() = vaultDir(uri, create = true)?.takeIf { it.canWrite() }
            ?: error("The connected folder is not writable. Connect it again.")
        return object : CloudSyncTransport {
            override suspend fun read(name: String): RemoteDoc? = withContext(Dispatchers.IO) {
                dir().findFile(name)?.let { file -> readText(file).let { RemoteDoc(it, versionOf(it)) } }
            }

            override suspend fun write(name: String, content: String, expectedVersion: String?): Boolean =
                withContext(Dispatchers.IO) {
                    val folder = dir()
                    val previous = folder.findFile(name)?.let(::readText)
                    if (previous?.let(::versionOf) != expectedVersion) {
                        false
                    } else {
                        if (previous != null) writeText(folder, "$name.bak", previous)
                        writeText(folder, name, content)
                        true
                    }
                }
        }
    }

    suspend fun getStatus(lastSyncedAt: Long? = null): VaultStatus = withContext(Dispatchers.IO) {
        val fingerprint = runCatching { getOrCreateKeypair().fingerprint }.getOrDefault("Key unavailable")
        val uri = folderUri()
        var connected = false
        var files = emptyList<String>()
        if (uri != null) {
            runCatching {
                val dir = vaultDir(uri, create = false)
                connected = DocumentFile.fromTreeUri(context, Uri.parse(uri))?.canWrite() == true
                files = dir?.listFiles()?.mapNotNull { it.name }?.sorted().orEmpty()
            }
        }
        VaultStatus(
            fingerprint = fingerprint,
            folderConnected = connected,
            connectedParentName = pref(keyFolderLabel),
            lastSyncedAt = lastSyncedAt,
            fileCount = files.size,
            files = files,
        )
    }
    suspend fun decryptVaultBundle(rawJson: String, secretKeyOverride: String? = null): DecryptedVaultData {
        val parsed = RemindMeJson.decodeFromString(VaultExportBundle.serializer(), rawJson)
        if (parsed.manifest.format != "remindme-encrypted-vault") {
            throw IllegalArgumentException("Selected file is not a valid Remindme encrypted vault.")
        }
        val sk = secretKeyOverride ?: getOrCreateKeypair().secretKey
        val reminders: List<Reminder> = CryptoVault.unsealVaultFile(parsed.reminders, sk)
        val widgets: List<HomeWidgetConfig> = CryptoVault.unsealVaultFile(parsed.widgets, sk)
        val notes = parsed.notes.values
            .filter { it.cipher == "XChaCha20-Poly1305" && it.kem == "ML-KEM-768" }
            .map { CryptoVault.unsealVaultFile<Note>(it, sk) }
        val settingsBundle: CloudSettingsBundle? = parsed.settings?.let {
            try {
                CryptoVault.unsealVaultFile(it, sk)
            } catch (_: Exception) {
                null
            }
        }
        return DecryptedVaultData(
            reminders = reminders,
            notes = sanitizeNotesZeroLeak(notes),
            widgets = widgets,
            settings = settingsBundle?.settings,
            noteLabels = settingsBundle?.noteLabels,
        )
    }

    suspend fun readLegacyFolderVault(): DecryptedVaultData? = withContext(Dispatchers.IO) {
        val uriStr = context.remindMeDataStore.data.map { it[keyFolderUri] }.first() ?: return@withContext null
        val sk = getOrCreateKeypair().secretKey
        try {
            val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(uriStr)) ?: return@withContext null
            val remindmeDir = if (rootDoc.name == AppConstants.VAULT_FOLDER_NAME) rootDoc else rootDoc.findFile(AppConstants.VAULT_FOLDER_NAME)
                ?: return@withContext null

            fun readFileText(dir: DocumentFile, name: String): String? {
                val f = dir.findFile(name) ?: return null
                return context.contentResolver.openInputStream(f.uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
            }

            val remindersText = readFileText(remindmeDir, "reminders.enc.json") ?: return@withContext null
            val widgetsText = readFileText(remindmeDir, "widgets.enc.json") ?: return@withContext null
            val reminders: List<Reminder> = CryptoVault.unsealVaultFile(
                RemindMeJson.decodeFromString(EncryptedVaultFileEnvelope.serializer(), remindersText),
                sk,
            )
            val widgets: List<HomeWidgetConfig> = CryptoVault.unsealVaultFile(
                RemindMeJson.decodeFromString(EncryptedVaultFileEnvelope.serializer(), widgetsText),
                sk,
            )
            val notes = mutableListOf<Note>()
            remindmeDir.findFile("notes")?.listFiles()?.forEach { file ->
                val name = file.name ?: return@forEach
                if (file.isFile && name.endsWith(".enc.json")) {
                    val noteText = context.contentResolver.openInputStream(file.uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                    if (noteText != null) {
                        val env = RemindMeJson.decodeFromString(EncryptedVaultFileEnvelope.serializer(), noteText)
                        if (env.kind == VaultFileKind.NOTE) {
                            notes += CryptoVault.unsealVaultFile<Note>(env, sk)
                        }
                    }
                }
            }
            val settingsBundle = readFileText(remindmeDir, "settings.enc.json")?.let {
                try {
                    CryptoVault.unsealVaultFile<CloudSettingsBundle>(
                        RemindMeJson.decodeFromString(EncryptedVaultFileEnvelope.serializer(), it),
                        sk,
                    )
                } catch (_: Exception) {
                    null
                }
            }
            DecryptedVaultData(
                reminders = reminders,
                notes = sanitizeNotesZeroLeak(notes),
                widgets = widgets,
                settings = settingsBundle?.settings,
                noteLabels = settingsBundle?.noteLabels,
            )
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        val keyMutex = Mutex()
    }
}