package com.sharann.countdown.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sharann.countdown.domain.Countdown
import com.sharann.countdown.repository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

data class HomeState(
    val items: List<Countdown> = emptyList(),
    val now: Long = System.currentTimeMillis(),
    val pinnedOnly: Boolean = false,
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val pinnedOnly = MutableStateFlow(false)

    /** Aligned to the wall-clock second so digits change on time and don't drift. */
    private val ticker = flow {
        while (true) {
            val now = System.currentTimeMillis()
            emit(now)
            delay(1_000 - now % 1_000)
        }
    }

    val state = combine(app.repository.countdowns, ticker, pinnedOnly) { items, now, pinned ->
        HomeState(if (pinned) items.filter { it.pinned } else items, now, pinned)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun setPinnedOnly(value: Boolean) { pinnedOnly.value = value }
}
