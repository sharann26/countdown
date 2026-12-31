package com.sharann.countdown.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import com.sharann.countdown.R
import com.sharann.countdown.domain.Countdown
import com.sharann.countdown.domain.TimeEngine
import com.sharann.countdown.repository
import com.sharann.countdown.shortcuts.Shortcuts
import kotlinx.coroutines.flow.first

object WidgetKeys {
    val countdownId = longPreferencesKey("countdown_id")
    val refreshedAt = longPreferencesKey("refreshed_at")
}

/** One implementation, two sizes: each gets its own receiver and provider XML. */
abstract class CountdownWidget(private val wide: Boolean) : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = context.repository.countdowns.first()
        provideContent {
            val prefs = currentState<Preferences>()
            val countdownId = prefs[WidgetKeys.countdownId]
            prefs[WidgetKeys.refreshedAt] // Reading it makes each refresh recompose, which re-reads the clock.
            val flow = remember { context.repository.countdowns }
            val all by flow.collectAsState(initial)
            GlanceTheme { Content(all.find { it.id == countdownId }) }
        }
    }

    @Composable
    private fun Content(item: Countdown?) {
        val context = LocalContext.current
        val uri = if (item == null) "countdown://new" else "countdown://goal/${item.id}"
        val base = GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground).cornerRadius(24.dp).padding(12.dp)
            .clickable(actionStartActivity(Shortcuts.deepLink(context, uri)))

        if (item == null) {
            Box(base, contentAlignment = Alignment.Center) { Label("Tap to add a countdown") }
            return
        }
        val now = System.currentTimeMillis()
        val progress = TimeEngine.progress(item.createdAt, item.targetAt, now)
        if (wide) {
            Row(base, verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Title(item.title)
                    Label("${(progress * 100).toInt()}% of time elapsed")
                }
                Spacer(GlanceModifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) { Time(item, now) }
            }
        } else {
            Column(base, horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    Image(ImageProvider(ring(context, progress, item.accent.argb.toInt())), "Progress", GlanceModifier.size(36.dp))
                }
                Time(item, now)
                Title(item.title)
            }
        }
    }

    @Composable
    private fun Time(item: Countdown, now: Long) {
        if (item.targetAt <= now) {
            Value("Reached", item)
        } else if (TimeEngine.canTick(item.units)) {
            val parts = TimeEngine.tickParts(item.targetAt, now, item.units)
            parts.days?.let { Value("${it}d", item) }
            LiveClock(parts.chronometerMillis, item)
        } else {
            // Without a Chronometer, seconds would be frozen, so they are left out.
            val units = item.units.copy(seconds = false)
            val shown = if (units.isEmpty) units.copy(minutes = true) else units
            Value(
                TimeEngine.breakdown(item.targetAt, now, shown).joinToString(" ") { it.text + it.type.short },
                item,
            )
        }
    }

    /** The launcher redraws this itself every second; our process does not run. */
    @Composable
    private fun LiveClock(millis: Long, item: Countdown) {
        val context = LocalContext.current
        val color = GlanceTheme.colors.onSurface.getColor(context).toArgb()
        val views = RemoteViews(context.packageName, R.layout.widget_chronometer).apply {
            setChronometerCountDown(R.id.chronometer, true)
            setChronometer(R.id.chronometer, SystemClock.elapsedRealtime() + millis, null, true)
            setTextColor(R.id.chronometer, color)
        }
        AndroidRemoteViews(views)
    }

    @Composable
    private fun Value(text: String, item: Countdown) = Text(
        text,
        style = TextStyle(
            color = ColorProvider(Color(item.accent.argb)), fontSize = 18.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        ),
        maxLines = 2,
    )

    @Composable
    private fun Title(text: String) = Text(
        text, maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium),
    )

    @Composable
    private fun Label(text: String) = Text(
        text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
    )

    /** Glance has no arc primitive, so the progress ring is drawn into a bitmap. */
    private fun ring(context: Context, progress: Float, color: Int): Bitmap {
        val size = (36 * context.resources.displayMetrics.density).toInt()
        val stroke = size * 0.12f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        val inset = stroke / 2
        Canvas(bitmap).apply {
            paint.color = (color and 0x00FFFFFF) or 0x40000000
            drawOval(inset, inset, size - inset, size - inset, paint)
            paint.color = color
            drawArc(inset, inset, size - inset, size - inset, -90f, 360f * progress, false, paint)
        }
        return bitmap
    }
}

class SmallCountdownWidget : CountdownWidget(wide = false)
class MediumCountdownWidget : CountdownWidget(wide = true)

abstract class BaseWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onUpdate(context: Context, manager: android.appwidget.AppWidgetManager, ids: IntArray) {
        super.onUpdate(context, manager, ids)
        WidgetRefreshReceiver.request(context)
    }
}

class SmallWidgetReceiver : BaseWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallCountdownWidget()
}

class MediumWidgetReceiver : BaseWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MediumCountdownWidget()
}
