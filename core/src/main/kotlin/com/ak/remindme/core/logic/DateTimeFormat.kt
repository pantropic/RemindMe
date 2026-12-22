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

package com.ak.remindme.core.logic

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun pad2(n: Int): String = if (n < 10) "0$n" else "$n"

fun formatTime(
    dateTime: LocalDateTime,
    use24Hour: Boolean = false,
): String {
    val hours = dateTime.hour
    val minutes = pad2(dateTime.minute)
    if (use24Hour) {
        return "${pad2(hours)}:$minutes"
    }
    val period = if (hours >= 12) "PM" else "AM"
    val h12 = if (hours % 12 == 0) 12 else hours % 12
    return "${pad2(h12)}:$minutes $period"
}

fun formatTimeMillis(
    millis: Long,
    use24Hour: Boolean = false,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String = formatTime(Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDateTime(), use24Hour)

fun formatDate(
    dateTime: LocalDateTime,
    locale: Locale = Locale.getDefault(),
): String {
    val monthFmt = DateTimeFormatter.ofPattern("MMM", locale)
    return "${pad2(dateTime.dayOfMonth)} ${dateTime.format(monthFmt)} ${dateTime.year}"
}

fun formatDateMillis(
    millis: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String = formatDate(Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDateTime(), locale)

fun formatDayShort(
    millis: Long,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val d = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    return when (d) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> {
            val fmt = DateTimeFormatter.ofPattern("EEE, MMM d", locale)
            d.format(fmt)
        }
    }
}

fun formatHeaderDate(
    millis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val fmt = DateTimeFormatter.ofPattern("EEEE, MMM d", locale)
    return Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate().format(fmt)
}

fun parseMillisToDeviceTimeFormat(
    millis: Long,
    use24Hour: Boolean = false,
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val dt = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDateTime()
    return "${formatTime(dt, use24Hour)}, ${formatDate(dt, locale)}"
}

fun toDateInputValue(date: LocalDate): String =
    "${date.year}-${pad2(date.monthValue)}-${pad2(date.dayOfMonth)}"

fun toTimeInputValue(dateTime: LocalDateTime): String =
    "${pad2(dateTime.hour)}:${pad2(dateTime.minute)}"

fun formatElapsedSeconds(totalSeconds: Long): String {
    val safe = maxOf(0L, totalSeconds)
    val minutes = safe / 60L
    val seconds = (safe % 60L).toInt()
    return "$minutes:${pad2(seconds)}"
}
