package com.sharann.countdown.domain

enum class TimeUnitType(val millis: Long, val label: String, val short: String) {
    DAYS(86_400_000, "Days", "d"),
    HOURS(3_600_000, "Hrs", "h"),
    MINUTES(60_000, "Min", "m"),
    SECONDS(1_000, "Sec", "s"),
}

data class TimeSegment(val type: TimeUnitType, val value: Long) {
    val text: String
        get() = if (type == TimeUnitType.DAYS) value.toString() else value.toString().padStart(2, '0')
}

object TimeEngine {
    fun selected(units: DisplayUnits): List<TimeUnitType> = buildList {
        if (units.days) add(TimeUnitType.DAYS)
        if (units.hours) add(TimeUnitType.HOURS)
        if (units.minutes) add(TimeUnitType.MINUTES)
        if (units.seconds) add(TimeUnitType.SECONDS)
    }

    /**
     * The largest selected unit absorbs everything above it (Days off means 49 hours shows as 49).
     * The total is rounded UP to the smallest selected unit, so a Days-only countdown with
     * 5 hours left reads 1, not 0.
     */
    fun breakdown(targetAt: Long, now: Long, units: DisplayUnits): List<TimeSegment> {
        val types = selected(units)
        if (types.isEmpty()) return emptyList()
        val step = types.last().millis
        val remaining = (targetAt - now).coerceAtLeast(0)
        var rest = (remaining + step - 1) / step * step
        return types.map { type ->
            val value = rest / type.millis
            rest %= type.millis
            TimeSegment(type, value)
        }
    }

    /** Elapsed share of the time between creation and target. It is not goal completion. */
    fun progress(createdAt: Long, targetAt: Long, now: Long): Float {
        if (targetAt <= createdAt) return 1f
        return ((now - createdAt).toFloat() / (targetAt - createdAt)).coerceIn(0f, 1f)
    }

    /** The two largest of days, hours and minutes, for one-line rows. */
    fun compact(units: DisplayUnits): DisplayUnits {
        val keep = selected(units.copy(seconds = false)).take(2)
        return DisplayUnits(
            days = TimeUnitType.DAYS in keep,
            hours = TimeUnitType.HOURS in keep,
            minutes = TimeUnitType.MINUTES in keep || keep.isEmpty(),
        )
    }

    /** A Chronometer prints H:MM:SS, so it can only stand in for Hours + Minutes + Seconds. */
    fun canTick(units: DisplayUnits) = units.hours && units.minutes && units.seconds

    /** Static day count plus the remainder handed to the Chronometer, which is in (0, 24h]. */
    data class TickParts(val days: Long?, val chronometerMillis: Long)

    fun tickParts(targetAt: Long, now: Long, units: DisplayUnits): TickParts {
        val remaining = (targetAt - now).coerceAtLeast(0)
        if (!units.days) return TickParts(null, remaining)
        val day = TimeUnitType.DAYS.millis
        val days = (remaining - 1).coerceAtLeast(0) / day
        return TickParts(days, remaining - days * day)
    }

    /** When a widget's static text next becomes wrong, or null once the target has passed. */
    fun nextRefreshAt(targetAt: Long, now: Long, units: DisplayUnits): Long? {
        val remaining = targetAt - now
        if (remaining <= 0 || units.isEmpty) return null
        val step = when {
            canTick(units) -> if (units.days) TimeUnitType.DAYS.millis else return targetAt
            // Seconds cannot be drawn without a Chronometer, so never wake faster than 1/min.
            else -> selected(units).last().millis.coerceAtLeast(TimeUnitType.MINUTES.millis)
        }
        return targetAt - (remaining - 1) / step * step
    }
}
