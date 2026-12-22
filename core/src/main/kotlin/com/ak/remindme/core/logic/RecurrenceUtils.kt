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

import com.ak.remindme.core.i18n.CoreStrings
import com.ak.remindme.core.model.RecurrencePattern
import com.ak.remindme.core.model.RecurrenceUnit
import com.ak.remindme.core.model.Reminder

fun resolveIntervalMillis(reminder: Reminder): Long? = resolveRawIntervalMillis(reminder)

fun splitInterval(millis: Long): Pair<Int, RecurrenceUnit> {
    val units = listOf(RecurrenceUnit.DAYS, RecurrenceUnit.HOURS, RecurrenceUnit.MINUTES)
    for (unit in units) {
        if (millis % unit.unitMillis == 0L) {
            return (millis / unit.unitMillis).toInt() to unit
        }
    }
    return maxOf(1, (millis / RecurrenceUnit.MINUTES.unitMillis).toInt()) to RecurrenceUnit.MINUTES
}

fun computeNextTriggerMillis(reminder: Reminder, now: Long = System.currentTimeMillis()): Long =
    getNextActiveTrigger(reminder, now) ?: reminder.dueDate

fun getPatternLabel(pattern: RecurrencePattern?): String = when (pattern) {
    null, RecurrencePattern.NONE -> CoreStrings.RECURRENCE_NEVER
    RecurrencePattern.DAILY -> CoreStrings.RECURRENCE_DAILY
    RecurrencePattern.WEEKLY -> CoreStrings.RECURRENCE_WEEKLY
    RecurrencePattern.BIWEEKLY -> CoreStrings.RECURRENCE_BIWEEKLY
    RecurrencePattern.MONTHLY -> CoreStrings.RECURRENCE_MONTHLY
    RecurrencePattern.YEARLY -> CoreStrings.RECURRENCE_YEARLY
    RecurrencePattern.CUSTOM -> CoreStrings.RECURRENCE_CUSTOM
}

fun getUnitLabel(unit: RecurrenceUnit): String = when (unit) {
    RecurrenceUnit.MINUTES -> CoreStrings.UNIT_MINUTES
    RecurrenceUnit.HOURS -> CoreStrings.UNIT_HOURS
    RecurrenceUnit.DAYS -> CoreStrings.UNIT_DAYS
}

fun formatInterval(millis: Long?): String {
    if (millis == null || millis <= 0L) return CoreStrings.RECURRENCE_CUSTOM
    val (count, unit) = splitInterval(millis)
    return when (unit) {
        RecurrenceUnit.MINUTES -> if (count == 1) CoreStrings.EVERY_MINUTE_ONE else CoreStrings.everyMinuteOther(count)
        RecurrenceUnit.HOURS -> if (count == 1) CoreStrings.EVERY_HOUR_ONE else CoreStrings.everyHourOther(count)
        RecurrenceUnit.DAYS -> if (count == 1) CoreStrings.EVERY_DAY_ONE else CoreStrings.everyDayOther(count)
    }
}

fun formatRecurrence(reminder: Reminder): String = when (reminder.recurrencePattern) {
    null, RecurrencePattern.NONE -> CoreStrings.RECURRENCE_NEVER
    RecurrencePattern.CUSTOM -> formatInterval(reminder.recurrenceIntervalMillis)
    else -> getPatternLabel(reminder.recurrencePattern)
}
