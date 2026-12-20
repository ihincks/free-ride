package io.ride.trainer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import io.ride.trainer.data.formatDuration
import io.ride.trainer.data.recentTotals
import io.ride.trainer.ride.RideRecord
import io.ride.trainer.ride.RideTrack
import io.ride.trainer.ride.timeAxisEndSec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy")
private val timeFormat = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

/** "Thu 17 Dec 2026 · 18:42", in the phone's time zone. */
fun formatRideDate(epochMs: Long): String {
    val t = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
    return "${dayFormat.format(t)} · ${timeFormat.format(t)}"
}

/** HIST-7. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: AppViewModel, onOpen: (String) -> Unit) {
    val rides by vm.history.rides.collectAsStateWithLifecycle()
    Scaffold { pad ->
        if (rides.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No rides yet. Rides are saved here when they end.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        val (count, seconds) = remember(rides) { recentTotals(rides, System.currentTimeMillis()) }
        LazyColumn(
            modifier = Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                RideCard(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Last 7 days", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "$count ride${if (count == 1) "" else "s"} · ${formatDuration(seconds)}",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                }
            }
            items(rides, key = { it.id }) { r -> RideRow(r) { onOpen(r.id) } }
        }
    }
}

@Composable
internal fun RideRow(r: RideRecord, onClick: () -> Unit) {
    val s = r.summary
    val stats = listOfNotNull(
        formatDuration(s.durationSec),
        s.avgPower?.let { "$it W avg" },
        s.avgHeartRate?.let { "$it bpm avg" },
        s.kcal?.let { "$it kcal" },
    ).joinToString(" · ")
    RideCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(formatRideDate(r.startedAt), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(s.workoutName, style = MaterialTheme.typography.titleMedium)
            Text(stats, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** HIST-8, HIST-9. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDetailScreen(vm: AppViewModel, rideId: String, onBack: () -> Unit) {
    val rides by vm.history.rides.collectAsStateWithLifecycle()
    val record = rides.firstOrNull { it.id == rideId }
    var track by remember { mutableStateOf<RideTrack?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(rideId) {
        track = withContext(Dispatchers.IO) { vm.history.track(rideId) }
        loaded = true
    }

    Scaffold(
        topBar = {
            // LOOK-11: the skyline behind the title bar.
            ForestHeader(skyline = 8.dp) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    title = { Text(record?.summary?.workoutName ?: "Ride") },
                    navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                    actions = { if (record != null) TextButton(onClick = { confirmDelete = true }) { Text("Delete") } },
                )
            }
        },
    ) { pad ->
        if (record == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("This ride no longer exists.") }
            return@Scaffold
        }
        val t = track
        AdaptiveRideLayout(
            modifier = Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
            info = { m -> SummaryStats(record, "Summary", m) },
            charts = { m ->
                if (t != null) {
                    val samples = remember(t) { t.samples() }
                    RideCharts(t.segments, samples, timeAxisEndSec(t.segments, record.summary.durationSec), null, null, record.summary.zoneMaxHr, m)
                } else {
                    Box(m, contentAlignment = Alignment.Center) {
                        // HIST-4
                        if (loaded) Text("No chart data for this ride.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            controls = {},
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this ride?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                DialogButton("Delete") { confirmDelete = false; vm.history.delete(rideId); onBack() }
            },
            dismissButton = { DialogButton("Cancel") { confirmDelete = false } },
        )
    }
}
