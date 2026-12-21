package io.ride.trainer.ride

import io.ride.trainer.data.Segment
import io.ride.trainer.data.Zones
import kotlinx.serialization.SerialName
import io.ride.trainer.data.formatDuration
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * One ridden second. [posSec] is where the ride was on the shared time axis (RIDE-19):
 * program time in a program ride, ridden time in a free ride.
 */
data class RideSample(
    val posSec: Int,
    val powerW: Int? = null,
    val cadenceRpm: Int? = null,
    val resistance: Int? = null,
    val heartRate: Int? = null,
)

@Serializable
data class RideSummary(
    /** Stored as "programName", its name before workouts were renamed (PROG-17). */
    @SerialName("programName") val workoutName: String,
    val durationSec: Int,
    val avgPower: Int? = null,
    val maxPower: Int? = null,
    val avgCadence: Int? = null,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val kcal: Int? = null,
    /** RIDE-22, HIST-15: seconds in zones 1 to 5, if there was heart rate and a max heart rate was set. */
    val zoneSec: List<Int>? = null,
    /** The max heart rate [zoneSec] was worked out from (HR-11). */
    val zoneMaxHr: Int? = null,
    /** RIDE-22: seconds in segments with a zone target, and how many of those were in the target zone. */
    val zoneTargetedSec: Int? = null,
    val inTargetZoneSec: Int? = null,
)

/** RIDE-20: a scheduled plan day: the plan, the run of it (PLAN-4) and the day's key (ISO date). */
@Serializable
data class PlanRef(
    val planId: String,
    val runId: String,
    /** PLAN-28: the plan day's key, the date it was planned on (its date, for rides saved before PLAN-24). */
    val date: String,
)

/** A saved ride's entry in the history index (HIST-3). */
@Serializable
data class RideRecord(
    val id: String,
    /** Wall-clock start, epoch milliseconds. */
    val startedAt: Long,
    /** Stored as "programId" (PROG-17). */
    @SerialName("programId") val workoutId: String? = null,
    val summary: RideSummary,
    /** HIST-15, RIDE-20: the plan day this ride was started from, if any. */
    val plan: PlanRef? = null,
)

/**
 * A ride's segments and per-second samples (HIST-1), stored as parallel columns to keep the file small.
 * [segments] is empty for a free ride.
 */
@Serializable
data class RideTrack(
    val version: Int = 1,
    val segments: List<Segment> = emptyList(),
    val pos: List<Int> = emptyList(),
    val power: List<Int?> = emptyList(),
    val cadence: List<Int?> = emptyList(),
    val resistance: List<Int?> = emptyList(),
    val heartRate: List<Int?> = emptyList(),
) {
    fun samples(): List<RideSample> = pos.indices.map { i ->
        RideSample(pos[i], power.getOrNull(i), cadence.getOrNull(i), resistance.getOrNull(i), heartRate.getOrNull(i))
    }

    companion object {
        fun of(segments: List<Segment>, samples: List<RideSample>) = RideTrack(
            segments = segments,
            pos = samples.map { it.posSec },
            power = samples.map { it.powerW },
            cadence = samples.map { it.cadenceRpm },
            resistance = samples.map { it.resistance },
            heartRate = samples.map { it.heartRate },
        )
    }
}

/**
 * RIDE-12: averages and maxima over the per-second samples. With a [maxHr], also time in each zone and
 * in the target zone (RIDE-22).
 */
fun summarize(
    workoutName: String,
    durationSec: Int,
    samples: List<RideSample>,
    kcal: Int?,
    segments: List<Segment> = emptyList(),
    maxHr: Int? = null,
): RideSummary {
    fun avg(v: List<Int>) = if (v.isEmpty()) null else (v.sum().toDouble() / v.size).roundToInt()
    val power = samples.mapNotNull { it.powerW }
    // Only average cadence while pedaling, so coasting doesn't drag it down.
    val cadence = samples.mapNotNull { it.cadenceRpm?.takeIf { c -> c > 0 } }
    val hr = samples.mapNotNull { it.heartRate }
    return RideSummary(
        workoutName = workoutName,
        durationSec = durationSec,
        avgPower = avg(power),
        maxPower = power.maxOrNull(),
        avgCadence = avg(cadence),
        avgHeartRate = avg(hr),
        maxHeartRate = hr.maxOrNull(),
        kcal = kcal,
    ).withZones(segments, samples, maxHr)
}

/** RIDE-22: time in each zone, and in segments' target zones. Seconds with no heart rate count as neither. */
private fun RideSummary.withZones(segments: List<Segment>, samples: List<RideSample>, maxHr: Int?): RideSummary {
    if (maxHr == null || samples.none { it.heartRate != null }) return this
    val zoneSec = IntArray(Zones.COUNT)
    var targeted = 0
    var inTarget = 0
    val spans = spans(segments)
    for (s in samples) {
        val bpm = s.heartRate ?: continue
        val zone = Zones.of(bpm, maxHr)
        if (zone > 0) zoneSec[zone - 1]++
        val target = segmentAt(spans, s.posSec)?.zone ?: continue
        targeted++
        if (zone == target) inTarget++
    }
    val hasTargets = segments.any { it.zone != null }
    return copy(
        zoneSec = zoneSec.toList(),
        zoneMaxHr = maxHr,
        zoneTargetedSec = targeted.takeIf { hasTargets },
        inTargetZoneSec = inTarget.takeIf { hasTargets },
    )
}

/** The segment whose stretch of the time axis contains [posSec]. */
fun segmentAt(spans: List<Span>, posSec: Int): Segment? =
    spans.firstOrNull { posSec >= it.startSec && posSec < it.endSec }?.segment ?: spans.lastOrNull()?.takeIf { posSec >= it.endSec }?.segment

/** RIDE-9, RIDE-21: how close a live value is to its target. */
enum class Closeness { Good, Near, Off }

/**
 * RIDE-28: a target drawn as a band on a short track, with the live value as a needle. [lo]..[hi] is the green
 * band and [margin] the amber margin either side. With [openTop] (zone 5), everything from [lo] up is green
 * and the band runs to the track's end. [live] is null with no fresh reading.
 */
data class Gauge(val lo: Int, val hi: Int, val margin: Int, val live: Int?, val openTop: Boolean = false) {
    private val pad = max(hi - lo, 3 * margin)
    /** The track's ends: the amber range plus [pad] either side, never below 0. */
    val trackStart: Int = max(0, lo - margin - pad)
    val trackEnd: Int = hi + margin + pad

    /** RIDE-9, RIDE-21: how close [live] is to the band; null with no reading. */
    val closeness: Closeness?
        get() = live?.let {
            val off = when {
                it < lo -> lo - it
                it > hi && !openTop -> it - hi
                else -> 0
            }
            when {
                off == 0 -> Closeness.Good
                off <= margin -> Closeness.Near
                else -> Closeness.Off
            }
        }

    /** Where [value] sits along the track, from 0 at [trackStart] to 1 at [trackEnd], pinned to the ends. */
    fun fraction(value: Int): Float = ((value - trackStart).toFloat() / (trackEnd - trackStart)).coerceIn(0f, 1f)
}

/** RIDE-9: green within ±5 rpm, amber within ±10. */
fun cadenceGauge(target: Int, live: Int?) = Gauge(target - 5, target + 5, 5, live)

/** RIDE-9: green within ±2 levels, amber within ±5. */
fun resistanceGauge(target: Int, live: Int?) = Gauge(target - 2, target + 2, 3, live)

/** RIDE-21: the zone's bpm range, amber within 5 bpm of it. Null with no max heart rate. */
fun zoneGauge(zone: Int, maxHr: Int?, bpm: Int?): Gauge? = maxHr?.let {
    val r = Zones.range(zone, it)
    Gauge(r.first, r.last, 5, bpm, openTop = zone == Zones.COUNT)
}

/** Free rides show at least this much of the time axis (RIDE-19). */
const val FREE_RIDE_MIN_AXIS_SEC = 600

/** RIDE-19: the end of the shared time axis. */
fun timeAxisEndSec(segments: List<Segment>, elapsedSec: Int): Int =
    if (segments.isNotEmpty()) segments.sumOf { it.durationSec } else max(FREE_RIDE_MIN_AXIS_SEC, elapsedSec)

/** One segment's stretch of the time axis (RIDE-19): a terrain slab (RIDE-17) or a target line (RIDE-18). */
data class Span(val startSec: Int, val endSec: Int, val segment: Segment)

fun spans(segments: List<Segment>): List<Span> {
    var t = 0
    return segments.map { s -> Span(t, t + s.durationSec, s).also { t += s.durationSec } }
}

/** "45 s", "3 min", or "1:30", for terrain labels (RIDE-17). */
fun shortDuration(sec: Int): String = when {
    sec < 60 -> "$sec s"
    sec % 60 == 0 -> "${sec / 60} min"
    else -> formatDuration(sec)
}

/**
 * RIDE-18: a line's vertical range, fitting its readings and targets with a little headroom.
 * At least 10 units tall, never below 0. Null when there's nothing to draw.
 */
fun chartRange(values: List<Int>, targets: List<Int>): IntRange? {
    var lo = (values + targets).minOrNull() ?: return null
    var hi = (values + targets).max()
    if (hi - lo < 10) {
        val mid = (lo + hi) / 2
        lo = mid - 5
        hi = mid + 5
    }
    // Shift up rather than clip at 0, so the range keeps its minimum height.
    if (lo < 0) {
        hi -= lo
        lo = 0
    }
    val pad = max(1, (hi - lo) / 10)
    return max(0, lo - pad)..(hi + pad)
}

/**
 * RIDE-18: an effort line's vertical range: from 0 up to 10% above its highest reading or target,
 * or [floor] if that's higher. Always at least 1 tall.
 */
fun effortRange(values: List<Int>, targets: List<Int>, floor: Int): IntRange {
    val top = (values + targets).maxOrNull()?.let { (it * 11 + 9) / 10 } ?: 0 // 10% up, rounded up
    return 0..maxOf(top, floor, 1)
}

/** RIDE-17: resistance in [FLAT_RESISTANCE] ± [FLAT_BAND] rides as flat ground. */
const val FLAT_RESISTANCE = 30
const val FLAT_BAND = 3

/**
 * RIDE-17: the terrain's slope for a resistance level. Zero in the flat band, then growing with distance
 * from its edge: positive (a climb) above it, negative (a descent) below it. No resistance is flat.
 */
fun slope(resistance: Int?): Int {
    val d = (resistance ?: return 0) - FLAT_RESISTANCE
    return when {
        d > FLAT_BAND -> d - FLAT_BAND
        d < -FLAT_BAND -> d + FLAT_BAND
        else -> 0
    }
}

/** RIDE-23: slope for a zone, used when a segment has a zone but no resistance target. */
fun zoneSlope(zone: Int): Int = when (zone) {
    1 -> -4
    2 -> 0
    3 -> 5
    4 -> 10
    else -> 16
}

/** RIDE-17, RIDE-23: a segment's slope, from its target resistance, else its zone, else flat. */
fun segmentSlope(s: Segment): Int = when {
    s.targetResistance != null -> slope(s.targetResistance)
    s.zone != null -> zoneSlope(s.zone)
    else -> 0
}

/**
 * RIDE-17: terrain from segment targets (RIDE-23), as (seconds, height) corners of a piecewise-linear
 * line. Height is the running total of slope × seconds.
 */
fun workoutTerrain(spans: List<Span>): List<Pair<Int, Float>> {
    var height = 0f
    return listOf(0 to 0f) + spans.map { s ->
        height += segmentSlope(s.segment) * (s.endSec - s.startSec).toFloat()
        s.endSec to height
    }
}

/**
 * RIDE-17: terrain from the resistance actually ridden, one second per sample. Corners where the slope
 * doesn't change are dropped, so an hour's ride is a handful of corners rather than thousands.
 */
fun rideTerrain(samples: List<RideSample>): List<Pair<Int, Float>> {
    if (samples.isEmpty()) return emptyList()
    var height = 0f
    val all = listOf(0 to 0f) + samples.map { s ->
        height += slope(s.resistance)
        s.posSec + 1 to height
    }
    return all.filterIndexed { i, (t1, h1) ->
        if (i == 0 || i == all.lastIndex) return@filterIndexed true
        val (t0, h0) = all[i - 1]
        val (t2, h2) = all[i + 1]
        abs((h1 - h0) * (t2 - t1) - (h2 - h1) * (t1 - t0)) > 1e-3f
    }
}

/**
 * RIDE-17: rounds each corner of [corners] into a hill. Each corner becomes a quadratic curve that starts
 * and ends a short way along its two neighboring stretches: at most 40% of either, and 3% of the axis.
 * The curve stays between its neighbors' heights, so [terrainRange] of the corners still fits it.
 */
fun smoothTerrain(corners: List<Pair<Int, Float>>, axisSec: Int, steps: Int = 8): List<Pair<Float, Float>> {
    if (corners.size < 3) return corners.map { it.first.toFloat() to it.second }
    val maxRound = 0.03f * max(axisSec, 1)
    val out = mutableListOf(corners.first().first.toFloat() to corners.first().second)
    for (i in 1 until corners.lastIndex) {
        val (t0, h0) = corners[i - 1]
        val (t1, h1) = corners[i]
        val (t2, h2) = corners[i + 1]
        val d = minOf(0.4f * (t1 - t0), 0.4f * (t2 - t1), maxRound)
        if (d <= 0f) {
            out += t1.toFloat() to h1
            continue
        }
        val ax = t1 - d
        val ah = h1 - (h1 - h0) * d / (t1 - t0)
        val bx = t1 + d
        val bh = h1 + (h2 - h1) * d / (t2 - t1)
        for (k in 0..steps) {
            val u = k / steps.toFloat()
            val a = (1 - u) * (1 - u)
            val b = 2 * (1 - u) * u
            val c = u * u
            out += (a * ax + b * t1 + c * bx) to (a * ah + b * h1 + c * bh)
        }
    }
    out += corners.last().first.toFloat() to corners.last().second
    return out
}

/**
 * RIDE-17: the terrain chart's vertical range. It fits the lowest and highest points, and is at least
 * 5 × [axisSec] tall (centered on the terrain). It has a little headroom, and more room underneath
 * for the segment labels.
 */
fun terrainRange(terrain: List<Pair<Int, Float>>, axisSec: Int): ClosedFloatingPointRange<Float> {
    var lo = terrain.minOfOrNull { it.second } ?: 0f
    var hi = terrain.maxOfOrNull { it.second } ?: 0f
    val minSpan = 5f * max(axisSec, 1)
    if (hi - lo < minSpan) {
        val mid = (lo + hi) / 2
        lo = mid - minSpan / 2
        hi = mid + minSpan / 2
    }
    val span = hi - lo
    return (lo - span * 0.35f)..(hi + span * 0.1f)
}

/** Height of [terrain] at [sec], interpolating between points. */
fun terrainHeightAt(terrain: List<Pair<Float, Float>>, sec: Float): Float {
    if (terrain.isEmpty()) return 0f
    if (sec <= terrain.first().first) return terrain.first().second
    for (i in 1 until terrain.size) {
        val (t1, h1) = terrain[i]
        if (sec <= t1) {
            val (t0, h0) = terrain[i - 1]
            return if (t1 == t0) h1 else h0 + (h1 - h0) * (sec - t0) / (t1 - t0)
        }
    }
    return terrain.last().second
}

/**
 * RIDE-8: vertical centers for labels that want to sit at [want], each [heights] tall, within 0..[max],
 * pushed apart so none overlap (with [gap] between). Returned in the input order.
 */
fun spreadLabels(want: List<Float>, heights: List<Float>, max: Float, gap: Float): List<Float> {
    val order = want.indices.sortedBy { want[it] }
    val pos = FloatArray(want.size)
    // Downward pass: keep each label clear of the one above.
    var prevBottom = Float.NEGATIVE_INFINITY
    for (i in order) {
        val half = heights[i] / 2
        val c = maxOf(want[i], half, prevBottom + gap + half)
        pos[i] = c
        prevBottom = c + half
    }
    // Upward pass: pull back inside the bottom edge, keeping clear of the one below.
    var nextTop = Float.POSITIVE_INFINITY
    for (i in order.reversed()) {
        val half = heights[i] / 2
        val c = minOf(pos[i], max - half, nextTop - gap - half)
        pos[i] = c
        nextTop = c - half
    }
    return pos.toList()
}

/** A stretch of one chart line (RIDE-18): readings, or a stretch with none. */
sealed interface LineRun {
    /** Consecutive readings as (position, value). */
    data class Data(val points: List<Pair<Int, Int>>) : LineRun
    /** No readings from [fromSec] to [toSec]: drawn dashed along the bottom of the chart. */
    data class Missing(val fromSec: Int, val toSec: Int) : LineRun
}

/**
 * RIDE-18: splits [samples] into alternating stretches with and without a [value]. A jump of more than
 * 2 s between readings also counts as missing, from one reading to the next.
 */
fun lineRuns(samples: List<RideSample>, value: (RideSample) -> Int?): List<LineRun> {
    val out = mutableListOf<LineRun>()
    var data = mutableListOf<Pair<Int, Int>>()
    var missingFrom: Int? = null
    var missingTo = 0
    fun flushData() {
        if (data.isNotEmpty()) out += LineRun.Data(data)
        data = mutableListOf()
    }
    fun flushMissing() {
        missingFrom?.let { out += LineRun.Missing(it, missingTo) }
        missingFrom = null
    }
    for (s in samples) {
        val v = value(s)
        if (v == null) {
            flushData()
            if (missingFrom == null) missingFrom = s.posSec
            missingTo = s.posSec
            continue
        }
        flushMissing()
        val prev = data.lastOrNull()
        if (prev != null && s.posSec - prev.first > 2) {
            flushData()
            out += LineRun.Missing(prev.first, s.posSec)
        }
        data.add(s.posSec to v)
    }
    flushData()
    flushMissing()
    return out
}
