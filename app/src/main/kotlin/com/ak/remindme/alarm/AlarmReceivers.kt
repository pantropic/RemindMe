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
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ak.remindme.core.logic.getNextActiveTrigger
import com.ak.remindme.core.logic.markReminderDoneEarly
import com.ak.remindme.core.logic.snoozeReminder
import com.ak.remindme.data.ReminderRepository
import com.ak.remindme.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            block()
        } catch (e: Exception) {
            Log.e("RemindMe", "Alarm handling failed", e)
        } finally {
            pending.finish()
        }
    }
}

private fun Intent.reminderId() = getLongExtra(AlarmNotificationHelper.EXTRA_REMINDER_ID, -1L)

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.reminderId()
        if (reminderId <= 0L) return
        val occurrenceMs = intent.getLongExtra(AlarmNotificationHelper.EXTRA_OCCURRENCE_MS, System.currentTimeMillis())
        val app = context.applicationContext

        runAsync {
            val repo = ReminderRepository(app)
            val reminder = repo.get(reminderId) ?: return@runAsync
            if (reminder.completed) return@runAsync
            AlarmNotificationHelper.cancelMissedNotification(app, reminderId)
            AlarmRingingService.start(app, reminder, occurrenceMs)
            repo.markFired(reminderId, occurrenceMs)
            AppEffects.onDataChanged(app)
        }
    }
}

class HeadsUpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.reminderId()
        val triggerAt = intent.getLongExtra(AlarmNotificationHelper.EXTRA_OCCURRENCE_MS, 0L)
        val now = System.currentTimeMillis()
        if (reminderId <= 0L || triggerAt <= now) return
        val app = context.applicationContext

        runAsync {
            val reminder = ReminderRepository(app).get(reminderId) ?: return@runAsync
            if (reminder.persistent || getNextActiveTrigger(reminder, now) != triggerAt) return@runAsync
            AlarmNotificationHelper.showHeadsUpNotification(
                context = app,
                reminder = reminder,
                triggerAt = triggerAt,
                snoozePresets = SettingsRepository(app).getSnapshot().snoozePresets,
            )
        }
    }
}

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.reminderId()
        if (reminderId <= 0L) return
        val app = context.applicationContext
        val action = intent.action
        val minutes = intent.getIntExtra(AlarmNotificationHelper.EXTRA_SNOOZE_MINUTES, 15)

        if (action == AlarmNotificationHelper.ACTION_REPIN) {
            runAsync {
                val now = System.currentTimeMillis()
                val reminder = ReminderRepository(app).get(reminderId) ?: return@runAsync
                AlarmNotificationHelper.updatePinned(app, reminder, getNextActiveTrigger(reminder, now), now)
            }
            return
        }
        AlarmRingingService.stop(app, reminderId)
        AlarmNotificationHelper.cancelMissedNotification(app, reminderId)
        if (action == AlarmNotificationHelper.ACTION_DISMISS) return

        runAsync {
            val repo = ReminderRepository(app)
            when (action) {
                AlarmNotificationHelper.ACTION_MARK_COMPLETE ->
                    repo.modify(reminderId) { markReminderDoneEarly(it, System.currentTimeMillis()) }
                AlarmNotificationHelper.ACTION_SNOOZE ->
                    repo.modify(reminderId) { snoozeReminder(it, minutes, System.currentTimeMillis()) }
            }
            AlarmNotificationHelper.cancelHeadsUp(app, reminderId)
            AppEffects.onUserChange(app)
        }
    }
}

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val handled = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
        if (intent.action !in handled) return
        val app = context.applicationContext

        runAsync {
            AlarmNotificationHelper.ensureChannels(app)
            AlarmScheduler.deliverMissed(app)
            AppEffects.onDataChanged(app)
        }
    }
}