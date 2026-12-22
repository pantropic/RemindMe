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

import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.RecurrencePattern
import com.ak.remindme.core.model.Reminder
import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil

data class HeadsUpEntry(
    val reminder: Reminder,
    val triggerAt: Long,
    val remainingMs: Long,
)

data class TriggerEntry(
    val reminder: Reminder,
    val triggerAt: Long,
)

data class DayBounds(
    val start: Long,
    val end: Long,
)

fun resolveRawIntervalMillis(reminder: Reminder): Long? = when (reminder.recurrencePattern) {
    null, RecurrencePattern.NONE -> null
    RecurrencePattern.CUSTOM -> reminder.recurrenceIntervalMillis?.takeIf { it > 0L }
    else -> reminder.recurrencePattern.intervalMillis
}

private const val TRIGGER_GRACE_MS = 15_000L

private fun isRecurring(reminder: Reminder): Boolean = (resolveRawIntervalMillis(reminder) ?: 0L) > 0L

fun occurrenceAt(reminder: Reminder, n: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long {
    val base = Instant.ofEpochMilli(reminder.dueDate).atZone(zoneId)
    val interval = resolveRawIntervalMillis(reminder) ?: return reminder.dueDate
    val shifted = when (reminder.recurrencePattern) {
        RecurrencePattern.DAILY -> base.plusDays(n)
        RecurrencePattern.WEEKLY -> base.plusWeeks(n)
        RecurrencePattern.BIWEEKLY -> base.plusWeeks(2L * n)
        RecurrencePattern.MONTHLY -> base.plusMonths(n)
        RecurrencePattern.YEARLY -> base.plusYears(n)
        else -> if (interval % AppConstants.MS_DAY == 0L) {
            base.plusDays(n * (interval / AppConstants.MS_DAY))
        } else {
            return reminder.dueDate + n * interval
        }
    }
    return shifted.toInstant().toEpochMilli()
}

private fun firstIndexAtOrAfter(reminder: Reminder, time: Long, zoneId: ZoneId): Long {
    val longest = when (reminder.recurrencePattern) {
        RecurrencePattern.MONTHLY -> 31L * AppConstants.MS_DAY
        RecurrencePattern.YEARLY -> 366L * AppConstants.MS_DAY
        else -> (resolveRawIntervalMillis(reminder) ?: return 0L) + AppConstants.MS_HOUR
    }
    var n = maxOf(0L, (time - reminder.dueDate) / longest - 1L)
    while (occurrenceAt(reminder, n, zoneId) < time) n++
    return n
}

fun nextRegularOccurrence(reminder: Reminder, time: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long {
    val skipped = reminder.skippedOccurrenceMillis.toSet()
    var n = firstIndexAtOrAfter(reminder, time, zoneId)
    var candidate = occurrenceAt(reminder, n, zoneId)
    var guard = 0
    while ((candidate in skipped || candidate <= reminder.lastFiredAt) && guard++ < 200) {
        candidate = occurrenceAt(reminder, ++n, zoneId)
    }
    return candidate
}

fun getNextActiveTrigger(reminder: Reminder, now: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long? {
    if (reminder.completed) return null
    val snooze = reminder.snoozedUntil?.takeIf { it > 0L }
    if (!isRecurring(reminder)) return snooze ?: reminder.dueDate
    val regular = nextRegularOccurrence(reminder, now - TRIGGER_GRACE_MS, zoneId)
    return if (snooze != null && snooze >= now - TRIGGER_GRACE_MS) minOf(snooze, regular) else regular
}

fun getMissedTrigger(
    reminder: Reminder,
    now: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
    maxAgeMs: Long = AppConstants.MISSED_ALARM_MAX_AGE_MS,
): Long? {
    if (reminder.completed) return null
    val cutoff = now - AppConstants.MS_MINUTE
    val snooze = reminder.snoozedUntil?.takeIf { it > 0L }
    val candidate = when {
        snooze != null && snooze <= cutoff -> snooze
        !isRecurring(reminder) -> reminder.dueDate.takeIf { snooze == null && it <= cutoff }
        else -> {
            val n = firstIndexAtOrAfter(reminder, cutoff + 1L, zoneId) - 1L
            if (n < 0L) {
                null
            } else {
                occurrenceAt(reminder, n, zoneId)
                    .takeIf { it !in reminder.skippedOccurrenceMillis && it > reminder.updatedAt }
            }
        }
    } ?: return null
    return candidate.takeIf { it > reminder.lastFiredAt && now - it <= maxAgeMs }
}

fun markReminderFired(reminder: Reminder, triggerAt: Long): Reminder = reminder.copy(
    lastFiredAt = maxOf(reminder.lastFiredAt, triggerAt),
    snoozedUntil = reminder.snoozedUntil?.takeIf { it > triggerAt },
)
fun getHeadsUpReminders(
    reminders: List<Reminder>,
    now: Long,
    windowMs: Long = AppConstants.HEADS_UP_WINDOW_MS,
): List<HeadsUpEntry> = reminders
    .mapNotNull { reminder ->
        val triggerAt = getNextActiveTrigger(reminder, now) ?: return@mapNotNull null
        val remainingMs = triggerAt - now
        if (remainingMs in 1..windowMs) {
            HeadsUpEntry(reminder, triggerAt, remainingMs)
        } else {
            null
        }
    }
    .sortedBy { it.remainingMs }

fun formatSnoozeMinutes(minutes: Int): String = when {
    minutes >= 60 && minutes % 60 == 0 -> {
        val hours = minutes / 60
        if (hours == 1) "1 hour" else "$hours hours"
    }
    minutes > 60 -> {
        val h = minutes / 60
        val m = minutes % 60
        "${h}h ${m}m"
    }
    else -> "$minutes min"
}

fun getLocalDayBounds(now: Long, zoneId: ZoneId = ZoneId.systemDefault()): DayBounds {
    val start = Instant.ofEpochMilli(now)
        .atZone(zoneId)
        .toLocalDate()
        .atStartOfDay(zoneId)
        .toInstant()
        .toEpochMilli()
    return DayBounds(start = start, end = addDays(start, 1L, zoneId))
}

private fun addDays(millis: Long, days: Long, zoneId: ZoneId): Long =
    Instant.ofEpochMilli(millis).atZone(zoneId).plusDays(days).toInstant().toEpochMilli()

fun getTodaysReminders(
    reminders: List<Reminder>,
    now: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<TriggerEntry> {
    val (start, end) = getLocalDayBounds(now, zoneId)
    return reminders
        .mapNotNull { reminder ->
            val triggerAt = getNextActiveTrigger(reminder, now) ?: return@mapNotNull null
            if (triggerAt in start until end) TriggerEntry(reminder, triggerAt) else null
        }
        .sortedBy { it.triggerAt }
}

fun getThisWeeksReminders(
    reminders: List<Reminder>,
    now: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<TriggerEntry> {
    val (start, _) = getLocalDayBounds(now, zoneId)
    val end = addDays(start, 7L, zoneId)
    return reminders
        .mapNotNull { reminder ->
            val triggerAt = getNextActiveTrigger(reminder, now) ?: return@mapNotNull null
            if (triggerAt in start until end) TriggerEntry(reminder, triggerAt) else null
        }
        .sortedBy { it.triggerAt }
}

fun getNextFutureReminder(
    reminders: List<Reminder>,
    now: Long,
): TriggerEntry? = reminders
    .mapNotNull { reminder ->
        val triggerAt = getNextActiveTrigger(reminder, now) ?: return@mapNotNull null
        if (triggerAt >= now) TriggerEntry(reminder, triggerAt) else null
    }
    .minByOrNull { it.triggerAt }

fun markReminderDoneEarly(reminder: Reminder, now: Long): Reminder {
    val interval = resolveRawIntervalMillis(reminder)
    if (interval == null || interval <= 0L) {
        return reminder.copy(
            completed = true,
            completedAt = now,
            snoozedUntil = null,
        )
    }

    if ((reminder.snoozedUntil ?: 0L) >= now) return reminder.copy(snoozedUntil = null)

    val upcoming = getNextActiveTrigger(reminder, now)
    val existingSkipped = reminder.skippedOccurrenceMillis
    val nextSkipped = if (upcoming != null && upcoming !in existingSkipped) {
        existingSkipped.takeLast(49) + upcoming
    } else {
        existingSkipped
    }

    return reminder.copy(
        snoozedUntil = null,
        skippedOccurrenceMillis = nextSkipped,
    )
}

fun snoozeReminder(reminder: Reminder, minutes: Int, now: Long): Reminder {
    val safeMinutes = minutes.coerceIn(AppConstants.MIN_SNOOZE_MINUTES, AppConstants.MAX_SNOOZE_MINUTES)
    var skipped = reminder.skippedOccurrenceMillis
    val interval = resolveRawIntervalMillis(reminder) ?: 0L
    if (interval > 0L) {
        val upcoming = nextRegularOccurrence(reminder, now + 1L)
        if (upcoming - now <= minOf(AppConstants.HEADS_UP_WINDOW_MS, interval / 2)) {
            skipped = skipped.takeLast(49) + upcoming
        }
    }
    return reminder.copy(
        completed = false,
        completedAt = null,
        snoozedUntil = now + safeMinutes * AppConstants.MS_MINUTE,
        skippedOccurrenceMillis = skipped,
    )
}

fun formatCountdown(remainingMs: Long): String {
    val totalSeconds = maxOf(0L, ceil(remainingMs / 1000.0).toLong())
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return when {
        minutes >= 5L -> "$minutes min"
        minutes > 0L -> "${minutes}m ${if (seconds < 10L) "0" else ""}${seconds}s"
        else -> "${seconds}s"
    }
}

fun formatTimerClock(remainingMs: Long): String {
    val totalSeconds = maxOf(0L, remainingMs / 1000L)
    val days = totalSeconds / 86_400L
    val hours = (totalSeconds % 86_400L) / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    val pad: (Long) -> String = { n -> if (n < 10L) "0$n" else "$n" }
    return when {
        days > 0L -> "${days}d ${pad(hours)}:${pad(minutes)}:${pad(seconds)}"
        hours > 0L -> "${pad(hours)}:${pad(minutes)}:${pad(seconds)}"
        else -> "${pad(minutes)}:${pad(seconds)}"
    }
}

fun formatTimerDaysHours(remainingMs: Long): String {
    val totalHours = maxOf(0L, remainingMs / AppConstants.MS_HOUR)
    val days = totalHours / 24L
    val hours = totalHours % 24L
    return "${days}d ${hours}h"
}
