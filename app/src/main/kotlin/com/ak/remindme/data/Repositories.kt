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
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import com.ak.remindme.core.logic.markReminderFired
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.createNoteBlock
import com.ak.remindme.core.model.normalizeNote
import com.ak.remindme.core.model.normalizeReminder
import com.ak.remindme.core.model.normalizeSnoozePresets
import com.ak.remindme.core.sync.newReminderId
import com.ak.remindme.core.sync.noteKey
import com.ak.remindme.core.sync.portable
import com.ak.remindme.core.sync.reminderKey
import com.ak.remindme.core.sync.widgetKey
import kotlinx.coroutines.flow.first
import java.util.UUID

class ReminderRepository(private val context: Context) {
    private suspend fun mutate(block: MutablePreferences.(List<Reminder>) -> List<Reminder>): List<Reminder> {
        val prefs = context.remindMeDataStore.edit { p -> with(Prefs) { p.writeReminders(p.block(readReminders(p))) } }
        return Prefs.readReminders(prefs)
    }

    suspend fun getAll(): List<Reminder> = Prefs.readReminders(context.remindMeDataStore.data.first())

    suspend fun get(id: Long): Reminder? = getAll().firstOrNull { it.id == id }

    suspend fun upsert(reminder: Reminder): List<Reminder> = mutate { current ->
        val id = if (reminder.id > 0L) reminder.id else newReminderId(current.mapTo(HashSet()) { it.id })
        val existing = current.firstOrNull { it.id == id }
        val candidate = reminder.copy(id = id, uid = existing?.uid ?: reminder.uid.ifBlank { UUID.randomUUID().toString() })
        val saved = normalizeReminder(
            if (existing == candidate) candidate else candidate.copy(updatedAt = System.currentTimeMillis()),
        )
        current.filter { it.id != id } + saved
    }

    suspend fun delete(id: Long): List<Reminder> = mutate { current ->
        with(Prefs) { addTombstones(current.filter { it.id == id }.map(::reminderKey)) }
        current.filter { it.id != id }
    }

    suspend fun modify(id: Long, change: (Reminder) -> Reminder): List<Reminder> = mutate { current ->
        current.map {
            if (it.id != id) {
                it
            } else {
                val next = change(it)
                if (next == it) it else next.copy(updatedAt = System.currentTimeMillis())
            }
        }
    }

    suspend fun markFired(id: Long, triggerAt: Long): List<Reminder> = mutate { current ->
        current.map { if (it.id == id) markReminderFired(it, triggerAt) else it }
    }
}

class NoteRepository(private val context: Context) {
    private suspend fun mutate(block: MutablePreferences.(List<Note>) -> List<Note>): List<Note> {
        val prefs = context.remindMeDataStore.edit { p -> with(Prefs) { p.writeNotes(p.block(readNotes(p))) } }
        return Prefs.readNotes(prefs)
    }

    suspend fun getAll(): List<Note> = Prefs.readNotes(context.remindMeDataStore.data.first())

    suspend fun upsert(note: Note): List<Note> = mutate { current ->
        val now = System.currentTimeMillis()
        val id = note.id.ifBlank { UUID.randomUUID().toString() }
        val existing = current.firstOrNull { it.id == id }
        val candidate = normalizeNote(
            note.copy(
                id = id,
                createdAt = if (note.createdAt > 0L) note.createdAt else (existing?.createdAt ?: now),
                updatedAt = existing?.updatedAt ?: now,
            ),
        )
        if (candidate == existing) current else current.filter { it.id != id } + candidate.copy(updatedAt = now)
    }

    private suspend fun modify(id: String, change: (Note) -> Note): List<Note> = mutate { current ->
        current.map { if (it.id == id) change(it).copy(updatedAt = System.currentTimeMillis()) else it }
    }

    suspend fun create(initialType: NoteBlockType = NoteBlockType.PARAGRAPH, title: String = ""): Pair<String, List<Note>> {
        val fresh = Note(
            id = UUID.randomUUID().toString(),
            title = title,
            blocks = listOf(createNoteBlock(initialType, "")),
        )
        return fresh.id to upsert(fresh)
    }

    suspend fun togglePin(id: String): List<Note> = modify(id) { it.copy(pinned = !it.pinned, archived = false) }

    suspend fun moveToTrash(id: String): List<Note> =
        modify(id) { it.copy(trashedAt = System.currentTimeMillis(), pinned = false, archived = false) }

    suspend fun restoreFromTrash(id: String): List<Note> = modify(id) { it.copy(trashedAt = null) }

    suspend fun toggleArchive(id: String): List<Note> =
        modify(id) { it.copy(archived = !it.archived, pinned = if (!it.archived) false else it.pinned, trashedAt = null) }

    suspend fun emptyTrash(): List<Note> = mutate { current ->
        with(Prefs) { addTombstones(current.filter { it.trashedAt != null }.map(::noteKey)) }
        current.filter { it.trashedAt == null }
    }

    suspend fun duplicate(id: String): List<Note> = mutate { current ->
        val target = current.firstOrNull { it.id == id }
        if (target == null || target.locked || target.lockedEnvelope != null) {
            current
        } else {
            val now = System.currentTimeMillis()
            current + target.copy(
                id = UUID.randomUUID().toString(),
                title = if (target.title.isNotEmpty()) "${target.title} (Copy)" else "",
                pinned = false,
                blocks = target.blocks.map { it.copy(id = UUID.randomUUID().toString()) },
                createdAt = now,
                updatedAt = now,
            )
        }
    }

    suspend fun deletePermanently(id: String): List<Note> = mutate { current ->
        with(Prefs) { addTombstones(current.filter { it.id == id }.map(::noteKey)) }
        current.filter { it.id != id }
    }

    suspend fun addLabel(label: String) {
        val clean = label.trim().take(AppConstants.MAX_LABEL_LENGTH)
        if (clean.isEmpty()) return
        context.remindMeDataStore.edit { p ->
            val current = Prefs.readLabels(p)
            if (current.none { it.equals(clean, ignoreCase = true) }) with(Prefs) { p.writeLabels(current + clean) }
        }
    }
}

class WidgetRepository(private val context: Context) {
    private suspend fun mutate(block: MutablePreferences.(List<HomeWidgetConfig>) -> List<HomeWidgetConfig>): List<HomeWidgetConfig> {
        val prefs = context.remindMeDataStore.edit { p -> with(Prefs) { p.writeWidgets(p.block(readWidgets(p))) } }
        return Prefs.readWidgets(prefs)
    }

    suspend fun getAll(): List<HomeWidgetConfig> = Prefs.readWidgets(context.remindMeDataStore.data.first())

    suspend fun add(config: HomeWidgetConfig): List<HomeWidgetConfig> = mutate { current ->
        val now = System.currentTimeMillis()
        current + config.copy(
            id = "w-${config.kind.name.lowercase()}-$now-${UUID.randomUUID().toString().take(4)}",
            addedAt = now,
            updatedAt = now,
        )
    }

    suspend fun update(updated: HomeWidgetConfig): List<HomeWidgetConfig> = mutate { current ->
        current.map { if (it.id == updated.id) updated.copy(updatedAt = System.currentTimeMillis()) else it }
    }

    suspend fun remove(id: String): List<HomeWidgetConfig> = mutate { current ->
        with(Prefs) { addTombstones(current.filter { it.id == id }.map(::widgetKey)) }
        current.filter { it.id != id }
    }

    suspend fun toggleWide(id: String): List<HomeWidgetConfig> = mutate { current ->
        current.map { if (it.id == id) it.copy(wide = !it.wide, updatedAt = System.currentTimeMillis()) else it }
    }
}

class SettingsRepository(private val context: Context) {
    suspend fun hasCompletedOnboarding(): Boolean =
        context.remindMeDataStore.data.first()[Prefs.onboardingDone] == true

    suspend fun setOnboardingDone(done: Boolean = true) {
        context.remindMeDataStore.edit { it[Prefs.onboardingDone] = done }
    }

    suspend fun getSnapshot(): AppSettingsSnapshot = Prefs.readSettings(context.remindMeDataStore.data.first())

    suspend fun update(transform: (AppSettingsSnapshot) -> AppSettingsSnapshot): AppSettingsSnapshot {
        val prefs = context.remindMeDataStore.edit { p ->
            val current = Prefs.readSettings(p)
            var next = transform(current).let { it.copy(snoozePresets = normalizeSnoozePresets(it.snoozePresets)) }
            if (next.portable().copy(updatedAt = current.updatedAt) != current.portable()) {
                next = next.copy(updatedAt = System.currentTimeMillis())
            }
            with(Prefs) { p.writeSettings(next) }
        }
        return Prefs.readSettings(prefs)
    }

    suspend fun saveSnapshot(snapshot: AppSettingsSnapshot): AppSettingsSnapshot =
        update { snapshot.copy(updatedAt = it.updatedAt) }
}