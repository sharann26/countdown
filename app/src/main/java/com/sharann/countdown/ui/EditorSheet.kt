@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.sharann.countdown.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sharann.countdown.domain.Accent
import com.sharann.countdown.domain.DisplayUnits
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun EditorSheet(id: Long, onClose: () -> Unit, vm: EditorViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val close = { vm.close(); onClose() }
    LaunchedEffect(id) {
        vm.open(id) // Resets state before we collect, so a stale done=true can't close this sheet.
        vm.state.first { it.done }
        close()
    }

    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        if (!state.loading) EditorForm(state, vm, close)
    }
}

@Composable
private fun EditorForm(state: EditorState, vm: EditorViewModel, close: () -> Unit) {
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.id == 0L) "New Countdown" else "Edit Countdown",
                Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium,
            )
            TextButton(onClick = close) { Text("Close") }
        }
        OutlinedTextField(
            value = state.title,
            onValueChange = { text -> vm.edit { it.copy(title = text.take(40)) } },
            label = { Text("Goal Name") },
            placeholder = { Text("e.g., Europe Trip") },
            supportingText = { Text("Displayed on cards and home screen widgets") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Text("Target Date & Time", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton({ pickDate = true }, Modifier.weight(1f)) {
                Text(state.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
            }
            OutlinedButton({ pickTime = true }, Modifier.weight(1f)) {
                Text(state.time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)))
            }
        }
        if (state.targetAt <= System.currentTimeMillis()) {
            Text("Pick a future date and time.", color = MaterialTheme.colorScheme.error)
        }

        Text("Accent Color", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Accent.entries.forEach { accent ->
                val selected = accent == state.accent
                FilterChip(
                    selected = selected,
                    onClick = { vm.edit { it.copy(accent = accent) } },
                    label = { Text(accent.name.lowercase().replaceFirstChar(Char::uppercase)) },
                    leadingIcon = if (selected) ({ Icon(Icons.Default.Check, null) }) else null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(accent.argb).copy(alpha = 0.25f),
                        selectedContainerColor = Color(accent.argb),
                        selectedLabelColor = Color(0xFF101114),
                        selectedLeadingIconColor = Color(0xFF101114),
                    ),
                )
            }
        }

        Text("Display Units", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val u = state.units
            fun update(next: DisplayUnits) = vm.edit { it.copy(units = next) }
            UnitChip("Days", u.days) { update(u.copy(days = !u.days)) }
            UnitChip("Hours", u.hours) { update(u.copy(hours = !u.hours)) }
            UnitChip("Minutes", u.minutes) { update(u.copy(minutes = !u.minutes)) }
            UnitChip("Seconds", u.seconds) { update(u.copy(seconds = !u.seconds)) }
        }
        if (state.units.isEmpty) Text("Select at least one unit.", color = MaterialTheme.colorScheme.error)
        if (state.units.seconds && !(state.units.hours && state.units.minutes)) {
            Text(
                "Widgets show live seconds only when Hours and Minutes are on too.",
                style = MaterialTheme.typography.labelMedium,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Pin to app shortcuts", Modifier.weight(1f))
            Switch(state.pinned, { on -> vm.edit { it.copy(pinned = on) } })
        }
        Button(vm::save, Modifier.fillMaxWidth(), enabled = state.canSave) { Text("Save Countdown") }
        if (state.id != 0L) TextButton(vm::delete, Modifier.fillMaxWidth()) { Text("Delete") }
    }

    if (pickDate) {
        // Material's DatePicker works in UTC midnight, so convert with UTC in both directions.
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = state.date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton({
                    picker.selectedDateMillis?.let { ms ->
                        val date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        vm.edit { it.copy(date = date) }
                    }
                    pickDate = false
                }) { Text("OK") }
            },
        ) { DatePicker(picker) }
    }
    if (pickTime) {
        val picker = rememberTimePickerState(state.time.hour, state.time.minute)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton({
                    vm.edit { it.copy(time = java.time.LocalTime.of(picker.hour, picker.minute)) }
                    pickTime = false
                }) { Text("OK") }
            },
            text = { TimePicker(picker) },
        )
    }
}

@Composable
private fun UnitChip(label: String, selected: Boolean, onClick: () -> Unit) = FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label) },
    leadingIcon = if (selected) ({ Icon(Icons.Default.Check, null) }) else null,
)
