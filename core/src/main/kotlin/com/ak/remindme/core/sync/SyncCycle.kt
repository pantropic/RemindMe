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

import com.ak.remindme.core.crypto.RecoveryKeyFiles
import com.ak.remindme.core.crypto.PqcKeypair

data class RemoteDoc(val content: String, val version: String?)

interface CloudSyncTransport {
    suspend fun read(name: String): RemoteDoc?

    suspend fun write(name: String, content: String, expectedVersion: String?): Boolean

    suspend fun readAll(name: String): List<RemoteDoc> = listOfNotNull(read(name))

    val writesOwnCopy: Boolean get() = false
}

data class SyncResult(
    val merged: SyncSnapshot,
    val generation: Long,
    val uploaded: Boolean,
    val warning: String?,
    val lockedKey: String = "",
)

fun newestLockedKey(candidates: List<String>, fingerprint: String): String =
    candidates.filter { RecoveryKeyFiles.fingerprintOf(it) == fingerprint }
        .maxByOrNull { RecoveryKeyFiles.passwordSetAt(it) }
        .orEmpty()

private fun comparable(s: SyncSnapshot) = s.copy(
    reminders = s.reminders.map { it.copy(id = 0L) }.sortedBy { it.uid },
    notes = s.notes.sortedBy { it.id },
    widgets = s.widgets.sortedBy { it.id },
    noteLabels = s.noteLabels.sorted(),
    settings = s.settings?.portable(),
)

suspend fun runSyncCycle(
    transport: CloudSyncTransport,
    keypair: PqcKeypair,
    local: SyncSnapshot,
    lastGeneration: Long,
    lastSyncAt: Long,
    now: Long = System.currentTimeMillis(),
    lockedKey: String = "",
): SyncResult {
    var current = local
    var written: SyncResult? = null

    repeat(5) {
        val docs = transport.readAll(SYNC_FILE_NAME)
        val opened = docs.map { SyncCrypto.open(it.content, keypair) }
        val remote = opened.map { it.first }.reduceOrNull { a, b -> SyncMerge.merge(a, b) }
        val remoteGeneration = opened.maxOfOrNull { it.second.generation } ?: 0L
        val remoteKey = newestLockedKey(opened.map { it.second.lockedKey }, keypair.fingerprint)
        val key = newestLockedKey(listOf(lockedKey, remoteKey), keypair.fingerprint)
        if (lastSyncAt == 0L && written == null && remote?.settings != null) {
            current = current.copy(settings = current.settings?.copy(updatedAt = -1L))
        }
        val merged = SyncMerge.merge(current, remote ?: SyncSnapshot(settings = current.settings), lastSyncAt)
        val warning = if (written == null && remoteGeneration < lastGeneration) {
            "The synced copy is older than the one this device saw last (restored or rolled back). " +
                "Newer local data was kept and uploaded again."
        } else {
            written?.warning
        }
        val rolledBack = written == null && warning != null
        val unchanged = remote != null && !rolledBack && key == remoteKey &&
            comparable(merged) == comparable(SyncMerge.merge(remote, remote))
        if (unchanged) return SyncResult(merged, remoteGeneration, uploaded = written != null, warning = warning, lockedKey = key)

        val generation = maxOf(remoteGeneration, lastGeneration) + 1L
        val sealed = SyncCrypto.seal(merged, keypair, generation, now, key)
        if (transport.write(SYNC_FILE_NAME, sealed, docs.singleOrNull()?.version)) {
            val result = SyncResult(merged, generation, uploaded = true, warning = warning, lockedKey = key)
            if (!transport.writesOwnCopy) return result
            written = result
            current = merged
        }
    }
    return written ?: throw IllegalStateException("Another device kept writing at the same time. Try syncing again.")
}