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

import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.AppConstants
import kotlinx.serialization.Serializable
import java.net.URI

@Serializable
data class CloudSettingsBundle(
    val settings: AppSettingsSnapshot,
    val noteLabels: List<String>,
)

object CloudSyncCore {
    fun validateRemoteSyncUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Enter a valid server URL.")
        }
        val invalid = "Server URL is invalid. Include https:// (or http://127.0.0.1 for local bridges)."
        val parsed = try {
            URI(trimmed)
        } catch (_: Exception) {
            throw IllegalArgumentException(invalid)
        }
        val scheme = parsed.scheme?.lowercase() ?: throw IllegalArgumentException(invalid)
        val host = parsed.host?.lowercase() ?: throw IllegalArgumentException(invalid)
        val isLoopback = host == "localhost" || host == "127.0.0.1"
        if (scheme != "https" && !(scheme == "http" && isLoopback)) {
            throw IllegalArgumentException("Remote cloud URLs must use HTTPS (HTTP is allowed only for local loopback bridges).")
        }
        return trimmed
    }

    fun sanitizeRemotePath(rawPath: String): String {
        val parts = rawPath.split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
        return if (parts.isNotEmpty()) parts.joinToString("/") else AppConstants.VAULT_FOLDER_NAME
    }
}