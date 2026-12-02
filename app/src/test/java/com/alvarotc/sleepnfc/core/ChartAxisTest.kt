package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartAxisTest {
    private val m = 60_000L
    private val h = 60 * m

    @Test fun nineHoursGetsThreeHourSteps() {
        val s = ChartAxis.scale(9 * h)
        assertEquals(3 * h, s.stepMillis)
        assertEquals(9 * h, s.topMillis)
    }

    @Test fun eightHoursFitsFourTwoHourSteps() {
        val s = ChartAxis.scale(8 * h)
        assertEquals(2 * h, s.stepMillis)
        assertEquals(listOf(0L, 2 * h, 4 * h, 6 * h, 8 * h), s.ticks)
    }

    @Test fun topRoundsUpToWholeSteps() {
        val s = ChartAxis.scale(7 * h + 30 * m)
        assertEquals(2 * h, s.stepMillis)
        assertEquals(8 * h, s.topMillis)
    }

    @Test fun smallMaxUsesMinuteSteps() {
        val s = ChartAxis.scale(28 * m)
        assertEquals(10 * m, s.stepMillis)
        assertEquals(30 * m, s.topMillis)
        val t = ChartAxis.scale(45 * m)
        assertEquals(15 * m, t.stepMillis)
        assertEquals(listOf(0L, 15 * m, 30 * m, 45 * m), t.ticks)
    }

    @Test fun emptyWeekHasOneHourInterval() {
        val s = ChartAxis.scale(0)
        assertEquals(listOf(0L, h), s.ticks)
        assertEquals(s, ChartAxis.scale(-5))
    }

    @Test fun topNeverBelowMaxAndAtMostFourIntervals() {
        for (minutes in 1..(30 * 60) step 7) {
            val max = minutes * m
            val s = ChartAxis.scale(max)
            assertTrue("top for $minutes", s.topMillis >= max)
            assertEquals(0L, s.topMillis % s.stepMillis)
            if (minutes <= 48 * 60) assertTrue("intervals for $minutes", s.topMillis / s.stepMillis <= 4)
        }
    }

    @Test fun tickLabels() {
        assertEquals("0h", ChartAxis.tickLabel(0))
        assertEquals("15m", ChartAxis.tickLabel(15 * m))
        assertEquals("30m", ChartAxis.tickLabel(30 * m))
        assertEquals("1h", ChartAxis.tickLabel(h))
        assertEquals("8h", ChartAxis.tickLabel(8 * h))
        assertEquals("1h 30m", ChartAxis.tickLabel(90 * m))
    }

    @Test fun barLabels() {
        assertEquals("", ChartAxis.barLabel(0))
        assertEquals("", ChartAxis.barLabel(59_999))
        assertEquals("45m", ChartAxis.barLabel(45 * m))
        assertEquals("59m", ChartAxis.barLabel(59 * m))
        assertEquals("1h", ChartAxis.barLabel(h))
        assertEquals("8h", ChartAxis.barLabel(8 * h))
        assertEquals("5.5h", ChartAxis.barLabel(5 * h + 30 * m))
        assertEquals("7.8h", ChartAxis.barLabel(7 * h + 45 * m))
        assertEquals("10.5h", ChartAxis.barLabel(10 * h + 30 * m))
    }

    @Test fun barLabelsStayShortEnoughForSmallPhones() {
        for (minutes in 0..(24 * 60)) assertTrue(ChartAxis.barLabel(minutes * m).length <= 5)
    }

    @Test fun barLabelRoundsUpIntoNextHour() {
        // 7h 57m is 7.95h, which rounds to 8h, not "7.10h".
        assertEquals("8h", ChartAxis.barLabel(7 * h + 57 * m))
    }
}
