package com.sharann.countdown.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sharann.countdown.domain.Countdown
import com.sharann.countdown.domain.TimeEngine
import java.text.DateFormat
import java.util.Date

fun formatDate(millis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

@Composable
fun HomeScreen(state: HomeState, onPinnedOnly: (Boolean) -> Unit, onNew: () -> Unit, onOpen: (Long) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.surface,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNew,
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("New Goal") },
                containerColor = Color(0xFF4E8FF8),
                contentColor = Color(0xFF001A40),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Countdown", style = MaterialTheme.typography.headlineLarge)
                        val active = state.items.count { it.targetAt > state.now }
                        Text("$active active countdowns", color = colors.onSurfaceVariant)
                    }
                    FilterChip(
                        selected = state.pinnedOnly,
                        onClick = { onPinnedOnly(!state.pinnedOnly) },
                        label = { Text("Pinned") },
                    )
                }
            }
            if (state.items.isEmpty()) item {
                Text(if (state.pinnedOnly) "No pinned goals yet." else "No countdowns yet. Tap New Goal.")
            }
            items(state.items, key = { it.id }) { CountdownCard(it, state.now) { onOpen(it.id) } }
        }
    }
}

@Composable
private fun CountdownCard(item: Countdown, now: Long, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val accent = Color(item.accent.argb)
    val progress = TimeEngine.progress(item.createdAt, item.targetAt, now)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleLarge)
                    Text(formatDate(item.targetAt), color = colors.onSurfaceVariant)
                }
                if (item.pinned) Icon(Icons.Default.Star, "Pinned", tint = accent)
                Text("${(progress * 100).toInt()}%", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelSmall)
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = accent,
                trackColor = colors.surfaceContainerHighest,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            if (item.targetAt <= now) {
                Text("Reached", color = accent, style = MaterialTheme.typography.headlineMedium)
            } else {
                Box(Modifier.fillMaxWidth().background(colors.surfaceContainerLow, RoundedCornerShape(16.dp)).padding(12.dp)) {
                    val segments = TimeEngine.breakdown(item.targetAt, now, item.units)
                    Row(Modifier.fillMaxWidth()) {
                        segments.forEachIndexed { index, segment ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    segment.text,
                                    style = TextStyle(fontFamily = Mono, fontSize = 24.sp, fontWeight = FontWeight.Bold),
                                    color = if (index == segments.lastIndex) accent else colors.onSurface,
                                )
                                Text(segment.type.label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
