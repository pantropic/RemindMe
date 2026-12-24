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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

object AppConstants {
    const val APP_ID = "com.ak.remindme"
    const val APP_AUTHOR = "pantropic"
    const val APP_VERSION = "v2.4"
    const val APP_VERSION_NAME = "2.4.1"
    const val APP_VERSION_CODE = 25

    const val ABOUT_URL_LICENSE = "https://www.gnu.org/licenses/agpl-3.0.html"
    const val ABOUT_URL_SOURCE = "https://github.com/pantropic/RemindMe"
    const val ABOUT_URL_UPSTREAM = "https://github.com/VishnuSanal/RemindMe"

    const val MS_MINUTE = 60_000L
    const val MS_HOUR = 60L * MS_MINUTE
    const val MS_DAY = 24L * MS_HOUR

    const val HEADS_UP_WINDOW_MS = 30L * MS_MINUTE
    val DEFAULT_SNOOZE_PRESETS_MIN = listOf(15, 30, 60, 180)
    const val MAX_SNOOZE_PRESETS = 4
    const val MIN_SNOOZE_MINUTES = 1
    const val MAX_SNOOZE_MINUTES = 1440

    const val NOTE_PASSWORD_MIN_LENGTH = 6
    const val NOTE_PASSWORD_MAX_LENGTH = 20
    const val RECOVERY_PASSWORD_MIN_LENGTH = 12
    const val MISSED_ALARM_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L
    const val BACKUP_PASSWORD_MIN_LENGTH = 12
    const val BACKUP_PASSWORD_MAX_LENGTH = 20
    const val VAULT_FOLDER_NAME = "Remindme"
    const val MAX_SKETCH_DATA_URL_LENGTH = 2_000_000
    const val MAX_LABEL_LENGTH = 24

    val LOCKED_NOTE_ACCENT_OPTIONS: List<LockedNoteAccentOption> = listOf(
        LockedNoteAccentOption(LockedNoteAccent.IRIS, "Iris", 0xFF3B5BA9L),
        LockedNoteAccentOption(LockedNoteAccent.SAGE, "Sage", 0xFF326942L),
        LockedNoteAccentOption(LockedNoteAccent.OCEAN, "Ocean", 0xFF006398L),
        LockedNoteAccentOption(LockedNoteAccent.ROSE, "Rose", 0xFFB43B68L),
        LockedNoteAccentOption(LockedNoteAccent.AMBER, "Amber", 0xFFC08700L),
        LockedNoteAccentOption(LockedNoteAccent.CORAL, "Coral", 0xFFC2512DL),
        LockedNoteAccentOption(LockedNoteAccent.TEAL, "Teal", 0xFF0F766EL),
    )

    fun getLockedNoteAccentArgb(accent: LockedNoteAccent): Long =
        LOCKED_NOTE_ACCENT_OPTIONS.firstOrNull { it.id == accent }?.swatchArgb ?: 0xFFB43B68L
}

@Serializable
enum class DefaultStartTab {
    @SerialName("reminders")
    REMINDERS,

    @SerialName("notes")
    NOTES,
}

@Serializable
enum class NoteColorMode {
    @SerialName("unified")
    UNIFIED,

    @SerialName("custom")
    CUSTOM,
}

@Serializable
enum class AddButtonSide {
    @SerialName("left")
    LEFT,

    @SerialName("right")
    RIGHT,
}

@Serializable
enum class NoteViewMode {
    @SerialName("grid")
    GRID,

    @SerialName("list")
    LIST,
}

@Serializable
enum class LockedNoteAccent {
    @SerialName("iris")
    IRIS,

    @SerialName("sage")
    SAGE,

    @SerialName("ocean")
    OCEAN,

    @SerialName("rose")
    ROSE,

    @SerialName("amber")
    AMBER,

    @SerialName("coral")
    CORAL,

    @SerialName("teal")
    TEAL,
}

data class LockedNoteAccentOption(
    val id: LockedNoteAccent,
    val label: String,
    val swatchArgb: Long,
)

enum class AppScreen {
    HOME,
    NOTES,
    WIDGETS,
    ABOUT,
}
