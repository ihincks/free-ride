package io.ride.trainer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import io.ride.trainer.ble.Link
import io.ride.trainer.data.Program
import io.ride.trainer.data.formatDuration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: AppViewModel,
    onRide: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDevices: () -> Unit,
    onHeartRate: () -> Unit,
    onHistory: () -> Unit,
) {
    val programs by vm.programs.programs.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<Program?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Free Ride") },
                actions = { TextButton(onClick = onHistory) { Text("History") } }, // HIST-6
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ConnectionCard(vm, onDevices, onHeartRate) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { onRide(Routes.JUST_RIDE) }, modifier = Modifier.weight(1f)) { Text("Just ride") }
                    OutlinedButton(onClick = { onEdit(Routes.NEW) }, modifier = Modifier.weight(1f)) { Text("New program") }
                }
            }
            item { Text("Programs", style = MaterialTheme.typography.titleMedium) }
            items(programs, key = { it.id }) { p ->
                ProgramRow(
                    program = p,
                    onRide = { onRide(p.id) },
                    onEdit = { onEdit(p.id) },
                    onDuplicate = { vm.programs.duplicate(p.id) },
                    onDelete = { confirmDelete = p },
                )
            }
            item {
                TextButton(onClick = { vm.programs.restoreDefaults() }) { Text("Restore starter programs") }
            }
        }
    }

    confirmDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete \"${p.name}\"?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                DialogButton("Delete") { vm.programs.delete(p.id); confirmDelete = null }
            },
            dismissButton = { DialogButton("Cancel") { confirmDelete = null } },
        )
    }
}

@Composable
private fun ConnectionCard(vm: AppViewModel, onDevices: () -> Unit, onHeartRate: () -> Unit) {
    val status by vm.bike.status.collectAsStateWithLifecycle()
    val hrStatus by vm.heartRate.status.collectAsStateWithLifecycle()
    val bpm by vm.sensorBpm.collectAsStateWithLifecycle()

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(
                    when (status.link) {
                        Link.Connected -> TargetColors.good
                        Link.Connecting -> TargetColors.near
                        Link.Disconnected -> TargetColors.off
                    }
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Bike: " + when (status.link) {
                        Link.Connected -> "${status.name ?: "connected"} (${status.source ?: "no data"})"
                        Link.Connecting -> "connecting to ${status.name ?: status.address}…"
                        Link.Disconnected -> if (vm.bike.savedAddress != null) "not connected" else "not set up"
                    },
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(onClick = onDevices) { Text("Bike") }
            }
            status.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            // HR-6
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(
                    when {
                        hrStatus.link == Link.Connected && bpm != null -> TargetColors.good
                        hrStatus.link != Link.Disconnected -> TargetColors.near
                        else -> TargetColors.off
                    }
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Heart rate: " + when (hrStatus.link) {
                        Link.Connected -> "${hrStatus.name ?: "sensor"} · ${bpm ?: "--"} bpm"
                        Link.Connecting -> "connecting to ${hrStatus.name ?: hrStatus.address}…"
                        Link.Disconnected ->
                            if (vm.heartRate.savedAddress != null) "not connected"
                            else "turn on Share heart rate on the watch (or wear a strap), then tap Heart rate"
                    },
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(onClick = onHeartRate) { Text("Heart rate") }
            }
            hrStatus.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
fun StatusDot(color: Color) {
    Canvas(Modifier.size(12.dp)) {
        drawCircle(color, radius = size.minDimension / 2)
    }
}

@Composable
private fun ProgramRow(
    program: Program,
    onRide: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onRide)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(program.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${formatDuration(program.totalSec)} · ${program.segments.size} segments",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
