package com.sharann.countdown.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.sharann.countdown.domain.TimeEngine
import com.sharann.countdown.repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object WidgetUpdater {
    fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return listOf(SmallWidgetReceiver::class.java, MediumWidgetReceiver::class.java, GoalListWidgetReceiver::class.java)
            .any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }

    /** Redraws every widget, then books one alarm for the earliest moment any of them goes stale. */
    suspend fun refreshAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val now = System.currentTimeMillis()
        var next: Long? = null
        listOf(SmallCountdownWidget(), MediumCountdownWidget()).forEach { widget ->
            manager.getGlanceIds(widget.javaClass).forEach { id ->
                updateAppWidgetState(context, id) { it[WidgetKeys.refreshedAt] = now }
                widget.update(context, id)

                val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
                val item = prefs[WidgetKeys.countdownId]?.let { context.repository.get(it) }
                val due = item?.let { TimeEngine.nextRefreshAt(it.targetAt, now, it.units) }
                if (due != null && (next == null || due < next!!)) next = due
            }
        }
        val list = GoalListWidget()
        manager.getGlanceIds(list.javaClass).forEach { id ->
            updateAppWidgetState(context, id) { it[WidgetKeys.refreshedAt] = now }
            list.update(context, id)
            context.repository.countdowns.first()
                .mapNotNull { TimeEngine.nextRefreshAt(it.targetAt, now, TimeEngine.compact(it.units)) }
                .minOrNull()
                ?.let { due -> next = minOf(due, next ?: due) }
        }
        schedule(context, next)
    }

    private fun schedule(context: Context, at: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context, 0, Intent(context, WidgetRefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (at == null) return alarms.cancel(pending)
        // RTC, not RTC_WAKEUP: a sleeping phone is not woken to redraw a screen nobody sees.
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) {
            alarms.setExact(AlarmManager.RTC, at, pending)
        } else {
            alarms.set(AlarmManager.RTC, at, pending)
        }
    }
}

/** Handles the alarm plus reboot, clock, time zone and app update events. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WidgetUpdater.refreshAll(context.applicationContext)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        fun request(context: Context) =
            context.sendBroadcast(Intent(context, WidgetRefreshReceiver::class.java))
    }
}
