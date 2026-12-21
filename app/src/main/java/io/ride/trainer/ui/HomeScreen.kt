package io.ride.trainer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.text.style.TextOverflow
import io.ride.trainer.data.weekText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.ble.Link
import io.ride.trainer.data.PlanDay
import io.ride.trainer.data.PlanRun
import io.ride.trainer.data.Segment
import io.ride.trainer.data.Workout
import io.ride.trainer.data.formatDuration
import io.ride.trainer.ride.FREE_RIDE_NAME
import java.time.LocalDate

/**
 * HOME-1: the training plan (HOME-3) and the workouts with Just ride first (HOME-4), scrolling, with the device statuses
 * pinned at the bottom (BIKE-15).
 */
@Composable
fun HomeScreen(
    vm: AppViewModel,
    onFreeRide: () -> Unit,
    onRide: (workoutId: String) -> Unit,
    onEdit: (workoutId: String) -> Unit,
    onPlanDay: (runId: String, key: String) -> Unit,
    /** PLAN-23: shows [AppViewModel.preview]. */
    onPreview: () -> Unit,
    onPlans: () -> Unit,
    onGenerate: () -> Unit,
    onNewBlank: () -> Unit,
    onDevices: () -> Unit,
    onHeartRate: () -> Unit,
) {
    val workouts by vm.workouts.workouts.collectAsStateWithLifecycle()
    val plans by vm.plans.plans.collectAsStateWithLifecycle()
    val runs by vm.plans.runs.collectAsStateWithLifecycle()
    val today = vm.today()
    val run = remember(runs, today) { vm.plans.active(today) }
    var confirmDelete by remember { mutableStateOf<Workout?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }

    Scaffold { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    if (run != null) {
                        ActivePlanSection(
                            run = run,
                            today = today,
                            onTitle = onPlans,
                            onRide = { day -> onPlanDay(run.id, day.key) },
                            onPreview = { day ->
                                vm.preview.value = AppViewModel.Preview(day.workout, run.id, day.key)
                                onPreview()
                            },
                        )
                    } else {
                        NoPlanSection(hasPlans = plans.isNotEmpty(), onGenerate, onNewBlank, onPlans)
                    }
                }
                // HOME-4: the workouts, to ride or manage.
                item {
                    Text("Start a one-off workout", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                }
                // HOME-4: a free ride (RIDE-1), first in the list.
                item {
                    WorkoutCard(
                        FREE_RIDE_NAME, "No set workout · ride as long as you like", segments = null,
                        onClick = onFreeRide, onRide = onFreeRide,
                    )
                }
                items(workouts, key = { it.id }) { p ->
                    WorkoutRow(
                        workout = p,
                        // HOME-5: the row previews; only Ride rides.
                        onOpen = {
                            vm.preview.value = AppViewModel.Preview(p, oneOff = true)
                            onPreview()
                        },
                        onRide = { onRide(p.id) },
                        onEdit = { onEdit(p.id) },
                        onDuplicate = { vm.workouts.duplicate(p.id) },
                        onDelete = { confirmDelete = p },
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onEdit(Routes.NEW) }) { Text("New workout format") }
                        OutlinedButton(onClick = { confirmRestore = true }) { Text("Restore starter workouts") }
                    }
                }
            }
            // BIKE-15: device statuses pinned to the bottom of the page.
            DeviceStatusRow(vm, onDevices, onHeartRate, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }

    // PROG-8
    confirmDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete \"${p.name}\"?") },
            text = { Text("This can't be undone. Training plans keep their own copies.") },
            confirmButton = {
                DialogButton("Delete") { vm.workouts.delete(p.id); confirmDelete = null }
            },
            dismissButton = { DialogButton("Cancel") { confirmDelete = null } },
        )
    }

    // PROG-22
    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Restore starter workouts?") },
            text = { Text("This adds back any starter workout that's missing. Your other workouts aren't changed.") },
            confirmButton = { DialogButton("Restore") { confirmRestore = false; vm.workouts.restoreDefaults() } },
            dismissButton = { DialogButton("Cancel") { confirmRestore = false } },
        )
    }
}

/** HOME-3: how many upcoming workouts Home lists. */
private const val UPCOMING_ON_HOME = 3

/** HOME-3: the active plan's name and week, and its next workouts. Today's rows can be ridden straight away. */
@Composable
private fun ActivePlanSection(
    run: PlanRun,
    today: LocalDate,
    onTitle: () -> Unit,
    onRide: (PlanDay) -> Unit,
    onPreview: (PlanDay) -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val upcoming = run.upcoming(today, UPCOMING_ON_HOME)
    val todays = run.daysOn(today)
    RideCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(Modifier.fillMaxWidth().clickable(onClick = onTitle)) {
                Text(
                    run.planName,
                    style = MaterialTheme.typography.titleLarge,
                    color = Palette.accentBright,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                run.weekOf(today)?.let { Text(run.weekText(it), style = MaterialTheme.typography.bodyMedium, color = muted) }
            }
            HorizontalDivider(color = Palette.line, modifier = Modifier.padding(vertical = 6.dp))
            if (todays.isNotEmpty() && todays.all { it.done }) {
                Text("Done for today", style = MaterialTheme.typography.titleSmall)
            }
            if (upcoming.isEmpty()) {
                Text("No workouts left in this plan", color = muted)
            }
            upcoming.forEach { day ->
                val isToday = day.localDate == today
                PlanDayRow(
                    whenText = if (isToday) "Today" else shortDate(day.localDate),
                    workout = day.workout,
                    state = null,
                    onRide = if (isToday) ({ onRide(day) }) else null,
                    onClick = { onPreview(day) },
                )
            }
        }
    }
}

/** HOME-3: with no active plan, ways to start one. */
@Composable
private fun NoPlanSection(hasPlans: Boolean, onGenerate: () -> Unit, onNewBlank: () -> Unit, onPlans: () -> Unit) {
    RideCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Start a new training plan", style = MaterialTheme.typography.titleLarge)
            Text(
                "A training plan schedules workouts over several weeks, building up gradually with easier weeks to recover.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onGenerate, modifier = Modifier.fillMaxWidth()) { Text("Make a plan for me") }
            OutlinedButton(onClick = onNewBlank, modifier = Modifier.fillMaxWidth()) { Text("Start from scratch") }
            if (hasPlans) TextButton(onClick = onPlans) { Text("Choose a saved plan") }
        }
    }
}

/** BIKE-15: a device's state on Home, with its colour and one-word status. */
enum class DeviceState(val word: String) {
    Connected("Connected"),
    Connecting("Connecting"),
    Waiting("Waiting"),
    Offline("Offline"),
    Setup("Setup"),
}

/**
 * BIKE-15: the state shown for a device. [hasReading] is null for devices without readings (the bike);
 * for heart rate it says whether there's a fresh reading.
 */
fun deviceState(link: Link, remembered: Boolean, hasReading: Boolean? = null): DeviceState = when {
    link == Link.Connected && hasReading != false -> DeviceState.Connected
    link == Link.Connected -> DeviceState.Waiting
    link == Link.Connecting -> DeviceState.Connecting
    remembered -> DeviceState.Offline
    else -> DeviceState.Setup
}

@Composable
private fun DeviceState.color(): Color = when (this) {
    DeviceState.Connected -> TargetColors.good
    DeviceState.Connecting, DeviceState.Waiting -> TargetColors.near
    DeviceState.Offline -> TargetColors.off
    DeviceState.Setup -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** BIKE-15: one icon and word per device, coloured by its state. Tapping opens that device's Devices panel. */
@Composable
private fun DeviceStatusRow(vm: AppViewModel, onDevices: () -> Unit, onHeartRate: () -> Unit, modifier: Modifier = Modifier) {
    val status by vm.bike.status.collectAsStateWithLifecycle()
    val hrStatus by vm.heartRate.status.collectAsStateWithLifecycle()
    val bpm by vm.sensorBpm.collectAsStateWithLifecycle()

    val bike = deviceState(status.link, vm.bike.savedAddress != null)
    val hr = deviceState(hrStatus.link, vm.heartRate.savedAddress != null, hasReading = bpm != null)
    val hrWord = if (hr == DeviceState.Connected) "$bpm bpm" else hr.word

    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
    ) {
        StatusChip(RideIcons.Bike, bike.color(), "Bike", bike.word, onClick = onDevices)
        StatusChip(RideIcons.Heart, hr.color(), "Heart rate", hrWord, onClick = onHeartRate)
    }
}

@Composable
private fun StatusChip(icon: ImageVector, color: Color, device: String, word: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$device: $word" }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text(word, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WorkoutRow(
    workout: Workout,
    onOpen: () -> Unit,
    onRide: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    WorkoutCard(
        name = workout.name,
        line = "${formatDuration(workout.totalSec)} · ${workout.segments.size} segments",
        segments = workout.segments,
        onClick = onOpen,
        onRide = onRide,
    ) {
        TextButton(onClick = onEdit) { Text("Edit") }
        Box {
            TextButton(onClick = { menu = true }) { Text("⋮") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

/**
 * HOME-4: one ridable row: name, a line under it, the zone bar if it has [segments], any [actions], and Ride.
 * Tapping the row does [onClick]: a preview for a workout (HOME-5), a free ride for Just ride.
 */
@Composable
private fun WorkoutCard(
    name: String,
    line: String,
    segments: List<Segment>?,
    onClick: () -> Unit,
    onRide: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
) {
    RideCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // HOME-4, LOOK-14: the workout's shape by zone.
                segments?.let { ZoneBar(it, Modifier.padding(top = 6.dp)) }
            }
            actions()
            Button(onClick = onRide) { Text("Ride") }
        }
    }
}
