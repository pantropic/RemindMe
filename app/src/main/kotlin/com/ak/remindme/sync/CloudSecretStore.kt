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

package com.ak.remindme.sync

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.sync.CloudSyncConfig
import com.ak.remindme.data.KeystoreCrypto
import com.ak.remindme.data.remindMeDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.net.URI

object CloudSecretStore {
    private val keyLegacy = stringPreferencesKey("com_ak_remindme_cloud_secret_ks")
    private val keySecrets = stringPreferencesKey("com_ak_remindme_cloud_secrets_v2")
    private val mapSer = MapSerializer(String.serializer(), String.serializer())

    fun binding(config: CloudSyncConfig): String {
        val origin = runCatching {
            URI(config.remoteUrl.trim()).let { "${it.scheme}://${it.host}:${it.port}".lowercase() }
        }.getOrDefault("")
        return "${config.provider.wireId}|$origin"
    }

    private fun decode(encrypted: String?): Map<String, String> =
        encrypted?.let(KeystoreCrypto::decrypt)
            ?.let { runCatching { RemindMeJson.decodeFromString(mapSer, it) }.getOrNull() }
            ?: emptyMap()

    suspend fun load(context: Context, key: String): String {
        val prefs = context.remindMeDataStore.data.first()
        return decode(prefs[keySecrets])[key].orEmpty()
    }

    suspend fun save(context: Context, key: String, secret: String) {
        context.remindMeDataStore.edit { prefs ->
            val map = decode(prefs[keySecrets]).toMutableMap()
            if (secret.isEmpty()) map.remove(key) else map[key] = secret
            if (map.isEmpty()) prefs.remove(keySecrets) else prefs[keySecrets] = KeystoreCrypto.encrypt(RemindMeJson.encodeToString(mapSer, map))
        }
    }

    suspend fun migrateLegacy(context: Context, config: CloudSyncConfig) {
        val legacy = context.remindMeDataStore.data.first()[keyLegacy] ?: return
        KeystoreCrypto.decrypt(legacy)?.let { save(context, binding(config), it) }
        context.remindMeDataStore.edit { it.remove(keyLegacy) }
    }
}