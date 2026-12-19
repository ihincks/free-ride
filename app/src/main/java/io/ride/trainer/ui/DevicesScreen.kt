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
import io.ride.trainer.ble.BleLink
import io.ride.trainer.ble.FoundDevice
import io.ride.trainer.ble.Gatt
import io.ride.trainer.ble.Link

/** Pick the bike, and see exactly what it sends (useful while we learn the C6's protocol). */
@Composable
fun DevicesScreen(vm: AppViewModel, onBack: () -> Unit) {
    val live by vm.live.collectAsStateWithLifecycle()
    DeviceScreen(
        title = "Bike",
        link = vm.bike,
        liveText = "Power ${live.powerW ?: "--"} W · Cadence ${live.cadenceRpm ?: "--"} rpm · " +
            "Resistance ${live.resistance ?: "--"} · HR ${live.heartRate ?: "--"}",
        forgetLabel = "Forget bike",
        hint = "Pedal the C6 for a few seconds to wake its console, then scan. Likely bikes are listed first.",
        likelyTag = "bike?",
        onBack = onBack,
    )
}

/** Pick a heart-rate sensor: a strap, or a watch sharing its heart rate (03-heart-rate.md). */
@Composable
fun HeartRateScreen(vm: AppViewModel, onBack: () -> Unit) {
    val bpm by vm.sensorBpm.collectAsStateWithLifecycle()
    DeviceScreen(
        title = "Heart rate",
        link = vm.heartRate,
        liveText = "Heart rate ${bpm ?: "--"} bpm",
        forgetLabel = "Forget sensor",
        hint = "On a Pixel Watch, turn on Share heart rate in the watch's settings and keep that screen open " +
            "while you scan. A chest strap just needs to be worn. Devices that advertise heart rate are listed first.",
        likelyTag = "heart rate",
        onBack = onBack,
    )
}

/** Connection card, diagnostics (BIKE-13, HR-7) and scan list, shared by the bike and the heart-rate sensor. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceScreen(
    title: String,
    link: BleLink,
    liveText: String,
    forgetLabel: String,
    hint: String,
    likelyTag: String,
    onBack: () -> Unit,
) {
    val status by link.status.collectAsStateWithLifecycle()
    val found by link.scanResults.collectAsStateWithLifecycle()
    val scanning by link.scanning.collectAsStateWithLifecycle()

    DisposableEffect(link) { onDispose { link.stopScan() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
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
                        if (status.link == Link.Connected) Text(liveText)
                        status.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (status.link != Link.Disconnected) {
                                OutlinedButton(onClick = link::disconnect) { Text("Disconnect") }
                            } else if (link.savedAddress != null) {
                                Button(onClick = link::connectSaved) { Text("Reconnect") }
                            }
                            if (link.savedAddress != null) {
                                TextButton(onClick = link::forget) { Text(forgetLabel) }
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
                    if (scanning) OutlinedButton(onClick = link::stopScan) { Text("Stop scan") }
                    else Button(onClick = link::startScan) { Text("Scan") }
                }
            }
            item {
                Text(
                    hint,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(found.filter { it.name != null || link.isLikely(it) }, key = { it.address }) { d ->
                DeviceRow(d, if (link.isLikely(d)) likelyTag else null) { link.connect(d.address, d.name) }
            }
        }
    }
}

@Composable
private fun DeviceRow(d: FoundDevice, tag: String?, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Text((d.name ?: "Unnamed") + if (tag != null) "  ($tag)" else "", style = MaterialTheme.typography.titleMedium)
            Text(
                "${d.address} · ${d.rssi} dBm" +
                    if (d.services.isNotEmpty()) " · " + d.services.joinToString { Gatt.describe(it) } else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
