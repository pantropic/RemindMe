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

@Serializable
enum class RecurrencePattern(val intervalMillis: Long) {
    @SerialName("NONE")
    NONE(0L),

    @SerialName("DAILY")
    DAILY(AppConstants.MS_DAY),

    @SerialName("WEEKLY")
    WEEKLY(7L * AppConstants.MS_DAY),

    @SerialName("BIWEEKLY")
    BIWEEKLY(14L * AppConstants.MS_DAY),

    @SerialName("MONTHLY")
    MONTHLY(30L * AppConstants.MS_DAY),

    @SerialName("YEARLY")
    YEARLY(365L * AppConstants.MS_DAY),

    @SerialName("CUSTOM")
    CUSTOM(0L),
}

@Serializable
enum class RecurrenceUnit(val unitMillis: Long) {
    @SerialName("MINUTES")
    MINUTES(AppConstants.MS_MINUTE),

    @SerialName("HOURS")
    HOURS(AppConstants.MS_HOUR),

    @SerialName("DAYS")
    DAYS(AppConstants.MS_DAY),
}

@Serializable
data class Reminder(
    @SerialName("_id")
    val id: Long,
    val title: String,
    val description: String? = null,
    val dueDate: Long,
    val recurrencePattern: RecurrencePattern? = null,
    val recurrenceIntervalMillis: Long? = null,
    val completed: Boolean = false,
    val completedAt: Long? = null,
    val snoozedUntil: Long? = null,
    val skippedOccurrenceMillis: List<Long> = emptyList(),
    val uid: String = "",
    val updatedAt: Long = 0L,
    val lastFiredAt: Long = 0L,
    val persistent: Boolean = false,
)

@Serializable
enum class AlarmSoundId(val wireId: String) {
    @SerialName("default")
    DEFAULT("default"),

    @SerialName("chime")
    CHIME("chime"),

    @SerialName("classic")
    CLASSIC("classic"),

    @SerialName("")
    SILENT(""),
}

@Serializable
enum class ThemeMode {
    @SerialName("system")
    SYSTEM,

    @SerialName("light")
    LIGHT,

    @SerialName("dark")
    DARK,
}

@Serializable
enum class DarkSurface {
    @SerialName("grey")
    GREY,

    @SerialName("amoled")
    AMOLED,
}

@Serializable
enum class ColorSeed {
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
}
