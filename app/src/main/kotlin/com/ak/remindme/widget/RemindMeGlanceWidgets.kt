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

package com.ak.remindme.widget

import kotlinx.coroutines.flow.first
import com.ak.remindme.data.AppStore
import com.ak.remindme.alarm.AppEffects
import androidx.glance.currentState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ak.remindme.MainActivity
import com.ak.remindme.R
import com.ak.remindme.core.logic.formatDayShort
import com.ak.remindme.core.logic.formatTimeMillis
import com.ak.remindme.core.logic.formatTimerDaysHours
import com.ak.remindme.core.logic.getNextFutureReminder
import com.ak.remindme.core.logic.getThisWeeksReminders
import com.ak.remindme.core.logic.getTodaysReminders
import com.ak.remindme.core.logic.markReminderDoneEarly
import com.ak.remindme.core.model.AppConstants
import com.ak.remindme.core.model.HomeWidgetConfig
import com.ak.remindme.core.model.NoteBlockType
import com.ak.remindme.core.model.WidgetDesign
import com.ak.remindme.core.model.WidgetKind
import com.ak.remindme.core.model.WidgetThemeMode
import com.ak.remindme.data.ReminderRepository
import com.ak.remindme.ui.theme.AppPalettes
import com.ak.remindme.ui.theme.resolveWidgetColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

private val KEY_REMINDER_ID = ActionParameters.Key<Long>("reminder_id")

private val KEY_KIND = ActionParameters.Key<String>("widget_kind")
private val PENDING_ID = longPreferencesKey("confirm_reminder_id")
private val PENDING_AT = longPreferencesKey("confirm_reminder_at")
private const val CONFIRM_WINDOW_MS = 10_000L

private fun widgetForKind(kind: WidgetKind): GlanceAppWidget = when (kind) {
    WidgetKind.TODAY -> TodayRemindersWidget()
    WidgetKind.WEEK -> WeekRemindersWidget()
    WidgetKind.COMBINED -> CombinedWidget()
    WidgetKind.TIMER -> NextAlarmTimerWidget()
    WidgetKind.NOTE -> PinnedNoteWidget()
}

private fun strikeAction(reminderId: Long, kind: WidgetKind) = actionRunCallback<StrikeOffWidgetAction>(
    actionParametersOf(KEY_REMINDER_ID to reminderId, KEY_KIND to kind.name),
)

class StrikeOffWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val reminderId = parameters[KEY_REMINDER_ID] ?: return
        val kind = parameters[KEY_KIND]?.let(WidgetKind::valueOf) ?: return
        val now = System.currentTimeMillis()
        var confirmed = false
        updateAppWidgetState(context, glanceId) { prefs ->
            confirmed = prefs[PENDING_ID] == reminderId && now - (prefs[PENDING_AT] ?: 0L) <= CONFIRM_WINDOW_MS
            if (confirmed) {
                prefs.remove(PENDING_ID)
            } else {
                prefs[PENDING_ID] = reminderId
                prefs[PENDING_AT] = now
            }
        }
        if (confirmed) {
            ReminderRepository(context).modify(reminderId) { markReminderDoneEarly(it, now) }
            AppEffects.onUserChange(context)
        }
        widgetForKind(kind).update(context, glanceId)
    }
}

private fun isSystemDark(context: Context): Boolean =
    (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

private fun receiverClassForKind(kind: WidgetKind): Class<out GlanceAppWidgetReceiver> = when (kind) {
    WidgetKind.TODAY -> TodayRemindersWidgetReceiver::class.java
    WidgetKind.WEEK -> WeekRemindersWidgetReceiver::class.java
    WidgetKind.COMBINED -> CombinedWidgetReceiver::class.java
    WidgetKind.TIMER -> NextAlarmTimerWidgetReceiver::class.java
    WidgetKind.NOTE -> PinnedNoteWidgetReceiver::class.java
}

abstract class BaseRemindMeGlanceWidget(private val kind: WidgetKind) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val saved = WidgetInstanceStore.savedConfig(context, appWidgetId)
        val store = AppStore(context)
        val initial = store.data.first()
        provideContent {
            val data by store.data.collectAsState(initial)
            val state = currentState<Preferences>()
            val now = System.currentTimeMillis()
            val pendingId = state[PENDING_ID]?.takeIf { now - (state[PENDING_AT] ?: 0L) <= CONFIRM_WINDOW_MS }
            val config = WidgetInstanceStore.resolve(saved, data.widgets, appWidgetId, kind)
            val settings = data.settings
            val reminders = data.reminders
            val notes = data.notes.filter { it.trashedAt == null && !it.archived }
            val sysDark = isSystemDark(context)
            val appScheme = AppPalettes.colorScheme(settings.colorSeed, sysDark, settings.darkSurface)
            val colors = resolveWidgetColors(config.color, config.themeMode, appScheme, sysDark)
            val bgBitmap = WidgetShapeRenderer.renderBackgroundBitmap(
                shape = config.shape,
                design = config.design,
                themeMode = config.themeMode,
                colors = colors,
                widthPx = if (config.wide) 760 else 480,
                heightPx = 320,
            )
            val fgColor = if (config.design == WidgetDesign.EXPRESSIVE && config.themeMode != WidgetThemeMode.AMOLED) {
                colors.onPrimaryContainer
            } else {
                colors.onSurface
            }
            val headerFg = if (config.design == WidgetDesign.SPLIT) colors.onPrimary else fgColor
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(bgBitmap))
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(14.dp),
            ) {
                when (kind) {
                    WidgetKind.TODAY -> RemindersWidgetBody(
                        title = "Today's Reminders",
                        entries = getTodaysReminders(reminders, now).take(4),
                        headerFg = ColorProvider(headerFg),
                        fg = ColorProvider(fgColor),
                        muted = ColorProvider(colors.onMuted),
                        accent = ColorProvider(colors.primary),
                        isToday = true,
                        now = now,
                        kind = kind,
                        pendingId = pendingId,
                    )
                    WidgetKind.WEEK -> RemindersWidgetBody(
                        title = "This Week",
                        entries = getThisWeeksReminders(reminders, now).take(4),
                        headerFg = ColorProvider(headerFg),
                        fg = ColorProvider(fgColor),
                        muted = ColorProvider(colors.onMuted),
                        accent = ColorProvider(colors.primary),
                        isToday = false,
                        now = now,
                        kind = kind,
                        pendingId = pendingId,
                    )
                    WidgetKind.COMBINED -> CombinedWidgetBody(
                        entries = getThisWeeksReminders(reminders, now).take(3),
                        notes = notes.take(2),
                        headerFg = ColorProvider(headerFg),
                        fg = ColorProvider(fgColor),
                        muted = ColorProvider(colors.onMuted),
                        accent = ColorProvider(colors.primary),
                        now = now,
                        pendingId = pendingId,
                    )
                    WidgetKind.TIMER -> TimerWidgetBody(
                        context = context,
                        entry = getNextFutureReminder(reminders, now),
                        now = now,
                        fg = ColorProvider(fgColor),
                        muted = ColorProvider(colors.onMuted),
                        accentArgb = colors.primary.toArgb(),
                        accent = ColorProvider(colors.primary),
                    )
                    WidgetKind.NOTE -> PinnedNoteWidgetBody(
                        config = config,
                        notes = notes,
                        headerFg = ColorProvider(headerFg),
                        fg = ColorProvider(fgColor),
                        muted = ColorProvider(colors.onMuted),
                    )
                }
            }
        }
    }
}

@Composable
private fun RemindersWidgetBody(
    title: String,
    entries: List<com.ak.remindme.core.logic.TriggerEntry>,
    headerFg: ColorProvider,
    fg: ColorProvider,
    muted: ColorProvider,
    accent: ColorProvider,
    isToday: Boolean,
    now: Long,
    kind: WidgetKind,
    pendingId: Long?,
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Text(text = title, style = TextStyle(color = headerFg, fontWeight = FontWeight.Bold, fontSize = 14.sp))
        Spacer(modifier = GlanceModifier.height(6.dp))
        if (entries.isEmpty()) {
            Text(
                text = if (isToday) "No alarms left today" else "No upcoming alarms",
                style = TextStyle(color = muted, fontSize = 12.sp),
            )
        } else {
            entries.forEach { entry ->
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clickable(strikeAction(entry.reminder.id, kind)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "○", style = TextStyle(color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp))
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = if (entry.reminder.id == pendingId) "Tap again to complete" else entry.reminder.title,
                        style = TextStyle(color = fg, fontWeight = FontWeight.Medium, fontSize = 12.sp),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                    )
                    Spacer(modifier = GlanceModifier.width(4.dp))
                    Text(
                        text = if (isToday) formatTimeMillis(entry.triggerAt) else formatDayShort(entry.triggerAt, now),
                        style = TextStyle(color = muted, fontSize = 10.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CombinedWidgetBody(
    entries: List<com.ak.remindme.core.logic.TriggerEntry>,
    notes: List<com.ak.remindme.core.model.Note>,
    headerFg: ColorProvider,
    fg: ColorProvider,
    muted: ColorProvider,
    accent: ColorProvider,
    now: Long,
    pendingId: Long?,
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Text(text = "Reminders & Notes", style = TextStyle(color = headerFg, fontWeight = FontWeight.Bold, fontSize = 14.sp))
        Spacer(modifier = GlanceModifier.height(6.dp))
        Row(modifier = GlanceModifier.fillMaxSize()) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                if (entries.isEmpty()) {
                    Text(text = "All clear", style = TextStyle(color = muted, fontSize = 11.sp))
                } else {
                    entries.forEach { entry ->
                        Text(
                            text = if (entry.reminder.id == pendingId) {
                                "Tap again to complete"
                            } else {
                                "○ ${entry.reminder.title} · ${formatDayShort(entry.triggerAt, now)}"
                            },
                            style = TextStyle(color = fg, fontSize = 11.sp),
                            maxLines = 1,
                            modifier = GlanceModifier
                                .padding(vertical = 2.dp)
                                .clickable(strikeAction(entry.reminder.id, WidgetKind.COMBINED)),
                        )
                    }
                }
            }
            Spacer(modifier = GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                notes.forEach { note ->
                    val isLocked = note.locked || note.lockedEnvelope != null
                    Text(
                        text = if (isLocked) "🔒 ${note.title.ifBlank { "Encrypted note" }}" else note.title.ifBlank { "Untitled" },
                        style = TextStyle(color = accent, fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        maxLines = 1,
                    )
                    if (!isLocked) {
                        note.blocks.firstOrNull { it.type != NoteBlockType.DIVIDER && it.type != NoteBlockType.SKETCH && it.text.isNotBlank() }?.let {
                            Text(text = it.text, style = TextStyle(color = muted, fontSize = 10.sp), maxLines = 1)
                        }
                    }
                    Spacer(modifier = GlanceModifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun TimerWidgetBody(
    context: Context,
    entry: com.ak.remindme.core.logic.TriggerEntry?,
    now: Long,
    fg: ColorProvider,
    muted: ColorProvider,
    accentArgb: Int,
    accent: ColorProvider,
) {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "Next Alarm", style = TextStyle(color = muted, fontSize = 11.sp, fontWeight = FontWeight.Medium))
        Spacer(modifier = GlanceModifier.height(4.dp))
        if (entry == null) {
            Text(text = "--:--", style = TextStyle(color = accent, fontSize = 26.sp, fontWeight = FontWeight.Bold))
            Text(text = "No alarm set", style = TextStyle(color = muted, fontSize = 11.sp))
        } else {
            val remainingMs = (entry.triggerAt - now).coerceAtLeast(0L)
            if (remainingMs > AppConstants.MS_DAY) {
                Text(
                    text = formatTimerDaysHours(remainingMs),
                    style = TextStyle(color = accent, fontSize = 28.sp, fontWeight = FontWeight.Bold),
                )
            } else {
                val rv = RemoteViews(context.packageName, R.layout.widget_timer_chronometer).apply {
                    val targetBase = SystemClock.elapsedRealtime() + remainingMs
                    setChronometer(R.id.widget_countdown_chronometer, targetBase, null, true)
                    setChronometerCountDown(R.id.widget_countdown_chronometer, true)
                    setTextColor(R.id.widget_countdown_chronometer, accentArgb)
                }
                AndroidRemoteViews(remoteViews = rv)
            }
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = entry.reminder.title,
                style = TextStyle(color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Text(
                text = "${formatDayShort(entry.triggerAt, now)} · ${formatTimeMillis(entry.triggerAt)}",
                style = TextStyle(color = muted, fontSize = 10.sp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PinnedNoteWidgetBody(
    config: HomeWidgetConfig,
    notes: List<com.ak.remindme.core.model.Note>,
    headerFg: ColorProvider,
    fg: ColorProvider,
    muted: ColorProvider,
) {
    val note = (config.noteId?.let { id -> notes.firstOrNull { it.id == id } }) ?: notes.firstOrNull()
    Column(modifier = GlanceModifier.fillMaxSize()) {
        if (note == null) {
            Text(text = "Pinned Note", style = TextStyle(color = headerFg, fontWeight = FontWeight.Bold, fontSize = 14.sp))
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(text = "Create a note to pin it here", style = TextStyle(color = muted, fontSize = 12.sp))
        } else {
            val isLocked = note.locked || note.lockedEnvelope != null
            Text(
                text = if (isLocked) "🔒 ${note.title.ifBlank { "Encrypted note" }}" else note.title.ifBlank { "Untitled note" },
                style = TextStyle(color = headerFg, fontWeight = FontWeight.Bold, fontSize = 14.sp),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            if (isLocked) {
                Text(text = "Password protected", style = TextStyle(color = muted, fontSize = 12.sp))
            } else {
                note.blocks
                    .filter { it.type != NoteBlockType.DIVIDER && it.type != NoteBlockType.SKETCH }
                    .take(4)
                    .forEach { block ->
                        val prefix = if (block.type == NoteBlockType.CHECKBOX) {
                            if (block.checked == true) "☑ " else "☐ "
                        } else {
                            ""
                        }
                        Text(
                            text = "$prefix${block.text}",
                            style = TextStyle(color = fg, fontSize = 12.sp),
                            maxLines = 1,
                        )
                    }
            }
        }
    }
}

class TodayRemindersWidget : BaseRemindMeGlanceWidget(WidgetKind.TODAY)
class WeekRemindersWidget : BaseRemindMeGlanceWidget(WidgetKind.WEEK)
class CombinedWidget : BaseRemindMeGlanceWidget(WidgetKind.COMBINED)
class NextAlarmTimerWidget : BaseRemindMeGlanceWidget(WidgetKind.TIMER)
class PinnedNoteWidget : BaseRemindMeGlanceWidget(WidgetKind.NOTE)

abstract class RemindMeWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            WidgetInstanceStore.delete(context.applicationContext, appWidgetIds)
        }
    }
}

class TodayRemindersWidgetReceiver : RemindMeWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayRemindersWidget()
}

class WeekRemindersWidgetReceiver : RemindMeWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekRemindersWidget()
}

class CombinedWidgetReceiver : RemindMeWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CombinedWidget()
}

class NextAlarmTimerWidgetReceiver : RemindMeWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextAlarmTimerWidget()
}

class PinnedNoteWidgetReceiver : RemindMeWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PinnedNoteWidget()
}

class WidgetPinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val kindName = intent.getStringExtra(EXTRA_WIDGET_KIND) ?: return
        val kind = runCatching { WidgetKind.valueOf(kindName) }.getOrNull() ?: return
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val cfg = WidgetInstanceStore.consumePendingPinConfig(context, kind)
                    ?: HomeWidgetConfig(id = "pin-$appWidgetId", kind = kind)
                WidgetInstanceStore.saveConfig(context, appWidgetId, cfg)
                WidgetRefreshHelper.refreshAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_KIND = "extra_widget_kind"
    }
}

class WidgetUpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        WidgetRefreshHelper.refreshAll(applicationContext)
        return Result.success()
    }
}

object WidgetRefreshHelper {
    private const val WORK_NAME = "remindme_widget_periodic_refresh"

    suspend fun refreshAll(context: Context) {
        runCatching { TodayRemindersWidget().updateAll(context) }
        runCatching { WeekRemindersWidget().updateAll(context) }
        runCatching { CombinedWidget().updateAll(context) }
        runCatching { NextAlarmTimerWidget().updateAll(context) }
        runCatching { PinnedNoteWidget().updateAll(context) }
    }

    fun enqueuePeriodicRefresh(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun requestPin(context: Context, config: HomeWidgetConfig): Boolean {
        val awm = AppWidgetManager.getInstance(context)
        if (!awm.isRequestPinAppWidgetSupported) return false
        CoroutineScope(Dispatchers.IO).launch {
            WidgetInstanceStore.savePendingPinConfig(context, config)
        }
        val provider = ComponentName(context, receiverClassForKind(config.kind))
        val callbackIntent = Intent(context, WidgetPinReceiver::class.java).apply {
            putExtra(WidgetPinReceiver.EXTRA_WIDGET_KIND, config.kind.name)
        }
        val pendingCallback = PendingIntent.getBroadcast(
            context,
            config.kind.ordinal + 500,
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        return awm.requestPinAppWidget(provider, null, pendingCallback)
    }
}
