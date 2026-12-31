package com.sharann.countdown.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sharann.countdown.domain.Accent
import com.sharann.countdown.domain.Countdown
import com.sharann.countdown.domain.DisplayUnits
import com.sharann.countdown.repository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class EditorState(
    val id: Long = 0,
    val createdAt: Long = 0,
    val title: String = "",
    val date: LocalDate = LocalDate.now().plusDays(30),
    val time: LocalTime = LocalTime.of(9, 0),
    val accent: Accent = Accent.BLUE,
    val units: DisplayUnits = DisplayUnits(),
    val pinned: Boolean = false,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val done: Boolean = false,
) {
    val targetAt: Long get() = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val canSave get() = !loading && !saving && title.isNotBlank() && !units.isEmpty &&
        targetAt > System.currentTimeMillis()
}

class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = app.repository
    private val _state = MutableStateFlow(EditorState())
    val state = _state.asStateFlow()
    private var openId: Long? = null

    /** Safe to call again after rotation: the draft is kept. */
    fun open(id: Long) {
        if (openId == id) return
        openId = id
        _state.value = EditorState(loading = id != 0L)
        if (id == 0L) return
        viewModelScope.launch {
            val c = repository.get(id)
            if (c == null) {
                _state.update { it.copy(done = true) }
                return@launch
            }
            val local = java.time.Instant.ofEpochMilli(c.targetAt).atZone(ZoneId.systemDefault())
            _state.value = EditorState(
                c.id, c.createdAt, c.title, local.toLocalDate(), local.toLocalTime(),
                c.accent, c.units, c.pinned, loading = false,
            )
        }
    }

    fun edit(change: (EditorState) -> EditorState) = _state.update(change)

    fun close() { openId = null }

    fun save() {
        val s = state.value
        if (!s.canSave) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val createdAt = if (s.createdAt == 0L) System.currentTimeMillis() else s.createdAt
            repository.save(Countdown(s.id, s.title.trim(), s.targetAt, createdAt, s.accent, s.units, s.pinned))
            _state.update { it.copy(done = true) }
        }
    }

    fun delete() {
        viewModelScope.launch {
            repository.delete(state.value.id)
            _state.update { it.copy(done = true) }
        }
    }
}
