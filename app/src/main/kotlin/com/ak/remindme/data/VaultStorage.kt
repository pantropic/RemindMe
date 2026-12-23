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

    private companion object {
        const val LOCAL_FOLDER_NAME = "RemindMe"
        val keyMutex = Mutex()
    }
}