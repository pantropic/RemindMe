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

package com.ak.remindme

import android.app.Application
import com.ak.remindme.alarm.AlarmScheduler
import com.ak.remindme.alarm.AppEffects
import com.ak.remindme.data.AppStore
import com.ak.remindme.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.ak.remindme.alarm.AlarmNotificationHelper
import com.ak.remindme.widget.WidgetRefreshHelper

class RemindMeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AlarmNotificationHelper.ensureChannels(this)
        WidgetRefreshHelper.enqueuePeriodicRefresh(this)
        SyncWorker.enqueuePeriodic(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                AppStore(this@RemindMeApp).encryptExisting()
                AlarmScheduler.deliverMissed(this@RemindMeApp)
                AppEffects.onDataChanged(this@RemindMeApp)
            }
        }
    }
}
