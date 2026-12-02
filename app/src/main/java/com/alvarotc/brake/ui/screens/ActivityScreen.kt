package com.alvarotc.brake.ui.screens

import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alvarotc.brake.BuildConfig
import com.alvarotc.brake.R
import com.alvarotc.brake.core.ChartAxis
import com.alvarotc.brake.core.EmptyState
import com.alvarotc.brake.core.LockState
import com.alvarotc.brake.core.LockVia
import com.alvarotc.brake.core.Ongoing
import com.alvarotc.brake.core.RecentSession
import com.alvarotc.brake.core.SampleGenerator
import com.alvarotc.brake.core.ScheduleFormat
import com.alvarotc.brake.core.Snapshot
import com.alvarotc.brake.core.Stats
import com.alvarotc.brake.core.StatsFilter
import com.alvarotc.brake.core.StatsFormat
import com.alvarotc.brake.core.isLocked
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.components.BrakeChip
import com.alvarotc.brake.ui.components.BrakeMotion
import com.alvarotc.brake.ui.components.EmptyStateView
import com.alvarotc.brake.ui.components.brakeClickable
import com.alvarotc.brake.ui.components.brakePanelSurface
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeColors
import com.alvarotc.brake.ui.theme.BrakeType
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

private val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
private const val RECENT_COUNT = 20
private const val BARS_GROW_MS = 600
private val CHART_TOP_PAD = 20.dp
private val CHART_PLOT_HEIGHT = 150.dp
@StringRes
private fun StatsFilter.label() = when (this) {
    StatsFilter.ALL -> R.string.activity_filter_all
    StatsFilter.CARD -> R.string.activity_filter_key
    StatsFilter.APP -> R.string.activity_filter_app
}

private fun BrakeColors.viaColor(via: LockVia): Color = if (via == LockVia.CARD) tide else tideAlt

/** Whether a part of a bar counts under [filter]. A part that does not count is drawn grey, at the same height. */
private fun StatsFilter.counts(via: LockVia) = this == StatsFilter.ALL || (this == StatsFilter.CARD) == (via == LockVia.CARD)

/** Real numbers from the recorded sessions. The ongoing lock counts live; the clock ticks once a minute. */
@Composable
fun ActivityScreen(snapshot: Snapshot, modifier: Modifier = Modifier) {
    val c = Brake.colors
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
        AppBar(stringResource(R.string.nav_activity), page = true)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            if (showSample) SampleTag(Modifier.padding(top = 8.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsFilter.values().forEach { f -> BrakeChip(stringResource(f.label()), selected = f == filter, onClick = { filter = f }, small = true) }
            }
            WeekChart(stats, filter, Modifier.padding(top = 20.dp))
            Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox(stringResource(R.string.fmt_today), StatsFormat.duration(stats.today.millis(filter)), Modifier.weight(1f))
                StatBox(stringResource(R.string.activity_this_week), StatsFormat.duration(stats.thisWeek.millis(filter)), Modifier.weight(1f))
                StatBox(stringResource(R.string.activity_streak), StatsFormat.streak(stats.streak(filter)).asString(), Modifier.weight(1f))
            }
            Text(stringResource(R.string.activity_recent), Modifier.padding(top = 28.dp), color = c.text, style = BrakeType.title)
            val recent = stats.recent(RECENT_COUNT)
            if (recent.isEmpty()) {
                EmptyStateView(EmptyState.ACTIVITY, Modifier.padding(top = 8.dp))
            } else {
                val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                Column(Modifier.padding(top = 8.dp)) {
                    recent.forEach { SessionRow(it, today, zone) }
                }
            }
            if (BuildConfig.DEBUG) {
                Text(
                    stringResource(if (sampleOn) R.string.activity_show_real else R.string.activity_show_sample),
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp).heightIn(min = 44.dp)
                        .brakeClickable({ sampleOn = !sampleOn }, role = Role.Switch)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    color = c.muted, style = BrakeType.buttonQuiet, textAlign = TextAlign.Center,
                )
            }
            Box(Modifier.height(24.dp))
        }
    }
}

/** Marks the screen while it shows generated data, so it is never read as the owner's history. */
@Composable
private fun SampleTag(modifier: Modifier = Modifier) {
    val c = Brake.colors
    Row(
        modifier.border(1.5.dp, c.accent, CircleShape).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(c.accent, CircleShape))
        Text(stringResource(R.string.activity_sample), color = c.text, style = BrakeType.nav)
    }
}

private const val VALUE_MAX_SP = 20f
private const val VALUE_MIN_SP = 16f

/**
 * Largest size on the type scale between [maxSp] and [minSp] whose text fits [maxWidthPx]. Stops at [minSp] when even
 * that is too wide, so the floor is never crossed and no off-scale size appears.
 */
internal fun fittingValueSp(maxSp: Float, minSp: Float, maxWidthPx: Float, widthAtSp: (Float) -> Float): Float {
    val steps = BrakeType.scale.filter { it in minSp..maxSp }.sortedDescending()
    return steps.firstOrNull { widthAtSp(it) <= maxWidthPx } ?: minSp
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier) {
    val c = Brake.colors
    val measurer = rememberTextMeasurer()
    val valueStyle = BrakeType.value.copy(fontSize = VALUE_MAX_SP.sp)
    Column(
        modifier.brakePanelSurface().padding(12.dp),
    ) {
        Text(label, color = c.muted, style = BrakeType.nav)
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
    val c = Brake.colors
    val reduce = Brake.reduceMotion
    val grow = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(reduce) {
        if (reduce) grow.snapTo(1f) else grow.animateTo(1f, tween(BARS_GROW_MS, easing = BrakeMotion.EaseOut))
    }
    val dim = c.muted.copy(alpha = 0.4f)
    fun partColor(via: LockVia, counts: Boolean): Color = if (counts) c.viaColor(via) else dim
    val cardColor = animatePart(partColor(LockVia.CARD, filter.counts(LockVia.CARD)), reduce)
    val appColor = animatePart(partColor(LockVia.APP, filter.counts(LockVia.APP)), reduce)
    val scale = remember(stats) { ChartAxis.scale(stats.week.maxOf { it.totalMillis }) }
    val todayIndex = stats.week.indexOfFirst { it.date == stats.todayDate }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val axisStyle = BrakeType.nav.copy(color = c.muted)
    val barStyle = BrakeType.nav.copy(color = c.text)
    val axisWidth = remember(scale, axisStyle) {
        val widest = scale.ticks.maxOf { measurer.measure(ChartAxis.tickLabel(it), axisStyle).size.width }
        with(density) { widest.toDp() } + 8.dp
    }
    val description = remember(stats, filter) {
        stats.week.mapIndexed { i, d -> "${ScheduleFormat.dayShort(java.time.DayOfWeek.of(i + 1))} ${StatsFormat.duration(d.millis(filter))}" }.joinToString(", ")
    }

    val chartDescription = stringResource(R.string.activity_chart_desc, description)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.fillMaxWidth().height(CHART_TOP_PAD + CHART_PLOT_HEIGHT).clearAndSetSemantics { contentDescription = chartDescription }) {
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
                        color = if (isToday) c.onAccent else c.muted, style = BrakeType.nav, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun animatePart(target: Color, reduce: Boolean): Color =
    animateColorAsState(target, if (reduce) tween(0) else tween(BrakeMotion.CHIP, easing = BrakeMotion.EaseOut), label = "barPart").value

@Composable
private fun SessionRow(s: RecentSession, today: java.time.LocalDate, zone: ZoneId) {
    val c = Brake.colors
    val date = Instant.ofEpochMilli(s.startMillis).atZone(zone).toLocalDate()
    Column(
        Modifier.fillMaxWidth().drawBehind {
            drawLine(c.line, Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 1.dp.toPx())
        }.padding(vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(StatsFormat.dayLabel(date, today).asString(), Modifier.weight(1f), color = c.text, style = BrakeType.row)
            Text(StatsFormat.duration(s.endMillis - s.startMillis), color = c.text, style = BrakeType.code)
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${StatsFormat.timeRange(s.startMillis, if (s.ongoing) null else s.endMillis, zone).asString()} · ${s.profileName}",
                Modifier.weight(1f), color = c.muted, style = BrakeType.bodySmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            ViaTag(s.via)
        }
    }
}

@Composable
private fun ViaTag(via: LockVia) {
    val c = Brake.colors
    val color = c.viaColor(via)
    Row(
        Modifier.border(1.5.dp, color, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(stringResource(if (via == LockVia.CARD) R.string.activity_filter_key else R.string.activity_filter_app), color = c.text, style = BrakeType.nav)
    }
}
