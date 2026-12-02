package com.alvarotc.brake.core

import com.alvarotc.brake.i18n.en
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ScheduleTest {
    @Before fun english() = Locale.setDefault(Locale.ENGLISH)

    private val zone = ZoneId.of("Europe/Madrid")

    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()

    private val weekdays = (1..5).map { DayOfWeek.of(it) }.toSet()
    private val night = Schedule(weekdays, 22 * 60, 7 * 60)

    // 2026-03-02 is a Monday.
    @Test fun nextStartLaterTheSameDay() {
        assertEquals(ms(2026, 3, 2, 22, 0), ScheduleRules.nextStart(night, ms(2026, 3, 2, 9, 0), zone))
    }

    @Test fun nextStartIsStrictlyAfter() {
        assertEquals(ms(2026, 3, 3, 22, 0), ScheduleRules.nextStart(night, ms(2026, 3, 2, 22, 0), zone))
    }

    @Test fun nextStartSkipsTheWeekend() {
        // Friday 23:00 is past the Friday start: the next one is Monday.
        assertEquals(ms(2026, 3, 9, 22, 0), ScheduleRules.nextStart(night, ms(2026, 3, 6, 23, 0), zone))
    }

    @Test fun singleDayScheduleWaitsAWeek() {
        val s = Schedule(setOf(DayOfWeek.MONDAY), 8 * 60, 9 * 60)
        assertEquals(ms(2026, 3, 9, 8, 0), ScheduleRules.nextStart(s, ms(2026, 3, 2, 8, 0), zone))
    }

    @Test fun endOfSameDayWindow() {
        val s = Schedule(weekdays, 9 * 60, 17 * 60)
        assertEquals(ms(2026, 3, 2, 17, 0), ScheduleRules.endOf(s, ms(2026, 3, 2, 9, 0), zone))
    }

    @Test fun endOfWindowCrossingMidnightIsTheNextDay() {
        assertTrue(night.crossesMidnight)
        assertEquals(ms(2026, 3, 3, 7, 0), ScheduleRules.endOf(night, ms(2026, 3, 2, 22, 0), zone))
    }

    @Test fun invalidSchedulesHaveNoStart() {
        assertNull(ScheduleRules.nextStart(Schedule(emptySet(), 60, 120), 0L, zone))
        assertNull(ScheduleRules.nextStart(Schedule(weekdays, 60, 60), 0L, zone))
        assertNull(ScheduleRules.nextStart(Schedule(weekdays, -1, 60), 0L, zone))
        assertNull(ScheduleRules.nextStart(Schedule(weekdays, 60, 24 * 60), 0L, zone))
        assertFalse(ScheduleRules.isValid(Schedule(weekdays, 60, 60)))
        assertTrue(ScheduleRules.isValid(night))
    }

    @Test fun nextStartFollowsTheZone() {
        val utc = ZoneId.of("UTC")
        val at = ms(2026, 3, 2, 9, 0)
        val inMadrid = ScheduleRules.nextStart(night, at, zone)!!
        val inUtc = ScheduleRules.nextStart(night, at, utc)!!
        assertEquals(3_600_000L, inUtc - inMadrid)
    }

    @Test fun codecRoundTrip() {
        assertEquals(night, ScheduleCodec.decode(ScheduleCodec.encode(night)))
        assertEquals("", ScheduleCodec.encode(null))
        assertNull(ScheduleCodec.decode(""))
        assertNull(ScheduleCodec.decode("garbage"))
        assertNull(ScheduleCodec.decode("0:60:120"))
        assertNull(ScheduleCodec.decode("31:60:60"))
    }

    @Test fun profileCodecKeepsSchedules() {
        val list = listOf(Profile("1", "Night", setOf("a"), night), Profile("2", "Work", setOf("b")))
        assertEquals(list, ProfileCodec.decode(ProfileCodec.encode(list)))
    }

    @Test fun profileWithoutScheduleKeepsTheThreeFieldForm() {
        val stored = ProfileCodec.encode(listOf(Profile("1", "Work", setOf("a"))))
        assertEquals(3, stored.split('\u001f').size)
    }

    @Test fun summaries() {
        assertEquals("Weekdays, 22:00–07:00", ScheduleFormat.summary(night).en())
        assertEquals("Every day", ScheduleFormat.days(DayOfWeek.entries.toSet()).en())
        assertEquals("Weekends", ScheduleFormat.days(setOf(DayOfWeek.SUNDAY, DayOfWeek.SATURDAY)).en())
        assertEquals("Mon, Wed", ScheduleFormat.days(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY)).en())
    }
}
