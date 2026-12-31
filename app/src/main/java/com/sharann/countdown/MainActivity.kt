package com.sharann.countdown

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.sharann.countdown.shortcuts.Shortcuts
import com.sharann.countdown.ui.CountdownTheme
import com.sharann.countdown.ui.EditorSheet
import com.sharann.countdown.ui.HomeScreen
import com.sharann.countdown.ui.HomeViewModel
import com.sharann.countdown.widget.WidgetUpdater
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val home: HomeViewModel by viewModels()
    private var link by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) link = intent.data

        setContent {
            CountdownTheme {
                val state by home.state.collectAsStateWithLifecycle()
                var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
                var askExact by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(link) {
                    val uri = link ?: return@LaunchedEffect
                    when (uri.host) {
                        "new" -> editorId = 0L
                        "goal" -> editorId = uri.lastPathSegment?.toLongOrNull()
                        "pinned" -> { editorId = null; home.setPinnedOnly(true) }
                    }
                    link = null
                }

                HomeScreen(state, home::setPinnedOnly, onNew = { editorId = 0L }, onOpen = { editorId = it })
                editorId?.let { id ->
                    EditorSheet(id, onClose = {
                        editorId = null
                        val prefs = getSharedPreferences("ui", MODE_PRIVATE)
                        if (needsExactAlarmAccess() && !prefs.getBoolean("asked_exact", false)) {
                            prefs.edit().putBoolean("asked_exact", true).apply()
                            askExact = true
                        }
                    })
                }
                if (askExact) AlertDialog(
                    onDismissRequest = { askExact = false },
                    title = { Text("Keep widgets on time") },
                    text = { Text("Allow \"Alarms & reminders\" so widgets roll over exactly at day and target boundaries.") },
                    confirmButton = {
                        TextButton({
                            askExact = false
                            if (Build.VERSION.SDK_INT >= 31) startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")),
                            )
                        }) { Text("Allow") }
                    },
                    dismissButton = { TextButton({ askExact = false }) { Text("Not now") } },
                )
            }
        }
    }

    private fun needsExactAlarmAccess() = Build.VERSION.SDK_INT >= 31 &&
        WidgetUpdater.hasWidgets(this) &&
        !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        link = intent.data
    }

    /** Catches up after expired goals or a newly granted alarm permission. */
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            Shortcuts.publish(this@MainActivity, repository.countdowns.first())
            WidgetUpdater.refreshAll(this@MainActivity)
        }
    }
}
