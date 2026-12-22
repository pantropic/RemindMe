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

package com.ak.remindme.core.sync

import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.Note
import com.ak.remindme.core.model.RemindMeJson
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.core.model.normalizeReminder
import com.ak.remindme.core.model.sortNotes
import com.ak.remindme.core.model.sortReminders
import kotlin.random.Random

fun reminderKey(r: Reminder) = "r:${r.uid}"
fun noteKey(n: Note) = "n:${n.id}"
fun widgetKey(w: HomeWidgetConfig) = "w:${w.id}"

fun newReminderId(taken: Set<Long>): Long {
    var id: Long
    do {
        id = Random.nextInt(1, Int.MAX_VALUE).toLong()
    } while (id in taken)
    return id
}

object SyncMerge {
    fun merge(local: SyncSnapshot, remote: SyncSnapshot, lastSyncAt: Long = 0L): SyncSnapshot {
        val tombstones = HashMap(local.tombstones)
        remote.tombstones.forEach { (k, t) -> tombstones[k] = maxOf(t, tombstones[k] ?: 0L) }
        fun alive(key: String, updatedAt: Long) = (tombstones[key] ?: -1L) < updatedAt

        return SyncSnapshot(
            reminders = mergeReminders(local.reminders, remote.reminders) { alive(reminderKey(it), it.updatedAt) },
            notes = sortNotes(mergeNotes(local.notes, remote.notes, lastSyncAt).filter { alive(noteKey(it), it.updatedAt) }),
            noteLabels = (local.noteLabels + remote.noteLabels).distinct(),
            widgets = mergeBy(local.widgets, remote.widgets, { it.id }) { a, b ->
                if (b.updatedAt > a.updatedAt) b else a
            }.filter { alive(widgetKey(it), it.updatedAt) },
            tombstones = tombstones,
            settings = when {
                remote.settings == null -> local.settings
                local.settings == null -> remote.settings
                remote.settings.updatedAt > local.settings.updatedAt ->
                    remote.settings.copy(cloudSyncConfig = local.settings.cloudSyncConfig)
                else -> local.settings
            },
        )
    }

    private fun <T> mergeBy(local: List<T>, remote: List<T>, key: (T) -> String, pick: (T, T) -> T): List<T> {
        val out = LinkedHashMap<String, T>()
        local.forEach { out[key(it)] = it }
        remote.forEach { r ->
            val k = key(r)
            val l = out[k]
            out[k] = if (l == null) r else pick(l, r)
        }
        return out.values.toList()
    }

    private fun mergeReminders(local: List<Reminder>, remote: List<Reminder>, alive: (Reminder) -> Boolean): List<Reminder> {
        val merged = mergeBy(local.map(::normalizeReminder), remote.map(::normalizeReminder), { it.uid }) { a, b ->
            val winner = when {
                b.updatedAt > a.updatedAt -> b
                b.updatedAt < a.updatedAt -> a
                else -> if (content(b) > content(a)) b else a
            }
            winner.copy(id = a.id, lastFiredAt = maxOf(a.lastFiredAt, b.lastFiredAt))
        }
        val taken = HashSet<Long>()
        return sortReminders(
            merged.filter(alive).map { r ->
                val unique = if (r.id in taken) r.copy(id = newReminderId(taken)) else r
                taken += unique.id
                unique
            },
        )
    }

    private fun content(r: Reminder) =
        RemindMeJson.encodeToString(Reminder.serializer(), r.copy(id = 0L, lastFiredAt = 0L))

    private fun pristineSeed(n: Note) = n.id.startsWith("seed-") && n.updatedAt == n.createdAt

    private fun mergeNotes(local: List<Note>, remote: List<Note>, lastSyncAt: Long): List<Note> {
        val conflicts = mutableListOf<Note>()
        val merged = mergeBy(local, remote, { it.id }) { a, b ->
            val winner = when {
                pristineSeed(a) != pristineSeed(b) -> if (pristineSeed(a)) b else a
                b.updatedAt > a.updatedAt -> b
                b.updatedAt < a.updatedAt -> a
                else -> {
                    val s = Note.serializer()
                    if (RemindMeJson.encodeToString(s, b) > RemindMeJson.encodeToString(s, a)) b else a
                }
            }
            val loser = if (winner === a) b else a
            val bothEdited = lastSyncAt > 0L && a.updatedAt > lastSyncAt && b.updatedAt > lastSyncAt
            val plain = !loser.locked && loser.lockedEnvelope == null
            if (bothEdited && plain && (loser.title != winner.title || loser.blocks != winner.blocks)) {
                conflicts += loser.copy(
                    id = "${loser.id}-conflict-${loser.updatedAt}",
                    title = "${loser.title} (conflict copy)".trim(),
                    pinned = false,
                )
            }
            winner
        }
        return mergeBy(merged, conflicts, { it.id }) { a, _ -> a }
    }

    fun asRestore(current: SyncSnapshot, restored: SyncSnapshot, now: Long = System.currentTimeMillis()): SyncSnapshot {
        val reminders = restored.reminders.map { normalizeReminder(it).copy(updatedAt = now, lastFiredAt = now) }
        val notes = restored.notes.map { it.copy(updatedAt = now) }
        val widgets = restored.widgets.map { it.copy(updatedAt = now) }
        val kept = (reminders.map(::reminderKey) + notes.map(::noteKey) + widgets.map(::widgetKey)).toSet()
        val removed = (
            current.reminders.map(::reminderKey) + current.notes.map(::noteKey) + current.widgets.map(::widgetKey)
            ).filter { it !in kept }
        return SyncSnapshot(
            reminders = sortReminders(reminders),
            notes = sortNotes(notes),
            noteLabels = restored.noteLabels.ifEmpty { current.noteLabels },
            widgets = widgets,
            tombstones = current.tombstones.filterKeys { it !in kept } + removed.associateWith { now },
            settings = restored.settings?.copy(cloudSyncConfig = current.settings?.cloudSyncConfig, updatedAt = now)
                ?: current.settings,
        )
    }
}