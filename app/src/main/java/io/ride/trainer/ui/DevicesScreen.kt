package io.ride.trainer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.ble.FoundDevice
import io.ride.trainer.ble.Gatt
import io.ride.trainer.ble.Link

/** Pick the bike, and see exactly what it sends (useful while we learn the C6's protocol). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(vm: AppViewModel, onBack: () -> Unit) {
    val status by vm.bike.status.collectAsStateWithLifecycle()
    val found by vm.bike.scanResults.collectAsStateWithLifecycle()
    val scanning by vm.bike.scanning.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()

    DisposableEffect(Unit) { onDispose { vm.bike.stopScan() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bike") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            when (status.link) {
                                Link.Connected -> "Connected to ${status.name ?: status.address}"
                                Link.Connecting -> "Connecting to ${status.name ?: status.address}…"
                                Link.Disconnected -> "Not connected"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        status.source?.let { Text("Reading data from: $it") }
                        if (status.link == Link.Connected) {
                            Text(
                                "Power ${live.powerW ?: "--"} W · Cadence ${live.cadenceRpm ?: "--"} rpm · " +
                                    "Resistance ${live.resistance ?: "--"} · HR ${live.heartRate ?: "--"}"
                            )
                        }
                        status.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (status.link != Link.Disconnected) {
                                OutlinedButton(onClick = vm.bike::disconnect) { Text("Disconnect") }
                            } else if (vm.bike.savedAddress != null) {
                                Button(onClick = vm.bike::connectSaved) { Text("Reconnect") }
                            }
                            if (vm.bike.savedAddress != null) {
                                TextButton(onClick = vm.bike::forget) { Text("Forget bike") }
                            }
                        }
                    }
                }
            }

            if (status.services.isNotEmpty() || status.raw.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Diagnostics", style = MaterialTheme.typography.titleMedium)
                            Text("Services: " + status.services.joinToString(", "))
                            status.raw.forEach { (ch, hex) ->
                                Text("$ch: $hex", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Nearby devices", style = MaterialTheme.typography.titleMedium)
                    if (scanning) OutlinedButton(onClick = vm.bike::stopScan) { Text("Stop scan") }
                    else Button(onClick = vm.bike::startScan) { Text("Scan") }
                }
            }
            item {
                Text(
                    "Pedal the C6 for a few seconds to wake its console, then scan. Likely bikes are listed first.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(found.filter { it.name != null || it.looksLikeBike }, key = { it.address }) { d ->
                DeviceRow(d) { vm.bike.connect(d.address, d.name) }
            }
        }
    }
}

@Composable
private fun DeviceRow(d: FoundDevice, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Text((d.name ?: "Unnamed") + if (d.looksLikeBike) "  (bike?)" else "", style = MaterialTheme.typography.titleMedium)
            Text(
                "${d.address} · ${d.rssi} dBm" +
                    if (d.services.isNotEmpty()) " · " + d.services.joinToString { Gatt.describe(it) } else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
