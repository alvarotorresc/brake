package com.alvarotc.sleepnfc.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTest {
    private val utc = ZoneId.of("UTC")
    private val madrid = ZoneId.of("Europe/Madrid")
    private val h = 3_600_000L
    private val m = 60_000L

    private fun at(zone: ZoneId, local: String): Long = LocalDateTime.parse(local).atZone(zone).toInstant().toEpochMilli()
    private fun session(zone: ZoneId, from: String, to: String, via: LockVia = LockVia.APP, name: String = "Default") =
        LockSession(at(zone, from), at(zone, to), via, name)

    // 2026-12-02 is a Wednesday; its week runs Mon 2026-11-30 .. Sun 2026-12-06.
    private val wed = "2026-12-02T12:00"

    private fun stats(
        sessions: List<LockSession> = emptyList(),
        ongoing: Ongoing? = null,
        now: String = wed,
        zone: ZoneId = utc,
    ) = Stats(sessions, ongoing, at(zone, now), zone)

    @Test fun weekIsMondayToSundayWithZeroDaysWhenEmpty() {
        val w = stats().week
        assertEquals(7, w.size)
        assertEquals(LocalDate.parse("2026-11-30"), w.first().date)
        assertEquals(DayOfWeek.MONDAY, w.first().date.dayOfWeek)
        assertEquals(LocalDate.parse("2026-12-06"), w.last().date)
        assertTrue(w.all { it.cardMillis == 0L && it.appMillis == 0L })
    }

    @Test fun mondayAndSundayAreTheirOwnWeekEdges() {
        assertEquals(LocalDate.parse("2026-11-30"), stats(now = "2026-11-30T00:00").week.first().date)
        assertEquals(LocalDate.parse("2026-11-30"), stats(now = "2026-12-06T23:59").week.first().date)
    }

    @Test fun sessionsSplitCardAndAppPerDay() {
        val s = stats(
            listOf(
                session(utc, "2026-12-01T22:00", "2026-12-01T23:00", LockVia.CARD),
                session(utc, "2026-12-01T10:00", "2026-12-01T10:30", LockVia.APP),
            ),
        )
        val tue = s.week[1]
        assertEquals(1 * h, tue.cardMillis)
        assertEquals(30 * m, tue.appMillis)
        assertEquals(90 * m, tue.totalMillis)
    }

    @Test fun midnightCrossingSplitsAcrossDays() {
        val s = stats(listOf(session(utc, "2026-11-30T22:10", "2026-12-01T07:45", LockVia.CARD)))
        assertEquals(110 * m, s.week[0].cardMillis)
        assertEquals(7 * h + 45 * m, s.week[1].cardMillis)
    }

    @Test fun sessionEndingExactlyAtMidnightDoesNotTouchTheNextDay() {
        val s = stats(listOf(session(utc, "2026-12-01T22:00", "2026-12-02T00:00")))
        assertEquals(2 * h, s.week[1].appMillis)
        assertEquals(0L, s.week[2].appMillis)
        assertEquals(1, s.streak(StatsFilter.ALL))
    }

    @Test fun sessionFromBeforeThisWeekOnlyCountsItsPartInTheWeek() {
        val s = stats(listOf(session(utc, "2026-11-29T20:00", "2026-11-30T06:00")))
        assertEquals(6 * h, s.week[0].appMillis)
        assertEquals(6 * h, s.thisWeek.appMillis)
    }

    @Test fun springForwardDayIsTwentyThreeHours() {
        // Madrid 2026-03-29: 02:00 -> 03:00. Sat 22:00 to Sun 08:00 is 9 real hours.
        val s = stats(listOf(session(madrid, "2026-03-28T22:00", "2026-03-29T08:00")), now = "2026-03-29T12:00", zone = madrid)
        assertEquals(2 * h, s.week[5].appMillis)
        assertEquals(7 * h, s.week[6].appMillis)
        assertEquals(9 * h, s.thisWeek.appMillis)
    }

    @Test fun fallBackDayIsTwentyFiveHours() {
        // Madrid 2026-10-25: 03:00 -> 02:00. Sat 23:00 to Sun 06:00 local is 8 real hours.
        val s = stats(listOf(session(madrid, "2026-10-24T23:00", "2026-10-25T06:00")), now = "2026-10-25T12:00", zone = madrid)
        assertEquals(1 * h, s.week[5].appMillis)
        assertEquals(7 * h, s.week[6].appMillis)
    }

    @Test fun fullDayLockOnDstDayCountsRealElapsedTime() {
        val s = stats(listOf(session(madrid, "2026-03-29T00:00", "2026-03-29T23:59")), now = "2026-03-29T23:59", zone = madrid)
        assertEquals(22 * h + 59 * m, s.week[6].appMillis)
    }

    @Test fun ongoingLockCountsLiveUntilNow() {
        val s = stats(ongoing = Ongoing(at(utc, "2026-12-02T09:00"), LockVia.CARD, "Night"))
        assertEquals(3 * h, s.today.cardMillis)
        assertEquals(0L, s.today.appMillis)
        assertEquals(3 * h, s.week[2].cardMillis)
        assertEquals(1, s.streak(StatsFilter.ALL))
    }

    @Test fun ongoingLockCrossingMidnightCountsBothDays() {
        val s = stats(ongoing = Ongoing(at(utc, "2026-12-01T23:00"), LockVia.APP, "x"), now = "2026-12-02T06:00")
        assertEquals(1 * h, s.week[1].appMillis)
        assertEquals(6 * h, s.week[2].appMillis)
        assertEquals(2, s.streak(StatsFilter.ALL))
    }

    @Test fun futureDaysAreZeroAndTodayIsClampedToNow() {
        val s = stats(listOf(session(utc, "2026-12-02T10:00", "2026-12-02T20:00")))
        assertEquals(2 * h, s.today.appMillis)
        assertTrue(s.week.drop(3).all { it.totalMillis == 0L })
    }

    @Test fun todayAndThisWeekTotals() {
        val s = stats(
            listOf(
                session(utc, "2026-11-30T10:00", "2026-11-30T12:00", LockVia.CARD),
                session(utc, "2026-12-02T08:00", "2026-12-02T09:00", LockVia.APP),
                session(utc, "2026-11-20T08:00", "2026-11-20T18:00", LockVia.APP),
            ),
        )
        assertEquals(1 * h, s.today.appMillis)
        assertEquals(0L, s.today.cardMillis)
        assertEquals(2 * h, s.thisWeek.cardMillis)
        assertEquals(1 * h, s.thisWeek.appMillis)
    }

    @Test fun filtersSelectTheirPart() {
        val s = stats(
            listOf(
                session(utc, "2026-12-02T08:00", "2026-12-02T09:00", LockVia.CARD),
                session(utc, "2026-12-02T10:00", "2026-12-02T10:30", LockVia.APP),
            ),
        )
        assertEquals(90 * m, s.today.millis(StatsFilter.ALL))
        assertEquals(1 * h, s.today.millis(StatsFilter.CARD))
        assertEquals(30 * m, s.today.millis(StatsFilter.APP))
        assertEquals(90 * m, s.thisWeek.millis(StatsFilter.ALL))
    }

    // --- streak ---

    @Test fun emptyHistoryHasNoStreak() {
        StatsFilter.values().forEach { assertEquals(0, stats().streak(it)) }
    }

    @Test fun streakCountsConsecutiveDaysEndingToday() {
        val s = stats(
            listOf(
                session(utc, "2026-11-30T22:00", "2026-11-30T23:00"),
                session(utc, "2026-12-01T22:00", "2026-12-01T23:00"),
                session(utc, "2026-12-02T08:00", "2026-12-02T09:00"),
            ),
        )
        assertEquals(3, s.streak(StatsFilter.ALL))
    }

    @Test fun streakStaysAliveWhenTodayIsEmpty() {
        val s = stats(
            listOf(
                session(utc, "2026-11-30T22:00", "2026-11-30T23:00"),
                session(utc, "2026-12-01T22:00", "2026-12-01T23:00"),
            ),
        )
        assertEquals(2, s.streak(StatsFilter.ALL))
    }

    @Test fun streakBreaksOnGapWhenYesterdayAndTodayAreEmpty() {
        val s = stats(listOf(session(utc, "2026-11-29T22:00", "2026-11-29T23:00")))
        assertEquals(0, s.streak(StatsFilter.ALL))
    }

    @Test fun streakStopsAtAGap() {
        val s = stats(
            listOf(
                session(utc, "2026-11-27T22:00", "2026-11-27T23:00"),
                session(utc, "2026-12-01T22:00", "2026-12-01T23:00"),
                session(utc, "2026-12-02T08:00", "2026-12-02T09:00"),
            ),
        )
        assertEquals(2, s.streak(StatsFilter.ALL))
    }

    @Test fun streakCrossesWeekAndMonthBoundaries() {
        val s = stats(
            listOf(
                session(utc, "2026-11-28T10:00", "2026-11-28T11:00"),
                session(utc, "2026-11-29T10:00", "2026-11-29T11:00"),
                session(utc, "2026-11-30T10:00", "2026-11-30T11:00"),
            ),
            now = "2026-12-01T09:00",
        )
        assertEquals(3, s.streak(StatsFilter.ALL))
    }

    @Test fun lockCrossingMidnightCountsForBothDays() {
        val s = stats(listOf(session(utc, "2026-12-01T23:00", "2026-12-02T01:00")))
        assertEquals(2, s.streak(StatsFilter.ALL))
    }

    @Test fun streakRespectsTheFilter() {
        val s = stats(
            listOf(
                session(utc, "2026-12-01T22:00", "2026-12-01T23:00", LockVia.CARD),
                session(utc, "2026-12-02T08:00", "2026-12-02T09:00", LockVia.APP),
                session(utc, "2026-11-30T22:00", "2026-11-30T23:00", LockVia.CARD),
            ),
        )
        assertEquals(3, s.streak(StatsFilter.ALL))
        assertEquals(2, s.streak(StatsFilter.CARD))
        assertEquals(1, s.streak(StatsFilter.APP))
    }

    @Test fun streakAcrossDstUsesCalendarDays() {
        val s = stats(
            listOf(
                session(madrid, "2026-03-28T22:00", "2026-03-28T23:00"),
                session(madrid, "2026-03-29T22:00", "2026-03-29T23:00"),
                session(madrid, "2026-03-30T22:00", "2026-03-30T23:00"),
            ),
            now = "2026-03-30T23:30",
            zone = madrid,
        )
        assertEquals(3, s.streak(StatsFilter.ALL))
    }

    // --- recent ---

    @Test fun recentIsNewestFirstAndLimited() {
        val list = (1..5).map { session(utc, "2026-11-2${it}T10:00", "2026-11-2${it}T11:00", name = "p$it") }
        val r = stats(list.shuffled()).recent(3)
        assertEquals(listOf("p5", "p4", "p3"), r.map { it.profileName })
        assertTrue(r.none { it.ongoing })
    }

    @Test fun recentPutsTheOngoingLockFirst() {
        val s = stats(
            listOf(session(utc, "2026-12-01T10:00", "2026-12-01T11:00", name = "old")),
            Ongoing(at(utc, "2026-12-02T09:00"), LockVia.CARD, "Night"),
        )
        val r = s.recent(20)
        assertEquals(2, r.size)
        assertTrue(r[0].ongoing)
        assertEquals("Night", r[0].profileName)
        assertEquals(LockVia.CARD, r[0].via)
        assertEquals(at(utc, wed), r[0].endMillis)
        assertEquals("old", r[1].profileName)
    }

    @Test fun recentOfEmptyHistoryIsEmpty() {
        assertTrue(stats().recent(20).isEmpty())
    }
}
