package com.sharann.countdown.widget

import android.content.Context
import com.sharann.countdown.domain.TimeSegment
import android.util.TypedValue
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.Dp
import androidx.glance.layout.height
import androidx.glance.layout.fillMaxWidth
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.LocalSize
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

/** Colours from the mockup. Widgets are always dark, as designed. */
private object Palette {
    val card = ColorProvider(Color(0xF21D2026))
    val tile = ColorProvider(Color(0xFF191C22))
    val track = ColorProvider(Color(0xFF32353C))
    val text = ColorProvider(Color(0xFFE1E2EB))
    val muted = ColorProvider(Color(0xFFC2C6D5))
    val blue = ColorProvider(Color(0xFF4E8FF8))
    val onBlue = ColorProvider(Color(0xFF001A40))
}

private fun accent(item: Countdown) = ColorProvider(Color(item.accent.argb))

private fun style(size: Int, color: ColorProvider = Palette.text, bold: Boolean = false) = TextStyle(
    color = color, fontSize = size.sp, textAlign = TextAlign.Center,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
)

/** Fills the cell invisibly and centres a card, so tall launcher grids don't stretch the design. */
@Composable
private fun Card(height: Dp, uri: String, content: @Composable () -> Unit) {
    val context = LocalContext.current
    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            GlanceModifier.fillMaxWidth().height(height).appWidgetBackground()
                .background(Palette.card).cornerRadius(24.dp).padding(12.dp)
                .clickable(actionStartActivity(Shortcuts.deepLink(context, uri))),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

/**
 * The launcher redraws this itself every second; our process does not run.
 * It needs an explicit size, otherwise it swallows its siblings or gets clipped.
 */
@Composable
private fun LiveClock(millis: Long, width: Dp, textSp: Float) {
    val views = RemoteViews(LocalContext.current.packageName, R.layout.widget_chronometer).apply {
        setChronometerCountDown(R.id.chronometer, true)
        setChronometer(R.id.chronometer, SystemClock.elapsedRealtime() + millis, null, true)
        setTextViewTextSize(R.id.chronometer, TypedValue.COMPLEX_UNIT_SP, textSp)
    }
    AndroidRemoteViews(views, GlanceModifier.width(width).height((textSp * 1.6f).dp))
}

/** Static text for the selected units. Seconds are left out because they would be frozen. */
private fun staticSegments(item: Countdown, now: Long): List<TimeSegment> {
    val units = item.units.copy(seconds = false)
    return TimeEngine.breakdown(item.targetAt, now, if (units.isEmpty) units.copy(minutes = true) else units)
}

/** One implementation, two sizes: each gets its own receiver and provider XML. */
abstract class CountdownWidget(private val wide: Boolean) : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = context.repository.countdowns.first()
        provideContent {
            val prefs = currentState<Preferences>()
            val countdownId = prefs[WidgetKeys.countdownId]
            prefs[WidgetKeys.refreshedAt] // Reading it makes each refresh recompose, which re-reads the clock.
            val flow = remember { context.repository.countdowns }
            val all by flow.collectAsState(initial)
            val item = all.find { it.id == countdownId }
            when {
                item == null -> Card(min(LocalSize.current.height, 140.dp), "countdown://new") {
                    Text("Tap to add a countdown", style = style(12, Palette.muted))
                }
                wide -> Medium(item)
                else -> Small(item)
            }
        }
    }

    @Composable
    private fun Small(item: Countdown) {
        val context = LocalContext.current
        val size = LocalSize.current
        val height = min(size.height, (size.width * 1.35f).coerceAtLeast(160.dp))
        val now = System.currentTimeMillis()
        val reached = item.targetAt <= now
        val tick = !reached && TimeEngine.canTick(item.units)
        val parts = TimeEngine.tickParts(item.targetAt, now, item.units)
        val segments = staticSegments(item, now)
        val progress = TimeEngine.progress(item.createdAt, item.targetAt, now)

        // Centre of the ring: the largest unit. Below it: whatever is left.
        val (value, caption) = when {
            reached -> "\u2713" to "Reached"
            tick -> parts.days?.let { it.toString() to "Days left" }
                ?: ("${(progress * 100).toInt()}%" to "Elapsed")
            else -> segments.first().let { it.text to "${it.type.label} left" }
        }
        val rest = if (tick || reached) "" else segments.drop(1).joinToString(" ") { it.text + it.type.short }
        val ringSize = (height - if (tick || rest.isNotEmpty()) 72.dp else 52.dp).coerceIn(0.dp, 96.dp)

        Card(height, "countdown://goal/${item.id}") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    // Too short for a ring: keep the numbers and drop the decoration.
                    if (ringSize >= 64.dp) Image(
                        ImageProvider(ring(context, ringSize, progress, item.accent.argb.toInt())),
                        "Progress", GlanceModifier.size(ringSize),
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(value, style = style(24, bold = true), maxLines = 1)
                        Text(caption, style = style(10, Palette.muted), maxLines = 1)
                    }
                }
                if (tick) LiveClock(parts.chronometerMillis, size.width - 24.dp, 17f)
                if (rest.isNotEmpty()) Text(rest, style = style(14, accent(item), bold = true))
                Text(item.title, style = style(14), maxLines = 1)
            }
        }
    }

    @Composable
    private fun Medium(item: Countdown) {
        val size = LocalSize.current
        val sideBySide = size.width >= 260.dp
        val now = System.currentTimeMillis()
        val progress = TimeEngine.progress(item.createdAt, item.targetAt, now)

        Card(min(size.height, 150.dp), "countdown://goal/${item.id}") {
            if (sideBySide) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(GlanceModifier.defaultWeight()) { Summary(item, progress) }
                    Spacer(GlanceModifier.width(8.dp))
                    Tiles(item, now)
                }
            } else {
                Column(GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(GlanceModifier.fillMaxWidth()) { Summary(item, progress) }
                    Spacer(GlanceModifier.height(8.dp))
                    Tiles(item, now)
                }
            }
        }
    }

    @Composable
    private fun Summary(item: Countdown, progress: Float) {
        Text("\u25CF Goal", style = style(11, accent(item)))
        Text(item.title, style = style(16, bold = true).copy(textAlign = TextAlign.Start), maxLines = 2)
        Spacer(GlanceModifier.height(6.dp))
        LinearProgressIndicator(
            progress = progress,
            modifier = GlanceModifier.fillMaxWidth().height(6.dp),
            color = accent(item),
            backgroundColor = Palette.track,
        )
        Spacer(GlanceModifier.height(4.dp))
        Text("${(progress * 100).toInt()}% elapsed", style = style(11, accent(item)))
    }

    /**
     * One tile per unit, as in the mockup. A live Chronometer is a single view, so while it
     * ticks, hours to seconds share one wide tile.
     */
    @Composable
    private fun Tiles(item: Countdown, now: Long) {
        if (item.targetAt <= now) {
            Text("Reached", style = style(18, accent(item), bold = true))
            return
        }
        Row {
            if (TimeEngine.canTick(item.units)) {
                val parts = TimeEngine.tickParts(item.targetAt, now, item.units)
                parts.days?.let {
                    Tile(it.toString(), "DD", 44.dp)
                    Spacer(GlanceModifier.width(4.dp))
                }
                Column(
                    GlanceModifier.background(Palette.tile).cornerRadius(12.dp).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LiveClock(parts.chronometerMillis, 92.dp, 16f)
                    Text("Time left", style = style(10, Palette.muted))
                }
            } else {
                staticSegments(item, now).forEachIndexed { index, segment ->
                    if (index > 0) Spacer(GlanceModifier.width(4.dp))
                    Tile(segment.text, segment.type.short.uppercase().repeat(2), 36.dp)
                }
            }
        }
    }

    @Composable
    private fun Tile(value: String, label: String, width: Dp) = Column(
        GlanceModifier.width(width).background(Palette.tile).cornerRadius(12.dp).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(GlanceModifier.height(26.dp), contentAlignment = Alignment.Center) {
            Text(value, style = style(15, bold = true), maxLines = 1)
        }
        Text(label, style = style(10, Palette.muted))
    }
}

/** The mockup's 4x3 list. It shows all goals, so it needs no configuration. */
class GoalListWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = context.repository.countdowns.first()
        provideContent {
            currentState<Preferences>()[WidgetKeys.refreshedAt]
            val flow = remember { context.repository.countdowns }
            val all by flow.collectAsState(initial)
            GoalList(all)
        }
    }

    @Composable
    private fun GoalList(all: List<Countdown>) {
        val context = LocalContext.current
        val now = System.currentTimeMillis()
        val height = LocalSize.current.height
        val rows = ((height - 64.dp).value / 44).toInt().coerceIn(1, 5)
        val shown = all.filter { it.targetAt > now }.take(rows)

        Card(min(height, (64 + 44 * shown.size.coerceAtLeast(1)).dp), "countdown://home") {
            Column(GlanceModifier.fillMaxSize()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Active Goals", GlanceModifier.defaultWeight(), style(16, bold = true).copy(textAlign = TextAlign.Start))
                    Box(
                        GlanceModifier.size(32.dp).background(Palette.blue).cornerRadius(16.dp)
                            .clickable(actionStartActivity(Shortcuts.deepLink(context, "countdown://new"))),
                        contentAlignment = Alignment.Center,
                    ) { Text("+", style = style(18, Palette.onBlue, bold = true)) }
                }
                Spacer(GlanceModifier.height(4.dp))
                if (shown.isEmpty()) Text("No active goals", style = style(12, Palette.muted))
                shown.forEach { item ->
                    Box(GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
                        Row(
                            GlanceModifier.fillMaxWidth().background(Palette.tile).cornerRadius(16.dp)
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .clickable(actionStartActivity(Shortcuts.deepLink(context, "countdown://goal/${item.id}"))),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("\u25CF", style = style(12, accent(item)))
                            Spacer(GlanceModifier.width(8.dp))
                            Text(
                                item.title, GlanceModifier.defaultWeight(),
                                style(14).copy(textAlign = TextAlign.Start), maxLines = 1,
                            )
                            Text(
                                TimeEngine.breakdown(item.targetAt, now, TimeEngine.compact(item.units))
                                    .joinToString(" ") { it.text + it.type.short },
                                style = style(12, accent(item), bold = true),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Glance has no arc primitive, so the progress ring is drawn into a bitmap. */
private fun ring(context: Context, side: Dp, progress: Float, color: Int): Bitmap {
    val size = (side.value * context.resources.displayMetrics.density).toInt()
    val stroke = size * 0.075f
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
        if (progress >= 0.005f) drawArc(inset, inset, size - inset, size - inset, -90f, 360f * progress, false, paint)
    }
    return bitmap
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

class GoalListWidgetReceiver : BaseWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GoalListWidget()
}
