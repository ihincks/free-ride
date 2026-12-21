package io.ride.trainer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.data.Bucket
import io.ride.trainer.data.SpanKind
import io.ride.trainer.data.Stat
import io.ride.trainer.data.StatsSummary
import io.ride.trainer.data.formatTotal
import io.ride.trainer.data.planDayCounts
import io.ride.trainer.data.statSpan
import io.ride.trainer.data.stats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dayLabel = DateTimeFormatter.ofPattern("d MMM")
private val monthLabel = DateTimeFormatter.ofPattern("MMM yyyy")

/** STAT-1 to STAT-8: the Stats tab. */
@Composable
fun StatsScreen(vm: AppViewModel) {
    val rides by vm.history.rides.collectAsStateWithLifecycle()
    val runs by vm.plans.runs.collectAsStateWithLifecycle()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val kind = vm.statsKind
    // 0 is the span containing today; saved so it survives a ride detail screen and rotation.
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val span = remember(kind, offset, today, rides) {
        statSpan(kind, offset, today, rides.map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() })
    }
    val summary = remember(rides, span, zone) { stats(rides, span, zone) }
    val planDays = remember(runs, span, today) { planDayCounts(runs, span, today) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SpanKind.entries.forEachIndexed { i, k ->
                    SegmentedButton(
                        selected = kind == k,
                        // STAT-1: another span type starts again from today.
                        onClick = { vm.statsKind = k; offset = 0 },
                        shape = SegmentedButtonDefaults.itemShape(i, SpanKind.entries.size),
                        icon = {}, // five labels don't leave room for the check mark
                    ) { Text(k.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        item {
            if (kind == SpanKind.All) {
                Text(
                    span.label(),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                )
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { offset -= 1 }) { Text("‹") }
                    Text(
                        span.label(),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { offset += 1 }, enabled = offset < 0) { Text("›") }
                }
            }
        }
        if (summary.rides == 0) {
            // STAT-7
            item {
                Text(
                    if (rides.isEmpty()) "No rides yet. Stats appear here once rides are saved." else "No rides in this span.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            item { Totals(summary) }
            item { Averages(summary) }
            summary.zoneSec?.let { zs ->
                item {
                    Section("Time in zones", fromNote(summary.zoneFrom, summary.rides)) { ZoneTotals(zs, Modifier.fillMaxWidth()) }
                }
            }
            item { Section("Activity", null) { ActivityChart(summary.buckets, kind) } }
        }
        planDays?.let { (done, counted) ->
            // STAT-6
            item {
                Section("Plan days", null) {
                    Text("$done of $counted plan days done", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** STAT-2. */
@Composable
private fun Totals(s: StatsSummary) {
    TileGrid(
        listOf(
            Tile("Rides", s.rides.toString()),
            Tile("Days ridden", s.daysRidden.toString()),
            Tile("Time", formatTotal(s.timeSec)),
            statTile("Calories", s.kcal, s.rides) { "$it kcal" },
            statTile("Work", s.workKj, s.rides) { "$it kJ" },
            Tile("Longest ride", formatTotal(s.longestSec)),
        ),
    )
}

/** STAT-3. */
@Composable
private fun Averages(s: StatsSummary) {
    TileGrid(
        listOf(
            statTile("Avg power", s.avgPower, s.rides) { "$it W" },
            statTile("Max power", s.maxPower, s.rides) { "$it W" },
            statTile("Avg heart rate", s.avgHeartRate, s.rides) { "$it bpm" },
            statTile("Max heart rate", s.maxHeartRate, s.rides) { "$it bpm" },
            statTile("Avg cadence", s.avgCadence, s.rides) { "$it rpm" },
        ),
    )
}

private data class Tile(val label: String, val value: String, val note: String? = null)

/** STAT-8: "–" if no ride has it; a note if only some do. */
private fun statTile(label: String, stat: Stat, rides: Int, format: (Int) -> String) =
    Tile(label, stat.value?.let(format) ?: "–", if (stat.value != null) fromNote(stat.from, rides) else null)

/** STAT-8. */
private fun fromNote(from: Int, rides: Int): String? = if (from < rides) "from $from of $rides rides" else null

@Composable
private fun TileGrid(tiles: List<Tile>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { StatTile(it, Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A stat tile, Raised (LOOK-3). */
@Composable
private fun StatTile(t: Tile, modifier: Modifier) {
    RideCard(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(t.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(t.value, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
            // Always a line, so tiles in a row stay the same height.
            Text(
                t.note.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Section(title: String, note: String?, content: @Composable () -> Unit) {
    RideCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            content()
        }
    }
}

/** STAT-5: ridden time per bucket; empty buckets are gaps. The tallest bar is labelled. */
@Composable
private fun ActivityChart(buckets: List<Bucket>, kind: SpanKind) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = Palette.text)
    val axisColor = Palette.line
    val barColor = Palette.accent
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val max = buckets.maxOfOrNull { it.sec }?.takeIf { it > 0 } ?: return@Canvas
            val tallest = buckets.indexOfFirst { it.sec == max }
            val label = measurer.measure(formatTotal(max), labelStyle)
            val top = label.size.height + 4f
            val slot = size.width / buckets.size
            val gap = (slot * 0.2f).coerceAtMost(4.dp.toPx())
            val base = size.height - 1.dp.toPx()
            buckets.forEachIndexed { i, b ->
                if (b.sec == 0) return@forEachIndexed
                val h = (base - top) * b.sec / max
                drawRect(barColor, topLeft = Offset(i * slot + gap / 2, base - h), size = Size(slot - gap, h))
            }
            drawLine(axisColor, Offset(0f, base), Offset(size.width, base), strokeWidth = 1.dp.toPx())
            val x = (tallest * slot + slot / 2 - label.size.width / 2f).coerceIn(0f, size.width - label.size.width)
            drawText(label, topLeft = Offset(x, 0f))
        }
        if (buckets.isNotEmpty()) {
            Row(Modifier.fillMaxWidth()) {
                val fmt = if (kind == SpanKind.All) monthLabel else dayLabel
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                Text(fmt.format(buckets.first().start), style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.weight(1f))
                if (buckets.size > 1) Text(fmt.format(buckets.last().start), style = MaterialTheme.typography.labelSmall, color = muted)
            }
        }
    }
}
