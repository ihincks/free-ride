package io.ride.trainer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.data.PlanRun
import io.ride.trainer.data.Segment
import io.ride.trainer.data.Zones
import io.ride.trainer.data.weekText
import io.ride.trainer.ride.shortDuration
import java.time.LocalDate

/** PLAN-23: a workout seen in advance: when it's scheduled, its terrain, and its segments. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutPreviewScreen(
    vm: AppViewModel,
    onRide: (runId: String, date: String) -> Unit,
    onRideWorkout: (workoutId: String) -> Unit,
    onBack: () -> Unit,
) {
    val preview by vm.preview.collectAsStateWithLifecycle()
    val runs by vm.plans.runs.collectAsStateWithLifecycle()
    val maxHr by vm.settings.maxHr.collectAsStateWithLifecycle()
    val p = preview
    val today = vm.today()
    val run = p?.runId?.let { id -> runs.firstOrNull { it.id == id } }?.takeIf { it.active(today) }
    val day = p?.key?.let { k -> run?.day(k) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // PLAN-24: where the day can move to; empty if it can't.
    val targets = if (run != null && day != null) run.moveTargets(day.key, today) else emptyList()
    var moving by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            ForestHeader(skyline = 8.dp) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { Text(p?.workout?.name ?: "Workout") },
                    navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                )
            }
        },
    ) { pad ->
        if (p == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("Nothing to show.") }
            return@Scaffold
        }
        val w = p.workout
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        listOfNotNull(
                            workoutLength(w),
                            day?.let { shortDate(it.localDate) },
                            if (run != null && day != null) run.weekText(day.week) else null,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    day?.let(::movedFrom)?.let { Text(it, color = muted) }
                    if (day?.done == true) Text("Done", color = Palette.accentBright)
                    // HOME-5: a one-off workout from Home.
                    if (p.oneOff) Button(onClick = { onRideWorkout(w.id) }) { Text("Ride") }
                    if (run != null && day != null && !day.done) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onRide(run.id, day.key) }) { Text("Ride") }
                            if (targets.isNotEmpty()) OutlinedButton(onClick = { moving = true }) { Text("Move") }
                        }
                    }
                }
            }
            item { WorkoutTerrain(w.segments, Modifier.fillMaxWidth().height(170.dp)) }
            item { ZoneBar(w.segments) }
            itemsIndexed(w.segments, key = { i, s -> "${s.id}$i" }) { i, s ->
                Column {
                    if (i > 0) HorizontalDivider(color = Palette.line)
                    SegmentLine(s, maxHr, muted)
                }
            }
        }
    }

    if (moving && run != null && day != null) {
        MoveDayDialog(
            run = run,
            targets = targets,
            onMove = { date ->
                vm.plans.moveDay(day.key, date, today)
                moving = false
            },
            onDismiss = { moving = false },
        )
    }
}

/** PLAN-24: the dates a day can move to, each with what's already on it. */
@Composable
private fun MoveDayDialog(run: PlanRun, targets: List<LocalDate>, onMove: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to") },
        text = {
            Column {
                targets.forEach { date ->
                    val on = run.daysOn(date)
                    Column(Modifier.fillMaxWidth().clickable { onMove(date) }.padding(vertical = 10.dp)) {
                        Text(shortDate(date), style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (on.isEmpty()) "Rest" else on.joinToString(", ") { it.workout.name },
                            style = MaterialTheme.typography.bodySmall, color = muted,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { DialogButton("Cancel", onDismiss) },
    )
}

/** PLAN-23: "Hard · 8 min", then "Zone 4 · Hard · 152–170 bpm · R45 · 85 rpm". */
@Composable
private fun SegmentLine(s: Segment, maxHr: Int?, muted: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        ZoneDot(s.zone)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name.ifBlank { s.zone?.let { Zones.name(it) } ?: "Segment" }, style = MaterialTheme.typography.titleSmall)
            val details = listOfNotNull(
                s.zone?.let { "Zone ${Zones.label(it)}" },
                s.zone?.let { z -> maxHr?.let { Zones.rangeText(z, it) } },
                s.targetResistance?.let { "R$it" },
                s.targetCadence?.let { "$it rpm" },
                s.targetPower?.let { "$it W" },
            )
            if (details.isNotEmpty()) Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = muted)
        }
        Text(shortDuration(s.durationSec), style = MaterialTheme.typography.titleSmall)
    }
}
