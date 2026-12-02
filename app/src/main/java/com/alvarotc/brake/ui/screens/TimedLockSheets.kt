package com.alvarotc.brake.ui.screens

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alvarotc.brake.R
import com.alvarotc.brake.core.LockController
import com.alvarotc.brake.core.Schedule
import com.alvarotc.brake.core.ScheduleFormat
import com.alvarotc.brake.core.ScheduleRules
import com.alvarotc.brake.core.StatsFormat
import com.alvarotc.brake.i18n.asString
import com.alvarotc.brake.ui.components.BrakeButton
import com.alvarotc.brake.ui.components.BrakeChip
import com.alvarotc.brake.ui.components.ButtonKind
import com.alvarotc.brake.ui.components.CodeField
import com.alvarotc.brake.ui.theme.Brake
import com.alvarotc.brake.ui.theme.BrakeType
import java.time.DayOfWeek

private const val HOUR = 3_600_000L
private const val MINUTE = 60_000L
private const val DAY = 24 * HOUR

/** The card was tapped on a lock with a chosen duration. Nothing changes until "Unlock anyway". */
@Composable
fun ColumnScope.EarlyUnlockSheetContent(plannedMillis: Long, remainingMillis: Long, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val c = Brake.colors
    Text(stringResource(R.string.timed_unlock_anyway_title), color = c.text, style = BrakeType.title)
    Text(
        stringResource(R.string.timed_unlock_anyway_body, StatsFormat.compact(plannedMillis), StatsFormat.compact(remainingMillis)),
        Modifier.padding(top = 4.dp, bottom = 18.dp), color = c.muted, style = BrakeType.body,
    )
    BrakeButton(stringResource(R.string.timed_unlock_anyway), onConfirm, kind = ButtonKind.Danger, block = true)
    Spacer(Modifier.height(10.dp))
    BrakeButton(stringResource(R.string.timed_keep_locked), onCancel, kind = ButtonKind.Secondary, block = true)
}

/** Hours and minutes for the next lock. Up to 24 hours. */
@Composable
fun ColumnScope.CustomDurationSheetContent(initialMillis: Long?, onSubmit: (Long) -> Unit) {
    val c = Brake.colors
    val initialMinutes = ((initialMillis ?: HOUR) / MINUTE).toInt()
    var hours by rememberSaveable { mutableStateOf((initialMinutes / 60).toString()) }
    var minutes by rememberSaveable { mutableStateOf((initialMinutes % 60).toString()) }
    val total = ((hours.toLongOrNull() ?: 0L) * 60L + (minutes.toLongOrNull() ?: 0L)) * MINUTE
    val valid = total in LockController.MIN_DURATION..LockController.MAX_DURATION
    Text(stringResource(R.string.timed_custom_title), color = c.text, style = BrakeType.title)
    Text(stringResource(R.string.timed_custom_body), Modifier.padding(top = 4.dp), color = c.muted, style = BrakeType.body)
    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        CodeField(hours, { hours = it.filter(Char::isDigit).take(2) }, "0", Modifier.weight(1f), numeric = true)
        Text(stringResource(R.string.timed_unit_h), color = c.muted, style = BrakeType.row)
        CodeField(minutes, { minutes = it.filter(Char::isDigit).take(2) }, "0", Modifier.weight(1f), numeric = true)
        Text(stringResource(R.string.timed_unit_min), color = c.muted, style = BrakeType.row)
    }
    BrakeButton(
        if (valid) stringResource(R.string.home_lock_for_duration, StatsFormat.compact(total)) else stringResource(R.string.timed_set_time), { onSubmit(total) },
        enabled = valid, block = true,
    )
}

private val strictChoices = listOf(R.string.timed_strict_1d to DAY, R.string.timed_strict_3d to 3 * DAY, R.string.timed_strict_1w to 7 * DAY)

/** Strict mode: emergency codes stop unlocking for the chosen time. */
@Composable
fun ColumnScope.StrictSheetContent(activeUntilMillis: Long?, zone: java.time.ZoneId, onConfirm: (Long) -> Unit) {
    val c = Brake.colors
    var picked by rememberSaveable { mutableStateOf(0) }
    val (labelRes, duration) = strictChoices[picked]
    val label = stringResource(labelRes)
    Text(stringResource(R.string.settings_strict), color = c.text, style = BrakeType.title)
    Text(
        stringResource(R.string.timed_strict_body),
        Modifier.padding(top = 4.dp), color = c.muted, style = BrakeType.body,
    )
    if (activeUntilMillis != null) {
        Text(
            stringResource(R.string.timed_strict_active, StatsFormat.dateTime(activeUntilMillis, zone)),
            Modifier.padding(top = 8.dp), color = c.text, style = BrakeType.bodySmall,
        )
    }
    Row(Modifier.padding(top = 18.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        strictChoices.forEachIndexed { i, (name, _) -> BrakeChip(stringResource(name), selected = i == picked, onClick = { picked = i }) }
    }
    BrakeButton(stringResource(R.string.timed_strict_turn_on, label), { onConfirm(duration) }, block = true)
}

/** Weekly window for one profile: days, start, end. An end before the start runs into the next day. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.ScheduleSheetContent(profileName: String, initial: Schedule?, onSave: (Schedule) -> Unit, onRemove: () -> Unit) {
    val c = Brake.colors
    var daysMask by rememberSaveable { mutableStateOf(initial?.days?.fold(0) { a, d -> a or (1 shl (d.value - 1)) } ?: 0b0011111) }
    var start by rememberSaveable { mutableStateOf(initial?.startMinute ?: 22 * 60) }
    var end by rememberSaveable { mutableStateOf(initial?.endMinute ?: 7 * 60) }
    val days = DayOfWeek.entries.filter { daysMask and (1 shl (it.value - 1)) != 0 }.toSet()
    val schedule = Schedule(days, start, end)
    val valid = ScheduleRules.isValid(schedule)
    Text(stringResource(R.string.picker_schedule), color = c.text, style = BrakeType.title)
    Text(
        stringResource(R.string.timed_schedule_body, profileName),
        Modifier.padding(top = 4.dp), color = c.muted, style = BrakeType.body,
    )
    Text(stringResource(R.string.timed_days), Modifier.padding(top = 18.dp, bottom = 8.dp), color = c.muted, style = BrakeType.label)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DayOfWeek.entries.forEach { d ->
            BrakeChip(
                ScheduleFormat.dayShort(d), selected = d in days,
                onClick = { daysMask = daysMask xor (1 shl (d.value - 1)) }, small = true,
            )
        }
    }
    TimeInput(stringResource(R.string.timed_starts), start, { start = it }, Modifier.padding(top = 18.dp))
    TimeInput(stringResource(R.string.timed_ends), end, { end = it }, Modifier.padding(top = 10.dp))
    Text(
        when {
            days.isEmpty() -> stringResource(R.string.timed_pick_day)
            start == end -> stringResource(R.string.timed_end_differs)
            schedule.crossesMidnight -> stringResource(R.string.timed_ends_next_day, ScheduleFormat.summary(schedule).asString())
            else -> ScheduleFormat.summary(schedule).asString()
        },
        Modifier.padding(top = 12.dp, bottom = 14.dp), color = if (valid) c.muted else c.danger, style = BrakeType.bodySmall,
    )
    BrakeButton(stringResource(R.string.timed_save_schedule), { onSave(schedule) }, enabled = valid, block = true)
    if (initial != null) {
        Spacer(Modifier.height(10.dp))
        BrakeButton(stringResource(R.string.timed_remove_schedule), onRemove, kind = ButtonKind.Secondary, block = true)
    }
}

/** HH and MM fields. [onChange] only fires for a valid time, so the caller's value is always usable. */
@Composable
private fun TimeInput(label: String, minuteOfDay: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Brake.colors
    var hh by rememberSaveable { mutableStateOf("%02d".format(minuteOfDay / 60)) }
    var mm by rememberSaveable { mutableStateOf("%02d".format(minuteOfDay % 60)) }
    fun push() {
        val h = hh.toIntOrNull()
        val m = mm.toIntOrNull()
        if (h != null && m != null && h in 0..23 && m in 0..59) onChange(h * 60 + m)
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = c.text, style = BrakeType.row)
        CodeField(hh, { hh = it.filter(Char::isDigit).take(2); push() }, stringResource(R.string.timed_hh), Modifier.width(72.dp), numeric = true)
        Text(":", color = c.muted, style = BrakeType.row)
        CodeField(mm, { mm = it.filter(Char::isDigit).take(2); push() }, stringResource(R.string.timed_mm), Modifier.width(72.dp), numeric = true)
    }
}
