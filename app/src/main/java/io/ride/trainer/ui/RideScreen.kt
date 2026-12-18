package io.ride.trainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.data.Segment
import io.ride.trainer.data.formatDuration
import io.ride.trainer.ride.RideStatus
import io.ride.trainer.ride.RideSummary
import kotlin.math.abs

@Composable
fun RideScreen(vm: AppViewModel, programId: String, onExit: () -> Unit) {
    val state by vm.session.state.collectAsStateWithLifecycle()
    val summary by vm.session.summary.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    var confirmStop by remember { mutableStateOf(false) }

    LaunchedEffect(programId) {
        if (vm.session.state.value.status == RideStatus.Idle) {
            vm.session.start(if (programId == Routes.FREE) null else vm.programs.get(programId))
        }
    }

    // Keep the phone awake for the whole ride.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    BackHandler { if (state.status == RideStatus.Finished) { vm.session.dismissSummary(); onExit() } else confirmStop = true }

    val seg = state.segment
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header: where we are in the program.
            Text(
                state.program?.name ?: "Free ride",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (seg != null) {
                Text(seg.name.ifBlank { "Segment ${state.segmentIndex + 1}" }, style = MaterialTheme.typography.headlineMedium)
                Text(
                    formatDuration(state.segmentRemainingSec),
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state.segmentRemainingSec <= 3) TargetColors.near else Color.Unspecified,
                )
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                Text(
                    "Elapsed ${formatDuration((state.totalElapsedMs / 1000).toInt())} · " +
                        "${formatDuration(state.programRemainingSec)} left · " +
                        "segment ${state.segmentIndex + 1}/${state.program?.segments?.size}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(formatDuration((state.totalElapsedMs / 1000).toInt()), fontSize = 72.sp, fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile("Cadence", live.cadenceRpm?.toString(), "rpm", seg?.targetCadence,
                    within(live.cadenceRpm, seg?.targetCadence, 5.0, 10.0), Modifier.weight(1f))
                MetricTile("Resistance", live.resistance?.toString(), "", seg?.targetResistance,
                    within(live.resistance, seg?.targetResistance, 2.0, 5.0), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile("Power", live.powerW?.toString(), "W", seg?.targetPower,
                    seg?.targetPower?.let { t -> within(live.powerW, t, t * 0.05, t * 0.10) }, Modifier.weight(1f))
                MetricTile("Heart rate", live.heartRate?.toString(), live.heartRateSource?.let { "bpm · $it" } ?: "bpm",
                    null, null, Modifier.weight(1f))
            }

            state.nextSegment?.let { NextUp(it) }

            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                when (state.status) {
                    RideStatus.Running -> Button(onClick = vm.session::pause, Modifier.weight(1f).height(56.dp)) { Text("Pause") }
                    RideStatus.Paused -> Button(onClick = vm.session::resume, Modifier.weight(1f).height(56.dp)) { Text("Resume") }
                    else -> {}
                }
                if (state.program != null) {
                    OutlinedButton(onClick = vm.session::skipSegment, Modifier.weight(1f).height(56.dp)) { Text("Skip") }
                }
                OutlinedButton(onClick = { confirmStop = true }, Modifier.weight(1f).height(56.dp)) { Text("Stop") }
            }
        }
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("End ride?") },
            confirmButton = { TextButton(onClick = { confirmStop = false; vm.session.stop() }) { Text("End ride") } },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep riding") } },
        )
    }

    summary?.let { s ->
        SummaryDialog(s) {
            vm.session.dismissSummary()
            onExit()
        }
    }
}

/** Color for how close [actual] is to [target]; null when there's no target or no reading. */
private fun within(actual: Int?, target: Int?, good: Double, near: Double): Color? {
    if (actual == null || target == null) return null
    val d = abs(actual - target).toDouble()
    return when {
        d <= good -> TargetColors.good
        d <= near -> TargetColors.near
        else -> TargetColors.off
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String?,
    unit: String,
    target: Int?,
    targetColor: Color?,
    modifier: Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value ?: "--", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = targetColor ?: Color.Unspecified)
                if (unit.isNotEmpty()) Text(" $unit", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 10.dp))
            }
            Text(
                if (target != null) "Target $target" else " ",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NextUp(next: Segment) {
    val targets = listOfNotNull(
        next.targetResistance?.let { "resistance $it" },
        next.targetCadence?.let { "$it rpm" },
        next.targetPower?.let { "$it W" },
    ).joinToString(" · ")
    Text(
        "Next: ${next.name.ifBlank { "segment" }} (${formatDuration(next.durationSec)})" + if (targets.isNotEmpty()) " — $targets" else "",
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun SummaryDialog(s: RideSummary, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Ride complete") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.programName, style = MaterialTheme.typography.titleMedium)
                Text("Time: ${formatDuration(s.durationSec)}")
                s.avgPower?.let { Text("Power: avg $it W, max ${s.maxPower} W") }
                s.avgCadence?.let { Text("Cadence: avg $it rpm") }
                s.avgHeartRate?.let { Text("Heart rate: avg $it, max ${s.maxHeartRate} bpm") }
                s.kcal?.let { Text("Calories: $it kcal") }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Done") } },
    )
}
