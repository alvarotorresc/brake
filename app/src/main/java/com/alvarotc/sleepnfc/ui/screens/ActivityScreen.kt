package com.alvarotc.sleepnfc.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alvarotc.sleepnfc.core.ChartAxis
import com.alvarotc.sleepnfc.core.LockState
import com.alvarotc.sleepnfc.core.LockVia
import com.alvarotc.sleepnfc.core.Ongoing
import com.alvarotc.sleepnfc.BuildConfig
import com.alvarotc.sleepnfc.core.RecentSession
import com.alvarotc.sleepnfc.core.SampleGenerator
import com.alvarotc.sleepnfc.core.Snapshot
import com.alvarotc.sleepnfc.core.Stats
import com.alvarotc.sleepnfc.core.StatsFilter
import com.alvarotc.sleepnfc.core.StatsFormat
import com.alvarotc.sleepnfc.core.isLocked
import com.alvarotc.sleepnfc.ui.components.SleepChip
import com.alvarotc.sleepnfc.ui.components.SleepMotion
import com.alvarotc.sleepnfc.ui.components.sleepClickable
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepColors
import com.alvarotc.sleepnfc.ui.theme.SleepType
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

private val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
private const val RECENT_COUNT = 20
private const val BARS_GROW_MS = 600
private val CHART_TOP_PAD = 20.dp
private val CHART_PLOT_HEIGHT = 150.dp
private val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun StatsFilter.label() = when (this) {
    StatsFilter.ALL -> "All"
    StatsFilter.CARD -> "Card"
    StatsFilter.APP -> "App"
}

private fun SleepColors.viaColor(via: LockVia): Color = if (via == LockVia.CARD) tide else tideAlt

/** Whether a part of a bar counts under [filter]. A part that does not count is drawn grey, at the same height. */
private fun StatsFilter.counts(via: LockVia) = this == StatsFilter.ALL || (this == StatsFilter.CARD) == (via == LockVia.CARD)

/** Real numbers from the recorded sessions. The ongoing lock counts live; the clock ticks once a minute. */
@Composable
fun ActivityScreen(snapshot: Snapshot, modifier: Modifier = Modifier) {
    val c = Sleep.colors
    var filter by rememberSaveable { mutableStateOf(StatsFilter.ALL) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            now = System.currentTimeMillis()
        }
    }
    val zone = remember { ZoneId.systemDefault() }
    // Debug builds only: preview the screen with generated data. Nothing is read from or written to storage.
    var sampleOn by rememberSaveable { mutableStateOf(false) }
    val showSample = BuildConfig.DEBUG && sampleOn
    val sample = remember(showSample) { if (showSample) SampleGenerator.generate(System.currentTimeMillis(), zone) else null }
    val stats = remember(sample, snapshot.sessions, snapshot.state, snapshot.lockedAtMillis, snapshot.lockedProfileId, now) {
        if (sample != null) {
            Stats(sample.sessions, sample.ongoing, now, zone)
        } else {
            val at = snapshot.lockedAtMillis
            val ongoing = if (snapshot.state.isLocked && at != null) {
                Ongoing(at, if (snapshot.state == LockState.LOCKED_NFC) LockVia.CARD else LockVia.APP, snapshot.activeProfile.name)
            } else null
            Stats(snapshot.sessions, ongoing, now, zone)
        }
    }

    Column(modifier.fillMaxSize()) {
        AppBar("Activity", page = true)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (showSample) SampleTag(Modifier.padding(top = 8.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsFilter.values().forEach { f -> SleepChip(f.label(), selected = f == filter, onClick = { filter = f }, small = true) }
            }
            WeekChart(stats, filter, Modifier.padding(top = 20.dp))
            Row(Modifier.padding(top = 20.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox("Today", StatsFormat.duration(stats.today.millis(filter)), Modifier.weight(1f))
                StatBox("This week", StatsFormat.duration(stats.thisWeek.millis(filter)), Modifier.weight(1f))
                StatBox("Streak", StatsFormat.streak(stats.streak(filter)), Modifier.weight(1f))
            }
            Text("Recent sessions", Modifier.padding(top = 28.dp), color = c.text, style = SleepType.title)
            val recent = stats.recent(RECENT_COUNT)
            if (recent.isEmpty()) {
                Text(
                    "No sessions yet. Your first lock will show up here.",
                    Modifier.padding(top = 8.dp).widthIn(max = 320.dp), color = c.muted, style = SleepType.body,
                )
            } else {
                val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                Column(Modifier.padding(top = 8.dp)) {
                    recent.forEach { SessionRow(it, today, zone) }
                }
            }
            if (BuildConfig.DEBUG) {
                Text(
                    if (sampleOn) "Show real data" else "Show sample data",
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp).heightIn(min = 44.dp)
                        .sleepClickable({ sampleOn = !sampleOn }, role = Role.Switch)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    color = c.muted, style = SleepType.buttonQuiet, textAlign = TextAlign.Center,
                )
            }
            Box(Modifier.height(24.dp))
        }
    }
}

/** Marks the screen while it shows generated data, so it is never read as the owner's history. */
@Composable
private fun SampleTag(modifier: Modifier = Modifier) {
    val c = Sleep.colors
    Row(
        modifier.border(1.5.dp, c.accent, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(c.accent, CircleShape))
        Text("Sample data", color = c.text, style = SleepType.nav)
    }
}

private const val VALUE_MAX_SP = 20f
private const val VALUE_MIN_SP = 16f

/**
 * Largest size from [maxSp] down to [minSp] (0.5sp steps) whose text fits [maxWidthPx]. Stops at [minSp] when even
 * that is too wide, so the floor is never crossed.
 */
internal fun fittingValueSp(maxSp: Float, minSp: Float, maxWidthPx: Float, widthAtSp: (Float) -> Float): Float {
    var sp = maxSp
    while (sp > minSp && widthAtSp(sp) > maxWidthPx) sp = (sp - 0.5f).coerceAtLeast(minSp)
    return sp
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier) {
    val c = Sleep.colors
    val measurer = rememberTextMeasurer()
    val valueStyle = SleepType.value.copy(fontSize = VALUE_MAX_SP.sp)
    Column(
        modifier.fillMaxHeight().drawBehind {
            val r = 20.dp.toPx()
            drawRoundRect(
                c.line, cornerRadius = CornerRadius(r), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()), size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
            )
        }.padding(12.dp),
    ) {
        Text(label, color = c.muted, style = SleepType.nav)
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            val maxWidthPx = constraints.maxWidth.toFloat()
            val sp = remember(value, maxWidthPx, measurer) {
                fittingValueSp(VALUE_MAX_SP, VALUE_MIN_SP, maxWidthPx) { size ->
                    measurer.measure(value, valueStyle.copy(fontSize = size.sp), maxLines = 1, softWrap = false).size.width.toFloat()
                }
            }
            Text(value, color = c.text, style = valueStyle.copy(fontSize = sp.sp), maxLines = 1, softWrap = false)
        }
    }
}

/**
 * One stacked bar per day: card part at the bottom, app part on top. Bars scale to the top gridline of the hour
 * axis and never change height with the filter; the filter only greys the parts that do not count and picks the
 * total printed above each bar.
 */
@Composable
private fun WeekChart(stats: Stats, filter: StatsFilter, modifier: Modifier) {
    val c = Sleep.colors
    val reduce = Sleep.reduceMotion
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) grow.snapTo(1f) else grow.animateTo(1f, tween(BARS_GROW_MS, easing = SleepMotion.EaseOut))
    }
    val dim = c.muted.copy(alpha = 0.4f)
    fun partColor(via: LockVia, counts: Boolean): Color = if (counts) c.viaColor(via) else dim
    val cardColor = animatePart(partColor(LockVia.CARD, filter.counts(LockVia.CARD)), reduce)
    val appColor = animatePart(partColor(LockVia.APP, filter.counts(LockVia.APP)), reduce)
    val scale = remember(stats) { ChartAxis.scale(stats.week.maxOf { it.totalMillis }) }
    val todayIndex = stats.week.indexOfFirst { it.date == stats.todayDate }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val axisStyle = SleepType.nav.copy(color = c.muted)
    val barStyle = SleepType.nav.copy(color = c.text)
    val axisWidth = remember(scale, axisStyle) {
        val widest = scale.ticks.maxOf { measurer.measure(ChartAxis.tickLabel(it), axisStyle).size.width }
        with(density) { widest.toDp() } + 8.dp
    }
    val description = remember(stats, filter) {
        stats.week.mapIndexed { i, d -> "${dayNames[i]} ${StatsFormat.duration(d.millis(filter))}" }.joinToString(", ")
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.fillMaxWidth().height(CHART_TOP_PAD + CHART_PLOT_HEIGHT).clearAndSetSemantics { contentDescription = "Locked time per day. $description" }) {
            val left0 = axisWidth.toPx()
            val gap = 10.dp.toPx()
            val n = stats.week.size
            val barW = (size.width - left0 - gap * (n - 1) - 8.dp.toPx()) / n
            val radius = CornerRadius(14.dp.toPx())
            val stub = 8.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            val bottom = size.height - 1.dp.toPx()
            val plotH = bottom - CHART_TOP_PAD.toPx()
            fun yOf(millis: Long) = bottom - plotH * millis / scale.topMillis

            scale.ticks.forEach { t ->
                val y = yOf(t)
                drawLine(c.line, Offset(left0, y), Offset(size.width, y), 2.dp.toPx(), pathEffect = dash)
                val label = measurer.measure(ChartAxis.tickLabel(t), axisStyle)
                drawText(label, topLeft = Offset(0f, (y - label.size.height / 2f).coerceIn(0f, size.height - label.size.height)))
            }
            stats.week.forEachIndexed { i, day ->
                val total = day.totalMillis
                if (total <= 0L) return@forEachIndexed
                val full = (plotH * total / scale.topMillis).coerceAtLeast(stub)
                val h = full * grow.value
                val left = left0 + 4.dp.toPx() + i * (barW + gap)
                val top = bottom - h
                val shape = Path().apply {
                    addRoundRect(RoundRect(left, top, left + barW, size.height, radius, radius, CornerRadius.Zero, CornerRadius.Zero))
                }
                val cardH = h * day.cardMillis / total
                clipPath(shape) {
                    drawRect(cardColor, Offset(left, size.height - cardH), Size(barW, cardH))
                    drawRect(appColor, Offset(left, top), Size(barW, size.height - cardH - top))
                }
                val text = ChartAxis.barLabel(day.millis(filter))
                if (text.isNotEmpty()) {
                    val label = measurer.measure(text, barStyle, softWrap = false, maxLines = 1)
                    val x = (left + barW / 2f - label.size.width / 2f).coerceIn(left0, size.width - label.size.width)
                    val y = (top - label.size.height - 3.dp.toPx()).coerceAtLeast(0f)
                    drawText(label, topLeft = Offset(x, y), alpha = grow.value)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = axisWidth + 4.dp, end = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            dayLetters.forEachIndexed { i, d ->
                val isToday = i == todayIndex
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        d,
                        Modifier.then(if (isToday) Modifier.background(c.accent, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp) else Modifier),
                        color = if (isToday) c.onAccent else c.muted, style = SleepType.nav, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun animatePart(target: Color, reduce: Boolean): Color =
    animateColorAsState(target, if (reduce) tween(0) else tween(SleepMotion.CHIP, easing = SleepMotion.EaseOut), label = "barPart").value

@Composable
private fun SessionRow(s: RecentSession, today: java.time.LocalDate, zone: ZoneId) {
    val c = Sleep.colors
    val date = Instant.ofEpochMilli(s.startMillis).atZone(zone).toLocalDate()
    Column(
        Modifier.fillMaxWidth().drawBehind {
            drawLine(c.line, Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        }.padding(vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(StatsFormat.dayLabel(date, today), Modifier.weight(1f), color = c.text, style = SleepType.row)
            Text(StatsFormat.duration(s.endMillis - s.startMillis), color = c.text, style = SleepType.code)
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${StatsFormat.timeRange(s.startMillis, if (s.ongoing) null else s.endMillis, zone)} · ${s.profileName}",
                Modifier.weight(1f), color = c.muted, style = SleepType.bodySmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            ViaTag(s.via)
        }
    }
}

@Composable
private fun ViaTag(via: LockVia) {
    val c = Sleep.colors
    val color = c.viaColor(via)
    Row(
        Modifier.border(1.5.dp, color, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(if (via == LockVia.CARD) "Card" else "App", color = c.text, style = SleepType.nav)
    }
}
