package io.ride.trainer.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.ride.trainer.AppViewModel
import io.ride.trainer.data.Segment
import io.ride.trainer.data.Zones
import io.ride.trainer.data.formatDuration
import io.ride.trainer.ride.Closeness
import io.ride.trainer.ride.FREE_RIDE_NAME
import io.ride.trainer.ride.LiveMetrics
import io.ride.trainer.ride.RideRecord
import io.ride.trainer.ride.RideState
import io.ride.trainer.ride.RideStatus
import io.ride.trainer.ride.shortDuration
import io.ride.trainer.ride.timeAxisEndSec
import io.ride.trainer.ride.zoneCheck
import kotlin.math.abs

@Composable
fun RideScreen(vm: AppViewModel, start: () -> Unit, onExit: () -> Unit) {
    val state by vm.session.state.collectAsStateWithLifecycle()
    val summary by vm.session.summary.collectAsStateWithLifecycle()
    val samples by vm.session.samples.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val maxHr by vm.settings.maxHr.collectAsStateWithLifecycle()
    var confirmStop by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (vm.session.state.value.status == RideStatus.Idle) start()
    }

    // RIDE-3: keep the phone awake for the whole ride.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // RIDE-15: in landscape, hide the system bars (a swipe shows them briefly); in portrait, keep them.
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val window = LocalActivity.current?.window
    DisposableEffect(window, landscape) {
        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (landscape) {
            bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    val done = { vm.session.dismissSummary(); onExit() }
    BackHandler { if (state.status == RideStatus.Finished) done() else confirmStop = true }

    val segments = state.workout?.segments.orEmpty()
    val endSec = timeAxisEndSec(segments, (state.totalElapsedMs / 1000).toInt())
    val finished = summary
    val liveContext = LiveContext(state.segment, live.heartRateSource)

    // Surface stretches its child to fill it, so the skyline sits in a plain Box inside.
    Surface(Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize()) {
        // LOOK-11: the skyline behind the top of the screen, and in portrait room for it above the header.
        Box(Modifier.fillMaxWidth()) {
            ForestBackdrop(Modifier.matchParentSize())
            Spacer(Modifier.statusBarsPadding().height(if (landscape) 56.dp else 84.dp))
        }
        AdaptiveRideLayout(
            // In landscape the bars are hidden, so only the camera cutout needs avoiding. Ignoring the
            // bar insets there also stops the layout jumping when a swipe shows them briefly.
            modifier = Modifier.fillMaxSize()
                .windowInsetsPadding(if (landscape) WindowInsets.displayCutout else WindowInsets.safeDrawing)
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp, top = if (landscape) 12.dp else 44.dp),
            info = { m ->
                if (finished != null) {
                    SummaryStats(finished, "Ride complete", m)
                } else {
                    LiveInfo(
                        state, live, maxHr, m,
                        onPauseResume = { if (state.status == RideStatus.Paused) vm.session.resume() else vm.session.pause() },
                        onStop = { confirmStop = true },
                    )
                }
            },
            charts = { m -> RideCharts(segments, samples, endSec, { state.positionMs / 1000f }, liveContext, maxHr, m, follow = finished == null) },
            controls = {
                if (finished != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        val b = Modifier.weight(1f).height(52.dp)
                        OutlinedButton(onClick = { confirmDiscard = true }, b) { Text("Discard") }
                        Button(onClick = done, b) { Text("Log ride") }
                    }
                }
            },
        )
    } }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("End ride?") },
            confirmButton = { DialogButton("End ride") { confirmStop = false; vm.session.stop() } },
            dismissButton = { DialogButton("Keep riding") { confirmStop = false } },
        )
    }

    if (confirmDiscard && finished != null) {
        // HIST-2
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard this ride?") },
            text = { Text("It won't be kept in history.") },
            confirmButton = {
                DialogButton("Discard") { confirmDiscard = false; vm.deleteRide(finished.id); done() }
            },
            dismissButton = { DialogButton("Keep") { confirmDiscard = false } },
        )
    }
}

/** RIDE-2: small controls in the ride info's header. */
@Composable
private fun SmallButton(text: String, onClick: () -> Unit, primary: Boolean) {
    val m = Modifier.height(28.dp)
    val pad = PaddingValues(horizontal = 12.dp)
    val label: @Composable () -> Unit = { Text(text, style = MaterialTheme.typography.labelMedium) }
    if (primary) FilledTonalButton(onClick, m, contentPadding = pad) { label() }
    else OutlinedButton(onClick, m, contentPadding = pad) { label() }
}

/** RIDE-7: the current segment, prominently. Live values are on the charts (RIDE-8). */
@Composable
private fun LiveInfo(
    state: RideState,
    live: LiveMetrics,
    maxHr: Int?,
    modifier: Modifier,
    onPauseResume: () -> Unit,
    onStop: () -> Unit,
) {
    val seg = state.segment
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val palette = chartPalette()
    val elapsed = formatDuration((state.totalElapsedMs / 1000).toInt())
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                listOfNotNull(
                    state.workout?.name ?: FREE_RIDE_NAME,
                    state.workout?.let { "segment ${state.segmentIndex + 1}/${it.segments.size}" },
                    if (state.status == RideStatus.Paused) "paused" else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.titleSmall, color = muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            SmallButton(if (state.status == RideStatus.Paused) "Resume" else "Pause", onPauseResume, primary = true)
            SmallButton("Stop", onStop, primary = false)
        }

        if (seg == null) {
            FitText(elapsed, Modifier.weight(1f).fillMaxWidth())
            return@Column
        }

        FitText(
            seg.name.ifBlank { "Segment ${state.segmentIndex + 1}" },
            Modifier.weight(0.7f).fillMaxWidth(), maxSize = 48.sp, weight = FontWeight.SemiBold,
        )
        FitText(
            formatDuration(state.segmentRemainingSec),
            Modifier.weight(1.6f).fillMaxWidth(),
            color = if (state.segmentRemainingSec <= 3) TargetColors.near else Color.Unspecified,
        )
        val targets = listOfNotNull(
            seg.targetResistance?.let { Target("Resistance", "$it", palette.resistance, direction(live.resistance, it, 2.0, 5.0), live.resistance) },
            seg.targetCadence?.let { Target("Cadence", "$it rpm", palette.cadence, direction(live.cadenceRpm, it, 5.0, 10.0), live.cadenceRpm) },
            seg.targetPower?.let { Target("Power", "$it W", palette.power, null, null) },
        )
        // RIDE-21: a zone is the main target; resistance and cadence become hints below it.
        seg.zone?.let { zone ->
            ZoneReadout(zone, maxHr, live.heartRate, settling = state.zoneSettling, Modifier.weight(0.9f).fillMaxWidth())
        }
        if (targets.isNotEmpty() || seg.zone == null) {
            Row(Modifier.weight(if (seg.zone != null) 0.6f else 0.9f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (targets.isEmpty()) {
                    Text("No targets", style = MaterialTheme.typography.titleMedium, color = muted)
                }
                targets.forEach { TargetReadout(it, Modifier.weight(1f), hint = seg.zone != null) }
            }
        }
        Text(
            "Elapsed $elapsed · ${formatDuration(state.workoutRemainingSec)} left",
            style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        state.nextSegment?.let { NextUp(it) }
    }
}

private class Target(
    val label: String,
    val value: String,
    val color: Color,
    val direction: Pair<String, Color>?,
    /** The live reading, shown after the arrow. */
    val live: Int?,
)

/**
 * RIDE-7, RIDE-9: which way the live value needs to go to reach [target], colored by how close it is.
 * Null with no fresh reading.
 */
private fun direction(actual: Int?, target: Int, good: Double, near: Double): Pair<String, Color>? {
    if (actual == null) return null
    val d = abs(actual - target).toDouble()
    val color = when {
        d <= good -> TargetColors.good
        d <= near -> TargetColors.near
        else -> TargetColors.off
    }
    val arrow = when {
        d <= good -> "✓"
        actual < target -> "▲"
        else -> "▼"
    }
    return arrow to color
}

/**
 * RIDE-21: the segment's zone, large in its colour, with an arrow comparing live heart rate with the zone's
 * range, then the range and how the zone feels. No range or arrow without a max heart rate.
 */
@Composable
private fun ZoneReadout(zone: Int, maxHr: Int?, bpm: Int?, settling: Boolean, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val check = if (settling) null else zoneCheck(bpm, zone, maxHr)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZoneDot(zone, Modifier.size(8.dp))
            Spacer(Modifier.width(6.dp))
            Text("Target effort", style = MaterialTheme.typography.labelMedium, color = muted, maxLines = 1)
        }
        Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FitText("Zone ${Zones.label(zone)}", Modifier.weight(1.5f, fill = false).fillMaxHeight(), color = ZoneColors.of(zone), maxSize = 40.sp)
            check?.let { c ->
                Spacer(Modifier.width(6.dp))
                FitText(
                    listOfNotNull(c.arrow, bpm?.toString()).joinToString(" "),
                    Modifier.weight(1f, fill = false).fillMaxHeight(0.7f), color = closenessColor(c.closeness), maxSize = 32.sp,
                )
            }
        }
        Text(
            listOfNotNull(maxHr?.let { Zones.rangeText(zone, it) }, Zones.feel(zone)).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun closenessColor(c: Closeness) = when (c) {
    Closeness.Good -> TargetColors.good
    Closeness.Near -> TargetColors.near
    Closeness.Off -> TargetColors.off
}

/**
 * A target, large, with a dot in its chart color, then an arrow saying which way to go and the live value (RIDE-7).
 * With a zone target, resistance and cadence are labelled as hints (RIDE-21).
 */
@Composable
private fun TargetReadout(t: Target, modifier: Modifier, hint: Boolean = false) {
    Column(modifier.fillMaxHeight()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(8.dp)) { drawCircle(t.color) }
            Spacer(Modifier.width(6.dp))
            Text(if (hint) "${t.label} hint" else "Target ${t.label.lowercase()}", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // The target gets the larger share of the row, the arrow and live value the rest.
            FitText(t.value, Modifier.weight(1.5f, fill = false).fillMaxHeight(), maxSize = 44.sp)
            t.direction?.let { (arrow, color) ->
                Spacer(Modifier.width(6.dp))
                FitText(
                    listOfNotNull(arrow, t.live?.toString()).joinToString(" "),
                    Modifier.weight(1f, fill = false).fillMaxHeight(0.7f), color = color, maxSize = 32.sp,
                )
            }
        }
    }
}

@Composable
private fun NextUp(next: Segment) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh, // LOOK-3: Raised
        shape = PanelShape,
        border = CardEdge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Next", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            next.zone?.let { ZoneDot(it); Spacer(Modifier.width(6.dp)) }
            // RIDE-7: what it is, then its targets underneath; both wrap rather than being cut off.
            Column {
                Text(nextLine(next), style = MaterialTheme.typography.titleMedium)
                nextTargets(next)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** RIDE-7, RIDE-21: e.g. "Recover · Very easy · 2 min", or "Hard · 4 min". */
internal fun nextLine(next: Segment): String = listOfNotNull(
    next.name.ifBlank { null },
    next.zone?.let { Zones.name(it) },
    if (next.name.isBlank() && next.zone == null) "Segment" else null,
    shortDuration(next.durationSec),
).distinct().joinToString(" · ")

/** RIDE-7: the next segment's targets, e.g. "R25 · 85 rpm", or null if it has none. */
internal fun nextTargets(next: Segment): String? = listOfNotNull(
    next.targetResistance?.let { "R$it" },
    next.targetCadence?.let { "$it rpm" },
    next.targetPower?.let { "$it W" },
).joinToString(" · ").ifEmpty { null }

/** RIDE-12, HIST-8: the summary values as a grid of labelled numbers. Missing values are hidden. */
@Composable
fun SummaryStats(record: RideRecord, title: String, modifier: Modifier) {
    val s = record.summary
    val stats = listOfNotNull(
        "Time" to formatDuration(s.durationSec),
        s.avgPower?.let { "Avg power" to "$it W" },
        s.maxPower?.let { "Max power" to "$it W" },
        s.avgCadence?.let { "Avg cadence" to "$it rpm" },
        s.avgHeartRate?.let { "Avg heart rate" to "$it bpm" },
        s.maxHeartRate?.let { "Max heart rate" to "$it bpm" },
        s.kcal?.let { "Calories" to "$it kcal" },
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        Text(
            "${s.workoutName} · ${formatRideDate(record.startedAt)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.chunked(2).forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (label, value) -> StatCell(label, value, Modifier.weight(1f)) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            // Keep rows a consistent height when there are few stats.
            repeat(4 - (stats.size + 1) / 2) { Spacer(Modifier.weight(1f)) }
        }
        // RIDE-22: time in each zone, and in the target zone.
        s.zoneSec?.let { zs ->
            Text(
                listOfNotNull(
                    "Time in each zone",
                    if (s.inTargetZoneSec != null && s.zoneTargetedSec != null && s.zoneTargetedSec > 0)
                        "In target zone: ${(s.inTargetZoneSec + 30) / 60} of ${(s.zoneTargetedSec + 30) / 60} min" else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TimeInZones(zs, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier) {
    RideCard(
        modifier = modifier.fillMaxHeight(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            FitText(value, Modifier.weight(1f).fillMaxWidth(), maxSize = 32.sp)
        }
    }
}
