package io.ride.trainer.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.data.Segment
import io.ride.trainer.data.Zones
import io.ride.trainer.data.weekText
import io.ride.trainer.ride.shortDuration
import java.time.LocalDate

/** PLAN-23: a workout seen in advance: when it's scheduled, its terrain, and its segments. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutPreviewScreen(vm: AppViewModel, onRide: (runId: String, date: String) -> Unit, onBack: () -> Unit) {
    val preview by vm.preview.collectAsStateWithLifecycle()
    val runs by vm.plans.runs.collectAsStateWithLifecycle()
    val maxHr by vm.settings.maxHr.collectAsStateWithLifecycle()
    val p = preview
    val today = vm.today()
    val run = p?.runId?.let { id -> runs.firstOrNull { it.id == id } }?.takeIf { it.active(today) }
    val day = p?.date?.let { d -> run?.day(LocalDate.parse(d)) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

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
                    if (day?.done == true) Text("Done", color = Palette.accentBright)
                    if (run != null && day != null && !day.done) {
                        Button(onClick = { onRide(run.id, day.date) }) { Text("Ride") }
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
