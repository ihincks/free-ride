package io.ride.trainer.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import io.ride.trainer.data.DayState
import io.ride.trainer.data.PlanDay
import io.ride.trainer.data.PlanRun
import io.ride.trainer.data.Zones
import io.ride.trainer.data.state
import io.ride.trainer.data.weekText
import io.ride.trainer.data.monthGrid
import io.ride.trainer.data.ridesByDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val selectedDayFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)

/** HIST-16: the Calendar tab, with a List/Month toggle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryTab(vm: AppViewModel, onOpen: (String) -> Unit, onRideDay: (runId: String, date: String) -> Unit, onPreview: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            listOf("List" to false, "Month" to true).forEachIndexed { i, (label, month) ->
                SegmentedButton(
                    selected = vm.historyMonth == month,
                    onClick = { vm.historyMonth = month },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label) }
            }
        }
        Box(Modifier.weight(1f)) {
            if (vm.historyMonth) HistoryCalendarScreen(vm, onOpen, onRideDay, onPreview) else HistoryScreen(vm, onOpen)
        }
    }
}

/** A plan day on the calendar, with the run it belongs to (HIST-18). */
private data class CalendarDay(val run: PlanRun, val day: PlanDay)

/** HIST-12, HIST-13, HIST-17 to HIST-19. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryCalendarScreen(
    vm: AppViewModel,
    onOpen: (String) -> Unit,
    onRideDay: (runId: String, date: String) -> Unit,
    /** PLAN-23: shows [AppViewModel.preview]. */
    onPreview: () -> Unit,
) {
    val rides by vm.history.rides.collectAsStateWithLifecycle()
    val runs by vm.plans.runs.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val thisMonth = YearMonth.from(today)
    // Saved as plain numbers so they survive the ride detail screen and configuration changes.
    var monthIndex by rememberSaveable { mutableIntStateOf(thisMonth.year * 12 + thisMonth.monthValue - 1) }
    var selectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val month = YearMonth.of(monthIndex / 12, monthIndex % 12 + 1)
    val selected = selectedEpochDay?.let(LocalDate::ofEpochDay)

    val byDay = remember(rides, zone) { ridesByDay(rides, zone) }
    val active = remember(runs, today) { vm.plans.active(today) }
    // HIST-18: every run's days; the active run wins if two share a date. PLAN-25: a date can have several.
    val planDays = remember(runs, active) {
        val all = runs.filter { it.id != active?.id } + listOfNotNull(active)
        val map = mutableMapOf<LocalDate, List<CalendarDay>>()
        all.forEach { r ->
            r.days.groupBy { it.localDate }.forEach { (d, ds) -> map[d] = ds.sortedBy { it.key }.map { CalendarDay(r, it) } }
        }
        map
    }
    val events = remember(runs) { runs.mapNotNull { r -> r.event?.let(LocalDate::parse) }.toSet() }
    // HIST-17: as far ahead as the active plan's last day.
    val lastMonth = active?.days?.maxOfOrNull { it.localDate }?.let(YearMonth::from)?.takeIf { it > thisMonth } ?: thisMonth
    val grid = remember(month) { monthGrid(month, DayOfWeek.MONDAY) }

    Scaffold { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { monthIndex -= 1 }) { Text("‹") }
                    Text(
                        monthFormat.format(month),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { monthIndex += 1 }, enabled = month < lastMonth) { Text("›") }
                }
            }
            item {
                Row(Modifier.fillMaxWidth()) {
                    DayOfWeek.entries.forEach { d ->
                        Text(
                            d.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            items(grid.chunked(7)) { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(1.dp), contentAlignment = Alignment.Center) {
                            if (day != null) {
                                // PLAN-25: the date's first workout not done, or done if all are.
                                val planned = planDays[day].orEmpty()
                                val notDone = planned.filter { !it.day.done }
                                val state = notDone.firstOrNull()?.day?.state(today) ?: planned.firstOrNull()?.let { DayState.Done }
                                DayCell(
                                    day = day,
                                    hasRides = byDay.containsKey(day),
                                    scheduledZone = if (state == DayState.Today || state == DayState.Upcoming)
                                        notDone.maxOf { Zones.hardest(it.day.workout.segments) ?: 0 } else null,
                                    missed = state == DayState.Missed,
                                    event = day in events,
                                    isToday = day == today,
                                    isSelected = day == selected,
                                    onClick = { selectedEpochDay = day.toEpochDay() },
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    selected?.let { selectedDayFormat.format(it) } ?: "Tap a day to see its rides.",
                    style = if (selected != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                    color = if (selected != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            val dayRides = selected?.let { byDay[it] }.orEmpty()
            // HIST-19: the day's scheduled workouts above its rides (PLAN-25: in the order planned).
            val plannedDays = selected?.let { planDays[it] }.orEmpty()
            plannedDays.forEach { planned ->
                item(key = "plan-${planned.run.id}-${planned.day.key}") {
                    val st = planned.day.state(today)
                    RideCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            PlanDayRow(
                                whenText = when (st) {
                                    DayState.Done -> "Done"
                                    DayState.Today -> "Today"
                                    DayState.Upcoming -> "Coming up"
                                    DayState.Missed -> "Missed"
                                },
                                workout = planned.day.workout,
                                state = st,
                                subtitle = listOfNotNull(
                                    planned.run.planName, planned.run.weekText(planned.day.week), movedFrom(planned.day),
                                ).joinToString(" · "),
                                // Only the active plan's days can be ridden; ended plans' days are a record.
                                onRide = if (!planned.day.done && planned.run.id == active?.id)
                                    ({ onRideDay(planned.run.id, planned.day.key) }) else null,
                                onClick = {
                                    vm.preview.value = AppViewModel.Preview(
                                        planned.day.workout, planned.run.id.takeIf { it == active?.id }, planned.day.key,
                                    )
                                    onPreview()
                                },
                            )
                        }
                    }
                }
            }
            // HIST-19: a day still to come with a workout doesn't need "no rides".
            val upcoming = selected != null && plannedDays.isNotEmpty() && !selected.isBefore(today)
            if (selected != null && dayRides.isEmpty() && !upcoming) {
                item {
                    Text("No rides on this day.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(dayRides, key = { it.id }) { r -> RideRow(r) { onOpen(r.id) } }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    hasRides: Boolean,
    /** HIST-18: a workout still to ride: its hardest zone (0 for none), for the ring's colour. */
    scheduledZone: Int?,
    missed: Boolean,
    event: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // Rings sit outside the fill, with a gap, so they show on filled days too.
    val ring = when {
        isSelected -> Modifier.border(2.dp, colors.onSurface, CircleShape)
        isToday -> Modifier.border(2.dp, colors.primary, CircleShape) // HIST-12
        else -> Modifier
    }
    var m = Modifier.fillMaxSize().then(ring).padding(4.dp).clip(CircleShape)
    if (hasRides) m = m.background(colors.primary) // HIST-12
    else if (scheduledZone != null) m = m.border(2.dp, if (scheduledZone > 0) ZoneColors.of(scheduledZone) else colors.outline, CircleShape) // HIST-18
    m = m.clickable(onClick = onClick) // HIST-13: any day can be selected
    Box(m, contentAlignment = Alignment.Center) {
        Text(
            day.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyLarge,
            color = if (hasRides) colors.onPrimary else colors.onSurface,
        )
        if (missed && !hasRides) {
            Text("×", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant,
                modifier = Modifier.align(Alignment.BottomCenter))
        }
        if (event) {
            Text("⚑", style = MaterialTheme.typography.labelSmall, color = Palette.accentBright,
                modifier = Modifier.align(Alignment.TopEnd))
        }
    }
}
