package io.ride.trainer.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Card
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
) {
    val programs by vm.programs.programs.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<Program?>(null) }

    Scaffold { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { DeviceStatusRow(vm, onDevices, onHeartRate) }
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
