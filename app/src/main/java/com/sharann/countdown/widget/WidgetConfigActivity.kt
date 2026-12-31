package com.sharann.countdown.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.sharann.countdown.repository
import com.sharann.countdown.ui.CountdownTheme
import com.sharann.countdown.ui.formatDate
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val reply = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        setResult(RESULT_CANCELED, reply)

        setContent {
            CountdownTheme {
                val items by repository.countdowns.collectAsStateWithLifecycle(emptyList())
                Surface(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.safeDrawingPadding()) {
                        item {
                            Text(
                                if (items.isEmpty()) "Create a countdown in the app first." else "Choose a countdown",
                                Modifier.padding(16.dp), style = MaterialTheme.typography.headlineMedium,
                            )
                        }
                        items(items, key = { it.id }) { item ->
                            ListItem(
                                headlineContent = { Text(item.title) },
                                supportingContent = { Text(formatDate(item.targetAt)) },
                                modifier = Modifier.clickable { choose(widgetId, item.id, reply) },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun choose(widgetId: Int, countdownId: Long, reply: Intent) {
        lifecycleScope.launch {
            val id = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(widgetId)
            updateAppWidgetState(this@WidgetConfigActivity, id) { it[WidgetKeys.countdownId] = countdownId }
            WidgetUpdater.refreshAll(this@WidgetConfigActivity)
            setResult(RESULT_OK, reply)
            finish()
        }
    }
}
