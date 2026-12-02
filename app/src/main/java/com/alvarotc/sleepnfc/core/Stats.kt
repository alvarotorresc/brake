package com.alvarotc.sleepnfc.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class StatsFilter { ALL, CARD, APP }

/** The lock in force right now. It is not a session yet; stats count it as [start, now]. */
data class Ongoing(val startMillis: Long, val via: LockVia, val profileName: String)

/** Locked time split by how the lock started. */
open class Split(val cardMillis: Long, val appMillis: Long) {
    val totalMillis: Long get() = cardMillis + appMillis

    fun millis(filter: StatsFilter): Long = when (filter) {
        StatsFilter.ALL -> totalMillis
        StatsFilter.CARD -> cardMillis
        StatsFilter.APP -> appMillis
    }
}

class DayStats(val date: LocalDate, cardMillis: Long, appMillis: Long) : Split(cardMillis, appMillis)

/** A row of the recent list. [endMillis] is "now" for the [ongoing] one. */
data class RecentSession(val startMillis: Long, val endMillis: Long, val via: LockVia, val profileName: String, val ongoing: Boolean)

/**
 * Pure stats over the lock history, in local time of [zone]. Day edges come from java.time, so DST days are
 * 23 or 25 hours long instead of a fixed 24. Everything is clamped to [now].
 */
class Stats(
    sessions: List<LockSession>,
    private val ongoing: Ongoing?,
    private val now: Long,
    private val zone: ZoneId,
) {
    private val history: List<LockSession> = sessions
    private val all: List<LockSession> = history + listOfNotNull(ongoing?.let { LockSession(it.startMillis, now, it.via, it.profileName) })
    private val todayDate: LocalDate = dateOf(now)

    /** Monday..Sunday of the current week. Days after today are empty. */
    val week: List<DayStats> = run {
        val monday = todayDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        (0L..6L).map { i ->
            val d = monday.plusDays(i)
            val start = startOf(d)
            val end = startOf(d.plusDays(1))
            DayStats(d, sumOverlap(LockVia.CARD, start, end), sumOverlap(LockVia.APP, start, end))
        }
    }

    val today: Split get() = week.first { it.date == todayDate }

    /** Monday through today. */
    val thisWeek: Split get() = Split(week.sumOf { it.cardMillis }, week.sumOf { it.appMillis })

    /** Consecutive days with a locked moment, back from today; today may still be empty (the day is not over). */
    fun streak(filter: StatsFilter): Int {
        val days = HashSet<LocalDate>()
        all.filter { filter.matches(it.via) }.forEach { s ->
            val end = minOf(s.endMillis, now)
            if (end <= s.startMillis) return@forEach
            var d = dateOf(s.startMillis)
            val last = dateOf(end - 1)
            while (!d.isAfter(last)) {
                days += d
                d = d.plusDays(1)
            }
        }
        var d = if (todayDate in days) todayDate else todayDate.minusDays(1)
        var n = 0
        while (d in days) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** Newest first, the ongoing lock on top. */
    fun recent(n: Int): List<RecentSession> {
        val live = ongoing?.let { listOf(RecentSession(it.startMillis, now, it.via, it.profileName, ongoing = true)) } ?: emptyList()
        val done = history.sortedByDescending { it.startMillis }.map { RecentSession(it.startMillis, it.endMillis, it.via, it.profileName, ongoing = false) }
        return (live + done).take(n)
    }

    private fun dateOf(millis: Long): LocalDate = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun startOf(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun sumOverlap(via: LockVia, from: Long, to: Long): Long {
        val hi = minOf(to, now)
        return all.filter { it.via == via }.sumOf { (minOf(it.endMillis, hi) - maxOf(it.startMillis, from)).coerceAtLeast(0L) }
    }

    private fun StatsFilter.matches(via: LockVia): Boolean = this == StatsFilter.ALL || (this == StatsFilter.CARD) == (via == LockVia.CARD)
}
