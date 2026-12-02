package com.alvarotc.sleepnfc.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random

/** An in-memory history for previewing the Activity screen. Never stored. */
class SampleData(val sessions: List<LockSession>, val ongoing: Ongoing)

/**
 * Deterministic sample history up to [now]: the three weeks before this one plus this week so far.
 * Each night has a card lock of 6 to 9 hours that crosses midnight; about half the days add an app lock of
 * 30 minutes to 3 hours. The day [GAP_DAYS_AGO] days back has no lock at all, so the streak breaks there.
 * An app lock that started up to 80 minutes before [now] is still running.
 */
object SampleGenerator {
    const val GAP_DAYS_AGO = 9L
    private const val SEED = 42
    private const val MINUTE = 60_000L
    private const val ONGOING_MINUTES = 80L
    private val profiles = listOf("Default", "Trabajo")

    fun generate(now: Long, zone: ZoneId): SampleData {
        val rnd = Random(SEED)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val first = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(3)
        val gap = today.minusDays(GAP_DAYS_AGO)

        fun at(d: LocalDate, minuteOfDay: Int) =
            d.atStartOfDay(zone).plusMinutes(minuteOfDay.toLong()).toInstant().toEpochMilli()

        val out = ArrayList<LockSession>()
        var d = first
        while (!d.isAfter(today)) {
            // Every random value is drawn before any skip, so removing a day never shifts the other days.
            val nightStart = at(d, 21 * 60 + 30 + rnd.nextInt(0, 121))
            val nightLen = (6 * 60 + rnd.nextInt(0, 181)) * MINUTE
            val hasDayLock = rnd.nextInt(100) < 55
            val dayStart = at(d, 10 * 60 + rnd.nextInt(0, 8 * 60 + 1))
            val dayLen = (30 + rnd.nextInt(0, 151)) * MINUTE
            val profile = profiles[rnd.nextInt(profiles.size)]
            // The night that starts the evening before the gap ends inside the gap day, so it is skipped too.
            val skipNight = d == gap || d == gap.minusDays(1)
            if (!skipNight) out += LockSession(nightStart, nightStart + nightLen, LockVia.CARD, "Default")
            if (hasDayLock && d != gap) out += LockSession(dayStart, dayStart + dayLen, LockVia.APP, profile)
            d = d.plusDays(1)
        }

        // Keep only what ended before the running lock, and never let the running lock overlap one.
        val ongoingStart = maxOf(now - ONGOING_MINUTES * MINUTE, out.filter { it.endMillis <= now }.maxOfOrNull { it.endMillis } ?: 0L)
            .coerceAtMost(now - MINUTE)
        val done = out.filter { it.endMillis <= ongoingStart }
        return SampleData(done, Ongoing(ongoingStart, LockVia.APP, "Default"))
    }
}
