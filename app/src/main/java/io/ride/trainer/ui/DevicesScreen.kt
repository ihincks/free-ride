package io.ride.trainer.ui

import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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

/** Which panel the Devices tab shows (BIKE-14). */
/** LOOK-12: each panel's toggle label and icon. */
enum class DevicePanel(val label: String, val icon: ImageVector) {
    Bike("Bike", RideIcons.Bike),
    HeartRate("Heart rate", RideIcons.HeartOutline),
}

/**
 * BIKE-14: the Devices tab. A toggle picks the bike's or the heart-rate sensor's panel.
 * [active] is false while another tab is showing; any scan stops then.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(vm: AppViewModel, panel: DevicePanel, onPanel: (DevicePanel) -> Unit, active: Boolean) {
    LaunchedEffect(active) {
        if (!active) {
            vm.bike.stopScan()
            vm.heartRate.stopScan()
        }
    }
    val toggle: @Composable () -> Unit = {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            DevicePanel.entries.forEachIndexed { i, p ->
                SegmentedButton(
                    selected = panel == p,
                    onClick = { onPanel(p) },
                    shape = SegmentedButtonDefaults.itemShape(i, DevicePanel.entries.size),
                    icon = { Icon(p.icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                ) { Text(p.label) }
            }
        }
    }
    Scaffold { pad ->
        Box(Modifier.padding(pad)) {
            when (panel) {
                DevicePanel.Bike -> BikePanel(vm, toggle)
                DevicePanel.HeartRate -> HeartRatePanel(vm, toggle)
            }
        }
    }
}

/** Pick the bike, and see exactly what it sends (useful while we learn the C6's protocol). */
@Composable
private fun BikePanel(vm: AppViewModel, header: @Composable () -> Unit) {
    val live by vm.live.collectAsStateWithLifecycle()
    DeviceList(
        link = vm.bike,
        liveText = "Power ${live.powerW ?: "--"} W · Cadence ${live.cadenceRpm ?: "--"} rpm · " +
            "Resistance ${live.resistance ?: "--"} · HR ${live.heartRate ?: "--"}",
        forgetLabel = "Forget bike",
        hint = "Pedal the C6 for a few seconds to wake its console, then scan. Likely bikes are listed first.",
        likelyTag = "bike?",
        header = header,
    )
}

/** Pick a heart-rate sensor: a strap, or a watch sharing its heart rate (03-heart-rate.md). */
@Composable
private fun HeartRatePanel(vm: AppViewModel, header: @Composable () -> Unit) {
    val bpm by vm.sensorBpm.collectAsStateWithLifecycle()
    DeviceList(
        link = vm.heartRate,
        liveText = "Heart rate ${bpm ?: "--"} bpm",
        forgetLabel = "Forget sensor",
        hint = "On a Pixel Watch, turn on Share heart rate in the watch's settings and keep that screen open " +
            "while you scan. A chest strap just needs to be worn. Devices that advertise heart rate are listed first.",
        likelyTag = "heart rate",
        header = header,
    )
}

/** Connection card, diagnostics (BIKE-13, HR-7) and scan list, shared by the bike and the heart-rate sensor. */
@Composable
private fun DeviceList(
    link: BleLink,
    liveText: String,
    forgetLabel: String,
    hint: String,
    likelyTag: String,
    header: @Composable () -> Unit,
) {
    val status by link.status.collectAsStateWithLifecycle()
    val found by link.scanResults.collectAsStateWithLifecycle()
    val scanning by link.scanning.collectAsStateWithLifecycle()

    // BIKE-14: switching panels (or the pager dropping this page) disposes this list, which stops its scan.
    DisposableEffect(link) { onDispose { link.stopScan() } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { header() }
        item {
            RideCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // LOOK-12: a Bluetooth icon beside the status line.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(RideIcons.Bluetooth, contentDescription = null, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            when (status.link) {
                                Link.Connected -> "Connected to ${status.name ?: status.address}"
                                Link.Connecting -> "Connecting to ${status.name ?: status.address}…"
                                Link.Disconnected -> "Not connected"
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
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
                RideCard(Modifier.fillMaxWidth()) {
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
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Nearby devices", style = MaterialTheme.typography.titleMedium)
                if (scanning) OutlinedButton(onClick = link::stopScan) { Text("Stop scan") }
                else FilledTonalButton(onClick = link::startScan) { Text("Scan") } // LOOK-7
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

@Composable
private fun DeviceRow(d: FoundDevice, tag: String?, onClick: () -> Unit) {
    RideCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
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
