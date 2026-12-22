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
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ak.remindme.core.backup.sanitizeNotesZeroLeak
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.DEFAULT_NOTE_LABELS
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.defaultWidgets
import com.ak.remindme.core.model.normalizeLabels
import com.ak.remindme.core.model.normalizeNote
import com.ak.remindme.core.model.normalizeReminder
import com.ak.remindme.core.model.normalizeSnoozePresets
import com.ak.remindme.core.model.sortNotes
import com.ak.remindme.core.model.sortReminders
import com.ak.remindme.core.model.starterNotes
import com.ak.remindme.core.sync.SyncSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.jsonArray

val Context.remindMeDataStore: DataStore<Preferences> by preferencesDataStore(name = "remindme_prefs")

internal object Prefs {
    val reminders = stringPreferencesKey("com_ak_remindme_reminders")
    val notes = stringPreferencesKey("com_ak_remindme_notes")
    val labels = stringPreferencesKey("com_ak_remindme_note_labels")
    val notesSeeded = booleanPreferencesKey("com_ak_remindme_notes_seeded_v2")
    val widgets = stringPreferencesKey("com_ak_remindme_home_widgets")
    val settings = stringPreferencesKey("com_ak_remindme_settings_v2")
    val onboardingDone = booleanPreferencesKey("com_ak_remindme_onboarding_done")
    val tombstones = stringPreferencesKey("com_ak_remindme_tombstones")

    private val tombstoneSer = MapSerializer(String.serializer(), Long.serializer())

    private fun <T> decodeList(raw: String, item: KSerializer<T>): List<T>? =
        runCatching { RemindMeJson.decodeFromString(ListSerializer(item), raw) }.getOrNull()

    private fun <T> salvage(raw: String, item: KSerializer<T>): List<T> =
        decodeList(raw, item) ?: runCatching {
            RemindMeJson.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
                runCatching { RemindMeJson.decodeFromJsonElement(item, element) }.getOrNull()
            }
        }.getOrDefault(emptyList())

    fun readReminders(p: Preferences): List<Reminder> =
        LocalCipher.read(p, reminders)?.let { sortReminders(salvage(it, Reminder.serializer()).map(::normalizeReminder)) } ?: emptyList()

    fun readNotes(p: Preferences): List<Note> =
        LocalCipher.read(p, notes)?.let { sortNotes(sanitizeNotesZeroLeak(salvage(it, Note.serializer()).map(::normalizeNote))) } ?: emptyList()

    fun readLabels(p: Preferences): List<String> =
        LocalCipher.read(p, labels)?.let { decodeList(it, String.serializer()) }?.let(::normalizeLabels) ?: DEFAULT_NOTE_LABELS

    fun readWidgets(p: Preferences): List<HomeWidgetConfig> =
        LocalCipher.read(p, widgets)?.let { salvage(it, HomeWidgetConfig.serializer()) } ?: defaultWidgets()

    fun readSettings(p: Preferences): AppSettingsSnapshot {
        val decoded = LocalCipher.read(p, settings)?.let {
            runCatching { RemindMeJson.decodeFromString(AppSettingsSnapshot.serializer(), it) }.getOrNull()
        } ?: AppSettingsSnapshot()
        return decoded.copy(snoozePresets = normalizeSnoozePresets(decoded.snoozePresets))
    }

    fun readTombstones(p: Preferences): Map<String, Long> =
        LocalCipher.read(p, tombstones)?.let { runCatching { RemindMeJson.decodeFromString(tombstoneSer, it) }.getOrNull() } ?: emptyMap()

    private fun <T> MutablePreferences.preserveUnreadable(key: Preferences.Key<String>, item: KSerializer<T>) {
        val stored = this[key] ?: return
        if (decodeList(LocalCipher.open(this, stored), item) == null) {
            LocalCipher.write(this, stringPreferencesKey(key.name + "_recovery"), LocalCipher.open(this, stored))
        }
    }

    fun MutablePreferences.writeReminders(items: List<Reminder>) {
        preserveUnreadable(reminders, Reminder.serializer())
        LocalCipher.write(this, reminders, RemindMeJson.encodeToString(ListSerializer(Reminder.serializer()), sortReminders(items.map(::normalizeReminder))))
    }

    fun MutablePreferences.writeNotes(items: List<Note>) {
        preserveUnreadable(notes, Note.serializer())
        LocalCipher.write(this, notes, RemindMeJson.encodeToString(
            ListSerializer(Note.serializer()),
            sortNotes(sanitizeNotesZeroLeak(items.map(::normalizeNote))),
        ))
        this[notesSeeded] = true
    }

    fun MutablePreferences.writeLabels(items: List<String>) {
        LocalCipher.write(this, labels, RemindMeJson.encodeToString(ListSerializer(String.serializer()), normalizeLabels(items)))
    }

    fun MutablePreferences.writeWidgets(items: List<HomeWidgetConfig>) {
        preserveUnreadable(widgets, HomeWidgetConfig.serializer())
        LocalCipher.write(this, widgets, RemindMeJson.encodeToString(ListSerializer(HomeWidgetConfig.serializer()), items))
    }

    fun MutablePreferences.writeSettings(value: AppSettingsSnapshot) {
        LocalCipher.write(this, settings, RemindMeJson.encodeToString(AppSettingsSnapshot.serializer(), value))
    }

    fun MutablePreferences.writeTombstones(value: Map<String, Long>) {
        LocalCipher.write(this, tombstones, RemindMeJson.encodeToString(tombstoneSer, value))
    }

    fun MutablePreferences.addTombstones(keys: Collection<String>, now: Long = System.currentTimeMillis()) {
        if (keys.isNotEmpty()) writeTombstones(readTombstones(this) + keys.associateWith { now })
    }
}

data class AppData(
    val reminders: List<Reminder>,
    val notes: List<Note>,
    val noteLabels: List<String>,
    val widgets: List<HomeWidgetConfig>,
    val settings: AppSettingsSnapshot,
)

class AppStore(private val context: Context) {
    val data: Flow<AppData> = context.remindMeDataStore.data
        .map {
            AppData(
                Prefs.readReminders(it),
                Prefs.readNotes(it),
                Prefs.readLabels(it),
                Prefs.readWidgets(it),
                Prefs.readSettings(it),
            )
        }
        .distinctUntilChanged()

    private fun read(p: Preferences) = SyncSnapshot(
        reminders = Prefs.readReminders(p),
        notes = Prefs.readNotes(p),
        noteLabels = Prefs.readLabels(p),
        widgets = Prefs.readWidgets(p),
        tombstones = Prefs.readTombstones(p),
        settings = Prefs.readSettings(p),
    )

    suspend fun snapshot(): SyncSnapshot = read(context.remindMeDataStore.data.first())

    suspend fun update(transform: (SyncSnapshot) -> SyncSnapshot) {
        context.remindMeDataStore.edit { p ->
            val next = transform(read(p))
            with(Prefs) {
                p.writeReminders(next.reminders)
                p.writeNotes(next.notes)
                p.writeLabels(next.noteLabels)
                p.writeWidgets(next.widgets)
                p.writeTombstones(next.tombstones)
                next.settings?.let { p.writeSettings(it) }
            }
        }
    }

    suspend fun encryptExisting() {
        context.remindMeDataStore.edit { p ->
            p.asMap().forEach { (key, value) ->
                val sensitive = key.name in SENSITIVE || key.name.startsWith("widget_")
                if (sensitive && value is String && !LocalCipher.isSealed(value)) {
                    LocalCipher.write(p, stringPreferencesKey(key.name), value)
                }
            }
        }
    }

    private companion object {
        val SENSITIVE = setOf(
            Prefs.reminders.name, Prefs.notes.name, Prefs.labels.name,
            Prefs.widgets.name, Prefs.settings.name, Prefs.tombstones.name,
        )
    }

    suspend fun seedNotesIfNeeded() {
        context.remindMeDataStore.edit { p ->
            if (p[Prefs.notes] == null && p[Prefs.notesSeeded] != true) with(Prefs) { p.writeNotes(starterNotes()) }
        }
    }
}