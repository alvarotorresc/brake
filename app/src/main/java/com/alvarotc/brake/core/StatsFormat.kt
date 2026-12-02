package com.alvarotc.brake.core

import com.alvarotc.brake.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Display strings for the Activity tab. Dates follow the app language ([Locale.getDefault]); `h`/`m` are kept as the
 * same compact notation in every language. Words ("Today", "1 day") are [UiText].
 */
object StatsFormat {
    private fun day() = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    private fun dateTime() = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.getDefault())
    private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    /** `8h 05m`, `45m`, `0m`. Whole minutes, rounded down. */
    fun duration(millis: Long): String {
        val minutes = (millis.coerceAtLeast(0L) / 60_000L)
        val h = minutes / 60
        val m = minutes % 60
        return if (h == 0L) "${m}m" else "${h}h ${m.toString().padStart(2, '0')}m"
    }

    /** `2h`, `1h 12m`, `30m`: the nearest whole minute, for sentences rather than timers. */
    fun compact(millis: Long): String {
        val minutes = (millis.coerceAtLeast(0L) + 30_000L) / 60_000L
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0L -> "${m}m"
            m == 0L -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    /** `Thu 5 Mar, 14:20`. */
    fun dateTime(millis: Long, zone: ZoneId): String = Instant.ofEpochMilli(millis).atZone(zone).format(dateTime())

    /** Time left, rounded up to the minute so a lock never shows `0m` while it is still on: `1h 12m`, `1m`. */
    fun remaining(millis: Long): String = duration((millis.coerceAtLeast(0L) + 59_999L) / 60_000L * 60_000L)

    /** `23:40`. */
    fun clock(millis: Long, zone: ZoneId): String = Instant.ofEpochMilli(millis).atZone(zone).format(this.clock)

    /** When a timed lock ends: `23:40` today, `Thu 5 Mar, 14:20` on another day. */
    fun until(endMillis: Long, nowMillis: Long, zone: ZoneId): UiText {
        val end = Instant.ofEpochMilli(endMillis).atZone(zone)
        val sameDay = end.toLocalDate() == Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return if (sameDay) untilClock(endMillis, zone) else uiText(R.string.fmt_until_date, dateTime(endMillis, zone))
    }

    /** `at 23:40` once a "until" sentence needs it: the preposition belongs to the language. */
    fun untilClock(millis: Long, zone: ZoneId): UiText = uiText(R.string.fmt_until_clock, clock(millis, zone))

    fun streak(days: Int): UiText = uiPlural(R.plurals.fmt_days, days, days)

    fun dayLabel(date: LocalDate, today: LocalDate): UiText = when (date) {
        today -> uiText(R.string.fmt_today)
        today.minusDays(1) -> uiText(R.string.fmt_yesterday)
        else -> uiRaw(date.format(day()))
    }

    /** `22:10–07:45`; a null [endMillis] is the lock still on. */
    fun timeRange(startMillis: Long, endMillis: Long?, zone: ZoneId): UiText {
        fun t(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(clock)
        return if (endMillis == null) uiText(R.string.fmt_range_ongoing, t(startMillis))
        else uiRaw("${t(startMillis)}–${t(endMillis)}")
    }
}
