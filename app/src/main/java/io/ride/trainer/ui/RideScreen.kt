package io.ride.trainer.ui

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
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
import io.ride.trainer.ride.Gauge
import io.ride.trainer.ride.cadenceGauge
import io.ride.trainer.ride.resistanceGauge
import io.ride.trainer.ride.zoneGauge
import io.ride.trainer.ride.HintKind

@Composable
fun RideScreen(vm: AppViewModel, start: () -> Unit, onExit: () -> Unit) {
    val state by vm.session.state.collectAsStateWithLifecycle()
    val summary by vm.session.summary.collectAsStateWithLifecycle()
    val samples by vm.session.samples.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val maxHr by vm.settings.maxHr.collectAsStateWithLifecycle()
    var confirmStop by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }

    // PLAT-11: the ride's notification (RIDE-40) needs notifications allowed; once they are, it's posted again.
    val context = LocalContext.current
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.refreshRideNotice()
    }
    LaunchedEffect(Unit) {
        if (vm.session.state.value.status == RideStatus.Idle) {
            start()
            val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!allowed) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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

    // RIDE-35: in the picture-in-picture window, just the essentials.
    if (vm.inPip) {
        PipRideView(state, live, maxHr, finished)
        return
    }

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

/** RIDE-7: the current segment, prominently, with its targets as gauges (RIDE-28). Live values are on the charts (RIDE-8). */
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                listOfNotNull(
                    state.workout?.name ?: FREE_RIDE_NAME,
                    state.workout?.let { "${formatDuration(state.workoutRemainingSec)} left" },
                    if (state.status == RideStatus.Paused) "paused" else null,
                ).joinToString(" · "),
                style = MaterialTheme.typography.titleSmall, color = muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            SmallButton(if (state.status == RideStatus.Paused) "Resume" else "Pause", onPauseResume, primary = true)
            SmallButton("Stop", onStop, primary = false)
        }

        if (seg == null) {
            FitText(formatDuration((state.totalElapsedMs / 1000).toInt()), Modifier.weight(1f).fillMaxWidth())
            return@Column
        }

        segmentTitle(seg, state.segmentIndex)?.let {
            FitText(it, Modifier.weight(0.6f).fillMaxWidth(), maxSize = 44.sp, weight = FontWeight.SemiBold)
        }
        val urgent = state.segmentRemainingSec <= 3
        FitText(
            formatDuration(state.segmentRemainingSec),
            Modifier.weight(1.5f).fillMaxWidth(),
            color = if (urgent) TargetColors.near else Color.Unspecified,
        )
        val durMs = seg.durationSec * 1000f
        ProgressBar(
            if (durMs > 0) (1f - state.segmentElapsedMs / durMs).coerceIn(0f, 1f) else 0f,
            when {
                urgent -> TargetColors.near
                seg.zone != null -> ZoneColors.of(seg.zone)
                else -> MaterialTheme.colorScheme.primary
            },
        )
        Spacer(Modifier.height(2.dp))

        // RIDE-21: a zone is the main target; resistance and cadence become thinner hints below it.
        val hint = seg.zone != null
        seg.zone?.let { zone ->
            GaugeReadout(
                "Zone ${Zones.label(zone)}", ZoneColors.of(zone), zoneGauge(zone, maxHr, live.heartRate),
                settling = state.zoneSettling, prominent = true, showEnds = true, modifier = Modifier.weight(1.1f).fillMaxWidth(),
            )
            // RIDE-33: the coaching line keeps its space when empty, so the layout doesn't jump.
            if (maxHr != null) {
                val h = state.hint
                FitText(
                    h?.text ?: "", Modifier.weight(0.4f).fillMaxWidth(),
                    color = if (h?.kind == HintKind.Hold) muted else TargetColors.near,
                    maxSize = 24.sp, weight = FontWeight.SemiBold,
                )
            }
        }
        val targetWeight = if (hint) 0.6f else 1f
        seg.targetResistance?.let {
            GaugeReadout("Resistance $it", palette.resistance, resistanceGauge(it, live.resistance),
                settling = false, prominent = !hint, showEnds = false, modifier = Modifier.weight(targetWeight).fillMaxWidth())
        }
        seg.targetCadence?.let {
            GaugeReadout("Cadence $it rpm", palette.cadence, cadenceGauge(it, live.cadenceRpm),
                settling = false, prominent = !hint, showEnds = false, modifier = Modifier.weight(targetWeight).fillMaxWidth())
        }
        seg.targetPower?.let {
            GaugeReadout("Power $it W", palette.power, null,
                settling = false, prominent = !hint, showEnds = false, modifier = Modifier.weight(targetWeight * 0.7f).fillMaxWidth())
        }
        if (seg.zone == null && seg.targetResistance == null && seg.targetCadence == null && seg.targetPower == null) {
            Text("No targets", style = MaterialTheme.typography.titleMedium, color = muted, modifier = Modifier.weight(0.6f))
        }
        state.nextSegment?.let { NextUp(it) }
    }
}

/** RIDE-7: the segment's name, or null when it's blank or repeats its zone's name; "Segment N" with neither. */
internal fun segmentTitle(seg: Segment, index: Int): String? = when {
    seg.name.isBlank() -> if (seg.zone == null) "Segment ${index + 1}" else null
    seg.zone != null && seg.name.equals(Zones.name(seg.zone), ignoreCase = true) -> null
    else -> seg.name
}

/** RIDE-7: a thin rounded bar, filled from the left to [fraction]. */
@Composable
internal fun ProgressBar(fraction: Float, color: Color) {
    Canvas(Modifier.fillMaxWidth().height(6.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(Palette.line, cornerRadius = r)
        if (fraction > 0f) drawRoundRect(color, size = Size(size.width * fraction, size.height), cornerRadius = r)
    }
}

internal fun closenessColor(c: Closeness) = when (c) {
    Closeness.Good -> TargetColors.good
    Closeness.Near -> TargetColors.near
    Closeness.Off -> TargetColors.off
}

/**
 * RIDE-28: a target's title in its colour with the live value on the right, over a track with the target's band
 * and a needle. With no [gauge] it's just the title (power, or a zone with no max heart rate). While [settling]
 * (RIDE-21) the needle and live value are grey.
 */
@Composable
private fun GaugeReadout(
    title: String,
    color: Color,
    gauge: Gauge?,
    settling: Boolean,
    prominent: Boolean,
    showEnds: Boolean,
    modifier: Modifier,
) {
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    val needle = when {
        gauge == null -> null
        settling -> grey
        else -> gauge.closeness?.let(::closenessColor)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FitText(
                title, Modifier.weight(1f).fillMaxHeight(), color = color,
                maxSize = if (prominent) 36.sp else 22.sp, weight = if (prominent) FontWeight.Bold else FontWeight.SemiBold,
            )
            if (gauge != null) {
                Spacer(Modifier.width(8.dp))
                FitText(
                    gauge.live?.toString() ?: "--", Modifier.weight(0.4f).fillMaxHeight(), color = needle ?: grey,
                    maxSize = if (prominent) 36.sp else 22.sp, align = Alignment.CenterEnd,
                )
            }
        }
        gauge?.let { GaugeTrack(it, color, needle, if (prominent) 12.dp else 6.dp, showEnds) }
    }
}

/**
 * RIDE-28: the track, the target's amber margin faintly and green band solidly in [color], and a needle in
 * [needleColor] at the live value (none if null). With [showEnds], the band's ends are written under it.
 */
@Composable
private fun GaugeTrack(g: Gauge, color: Color, needleColor: Color?, trackHeight: Dp, showEnds: Boolean) {
    val measurer = rememberTextMeasurer()
    val endStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val over = 4.dp
    val labelHeight = if (showEnds) 16.dp else 0.dp
    Canvas(Modifier.fillMaxWidth().height(trackHeight + over * 2 + labelHeight)) {
        val w = size.width
        val top = over.toPx()
        val h = trackHeight.toPx()
        val r = h / 2
        val x = { v: Int -> g.fraction(v) * w }
        clipPath(Path().apply { addRoundRect(RoundRect(0f, top, w, top + h, CornerRadius(r, r))) }) {
            drawRect(Palette.line, Offset(0f, top), Size(w, h))
            val amberEnd = if (g.openTop) w else x(g.hi + g.margin)
            drawRect(color.copy(alpha = 0.35f), Offset(x(g.lo - g.margin), top), Size(amberEnd - x(g.lo - g.margin), h))
            val bandEnd = if (g.openTop) w else x(g.hi)
            drawRect(color, Offset(x(g.lo), top), Size(bandEnd - x(g.lo), h))
        }
        if (showEnds) {
            val ends = if (g.openTop) listOf(g.lo to "${g.lo}+") else listOf(g.lo to "${g.lo}", g.hi to "${g.hi}")
            ends.forEach { (v, text) ->
                val lay = measurer.measure(text, endStyle)
                val lx = (x(v) - lay.size.width / 2f).coerceIn(0f, w - lay.size.width)
                drawText(lay, topLeft = Offset(lx, top + h + over.toPx()))
            }
        }
        val live = g.live
        if (needleColor != null && live != null) {
            val nx = x(live).coerceIn(3.dp.toPx(), w - 3.dp.toPx())
            // A dark outline keeps the needle visible on a band of a similar colour.
            drawLine(Palette.background, Offset(nx, 0f), Offset(nx, top * 2 + h), strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
            drawLine(needleColor, Offset(nx, 1.dp.toPx()), Offset(nx, top * 2 + h - 1.dp.toPx()), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

/** RIDE-7: "Next", a pill in the next segment's zone colour, then its name, duration and targets on one wrapping line. */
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
            Spacer(Modifier.width(10.dp))
            next.zone?.let { zone ->
                Surface(color = ZoneColors.of(zone), shape = RoundedCornerShape(50)) {
                    Text(
                        Zones.name(zone), style = MaterialTheme.typography.labelLarge, color = Palette.background,
                        maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            Text(nextLine(next), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** RIDE-7: e.g. "Sprint · 4 min · R25 · 85 rpm". The zone is in the pill, so a name repeating it is left out. */
internal fun nextLine(next: Segment): String = listOfNotNull(
    next.name.takeIf { it.isNotBlank() && !(next.zone != null && it.equals(Zones.name(next.zone), ignoreCase = true)) },
    if (next.name.isBlank() && next.zone == null) "Segment" else null,
    shortDuration(next.durationSec),
    next.targetResistance?.let { "R$it" },
    next.targetCadence?.let { "$it rpm" },
    next.targetPower?.let { "$it W" },
).joinToString(" · ")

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
