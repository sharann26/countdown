package com.sharann.countdown.domain

data class DisplayUnits(
    val days: Boolean = true,
    val hours: Boolean = true,
    val minutes: Boolean = true,
    val seconds: Boolean = false,
) {
    val isEmpty get() = !days && !hours && !minutes && !seconds
}

enum class Accent(val argb: Long) { BLUE(0xFF4E8FF8), EMERALD(0xFF45DFA4), AMBER(0xFFF9BD22) }

data class Countdown(
    val id: Long = 0,
    val title: String,
    val targetAt: Long,
    val createdAt: Long,
    val accent: Accent = Accent.BLUE,
    val units: DisplayUnits = DisplayUnits(),
    val pinned: Boolean = false,
)
