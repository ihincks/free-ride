package io.ride.trainer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ride.trainer.data.Segment
import io.ride.trainer.data.Zones
import io.ride.trainer.data.formatDuration
import io.ride.trainer.ride.ChartWindow
import io.ride.trainer.ride.LineRun
import io.ride.trainer.ride.REFOLLOW_MS
import io.ride.trainer.ride.RideSample
import io.ride.trainer.ride.Span
import io.ride.trainer.ride.chartRange
import io.ride.trainer.ride.effortRange
import io.ride.trainer.ride.lineRuns
import io.ride.trainer.ride.workoutTerrain
import io.ride.trainer.ride.rideTerrain
import io.ride.trainer.ride.shortDuration
import io.ride.trainer.ride.smoothTerrain
import io.ride.trainer.ride.spans
import io.ride.trainer.ride.spreadLabels
import io.ride.trainer.ride.terrainHeightAt
import io.ride.trainer.ride.terrainRange
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** LOOK-5: one color per metric, and the terrain's landscape colors. */
@Immutable
data class ChartPalette(
    val heartRate: Color,
    val power: Color,
    val cadence: Color,
    val resistance: Color,
    val sky: Color,
    val grass: Color,
    val soilTop: Color,
    val soilBottom: Color,
    /** What the terrain still to come is blended toward. */
    val muted: Color,
)

/** LOOK-5. */
val Charts = ChartPalette(
    heartRate = Color(0xFF7CB742), power = Color(0xFFFA7A1E), cadence = Color(0xFF7CD756), resistance = Color(0xFF8660CF),
    sky = Color(0xFF86C340), grass = Color(0xFF86C340), soilTop = Color(0xFF3A4530), soilBottom = Color(0xFF1E271C),
    muted = Color(0xFF1F2B26),
)

@Composable
fun chartPalette(): ChartPalette = Charts // LOOK-5: always dark, no light variant

/** Half the distance between the bicycle's wheel centers (RIDE-17). */
private val BikeHalfWheelbase = 6.5.dp

/** Width of the right-hand margin that holds live values (RIDE-8). */
private val Gutter = 76.dp

/** Horizontal padding inside a chart panel, either side of the plot and its margin. */
private val PlotPad = 8.dp

/** What live values need (RIDE-8, RIDE-9). Null for a saved ride, which shows none. */
@Immutable
data class LiveContext(val segment: Segment?, val heartRateSource: String?)

/** Single-line text that shrinks to fit its box (RIDE-16). Tabular digits stop the countdown jittering. */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxSize: TextUnit = 120.sp,
    weight: FontWeight = FontWeight.Bold,
    align: Alignment = Alignment.CenterStart,
) {
    val c = color.takeOrElse { LocalContentColor.current }
    Box(modifier, contentAlignment = align) {
        BasicText(
            text,
            style = TextStyle(color = c, fontWeight = weight, fontFeatureSettings = "tnum"),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = maxSize, stepSize = 2.sp),
        )
    }
}

/**
 * RIDE-16: in landscape, [info] and [controls] stack on the left with [charts] on the right.
 * In portrait, everything stacks: info, charts, controls. Neither scrolls.
 */
@Composable
fun AdaptiveRideLayout(
    modifier: Modifier,
    info: @Composable (Modifier) -> Unit,
    charts: @Composable (Modifier) -> Unit,
    controls: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(0.42f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    info(Modifier.weight(1f).fillMaxWidth())
                    controls()
                }
                charts(Modifier.weight(0.58f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                info(Modifier.weight(1f).fillMaxWidth())
                charts(Modifier.weight(1.1f).fillMaxWidth())
                controls()
            }
        }
    }
}

/** One line on a chart, with its own scale (RIDE-18). */
private class Series(
    val name: String,
    val unit: String,
    val color: Color,
    val value: (RideSample) -> Int?,
    /** An effort line's program target and minimum top (RIDE-18). With no [floor], the scale fits the readings. */
    val target: (Segment) -> Int? = { null },
    val floor: Int? = null,
    /** Whether the live value is written by the line's head (RIDE-8). Heart rate's is in the title instead. */
    val labelled: Boolean = true,
    /** Whether the line has a filled area under it, fading toward the bottom (RIDE-18, LOOK-5). */
    val filled: Boolean = false,
)

/** RIDE-17, RIDE-18, RIDE-19: terrain, effort and heart rate, on one time axis. */
@Composable
fun RideCharts(
    segments: List<Segment>,
    samples: List<RideSample>,
    endSec: Int,
    /** Current position in seconds, read at draw time; null for a saved ride (HIST-8). */
    markerSec: (() -> Float)?,
    live: LiveContext?,
    /** HR-8: for the heart-rate chart's zone bands (RIDE-24); null draws none. */
    maxHr: Int?,
    modifier: Modifier,
    /** RIDE-26: whether the window follows [markerSec] (a ride in progress), rather than showing the whole axis. */
    follow: Boolean = false,
) {
    val palette = chartPalette()
    val spans = remember(segments) { spans(segments) }
    val bands = remember(spans, maxHr) {
        if (maxHr == null) emptyList()
        else spans.mapNotNull { sp -> sp.segment.zone?.let { Band(sp.startSec, sp.endSec, Zones.range(it, maxHr), ZoneColors.of(it)) } }
    }
    val effort = remember(palette) {
        listOf(
            Series("Power", "W", palette.power, { it.powerW }, target = { it.targetPower }, floor = 200),
            Series("Cadence", "rpm", palette.cadence, { it.cadenceRpm }, target = { it.targetCadence }, floor = 120),
            Series("Resistance", "lvl", palette.resistance, { it.resistance }, target = { it.targetResistance }, floor = 0),
        )
    }
    val heart = remember(palette) {
        listOf(Series("Heart rate", "bpm", palette.heartRate, { it.heartRate }, labelled = false, filled = true))
    }
    // RIDE-8: the live heart rate and its source (HR-5) go in the title, e.g. "Heart rate (142 bpm · Sensor)".
    val heartTitle = if (live == null) "Heart rate (bpm)" else {
        val bpm = samples.lastOrNull()?.heartRate?.toString() ?: "--"
        "Heart rate (" + listOfNotNull("$bpm bpm", live.heartRateSource).joinToString(" · ") + ")"
    }
    val gutter = Gutter

    // RIDE-25, RIDE-26: the window the rider has zoomed or panned to, or null for the default view.
    // It starts over when the ride finishes, so the summary shows the whole ride.
    var manual by remember(follow) { mutableStateOf<ChartWindow?>(null) }
    val axisEnd = endSec.toFloat()
    val window = (manual ?: if (follow && markerSec != null) ChartWindow.following(markerSec(), axisEnd) else ChartWindow.whole(axisEnd))
        .clamped(axisEnd)
    // RIDE-26: back to following 10 s after the last touch; each gesture step sets a new window, restarting this.
    if (follow) LaunchedEffect(manual) {
        if (manual != null) {
            delay(REFOLLOW_MS)
            manual = null
        }
    }
    val currentWindow by rememberUpdatedState(window)
    val currentAxisEnd by rememberUpdatedState(axisEnd)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth()
                // RIDE-25: pinch zooms around the fingers, drag pans; all three charts share the window.
                .pointerInput(follow) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val plotLeft = PlotPad.toPx()
                        val plotW = (size.width - 2 * plotLeft - gutter.toPx()).coerceAtLeast(1f)
                        val focus = ((centroid.x - plotLeft) / plotW).coerceIn(0f, 1f)
                        manual = currentWindow.zoomed(zoom, focus, currentAxisEnd).panned(-pan.x / plotW, currentAxisEnd)
                    }
                }
                .pointerInput(follow) { detectTapGestures(onDoubleTap = { manual = null }) },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TerrainChart(spans, samples, endSec, window, markerSec, palette, live, gutter, Modifier.weight(1.6f).fillMaxWidth())
            SeriesChart("Effort", effort, segments, samples, window, axis = false, live, gutter, Modifier.weight(1.4f).fillMaxWidth())
            SeriesChart(heartTitle, heart, segments, samples, window, axis = true, live, gutter, Modifier.weight(1f).fillMaxWidth(), bands)
        }
        // RIDE-27: the window's start and end times line up with the plots, which end where the live-value margin
        // starts. Between them, the whole ride in small.
        Row(
            Modifier.fillMaxWidth().padding(start = PlotPad, end = PlotPad + gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AxisLabel(formatDuration(window.startSec.roundToInt()))
            Overview(
                spans, samples, endSec, window, markerSec, palette,
                onCentre = { sec -> manual = currentWindow.centredOn(sec, currentAxisEnd) },
                Modifier.weight(1f).height(18.dp).padding(horizontal = 8.dp),
            )
            AxisLabel(formatDuration(window.endSec.roundToInt()))
        }
    }
}

/**
 * RIDE-27: the whole axis in a thin strip: the terrain's outline, the window as a highlighted box, and the current
 * position as a tick. Tapping or dragging centres the window on the touch.
 */
@Composable
private fun Overview(
    spans: List<Span>,
    samples: List<RideSample>,
    endSec: Int,
    window: ChartWindow,
    markerSec: (() -> Float)?,
    palette: ChartPalette,
    onCentre: (Float) -> Unit,
    modifier: Modifier,
) {
    val workout = spans.isNotEmpty()
    val corners = remember(spans, samples) { if (workout) workoutTerrain(spans) else rideTerrain(samples) }
    val ridgePoints = remember(corners, endSec) { smoothTerrain(corners, endSec) }
    val ink = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val strip = MaterialTheme.colorScheme.surfaceContainer
    val shape = RoundedCornerShape(4.dp)
    val centre by rememberUpdatedState(onCentre)
    val end = max(endSec, 1).toFloat()
    val currentEnd by rememberUpdatedState(end)

    Spacer(
        modifier.clip(shape).background(strip)
            .pointerInput(Unit) { detectTapGestures(onTap = { centre(it.x / size.width * currentEnd) }) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { centre(it.x / size.width * currentEnd) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        centre(change.position.x / size.width * currentEnd)
                    },
                )
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val range = terrainRange(corners, endSec)
                fun x(sec: Float) = sec / end * w
                // A little room top and bottom, so the outline doesn't touch the strip's edges.
                val inset = 2.dp.toPx()
                fun y(v: Float) = h - inset - (v - range.start) / (range.endInclusive - range.start) * (h - 2 * inset)
                val ridge = Path()
                val ground = Path()
                ridgePoints.forEachIndexed { i, (t, v) ->
                    if (i == 0) { ridge.moveTo(x(t), y(v)); ground.moveTo(x(t), h) } else ridge.lineTo(x(t), y(v))
                    ground.lineTo(x(t), y(v))
                }
                ground.lineTo(x(ridgePoints.lastOrNull()?.first ?: 0f), h)
                ground.close()
                val l = x(window.startSec)
                val r = x(window.endSec)
                val line = 1.dp.toPx()
                onDrawBehind {
                    drawPath(ground, palette.soilTop)
                    drawPath(ridge, palette.grass, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    // Outside the window is dimmed; the window itself is outlined.
                    drawRect(surface.copy(alpha = 0.55f), size = Size(l, h))
                    drawRect(surface.copy(alpha = 0.55f), topLeft = Offset(r, 0f), size = Size(w - r, h))
                    drawRoundRect(
                        ink.copy(alpha = 0.8f),
                        topLeft = Offset(l + line / 2, line / 2),
                        size = Size(max(r - l - line, line), h - line),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                        style = Stroke(line),
                    )
                    markerSec?.invoke()?.let { pos ->
                        val mx = x(pos)
                        drawLine(ink, Offset(mx, 0f), Offset(mx, h), strokeWidth = 1.5.dp.toPx())
                    }
                }
            },
    )
}

@Composable
private fun AxisLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ChartFrame(
    title: @Composable () -> Unit,
    modifier: Modifier,
    background: Brush = SolidColor(MaterialTheme.colorScheme.surfaceContainer),
    content: @Composable (Modifier) -> Unit,
) {
    // LOOK-8: a panel with a thin edge.
    Box(modifier.clip(PanelShape).background(background).border(CardEdge, PanelShape)) {
        content(Modifier.fillMaxSize().padding(start = PlotPad, end = PlotPad, top = 20.dp, bottom = 4.dp))
        Box(Modifier.padding(start = 10.dp, top = 3.dp)) { title() }
    }
}

@Composable
private fun ChartTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** PLAN-23: a workout's terrain on its own, as before a ride: no marker, no other charts. */
@Composable
fun WorkoutTerrain(segments: List<Segment>, modifier: Modifier) {
    val spans = remember(segments) { spans(segments) }
    val end = segments.sumOf { it.durationSec }
    TerrainChart(spans, emptyList(), end, ChartWindow.whole(end.toFloat()), null, chartPalette(), null, 24.dp, modifier)
}

/** RIDE-17: climbs, flats and descents, styled as a landscape cross-section. */
@Composable
private fun TerrainChart(
    spans: List<Span>,
    samples: List<RideSample>,
    endSec: Int,
    /** RIDE-25: the part of the axis shown across the plot. */
    window: ChartWindow,
    markerSec: (() -> Float)?,
    palette: ChartPalette,
    live: LiveContext?,
    gutter: Dp,
    modifier: Modifier,
) {
    val workout = spans.isNotEmpty()
    val corners = remember(spans, samples) { if (workout) workoutTerrain(spans) else rideTerrain(samples) }
    val ridgePoints = remember(corners, endSec) { smoothTerrain(corners, endSec) }
    val measurer = rememberTextMeasurer()
    val slabStyle = MaterialTheme.typography.labelMedium.copy(
        color = Color(0xFFF5EEDF),
        fontWeight = FontWeight.SemiBold,
        shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 4f),
    )
    val ink = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val sky = Brush.verticalGradient(listOf(lerp(surface, palette.sky, 0.12f), surface))

    ChartFrame({ ChartTitle(if (workout) "Terrain" else "Terrain · resistance ridden") }, modifier, sky) { m ->
        Spacer(m.drawWithCache {
            val plotW = size.width - gutter.toPx()
            val h = size.height
            // The vertical scale is the whole ride's, so it holds still while zooming and panning (RIDE-25).
            val range = terrainRange(corners, endSec)
            // Ground past the window's end carries on into the margin, as it really is.
            fun x(sec: Float) = window.fraction(sec) * plotW
            fun y(v: Float) = h - (v - range.start) / (range.endInclusive - range.start) * h

            val ridge = Path()
            val ground = Path()
            ridgePoints.forEachIndexed { i, (t, v) ->
                if (i == 0) {
                    ridge.moveTo(x(t), y(v))
                    ground.moveTo(x(t), h)
                } else {
                    ridge.lineTo(x(t), y(v))
                }
                ground.lineTo(x(t), y(v))
            }
            // A program's ground carries on flat past the finish, across the margin the other charts keep for labels.
            val finish = if (workout) ridgePoints.lastOrNull()?.let { Offset(x(it.first), y(it.second)) } else null
            // When zoomed, the finish may be past the right edge; the flat ground then starts out of view.
            val groundEnd = finish?.let { max(size.width, it.x) } ?: x(ridgePoints.lastOrNull()?.first ?: 0f)
            finish?.let {
                ridge.lineTo(groundEnd, it.y)
                ground.lineTo(groundEnd, it.y)
            }
            ground.lineTo(groundEnd, h)
            ground.close()

            // The soil gradient runs from the highest point of the ridge down to the bottom.
            val top = corners.minOfOrNull { y(it.second) } ?: 0f
            val soil = Brush.verticalGradient(listOf(palette.soilTop, palette.soilBottom), top, h)
            val soilMuted = Brush.verticalGradient(
                listOf(lerp(palette.soilTop, palette.muted, 0.6f), lerp(palette.soilBottom, palette.muted, 0.6f)), top, h,
            )
            val grassMuted = lerp(palette.grass, palette.muted, 0.6f)
            val ridgeStroke = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

            // Thin seams between segments, so each reads as its own slab of ground.
            val seams = spans.dropLast(1).map { s ->
                val sx = x(s.endSec.toFloat())
                Offset(sx, y(terrainHeightAt(ridgePoints, s.endSec.toFloat())) + 3.dp.toPx()) to Offset(sx, h)
            }

            // Slab labels: "R45" over "3 min" if both fit under the ridge, else just the length, else nothing.
            // A slab partly out of view is labelled within the part that shows (RIDE-25).
            val pad = 3.dp.toPx()
            val slabLabels = spans.flatMap { s ->
                val l = max(x(s.startSec.toFloat()), 0f)
                val r = min(x(s.endSec.toFloat()), size.width)
                if (r <= l) return@flatMap emptyList()
                val from = window.at(l / plotW)
                val to = window.at(r / plotW)
                val lowestRidge = (ridgePoints.filter { it.first >= from && it.first <= to }.map { y(it.second) } +
                    listOf(from, to).map { y(terrainHeightAt(ridgePoints, it)) }).max()
                val room = h - pad - (lowestRidge + ridgeStroke.width + pad)
                val lines = listOfNotNull(s.segment.targetResistance?.let { "R$it" } ?: s.segment.zone?.let { "Z$it" }, shortDuration(s.endSec - s.startSec))
                val layouts = lines.map { measurer.measure(it, slabStyle) }
                val fit = listOf(layouts, layouts.takeLast(1)).firstOrNull { ls ->
                    ls.all { it.size.width <= r - l - 2 * pad } && ls.sumOf { it.size.height } <= room
                } ?: return@flatMap emptyList()
                var bottom = h - pad
                fit.reversed().map { lay ->
                    bottom -= lay.size.height
                    lay to Offset((l + r) / 2 - lay.size.width / 2f, bottom)
                }
            }

            onDrawBehind {
                if (ridgePoints.isEmpty()) return@onDrawBehind
                val pos = markerSec?.invoke()
                if (pos == null) {
                    drawPath(ground, soil)
                    drawPath(ridge, palette.grass, style = ridgeStroke)
                } else {
                    // Ridden ground in full color, the rest muted.
                    val mx = x(pos)
                    clipRect(left = mx) {
                        drawPath(ground, soilMuted)
                        drawPath(ridge, grassMuted, style = ridgeStroke)
                    }
                    clipRect(right = mx) {
                        drawPath(ground, soil)
                        drawPath(ridge, palette.grass, style = ridgeStroke)
                    }
                }
                seams.forEach { (a, b) -> drawLine(Color.Black.copy(alpha = 0.28f), a, b, strokeWidth = 1.5.dp.toPx()) }
                slabLabels.forEach { (lay, at) -> drawText(lay, topLeft = at) }
                finish?.let { drawFinishFlag(Offset(it.x, it.y - ridgeStroke.width / 2), ink, surface) }

                if (pos != null) {
                    val mx = x(pos)
                    drawLine(ink.copy(alpha = 0.35f), Offset(mx, 0f), Offset(mx, h), strokeWidth = 1.dp.toPx())
                    // Tilt the bike along the ridge between where its two wheels touch, measured on screen so it
                    // matches what's drawn. The ridge is drawn flat past the finish, as terrainHeightAt reads it.
                    val halfBase = BikeHalfWheelbase.toPx()
                    val dSec = halfBase / plotW * window.spanSec
                    val rearY = y(terrainHeightAt(ridgePoints, pos - dSec))
                    val frontY = y(terrainHeightAt(ridgePoints, pos + dSec))
                    val theta = atan2(frontY - rearY, 2 * halfBase)
                    // Wheels rest on top of the ridge line: lift by half its width, square to the slope.
                    val lift = ridgeStroke.width / 2
                    val contact = Offset(mx + sin(theta) * lift, (rearY + frontY) / 2 - cos(theta) * lift)
                    drawBicycle(contact, Math.toDegrees(theta.toDouble()).toFloat(), ink, surface)
                }
            }
        })
    }
}

/** RIDE-24: a segment's target zone, drawn as a faint band behind the heart-rate line. */
@Immutable
private data class Band(val startSec: Int, val endSec: Int, val bpm: IntRange, val color: Color)

/** RIDE-18 lines, each labelled just right of its head (RIDE-8), or with its name for a saved ride (HIST-8). */
@Composable
private fun SeriesChart(
    title: String,
    series: List<Series>,
    segments: List<Segment>,
    samples: List<RideSample>,
    /** RIDE-25: the part of the axis shown across the plot. */
    window: ChartWindow,
    axis: Boolean,
    live: LiveContext?,
    gutter: Dp,
    modifier: Modifier,
    bands: List<Band> = emptyList(),
) {
    val ranges = remember(samples, series, segments, bands) {
        // RIDE-24: the scale also fits the zone bands, so the rider can see where the line should be.
        val bandBounds = bands.flatMap { listOf(it.bpm.first, it.bpm.last) }
        series.map { s ->
            val values = samples.mapNotNull(s.value)
            s.floor?.let { effortRange(values, segments.mapNotNull(s.target), it) } ?: chartRange(values, bandBounds)
        }
    }
    val measurer = rememberTextMeasurer()
    val valueStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    val smallStyle = MaterialTheme.typography.labelSmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surfaceContainer

    ChartFrame({ ChartTitle(title) }, modifier) { m ->
        if (samples.isEmpty() && live == null) {
            Box(m, contentAlignment = Alignment.Center) { AxisLabel("No data") }
            return@ChartFrame
        }
        Spacer(m.drawWithCache {
            val plotW = size.width - gutter.toPx()
            val h = size.height
            fun x(sec: Int) = window.fraction(sec.toFloat()) * plotW
            fun y(r: IntRange, v: Int) = h - (v - r.first).toFloat() / (r.last - r.first) * h
            val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val last = samples.lastOrNull()

            // Missing stretches run along the bottom, inset so the dashes aren't clipped.
            val bottom = h - stroke.width / 2
            val dashes = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))

            class Line(
                val color: Color, val solid: Path, val dashed: Path, val dots: List<Offset>, val head: Offset?, val end: Offset?,
                val area: Path?,
            )
            val lines = series.mapIndexed { i, s ->
                val r = ranges[i]
                fun point(t: Int, v: Int) = Offset(x(t), if (r != null) y(r, v) else bottom)
                val solid = Path()
                val dashed = Path()
                val dots = mutableListOf<Offset>()
                val area = if (s.filled) Path() else null
                val runs = lineRuns(samples, s.value)
                runs.forEachIndexed { k, run ->
                    when (run) {
                        is LineRun.Data -> {
                            run.points.forEachIndexed { j, (t, v) ->
                                if (j == 0) solid.moveTo(x(t), point(t, v).y) else solid.lineTo(x(t), point(t, v).y)
                            }
                            if (area != null && run.points.size > 1) {
                                area.moveTo(x(run.points.first().first), h)
                                run.points.forEach { (t, v) -> area.lineTo(x(t), point(t, v).y) }
                                area.lineTo(x(run.points.last().first), h)
                                area.close()
                            }
                            // A lone reading has no line; mark it so it isn't lost.
                            if (run.points.size == 1) dots += point(run.points[0].first, run.points[0].second)
                        }
                        is LineRun.Missing -> {
                            // RIDE-18: down from the reading before, along the bottom, back up to the reading after.
                            val before = (runs.getOrNull(k - 1) as? LineRun.Data)?.points?.last()
                            val after = (runs.getOrNull(k + 1) as? LineRun.Data)?.points?.first()
                            if (before != null) {
                                dashed.moveTo(x(before.first), point(before.first, before.second).y)
                                dashed.lineTo(x(run.fromSec), bottom)
                            } else {
                                dashed.moveTo(x(run.fromSec), bottom)
                            }
                            dashed.lineTo(x(run.toSec), bottom)
                            after?.let { dashed.lineTo(x(it.first), point(it.first, it.second).y) }
                        }
                    }
                }
                val lastRun = runs.lastOrNull()
                val head = (lastRun as? LineRun.Data)?.points?.last()?.let { (t, v) -> point(t, v) }
                val end = head ?: (lastRun as? LineRun.Missing)?.let { Offset(x(it.toSec), bottom) }
                Line(s.color, solid, dashed, dots, head, end, area)
            }

            // Labels sit just right of each line's head, in the line's color, nudged apart vertically if they'd overlap.
            val gap = 6.dp.toPx()
            val layouts = series.map { s ->
                val text = buildAnnotatedString {
                    withStyle(SpanStyle(color = s.color)) {
                        if (live == null) {
                            append(s.name)
                        } else {
                            append(last?.let(s.value)?.toString() ?: "--")
                            withStyle(smallStyle.toSpanStyle()) { append(" ${s.unit}") }
                        }
                    }
                }
                measurer.measure(text, valueStyle)
            }
            // A line that currently has no reading has its "--" label at the end of its dashes.
            val anchors = lines.map { it.end ?: Offset(0f, bottom) }
            val centers = spreadLabels(anchors.map { it.y }, layouts.map { it.size.height.toFloat() }, h, 1.dp.toPx())

            val axisLabels = if (axis) ranges.firstOrNull()?.let { r ->
                listOf(
                    measurer.measure(r.last.toString(), smallStyle.copy(color = muted)) to true,
                    measurer.measure(r.first.toString(), smallStyle.copy(color = muted)) to false,
                )
            } else null

            val bandRange = ranges.firstOrNull()
            // Lines and bands stay over the plot, leaving the margin to the labels (RIDE-8); the slack lets a head
            // at the plot's edge show whole.
            val slack = 5.dp.toPx()
            onDrawBehind {
                axisLabels?.forEach { (lay, atTop) ->
                    drawText(lay, topLeft = Offset(2.dp.toPx(), if (atTop) 0f else h - lay.size.height))
                }
                clipRect(left = -slack, right = plotW + slack) {
                    if (bandRange != null) bands.forEach { b ->
                        val top = y(bandRange, b.bpm.last).coerceIn(0f, h)
                        val bot = y(bandRange, b.bpm.first).coerceIn(0f, h)
                        drawRect(
                            b.color.copy(alpha = 0.16f),
                            topLeft = Offset(x(b.startSec), top),
                            size = Size(x(b.endSec) - x(b.startSec), bot - top),
                        )
                    }
                    lines.forEach { line ->
                        line.area?.let {
                            drawPath(it, Brush.verticalGradient(listOf(line.color.copy(alpha = 0.4f), line.color.copy(alpha = 0.03f)), 0f, h))
                        }
                        drawPath(line.dashed, line.color.copy(alpha = 0.7f), style = Stroke(1.5.dp.toPx(), pathEffect = dashes))
                        drawPath(line.solid, line.color, style = stroke)
                        line.dots.forEach { drawCircle(line.color, radius = 2.dp.toPx(), center = it) }
                        line.head?.let { drawHead(it, line.color, surface) }
                    }
                }
                layouts.forEachIndexed { i, lay ->
                    if (!series[i].labelled) return@forEachIndexed
                    // A head panned out of view keeps its label in the margin, at the line's latest height (RIDE-25).
                    val ax = anchors[i].x.takeIf { it in 0f..plotW } ?: plotW
                    val lx = (ax + gap).coerceAtMost(size.width - lay.size.width)
                    drawText(lay, topLeft = Offset(lx, centers[i] - lay.size.height / 2f))
                }
            }
        })
    }
}

/**
 * RIDE-17: a small side-on bicycle whose wheels touch the ground at [ground], tilted by [degrees].
 * Each stroke is drawn twice, wide in [halo] then thin in [color], so it stands out on any ground.
 */
private fun DrawScope.drawBicycle(ground: Offset, degrees: Float, color: Color, halo: Color) {
    val r = 4.5.dp.toPx() // wheel radius
    fun p(xDp: Float, yDp: Float) = Offset(ground.x + xDp.dp.toPx(), ground.y - r - yDp.dp.toPx())
    val half = BikeHalfWheelbase.value
    val rear = p(-half, 0f)
    val front = p(half, 0f)
    val crank = p(-0.5f, 0f)
    val seat = p(-3f, 6.5f)
    val head = p(4.5f, 6.5f)
    val tubes = listOf(rear to crank, rear to seat, crank to seat, seat to head, crank to head, head to front,
        p(-4.5f, 7.5f) to p(-1.5f, 7.5f), // saddle
        head to p(6f, 8.5f)) // handlebar
    rotate(degrees, pivot = ground) {
        for ((width, c) in listOf(3.5.dp.toPx() to halo, 1.6.dp.toPx() to color)) {
            listOf(rear, front).forEach { drawCircle(c, radius = r, center = it, style = Stroke(width)) }
            tubes.forEach { (a, b) -> drawLine(c, a, b, strokeWidth = width, cap = StrokeCap.Round) }
        }
    }
}

/** RIDE-17: a checkered flag on a pole standing at [ground], flying toward the margin. */
private fun DrawScope.drawFinishFlag(ground: Offset, color: Color, halo: Color) {
    val cell = 3.dp.toPx()
    val cols = 4
    val rows = 2
    // Keep the flag inside the chart if the finish is near the top.
    val top = (ground.y - 18.dp.toPx()).coerceAtLeast(-14.dp.toPx())
    val poleTop = Offset(ground.x, top)
    for ((width, c) in listOf(3.5.dp.toPx() to halo, 1.6.dp.toPx() to color)) {
        drawLine(c, ground, poleTop, strokeWidth = width, cap = StrokeCap.Round)
    }
    val flag = Size(cols * cell, rows * cell)
    val rim = 1.dp.toPx()
    drawRect(halo, topLeft = poleTop - Offset(rim, rim), size = Size(flag.width + 2 * rim, flag.height + 2 * rim))
    for (i in 0 until cols) for (j in 0 until rows) {
        val c = if ((i + j) % 2 == 0) color else halo
        drawRect(c, topLeft = poleTop + Offset(i * cell, j * cell), size = Size(cell, cell))
    }
}

private fun DrawScope.drawHead(at: Offset, color: Color, ring: Color) {
    drawCircle(ring, radius = 4.5.dp.toPx(), center = at)
    drawCircle(color, radius = 3.dp.toPx(), center = at)
}
