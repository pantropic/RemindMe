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

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.ak.remindme.core.logic.snoozeReminder
import com.ak.remindme.core.model.AppSettingsSnapshot
import com.ak.remindme.core.model.Reminder
import com.ak.remindme.data.ReminderRepository
import com.ak.remindme.data.SettingsRepository
import com.ak.remindme.ui.screens.AlarmScreen
import com.ak.remindme.ui.theme.RemindMeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlarmActivity : ComponentActivity() {
    private var current by mutableStateOf(-1L to 0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }
        enableEdgeToEdge()

        show(intent)

        setContent {
            val scope = rememberCoroutineScope()
            val (reminderId, occurrenceMs) = current
            var settings by remember { mutableStateOf(AppSettingsSnapshot()) }
            var reminder by remember(current) {
                mutableStateOf(Reminder(id = maxOf(1L, reminderId), title = "Remind Me! Alarm", dueDate = occurrenceMs))
            }

            LaunchedEffect(current) {
                settings = SettingsRepository(applicationContext).getSnapshot()
                ReminderRepository(applicationContext).get(reminderId)?.let {
                    reminder = it.copy(dueDate = occurrenceMs)
                }
                var seenRinging = false
                while (true) {
                    if (AlarmRingingService.isRinging(reminderId)) {
                        seenRinging = true
                    } else if (seenRinging) {
                        next()
                        break
                    }
                    delay(500L)
                }
            }

            RemindMeTheme(
                themeMode = settings.themeMode,
                darkSurface = settings.darkSurface,
                colorSeed = settings.colorSeed,
            ) {
                AlarmScreen(
                    reminder = reminder,
                    snoozePresets = settings.snoozePresets,
                    onDismiss = {
                        AlarmRingingService.stop(applicationContext, reminderId)
                        next()
                    },
                    onSnooze = { minutes ->
                        scope.launch {
                            val repo = ReminderRepository(applicationContext)
                            repo.modify(reminderId) { snoozeReminder(it, minutes, System.currentTimeMillis()) }
                            AlarmRingingService.stop(applicationContext, reminderId)
                            AppEffects.onUserChange(applicationContext)
                            next()
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        show(intent)
    }

    private fun show(intent: Intent) {
        current = intent.getLongExtra(AlarmNotificationHelper.EXTRA_REMINDER_ID, -1L) to
            intent.getLongExtra(AlarmNotificationHelper.EXTRA_OCCURRENCE_MS, System.currentTimeMillis())
    }

    private fun next() {
        val waiting = AlarmRingingService.newest()?.takeIf { it.first != current.first }
        if (waiting != null) current = waiting else finish()
    }
}