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

import android.content.Context
import com.ak.remindme.data.ReminderRepository
import com.ak.remindme.sync.SyncWorker
import com.ak.remindme.widget.WidgetRefreshHelper

object AppEffects {
    suspend fun onDataChanged(context: Context) {
        val app = context.applicationContext
        AlarmScheduler.scheduleAll(app, ReminderRepository(app).getAll())
        WidgetRefreshHelper.refreshAll(app)
    }

    suspend fun onUserChange(context: Context) {
        onDataChanged(context)
        SyncWorker.requestSoon(context.applicationContext)
    }
}