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

package com.ak.remindme.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.ak.remindme.core.logic.getMissedTrigger
import com.ak.remindme.core.logic.getNextActiveTrigger
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.data.ReminderRepository

object AlarmScheduler {
    private const val ACTION_FIRE_ALARM = "com.ak.remindme.action.FIRE_ALARM"
    private const val ACTION_FIRE_HEADS_UP = "com.ak.remindme.action.FIRE_HEADS_UP"
    private const val STATE = "alarm_state"
    private const val KEY_IDS = "scheduled_ids"
    private const val KEY_INITIALIZED = "missed_check_initialized"

    fun canScheduleExactAlarms(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else {
            true
        }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    @Synchronized
    fun scheduleAll(context: Context, reminders: List<Reminder>, now: Long = System.currentTimeMillis()) {
        val state = context.getSharedPreferences(STATE, Context.MODE_PRIVATE)
        val live = reminders.mapTo(HashSet()) { it.id.toString() }
        (state.getStringSet(KEY_IDS, emptySet()).orEmpty() - live).forEach { id ->
            id.toLongOrNull()?.let { cancel(context, it) }
        }

        for (reminder in reminders) {
            val triggerAt = getNextActiveTrigger(reminder, now)
            AlarmNotificationHelper.updatePinned(context, reminder, triggerAt, now)
            if (triggerAt != null && triggerAt <= now && triggerAt > reminder.lastFiredAt && now - triggerAt < 15_000L) continue
            if (triggerAt == null || triggerAt <= now) {
                cancel(context, reminder.id)
                continue
            }
            cancelAlarms(context, reminder.id)
            set(context, triggerAt, alarmPendingIntent(context, reminder.id, triggerAt))

            val headsUpAt = triggerAt - AppConstants.HEADS_UP_WINDOW_MS
            if (headsUpAt > now) {
                AlarmNotificationHelper.cancelHeadsUp(context, reminder.id)
                set(context, headsUpAt, headsUpPendingIntent(context, reminder.id, triggerAt))
            } else {
                context.sendBroadcast(headsUpIntent(context, reminder.id, triggerAt))
            }
        }
        state.edit().putStringSet(KEY_IDS, live).apply()
    }

    suspend fun deliverMissed(context: Context) {
        val state = context.getSharedPreferences(STATE, Context.MODE_PRIVATE)
        val announce = state.getBoolean(KEY_INITIALIZED, false)
        val repo = ReminderRepository(context)
        val now = System.currentTimeMillis()
        for (reminder in repo.getAll()) {
            val missed = getMissedTrigger(reminder, now) ?: continue
            if (announce) AlarmNotificationHelper.showMissedNotification(context, reminder, missed)
            repo.markFired(reminder.id, missed)
        }
        state.edit().putBoolean(KEY_INITIALIZED, true).apply()
    }

    private fun set(context: Context, at: Long, operation: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (canScheduleExactAlarms(context)) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
                return
            } catch (_: SecurityException) {
            }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, operation)
    }

    fun cancel(context: Context, reminderId: Long) {
        cancelAlarms(context, reminderId)
        AlarmNotificationHelper.cancelHeadsUp(context, reminderId)
        AlarmNotificationHelper.cancelPinned(context, reminderId)
    }

    private fun cancelAlarms(context: Context, reminderId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(alarmPendingIntent(context, reminderId, 0L))
        am.cancel(headsUpPendingIntent(context, reminderId, 0L))
        val legacyCode = (reminderId % 100_000).toInt() * 2
        listOf(
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_FIRE_ALARM) to legacyCode,
            Intent(context, HeadsUpReceiver::class.java).setAction(ACTION_FIRE_HEADS_UP) to legacyCode + 1,
        ).forEach { (intent, code) ->
            PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let(am::cancel)
        }
    }

    private fun alarmPendingIntent(context: Context, reminderId: Long, triggerAt: Long): PendingIntent =
        broadcast(
            context,
            Intent(context, AlarmReceiver::class.java).setAction(ACTION_FIRE_ALARM)
                .forReminder(reminderId)
                .putExtra(AlarmNotificationHelper.EXTRA_OCCURRENCE_MS, triggerAt),
        )

    private fun headsUpIntent(context: Context, reminderId: Long, triggerAt: Long): Intent =
        Intent(context, HeadsUpReceiver::class.java).setAction(ACTION_FIRE_HEADS_UP)
            .forReminder(reminderId)
            .putExtra(AlarmNotificationHelper.EXTRA_OCCURRENCE_MS, triggerAt)

    private fun headsUpPendingIntent(context: Context, reminderId: Long, triggerAt: Long): PendingIntent =
        broadcast(context, headsUpIntent(context, reminderId, triggerAt))

    private fun broadcast(context: Context, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

internal fun Intent.forReminder(reminderId: Long): Intent = apply {
    data = Uri.parse("remindme://reminder/$reminderId")
    putExtra(AlarmNotificationHelper.EXTRA_REMINDER_ID, reminderId)
}