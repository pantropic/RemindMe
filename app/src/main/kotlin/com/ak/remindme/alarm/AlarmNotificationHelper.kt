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

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ak.remindme.MainActivity
import com.ak.remindme.R
import com.ak.remindme.core.logic.formatSnoozeMinutes
import com.ak.remindme.core.logic.formatTimeMillis
import com.ak.remindme.core.model.Reminder

object AlarmNotificationHelper {
    const val CHANNEL_ALARM = "remindme_alarm_ringing"
    const val CHANNEL_HEADS_UP = "remindme_heads_up"
    private const val CHANNEL_MISSED = "remindme_missed"
    private const val CHANNEL_FALLBACK = "remindme_alarm_fallback"

    const val ACTION_MARK_COMPLETE = "com.ak.remindme.action.MARK_COMPLETE"
    const val ACTION_SNOOZE = "com.ak.remindme.action.SNOOZE"
    const val ACTION_DISMISS = "com.ak.remindme.action.DISMISS"
    const val ACTION_REPIN = "com.ak.remindme.action.REPIN"
    private const val CHANNEL_PINNED = "remindme_pinned"
    const val ACTION_POSTPONE = "com.ak.remindme.action.POSTPONE"

    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_OCCURRENCE_MS = "extra_occurrence_ms"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_OPEN_POSTPONE_ID = "extra_open_postpone_id"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            "Alarms",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Ringing Remind Me! alarms"
            setBypassDnd(true)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val headsUpChannel = NotificationChannel(
            CHANNEL_HEADS_UP,
            "Upcoming 30-Minute Alerts",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Ongoing countdown alert 30 minutes before an alarm"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(alarmChannel)
        manager.createNotificationChannel(headsUpChannel)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_MISSED, "Missed alarms", NotificationManager.IMPORTANCE_HIGH),
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_FALLBACK, "Alarms (backup delivery)", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                )
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    fun hasPostNotificationsPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun canUseFullScreenIntent(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.canUseFullScreenIntent()
        } else {
            true
        }

    fun openFullScreenIntentSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun alarmNotificationId(reminderId: Long): Int = (10_000 + (reminderId % 50_000)).toInt()
    fun headsUpNotificationId(reminderId: Long): Int = (70_000 + (reminderId % 50_000)).toInt()

    fun buildRingingNotification(
        context: Context,
        reminder: Reminder,
        occurrenceMs: Long,
        snoozePresets: List<Int>,
    ): Notification {
        ensureChannels(context)
        val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
            forReminder(reminder.id)
            putExtra(EXTRA_OCCURRENCE_MS, occurrenceMs)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            alarmNotificationId(reminder.id),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            alarmNotificationId(reminder.id) + 1,
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = ACTION_DISMISS
                forReminder(reminder.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(reminder.title)
            .setContentText(reminder.description?.takeIf { it.isNotBlank() } ?: "Remind Me! Alarm")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPending)
            .addAction(0, "Dismiss", dismissIntent)

        val firstSnooze = snoozePresets.firstOrNull()
        if (firstSnooze != null) {
            val snoozeIntent = PendingIntent.getBroadcast(
                context,
                alarmNotificationId(reminder.id) + 2,
                Intent(context, AlarmActionReceiver::class.java).apply {
                    action = ACTION_SNOOZE
                    forReminder(reminder.id)
                    putExtra(EXTRA_SNOOZE_MINUTES, firstSnooze)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Snooze ${formatSnoozeMinutes(firstSnooze)}", snoozeIntent)
        }

        if (canUseFullScreenIntent(context)) {
            builder.setFullScreenIntent(fullScreenPending, true)
        }

        return builder.build()
    }

    private fun pinnedNotificationId(reminderId: Long): Int = (200_000 + (reminderId % 50_000)).toInt()

    fun updatePinned(context: Context, reminder: Reminder, triggerAt: Long?, now: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val id = pinnedNotificationId(reminder.id)
        val show = reminder.persistent && !reminder.completed && reminder.snoozedUntil == null &&
            triggerAt != null && triggerAt > now
        if (!show || !hasPostNotificationsPermission(context)) {
            manager.cancel(id)
            return
        }
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_PINNED, "Pinned reminders", NotificationManager.IMPORTANCE_LOW),
        )
        fun action(name: String, offset: Int, minutes: Int = 0): PendingIntent = PendingIntent.getBroadcast(
            context,
            id + offset,
            Intent(context, AlarmActionReceiver::class.java).apply {
                this.action = name
                forReminder(reminder.id)
                putExtra(EXTRA_SNOOZE_MINUTES, minutes)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_PINNED)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(reminder.title)
            .setContentText("Due " + formatTimeMillis(triggerAt!!))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(triggerAt)
            .setShowWhen(true)
            .setContentIntent(openApp(context, id))
            .setDeleteIntent(action(ACTION_REPIN, 1))
            .addAction(0, "Done", action(ACTION_MARK_COMPLETE, 2))
            .addAction(0, "Snooze 15 min", action(ACTION_SNOOZE, 3, 15))
            .build()
        manager.notify(id, notification)
    }

    fun cancelPinned(context: Context, reminderId: Long) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .cancel(pinnedNotificationId(reminderId))
    }

    private fun missedNotificationId(reminderId: Long): Int = (130_000 + (reminderId % 50_000)).toInt()

    private fun openApp(context: Context, requestCode: Int): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun showMissedNotification(context: Context, reminder: Reminder, occurrenceMs: Long) {
        if (!hasPostNotificationsPermission(context)) return
        ensureChannels(context)
        val id = missedNotificationId(reminder.id)
        val notification = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Missed alarm · ${formatTimeMillis(occurrenceMs)}")
            .setContentText(reminder.title)
            .setWhen(occurrenceMs)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, id))
            .build()
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id, notification)
    }

    fun cancelMissedNotification(context: Context, reminderId: Long) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .cancel(missedNotificationId(reminderId))
    }

    fun showFallbackAlarm(context: Context, reminder: Reminder, occurrenceMs: Long) {
        if (!hasPostNotificationsPermission(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, buildRingingNotification(context, reminder, occurrenceMs, listOf(15)))
            .setChannelId(CHANNEL_FALLBACK)
            .setOngoing(false)
            .build()
        notification.flags = notification.flags or Notification.FLAG_INSISTENT
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .notify(alarmNotificationId(reminder.id), notification)
    }

    fun showHeadsUpNotification(
        context: Context,
        reminder: Reminder,
        triggerAt: Long,
        snoozePresets: List<Int>,
    ) {
        if (!hasPostNotificationsPermission(context)) return
        ensureChannels(context)

        val timeText = formatTimeMillis(triggerAt)
        val openIntent = PendingIntent.getActivity(
            context,
            headsUpNotificationId(reminder.id),
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val completeIntent = PendingIntent.getBroadcast(
            context,
            headsUpNotificationId(reminder.id) + 1,
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = ACTION_MARK_COMPLETE
                forReminder(reminder.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val postponeIntent = PendingIntent.getActivity(
            context,
            headsUpNotificationId(reminder.id) + 2,
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_POSTPONE
                forReminder(reminder.id)
                putExtra(EXTRA_OPEN_POSTPONE_ID, reminder.id)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val firstSnooze = snoozePresets.firstOrNull() ?: 15
        val snoozeIntent = PendingIntent.getBroadcast(
            context,
            headsUpNotificationId(reminder.id) + 3,
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = ACTION_SNOOZE
                forReminder(reminder.id)
                putExtra(EXTRA_SNOOZE_MINUTES, firstSnooze)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_HEADS_UP)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Upcoming alarm · $timeText")
            .setContentText(reminder.title)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(triggerAt)
            .setShowWhen(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openIntent)
            .addAction(0, "Mark complete", completeIntent)
            .addAction(0, "Postpone", postponeIntent)
            .addAction(0, "Snooze ${formatSnoozeMinutes(firstSnooze)}", snoozeIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(headsUpNotificationId(reminder.id), notification)
    }

    fun cancelHeadsUp(context: Context, reminderId: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(headsUpNotificationId(reminderId))
    }

    fun cancelAlarmNotification(context: Context, reminderId: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(alarmNotificationId(reminderId))
    }
}
