package com.alvarotc.sleepnfc.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Display strings for the Activity tab. The UI is English, so the locale is fixed. */
object StatsFormat {
    private val day = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** `8h 05m`, `45m`, `0m`. Whole minutes, rounded down. */
    fun duration(millis: Long): String {
        val minutes = (millis.coerceAtLeast(0L) / 60_000L)
        val h = minutes / 60
        val m = minutes % 60
        return if (h == 0L) "${m}m" else "${h}h ${m.toString().padStart(2, '0')}m"
    }

    /** Time left, rounded up to the minute so a lock never shows `0m` while it is still on: `1h 12m`, `1m`. */
    fun remaining(millis: Long): String = duration((millis.coerceAtLeast(0L) + 59_999L) / 60_000L * 60_000L)

    /** `23:40`. */
    fun clock(millis: Long, zone: ZoneId): String = Instant.ofEpochMilli(millis).atZone(zone).format(this.clock)

    fun streak(days: Int): String = if (days == 1) "1 day" else "$days days"

    fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(day)
    }

    /** `22:10–07:45`; a null [endMillis] is the lock still on. */
    fun timeRange(startMillis: Long, endMillis: Long?, zone: ZoneId): String {
        fun t(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(clock)
        return "${t(startMillis)}–${endMillis?.let(::t) ?: "now"}"
    }
}
