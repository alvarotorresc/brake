package com.alvarotc.sleepnfc.core

/** Vertical scale of the week chart: gridlines every [stepMillis] up to [topMillis], the height of a full bar. */
data class ChartScale(val stepMillis: Long, val topMillis: Long) {
    /** Gridline values from 0 to [topMillis], inclusive. */
    val ticks: List<Long> get() = (0L..topMillis step stepMillis).toList()
}

/** Pure scale and label rules for the week chart. */
object ChartAxis {
    private const val MINUTE = 60_000L
    private const val MAX_INTERVALS = 4
    private val stepMinutes = listOf(5L, 10L, 15L, 30L, 60L, 120L, 180L, 240L, 360L, 480L, 720L)

    /**
     * Smallest round step that needs at most [MAX_INTERVALS] gridlines above zero, and a top that is a whole
     * number of steps and never below [maxMillis]. An empty week gets a single one-hour interval.
     */
    fun scale(maxMillis: Long): ChartScale {
        val max = maxMillis.coerceAtLeast(0L)
        if (max == 0L) return ChartScale(60 * MINUTE, 60 * MINUTE)
        val step = stepMinutes.map { it * MINUTE }.firstOrNull { (max + it - 1) / it <= MAX_INTERVALS }
            ?: (stepMinutes.last() * MINUTE)
        val intervals = (max + step - 1) / step
        return ChartScale(step, intervals * step)
    }

    /** Axis label: `0h`, `15m`, `2h`. Steps from an hour up are whole hours. */
    fun tickLabel(millis: Long): String {
        val minutes = millis.coerceAtLeast(0L) / MINUTE
        return when {
            minutes == 0L -> "0h"
            minutes < 60 -> "${minutes}m"
            minutes % 60 == 0L -> "${minutes / 60}h"
            else -> "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m"
        }
    }

    /**
     * Short label above a bar: `45m`, `8h`, `5.5h`. Hours are rounded to the nearest tenth so the label stays
     * at most five characters on a narrow phone. Empty for a day with no locked minute.
     */
    fun barLabel(millis: Long): String {
        val minutes = millis.coerceAtLeast(0L) / MINUTE
        if (minutes == 0L) return ""
        if (minutes < 60) return "${minutes}m"
        val tenths = (minutes * 10 + 30) / 60
        val whole = tenths / 10
        val frac = tenths % 10
        return if (frac == 0L) "${whole}h" else "$whole.${frac}h"
    }
}
