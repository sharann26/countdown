package com.sharann.countdown

import com.sharann.countdown.domain.DisplayUnits
import com.sharann.countdown.domain.TimeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeEngineTest {
    private val day = 86_400_000L
    private val hour = 3_600_000L
    private val min = 60_000L
    private val all = DisplayUnits(seconds = true)
    private fun values(left: Long, u: DisplayUnits) = TimeEngine.breakdown(left, 0, u).map { it.value }

    @Test fun splitsAllUnits() =
        assertEquals(listOf(2L, 3L, 4L, 5L), values(2 * day + 3 * hour + 4 * min + 5_000, all))

    @Test fun largestSelectedAbsorbsDays() =
        assertEquals(listOf(49L, 0L), values(2 * day + hour, DisplayUnits(days = false)))

    @Test fun roundsUpToSmallestUnit() =
        assertEquals(listOf(1L), values(5 * hour, DisplayUnits(hours = false, minutes = false)))

    @Test fun expiredIsZero() = assertEquals(listOf(0L, 0L, 0L, 0L), values(-day, all))

    @Test fun tickRemainderNeverStartsAtZero() {
        val parts = TimeEngine.tickParts(2 * day, 0, all)
        assertEquals(1L, parts.days)
        assertEquals(day, parts.chronometerMillis)
    }

    @Test fun tickingWidgetRefreshesAtDayBoundary() =
        assertEquals(5 * hour, TimeEngine.nextRefreshAt(2 * day + 5 * hour, 0, all))

    @Test fun staticWidgetRefreshesAtUnitBoundary() =
        assertEquals(30_000L, TimeEngine.nextRefreshAt(3 * min + 30_000, 0, DisplayUnits()))

    @Test fun noRefreshAfterTarget() = assertNull(TimeEngine.nextRefreshAt(0, 1, all))

    @Test fun compactKeepsTwoLargestUnits() {
        assertEquals(DisplayUnits(minutes = false), TimeEngine.compact(all))
        assertEquals(
            DisplayUnits(days = false, hours = false),
            TimeEngine.compact(DisplayUnits(days = false, hours = false, minutes = false, seconds = true)),
        )
    }

    @Test fun progressIsElapsedShare() = assertEquals(0.25f, TimeEngine.progress(0, 100, 25))
}
