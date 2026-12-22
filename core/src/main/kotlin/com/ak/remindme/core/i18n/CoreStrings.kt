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

package com.ak.remindme.core.i18n

object CoreStrings {
    const val RECURRENCE_NEVER = "Does not repeat"
    const val RECURRENCE_DAILY = "Daily"
    const val RECURRENCE_WEEKLY = "Weekly"
    const val RECURRENCE_BIWEEKLY = "Every 2 weeks"
    const val RECURRENCE_MONTHLY = "Monthly"
    const val RECURRENCE_YEARLY = "Yearly"
    const val RECURRENCE_CUSTOM = "Custom…"
    const val UNIT_MINUTES = "Minutes"
    const val UNIT_HOURS = "Hours"
    const val UNIT_DAYS = "Days"
    const val EVERY_MINUTE_ONE = "Every minute"
    fun everyMinuteOther(n: Int): String = "Every $n minutes"
    const val EVERY_HOUR_ONE = "Every hour"
    fun everyHourOther(n: Int): String = "Every $n hours"
    const val EVERY_DAY_ONE = "Every day"
    fun everyDayOther(n: Int): String = "Every $n days"
}
