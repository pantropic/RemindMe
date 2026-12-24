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

package com.ak.remindme.core.model

import com.ak.remindme.core.sync.CloudSyncConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val RemindMeJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
    explicitNulls = false
}

val RemindMePrettyJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
    explicitNulls = false
    prettyPrint = true
}

@Serializable
data class AppSettingsSnapshot(
    val alarmSound: AlarmSoundId = AlarmSoundId.DEFAULT,
    val vibrateEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val darkSurface: DarkSurface = DarkSurface.GREY,
    val colorSeed: ColorSeed = ColorSeed.IRIS,
    val snoozePresets: List<Int> = AppConstants.DEFAULT_SNOOZE_PRESETS_MIN,
    val defaultStartTab: DefaultStartTab = DefaultStartTab.REMINDERS,
    val noteColorMode: NoteColorMode = NoteColorMode.UNIFIED,
    @SerialName("notesLayout")
    val noteViewMode: NoteViewMode = NoteViewMode.LIST,
    val addButtonSide: AddButtonSide = AddButtonSide.RIGHT,
    val lockedNoteAccent: LockedNoteAccent = LockedNoteAccent.ROSE,
    val cloudSyncConfig: CloudSyncConfig? = null,
    val updatedAt: Long = 0L,
)
