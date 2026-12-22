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
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ak.remindme.core.crypto.CryptoVault
import com.ak.remindme.core.crypto.RecoveryKeyFiles
import com.ak.remindme.core.sync.SYNC_FILE_NAME
import com.ak.remindme.core.sync.SYNC_KEY_FILE_NAME
import com.ak.remindme.core.sync.SyncCrypto
import com.ak.remindme.core.sync.WrongSyncKeyException
import com.ak.remindme.alarm.AppEffects
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.sync.CloudProviderId
import com.ak.remindme.core.sync.CloudSyncConfig
import com.ak.remindme.core.sync.CloudSyncTransport
import com.ak.remindme.core.sync.SyncMerge
import com.ak.remindme.core.sync.SyncResult
import com.ak.remindme.core.sync.SyncSnapshot
import com.ak.remindme.core.sync.runSyncCycle
import com.ak.remindme.sync.CloudSyncClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class SyncTarget { FOLDER, CLOUD }

class SyncPasswordRequiredException(val target: SyncTarget) :
    IllegalStateException("Enter your sync password to join this sync.")

object SyncEngine {
    private val mutex = Mutex()
    private val keyBlob = stringPreferencesKey("com_ak_remindme_sync_key_blob")

    private suspend fun storedBlob(context: Context): String? = context.remindMeDataStore.data.first()[keyBlob]

    private suspend fun storeBlob(context: Context, blob: String) {
        context.remindMeDataStore.edit { it[keyBlob] = blob }
    }

    suspend fun hasPassword(context: Context): Boolean {
        val blob = storedBlob(context) ?: return false
        return RecoveryKeyFiles.fingerprintOf(blob) == VaultStorage(context).getOrCreateKeypair().fingerprint
    }

    private suspend fun transports(context: Context, vault: VaultStorage): List<Pair<SyncTarget, CloudSyncTransport>> {
        val config = SettingsRepository(context).getSnapshot().cloudSyncConfig
        return listOfNotNull(
            vault.folderTransport()?.let { SyncTarget.FOLDER to it },
            config?.takeIf { it.enabled }?.let {
                runCatching { SyncTarget.CLOUD to CloudSyncClient.buildTransport(context, it, vault) }.getOrNull()
            },
        )
    }

    suspend fun setPassword(context: Context, password: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val vault = VaultStorage(context)
            val keypair = vault.getOrCreateKeypair()
            val targets = transports(context, vault).map { (kind, transport) ->
                val existing = transport.read(SYNC_KEY_FILE_NAME)
                transport.readAll(SYNC_FILE_NAME).forEach { doc ->
                    try {
                        SyncCrypto.open(doc.content, keypair)
                    } catch (_: WrongSyncKeyException) {
                        throw SyncPasswordRequiredException(kind)
                    }
                }
                transport to existing?.version
            }
            val blob = RecoveryKeyFiles.seal(
                keypair,
                password.toCharArray(),
                CryptoVault.DEFAULT_SCRYPT_PARAMS.copy(n = 65536),
            )
            storeBlob(context, blob)
            targets.forEach { (transport, version) ->
                check(transport.write(SYNC_KEY_FILE_NAME, blob, version)) { "Another device changed the sync password. Try again." }
            }
        }
    }

    suspend fun join(context: Context, target: SyncTarget, password: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val vault = VaultStorage(context)
            val transport = transports(context, vault).firstOrNull { it.first == target }?.second
                ?: error("That sync location is no longer connected.")
            val blob = transport.read(SYNC_KEY_FILE_NAME)?.content
                ?: error("No sync password has been set up there yet. Set one on your other device first.")
            vault.importRecoveryKey(blob, password.toCharArray())
            storeBlob(context, blob)
        }
    }

    suspend fun syncFolder(context: Context): SyncResult? = mutex.withLock {
        val vault = VaultStorage(context)
        val transport = vault.folderTransport() ?: return@withLock null
        run(context, vault, transport, SyncTarget.FOLDER, "folder:${vault.folderUri()}", migrateLegacyFolder = true)
    }

    suspend fun syncCloud(context: Context): SyncResult = mutex.withLock {
        val settingsRepo = SettingsRepository(context)
        val config = settingsRepo.getSnapshot().cloudSyncConfig ?: CloudSyncConfig()
        check(config.enabled) { "Enable Cloud Sync first." }
        val vault = VaultStorage(context)
        val usesFolder = config.provider == CloudProviderId.LOCAL_FOLDER ||
            (config.remoteUrl.isBlank() && config.provider in setOf(CloudProviderId.PROTON_DRIVE, CloudProviderId.MEGA))
        val transport = CloudSyncClient.buildTransport(context, config, vault)
        val target = "cloud:${config.provider.wireId}:${config.remoteUrl}:${config.username}:${config.remotePath}"
        val result = run(context, vault, transport, SyncTarget.CLOUD, target, migrateLegacyFolder = usesFolder)
        settingsRepo.update {
            it.copy(
                cloudSyncConfig = (it.cloudSyncConfig ?: config).copy(
                    lastSyncedAt = System.currentTimeMillis(),
                    lastSyncMessage = if (result.uploaded) "Synced" else "Already up to date",
                ),
            )
        }
        result
    }

    private suspend fun run(
        context: Context,
        vault: VaultStorage,
        transport: CloudSyncTransport,
        kind: SyncTarget,
        target: String,
        migrateLegacyFolder: Boolean,
    ): SyncResult = withContext(Dispatchers.IO) {
        val store = AppStore(context)
        val generationKey = longPreferencesKey("sync_generation_${target.hashCode()}")
        val timeKey = longPreferencesKey("sync_time_${target.hashCode()}")
        val prefs = context.remindMeDataStore.data.first()
        val keypair = vault.getOrCreateKeypair()
        val keyDoc = transport.read(SYNC_KEY_FILE_NAME)
        val remoteKey = keyDoc?.content?.let(RecoveryKeyFiles::fingerprintOf)
        val foreignKey = remoteKey != null && remoteKey != keypair.fingerprint
        if (foreignKey && prefs[timeKey] == null) throw SyncPasswordRequiredException(kind)
        var local = store.snapshot()
        val startedAt = System.currentTimeMillis()

        if (migrateLegacyFolder && prefs[timeKey] == null) {
            vault.readLegacyFolderVault()?.let { legacy ->
                local = SyncMerge.merge(
                    local,
                    SyncSnapshot(
                        reminders = legacy.reminders,
                        notes = legacy.notes,
                        noteLabels = legacy.noteLabels.orEmpty(),
                        widgets = legacy.widgets,
                        settings = legacy.settings ?: AppSettingsSnapshot(),
                    ),
                )
            }
        }

        val result = try {
            runSyncCycle(transport, keypair, local, prefs[generationKey] ?: 0L, prefs[timeKey] ?: 0L)
        } catch (e: WrongSyncKeyException) {
            if (foreignKey) throw SyncPasswordRequiredException(kind) else throw e
        }

        val before = store.snapshot()
        store.update { current -> SyncMerge.merge(current, result.merged) }
        context.remindMeDataStore.edit {
            it[generationKey] = result.generation
            it[timeKey] = startedAt
        }
        if (store.snapshot() != before) AppEffects.onDataChanged(context)

        val mine = prefs[keyBlob]
        val mineFits = mine != null && RecoveryKeyFiles.fingerprintOf(mine) == keypair.fingerprint
        val remoteFits = keyDoc != null && remoteKey == keypair.fingerprint
        if (remoteFits && (!mineFits || RecoveryKeyFiles.passwordSetAt(keyDoc!!.content) >= RecoveryKeyFiles.passwordSetAt(mine!!))) {
            storeBlob(context, keyDoc!!.content)
        } else if (mineFits) {
            transport.write(SYNC_KEY_FILE_NAME, mine!!, keyDoc?.version)
        }
        result
    }
}