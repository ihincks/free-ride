package io.ride.trainer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.text.style.TextOverflow
import io.ride.trainer.data.weekText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import io.ride.trainer.data.Workout
import io.ride.trainer.data.formatDuration

/** HOME-1: free ride, workouts, and the training plan, under the device status icons (BIKE-15). */
@Composable
fun HomeScreen(
    vm: AppViewModel,
    onFreeRide: () -> Unit,
    onWorkouts: () -> Unit,
    onPlanDay: (runId: String, date: String) -> Unit,
    onPlans: () -> Unit,
    onDevices: () -> Unit,
    onHeartRate: () -> Unit,
) {
    val workouts by vm.workouts.workouts.collectAsStateWithLifecycle()
    val runs by vm.plans.runs.collectAsStateWithLifecycle()
    val today = vm.today()
    val run = remember(runs, today) { vm.plans.active(today) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Scaffold { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DeviceStatusRow(vm, onDevices, onHeartRate)
            Button(onClick = onFreeRide, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text("Free ride", style = MaterialTheme.typography.titleMedium)
            }
            ActionCard(
                title = "Workouts",
                line = "${workouts.size} saved · choose one to ride, or make your own",
                onClick = onWorkouts,
            )
            // HOME-1: the plan card follows the active plan. PLAN-25: today's first workout not done.
            val todays = run?.daysOn(today).orEmpty()
            val todayDay = todays.firstOrNull { !it.done }
            val next = run?.next(today)
            when {
                run != null && todayDay != null -> ActionCard(
                    title = "Today: ${todayDay.workout.name} · ${workoutLength(todayDay.workout)}",
                    line = run.weekText(todayDay.week),
                    onClick = { onPlanDay(run.id, todayDay.key) },
                    bar = { ZoneBar(todayDay.workout.segments) },
                )
                run != null -> ActionCard(
                    title = if (todays.isNotEmpty()) "Done for today" else "Rest day",
                    line = next?.let { "Next: ${weekdayName(it.localDate.dayOfWeek.value)} · ${it.workout.name} · ${workoutLength(it.workout)}" }
                        ?: run.planName,
                    onClick = onPlans,
                )
                else -> ActionCard(
                    title = "Choose a training plan",
                    line = "Weeks of workouts that build up gradually",
                    onClick = onPlans,
                )
            }
            run?.let { Text(it.planName, color = muted, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** HOME-1: a large tappable card with a title and one line under it. */
@Composable
private fun ActionCard(title: String, line: String, onClick: () -> Unit, bar: (@Composable () -> Unit)? = null) {
    RideCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            bar?.invoke()
        }
    }
}

/** PROG-19: every workout, to ride or manage. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutsScreen(
    vm: AppViewModel,
    onRide: (String) -> Unit,
    onEdit: (String) -> Unit,
    onBack: () -> Unit,
) {
    val workouts by vm.workouts.workouts.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<Workout?>(null) }

    Scaffold(
        topBar = {
            ForestHeader(skyline = 8.dp) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { Text("Workouts") },
                    navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                    actions = { OutlinedButton(onClick = { onEdit(Routes.NEW) }) { Text("New workout") } },
                )
            }
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(workouts, key = { it.id }) { p ->
                WorkoutRow(
                    workout = p,
                    onRide = { onRide(p.id) },
                    onEdit = { onEdit(p.id) },
                    onDuplicate = { vm.workouts.duplicate(p.id) },
                    onDelete = { confirmDelete = p },
                )
            }
            item {
                TextButton(onClick = { vm.workouts.restoreDefaults() }) { Text("Restore starter workouts") }
            }
        }
    }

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
}

/** BIKE-15: one icon per device, coloured by its state. Tapping opens that device's Devices panel. */
@Composable
private fun DeviceStatusRow(vm: AppViewModel, onDevices: () -> Unit, onHeartRate: () -> Unit) {
    val status by vm.bike.status.collectAsStateWithLifecycle()
    val hrStatus by vm.heartRate.status.collectAsStateWithLifecycle()
    val bpm by vm.sensorBpm.collectAsStateWithLifecycle()
    val unset = MaterialTheme.colorScheme.onSurfaceVariant

    val bikeColor = when {
        status.link == Link.Connected -> TargetColors.good
        status.link == Link.Connecting -> TargetColors.near
        vm.bike.savedAddress != null -> TargetColors.off
        else -> unset
    }
    val bikeState = when {
        status.link == Link.Connected -> "connected"
        status.link == Link.Connecting -> "connecting"
        vm.bike.savedAddress != null -> "not connected"
        else -> "not set up"
    }
    val hrColor = when {
        hrStatus.link == Link.Connected && bpm != null -> TargetColors.good
        hrStatus.link != Link.Disconnected -> TargetColors.near
        vm.heartRate.savedAddress != null -> TargetColors.off
        else -> unset
    }
    val hrState = when {
        hrStatus.link == Link.Connected && bpm != null -> "$bpm bpm"
        hrStatus.link == Link.Connected -> "connected, no reading"
        hrStatus.link == Link.Connecting -> "connecting"
        vm.heartRate.savedAddress != null -> "not connected"
        else -> "not set up"
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusChip(RideIcons.Bike, bikeColor, "Bike: $bikeState", label = null, onClick = onDevices)
        StatusChip(RideIcons.Heart, hrColor, "Heart rate: $hrState", label = bpm?.toString(), onClick = onHeartRate)
    }
}

@Composable
private fun StatusChip(icon: ImageVector, color: Color, description: String, label: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
        if (label != null) {
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun WorkoutRow(
    workout: Workout,
    onRide: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    RideCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onRide)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(workout.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${formatDuration(workout.totalSec)} · ${workout.segments.size} segments",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // PROG-19, LOOK-14: the workout's shape by zone.
                ZoneBar(workout.segments, Modifier.padding(top = 6.dp))
            }
            TextButton(onClick = onEdit) { Text("Edit") }
            Box {
                TextButton(onClick = { menu = true }) { Text("⋮") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                }
            }
            Button(onClick = onRide) { Text("Ride") }
        }
    }
}
