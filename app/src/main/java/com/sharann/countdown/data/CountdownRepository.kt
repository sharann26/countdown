package com.sharann.countdown.data

import com.sharann.countdown.domain.Countdown
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Single write path: every change also refreshes shortcuts and widgets. */
class CountdownRepository(
    private val dao: CountdownDao,
    private val onChanged: suspend (List<Countdown>) -> Unit,
) {
    val countdowns = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    fun observe(id: Long) = dao.observe(id).map { it?.toModel() }

    suspend fun get(id: Long) = dao.get(id)?.toModel()

    suspend fun save(countdown: Countdown) {
        dao.upsert(countdown.toEntity())
        onChanged(countdowns.first())
    }

    suspend fun delete(id: Long) {
        dao.delete(id)
        onChanged(countdowns.first())
    }
}
