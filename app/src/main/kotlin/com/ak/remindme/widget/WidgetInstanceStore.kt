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

package com.ak.remindme.widget

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.WidgetKind
import com.ak.remindme.data.LocalCipher
import com.ak.remindme.data.remindMeDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

object WidgetInstanceStore {
    private fun keyForWidget(appWidgetId: Int) = stringPreferencesKey("widget_instance_cfg_$appWidgetId")
    private fun keyForPendingPin(kind: WidgetKind) = stringPreferencesKey("widget_pending_pin_${kind.name.lowercase()}")

    suspend fun saveConfig(context: Context, appWidgetId: Int, config: HomeWidgetConfig) {
        context.remindMeDataStore.edit { prefs ->
            LocalCipher.write(prefs, keyForWidget(appWidgetId), RemindMeJson.encodeToString(HomeWidgetConfig.serializer(), config))
        }
    }

    suspend fun savedConfig(context: Context, appWidgetId: Int): HomeWidgetConfig? {
        val raw = context.remindMeDataStore.data.map { LocalCipher.read(it, keyForWidget(appWidgetId)) }.first() ?: return null
        return runCatching { RemindMeJson.decodeFromString(HomeWidgetConfig.serializer(), raw) }.getOrNull()
    }

    fun resolve(saved: HomeWidgetConfig?, inApp: List<HomeWidgetConfig>, appWidgetId: Int, kind: WidgetKind): HomeWidgetConfig =
        if (saved != null) {
            inApp.firstOrNull { it.id == saved.id } ?: saved
        } else {
            inApp.firstOrNull { it.kind == kind } ?: HomeWidgetConfig(id = "glance-$appWidgetId", kind = kind)
        }

    suspend fun delete(context: Context, appWidgetIds: IntArray) {
        context.remindMeDataStore.edit { prefs -> appWidgetIds.forEach { prefs.remove(keyForWidget(it)) } }
    }

    suspend fun savePendingPinConfig(context: Context, config: HomeWidgetConfig) {
        context.remindMeDataStore.edit { prefs ->
            LocalCipher.write(prefs, keyForPendingPin(config.kind), RemindMeJson.encodeToString(HomeWidgetConfig.serializer(), config))
        }
    }

    suspend fun consumePendingPinConfig(context: Context, kind: WidgetKind): HomeWidgetConfig? {
        val key = keyForPendingPin(kind)
        val raw = context.remindMeDataStore.data.map { LocalCipher.read(it, key) }.first() ?: return null
        context.remindMeDataStore.edit { it.remove(key) }
        return runCatching { RemindMeJson.decodeFromString(HomeWidgetConfig.serializer(), raw) }.getOrNull()
    }
}
