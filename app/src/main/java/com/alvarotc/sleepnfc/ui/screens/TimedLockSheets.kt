package com.alvarotc.sleepnfc.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alvarotc.sleepnfc.core.LockController
import com.alvarotc.sleepnfc.core.Schedule
import com.alvarotc.sleepnfc.core.ScheduleFormat
import com.alvarotc.sleepnfc.core.ScheduleRules
import com.alvarotc.sleepnfc.core.StatsFormat
import com.alvarotc.sleepnfc.ui.components.ButtonKind
import com.alvarotc.sleepnfc.ui.components.CodeField
import com.alvarotc.sleepnfc.ui.components.SleepButton
import com.alvarotc.sleepnfc.ui.components.SleepChip
import com.alvarotc.sleepnfc.ui.theme.Sleep
import com.alvarotc.sleepnfc.ui.theme.SleepType
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private const val HOUR = 3_600_000L
private const val MINUTE = 60_000L
private const val DAY = 24 * HOUR

/** The card was tapped on a lock with a chosen duration. Nothing changes until "Unlock anyway". */
@Composable
fun ColumnScope.EarlyUnlockSheetContent(plannedMillis: Long, remainingMillis: Long, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val c = Sleep.colors
    Text("Unlock anyway?", color = c.text, style = SleepType.title)
    Text(
        "You set ${StatsFormat.compact(plannedMillis)} and ${StatsFormat.compact(remainingMillis)} are still left.",
        Modifier.padding(top = 4.dp, bottom = 18.dp), color = c.muted, style = SleepType.body,
    )
    SleepButton("Unlock anyway", onConfirm, kind = ButtonKind.Danger, block = true)
    Spacer(Modifier.height(10.dp))
    SleepButton("Keep locked", onCancel, kind = ButtonKind.Secondary, block = true)
}

/** Hours and minutes for the next lock. Up to 24 hours. */
@Composable
fun ColumnScope.CustomDurationSheetContent(initialMillis: Long?, onSubmit: (Long) -> Unit) {
    val c = Sleep.colors
    val initialMinutes = ((initialMillis ?: HOUR) / MINUTE).toInt()
    var hours by rememberSaveable { mutableStateOf((initialMinutes / 60).toString()) }
    var minutes by rememberSaveable { mutableStateOf((initialMinutes % 60).toString()) }
    val total = ((hours.toLongOrNull() ?: 0L) * 60L + (minutes.toLongOrNull() ?: 0L)) * MINUTE
    val valid = total in LockController.MIN_DURATION..LockController.MAX_DURATION
    Text("Custom time", color = c.text, style = SleepType.title)
    Text("How long to lock for, up to 24 hours.", Modifier.padding(top = 4.dp), color = c.muted, style = SleepType.body)
    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        CodeField(hours, { hours = it.filter(Char::isDigit).take(2) }, "0", Modifier.weight(1f), numeric = true)
        Text("h", color = c.muted, style = SleepType.row)
        CodeField(minutes, { minutes = it.filter(Char::isDigit).take(2) }, "0", Modifier.weight(1f), numeric = true)
        Text("min", color = c.muted, style = SleepType.row)
    }
    SleepButton(
        if (valid) "Lock for ${StatsFormat.compact(total)}" else "Set time", { onSubmit(total) },
        enabled = valid, block = true,
    )
}

private val strictChoices = listOf("1 day" to DAY, "3 days" to 3 * DAY, "1 week" to 7 * DAY)

/** Strict mode: emergency codes stop unlocking for the chosen time. */
@Composable
fun ColumnScope.StrictSheetContent(activeUntilMillis: Long?, zone: java.time.ZoneId, onConfirm: (Long) -> Unit) {
    val c = Sleep.colors
    var picked by rememberSaveable { mutableStateOf(0) }
    val (label, duration) = strictChoices[picked]
    Text("Strict mode", color = c.text, style = SleepType.title)
    Text(
        "While it's on, emergency codes won't unlock the phone. Your card still does. You can't turn it off early.",
        Modifier.padding(top = 4.dp), color = c.muted, style = SleepType.body,
    )
    if (activeUntilMillis != null) {
        Text(
            "On until ${StatsFormat.dateTime(activeUntilMillis, zone)}. You can only make it longer.",
            Modifier.padding(top = 8.dp), color = c.text, style = SleepType.bodySmall,
        )
    }
    Row(Modifier.padding(top = 18.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        strictChoices.forEachIndexed { i, (name, _) -> SleepChip(name, selected = i == picked, onClick = { picked = i }) }
    }
    SleepButton("Turn on for $label", { onConfirm(duration) }, block = true)
}

/** Weekly window for one profile: days, start, end. An end before the start runs into the next day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.ScheduleSheetContent(profileName: String, initial: Schedule?, onSave: (Schedule) -> Unit, onRemove: () -> Unit) {
    val c = Sleep.colors
    var daysMask by rememberSaveable { mutableStateOf(initial?.days?.fold(0) { a, d -> a or (1 shl (d.value - 1)) } ?: 0b0011111) }
    var start by rememberSaveable { mutableStateOf(initial?.startMinute ?: 22 * 60) }
    var end by rememberSaveable { mutableStateOf(initial?.endMinute ?: 7 * 60) }
    val days = DayOfWeek.entries.filter { daysMask and (1 shl (it.value - 1)) != 0 }.toSet()
    val schedule = Schedule(days, start, end)
    val valid = ScheduleRules.isValid(schedule)
    Text("Schedule", color = c.text, style = SleepType.title)
    Text(
        "$profileName locks by itself at the start and unlocks at the end. A lock that is already on stays as it is.",
        Modifier.padding(top = 4.dp), color = c.muted, style = SleepType.body,
    )
    Text("Days", Modifier.padding(top = 18.dp, bottom = 8.dp), color = c.muted, style = SleepType.label)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { d ->
            SleepChip(
                d.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), selected = d in days,
                onClick = { daysMask = daysMask xor (1 shl (d.value - 1)) }, small = true,
            )
        }
    }
    TimeInput("Starts", start, { start = it }, Modifier.padding(top = 18.dp))
    TimeInput("Ends", end, { end = it }, Modifier.padding(top = 10.dp))
    Text(
        when {
            days.isEmpty() -> "Pick at least one day."
            start == end -> "The end has to differ from the start."
            schedule.crossesMidnight -> "${ScheduleFormat.summary(schedule)}. Ends the next day."
            else -> ScheduleFormat.summary(schedule)
        },
        Modifier.padding(top = 12.dp, bottom = 14.dp), color = if (valid) c.muted else c.danger, style = SleepType.bodySmall,
    )
    SleepButton("Save schedule", { onSave(schedule) }, enabled = valid, block = true)
    if (initial != null) {
        Spacer(Modifier.height(10.dp))
        SleepButton("Remove schedule", onRemove, kind = ButtonKind.Secondary, block = true)
    }
}

/** HH and MM fields. [onChange] only fires for a valid time, so the caller's value is always usable. */
@Composable
private fun TimeInput(label: String, minuteOfDay: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Sleep.colors
    var hh by rememberSaveable { mutableStateOf("%02d".format(minuteOfDay / 60)) }
    var mm by rememberSaveable { mutableStateOf("%02d".format(minuteOfDay % 60)) }
    fun push() {
        val h = hh.toIntOrNull()
        val m = mm.toIntOrNull()
        if (h != null && m != null && h in 0..23 && m in 0..59) onChange(h * 60 + m)
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = c.text, style = SleepType.row)
        CodeField(hh, { hh = it.filter(Char::isDigit).take(2); push() }, "HH", Modifier.width(72.dp), numeric = true)
        Text(":", color = c.muted, style = SleepType.row)
        CodeField(mm, { mm = it.filter(Char::isDigit).take(2); push() }, "MM", Modifier.width(72.dp), numeric = true)
    }
}
