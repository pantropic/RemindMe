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

package com.ak.remindme.core

import com.ak.remindme.core.logic.formatCountdown
import com.ak.remindme.core.logic.formatSnoozeMinutes
import com.ak.remindme.core.logic.formatTimerClock
import com.ak.remindme.core.logic.formatTimerDaysHours
import com.ak.remindme.core.logic.getHeadsUpReminders
import com.ak.remindme.core.logic.getNextActiveTrigger
import com.ak.remindme.core.logic.getNextFutureReminder
import com.ak.remindme.core.logic.getThisWeeksReminders
import com.ak.remindme.core.logic.getTodaysReminders
import com.ak.remindme.core.logic.markReminderDoneEarly
import com.ak.remindme.core.logic.snoozeReminder
import com.ak.remindme.core.model.RecurrencePattern
import com.ak.remindme.core.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import com.ak.remindme.core.logic.getMissedTrigger
import com.ak.remindme.core.logic.markReminderFired
import com.ak.remindme.core.logic.occurrenceAt
import org.junit.Assert.assertTrue

class AlarmLogicTest {
    private val zone = ZoneId.systemDefault()
    private val baseTime = LocalDateTime.of(2026, 12, 20, 10, 0, 0).atZone(zone).toInstant().toEpochMilli()

    private fun makeReminder(
        id: Long = 1L,
        dueDate: Long = baseTime + 20L * 60_000L,
        recurrencePattern: RecurrencePattern? = null,
    ) = Reminder(
        id = id,
        title = "Standup meeting",
        description = null,
        dueDate = dueDate,
        recurrencePattern = recurrencePattern,
        recurrenceIntervalMillis = null,
    )

    @Test
    fun `30-minute heads-up window detects upcoming alarms only`() {
        val soon = makeReminder(id = 1L, dueDate = baseTime + 20L * 60_000L)
        val later = makeReminder(id = 2L, dueDate = baseTime + 45L * 60_000L)
        val headsUp = getHeadsUpReminders(listOf(soon, later), baseTime)
        assertEquals(1, headsUp.size)
        assertEquals(1L, headsUp[0].reminder.id)
    }

    @Test
    fun `early strike-off disables one-shot and skips recurring occurrence`() {
        val oneShot = makeReminder(id = 1L, dueDate = baseTime + 10L * 60_000L)
        val done = markReminderDoneEarly(oneShot, baseTime)
        assertEquals(true, done.completed)
        assertNull(getNextActiveTrigger(done, baseTime))

        val daily = makeReminder(
            id = 2L,
            dueDate = baseTime + 10L * 60_000L,
            recurrencePattern = RecurrencePattern.DAILY,
        )
        val skipped = markReminderDoneEarly(daily, baseTime)
        val nextTrigger = getNextActiveTrigger(skipped, baseTime)
        assertEquals(daily.dueDate + 24L * 3_600_000L, nextTrigger)
    }

    @Test
    fun `snooze overrides due date and formats presets clearly`() {
        val r = makeReminder()
        val snoozed = snoozeReminder(r, 30, baseTime)
        assertEquals(baseTime + 30L * 60_000L, getNextActiveTrigger(snoozed, baseTime))
        assertEquals("15 min", formatSnoozeMinutes(15))
        assertEquals("1 hour", formatSnoozeMinutes(60))
        assertEquals("3 hours", formatSnoozeMinutes(180))
    }

    @Test
    fun `today and week filters separate alarms accurately`() {
        val today = makeReminder(id = 1L, dueDate = baseTime + 2L * 3_600_000L)
        val inThreeDays = makeReminder(id = 2L, dueDate = baseTime + 3L * 86_400_000L)
        val nextMonth = makeReminder(id = 3L, dueDate = baseTime + 20L * 86_400_000L)

        assertEquals(1, getTodaysReminders(listOf(today, inThreeDays, nextMonth), baseTime, zone).size)
        assertEquals(2, getThisWeeksReminders(listOf(today, inThreeDays, nextMonth), baseTime, zone).size)
    }

    @Test
    fun `formatTimerClock and formatCountdown render clean tabular readouts`() {
        assertEquals("02:14:05", formatTimerClock(2L * 3_600_000L + 14L * 60_000L + 5_000L))
        assertEquals("09:07", formatTimerClock(9L * 60_000L + 7_000L))
        assertEquals("1d 01:00:00", formatTimerClock(25L * 3_600_000L))
        assertEquals("1m 30s", formatCountdown(90_000L))
    }

    @Test
    fun `getNextFutureReminder searches beyond 7 days and formats days hours`() {
        val past = makeReminder(id = 1L, dueDate = baseTime - 60_000L)
        val farFuture = makeReminder(id = 2L, dueDate = baseTime + 10L * 86_400_000L + 5L * 3_600_000L)
        val next = getNextFutureReminder(listOf(past, farFuture), baseTime)
        assertEquals(2L, next?.reminder?.id)
        assertEquals("10d 5h", formatTimerDaysHours(next!!.triggerAt - baseTime))
    }

    private val day = 86_400_000L

    @Test
    fun `missed snooze does not stall a recurring reminder`() {
        val now = baseTime
        val stale = makeReminder(dueDate = now - 3 * day, recurrencePattern = RecurrencePattern.DAILY)
            .copy(snoozedUntil = now - 3_600_000L)
        assertTrue(getNextActiveTrigger(stale, now)!! >= now)
        assertEquals(now - 3_600_000L, getMissedTrigger(stale, now))
        assertNull(getMissedTrigger(markReminderFired(stale, now - 3_600_000L), now))
    }

    @Test
    fun `monthly keeps the calendar day and daily keeps wall time across DST`() {
        val berlin = ZoneId.of("Europe/Berlin")
        fun at(y: Int, m: Int, d: Int) = LocalDateTime.of(y, m, d, 9, 0).atZone(berlin).toInstant().toEpochMilli()
        val monthly = makeReminder(dueDate = at(2027, 1, 31), recurrencePattern = RecurrencePattern.MONTHLY)
        assertEquals(at(2027, 2, 28), occurrenceAt(monthly, 1, berlin))
        assertEquals(at(2027, 3, 31), occurrenceAt(monthly, 2, berlin))
        val daily = makeReminder(dueDate = at(2027, 3, 27), recurrencePattern = RecurrencePattern.DAILY)
        assertEquals(at(2027, 3, 29), getNextActiveTrigger(daily, at(2027, 3, 28) + 1L + 60_000L, berlin))
    }

    @Test
    fun `snoozing before the alarm does not ring twice`() {
        val daily = makeReminder(dueDate = baseTime + 10 * 60_000L, recurrencePattern = RecurrencePattern.DAILY)
        val snoozed = snoozeReminder(daily, 60, baseTime)
        assertEquals(baseTime + 60 * 60_000L, getNextActiveTrigger(snoozed, baseTime))
        val fired = markReminderFired(snoozed, baseTime + 60 * 60_000L)
        assertEquals(daily.dueDate + day, getNextActiveTrigger(fired, baseTime + 61 * 60_000L))
    }
}