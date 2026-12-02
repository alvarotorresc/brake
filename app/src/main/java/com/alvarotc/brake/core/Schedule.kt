package com.alvarotc.brake.core

import com.alvarotc.brake.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * A weekly lock window (D38). [days] are the days it starts on; minutes count from midnight.
 * An end before the start means the window runs past midnight and ends the next day.
 */
data class Schedule(val days: Set<DayOfWeek>, val startMinute: Int, val endMinute: Int) {
    val crossesMidnight: Boolean get() = endMinute < startMinute
}

object ScheduleRules {
    private const val DAY_MINUTES = 24 * 60

    fun isValid(s: Schedule): Boolean =
        s.days.isNotEmpty() && s.startMinute in 0 until DAY_MINUTES && s.endMinute in 0 until DAY_MINUTES && s.startMinute != s.endMinute

    /** First start strictly after [after] (epoch millis), or null for an invalid schedule. */
    fun nextStart(s: Schedule, after: Long, zone: ZoneId): Long? {
        if (!isValid(s)) return null
        var date = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        // Today plus a full week covers a schedule with a single day.
        repeat(8) {
            if (date.dayOfWeek in s.days) {
                val start = date.atTime(minuteOfDay(s.startMinute)).atZone(zone).toInstant().toEpochMilli()
                if (start > after) return start
            }
            date = date.plusDays(1)
        }
        return null
    }

    /** When the window that starts at [start] ends. */
    fun endOf(s: Schedule, start: Long, zone: ZoneId): Long {
        val date = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val endDate = if (s.crossesMidnight) date.plusDays(1) else date
        return endDate.atTime(minuteOfDay(s.endMinute)).atZone(zone).toInstant().toEpochMilli()
    }

    private fun minuteOfDay(m: Int): LocalTime = LocalTime.of(m / 60, m % 60)
}

/** Plain-text storage: `daysBitmask:start:end` (bit 0 = Monday). */
object ScheduleCodec {
    fun encode(s: Schedule?): String = s?.let {
        val mask = it.days.fold(0) { acc, d -> acc or (1 shl (d.value - 1)) }
        "$mask:${it.startMinute}:${it.endMinute}"
    } ?: ""

    fun decode(encoded: String?): Schedule? {
        val f = encoded?.split(":") ?: return null
        if (f.size != 3) return null
        val mask = f[0].toIntOrNull() ?: return null
        val start = f[1].toIntOrNull() ?: return null
        val end = f[2].toIntOrNull() ?: return null
        val days = DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()
        return Schedule(days, start, end).takeIf(ScheduleRules::isValid)
    }
}

/** Display strings for schedules. */
object ScheduleFormat {
    private val weekdays = (1..5).map { DayOfWeek.of(it) }.toSet()
    private val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    fun dayShort(day: DayOfWeek): String =
        day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).replaceFirstChar { it.uppercase() }

    fun days(days: Set<DayOfWeek>): UiText = when (days) {
        DayOfWeek.entries.toSet() -> uiText(R.string.fmt_every_day)
        weekdays -> uiText(R.string.fmt_weekdays)
        weekend -> uiText(R.string.fmt_weekends)
        else -> uiRaw(days.sorted().joinToString(", ") { dayShort(it) })
    }

    fun time(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)

    /** `Weekdays, 22:00–07:00`. */
    fun summary(s: Schedule): UiText = uiText(R.string.fmt_schedule_summary, days(s.days), time(s.startMinute), time(s.endMinute))
}

/** What the alarm has to wake the app for. */
object Timeline {
    /**
     * The earliest of: the end of the lock that is on, the end of its pause, and the next schedule start of any profile counted from the
     * last tick (so a start that was missed is still due). A result in the past means "wake now". Null when there is none.
     */
    fun nextWake(s: Snapshot, now: Long, zone: ZoneId): Long? {
        val end = if (s.state.isLocked) s.lockEndsAtMillis else null
        val from = minOf(s.lastTickMillis ?: now, now)
        val starts = s.profiles.mapNotNull { p -> p.schedule?.let { ScheduleRules.nextStart(it, from, zone) } }
        val pauseEnd = if (s.state.isLocked) s.pauseUntilMillis else null
        return (listOfNotNull(end, pauseEnd) + starts).minOrNull()
    }
}
