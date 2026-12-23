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

import android.provider.Settings
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.data.ReminderRepository
import com.ak.remindme.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AlarmRingingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var playing = false
    private val timeout = Runnable { giveUp() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH) {
            val next = newest()
            if (next == null) {
                stopSelf()
            } else {
                show(next.first, next.second)
                val removed = intent.getLongExtra(AlarmNotificationHelper.EXTRA_REMINDER_ID, -1L)
                AlarmNotificationHelper.cancelAlarmNotification(this, removed)
            }
            return START_NOT_STICKY
        }

        val reminderId = intent?.getLongExtra(AlarmNotificationHelper.EXTRA_REMINDER_ID, -1L) ?: -1L
        val occurrenceMs = intent?.getLongExtra(AlarmNotificationHelper.EXTRA_OCCURRENCE_MS, 0L) ?: 0L
        if (reminderId <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }
        synchronized(active) { active[reminderId] = occurrenceMs }
        show(reminderId, occurrenceMs)
        if (Settings.canDrawOverlays(this)) {
            runCatching {
                startActivity(
                    Intent(this, AlarmActivity::class.java)
                        .forReminder(reminderId)
                        .putExtra(AlarmNotificationHelper.EXTRA_OCCURRENCE_MS, occurrenceMs)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
            }
        }
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, RING_TIMEOUT_MS)
        return START_REDELIVER_INTENT
    }

    private fun show(reminderId: Long, occurrenceMs: Long) {
        val placeholder = Reminder(id = reminderId, title = "Remind Me! Alarm", dueDate = occurrenceMs)
        startInForeground(reminderId, build(placeholder, occurrenceMs, listOf(15, 30, 60, 180)))

        serviceScope.launch {
            val settings = SettingsRepository(applicationContext).getSnapshot()
            val reminder = ReminderRepository(applicationContext).get(reminderId)
            if (!isRinging(reminderId)) return@launch
            if (reminder == null) {
                stop(applicationContext, reminderId)
                return@launch
            }
            AlarmNotificationHelper.cancelHeadsUp(applicationContext, reminderId)
            startInForeground(reminderId, build(reminder, occurrenceMs, settings.snoozePresets))
            if (!playing) {
                playing = true
                AlarmAudioPlayer.start(applicationContext, settings.alarmSound, settings.vibrateEnabled)
            }
        }
    }

    private fun build(reminder: Reminder, occurrenceMs: Long, presets: List<Int>): Notification =
        AlarmNotificationHelper.buildRingingNotification(applicationContext, reminder, occurrenceMs, presets)

    private fun startInForeground(reminderId: Long, notification: Notification) {
        val notifId = AlarmNotificationHelper.alarmNotificationId(reminderId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(notifId, notification)
        }
    }

    private fun giveUp() {
        val unanswered = synchronized(active) { active.toMap().also { active.clear() } }
        serviceScope.launch {
            val repo = ReminderRepository(applicationContext)
            unanswered.forEach { (id, at) ->
                repo.get(id)?.let { AlarmNotificationHelper.showMissedNotification(applicationContext, it, at) }
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        synchronized(active) { active.clear() }
        AlarmAudioPlayer.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_REFRESH = "com.ak.remindme.action.REFRESH_RINGING"
        private const val RING_TIMEOUT_MS = 5 * 60_000L
        private val active = LinkedHashMap<Long, Long>()

        fun isRinging(reminderId: Long): Boolean = synchronized(active) { reminderId in active }

        fun newest(): Pair<Long, Long>? = synchronized(active) { active.entries.lastOrNull()?.toPair() }

        fun start(context: Context, reminder: Reminder, occurrenceMs: Long) {
            val intent = Intent(context, AlarmRingingService::class.java)
                .putExtra(AlarmNotificationHelper.EXTRA_REMINDER_ID, reminder.id)
                .putExtra(AlarmNotificationHelper.EXTRA_OCCURRENCE_MS, occurrenceMs)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: IllegalStateException) {
                AlarmNotificationHelper.showFallbackAlarm(context, reminder, occurrenceMs)
            }
        }

        fun stop(context: Context, reminderId: Long) {
            val (wasRinging, empty) = synchronized(active) { (active.remove(reminderId) != null) to active.isEmpty() }
            if (empty) {
                context.stopService(Intent(context, AlarmRingingService::class.java))
                AlarmAudioPlayer.stop()
                AlarmNotificationHelper.cancelAlarmNotification(context, reminderId)
            } else if (wasRinging) {
                context.startService(
                    Intent(context, AlarmRingingService::class.java)
                        .setAction(ACTION_REFRESH)
                        .putExtra(AlarmNotificationHelper.EXTRA_REMINDER_ID, reminderId),
                )
            } else {
                AlarmNotificationHelper.cancelAlarmNotification(context, reminderId)
            }
        }
    }
}