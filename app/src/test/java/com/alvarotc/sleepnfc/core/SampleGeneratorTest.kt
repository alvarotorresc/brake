package com.alvarotc.sleepnfc.core

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleGeneratorTest {
    private val zone = ZoneId.of("UTC")
    private val m = 60_000L
    // Wednesday, midday.
    private val now = LocalDateTime.parse("2026-12-02T12:00").atZone(zone).toInstant().toEpochMilli()

    private fun data() = SampleGenerator.generate(now, zone)

    @Test fun sameSeedSameData() {
        val a = data()
        val b = data()
        assertEquals(a.sessions, b.sessions)
        assertEquals(a.ongoing, b.ongoing)
    }

    @Test fun sessionsStayInRangeAndInThePast() {
        val d = data()
        val today = java.time.LocalDate.parse("2026-12-02")
        val first = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(3).atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(d.sessions.isNotEmpty())
        d.sessions.forEach {
            assertTrue(it.startMillis >= first)
            assertTrue(it.endMillis <= d.ongoing.startMillis)
            assertTrue(it.endMillis > it.startMillis)
        }
    }

    @Test fun sessionsDoNotOverlap() {
        val sorted = data().sessions.sortedBy { it.startMillis }
        sorted.zipWithNext().forEach { (a, b) -> assertTrue("$a overlaps $b", a.endMillis <= b.startMillis) }
    }

    @Test fun nightLocksAreCardLocksOfSixToNineHoursCrossingMidnight() {
        val nights = data().sessions.filter { it.via == LockVia.CARD }
        assertTrue(nights.size >= 20)
        nights.forEach {
            val len = (it.endMillis - it.startMillis) / m
            assertTrue("night $len", len in 360L..540L)
            val start = java.time.Instant.ofEpochMilli(it.startMillis).atZone(zone)
            val end = java.time.Instant.ofEpochMilli(it.endMillis).atZone(zone)
            assertTrue(end.toLocalDate().isAfter(start.toLocalDate()))
        }
    }

    @Test fun dayLocksAreAppLocksOfHalfAnHourToThreeHours() {
        val days = data().sessions.filter { it.via == LockVia.APP }
        assertTrue(days.isNotEmpty())
        days.forEach { assertTrue((it.endMillis - it.startMillis) / m in 30L..180L) }
        val names = days.map { it.profileName }.toSet()
        assertEquals(setOf("Default", "Trabajo"), names)
    }

    @Test fun ongoingLockIsAnAppLockStartedTodayBeforeNow() {
        val o = data().ongoing
        assertEquals(LockVia.APP, o.via)
        assertTrue(o.startMillis < now)
        assertEquals(java.time.LocalDate.parse("2026-12-02"), java.time.Instant.ofEpochMilli(o.startMillis).atZone(zone).toLocalDate())
    }

    @Test fun streakBreaksAtTheGapDay() {
        val d = data()
        val stats = Stats(d.sessions, d.ongoing, now, zone)
        assertEquals(SampleGenerator.GAP_DAYS_AGO.toInt(), stats.streak(StatsFilter.ALL))
    }

    @Test fun thisWeekHasDataUpToTodayOnly() {
        val d = data()
        val stats = Stats(d.sessions, d.ongoing, now, zone)
        val idx = stats.week.indexOfFirst { it.date == stats.todayDate }
        stats.week.forEachIndexed { i, day ->
            if (i <= idx) assertTrue("day $i", day.totalMillis > 0) else assertEquals(0L, day.totalMillis)
        }
        assertTrue(stats.recent(100).first().ongoing)
    }

    @Test fun worksRightAfterMidnight() {
        val t = LocalDateTime.parse("2026-12-02T00:20").atZone(zone).toInstant().toEpochMilli()
        val d = SampleGenerator.generate(t, zone)
        assertTrue(d.ongoing.startMillis < t)
        d.sessions.forEach { assertTrue(it.endMillis <= d.ongoing.startMillis) }
    }
}
