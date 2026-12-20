package io.ride.trainer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.ride.trainer.data.DayState
import io.ride.trainer.data.PlanDay
import io.ride.trainer.data.PlanGenerator
import io.ride.trainer.data.Workout
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val shortDateFormat = DateTimeFormatter.ofPattern("EEE d MMM")

/** "Thu 7 Jan". */
fun shortDate(d: LocalDate): String = shortDateFormat.format(d)

/** "Mon" … "Sun" for weekday 1–7. */
fun weekdayName(d: Int): String = DayOfWeek.of(d).getDisplayName(TextStyle.SHORT, Locale.getDefault())

/** PLAN-26: "Moved from Thu" for a moved day, else null. */
fun movedFrom(day: PlanDay): String? =
    if (day.moved) "Moved from ${weekdayName(day.plannedDate.dayOfWeek.value)}" else null

/** "45 min", "1 h 30 min". */
fun workoutLength(w: Workout): String = PlanGenerator.hoursText((w.totalSec + 30) / 60)

/** LOOK-15: a plan day's state: done, today, upcoming, missed, or (null) a rest day. */
@Composable
fun DayMark(state: DayState?, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier.size(22.dp)) {
        val r = size.minDimension / 2
        val ring = Stroke(2.dp.toPx())
        when (state) {
            DayState.Done -> {
                drawCircle(Palette.accent, r)
                val w = 2.dp.toPx()
                drawLine(Palette.onAccent, Offset(r * 0.55f, r * 1.05f), Offset(r * 0.9f, r * 1.4f), w, StrokeCap.Round)
                drawLine(Palette.onAccent, Offset(r * 0.9f, r * 1.4f), Offset(r * 1.5f, r * 0.7f), w, StrokeCap.Round)
            }
            DayState.Today -> drawCircle(Palette.accentBright, r - ring.width / 2, style = ring)
            DayState.Upcoming -> drawCircle(Palette.outline, r - ring.width / 2, style = ring)
            DayState.Missed -> {
                val w = 2.dp.toPx()
                val a = r * 0.55f
                val b = r * 1.45f
                drawLine(muted, Offset(a, a), Offset(b, b), w, StrokeCap.Round)
                drawLine(muted, Offset(b, a), Offset(a, b), w, StrokeCap.Round)
            }
            null -> drawCircle(Palette.line, 3.dp.toPx())
        }
    }
}

/** PLAN-12, HIST-19: one scheduled day: when, which workout, its length and shape, and its state. */
@Composable
fun PlanDayRow(
    whenText: String,
    workout: Workout,
    state: DayState?,
    onRide: (() -> Unit)?,
    onClick: (() -> Unit)? = null,
    subtitle: String? = null,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state != null) {
            DayMark(state)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "$whenText · ${workoutLength(workout)}",
                style = MaterialTheme.typography.labelMedium, color = muted, maxLines = 1,
            )
            Text(workout.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1) }
            ZoneBar(workout.segments, Modifier.padding(top = 2.dp))
        }
        if (onRide != null) {
            Spacer(Modifier.width(10.dp))
            Button(onClick = onRide) { Text("Ride") }
        }
    }
}

/** A button showing [date] that opens a date picker. Only dates passing [allowed] can be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateButton(date: LocalDate, onDate: (LocalDate) -> Unit, allowed: (LocalDate) -> Boolean = { true }, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = modifier) { Text(shortDate(date) + " " + date.year) }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = allowed(utcDate(utcTimeMillis))
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                DialogButton("OK") {
                    state.selectedDateMillis?.let { onDate(utcDate(it)) }
                    open = false
                }
            },
            dismissButton = { DialogButton("Cancel") { open = false } },
        ) { DatePicker(state) }
    }
}

private fun utcDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
