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

import com.ak.remindme.core.sync.AppFile
import com.ak.remindme.core.sync.portable
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.sync.SyncEnvelope
import com.ak.remindme.core.sync.newestLockedKey
import com.ak.remindme.sync.SyncWorker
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

enum class SyncTarget { CLOUD }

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
            config?.takeIf { it.enabled }?.let {
                runCatching { SyncTarget.CLOUD to CloudSyncClient.buildTransport(context, it, vault) }.getOrNull()
            },
        )
    }

    suspend fun setPassword(context: Context, password: String) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val keypair = VaultStorage(context).getOrCreateKeypair()
                storeBlob(
                    context,
                    RecoveryKeyFiles.seal(
                        keypair,
                        password.toCharArray(),
                        CryptoVault.DEFAULT_SCRYPT_PARAMS.copy(n = 65536),
                        minLength = AppConstants.NOTE_PASSWORD_MIN_LENGTH,
                    ),
                )
            }
        }
        SyncWorker.requestSoon(context)
    }

    suspend fun checkPassword(context: Context, password: String): Boolean = withContext(Dispatchers.Default) {
        val blob = storedBlob(context) ?: return@withContext false
        runCatching { RecoveryKeyFiles.open(blob, password.toCharArray()) }.isSuccess
    }

    private suspend fun remoteKey(transport: CloudSyncTransport): String? {
        val embedded = transport.readAll(SYNC_FILE_NAME).mapNotNull { doc ->
            runCatching { RemindMeJson.decodeFromString(SyncEnvelope.serializer(), doc.content).lockedKey }
                .getOrNull()?.takeIf { it.isNotEmpty() }
        }
        return embedded.maxByOrNull { RecoveryKeyFiles.passwordSetAt(it) }
            ?: transport.read(SYNC_KEY_FILE_NAME)?.content
    }

    suspend fun join(context: Context, target: SyncTarget, password: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val vault = VaultStorage(context)
            val transport = transports(context, vault).firstOrNull { it.first == target }?.second
                ?: error("That sync location is no longer connected.")
            val blob = remoteKey(transport)
                ?: error("No password has been set up there yet. Set one on your other device first.")
            vault.importRecoveryKey(blob, password.toCharArray())
            storeBlob(context, blob)
        }
    }
    suspend fun syncFolder(context: Context): SyncResult? = mutex.withLock { syncHomeFile(context) }

    private suspend fun syncHomeFile(context: Context): SyncResult? = withContext(Dispatchers.IO) {
        if (!HomeFolder.hasAccess(context)) return@withContext null
        val store = AppStore(context)
        val timeKey = longPreferencesKey("home_file_time")
        val lastSyncAt = context.remindMeDataStore.data.first()[timeKey] ?: 0L
        val startedAt = System.currentTimeMillis()
        val remote = HomeFolder.file().takeIf { it.exists() }?.let { AppFile.open(it.readBytes()) }
        var local = store.snapshot()
        if (lastSyncAt == 0L && remote?.settings != null) {
            local = local.copy(settings = local.settings?.copy(updatedAt = -1L))
        }
        val merged = if (remote == null) local else SyncMerge.merge(local, remote, lastSyncAt)
        val before = store.snapshot()
        store.update { current -> SyncMerge.merge(current, merged) }
        val after = store.snapshot()
        val changed = remote != after.copy(settings = after.settings?.portable())
        if (changed) HomeFolder.write(AppFile.seal(after))
        context.remindMeDataStore.edit { it[timeKey] = startedAt }
        if (after != before) AppEffects.onDataChanged(context)
        SyncResult(after, 0L, changed, null)
    }
    suspend fun syncCloud(context: Context): SyncResult = mutex.withLock {
        val settingsRepo = SettingsRepository(context)
        val config = settingsRepo.getSnapshot().cloudSyncConfig ?: CloudSyncConfig()
        check(config.enabled) { "Enable Cloud Sync first." }
        val vault = VaultStorage(context)
        val usesFolder = config.provider == CloudProviderId.LOCAL_FOLDER ||
            (config.remoteUrl.isBlank() && config.provider in setOf(CloudProviderId.PROTON_DRIVE, CloudProviderId.MEGA))
        if (usesFolder) {
            val saved = syncHomeFile(context) ?: error("Allow file access so RemindMe can use its folder.")
            return@withLock saved
        }
        val transport = CloudSyncClient.buildTransport(context, config, vault)
        val target = "cloud:${config.provider.wireId}:${config.remoteUrl}:${config.username}:${config.remotePath}"
        val result = run(context, vault, transport, SyncTarget.CLOUD, target)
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
    ): SyncResult = withContext(Dispatchers.IO) {
        val store = AppStore(context)
        val generationKey = longPreferencesKey("sync_generation_${target.hashCode()}")
        val timeKey = longPreferencesKey("sync_time_${target.hashCode()}")
        val prefs = context.remindMeDataStore.data.first()
        val keypair = vault.getOrCreateKeypair()
        val shared = remoteKey(transport)
        val sharedFingerprint = shared?.let(RecoveryKeyFiles::fingerprintOf)
        val foreignKey = sharedFingerprint != null && sharedFingerprint != keypair.fingerprint
        if (foreignKey && prefs[timeKey] == null) throw SyncPasswordRequiredException(kind)
        var local = store.snapshot()
        val startedAt = System.currentTimeMillis()

        val result = try {
            runSyncCycle(
                transport,
                keypair,
                local,
                prefs[generationKey] ?: 0L,
                prefs[timeKey] ?: 0L,
                lockedKey = newestLockedKey(listOfNotNull(prefs[keyBlob], shared), keypair.fingerprint),
            )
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

        if (result.lockedKey.isNotEmpty()) storeBlob(context, result.lockedKey)
        result
    }
}
