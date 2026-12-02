package com.alvarotc.brake.core

import com.alvarotc.brake.i18n.en
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class StatsFormatTest {
    @Before fun english() = Locale.setDefault(Locale.ENGLISH)

    private val utc = ZoneId.of("UTC")
    private val m = 60_000L

    @Test fun durations() {
        assertEquals("0m", StatsFormat.duration(0))
        assertEquals("0m", StatsFormat.duration(59_999))
        assertEquals("45m", StatsFormat.duration(45 * m))
        assertEquals("1h 00m", StatsFormat.duration(60 * m))
        assertEquals("8h 05m", StatsFormat.duration(8 * 60 * m + 5 * m))
        assertEquals("0m", StatsFormat.duration(-5))
    }

    @Test fun streaks() {
        assertEquals("0 days", StatsFormat.streak(0).en())
        assertEquals("1 day", StatsFormat.streak(1).en())
        assertEquals("3 days", StatsFormat.streak(3).en())
    }

    @Test fun dayLabels() {
        val today = LocalDate.parse("2026-12-02")
        assertEquals("Today", StatsFormat.dayLabel(today, today).en())
        assertEquals("Yesterday", StatsFormat.dayLabel(today.minusDays(1), today).en())
        assertEquals("Mon 30 Nov", StatsFormat.dayLabel(LocalDate.parse("2026-11-30"), today).en())
        assertEquals("Tue 1 Dec", StatsFormat.dayLabel(LocalDate.parse("2026-12-01").minusDays(0), today.plusDays(5)).en())
    }

    @Test fun timeRange() {
        val s = LocalDateTime.parse("2026-12-01T22:10").atZone(utc).toInstant().toEpochMilli()
        val e = LocalDateTime.parse("2026-12-02T07:45").atZone(utc).toInstant().toEpochMilli()
        assertEquals("22:10–07:45", StatsFormat.timeRange(s, e, utc).en())
        assertEquals("22:10–now", StatsFormat.timeRange(s, null, utc).en())
    }

    @Test fun remainingRoundsUp() {
        assertEquals("1h 12m", StatsFormat.remaining(72 * 60_000L - 20_000L))
        assertEquals("1m", StatsFormat.remaining(1_000L))
        assertEquals("0m", StatsFormat.remaining(0L))
        assertEquals("2h 00m", StatsFormat.remaining(2 * 3_600_000L))
    }

    @Test fun clockInZone() {
        val at = java.time.LocalDateTime.of(2026, 3, 2, 23, 40).atZone(java.time.ZoneId.of("Europe/Madrid")).toInstant().toEpochMilli()
        assertEquals("23:40", StatsFormat.clock(at, java.time.ZoneId.of("Europe/Madrid")))
    }

    @Test fun compactIsForSentences() {
        assertEquals("2h", StatsFormat.compact(2 * 3_600_000L + 300L))
        assertEquals("1h 12m", StatsFormat.compact(72 * 60_000L))
        assertEquals("30m", StatsFormat.compact(30 * 60_000L - 200L))
        assertEquals("0m", StatsFormat.compact(0L))
    }

    @Test fun dateTimeInZone() {
        val zone = java.time.ZoneId.of("UTC")
        val at = java.time.LocalDateTime.of(2026, 3, 5, 14, 20).atZone(zone).toInstant().toEpochMilli()
        assertEquals("Thu 5 Mar, 14:20", StatsFormat.dateTime(at, zone))
    }
}
